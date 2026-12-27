-- =====================================================================
--  arac_kiralama_db  -  Migration v2
--  Lokasyonlar, marka/model normalizasyonu, paketler, ekstralar,
--  araç özellikleri, ödemeler ve faturalar.
--  Önce yedek: db/backup_before_v2.sql
-- =====================================================================
USE arac_kiralama_db;
SET NAMES utf8mb4;

-- ---------------------------------------------------------------------
-- 1) LOKASYONLAR
-- ---------------------------------------------------------------------
CREATE TABLE cities (
  city_id INT AUTO_INCREMENT PRIMARY KEY,
  name    VARCHAR(60) NOT NULL UNIQUE
) ENGINE=InnoDB;

CREATE TABLE locations (
  location_id INT AUTO_INCREMENT PRIMARY KEY,
  city_id     INT          NOT NULL,
  name        VARCHAR(100) NOT NULL,
  address     VARCHAR(255) NOT NULL,
  phone       VARCHAR(20)  NOT NULL,
  UNIQUE KEY uq_location_name (city_id, name),
  CONSTRAINT fk_locations_city FOREIGN KEY (city_id) REFERENCES cities(city_id)
    ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB;

INSERT INTO cities (name) VALUES ('İstanbul'),('Ankara'),('İzmir'),('Antalya'),('Bursa');

INSERT INTO locations (city_id, name, address, phone) VALUES
 ((SELECT city_id FROM cities WHERE name='İstanbul'),'İstanbul Havalimanı','Tayakadın, Terminal Cd. No:1 Arnavutköy','02124440001'),
 ((SELECT city_id FROM cities WHERE name='İstanbul'),'Kadıköy Şube','Caferağa Mah. Moda Cd. No:12 Kadıköy','02164440002'),
 ((SELECT city_id FROM cities WHERE name='Ankara'),'Esenboğa Havalimanı','Balıkhisar, Özal Blv. Akyurt','03124440003'),
 ((SELECT city_id FROM cities WHERE name='İzmir'),'Alsancak Şube','Kıbrıs Şehitleri Cd. No:40 Konak','02324440004'),
 ((SELECT city_id FROM cities WHERE name='Antalya'),'Antalya Havalimanı','Yeşilköy Mah. Muratpaşa','02424440005'),
 ((SELECT city_id FROM cities WHERE name='Bursa'),'Nilüfer Şube','FSM Bulvarı No:150 Nilüfer','02244440006');

-- ---------------------------------------------------------------------
-- 2) MARKA / MODEL (vehicles.brand, vehicles.model tekrarını kaldırır)
-- ---------------------------------------------------------------------
CREATE TABLE brands (
  brand_id INT AUTO_INCREMENT PRIMARY KEY,
  name     VARCHAR(80) NOT NULL UNIQUE
) ENGINE=InnoDB;

CREATE TABLE models (
  model_id     INT AUTO_INCREMENT PRIMARY KEY,
  brand_id     INT         NOT NULL,
  name         VARCHAR(80) NOT NULL,
  fuel_type    ENUM('BENZIN','DIZEL','HIBRIT','ELEKTRIK') NOT NULL DEFAULT 'BENZIN',
  transmission ENUM('MANUEL','OTOMATIK') NOT NULL DEFAULT 'MANUEL',
  seat_count   TINYINT     NOT NULL DEFAULT 5,
  UNIQUE KEY uq_model (brand_id, name),
  CONSTRAINT fk_models_brand FOREIGN KEY (brand_id) REFERENCES brands(brand_id)
    ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT chk_models_seats CHECK (seat_count BETWEEN 1 AND 20)
) ENGINE=InnoDB;

-- mevcut veriyi taşı
INSERT INTO brands (name) SELECT DISTINCT brand FROM vehicles;
INSERT INTO models (brand_id, name)
  SELECT DISTINCT b.brand_id, v.model FROM vehicles v JOIN brands b ON b.name = v.brand;

UPDATE models SET fuel_type='DIZEL',  transmission='OTOMATIK' WHERE name IN ('Superb','Tucson');
UPDATE models SET fuel_type='HIBRIT', transmission='OTOMATIK' WHERE name = 'Civic';

ALTER TABLE vehicles
  ADD COLUMN model_id INT NULL AFTER category_id,
  ADD COLUMN current_location_id INT NULL AFTER status;

UPDATE vehicles v
  JOIN brands b ON b.name = v.brand
  JOIN models m ON m.brand_id = b.brand_id AND m.name = v.model
  SET v.model_id = m.model_id;

-- mevcut araçları şubelere dağıt
UPDATE vehicles SET current_location_id = ((vehicle_id - 1) % 6) + (SELECT MIN(location_id) FROM locations);

ALTER TABLE vehicles
  MODIFY model_id INT NOT NULL,
  MODIFY current_location_id INT NOT NULL,
  DROP COLUMN brand,
  DROP COLUMN model,
  ADD CONSTRAINT fk_vehicles_model FOREIGN KEY (model_id) REFERENCES models(model_id)
    ON DELETE RESTRICT ON UPDATE CASCADE,
  ADD CONSTRAINT fk_vehicles_location FOREIGN KEY (current_location_id) REFERENCES locations(location_id)
    ON DELETE RESTRICT ON UPDATE CASCADE,
  ADD CONSTRAINT chk_vehicles_year CHECK (model_year BETWEEN 1990 AND 2100);

