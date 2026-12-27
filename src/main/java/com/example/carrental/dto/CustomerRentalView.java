package com.example.carrental.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

public record CustomerRentalView(
        Integer rentalId,
        Integer vehicleId,
        String brand,
        String model,
        String categoryName,
        String licensePlate,
        LocalDate startDate,
        LocalDate endDate,
        LocalDate returnDate,
        BigDecimal totalPrice,
        String rentalStatus,
        String packageName,
        String pickupLocation,
        String dropoffLocation,
        String invoiceNo,
        Integer rating,
        String reviewComment,
        Integer packageKmLimit,
        Integer usedKm,
        BigDecimal lateFee,
        BigDecimal kmOverageFee
) {}
