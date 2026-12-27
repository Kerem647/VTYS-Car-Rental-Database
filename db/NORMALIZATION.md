# Veritabanı Tasarımı ve Normalizasyon Raporu (1NF, 2NF, 3NF)

Bu doküman, **VTYS Araç Kiralama** projesinde yapılan şema genişletmelerinin ilişkisel veritabanı tasarım ilkelerine ve normalizasyon kurallarına (1NF, 2NF, 3NF) uygunluğunu açıklamak amacıyla hazırlanmıştır.

---

## 1. Tablo Listesi ve İlişki Türleri (18 Tablo + 2 View)

| # | Tablo Adı | Açıklama | İlişkiler |
|---|---|---|---|
| 1 | `users` | Sistem giriş hesapları ve roller (`USER`, `ADMIN`) | `customers` ile **1:1** |
| 2 | `customers` | Müşteri kimlik, iletişim ve ehliyet bilgileri | `users` (1:1), `rentals` (1:N) |
| 3 | `cities` | Şehirler | `locations` ile **1:N** |
| 4 | `locations` | Kiralama şubeleri / teslim noktaları | `cities` (N:1), `vehicles` (1:N), `rentals` ile **iki ayrı 1:N** (`pickup` ve `dropoff`) |
| 5 | `vehicle_categories` | Araç segment/kategorileri (Sedan, SUV, Hatchback...) | `vehicles` ile **1:N** |
| 6 | `brands` | Araç markaları (Renault, Honda, Volkswagen...) | `models` ile **1:N** |
| 7 | `models` | Marka bazlı araç modelleri, yakıt tipi, şanzıman, koltuk sayısı | `brands` (N:1), `vehicles` (1:N) |
| 8 | `vehicles` | Filodaki fiziksel araçlar (plaka, yıl, günlük ücret, anlık şube) | `models` (N:1), `vehicle_categories` (N:1), `locations` (N:1) |
| 9 | `features` | Donanım özellikleri kataloğu (Klima, Bluetooth, Navigasyon...) | `vehicles` ile **N:M** (`vehicle_features` üzerinden) |
| 10 | `vehicle_features` | Araç – Donanım ara tablosu (Birleşik PK: `vehicle_id, feature_id`) | `vehicles` (N:1), `features` (N:1) |
| 11 | `rental_packages` | Kiralama paketleri (Temel, Konfor, Premium; sigorta ve km limiti) | `rentals` ile **1:N** |
| 12 | `extra_services` | Ekstra hizmet kataloğu (Bebek koltuğu, Ek sürücü, GPS...) | `rentals` ile **N:M** (`rental_extras` üzerinden) |
| 13 | `rentals` | Kiralama sözleşmeleri (alış/bırakış şubesi, paket, tarihler, durum) | `customers`, `vehicles`, `locations` (x2), `rental_packages` |
| 14 | `rental_extras` | Kiralama – Ekstra hizmet ara tablosu (`rental_id, service_id`) | `rentals` (N:1), `extra_services` (N:1) |
| 15 | `payments` | Kredi kartı / nakit ödeme kayıtları (PCI-DSS uyumlu maskeli kart) | `rentals` ile **N:1** |
| 16 | `invoices` | Resmi fatura kayıtları (fatura no, ara toplam, KDV oranı/tutarı, toplam) | `rentals` ile **1:1** (`UNIQUE` FK) |
| 17 | `audit_logs` | Denetim kayıtları (`vehicles`, `rentals`, `reviews` değişiklik tarihçesi; JSON `old_value`/`new_value`) | Tetikleyicilerle otomatik doldurulur (silinen kayıt izinin korunması için FK bulunmaz) |
| 18 | `reviews` | Müşteri araç değerlendirmeleri ve 1–5 puan/yorum kayıtları | `rentals` (**1:1**, `UNIQUE` FK), `customers` (N:1), `vehicles` (N:1) |
| V1 | `vw_vehicle_details` | Raporlama ve hızlı sorgu görünümü (6 tabloyu birleştiren `VIEW`) | — |
| V2 | `vw_vehicle_ratings` | Araç bazlı ortalama puan (`avg_rating`) ve değerlendirme sayısı (`review_count`) özet görünümü (`LEFT JOIN` + `GROUP BY`) | — |

