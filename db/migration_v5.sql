-- =====================================================================
--  arac_kiralama_db  -  Migration v5
--  Geç teslim (return_date > end_date) ve KM aşım ücreti hesaplayan
--  MySQL Stored Procedure: sp_calculate_late_and_km_fee
--  Önce yedek: db/backup_before_v5.sql
-- =====================================================================
USE arac_kiralama_db;
SET NAMES utf8mb4;

-- 1) rentals tablosuna kullanılan km, geç teslim ve km aşım ücreti sütunları eklenir
ALTER TABLE rentals
  ADD COLUMN used_km        INT           NULL     DEFAULT NULL AFTER return_date,
  ADD COLUMN late_fee       DECIMAL(10,2) NOT NULL DEFAULT 0.00 AFTER total_price,
  ADD COLUMN km_overage_fee DECIMAL(10,2) NOT NULL DEFAULT 0.00 AFTER late_fee,
  ADD CONSTRAINT chk_rentals_used_km        CHECK (used_km IS NULL OR used_km >= 0),
  ADD CONSTRAINT chk_rentals_late_fee       CHECK (late_fee >= 0),
  ADD CONSTRAINT chk_rentals_km_overage_fee CHECK (km_overage_fee >= 0);

-- 2) Geç teslim ve KM aşım ücreti hesaplayan Stored Procedure
DROP PROCEDURE IF EXISTS sp_calculate_late_and_km_fee;

DELIMITER //

