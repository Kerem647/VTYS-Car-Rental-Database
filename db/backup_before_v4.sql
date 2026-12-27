-- MySQL dump 10.13  Distrib 8.0.46, for Win64 (x86_64)
--
-- Host: localhost    Database: arac_kiralama_db
-- ------------------------------------------------------
-- Server version	8.0.46

/*!40101 SET @OLD_CHARACTER_SET_CLIENT=@@CHARACTER_SET_CLIENT */;
/*!40101 SET @OLD_CHARACTER_SET_RESULTS=@@CHARACTER_SET_RESULTS */;
/*!40101 SET @OLD_COLLATION_CONNECTION=@@COLLATION_CONNECTION */;
/*!50503 SET NAMES utf8mb4 */;
/*!40103 SET @OLD_TIME_ZONE=@@TIME_ZONE */;
/*!40103 SET TIME_ZONE='+00:00' */;
/*!40014 SET @OLD_UNIQUE_CHECKS=@@UNIQUE_CHECKS, UNIQUE_CHECKS=0 */;
/*!40014 SET @OLD_FOREIGN_KEY_CHECKS=@@FOREIGN_KEY_CHECKS, FOREIGN_KEY_CHECKS=0 */;
/*!40101 SET @OLD_SQL_MODE=@@SQL_MODE, SQL_MODE='NO_AUTO_VALUE_ON_ZERO' */;
/*!40111 SET @OLD_SQL_NOTES=@@SQL_NOTES, SQL_NOTES=0 */;

--
-- Table structure for table `audit_logs`
--

DROP TABLE IF EXISTS `audit_logs`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `audit_logs` (
  `log_id` int NOT NULL AUTO_INCREMENT,
  `table_name` varchar(50) NOT NULL,
  `record_id` int NOT NULL,
  `action` enum('INSERT','UPDATE','DELETE') NOT NULL,
  `old_value` text,
  `new_value` text,
  `changed_at` timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`log_id`),
  KEY `idx_audit_changed_at` (`changed_at`),
  KEY `idx_audit_table_rec` (`table_name`,`record_id`)
) ENGINE=InnoDB AUTO_INCREMENT=52 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `audit_logs`
--

