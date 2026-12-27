package com.example.carrental.controller;

import com.example.carrental.dto.ReviewDtos.CreateReviewRequest;
import com.example.carrental.dto.ReviewDtos.ReviewView;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@RestController
@RequestMapping("/api/reviews")
@CrossOrigin(origins = "*")
public class ReviewController {

    private static final Locale TR_LOCALE = Locale.forLanguageTag("tr-TR");

    private final NamedParameterJdbcTemplate jdbc;

    public ReviewController(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @GetMapping("/vehicle/{vehicleId}")
    public List<ReviewView> getReviewsByVehicle(@PathVariable Integer vehicleId) {
        String sql = "SELECT rv.review_id, rv.rental_id, rv.vehicle_id, c.first_name, c.last_name, " +
                "rv.rating, rv.comment, rv.created_at " +
                "FROM reviews rv " +
                "INNER JOIN customers c ON c.customer_id = rv.customer_id " +
                "WHERE rv.vehicle_id = :vehicleId " +
                "ORDER BY rv.created_at DESC, rv.review_id DESC";

        MapSqlParameterSource params = new MapSqlParameterSource("vehicleId", vehicleId);
        System.out.println("\n[SQL] " + sql);
        System.out.println("[PARAMS] " + params.getValues());

        return jdbc.query(sql, params, (rs, rowNum) -> mapReviewView(rs));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public ReviewView createReview(@RequestBody CreateReviewRequest req) {
        if (req == null || req.rentalId() == null || req.customerId() == null || req.rating() == null) {
            throw new IllegalArgumentException("Kiralama, müşteri ve puan bilgileri zorunludur.");
        }
        if (req.rating() < 1 || req.rating() > 5) {
            throw new IllegalArgumentException("Puan 1 ile 5 arasında olmalıdır.");
        }

        String rentalSql = "SELECT rental_id, customer_id, vehicle_id, rental_status " +
                "FROM rentals WHERE rental_id = :rentalId";
        MapSqlParameterSource rentalParams = new MapSqlParameterSource("rentalId", req.rentalId());
        System.out.println("\n[SQL] " + rentalSql);
        System.out.println("[PARAMS] " + rentalParams.getValues());

        List<Map<String, Object>> rentals = jdbc.queryForList(rentalSql, rentalParams);
        if (rentals.isEmpty()) {
            throw new IllegalArgumentException("Kiralama bulunamadı: " + req.rentalId());
        }

        Map<String, Object> rental = rentals.get(0);
        int rentalCustomerId = ((Number) rental.get("customer_id")).intValue();
        if (rentalCustomerId != req.customerId()) {
            throw new IllegalArgumentException("Bu kiralama ilgili müşteriye ait değil.");
        }

        String rentalStatus = (String) rental.get("rental_status");
        if (!"RETURNED".equalsIgnoreCase(rentalStatus)) {
            throw new IllegalStateException("Sadece iade edilmiş kiralamalar puanlanabilir.");
        }

        Integer existingCount = jdbc.queryForObject(
                "SELECT COUNT(*) FROM reviews WHERE rental_id = :rentalId",
                rentalParams,
                Integer.class
        );
        if (existingCount != null && existingCount > 0) {
            throw new IllegalStateException("Bu kiralama zaten puanlanmış.");
        }

        int vehicleId = ((Number) rental.get("vehicle_id")).intValue();
        String cleanedComment = normalizeComment(req.comment());

        String insertSql = "INSERT INTO reviews (rental_id, customer_id, vehicle_id, rating, comment) " +
                "VALUES (:rentalId, :customerId, :vehicleId, :rating, :comment)";
        MapSqlParameterSource insertParams = new MapSqlParameterSource()
                .addValue("rentalId", req.rentalId())
                .addValue("customerId", req.customerId())
                .addValue("vehicleId", vehicleId)
                .addValue("rating", req.rating())
                .addValue("comment", cleanedComment);

        System.out.println("\n[SQL] " + insertSql);
        System.out.println("[PARAMS] " + insertParams.getValues());

        KeyHolder keyHolder = new GeneratedKeyHolder();
        try {
            jdbc.update(insertSql, insertParams, keyHolder, new String[]{"review_id"});
        } catch (DuplicateKeyException e) {
            throw new IllegalStateException("Bu kiralama zaten puanlanmış.");
        }

        Number key = keyHolder.getKey();
        if (key == null) {
            throw new IllegalStateException("Değerlendirme kaydı oluşturulamadı.");
        }
        int reviewId = key.intValue();

        String fetchSql = "SELECT rv.review_id, rv.rental_id, rv.vehicle_id, c.first_name, c.last_name, " +
                "rv.rating, rv.comment, rv.created_at " +
                "FROM reviews rv " +
                "INNER JOIN customers c ON c.customer_id = rv.customer_id " +
                "WHERE rv.review_id = :reviewId";
        return jdbc.queryForObject(fetchSql, new MapSqlParameterSource("reviewId", reviewId),
                (rs, rowNum) -> mapReviewView(rs));
    }

    private static ReviewView mapReviewView(ResultSet rs) throws SQLException {
        Timestamp ts = rs.getTimestamp("created_at");
        LocalDateTime createdAt = ts != null ? ts.toLocalDateTime() : null;
        return new ReviewView(
                rs.getInt("review_id"),
                rs.getInt("rental_id"),
                rs.getInt("vehicle_id"),
                formatCustomerName(rs.getString("first_name"), rs.getString("last_name")),
                rs.getObject("rating", Integer.class),
                rs.getString("comment"),
                createdAt
        );
    }

    private static String formatCustomerName(String firstName, String lastName) {
        String first = firstName == null ? "" : firstName.trim();
        String last = lastName == null ? "" : lastName.trim();
        if (last.isEmpty() || "-".equals(last)) {
            return first.isEmpty() ? "Müşteri" : first;
        }
        String initial = last.substring(0, 1).toUpperCase(TR_LOCALE);
        return first.isEmpty() ? initial + "." : first + " " + initial + ".";
    }

    private static String normalizeComment(String comment) {
        if (comment == null) {
            return null;
        }
        String trimmed = comment.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        return trimmed.length() > 500 ? trimmed.substring(0, 500) : trimmed;
    }
}