---

## 2. Normalizasyon Analizi

### Birinci Normal Form (1NF) — Atomiklik ve Tekrarlayan Grupların Kaldırılması
- **Kural:** Her hücre yalnızca tek (atomik) bir değer içermeli, tablolarda tekrarlayan sütun grupları (`feature1, feature2, feature3` veya `extra1, extra2` gibi) bulunmamalı ve her tablonun birincil anahtarı (Primary Key) olmalıdır.
- **Uygulama:**
  - Müşteri adı `full_name` olarak tek sütunda değil, `first_name` ve `last_name` olarak atomik sütunlarda tutulmaktadır.
  - Bir aracın birden fazla donanım özelliği (`Klima`, `Bluetooth`, `Sunroof` vb.) virgülle ayrılmış metin olarak `vehicles` içinde **tutulmamış**, `features` ve `vehicle_features (vehicle_id, feature_id)` N:M tablolarına ayrılmıştır.
  - Bir kiralamada seçilen ekstra hizmetler `extra_services` ve `rental_extras (rental_id, service_id, quantity, unit_price)` tablolarına ayrılmıştır.

### İkinci Normal Form (2NF) — Kısmi Bağımlılıkların (Partial Dependency) Giderilmesi
- **Kural:** 1NF sağlanmalı ve birleşik birincil anahtara (composite PK) sahip tablolarda anahtar olmayan hiçbir sütun, anahtarın yalnızca bir parçasına bağlı olmamalıdır.
- **Uygulama:**
  - `vehicle_features (vehicle_id, feature_id)`: Yalnızca birleşik anahtardan oluşur; özelliğin adı `features` tablosundadır (`feature_id -> name`).
  - `rental_extras (rental_id, service_id, quantity, unit_price)`:
    - `quantity` (seçilen adet), hem hangi kiralama olduğuna (`rental_id`) hem de hangi hizmet olduğuna (`service_id`) tam bağımlıdır: `(rental_id, service_id) -> quantity`.
    - Hizmetin güncel katalog adı `extra_services` tablosundadır (`service_id -> name`). `rental_extras.unit_price` ise katalog fiyatı ileride değişse bile geçmiş faturanın bozulmaması için **o kiralamadaki sözleşme birim fiyatını** temsil eder; yani `(rental_id, service_id)` çiftine tam bağımlıdır.
  - Tek sütunlu yapay anahtar (`AUTO_INCREMENT PRIMARY KEY`) kullanan diğer tüm tablolarda kısmi bağımlılık tanım gereği oluşamaz.