LOCK TABLES `audit_logs` WRITE;
/*!40000 ALTER TABLE `audit_logs` DISABLE KEYS */;
INSERT INTO `audit_logs` VALUES (1,'reviews',1,'INSERT',NULL,'{\"rating\": 5, \"comment\": \"Araç tertemiz ve yakıt tüketimi çok ekonomikti. İstanbul Havalimanı şubesinde teslim işlemleri hızlıca tamamlandı.\", \"rental_id\": 1, \"vehicle_id\": 1, \"customer_id\": 1}','2026-12-24 09:19:37'),(2,'reviews',2,'INSERT',NULL,'{\"rating\": 5, \"comment\": \"Uzun yolculuk için son derece konforlu ve geniş bir araç. Otomatik şanzıman ve sürüş güvenliği mükemmeldi, kesinlikle öneririm.\", \"rental_id\": 3, \"vehicle_id\": 2, \"customer_id\": 1}','2026-12-24 09:19:37'),(3,'reviews',3,'INSERT',NULL,'{\"rating\": 4, \"comment\": \"Genel olarak memnun kaldım, araç sorunsuz çalışıyordu. Teslim sırasında kısa bir bekleme oldu ancak personel oldukça güler yüzlüydü.\", \"rental_id\": 4, \"vehicle_id\": 1, \"customer_id\": 1}','2026-12-24 09:19:37'),(4,'reviews',4,'INSERT',NULL,'{\"rating\": 4, \"comment\": \"Şehir içi kullanım için pratik, park etmesi kolay ve bakımlı bir araç. Fiyat performans açısından gayet başarılı.\", \"rental_id\": 11, \"vehicle_id\": 5, \"customer_id\": 1}','2026-12-24 09:19:37'),(44,'vehicles',12,'INSERT',NULL,'{\"status\": \"AVAILABLE\", \"model_id\": 8, \"daily_price\": 1000.00, \"license_plate\": \"SDSADA\", \"current_location_id\": 4}','2026-12-24 19:35:21'),(45,'rentals',26,'INSERT',NULL,'{\"end_date\": \"2026-12-25\", \"start_date\": \"2026-12-24\", \"vehicle_id\": 12, \"customer_id\": 1, \"total_price\": 2472.00, \"rental_status\": \"ACTIVE\"}','2026-12-24 19:36:48'),(46,'vehicles',12,'UPDATE','{\"status\": \"AVAILABLE\", \"daily_price\": 1000.00, \"license_plate\": \"SDSADA\", \"current_location_id\": 4}','{\"status\": \"RENTED\", \"daily_price\": 1000.00, \"license_plate\": \"SDSADA\", \"current_location_id\": 4}','2026-12-24 19:36:48'),(47,'rentals',26,'UPDATE','{\"return_date\": null, \"rental_status\": \"ACTIVE\"}','{\"return_date\": \"2026-12-24\", \"rental_status\": \"RETURNED\"}','2026-12-24 19:38:26'),(48,'vehicles',12,'UPDATE','{\"status\": \"RENTED\", \"daily_price\": 1000.00, \"license_plate\": \"SDSADA\", \"current_location_id\": 4}','{\"status\": \"AVAILABLE\", \"daily_price\": 1000.00, \"license_plate\": \"SDSADA\", \"current_location_id\": 6}','2026-12-24 19:38:26'),(49,'reviews',12,'INSERT',NULL,'{\"rating\": 5, \"comment\": null, \"rental_id\": 26, \"vehicle_id\": 12, \"customer_id\": 1}','2026-12-24 19:38:26'),(50,'vehicles',12,'UPDATE','{\"status\": \"AVAILABLE\", \"daily_price\": 1000.00, \"license_plate\": \"SDSADA\", \"current_location_id\": 6}','{\"status\": \"MAINTENANCE\", \"daily_price\": 1001.00, \"license_plate\": \"SDSADA\", \"current_location_id\": 6}','2026-12-24 19:39:08'),(51,'vehicles',12,'UPDATE','{\"status\": \"MAINTENANCE\", \"daily_price\": 1001.00, \"license_plate\": \"SDSADA\", \"current_location_id\": 6}','{\"status\": \"AVAILABLE\", \"daily_price\": 1001.00, \"license_plate\": \"SDSADA\", \"current_location_id\": 6}','2026-12-24 19:40:32');
/*!40000 ALTER TABLE `audit_logs` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `brands`
--

DROP TABLE IF EXISTS `brands`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `brands` (
  `brand_id` int NOT NULL AUTO_INCREMENT,
  `name` varchar(80) NOT NULL,
  PRIMARY KEY (`brand_id`),
  UNIQUE KEY `name` (`name`)
) ENGINE=InnoDB AUTO_INCREMENT=9 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `brands`
--

LOCK TABLES `brands` WRITE;
/*!40000 ALTER TABLE `brands` DISABLE KEYS */;
INSERT INTO `brands` VALUES (8,'asd'),(3,'Honda'),(4,'Hyundai'),(5,'Renault'),(2,'Skoda'),(1,'Volkswagen');
/*!40000 ALTER TABLE `brands` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `cities`
--

DROP TABLE IF EXISTS `cities`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `cities` (
  `city_id` int NOT NULL AUTO_INCREMENT,
  `name` varchar(60) NOT NULL,
  PRIMARY KEY (`city_id`),
  UNIQUE KEY `name` (`name`)
) ENGINE=InnoDB AUTO_INCREMENT=6 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `cities`
--

LOCK TABLES `cities` WRITE;
/*!40000 ALTER TABLE `cities` DISABLE KEYS */;
INSERT INTO `cities` VALUES (2,'Ankara'),(4,'Antalya'),(5,'Bursa'),(1,'İstanbul'),(3,'İzmir');
/*!40000 ALTER TABLE `cities` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `customers`
--

DROP TABLE IF EXISTS `customers`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `customers` (
  `customer_id` int NOT NULL AUTO_INCREMENT,
  `first_name` varchar(100) NOT NULL,
  `last_name` varchar(100) NOT NULL,
  `email` varchar(150) NOT NULL,
  `phone` varchar(20) NOT NULL,
  `driver_license_no` varchar(50) NOT NULL,
  `created_at` timestamp NULL DEFAULT CURRENT_TIMESTAMP,
  `user_id` int DEFAULT NULL,
  PRIMARY KEY (`customer_id`),
  UNIQUE KEY `email` (`email`),
  UNIQUE KEY `driver_license_no` (`driver_license_no`),
  UNIQUE KEY `user_id` (`user_id`),
  CONSTRAINT `fk_customers_user` FOREIGN KEY (`user_id`) REFERENCES `users` (`user_id`) ON DELETE SET NULL ON UPDATE CASCADE
) ENGINE=InnoDB AUTO_INCREMENT=6 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `customers`
--

LOCK TABLES `customers` WRITE;
/*!40000 ALTER TABLE `customers` DISABLE KEYS */;
INSERT INTO `customers` VALUES (1,'test','test','test@test.com','1234567890','1234567890','2026-11-23 20:26:53',2),(2,'asd','zxc','qwe@qwe.com','0987654321','0987654321','2026-11-23 20:26:58',NULL),(3,'dfg','cvb','dfg@dfg.com','6789012345','6789012345','2026-11-23 20:27:02',NULL),(4,'asd','dfg','asd@gmail.com','05551234567','B123456','2026-12-14 19:35:16',NULL),(5,'qwe','rty','qwerty@gmail.com','05556667777','B654321','2026-12-24 07:08:13',9);
/*!40000 ALTER TABLE `customers` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `extra_services`
--

DROP TABLE IF EXISTS `extra_services`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `extra_services` (
  `service_id` int NOT NULL AUTO_INCREMENT,
  `name` varchar(60) NOT NULL,
  `daily_price` decimal(10,2) NOT NULL,
  PRIMARY KEY (`service_id`),
  UNIQUE KEY `name` (`name`),
  CONSTRAINT `chk_extra_price` CHECK ((`daily_price` >= 0))
) ENGINE=InnoDB AUTO_INCREMENT=6 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `extra_services`
--

LOCK TABLES `extra_services` WRITE;
/*!40000 ALTER TABLE `extra_services` DISABLE KEYS */;
INSERT INTO `extra_services` VALUES (1,'Bebek Koltuğu',100.00),(2,'Ek Sürücü',150.00),(3,'Taşınabilir GPS',75.00),(4,'Kar Zinciri',50.00),(5,'Mobil Wi-Fi',60.00);
/*!40000 ALTER TABLE `extra_services` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `features`
--

DROP TABLE IF EXISTS `features`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `features` (
  `feature_id` int NOT NULL AUTO_INCREMENT,
  `name` varchar(60) NOT NULL,
  PRIMARY KEY (`feature_id`),
  UNIQUE KEY `name` (`name`)
) ENGINE=InnoDB AUTO_INCREMENT=9 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `features`
--

LOCK TABLES `features` WRITE;
/*!40000 ALTER TABLE `features` DISABLE KEYS */;
INSERT INTO `features` VALUES (7,'Apple CarPlay'),(2,'Bluetooth'),(6,'Cruise Control'),(4,'Geri Görüş Kamerası'),(1,'Klima'),(3,'Navigasyon'),(5,'Park Sensörü'),(8,'Sunroof');
/*!40000 ALTER TABLE `features` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `invoices`
--

DROP TABLE IF EXISTS `invoices`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `invoices` (
  `invoice_id` int NOT NULL AUTO_INCREMENT,
  `rental_id` int NOT NULL,
  `invoice_no` varchar(20) NOT NULL,
  `subtotal` decimal(10,2) NOT NULL,
  `tax_rate` decimal(5,2) NOT NULL DEFAULT '20.00',
  `tax_amount` decimal(10,2) NOT NULL,
  `total` decimal(10,2) NOT NULL,
  `issued_at` timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`invoice_id`),
  UNIQUE KEY `rental_id` (`rental_id`),
  UNIQUE KEY `invoice_no` (`invoice_no`),
  CONSTRAINT `fk_invoices_rental` FOREIGN KEY (`rental_id`) REFERENCES `rentals` (`rental_id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `chk_inv_total` CHECK ((`total` = (`subtotal` + `tax_amount`)))
) ENGINE=InnoDB AUTO_INCREMENT=13 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `invoices`
--

LOCK TABLES `invoices` WRITE;
/*!40000 ALTER TABLE `invoices` DISABLE KEYS */;
INSERT INTO `invoices` VALUES (3,16,'INV-2026-000016',4800.00,20.00,960.00,5760.00,'2026-12-24 09:07:35'),(12,26,'INV-2026-000026',2060.00,20.00,412.00,2472.00,'2026-12-24 19:36:48');
/*!40000 ALTER TABLE `invoices` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `locations`
--

DROP TABLE IF EXISTS `locations`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `locations` (
  `location_id` int NOT NULL AUTO_INCREMENT,
  `city_id` int NOT NULL,
  `name` varchar(100) NOT NULL,
  `address` varchar(255) NOT NULL,
  `phone` varchar(20) NOT NULL,
  PRIMARY KEY (`location_id`),
  UNIQUE KEY `uq_location_name` (`city_id`,`name`),
  CONSTRAINT `fk_locations_city` FOREIGN KEY (`city_id`) REFERENCES `cities` (`city_id`) ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB AUTO_INCREMENT=7 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `locations`
--

LOCK TABLES `locations` WRITE;
/*!40000 ALTER TABLE `locations` DISABLE KEYS */;
INSERT INTO `locations` VALUES (1,1,'İstanbul Havalimanı','Tayakadın, Terminal Cd. No:1 Arnavutköy','02124440001'),(2,1,'Kadıköy Şube','Caferağa Mah. Moda Cd. No:12 Kadıköy','02164440002'),(3,2,'Esenboğa Havalimanı','Balıkhisar, Özal Blv. Akyurt','03124440003'),(4,3,'Alsancak Şube','Kıbrıs Şehitleri Cd. No:40 Konak','02324440004'),(5,4,'Antalya Havalimanı','Yeşilköy Mah. Muratpaşa','02424440005'),(6,5,'Nilüfer Şube','FSM Bulvarı No:150 Nilüfer','02244440006');
/*!40000 ALTER TABLE `locations` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `models`
--

DROP TABLE IF EXISTS `models`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `models` (
  `model_id` int NOT NULL AUTO_INCREMENT,
  `brand_id` int NOT NULL,
  `name` varchar(80) NOT NULL,
  `fuel_type` enum('BENZIN','DIZEL','HIBRIT','ELEKTRIK') NOT NULL DEFAULT 'BENZIN',
  `transmission` enum('MANUEL','OTOMATIK') NOT NULL DEFAULT 'MANUEL',
  `seat_count` tinyint NOT NULL DEFAULT '5',
  PRIMARY KEY (`model_id`),
  UNIQUE KEY `uq_model` (`brand_id`,`name`),
  CONSTRAINT `fk_models_brand` FOREIGN KEY (`brand_id`) REFERENCES `brands` (`brand_id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `chk_models_seats` CHECK ((`seat_count` between 1 and 20))
) ENGINE=InnoDB AUTO_INCREMENT=9 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `models`
--

LOCK TABLES `models` WRITE;
/*!40000 ALTER TABLE `models` DISABLE KEYS */;
INSERT INTO `models` VALUES (1,1,'Polo','BENZIN','MANUEL',5),(2,2,'Superb','DIZEL','OTOMATIK',5),(3,3,'Civic','HIBRIT','OTOMATIK',5),(4,4,'Tucson','DIZEL','OTOMATIK',5),(5,5,'Clio','BENZIN','MANUEL',5),(8,8,'asd','BENZIN','MANUEL',5);
/*!40000 ALTER TABLE `models` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `payments`
--

DROP TABLE IF EXISTS `payments`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `payments` (
  `payment_id` int NOT NULL AUTO_INCREMENT,
  `rental_id` int NOT NULL,
  `amount` decimal(10,2) NOT NULL,
  `method` enum('CREDIT_CARD','CASH') NOT NULL DEFAULT 'CREDIT_CARD',
  `card_holder` varchar(100) DEFAULT NULL,
  `card_last4` char(4) DEFAULT NULL,
  `card_brand` enum('VISA','MASTERCARD','AMEX','TROY','OTHER') DEFAULT NULL,
  `exp_month` tinyint DEFAULT NULL,
  `exp_year` smallint DEFAULT NULL,
  `status` enum('APPROVED','DECLINED','REFUNDED') NOT NULL DEFAULT 'APPROVED',
  `paid_at` timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`payment_id`),
  KEY `fk_payments_rental` (`rental_id`),
  CONSTRAINT `fk_payments_rental` FOREIGN KEY (`rental_id`) REFERENCES `rentals` (`rental_id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `chk_pay_amount` CHECK ((`amount` > 0)),
  CONSTRAINT `chk_pay_last4` CHECK (((`card_last4` is null) or regexp_like(`card_last4`,_utf8mb4'^[0-9]{4}$'))),
  CONSTRAINT `chk_pay_month` CHECK (((`exp_month` is null) or (`exp_month` between 1 and 12)))
) ENGINE=InnoDB AUTO_INCREMENT=13 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `payments`
--

LOCK TABLES `payments` WRITE;
/*!40000 ALTER TABLE `payments` DISABLE KEYS */;
INSERT INTO `payments` VALUES (3,16,5760.00,'CREDIT_CARD','AHMET YILMAZ','1111','VISA',12,2028,'APPROVED','2026-12-24 09:07:35'),(12,26,2472.00,'CREDIT_CARD','AHNET YILMAZ','1111','VISA',12,2028,'APPROVED','2026-12-24 19:36:48');
/*!40000 ALTER TABLE `payments` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `rental_extras`
--

DROP TABLE IF EXISTS `rental_extras`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `rental_extras` (
  `rental_id` int NOT NULL,
  `service_id` int NOT NULL,
  `quantity` tinyint NOT NULL DEFAULT '1',
  `unit_price` decimal(10,2) NOT NULL,
  PRIMARY KEY (`rental_id`,`service_id`),
  KEY `fk_re_service` (`service_id`),
  CONSTRAINT `fk_re_rental` FOREIGN KEY (`rental_id`) REFERENCES `rentals` (`rental_id`) ON DELETE CASCADE ON UPDATE CASCADE,
  CONSTRAINT `fk_re_service` FOREIGN KEY (`service_id`) REFERENCES `extra_services` (`service_id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `chk_re_qty` CHECK ((`quantity` between 1 and 5))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `rental_extras`
--

LOCK TABLES `rental_extras` WRITE;
/*!40000 ALTER TABLE `rental_extras` DISABLE KEYS */;
INSERT INTO `rental_extras` VALUES (16,1,1,100.00),(26,5,1,60.00);
/*!40000 ALTER TABLE `rental_extras` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `rental_packages`
--

DROP TABLE IF EXISTS `rental_packages`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `rental_packages` (
  `package_id` int NOT NULL AUTO_INCREMENT,
  `name` varchar(50) NOT NULL,
  `description` varchar(255) NOT NULL,
  `daily_fee` decimal(10,2) NOT NULL,
  `km_limit` int DEFAULT NULL,
  `insurance_level` enum('ZORUNLU','KASKO','TAM_KASKO') NOT NULL,
  PRIMARY KEY (`package_id`),
  UNIQUE KEY `name` (`name`),
  CONSTRAINT `chk_pkg_fee` CHECK ((`daily_fee` >= 0)),
  CONSTRAINT `chk_pkg_km` CHECK (((`km_limit` is null) or (`km_limit` > 0)))
) ENGINE=InnoDB AUTO_INCREMENT=4 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `rental_packages`
--

LOCK TABLES `rental_packages` WRITE;
/*!40000 ALTER TABLE `rental_packages` DISABLE KEYS */;
INSERT INTO `rental_packages` VALUES (1,'Temel','Zorunlu trafik sigortası, günlük 200 km',0.00,200,'ZORUNLU'),(2,'Konfor','Kasko + mini hasar muafiyeti, günlük 500 km',250.00,500,'KASKO'),(3,'Premium','Tam kasko, sınırsız km, 7/24 yol yardımı',500.00,NULL,'TAM_KASKO');
/*!40000 ALTER TABLE `rental_packages` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `rentals`
--

DROP TABLE IF EXISTS `rentals`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `rentals` (
  `rental_id` int NOT NULL AUTO_INCREMENT,
  `customer_id` int NOT NULL,
  `vehicle_id` int NOT NULL,
  `pickup_location_id` int NOT NULL,
  `dropoff_location_id` int NOT NULL,
  `package_id` int NOT NULL,
  `start_date` date NOT NULL,
  `end_date` date NOT NULL,
  `return_date` date DEFAULT NULL,
  `total_price` decimal(10,2) NOT NULL,
  `rental_status` enum('ACTIVE','RETURNED','CANCELLED') NOT NULL DEFAULT 'ACTIVE',
  `created_at` timestamp NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`rental_id`),
  KEY `idx_rentals_customer` (`customer_id`),
  KEY `idx_rentals_availability` (`vehicle_id`,`start_date`,`end_date`,`rental_status`),
  KEY `fk_rentals_pickup` (`pickup_location_id`),
  KEY `fk_rentals_dropoff` (`dropoff_location_id`),
  KEY `fk_rentals_package` (`package_id`),
  CONSTRAINT `fk_rentals_customer` FOREIGN KEY (`customer_id`) REFERENCES `customers` (`customer_id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_rentals_dropoff` FOREIGN KEY (`dropoff_location_id`) REFERENCES `locations` (`location_id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_rentals_package` FOREIGN KEY (`package_id`) REFERENCES `rental_packages` (`package_id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_rentals_pickup` FOREIGN KEY (`pickup_location_id`) REFERENCES `locations` (`location_id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_rentals_vehicle` FOREIGN KEY (`vehicle_id`) REFERENCES `vehicles` (`vehicle_id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `chk_rentals_dates` CHECK ((`end_date` >= `start_date`)),
  CONSTRAINT `chk_rentals_total_price` CHECK ((`total_price` >= 0))
) ENGINE=InnoDB AUTO_INCREMENT=27 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `rentals`
--

LOCK TABLES `rentals` WRITE;
/*!40000 ALTER TABLE `rentals` DISABLE KEYS */;
INSERT INTO `rentals` VALUES (1,1,1,1,1,1,'2026-11-24','2026-11-27','2026-12-09',4500.00,'RETURNED','2026-11-23 20:27:49'),(2,2,3,3,3,1,'2026-11-25','2026-11-27',NULL,3700.00,'ACTIVE','2026-11-23 20:28:05'),(3,1,2,2,2,1,'2026-11-10','2026-11-14','2026-11-14',10000.00,'RETURNED','2026-11-23 20:28:11'),(4,1,1,1,1,1,'2026-12-06','2026-12-09','2026-12-12',4500.00,'RETURNED','2026-12-05 11:12:56'),(11,1,5,5,5,1,'2026-12-12','2026-12-13','2026-12-24',1400.00,'RETURNED','2026-12-24 07:14:47'),(12,1,1,1,1,1,'2026-12-12','2026-12-13','2026-12-24',1500.00,'RETURNED','2026-12-24 07:35:52'),(13,1,1,1,1,1,'2026-12-12','2026-12-13','2026-12-24',1500.00,'RETURNED','2026-12-24 08:11:02'),(16,1,1,1,1,1,'2026-12-24','2026-12-27','2026-12-24',5760.00,'RETURNED','2026-12-24 09:07:35'),(26,1,12,4,6,3,'2026-12-24','2026-12-25','2026-12-24',2472.00,'RETURNED','2026-12-24 19:36:48');
/*!40000 ALTER TABLE `rentals` ENABLE KEYS */;
UNLOCK TABLES;
/*!50003 SET @saved_cs_client      = @@character_set_client */ ;
/*!50003 SET @saved_cs_results     = @@character_set_results */ ;
/*!50003 SET @saved_col_connection = @@collation_connection */ ;
/*!50003 SET character_set_client  = utf8mb4 */ ;
/*!50003 SET character_set_results = utf8mb4 */ ;
/*!50003 SET collation_connection  = utf8mb4_0900_ai_ci */ ;
/*!50003 SET @saved_sql_mode       = @@sql_mode */ ;
/*!50003 SET sql_mode              = 'ONLY_FULL_GROUP_BY,STRICT_TRANS_TABLES,NO_ZERO_IN_DATE,NO_ZERO_DATE,ERROR_FOR_DIVISION_BY_ZERO,NO_ENGINE_SUBSTITUTION' */ ;
DELIMITER ;;
/*!50003 CREATE*/ /*!50017 DEFINER=`root`@`localhost`*/ /*!50003 TRIGGER `trg_rentals_after_insert` AFTER INSERT ON `rentals` FOR EACH ROW BEGIN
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
END */;;
DELIMITER ;
/*!50003 SET sql_mode              = @saved_sql_mode */ ;
/*!50003 SET character_set_client  = @saved_cs_client */ ;
/*!50003 SET character_set_results = @saved_cs_results */ ;
/*!50003 SET collation_connection  = @saved_col_connection */ ;
/*!50003 SET @saved_cs_client      = @@character_set_client */ ;
/*!50003 SET @saved_cs_results     = @@character_set_results */ ;
/*!50003 SET @saved_col_connection = @@collation_connection */ ;
/*!50003 SET character_set_client  = utf8mb4 */ ;
/*!50003 SET character_set_results = utf8mb4 */ ;
/*!50003 SET collation_connection  = utf8mb4_0900_ai_ci */ ;
/*!50003 SET @saved_sql_mode       = @@sql_mode */ ;
/*!50003 SET sql_mode              = 'ONLY_FULL_GROUP_BY,STRICT_TRANS_TABLES,NO_ZERO_IN_DATE,NO_ZERO_DATE,ERROR_FOR_DIVISION_BY_ZERO,NO_ENGINE_SUBSTITUTION' */ ;
DELIMITER ;;
/*!50003 CREATE*/ /*!50017 DEFINER=`root`@`localhost`*/ /*!50003 TRIGGER `trg_rentals_after_update` AFTER UPDATE ON `rentals` FOR EACH ROW BEGIN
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
END */;;
DELIMITER ;
/*!50003 SET sql_mode              = @saved_sql_mode */ ;
/*!50003 SET character_set_client  = @saved_cs_client */ ;
/*!50003 SET character_set_results = @saved_cs_results */ ;
/*!50003 SET collation_connection  = @saved_col_connection */ ;

