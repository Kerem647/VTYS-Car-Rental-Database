package com.example.carrental.service;

import com.example.carrental.dto.ReviewDtos.OverageCalculationResult;
import com.example.carrental.dto.ReviewDtos.ReturnWithReviewRequest;
import com.example.carrental.model.Rental;
import com.example.carrental.repository.RentalRepository;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;

@Service
public class RentalService {

    private final RentalRepository rentalRepository;
    private final NamedParameterJdbcTemplate jdbc;

    public RentalService(RentalRepository rentalRepository,
                         NamedParameterJdbcTemplate jdbc) {
        this.rentalRepository = rentalRepository;
        this.jdbc = jdbc;
    }

    public List<Rental> getAllRentals() {
        return rentalRepository.findAll();
    }

    // Yeni kiralamalar CheckoutService üzerinden (ödeme + fatura ile) oluşturulur.

    @Transactional
    public Rental updateRental(Integer id, Rental updated) {
        Rental existing = rentalRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Kiralama bulunamadı: " + id));

        if (updated.getReturnDate() != null) {
            existing.setReturnDate(updated.getReturnDate());
        }
        if (updated.getRentalStatus() != null) {
            existing.setRentalStatus(updated.getRentalStatus());
            boolean returned = "RETURNED".equalsIgnoreCase(updated.getRentalStatus());
            if (returned || "CANCELLED".equalsIgnoreCase(updated.getRentalStatus())) {
                if (returned) {
                    String sql = "UPDATE vehicles SET status = 'AVAILABLE', current_location_id = :loc WHERE vehicle_id = :id";
                    MapSqlParameterSource vp = new MapSqlParameterSource()
                            .addValue("loc", existing.getDropoffLocationId())
                            .addValue("id", existing.getVehicleId());
                    System.out.println("\n[SQL] " + sql);
                    jdbc.update(sql, vp);
                } else {
                    String sql = "UPDATE vehicles SET status = 'AVAILABLE' WHERE vehicle_id = :id";
                    MapSqlParameterSource vp = new MapSqlParameterSource("id", existing.getVehicleId());
                    System.out.println("\n[SQL] " + sql);
                    jdbc.update(sql, vp);
                }
            }
        }
        if (updated.getTotalPrice() != null) {
            existing.setTotalPrice(updated.getTotalPrice());
        }

        return rentalRepository.saveAndFlush(existing);
    }

    @Transactional
    public Rental returnWithReview(Integer rentalId, ReturnWithReviewRequest req) {
        Rental existing = rentalRepository.findById(rentalId)
                .orElseThrow(() -> new IllegalArgumentException("Kiralama bulunamadı: " + rentalId));

        if ("RETURNED".equalsIgnoreCase(existing.getRentalStatus())
                || "CANCELLED".equalsIgnoreCase(existing.getRentalStatus())) {
            throw new IllegalStateException("Bu kiralama zaten iade edilmiş veya iptal edilmiş.");
        }

        Integer rating = req != null ? req.rating() : null;
        if (rating != null && (rating < 1 || rating > 5)) {
            throw new IllegalArgumentException("Puan 1 ile 5 arasında olmalıdır.");
        }

        Integer usedKm = req != null ? req.usedKm() : null;
        if (usedKm != null && usedKm < 0) {
            throw new IllegalArgumentException("Kullanılan kilometre negatif olamaz.");
        }

        LocalDate returnDate = (req != null && req.returnDate() != null) ? req.returnDate() : LocalDate.now();
        existing.setReturnDate(returnDate);
        existing.setUsedKm(usedKm);
        existing.setRentalStatus("RETURNED");
        Rental savedRental = rentalRepository.saveAndFlush(existing);

        String updateVehicleSql = "UPDATE vehicles SET status = 'AVAILABLE', current_location_id = :loc WHERE vehicle_id = :id";
        MapSqlParameterSource vehicleParams = new MapSqlParameterSource()
                .addValue("loc", existing.getDropoffLocationId())
                .addValue("id", existing.getVehicleId());
        System.out.println("\n[SQL] " + updateVehicleSql);
        jdbc.update(updateVehicleSql, vehicleParams);

        // Gerekli olduğunda (geç teslim return_date > end_date veya paket KM limiti aşımı varsa) Stored Procedure çağrılır
        if (shouldInvokeOverageProcedure(savedRental, returnDate, usedKm)) {
            OverageCalculationResult spRes = calculateAndApplyOverage(savedRental.getRentalId(), returnDate, usedKm);
            savedRental.setLateFee(spRes.lateFee());
            savedRental.setKmOverageFee(spRes.kmOverageFee());
            savedRental.setTotalPrice(spRes.newTotalPrice());
            if (usedKm != null) {
                savedRental.setUsedKm(usedKm);
            }
        }

        if (rating != null) {
            String cleanedComment = normalizeComment(req.comment());
            String insertSql = "INSERT INTO reviews (rental_id, customer_id, vehicle_id, rating, comment) " +
                    "VALUES (:rentalId, :customerId, :vehicleId, :rating, :comment)";
            MapSqlParameterSource params = new MapSqlParameterSource()
                    .addValue("rentalId", savedRental.getRentalId())
                    .addValue("customerId", savedRental.getCustomerId())
                    .addValue("vehicleId", savedRental.getVehicleId())
                    .addValue("rating", rating)
                    .addValue("comment", cleanedComment);

            System.out.println("\n[SQL] " + insertSql);
            System.out.println("[PARAMS] " + params.getValues());

            try {
                jdbc.update(insertSql, params);
            } catch (DuplicateKeyException e) {
                throw new IllegalStateException("Bu kiralama zaten puanlanmış.");
            }
        }

        return savedRental;
    }

