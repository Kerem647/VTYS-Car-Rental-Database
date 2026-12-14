package com.example.carrental.repository;

import com.example.carrental.dto.VehicleView;
import com.example.carrental.model.Vehicle;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public interface VehicleRepository extends JpaRepository<Vehicle, Integer> {

    @Query(value = """
            SELECT
                v.vehicle_id    AS vehicleId,
                v.category_id   AS categoryId,
                c.name          AS categoryName,
                v.brand         AS brand,
                v.model         AS model,
                v.model_year    AS modelYear,
                v.license_plate AS licensePlate,
                v.daily_price   AS dailyPrice,
                v.status        AS status
            FROM vehicles v
            INNER JOIN vehicle_categories c ON v.category_id = c.category_id
            WHERE (:q IS NULL OR :q = '' OR
                   LOWER(v.brand) LIKE LOWER(CONCAT('%', :q, '%')) OR
                   LOWER(v.model) LIKE LOWER(CONCAT('%', :q, '%')) OR
                   LOWER(v.license_plate) LIKE LOWER(CONCAT('%', :q, '%')) OR
                   LOWER(c.name) LIKE LOWER(CONCAT('%', :q, '%')))
              AND (:category IS NULL OR :category = '' OR c.name = :category)
              AND (:brand IS NULL OR :brand = '' OR v.brand = :brand)
              AND (:minYear IS NULL OR v.model_year >= :minYear)
              AND (:maxYear IS NULL OR v.model_year <= :maxYear)
              AND (:minPrice IS NULL OR v.daily_price >= :minPrice)
              AND (:maxPrice IS NULL OR v.daily_price <= :maxPrice)
              AND (:status IS NULL OR :status = '' OR v.status = :status)
              AND (:onlyAvailable = FALSE OR (
                   v.status = 'AVAILABLE'
                   AND (
                       :startDate IS NULL OR :endDate IS NULL OR NOT EXISTS (
                           SELECT 1
                           FROM rentals r
                           WHERE r.vehicle_id = v.vehicle_id
                             AND r.rental_status = 'ACTIVE'
                             AND r.start_date < :endDate
                             AND r.end_date > :startDate
                       )
                   )
              ))
            ORDER BY
                CASE WHEN :sort = 'priceAsc'  THEN v.daily_price END ASC,
                CASE WHEN :sort = 'priceDesc' THEN v.daily_price END DESC,
                CASE WHEN :sort = 'yearDesc'  THEN v.model_year  END DESC,
                CASE WHEN :sort = 'yearAsc'   THEN v.model_year  END ASC,
                CASE WHEN :sort = 'modelAsc'  THEN CONCAT(v.brand, ' ', v.model) END ASC,
                v.vehicle_id ASC
            """, nativeQuery = true)
    List<VehicleView> filterVehicles(
            @Param("q") String q,
            @Param("category") String category,
            @Param("brand") String brand,
            @Param("minYear") Integer minYear,
            @Param("maxYear") Integer maxYear,
            @Param("minPrice") BigDecimal minPrice,
            @Param("maxPrice") BigDecimal maxPrice,
            @Param("status") String status,
            @Param("onlyAvailable") boolean onlyAvailable,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate,
            @Param("sort") String sort
    );

    @Query(value = "SELECT DISTINCT brand FROM vehicles ORDER BY brand ASC", nativeQuery = true)
    List<String> findDistinctBrands();

    @Query(value = "SELECT name FROM vehicle_categories ORDER BY name ASC", nativeQuery = true)
    List<String> findAllCategoryNames();
}
