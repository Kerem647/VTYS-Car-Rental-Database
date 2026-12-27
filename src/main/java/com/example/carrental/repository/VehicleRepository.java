package com.example.carrental.repository;

import com.example.carrental.model.Vehicle;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface VehicleRepository extends JpaRepository<Vehicle, Integer> {

    // Filtreleme VehicleSearchRepository (dinamik SQL) üzerinden yapılır.

    @Query(value = "SELECT name FROM brands ORDER BY name ASC", nativeQuery = true)
    List<String> findDistinctBrands();

    @Query(value = "SELECT name FROM vehicle_categories ORDER BY name ASC", nativeQuery = true)
    List<String> findAllCategoryNames();
}