--
-- Table structure for table `reviews`
--

DROP TABLE IF EXISTS `reviews`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `reviews` (
  `review_id` int NOT NULL AUTO_INCREMENT,
  `rental_id` int NOT NULL,
  `customer_id` int NOT NULL,
  `vehicle_id` int NOT NULL,
  `rating` tinyint NOT NULL,
  `comment` varchar(500) DEFAULT NULL,
  `created_at` timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`review_id`),
  UNIQUE KEY `rental_id` (`rental_id`),
  KEY `idx_reviews_vehicle` (`vehicle_id`),
  KEY `fk_reviews_customer` (`customer_id`),
  CONSTRAINT `fk_reviews_customer` FOREIGN KEY (`customer_id`) REFERENCES `customers` (`customer_id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_reviews_rental` FOREIGN KEY (`rental_id`) REFERENCES `rentals` (`rental_id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_reviews_vehicle` FOREIGN KEY (`vehicle_id`) REFERENCES `vehicles` (`vehicle_id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `chk_reviews_rating` CHECK ((`rating` between 1 and 5))
) ENGINE=InnoDB AUTO_INCREMENT=13 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `reviews`
--

LOCK TABLES `reviews` WRITE;
/*!40000 ALTER TABLE `reviews` DISABLE KEYS */;
INSERT INTO `reviews` VALUES (1,1,1,1,5,'Araç tertemiz ve yakıt tüketimi çok ekonomikti. İstanbul Havalimanı şubesinde teslim işlemleri hızlıca tamamlandı.','2026-12-24 09:19:37'),(2,3,1,2,5,'Uzun yolculuk için son derece konforlu ve geniş bir araç. Otomatik şanzıman ve sürüş güvenliği mükemmeldi, kesinlikle öneririm.','2026-12-24 09:19:37'),(3,4,1,1,4,'Genel olarak memnun kaldım, araç sorunsuz çalışıyordu. Teslim sırasında kısa bir bekleme oldu ancak personel oldukça güler yüzlüydü.','2026-12-24 09:19:37'),(4,11,1,5,4,'Şehir içi kullanım için pratik, park etmesi kolay ve bakımlı bir araç. Fiyat performans açısından gayet başarılı.','2026-12-24 09:19:37'),(12,26,1,12,5,NULL,'2026-12-24 19:38:26');
/*!40000 ALTER TABLE `reviews` ENABLE KEYS */;
UNLOCK TABLES;
/*!50003 SET @saved_cs_client      = @@character_set_client */ ;
/*!50003 SET @saved_cs_results     = @@character_set_results */ ;
/*!50003 SET @saved_col_connection = @@collation_connection */ ;
/*!50003 SET character_set_client  = utf8mb4 */ ;
/*!50003 SET character_set_results = utf8mb4 */ ;
/*!50003 SET collation_connection  = utf8mb4_0900_ai_ci */ ;
/*!50003 SET @saved_sql_mode       = @@sql_mode */ ;
/*!50003 SET sql_mode              = 'ONLY_FULL_GROUP_BY,STRICT_TRANS_TABLES,NO_ZERO_IN_DATE,NO_ZERO_DATE,ERROR_FOR_DIVISION_BY_ZERO,NO_ENGINE_SUBSTITUTION' */ ;
DELIMITER ;;
/*!50003 CREATE*/ /*!50017 DEFINER=`root`@`localhost`*/ /*!50003 TRIGGER `trg_reviews_after_insert` AFTER INSERT ON `reviews` FOR EACH ROW BEGIN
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
END */;;
DELIMITER ;
/*!50003 SET sql_mode              = @saved_sql_mode */ ;
/*!50003 SET character_set_client  = @saved_cs_client */ ;
/*!50003 SET character_set_results = @saved_cs_results */ ;
/*!50003 SET collation_connection  = @saved_col_connection */ ;

--
-- Table structure for table `users`
--

DROP TABLE IF EXISTS `users`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `users` (
  `user_id` int NOT NULL AUTO_INCREMENT,
  `username` varchar(50) NOT NULL,
  `password` varchar(100) NOT NULL,
  `role` enum('USER','ADMIN') NOT NULL DEFAULT 'USER',
  PRIMARY KEY (`user_id`),
  UNIQUE KEY `username` (`username`)
) ENGINE=InnoDB AUTO_INCREMENT=10 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `users`
--

LOCK TABLES `users` WRITE;
/*!40000 ALTER TABLE `users` DISABLE KEYS */;
INSERT INTO `users` VALUES (1,'admin','123','ADMIN'),(2,'user1','123','USER'),(9,'user100','123','USER');
/*!40000 ALTER TABLE `users` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `vehicle_categories`
--

DROP TABLE IF EXISTS `vehicle_categories`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `vehicle_categories` (
  `category_id` int NOT NULL AUTO_INCREMENT,
  `name` varchar(30) NOT NULL,
  PRIMARY KEY (`category_id`),
  UNIQUE KEY `name` (`name`)
) ENGINE=InnoDB AUTO_INCREMENT=6 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `vehicle_categories`
--

LOCK TABLES `vehicle_categories` WRITE;
/*!40000 ALTER TABLE `vehicle_categories` DISABLE KEYS */;
INSERT INTO `vehicle_categories` VALUES (1,'Hatchback'),(2,'Sedan'),(3,'Sportback'),(4,'SUV'),(5,'Ticari');
/*!40000 ALTER TABLE `vehicle_categories` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `vehicle_features`
--

DROP TABLE IF EXISTS `vehicle_features`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `vehicle_features` (
  `vehicle_id` int NOT NULL,
  `feature_id` int NOT NULL,
  PRIMARY KEY (`vehicle_id`,`feature_id`),
  KEY `fk_vf_feature` (`feature_id`),
  CONSTRAINT `fk_vf_feature` FOREIGN KEY (`feature_id`) REFERENCES `features` (`feature_id`) ON DELETE CASCADE ON UPDATE CASCADE,
  CONSTRAINT `fk_vf_vehicle` FOREIGN KEY (`vehicle_id`) REFERENCES `vehicles` (`vehicle_id`) ON DELETE CASCADE ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `vehicle_features`
--

LOCK TABLES `vehicle_features` WRITE;
/*!40000 ALTER TABLE `vehicle_features` DISABLE KEYS */;
INSERT INTO `vehicle_features` VALUES (1,1),(2,1),(3,1),(4,1),(5,1),(1,2),(2,2),(3,2),(4,2),(5,2),(1,3),(2,3),(3,3),(4,3),(1,4),(2,4),(3,4),(4,4),(2,5),(4,5),(1,6),(2,6),(3,6),(4,6);
/*!40000 ALTER TABLE `vehicle_features` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `vehicles`
--

DROP TABLE IF EXISTS `vehicles`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `vehicles` (
  `vehicle_id` int NOT NULL AUTO_INCREMENT,
  `category_id` int NOT NULL,
  `model_id` int NOT NULL,
  `model_year` int NOT NULL,
  `license_plate` varchar(20) NOT NULL,
  `daily_price` decimal(10,2) NOT NULL,
  `status` enum('AVAILABLE','RENTED','MAINTENANCE') NOT NULL DEFAULT 'AVAILABLE',
  `current_location_id` int NOT NULL,
  PRIMARY KEY (`vehicle_id`),
  UNIQUE KEY `license_plate` (`license_plate`),
  KEY `fk_vehicles_category` (`category_id`),
  KEY `idx_vehicles_daily_price` (`daily_price`),
  KEY `idx_vehicle_status` (`status`),
  KEY `fk_vehicles_model` (`model_id`),
  KEY `fk_vehicles_location` (`current_location_id`),
  CONSTRAINT `fk_vehicles_category` FOREIGN KEY (`category_id`) REFERENCES `vehicle_categories` (`category_id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_vehicles_location` FOREIGN KEY (`current_location_id`) REFERENCES `locations` (`location_id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_vehicles_model` FOREIGN KEY (`model_id`) REFERENCES `models` (`model_id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `chk_vehicles_daily_price` CHECK ((`daily_price` > 0)),
  CONSTRAINT `chk_vehicles_year` CHECK ((`model_year` between 1990 and 2100))
) ENGINE=InnoDB AUTO_INCREMENT=13 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `vehicles`
--

LOCK TABLES `vehicles` WRITE;
/*!40000 ALTER TABLE `vehicles` DISABLE KEYS */;
INSERT INTO `vehicles` VALUES (1,3,1,2022,'01AA1234',1500.00,'AVAILABLE',1),(2,1,2,2025,'01BB1234',2500.00,'AVAILABLE',2),(3,1,3,2019,'34CC6789',1850.00,'AVAILABLE',3),(4,2,4,2023,'02DD3456',2000.00,'AVAILABLE',4),(5,1,5,2024,'34TEST99',1400.00,'AVAILABLE',5),(12,1,8,2024,'SDSADA',1001.00,'AVAILABLE',6);
/*!40000 ALTER TABLE `vehicles` ENABLE KEYS */;
UNLOCK TABLES;
/*!50003 SET @saved_cs_client      = @@character_set_client */ ;
/*!50003 SET @saved_cs_results     = @@character_set_results */ ;
/*!50003 SET @saved_col_connection = @@collation_connection */ ;
/*!50003 SET character_set_client  = utf8mb4 */ ;
/*!50003 SET character_set_results = utf8mb4 */ ;
/*!50003 SET collation_connection  = utf8mb4_0900_ai_ci */ ;
/*!50003 SET @saved_sql_mode       = @@sql_mode */ ;
/*!50003 SET sql_mode              = 'ONLY_FULL_GROUP_BY,STRICT_TRANS_TABLES,NO_ZERO_IN_DATE,NO_ZERO_DATE,ERROR_FOR_DIVISION_BY_ZERO,NO_ENGINE_SUBSTITUTION' */ ;
DELIMITER ;;
/*!50003 CREATE*/ /*!50017 DEFINER=`root`@`localhost`*/ /*!50003 TRIGGER `trg_vehicles_after_insert` AFTER INSERT ON `vehicles` FOR EACH ROW BEGIN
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
END */;;
DELIMITER ;
/*!50003 SET sql_mode              = @saved_sql_mode */ ;
/*!50003 SET character_set_client  = @saved_cs_client */ ;
/*!50003 SET character_set_results = @saved_cs_results */ ;
/*!50003 SET collation_connection  = @saved_col_connection */ ;
/*!50003 SET @saved_cs_client      = @@character_set_client */ ;
/*!50003 SET @saved_cs_results     = @@character_set_results */ ;
/*!50003 SET @saved_col_connection = @@collation_connection */ ;
/*!50003 SET character_set_client  = utf8mb4 */ ;
/*!50003 SET character_set_results = utf8mb4 */ ;
/*!50003 SET collation_connection  = utf8mb4_0900_ai_ci */ ;
/*!50003 SET @saved_sql_mode       = @@sql_mode */ ;
/*!50003 SET sql_mode              = 'ONLY_FULL_GROUP_BY,STRICT_TRANS_TABLES,NO_ZERO_IN_DATE,NO_ZERO_DATE,ERROR_FOR_DIVISION_BY_ZERO,NO_ENGINE_SUBSTITUTION' */ ;
DELIMITER ;;
/*!50003 CREATE*/ /*!50017 DEFINER=`root`@`localhost`*/ /*!50003 TRIGGER `trg_vehicles_after_update` AFTER UPDATE ON `vehicles` FOR EACH ROW BEGIN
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
END */;;
DELIMITER ;
/*!50003 SET sql_mode              = @saved_sql_mode */ ;
/*!50003 SET character_set_client  = @saved_cs_client */ ;
/*!50003 SET character_set_results = @saved_cs_results */ ;
/*!50003 SET collation_connection  = @saved_col_connection */ ;
/*!50003 SET @saved_cs_client      = @@character_set_client */ ;
/*!50003 SET @saved_cs_results     = @@character_set_results */ ;
/*!50003 SET @saved_col_connection = @@collation_connection */ ;
/*!50003 SET character_set_client  = utf8mb4 */ ;
/*!50003 SET character_set_results = utf8mb4 */ ;
/*!50003 SET collation_connection  = utf8mb4_0900_ai_ci */ ;
/*!50003 SET @saved_sql_mode       = @@sql_mode */ ;
/*!50003 SET sql_mode              = 'ONLY_FULL_GROUP_BY,STRICT_TRANS_TABLES,NO_ZERO_IN_DATE,NO_ZERO_DATE,ERROR_FOR_DIVISION_BY_ZERO,NO_ENGINE_SUBSTITUTION' */ ;
DELIMITER ;;
/*!50003 CREATE*/ /*!50017 DEFINER=`root`@`localhost`*/ /*!50003 TRIGGER `trg_vehicles_after_delete` AFTER DELETE ON `vehicles` FOR EACH ROW BEGIN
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
END */;;
DELIMITER ;
/*!50003 SET sql_mode              = @saved_sql_mode */ ;
/*!50003 SET character_set_client  = @saved_cs_client */ ;
/*!50003 SET character_set_results = @saved_cs_results */ ;
/*!50003 SET collation_connection  = @saved_col_connection */ ;

--
-- Temporary view structure for view `vw_vehicle_details`
--

DROP TABLE IF EXISTS `vw_vehicle_details`;
/*!50001 DROP VIEW IF EXISTS `vw_vehicle_details`*/;
SET @saved_cs_client     = @@character_set_client;
/*!50503 SET character_set_client = utf8mb4 */;
/*!50001 CREATE VIEW `vw_vehicle_details` AS SELECT 
 1 AS `vehicle_id`,
 1 AS `brand`,
 1 AS `model`,
 1 AS `fuel_type`,
 1 AS `transmission`,
 1 AS `category`,
 1 AS `model_year`,
 1 AS `license_plate`,
 1 AS `daily_price`,
 1 AS `status`,
 1 AS `location`,
 1 AS `city`*/;
SET character_set_client = @saved_cs_client;

--
-- Temporary view structure for view `vw_vehicle_ratings`
--

DROP TABLE IF EXISTS `vw_vehicle_ratings`;
/*!50001 DROP VIEW IF EXISTS `vw_vehicle_ratings`*/;
SET @saved_cs_client     = @@character_set_client;
/*!50503 SET character_set_client = utf8mb4 */;
/*!50001 CREATE VIEW `vw_vehicle_ratings` AS SELECT 
 1 AS `vehicle_id`,
 1 AS `review_count`,
 1 AS `avg_rating`*/;
SET character_set_client = @saved_cs_client;

--
-- Dumping routines for database 'arac_kiralama_db'
--

--
-- Final view structure for view `vw_vehicle_details`
--

/*!50001 DROP VIEW IF EXISTS `vw_vehicle_details`*/;
/*!50001 SET @saved_cs_client          = @@character_set_client */;
/*!50001 SET @saved_cs_results         = @@character_set_results */;
/*!50001 SET @saved_col_connection     = @@collation_connection */;
/*!50001 SET character_set_client      = utf8mb4 */;
/*!50001 SET character_set_results     = utf8mb4 */;
/*!50001 SET collation_connection      = utf8mb4_0900_ai_ci */;
/*!50001 CREATE ALGORITHM=UNDEFINED */
/*!50013 DEFINER=`root`@`localhost` SQL SECURITY DEFINER */
/*!50001 VIEW `vw_vehicle_details` AS select `v`.`vehicle_id` AS `vehicle_id`,`b`.`name` AS `brand`,`m`.`name` AS `model`,`m`.`fuel_type` AS `fuel_type`,`m`.`transmission` AS `transmission`,`c`.`name` AS `category`,`v`.`model_year` AS `model_year`,`v`.`license_plate` AS `license_plate`,`v`.`daily_price` AS `daily_price`,`v`.`status` AS `status`,`l`.`name` AS `location`,`ci`.`name` AS `city` from (((((`vehicles` `v` join `models` `m` on((`m`.`model_id` = `v`.`model_id`))) join `brands` `b` on((`b`.`brand_id` = `m`.`brand_id`))) join `vehicle_categories` `c` on((`c`.`category_id` = `v`.`category_id`))) join `locations` `l` on((`l`.`location_id` = `v`.`current_location_id`))) join `cities` `ci` on((`ci`.`city_id` = `l`.`city_id`))) */;
/*!50001 SET character_set_client      = @saved_cs_client */;
/*!50001 SET character_set_results     = @saved_cs_results */;
/*!50001 SET collation_connection      = @saved_col_connection */;

--
-- Final view structure for view `vw_vehicle_ratings`
--

/*!50001 DROP VIEW IF EXISTS `vw_vehicle_ratings`*/;
/*!50001 SET @saved_cs_client          = @@character_set_client */;
/*!50001 SET @saved_cs_results         = @@character_set_results */;
/*!50001 SET @saved_col_connection     = @@collation_connection */;
/*!50001 SET character_set_client      = utf8mb4 */;
/*!50001 SET character_set_results     = utf8mb4 */;
/*!50001 SET collation_connection      = utf8mb4_0900_ai_ci */;
/*!50001 CREATE ALGORITHM=UNDEFINED */
/*!50013 DEFINER=`root`@`localhost` SQL SECURITY DEFINER */
/*!50001 VIEW `vw_vehicle_ratings` AS select `v`.`vehicle_id` AS `vehicle_id`,count(`rv`.`review_id`) AS `review_count`,round(avg(`rv`.`rating`),2) AS `avg_rating` from (`vehicles` `v` left join `reviews` `rv` on((`rv`.`vehicle_id` = `v`.`vehicle_id`))) group by `v`.`vehicle_id` */;
/*!50001 SET character_set_client      = @saved_cs_client */;
/*!50001 SET character_set_results     = @saved_cs_results */;
/*!50001 SET collation_connection      = @saved_col_connection */;
/*!40103 SET TIME_ZONE=@OLD_TIME_ZONE */;

/*!40101 SET SQL_MODE=@OLD_SQL_MODE */;
/*!40014 SET FOREIGN_KEY_CHECKS=@OLD_FOREIGN_KEY_CHECKS */;
/*!40014 SET UNIQUE_CHECKS=@OLD_UNIQUE_CHECKS */;
/*!40101 SET CHARACTER_SET_CLIENT=@OLD_CHARACTER_SET_CLIENT */;
/*!40101 SET CHARACTER_SET_RESULTS=@OLD_CHARACTER_SET_RESULTS */;
/*!40101 SET COLLATION_CONNECTION=@OLD_COLLATION_CONNECTION */;
/*!40111 SET SQL_NOTES=@OLD_SQL_NOTES */;

-- Dump completed on 2026-12-24 22:44:29
