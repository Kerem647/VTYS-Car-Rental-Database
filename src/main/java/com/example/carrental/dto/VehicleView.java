package com.example.carrental.dto;

import java.math.BigDecimal;

public record VehicleView (
    Integer vehicleId,
    Integer categoryId,
    String categoryName,
    String brand,
    String model,
    Integer modelYear,
    String licensePlate,
    BigDecimal dailyPrice,
    String status
){}
