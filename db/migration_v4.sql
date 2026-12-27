-- =====================================================================
--  arac_kiralama_db  -  Migration v4
--  Kirada olmayan araçların (geçmiş kiralama, fatura, ödeme, ekstra ve
--  değerlendirme kayıtlarıyla birlikte) admin panelinden kaskad (CASCADE)
--  olarak silinebilmesi için yabancı anahtar güncellemesi.
--  Not: Aktif kiradaki (RENTED / ACTIVE) araçların silinmesi uygulama
--  katmanında engellenmeye devam eder.
-- =====================================================================
USE arac_kiralama_db;
SET NAMES utf8mb4;

-- 1) rentals -> vehicles (RESTRICT -> CASCADE)
ALTER TABLE rentals DROP FOREIGN KEY fk_rentals_vehicle;
ALTER TABLE rentals
  ADD CONSTRAINT fk_rentals_vehicle FOREIGN KEY (vehicle_id) REFERENCES vehicles(vehicle_id)
    ON DELETE CASCADE ON UPDATE CASCADE;

-- 2) payments -> rentals (RESTRICT -> CASCADE)
ALTER TABLE payments DROP FOREIGN KEY fk_payments_rental;
ALTER TABLE payments
  ADD CONSTRAINT fk_payments_rental FOREIGN KEY (rental_id) REFERENCES rentals(rental_id)
    ON DELETE CASCADE ON UPDATE CASCADE;

-- 3) invoices -> rentals (RESTRICT -> CASCADE)
ALTER TABLE invoices DROP FOREIGN KEY fk_invoices_rental;
ALTER TABLE invoices
  ADD CONSTRAINT fk_invoices_rental FOREIGN KEY (rental_id) REFERENCES rentals(rental_id)
    ON DELETE CASCADE ON UPDATE CASCADE;

-- 4) reviews -> rentals ve reviews -> vehicles (RESTRICT -> CASCADE)
ALTER TABLE reviews DROP FOREIGN KEY fk_reviews_rental;
ALTER TABLE reviews DROP FOREIGN KEY fk_reviews_vehicle;
ALTER TABLE reviews
  ADD CONSTRAINT fk_reviews_rental FOREIGN KEY (rental_id) REFERENCES rentals(rental_id)
    ON DELETE CASCADE ON UPDATE CASCADE,
  ADD CONSTRAINT fk_reviews_vehicle FOREIGN KEY (vehicle_id) REFERENCES vehicles(vehicle_id)
    ON DELETE CASCADE ON UPDATE CASCADE;