-- ---------------------------------------------------------------------
-- 3) ARAÇ ÖZELLİKLERİ (N:M)
-- ---------------------------------------------------------------------
CREATE TABLE features (
  feature_id INT AUTO_INCREMENT PRIMARY KEY,
  name       VARCHAR(60) NOT NULL UNIQUE
) ENGINE=InnoDB;

CREATE TABLE vehicle_features (
  vehicle_id INT NOT NULL,
  feature_id INT NOT NULL,
  PRIMARY KEY (vehicle_id, feature_id),
  CONSTRAINT fk_vf_vehicle FOREIGN KEY (vehicle_id) REFERENCES vehicles(vehicle_id)
    ON DELETE CASCADE ON UPDATE CASCADE,
  CONSTRAINT fk_vf_feature FOREIGN KEY (feature_id) REFERENCES features(feature_id)
    ON DELETE CASCADE ON UPDATE CASCADE
) ENGINE=InnoDB;

INSERT INTO features (name) VALUES
 ('Klima'),('Bluetooth'),('Navigasyon'),('Geri Görüş Kamerası'),
 ('Park Sensörü'),('Cruise Control'),('Apple CarPlay'),('Sunroof');

INSERT INTO vehicle_features (vehicle_id, feature_id)
  SELECT v.vehicle_id, f.feature_id FROM vehicles v CROSS JOIN features f
  WHERE f.name IN ('Klima','Bluetooth')
     OR (f.name IN ('Navigasyon','Geri Görüş Kamerası','Cruise Control') AND v.daily_price >= 1500)
     OR (f.name = 'Park Sensörü' AND v.vehicle_id % 2 = 0);

-- ---------------------------------------------------------------------
-- 4) KİRALAMA PAKETLERİ ve EKSTRA HİZMETLER
-- ---------------------------------------------------------------------
CREATE TABLE rental_packages (
  package_id      INT AUTO_INCREMENT PRIMARY KEY,
  name            VARCHAR(50)   NOT NULL UNIQUE,
  description     VARCHAR(255)  NOT NULL,
  daily_fee       DECIMAL(10,2) NOT NULL,
  km_limit        INT           NULL,             -- NULL = sınırsız
  insurance_level ENUM('ZORUNLU','KASKO','TAM_KASKO') NOT NULL,
  CONSTRAINT chk_pkg_fee CHECK (daily_fee >= 0),
  CONSTRAINT chk_pkg_km  CHECK (km_limit IS NULL OR km_limit > 0)
) ENGINE=InnoDB;

INSERT INTO rental_packages (name, description, daily_fee, km_limit, insurance_level) VALUES
 ('Temel',   'Zorunlu trafik sigortası, günlük 200 km',          0.00, 200,  'ZORUNLU'),
 ('Konfor',  'Kasko + mini hasar muafiyeti, günlük 500 km',    250.00, 500,  'KASKO'),
 ('Premium', 'Tam kasko, sınırsız km, 7/24 yol yardımı',        500.00, NULL, 'TAM_KASKO');

CREATE TABLE extra_services (
  service_id  INT AUTO_INCREMENT PRIMARY KEY,
  name        VARCHAR(60)   NOT NULL UNIQUE,
  daily_price DECIMAL(10,2) NOT NULL,
  CONSTRAINT chk_extra_price CHECK (daily_price >= 0)
) ENGINE=InnoDB;

INSERT INTO extra_services (name, daily_price) VALUES
 ('Bebek Koltuğu', 100.00), ('Ek Sürücü', 150.00), ('Taşınabilir GPS', 75.00),
 ('Kar Zinciri', 50.00), ('Mobil Wi-Fi', 60.00);

-- ---------------------------------------------------------------------
-- 5) RENTALS genişletme
-- ---------------------------------------------------------------------
ALTER TABLE rentals
  ADD COLUMN pickup_location_id  INT NULL AFTER vehicle_id,
  ADD COLUMN dropoff_location_id INT NULL AFTER pickup_location_id,
  ADD COLUMN package_id          INT NULL AFTER dropoff_location_id;

UPDATE rentals r JOIN vehicles v ON v.vehicle_id = r.vehicle_id
  SET r.pickup_location_id = v.current_location_id,
      r.dropoff_location_id = v.current_location_id,
      r.package_id = (SELECT package_id FROM rental_packages WHERE name='Temel');

-- araç geçmiş kiralamalarla birlikte silinmesin (fatura kaybolur): CASCADE -> RESTRICT
ALTER TABLE rentals DROP FOREIGN KEY fk_rentals_vehicle;

