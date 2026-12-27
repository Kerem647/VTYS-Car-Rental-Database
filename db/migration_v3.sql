-- =====================================================================
--  arac_kiralama_db  -  Migration v3
--  Denetim kayıtları (audit_logs), müşteri değerlendirmeleri (reviews),
--  araç puan özeti görünümü (vw_vehicle_ratings) ve MySQL tetikleyicileri.
--  Önce yedek: db/backup_before_v3.sql
-- =====================================================================
USE arac_kiralama_db;
SET NAMES utf8mb4;

-- ---------------------------------------------------------------------
-- 1) DENETİM KAYITLARI (AUDIT LOGS)
--    vehicles, rentals ve reviews tablolarındaki değişiklikler
--    veritabanı tetikleyicileri (triggers) ile otomatik kaydedilir.
-- ---------------------------------------------------------------------
CREATE TABLE audit_logs (
  log_id     INT AUTO_INCREMENT PRIMARY KEY,
  table_name VARCHAR(50) NOT NULL,
  record_id  INT NOT NULL,
  action     ENUM('INSERT','UPDATE','DELETE') NOT NULL,
  old_value  TEXT NULL,
  new_value  TEXT NULL,
  changed_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  KEY idx_audit_changed_at (changed_at),
  KEY idx_audit_table_rec (table_name, record_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- ---------------------------------------------------------------------
-- 2) MÜŞTERİ DEĞERLENDİRMELERİ (REVIEWS)
--    Her tamamlanmış kiralama için en fazla bir puan/yorum (rental_id UNIQUE).
-- ---------------------------------------------------------------------
CREATE TABLE reviews (
  review_id   INT AUTO_INCREMENT PRIMARY KEY,
  rental_id   INT NOT NULL UNIQUE,
  customer_id INT NOT NULL,
  vehicle_id  INT NOT NULL,
  rating      TINYINT NOT NULL,
  comment     VARCHAR(500) NULL,
  created_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  KEY idx_reviews_vehicle (vehicle_id),
  CONSTRAINT fk_reviews_rental FOREIGN KEY (rental_id) REFERENCES rentals(rental_id)
    ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT fk_reviews_customer FOREIGN KEY (customer_id) REFERENCES customers(customer_id)
    ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT fk_reviews_vehicle FOREIGN KEY (vehicle_id) REFERENCES vehicles(vehicle_id)
    ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT chk_reviews_rating CHECK (rating BETWEEN 1 AND 5)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- ---------------------------------------------------------------------
-- 3) ARAÇ PUAN ÖZETİ GÖRÜNÜMÜ (VIEW)
-- ---------------------------------------------------------------------
CREATE OR REPLACE VIEW vw_vehicle_ratings AS
SELECT v.vehicle_id,
       COUNT(rv.review_id) AS review_count,
       ROUND(AVG(rv.rating), 2) AS avg_rating
FROM vehicles v
LEFT JOIN reviews rv ON rv.vehicle_id = v.vehicle_id
GROUP BY v.vehicle_id;

-- ---------------------------------------------------------------------
-- 4) MYSQL TETİKLEYİCİLERİ (TRIGGERS)
-- ---------------------------------------------------------------------
DROP TRIGGER IF EXISTS trg_vehicles_after_insert;
DROP TRIGGER IF EXISTS trg_vehicles_after_update;
DROP TRIGGER IF EXISTS trg_vehicles_after_delete;
DROP TRIGGER IF EXISTS trg_rentals_after_insert;
DROP TRIGGER IF EXISTS trg_rentals_after_update;
DROP TRIGGER IF EXISTS trg_reviews_after_insert;

DELIMITER //

CREATE TRIGGER trg_vehicles_after_insert
AFTER INSERT ON vehicles
FOR EACH ROW
BEGIN
  INSERT INTO audit_logs (table_name, record_id, action, old_value, new_value)
  VALUES (
    'vehicles',
    NEW.vehicle_id,
    'INSERT',
    NULL,
    JSON_OBJECT(
      'license_plate', NEW.license_plate,
      'model_id', NEW.model_id,
      'daily_price', NEW.daily_price,
      'status', NEW.status,
      'current_location_id', NEW.current_location_id
    )
  );
END//