CREATE PROCEDURE sp_calculate_late_and_km_fee(
  IN p_rental_id   INT,
  IN p_return_date DATE,
  IN p_used_km     INT
)
BEGIN
  DECLARE v_start_date     DATE;
  DECLARE v_end_date       DATE;
  DECLARE v_old_total      DECIMAL(10,2);
  DECLARE v_old_late_fee   DECIMAL(10,2);
  DECLARE v_old_km_fee     DECIMAL(10,2);
  DECLARE v_daily_price    DECIMAL(10,2);
  DECLARE v_km_limit       INT;
  DECLARE v_invoice_id     INT;
  DECLARE v_inv_subtotal   DECIMAL(10,2);
  DECLARE v_tax_rate       DECIMAL(5,2);

  DECLARE v_effective_date DATE;
  DECLARE v_planned_days   INT;
  DECLARE v_late_days      INT DEFAULT 0;
  DECLARE v_allowed_km     INT DEFAULT NULL;
  DECLARE v_over_km        INT DEFAULT 0;
  DECLARE v_late_fee       DECIMAL(10,2) DEFAULT 0.00;
  DECLARE v_km_fee         DECIMAL(10,2) DEFAULT 0.00;

  DECLARE v_base_subtotal  DECIMAL(10,2);
  DECLARE v_new_subtotal   DECIMAL(10,2);
  DECLARE v_new_tax        DECIMAL(10,2);
  DECLARE v_new_total      DECIMAL(10,2);
  DECLARE v_delta_total    DECIMAL(10,2);

  IF p_used_km IS NOT NULL AND p_used_km < 0 THEN
    SIGNAL SQLSTATE '45000'
      SET MESSAGE_TEXT = 'Kullanılan kilometre negatif olamaz.';
  END IF;

  SELECT r.start_date,
         r.end_date,
         r.total_price,
         r.late_fee,
         r.km_overage_fee,
         v.daily_price,
         pk.km_limit,
         i.invoice_id,
         i.subtotal,
         COALESCE(i.tax_rate, 20.00)
    INTO v_start_date,
         v_end_date,
         v_old_total,
         v_old_late_fee,
         v_old_km_fee,
         v_daily_price,
         v_km_limit,
         v_invoice_id,
         v_inv_subtotal,
         v_tax_rate
    FROM rentals r
    INNER JOIN vehicles v        ON v.vehicle_id = r.vehicle_id
    INNER JOIN rental_packages pk ON pk.package_id = r.package_id
    LEFT JOIN invoices i         ON i.rental_id = r.rental_id
   WHERE r.rental_id = p_rental_id
   FOR UPDATE;

  IF v_start_date IS NULL THEN
    SIGNAL SQLSTATE '45000'
      SET MESSAGE_TEXT = 'Kiralama kaydı bulunamadı.';
  END IF;

  SET v_effective_date = COALESCE(p_return_date, CURDATE());
  SET v_planned_days   = GREATEST(DATEDIFF(v_end_date, v_start_date), 1);

  -- A) Geç teslim kontrolü (return_date > end_date): günlük ücretin %125'i
  IF v_effective_date > v_end_date THEN
    SET v_late_days = DATEDIFF(v_effective_date, v_end_date);
    SET v_late_fee  = ROUND(v_late_days * v_daily_price * 1.25, 2);
  END IF;

  -- B) KM aşım ücreti kontrolü (sözleşme günleri * paket günlük km limiti; aşan km başına 5.00 TL)
  IF v_km_limit IS NOT NULL THEN
    SET v_allowed_km = v_km_limit * v_planned_days;
    IF p_used_km IS NOT NULL AND p_used_km > v_allowed_km THEN
      SET v_over_km = p_used_km - v_allowed_km;
      SET v_km_fee  = ROUND(v_over_km * 5.00, 2);
    END IF;
  END IF;

  -- C) Fatura ve kiralama toplam tutarını idempotent olarak güncelle
  IF v_invoice_id IS NOT NULL THEN
    SET v_base_subtotal = v_inv_subtotal - (COALESCE(v_old_late_fee, 0.00) + COALESCE(v_old_km_fee, 0.00));
    SET v_new_subtotal  = v_base_subtotal + v_late_fee + v_km_fee;
    SET v_new_tax       = ROUND(v_new_subtotal * v_tax_rate / 100.0, 2);
    SET v_new_total     = v_new_subtotal + v_new_tax;

    UPDATE invoices
       SET subtotal   = v_new_subtotal,
           tax_amount = v_new_tax,
           total      = v_new_total
     WHERE invoice_id = v_invoice_id;
  ELSE
    SET v_new_total = (v_old_total - ROUND((COALESCE(v_old_late_fee, 0.00) + COALESCE(v_old_km_fee, 0.00)) * 1.20, 2))
                      + ROUND((v_late_fee + v_km_fee) * 1.20, 2);
  END IF;

  SET v_delta_total = v_new_total - v_old_total;
  IF v_delta_total > 0 THEN
    INSERT INTO payments (rental_id, amount, method, status)
    VALUES (p_rental_id, v_delta_total, 'CREDIT_CARD', 'APPROVED');
  END IF;

  UPDATE rentals
     SET return_date    = v_effective_date,
         used_km        = COALESCE(p_used_km, used_km),
         late_fee       = v_late_fee,
         km_overage_fee = v_km_fee,
         total_price    = v_new_total
   WHERE rental_id = p_rental_id;

  -- D) Audit log kaydı (Stored Procedure çalışmasını denetim izine de yansıt)
  IF v_late_fee > 0 OR v_km_fee > 0 THEN
    INSERT INTO audit_logs (table_name, record_id, action, old_value, new_value)
    VALUES (
      'rentals',
      p_rental_id,
      'UPDATE',
      JSON_OBJECT('old_total_price', v_old_total, 'old_late_fee', v_old_late_fee, 'old_km_overage_fee', v_old_km_fee),
      JSON_OBJECT(
        'procedure', 'sp_calculate_late_and_km_fee',
        'late_days', v_late_days,
        'late_fee', v_late_fee,
        'over_km', v_over_km,
        'km_overage_fee', v_km_fee,
        'new_total_price', v_new_total
      )
    );
  END IF;

  SELECT p_rental_id              AS rental_id,
         v_late_days              AS late_days,
         v_late_fee               AS late_fee,
         COALESCE(p_used_km, 0)   AS used_km,
         v_allowed_km             AS allowed_km,
         v_over_km                AS over_km,
         v_km_fee                 AS km_overage_fee,
         v_new_total              AS new_total_price;
END//

DELIMITER ;