### Üçüncü Normal Form (3NF) — Geçişken Bağımlılıkların (Transitive Dependency) Giderilmesi
- **Kural:** 2NF sağlanmalı ve anahtar olmayan hiçbir sütun, anahtar olmayan başka bir sütuna fonksiyonel olarak bağlı olmamalıdır ($PK \rightarrow A \rightarrow B$ yasaktır).
- **Yapılan Düzeltmeler:**
  1. **Marka – Model – Araç Ayrımı (`vehicles` tablosu):**
     - *Eski Durum:* `vehicles` tablosunda `brand` ve `model` metin olarak duruyordu. Aynı modelden (ör. *Honda Civic*) filoda 10 araç olduğunda marka adı, yakıt tipi ve şanzıman bilgisi 10 kez tekrar ediyor ve güncelleme anomalisi doğuruyordu (`vehicle_id -> model -> brand, fuel_type, transmission`).
     - *Yeni Durum (3NF):* `brands (brand_id, name)` ve `models (model_id, brand_id, name, fuel_type, transmission, seat_count)` tabloları oluşturuldu. `vehicles` tablosu yalnızca `model_id` yabancı anahtarını tutar.
  2. **Şehir – Şube Ayrımı (`locations` tablosu):**
     - Şube tablosunda şehir adını metin olarak tekrarlamak yerine `cities (city_id, name)` tablosu ayrılmış ve `locations.city_id` FK ile bağlanmıştır (`location_id -> city_id -> cities.name`).
  3. **Paket Bilgilerinin Ayrılması (`rental_packages`):**
     - Sigorta düzeyi, km limiti ve paket ücreti `rentals` içine kopyalanmamış; `package_id` FK ile `rental_packages` tablosuna bağlanmıştır (`rental_id -> package_id -> daily_fee, km_limit, insurance_level`).
  4. **Çift Yönlü / Tekrarlı Sütunların Temizlenmesi (`users` ve `customers`):**
     - *Eski Durum:* Hem `users.password` hem `customers.password_hash` aynı şifreyi tutuyordu; ayrıca hem `customers.user_id` hem `users.customer_id` birbirini işaret ediyordu (döngüsel FK ve veri tekrarı).
     - *Yeni Durum (3NF):* `customers.password_hash` ve `users.customer_id` kaldırıldı. Kimlik doğrulama bilgisi yalnızca `users` tablosunda, müşteri profili ise `customers.user_id` (`UNIQUE` FK) üzerinden 1:1 ilişkide tutulmaktadır.
  5. **Türetilmiş Puan Özetlerinin Görünüme Taşınması (`reviews` ve `vw_vehicle_ratings`):**
     - Araç bazlı ortalama puan (`avg_rating`) ve değerlendirme sayısı (`review_count`) `vehicles` tablosunda fiziksel sütun olarak tutulsaydı her yeni yorumda güncelleme anomalisi riski oluşacaktı. Bu türetilmiş metrikler `vw_vehicle_ratings` görünümü ile dinamik olarak hesaplanır.
     - `reviews` tablosundaki `rental_id` sütunu `UNIQUE` kısıtı ile her kiralama için en fazla bir değerlendirme yapılmasını garanti eder; `vehicle_id` (`idx_reviews_vehicle`) ve `customer_id` yabancı anahtarları ise araç detay ve müşteri geçmişi sorgularında hızlı erişim için tanımlanmıştır.

---

## 3. Veri Bütünlüğü ve Güvenlik Kısıtları (Constraints & PCI-DSS)

- **Referential Integrity (`ON DELETE RESTRICT` / `CASCADE`):**
  - Katalog ve ana referans tablolarının (`cities -> locations`, `brands -> models`, `vehicle_categories -> vehicles`, `locations -> vehicles/rentals`, `rental_packages -> rentals`, `extra_services -> rental_extras`, `customers -> rentals/reviews`) yanlışlıkla silinmesini önlemek için bu bağlantılarda `ON DELETE RESTRICT ON UPDATE CASCADE` uygulanmıştır.
  - Kirada olmayan (`AVAILABLE` / `MAINTENANCE`) bir aracın admin tarafından filodan tamamen kaldırılması durumunda araca bağlı geçmiş kayıtların yetim kalmaması için `vehicles -> (vehicle_features, rentals, reviews)` ve `rentals -> (rental_extras, payments, invoices, reviews)` zincirinde `ON DELETE CASCADE ON UPDATE CASCADE` tanımlanmıştır. Aktif kiradaki (`RENTED` / `ACTIVE`) araçların silinmesi uygulama katmanında (`409 Conflict`) engellenir; silinen aracın izi ise `trg_vehicles_after_delete` tetikleyicisiyle `audit_logs` tablosunda korunur.
- **`UNIQUE` ve `CHECK` Kısıtları:**
  - `reviews.rental_id`: `UNIQUE` (bir kiralama için birden fazla değerlendirme yapılamaz)
  - `chk_reviews_rating`: `rating BETWEEN 1 AND 5`
  - `chk_rentals_dates`: `end_date >= start_date`
  - `chk_vehicles_daily_price`: `daily_price > 0`
  - `chk_pay_amount`: `amount > 0`
  - `chk_pay_last4`: `card_last4 REGEXP '^[0-9]{4}$'`
  - `chk_pay_month`: `exp_month BETWEEN 1 AND 12`
  - `chk_inv_total`: `total = subtotal + tax_amount`
- **Performans Dizinleri (Indexes — v3):**
  - `audit_logs`: `idx_audit_changed_at (changed_at)` ve `idx_audit_table_rec (table_name, record_id)`
  - `reviews`: `idx_reviews_vehicle (vehicle_id)`