CREATE TRIGGER trg_vehicles_after_update
AFTER UPDATE ON vehicles
FOR EACH ROW
BEGIN
  IF OLD.daily_price <> NEW.daily_price
     OR OLD.status <> NEW.status
     OR OLD.current_location_id <> NEW.current_location_id THEN
    INSERT INTO audit_logs (table_name, record_id, action, old_value, new_value)
    VALUES (
      'vehicles',
      NEW.vehicle_id,
      'UPDATE',
      JSON_OBJECT(
        'license_plate', OLD.license_plate,
        'daily_price', OLD.daily_price,
        'status', OLD.status,
        'current_location_id', OLD.current_location_id
      ),
      JSON_OBJECT(
        'license_plate', NEW.license_plate,
        'daily_price', NEW.daily_price,
        'status', NEW.status,
        'current_location_id', NEW.current_location_id
      )
    );
  END IF;
END//

CREATE TRIGGER trg_vehicles_after_delete
AFTER DELETE ON vehicles
FOR EACH ROW
BEGIN
  INSERT INTO audit_logs (table_name, record_id, action, old_value, new_value)
  VALUES (
    'vehicles',
    OLD.vehicle_id,
    'DELETE',
    JSON_OBJECT(
      'license_plate', OLD.license_plate,
      'model_id', OLD.model_id,
      'daily_price', OLD.daily_price,
      'status', OLD.status,
      'current_location_id', OLD.current_location_id
    ),
    NULL
  );
END//

CREATE TRIGGER trg_rentals_after_insert
AFTER INSERT ON rentals
FOR EACH ROW
BEGIN
  INSERT INTO audit_logs (table_name, record_id, action, old_value, new_value)
  VALUES (
    'rentals',
    NEW.rental_id,
    'INSERT',
    NULL,
    JSON_OBJECT(
      'customer_id', NEW.customer_id,
      'vehicle_id', NEW.vehicle_id,
      'start_date', NEW.start_date,
      'end_date', NEW.end_date,
      'total_price', NEW.total_price,
      'rental_status', NEW.rental_status
    )
  );
END//

CREATE TRIGGER trg_rentals_after_update
AFTER UPDATE ON rentals
FOR EACH ROW
BEGIN
  IF OLD.rental_status <> NEW.rental_status
     OR NOT (OLD.return_date <=> NEW.return_date) THEN
    INSERT INTO audit_logs (table_name, record_id, action, old_value, new_value)
    VALUES (
      'rentals',
      NEW.rental_id,
      'UPDATE',
      JSON_OBJECT(
        'rental_status', OLD.rental_status,
        'return_date', OLD.return_date
      ),
      JSON_OBJECT(
        'rental_status', NEW.rental_status,
        'return_date', NEW.return_date
      )
    );
  END IF;
END//

CREATE TRIGGER trg_reviews_after_insert
AFTER INSERT ON reviews
FOR EACH ROW
BEGIN
  INSERT INTO audit_logs (table_name, record_id, action, old_value, new_value)
  VALUES (
    'reviews',
    NEW.review_id,
    'INSERT',
    NULL,
    JSON_OBJECT(
      'rental_id', NEW.rental_id,
      'customer_id', NEW.customer_id,
      'vehicle_id', NEW.vehicle_id,
      'rating', NEW.rating,
      'comment', NEW.comment
    )
  );
END//

DELIMITER ;

-- ---------------------------------------------------------------------
-- 5) ÖRNEK DEĞERLENDİRME VERİLERİ (yalnızca RETURNED kiralamalar için)
--    trg_reviews_after_insert sonrasında çalıştırıldığı için başlangıç
--    denetim kayıtları da (audit_logs) otomatik olarak oluşur.
-- ---------------------------------------------------------------------
INSERT INTO reviews (rental_id, customer_id, vehicle_id, rating, comment)
SELECT r.rental_id, r.customer_id, r.vehicle_id, seed.rating, seed.comment
FROM (
  SELECT 1  AS rental_id, 5 AS rating, 'Araç tertemiz ve yakıt tüketimi çok ekonomikti. İstanbul Havalimanı şubesinde teslim işlemleri hızlıca tamamlandı.' AS comment
  UNION ALL
  SELECT 3,  5, 'Uzun yolculuk için son derece konforlu ve geniş bir araç. Otomatik şanzıman ve sürüş güvenliği mükemmeldi, kesinlikle öneririm.'
  UNION ALL
  SELECT 4,  4, 'Genel olarak memnun kaldım, araç sorunsuz çalışıyordu. Teslim sırasında kısa bir bekleme oldu ancak personel oldukça güler yüzlüydü.'
  UNION ALL
  SELECT 11, 4, 'Şehir içi kullanım için pratik, park etmesi kolay ve bakımlı bir araç. Fiyat performans açısından gayet başarılı.'
) seed
JOIN rentals r ON r.rental_id = seed.rental_id
WHERE r.rental_status = 'RETURNED';
