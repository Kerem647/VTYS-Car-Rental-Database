package com.example.carrental.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** Admin denetim kayıtları ve ileri düzey SQL rapor yanıt tipleri. */
public final class AdminReportDtos {
    private AdminReportDtos() {}

    public record AuditLogEntry(
            Integer logId,
            String tableName,
            Integer recordId,
            String action,
            String oldValue,
            String newValue,
            LocalDateTime changedAt
    ) {}

    public record DashboardSummary(
            BigDecimal totalRevenue,
            long totalRentals,
            long activeRentals,
            long returnedRentals,
            long totalVehicles,
            long totalCustomers,
            Double avgRating,
            long totalReviews,
            long totalAuditLogs
    ) {}

    public record ReportResponse<T>(
            String title,
            String sqlTechnique,
            String sqlQuery,
            List<T> rows
    ) {}

    public record BranchRevenueRow(
            String cityName,
            String branchName,
            long rentalCount,
            BigDecimal totalRevenue,
            BigDecimal avgRentalPrice,
            @JsonProperty("isCitySubtotal") boolean isCitySubtotal,
            @JsonProperty("isGrandTotal") boolean isGrandTotal
    ) {}

    public record MonthlyRevenueRow(
            String monthKey,
            long rentalCount,
            BigDecimal revenue,
            BigDecimal previousRevenue,
            Double growthPercent,
            BigDecimal cumulativeRevenue
    ) {}

    public record TopVehicleRow(
            Integer vehicleId,
            String brand,
            String model,
            Integer modelYear,
            String licensePlate,
            String categoryName,
            String locationName,
            String cityName,
            BigDecimal dailyPrice,
            String status,
            long rentalCount,
            BigDecimal totalRevenue,
            Double avgRating,
            long reviewCount
    ) {}

    public record LoyalCustomerRow(
            int rank,
            Integer customerId,
            String fullName,
            String email,
            String phone,
            long rentalCount,
            BigDecimal totalSpent,
            BigDecimal avgSpent,
            long reviewCount,
            Double avgRatingGiven,
            LocalDate lastRentalDate
    ) {}
}
