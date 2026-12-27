package com.example.carrental.dto;

import java.math.BigDecimal;

/** Admin araç ekleme/güncelleme isteği. Marka/model adları sunucuda model_id'ye çevrilir. */
public record VehicleRequest(
        Integer categoryId,
        String brand,
        String model,
        Integer modelYear,
        String licensePlate,
        BigDecimal dailyPrice,
        String status,
        Integer locationId
) {}
