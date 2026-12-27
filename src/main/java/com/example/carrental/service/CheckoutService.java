package com.example.carrental.service;

import com.example.carrental.dto.CheckoutDtos.*;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Ödeme ekranı iş mantığı: fiyat teklifi, kart doğrulama ve
 * rental + rental_extras + payment + invoice kayıtlarının tek transaction içinde oluşturulması.
 */
@Service
public class CheckoutService {

    public static final BigDecimal TAX_RATE = new BigDecimal("20.00");
    public static final BigDecimal ONE_WAY_FEE = new BigDecimal("500.00");

    private final NamedParameterJdbcTemplate jdbc;

    public CheckoutService(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    // ------------------------------------------------------------------ teklif

    public Quote quote(QuoteRequest req) {
        return buildQuote(req.vehicleId(), req.startDate(), req.endDate(),
                req.dropoffLocationId(), req.packageId(), req.extras(), false);
    }

    private Quote buildQuote(Integer vehicleId, LocalDate start, LocalDate end, Integer dropoffId,
                             Integer packageId, List<ExtraSelection> extras, boolean lockVehicle) {
        if (vehicleId == null || start == null || end == null || dropoffId == null || packageId == null) {
            throw new IllegalArgumentException("Araç, tarihler, bırakma lokasyonu ve paket zorunludur.");
        }
        if (!end.isAfter(start)) {
            throw new IllegalArgumentException("Bitiş tarihi başlangıçtan sonra olmalıdır.");
        }
        if (start.isBefore(LocalDate.now())) {
            throw new IllegalArgumentException("Başlangıç tarihi geçmişte olamaz.");
        }
        long days = ChronoUnit.DAYS.between(start, end);

        String vSql = "SELECT v.daily_price, v.status, v.current_location_id, l.city_id, b.name AS brand, m.name AS model " +
                "FROM vehicles v JOIN locations l ON l.location_id = v.current_location_id " +
                "JOIN models m ON m.model_id = v.model_id JOIN brands b ON b.brand_id = m.brand_id " +
                "WHERE v.vehicle_id = :id" + (lockVehicle ? " FOR UPDATE" : "");
        List<Map<String, Object>> vRows = jdbc.queryForList(vSql, new MapSqlParameterSource("id", vehicleId));
        if (vRows.isEmpty()) throw new IllegalArgumentException("Araç bulunamadı.");
        Map<String, Object> v = vRows.get(0);
        BigDecimal dailyPrice = (BigDecimal) v.get("daily_price");
        Number vehicleCity = (Number) v.get("city_id");

        List<Map<String, Object>> dRows = jdbc.queryForList(
                "SELECT city_id FROM locations WHERE location_id = :id", new MapSqlParameterSource("id", dropoffId));
        if (dRows.isEmpty()) throw new IllegalArgumentException("Bırakma lokasyonu bulunamadı.");
        Number dropCity = (Number) dRows.get(0).get("city_id");

        List<Map<String, Object>> pRows = jdbc.queryForList(
                "SELECT name, daily_fee FROM rental_packages WHERE package_id = :id", new MapSqlParameterSource("id", packageId));
        if (pRows.isEmpty()) throw new IllegalArgumentException("Paket bulunamadı.");

        List<QuoteLine> lines = new ArrayList<>();
        BigDecimal d = BigDecimal.valueOf(days);
        lines.add(new QuoteLine(v.get("brand") + " " + v.get("model") + " (" + days + " gün x " + dailyPrice + " TL)",
                dailyPrice.multiply(d)));

        BigDecimal pkgFee = (BigDecimal) pRows.get(0).get("daily_fee");
        lines.add(new QuoteLine("Paket: " + pRows.get(0).get("name") + " (" + days + " gün x " + pkgFee + " TL)",
                pkgFee.multiply(d)));

        if (extras != null) {
            for (ExtraSelection e : extras) {
                if (e == null || e.serviceId() == null) continue;
                int qty = e.quantity() == null ? 1 : e.quantity();
                if (qty < 1 || qty > 5) throw new IllegalArgumentException("Ekstra adedi 1-5 arası olmalıdır.");
                List<Map<String, Object>> eRows = jdbc.queryForList(
                        "SELECT name, daily_price FROM extra_services WHERE service_id = :id",
                        new MapSqlParameterSource("id", e.serviceId()));
                if (eRows.isEmpty()) throw new IllegalArgumentException("Ekstra hizmet bulunamadı: " + e.serviceId());
                BigDecimal price = (BigDecimal) eRows.get(0).get("daily_price");
                lines.add(new QuoteLine("Ekstra: " + eRows.get(0).get("name") + " x" + qty + " (" + days + " gün)",
                        price.multiply(d).multiply(BigDecimal.valueOf(qty))));
            }
        }

        if (vehicleCity.intValue() != dropCity.intValue()) {
            lines.add(new QuoteLine("Farklı şehre bırakma ücreti", ONE_WAY_FEE));
        }

        BigDecimal subtotal = lines.stream().map(QuoteLine::amount).reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);
        BigDecimal tax = subtotal.multiply(TAX_RATE).divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
        return new Quote(days, lines, subtotal, TAX_RATE, tax, subtotal.add(tax));
    }

    // ------------------------------------------------------------------ ödeme