    /**
     * MySQL sp_calculate_late_and_km_fee Stored Procedure'ünü çağırarak
     * geç teslim (return_date > end_date) ve KM aşım ücretini hesaplayıp uygular.
     */
    @Transactional
    public OverageCalculationResult calculateAndApplyOverage(Integer rentalId, LocalDate returnDate, Integer usedKm) {
        if (rentalId == null) {
            throw new IllegalArgumentException("Kiralama ID zorunludur.");
        }
        if (usedKm != null && usedKm < 0) {
            throw new IllegalArgumentException("Kullanılan kilometre negatif olamaz.");
        }
        boolean exists = rentalRepository.existsById(rentalId);
        if (!exists) {
            throw new IllegalArgumentException("Kiralama bulunamadı: " + rentalId);
        }

        LocalDate effectiveDate = returnDate != null ? returnDate : LocalDate.now();
        String callSql = "CALL sp_calculate_late_and_km_fee(:rentalId, :returnDate, :usedKm)";
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("rentalId", rentalId)
                .addValue("returnDate", effectiveDate)
                .addValue("usedKm", usedKm);

        System.out.println("\n[SQL] " + callSql);
        System.out.println("[PARAMS] " + params.getValues());

        List<OverageCalculationResult> results = jdbc.query(callSql, params, (rs, rowNum) -> new OverageCalculationResult(
                rs.getInt("rental_id"),
                rs.getInt("late_days"),
                rs.getBigDecimal("late_fee"),
                rs.getInt("used_km"),
                rs.getObject("allowed_km", Integer.class),
                rs.getInt("over_km"),
                rs.getBigDecimal("km_overage_fee"),
                rs.getBigDecimal("new_total_price")
        ));

        if (results.isEmpty()) {
            throw new IllegalStateException("Stored Procedure sonuç döndürmedi.");
        }
        return results.get(0);
    }

    private boolean shouldInvokeOverageProcedure(Rental rental, LocalDate returnDate, Integer usedKm) {
        if (returnDate != null && rental.getEndDate() != null && returnDate.isAfter(rental.getEndDate())) {
            return true;
        }
        if (usedKm != null && usedKm > 0 && rental.getPackageId() != null) {
            Integer dailyKmLimit = jdbc.queryForObject(
                    "SELECT km_limit FROM rental_packages WHERE package_id = :pid",
                    new MapSqlParameterSource("pid", rental.getPackageId()),
                    Integer.class
            );
            if (dailyKmLimit != null) {
                long plannedDays = Math.max(1, ChronoUnit.DAYS.between(rental.getStartDate(), rental.getEndDate()));
                if (usedKm > dailyKmLimit * plannedDays) {
                    return true;
                }
            }
        }
        return false;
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