- **Kredi Kartı Güvenliği (PCI-DSS Uyumu):**
  - 16 haneli kart numarası (PAN) ve CVV güvenlik kodu sunucuda yalnızca Luhn algoritması ve son kullanma tarihi kontrolü için bellekte doğrulanır; **veritabanına asla kaydedilmez**. `payments` tablosunda yalnızca `card_holder`, `card_brand` (`VISA`, `MASTERCARD`, `TROY`, `AMEX`) ve `card_last4` saklanır.

---

## 4. Veritabanı Tetikleyicileri (MySQL Triggers — 6 Adet)

Migration v3 (`db/migration_v3.sql`) ile uygulama katmanından bağımsız olarak veritabanı düzeyinde otomatik denetim kaydı (audit trail) üreten 6 adet `AFTER` tetikleyicisi tanımlanmıştır:

| # | Tetikleyici Adı | Tablo | Zamanlama / Olay | Davranış ve Filtre Koşulu |
|---|---|---|---|---|
| 1 | `trg_vehicles_after_insert` | `vehicles` | `AFTER INSERT` | Yeni eklenen aracın plaka, model, günlük ücret, durum ve şube bilgilerini `audit_logs` tablosuna `INSERT` olarak kaydeder. |
| 2 | `trg_vehicles_after_update` | `vehicles` | `AFTER UPDATE` | Yalnızca `daily_price`, `status` veya `current_location_id` değiştiğinde eski ve yeni değerleri JSON biçiminde `UPDATE` olarak loglar; ilgisiz güncellemelerde gereksiz log üretmez. |
| 3 | `trg_vehicles_after_delete` | `vehicles` | `AFTER DELETE` | Silinen aracın son alan değerlerini `old_value` sütununa `DELETE` olarak kaydeder (`new_value = NULL`). |
| 4 | `trg_rentals_after_insert` | `rentals` | `AFTER INSERT` | Oluşturulan her yeni kiralama sözleşmesinin müşteri, araç, tarih, tutar ve durum bilgilerini `INSERT` olarak kaydeder. |
| 5 | `trg_rentals_after_update` | `rentals` | `AFTER UPDATE` | Yalnızca `rental_status` veya `return_date` (`NOT (OLD.return_date <=> NEW.return_date)` NULL-safe karşılaştırması ile) değiştiğinde eski ve yeni değerleri `UPDATE` olarak loglar. |
| 6 | `trg_reviews_after_insert` | `reviews` | `AFTER INSERT` | Yeni eklenen müşteri değerlendirmesini (puan, yorum, kiralama/müşteri/araç kimlikleri) `INSERT` olarak kaydeder. |

---

## 5. Saklı Yordam (Stored Procedure — `sp_calculate_late_and_km_fee`)

Migration v5 (`db/migration_v5.sql`) ile araç iadesinde yalnızca ihtiyaç duyulduğunda (geç teslim `return_date > end_date` veya paket KM limiti aşımı gerçekleştiğinde) çağrılan `sp_calculate_late_and_km_fee(p_rental_id, p_return_date, p_used_km)` prosedürü tanımlanmıştır:

- **Geç Teslim Bedeli (`late_fee`):** `p_return_date > end_date` ise geciken gün sayısı hesaplanır ve her gün için günlük araç kira bedelinin `%125`'i (`DATEDIFF(return_date, end_date) * daily_price * 1.25`) uygulanır.
- **KM Aşım Bedeli (`km_overage_fee`):** Seçilen paketin günlük KM sınırı varsa (`km_limit IS NOT NULL`), sözleşme günleriyle çarpılarak toplam KM hakkı bulunur; aşan her kilometre için `5.00 TL` hesaplanır (*Premium* pakette `km_limit = NULL` olduğundan sınırsızdır).
- **Fatura, Ödeme ve Denetim Bütünlüğü:** Prosedür `SELECT ... FOR UPDATE` kilidi altında `rentals`, `invoices` (`chk_inv_total: total = subtotal + tax_amount` kısıtını koruyarak KDV'yi yeniden hesaplar), ek fark varsa `payments` ve `audit_logs` tablolarını tek atomik işlemde günceller.