    @Transactional
    public CheckoutResult checkout(CheckoutRequest req) {
        if (req.customerId() == null) throw new IllegalArgumentException("Müşteri bilgisi eksik.");

        // 1) Kart doğrulama (tam numara / CVV veritabanına YAZILMAZ)
        CardInfo card = req.card();
        if (card == null) throw new IllegalArgumentException("Kart bilgileri zorunludur.");
        String number = card.number() == null ? "" : card.number().replaceAll("\\s|-", "");
        if (card.holder() == null || card.holder().trim().length() < 3)
            throw new IllegalArgumentException("Kart üzerindeki isim geçersiz.");
        if (!number.matches("\\d{13,19}") || !luhn(number))
            throw new IllegalArgumentException("Kart numarası geçersiz.");
        if (card.cvv() == null || !card.cvv().matches("\\d{3,4}"))
            throw new IllegalArgumentException("CVV geçersiz.");
        if (card.expMonth() == null || card.expYear() == null || card.expMonth() < 1 || card.expMonth() > 12)
            throw new IllegalArgumentException("Son kullanma tarihi geçersiz.");
        if (YearMonth.of(card.expYear(), card.expMonth()).isBefore(YearMonth.now()))
            throw new IllegalArgumentException("Kartın son kullanma tarihi geçmiş.");
        String brand = detectBrand(number);
        String last4 = number.substring(number.length() - 4);

        // 2) Fiyat (araç satırı kilitlenir: aynı anda iki kiralama engellenir)
        Quote q = buildQuote(req.vehicleId(), req.startDate(), req.endDate(),
                req.dropoffLocationId(), req.packageId(), req.extras(), true);

        // 3) Müsaitlik
        MapSqlParameterSource av = new MapSqlParameterSource()
                .addValue("v", req.vehicleId()).addValue("s", req.startDate()).addValue("e", req.endDate());
        String status = jdbc.queryForObject("SELECT status FROM vehicles WHERE vehicle_id = :v", av, String.class);
        if ("MAINTENANCE".equals(status)) throw new IllegalStateException("Araç bakımda.");
        Integer clash = jdbc.queryForObject(
                "SELECT COUNT(*) FROM rentals WHERE vehicle_id = :v AND rental_status = 'ACTIVE' " +
                        "AND start_date < :e AND end_date > :s", av, Integer.class);
        if (clash != null && clash > 0) throw new IllegalStateException("Araç seçilen tarihlerde müsait değil.");

        // 4) rentals
        KeyHolder kh = new GeneratedKeyHolder();
        jdbc.update("INSERT INTO rentals (customer_id, vehicle_id, pickup_location_id, dropoff_location_id, package_id, " +
                        "start_date, end_date, total_price, rental_status) " +
                        "SELECT :c, v.vehicle_id, v.current_location_id, :d, :p, :s, :e, :t, 'ACTIVE' " +
                        "FROM vehicles v WHERE v.vehicle_id = :v",
                new MapSqlParameterSource()
                        .addValue("c", req.customerId()).addValue("v", req.vehicleId())
                        .addValue("d", req.dropoffLocationId()).addValue("p", req.packageId())
                        .addValue("s", req.startDate()).addValue("e", req.endDate()).addValue("t", q.total()),
                kh, new String[]{"rental_id"});
        int rentalId = kh.getKey().intValue();

        // 5) rental_extras (anlık birim fiyat saklanır)
        if (req.extras() != null) {
            for (ExtraSelection e : req.extras()) {
                if (e == null || e.serviceId() == null) continue;
                jdbc.update("INSERT INTO rental_extras (rental_id, service_id, quantity, unit_price) " +
                                "SELECT :r, service_id, :q, daily_price FROM extra_services WHERE service_id = :sid",
                        new MapSqlParameterSource().addValue("r", rentalId).addValue("sid", e.serviceId())
                                .addValue("q", e.quantity() == null ? 1 : e.quantity()));
            }
        }

        // 6) payments
        jdbc.update("INSERT INTO payments (rental_id, amount, method, card_holder, card_last4, card_brand, exp_month, exp_year, status) " +
                        "VALUES (:r, :a, 'CREDIT_CARD', :h, :l4, :b, :m, :y, 'APPROVED')",
                new MapSqlParameterSource().addValue("r", rentalId).addValue("a", q.total())
                        .addValue("h", card.holder().trim().toUpperCase()).addValue("l4", last4).addValue("b", brand)
                        .addValue("m", card.expMonth()).addValue("y", card.expYear()));

        // 7) invoices
        String invoiceNo = String.format("INV-%d-%06d", LocalDate.now().getYear(), rentalId);
        jdbc.update("INSERT INTO invoices (rental_id, invoice_no, subtotal, tax_rate, tax_amount, total) " +
                        "VALUES (:r, :n, :st, :tr, :ta, :t)",
                new MapSqlParameterSource().addValue("r", rentalId).addValue("n", invoiceNo)
                        .addValue("st", q.subtotal()).addValue("tr", q.taxRate())
                        .addValue("ta", q.taxAmount()).addValue("t", q.total()));

        // 8) araç durumu
        jdbc.update("UPDATE vehicles SET status = 'RENTED' WHERE vehicle_id = :v", av);

        System.out.println("\n[CHECKOUT] rental=" + rentalId + " invoice=" + invoiceNo + " total=" + q.total()
                + " card=" + brand + " ****" + last4);
        return new CheckoutResult(rentalId, invoiceNo, q.total(), brand, last4);
    }

    static boolean luhn(String n) {
        int sum = 0;
        boolean dbl = false;
        for (int i = n.length() - 1; i >= 0; i--) {
            int d = n.charAt(i) - '0';
            if (dbl) { d *= 2; if (d > 9) d -= 9; }
            sum += d;
            dbl = !dbl;
        }
        return sum % 10 == 0;
    }

    static String detectBrand(String n) {
        if (n.startsWith("4")) return "VISA";
        if (n.matches("^(5[1-5]|2[2-7]).*")) return "MASTERCARD";
        if (n.matches("^3[47].*")) return "AMEX";
        if (n.startsWith("9792")) return "TROY";
        return "OTHER";
    }
}