ALTER TABLE rentals
  MODIFY pickup_location_id  INT NOT NULL,
  MODIFY dropoff_location_id INT NOT NULL,
  MODIFY package_id          INT NOT NULL,
  ADD CONSTRAINT fk_rentals_vehicle FOREIGN KEY (vehicle_id) REFERENCES vehicles(vehicle_id)
    ON DELETE RESTRICT ON UPDATE CASCADE,
  ADD CONSTRAINT fk_rentals_pickup  FOREIGN KEY (pickup_location_id)  REFERENCES locations(location_id)
    ON DELETE RESTRICT ON UPDATE CASCADE,
  ADD CONSTRAINT fk_rentals_dropoff FOREIGN KEY (dropoff_location_id) REFERENCES locations(location_id)
    ON DELETE RESTRICT ON UPDATE CASCADE,
  ADD CONSTRAINT fk_rentals_package FOREIGN KEY (package_id) REFERENCES rental_packages(package_id)
    ON DELETE RESTRICT ON UPDATE CASCADE;

CREATE TABLE rental_extras (
  rental_id  INT NOT NULL,
  service_id INT NOT NULL,
  quantity   TINYINT       NOT NULL DEFAULT 1,
  unit_price DECIMAL(10,2) NOT NULL,   -- kiralama anındaki fiyat (tarihsel kayıt)
  PRIMARY KEY (rental_id, service_id),
  CONSTRAINT fk_re_rental  FOREIGN KEY (rental_id)  REFERENCES rentals(rental_id)
    ON DELETE CASCADE ON UPDATE CASCADE,
  CONSTRAINT fk_re_service FOREIGN KEY (service_id) REFERENCES extra_services(service_id)
    ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT chk_re_qty CHECK (quantity BETWEEN 1 AND 5)
) ENGINE=InnoDB;

-- ---------------------------------------------------------------------
-- 6) ÖDEMELER ve FATURALAR
--    Kart numarasının tamamı ve CVV ASLA saklanmaz (PCI-DSS).
-- ---------------------------------------------------------------------
CREATE TABLE payments (
  payment_id  INT AUTO_INCREMENT PRIMARY KEY,
  rental_id   INT           NOT NULL,
  amount      DECIMAL(10,2) NOT NULL,
  method      ENUM('CREDIT_CARD','CASH') NOT NULL DEFAULT 'CREDIT_CARD',
  card_holder VARCHAR(100)  NULL,
  card_last4  CHAR(4)       NULL,
  card_brand  ENUM('VISA','MASTERCARD','AMEX','TROY','OTHER') NULL,
  exp_month   TINYINT       NULL,
  exp_year    SMALLINT      NULL,
  status      ENUM('APPROVED','DECLINED','REFUNDED') NOT NULL DEFAULT 'APPROVED',
  paid_at     TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_payments_rental FOREIGN KEY (rental_id) REFERENCES rentals(rental_id)
    ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT chk_pay_amount CHECK (amount > 0),
  CONSTRAINT chk_pay_last4  CHECK (card_last4 IS NULL OR card_last4 REGEXP '^[0-9]{4}$'),
  CONSTRAINT chk_pay_month  CHECK (exp_month IS NULL OR exp_month BETWEEN 1 AND 12)
) ENGINE=InnoDB;

CREATE TABLE invoices (
  invoice_id INT AUTO_INCREMENT PRIMARY KEY,
  rental_id  INT           NOT NULL UNIQUE,      -- 1:1
  invoice_no VARCHAR(20)   NOT NULL UNIQUE,
  subtotal   DECIMAL(10,2) NOT NULL,
  tax_rate   DECIMAL(5,2)  NOT NULL DEFAULT 20.00,
  tax_amount DECIMAL(10,2) NOT NULL,
  total      DECIMAL(10,2) NOT NULL,
  issued_at  TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_invoices_rental FOREIGN KEY (rental_id) REFERENCES rentals(rental_id)
    ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT chk_inv_total CHECK (total = subtotal + tax_amount)
) ENGINE=InnoDB;

-- ---------------------------------------------------------------------
-- 7) Gereksiz / döngüsel sütunları kaldır (normalizasyon)
--    * customers.password_hash -> users.password ile aynı bilgi
--    * users.customer_id       -> customers.user_id ile aynı ilişki
-- ---------------------------------------------------------------------
ALTER TABLE customers DROP COLUMN password_hash;
ALTER TABLE users DROP FOREIGN KEY fk_users_customer;
ALTER TABLE users DROP COLUMN customer_id;

-- ---------------------------------------------------------------------
-- 8) Raporlama görünümü
-- ---------------------------------------------------------------------
CREATE OR REPLACE VIEW vw_vehicle_details AS
SELECT v.vehicle_id, b.name AS brand, m.name AS model, m.fuel_type, m.transmission,
       c.name AS category, v.model_year, v.license_plate, v.daily_price, v.status,
       l.name AS location, ci.name AS city
FROM vehicles v
JOIN models m             ON m.model_id = v.model_id
JOIN brands b             ON b.brand_id = m.brand_id
JOIN vehicle_categories c ON c.category_id = v.category_id
JOIN locations l          ON l.location_id = v.current_location_id
JOIN cities ci            ON ci.city_id = l.city_id;
