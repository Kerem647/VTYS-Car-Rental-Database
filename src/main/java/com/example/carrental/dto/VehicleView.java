package com.example.carrental.dto;

import java.math.BigDecimal;
import java.util.List;

public record VehicleView (
    Integer vehicleId,
    Integer categoryId,
    String categoryName,
    String brand,
    String model,
    Integer modelYear,
    String licensePlate,
    BigDecimal dailyPrice,
    String status,
    String fuelType,
    String transmission,
    Integer locationId,
    String locationName,
    String cityName,
    List<String> features,
    Double avgRating,
    Integer reviewCount
){}
