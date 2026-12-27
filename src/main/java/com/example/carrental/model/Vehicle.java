package com.example.carrental.model;

import jakarta.persistence.*;
import jakarta.persistence.*;

import java.math.BigDecimal;

@Entity
@Table(name="vehicles")
public class Vehicle {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "vehicle_id")
    private Integer vehicleId;

    @Column(name = "category_id", nullable = false)
    private Integer categoryId;

    // Marka/model bilgisi normalizasyon gereği models + brands tablolarında
    @Column(name = "model_id", nullable = false)
    private Integer modelId;

    @Column(name = "model_year", nullable = false)
    private Integer modelYear;

    @Column(name = "license_plate", nullable = false, unique = true, length = 20)
    private String licensePlate;

    @Column(name = "daily_price", nullable = false, precision = 10, scale = 2)
    private BigDecimal dailyPrice;

    @Column(nullable = false, length = 20)
    private String status;

    @Column(name = "current_location_id", nullable = false)
    private Integer currentLocationId;

    // Getter ve Setter metotları
    public Integer getVehicleId() { return vehicleId; }
    public void setVehicleId(Integer vehicleId) { this.vehicleId = vehicleId; }

    public Integer getCategoryId() { return categoryId; }
    public void setCategoryId(Integer categoryId) { this.categoryId = categoryId; }

    public Integer getModelId() { return modelId; }
    public void setModelId(Integer modelId) { this.modelId = modelId; }

    public Integer getModelYear() { return modelYear; }
    public void setModelYear(Integer modelYear) { this.modelYear = modelYear; }

    public String getLicensePlate() { return licensePlate; }
    public void setLicensePlate(String licensePlate) { this.licensePlate = licensePlate; }

    public BigDecimal getDailyPrice() { return dailyPrice; }
    public void setDailyPrice(BigDecimal dailyPrice) { this.dailyPrice = dailyPrice; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public Integer getCurrentLocationId() { return currentLocationId; }
    public void setCurrentLocationId(Integer currentLocationId) { this.currentLocationId = currentLocationId; }
}
