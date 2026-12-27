package com.example.carrental.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/** İade, değerlendirme, aşım hesabı ve hızlı araç güncelleme istek/yanıt tipleri. */
public final class ReviewDtos {
    private ReviewDtos() {}

    public record ReturnWithReviewRequest(
            LocalDate returnDate,
            Integer rating,
            String comment,
            Integer usedKm
    ) {
        public ReturnWithReviewRequest(LocalDate returnDate, Integer rating, String comment) {
            this(returnDate, rating, comment, null);
        }
    }

    public record OverageCalculationRequest(
            LocalDate returnDate,
            Integer usedKm
    ) {}

    public record OverageCalculationResult(
            Integer rentalId,
            Integer lateDays,
            BigDecimal lateFee,
            Integer usedKm,
            Integer allowedKm,
            Integer overKm,
            BigDecimal kmOverageFee,
            BigDecimal newTotalPrice
    ) {}

    public record CreateReviewRequest(
            Integer rentalId,
            Integer customerId,
            Integer rating,
            String comment
    ) {}

    public record ReviewView(
            Integer reviewId,
            Integer rentalId,
            Integer vehicleId,
            String customerName,
            Integer rating,
            String comment,
            LocalDateTime createdAt
    ) {}

    public record VehicleQuickUpdateRequest(
            BigDecimal dailyPrice,
            String status,
            Integer locationId
    ) {}
}
