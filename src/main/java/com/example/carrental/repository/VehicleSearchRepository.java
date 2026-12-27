package com.example.carrental.repository;

import com.example.carrental.dto.CategoryOption;
import com.example.carrental.dto.VehicleView;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Repository
public class VehicleSearchRepository {

    private final NamedParameterJdbcTemplate jdbc;

    public VehicleSearchRepository(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<VehicleView> filterVehicles(
            String q, String category, String brand,
            Integer minYear, Integer maxYear,
            BigDecimal minPrice, BigDecimal maxPrice,
            String status, boolean onlyAvailable,
            LocalDate startDate, LocalDate endDate,
            String sort, Integer locationId) {

        StringBuilder sql = new StringBuilder(
                "SELECT v.*, c.name AS categoryName, b.name AS brand, m.name AS model, " +
                        "m.fuel_type, m.transmission, l.name AS locationName, ci.name AS cityName, " +
                        "(SELECT GROUP_CONCAT(f.name ORDER BY f.name SEPARATOR '|') FROM vehicle_features vf " +
                        " JOIN features f ON f.feature_id = vf.feature_id WHERE vf.vehicle_id = v.vehicle_id) AS featureList, " +
                        "COALESCE(vr.review_count, 0) AS reviewCount, vr.avg_rating AS avgRating " +
                        "FROM vehicles v " +
                        "INNER JOIN vehicle_categories c ON v.category_id = c.category_id " +
                        "INNER JOIN models m ON v.model_id = m.model_id " +
                        "INNER JOIN brands b ON m.brand_id = b.brand_id " +
                        "INNER JOIN locations l ON v.current_location_id = l.location_id " +
                        "INNER JOIN cities ci ON l.city_id = ci.city_id " +
                        "LEFT JOIN vw_vehicle_ratings vr ON vr.vehicle_id = v.vehicle_id"
        );

        List<String> conditions = new ArrayList<>();
        MapSqlParameterSource params = new MapSqlParameterSource();

        if (q != null && !q.isBlank()) {
            conditions.add("(LOWER(b.name) LIKE :q OR LOWER(m.name) LIKE :q OR LOWER(v.license_plate) LIKE :q OR LOWER(c.name) LIKE :q OR LOWER(l.name) LIKE :q OR LOWER(ci.name) LIKE :q)");
            params.addValue("q", "%" + q.toLowerCase() + "%");
        }
        if (category != null && !category.isBlank()) {
            conditions.add("c.name = :category");
            params.addValue("category", category);
        }
        if (brand != null && !brand.isBlank()) {
            conditions.add("b.name = :brand");
            params.addValue("brand", brand);
        }
        if (locationId != null) {
            conditions.add("v.current_location_id = :locationId");
            params.addValue("locationId", locationId);
        }
        if (minYear != null) {
            conditions.add("v.model_year >= :minYear");
            params.addValue("minYear", minYear);
        }
        if (maxYear != null) {
            conditions.add("v.model_year <= :maxYear");
            params.addValue("maxYear", maxYear);
        }
        if (minPrice != null) {
            conditions.add("v.daily_price >= :minPrice");
            params.addValue("minPrice", minPrice);
        }
        if (maxPrice != null) {
            conditions.add("v.daily_price <= :maxPrice");
            params.addValue("maxPrice", maxPrice);
        }
        if (status != null && !status.isBlank()) {
            conditions.add("v.status = :status");
            params.addValue("status", status);
        }
        if (onlyAvailable) {
            conditions.add("v.status = 'AVAILABLE'");
            if (startDate != null && endDate != null) {
                conditions.add("NOT EXISTS (SELECT 1 FROM rentals r WHERE r.vehicle_id = v.vehicle_id AND r.rental_status = 'ACTIVE' AND r.start_date < :endDate AND r.end_date > :startDate)");
                params.addValue("startDate", startDate);
                params.addValue("endDate", endDate);
            }
        }

        if (!conditions.isEmpty()) {
            sql.append(" WHERE ").append(String.join(" AND ", conditions));
        }

        String orderBy = switch (sort == null ? "default" : sort) {
            case "priceAsc"   -> "v.daily_price ASC";
            case "priceDesc"  -> "v.daily_price DESC";
            case "yearDesc"   -> "v.model_year DESC";
            case "yearAsc"    -> "v.model_year ASC";
            case "modelAsc"   -> "b.name ASC, m.name ASC";
            case "ratingDesc" -> "COALESCE(vr.avg_rating, 0) DESC, COALESCE(vr.review_count, 0) DESC, v.vehicle_id ASC";
            default           -> "v.vehicle_id ASC";
        };
        sql.append(" ORDER BY ").append(orderBy);

        System.out.println("\n[SQL] " + sql);
        if (!params.getValues().isEmpty()) {
            System.out.println("[PARAMS] " + params.getValues());
        }

        return jdbc.query(sql.toString(), params, (rs, rowNum) -> {
            String featureList = rs.getString("featureList");
            List<String> features = (featureList == null || featureList.isBlank())
                    ? List.of() : List.of(featureList.split("\\|"));
            Object avgObj = rs.getObject("avgRating");
            Double avgRating = avgObj == null ? null : ((Number) avgObj).doubleValue();
            Integer reviewCount = rs.getInt("reviewCount");
            return new VehicleView(
                    rs.getInt("vehicle_id"),
                    rs.getInt("category_id"),
                    rs.getString("categoryName"),
                    rs.getString("brand"),
                    rs.getString("model"),
                    rs.getInt("model_year"),
                    rs.getString("license_plate"),
                    rs.getBigDecimal("daily_price"),
                    rs.getString("status"),
                    rs.getString("fuel_type"),
                    rs.getString("transmission"),
                    rs.getInt("current_location_id"),
                    rs.getString("locationName"),
                    rs.getString("cityName"),
                    features,
                    avgRating,
                    reviewCount
            );
        });
    }

    /** En iyi değerlendirme puanına sahip ilk N aracı döndürür (varsayılan 4). */
    public List<VehicleView> findTopRatedVehicles(int limit) {
        int safeLimit = Math.max(1, Math.min(limit, 20));
        String sql = "SELECT v.*, c.name AS categoryName, b.name AS brand, m.name AS model, " +
                "m.fuel_type, m.transmission, l.name AS locationName, ci.name AS cityName, " +
                "(SELECT GROUP_CONCAT(f.name ORDER BY f.name SEPARATOR '|') FROM vehicle_features vf " +
                " JOIN features f ON f.feature_id = vf.feature_id WHERE vf.vehicle_id = v.vehicle_id) AS featureList, " +
                "COALESCE(vr.review_count, 0) AS reviewCount, vr.avg_rating AS avgRating " +
                "FROM vehicles v " +
                "INNER JOIN vehicle_categories c ON v.category_id = c.category_id " +
                "INNER JOIN models m ON v.model_id = m.model_id " +
                "INNER JOIN brands b ON m.brand_id = b.brand_id " +
                "INNER JOIN locations l ON v.current_location_id = l.location_id " +
                "INNER JOIN cities ci ON l.city_id = ci.city_id " +
                "LEFT JOIN vw_vehicle_ratings vr ON vr.vehicle_id = v.vehicle_id " +
                "ORDER BY COALESCE(vr.avg_rating, 0) DESC, " +
                "         COALESCE(vr.review_count, 0) DESC, " +
                "         (CASE WHEN v.status = 'AVAILABLE' THEN 0 ELSE 1 END) ASC, " +
                "         v.vehicle_id ASC " +
                "LIMIT :limit";

        MapSqlParameterSource params = new MapSqlParameterSource("limit", safeLimit);
        System.out.println("\n[SQL] " + sql);
        System.out.println("[PARAMS] " + params.getValues());

        return jdbc.query(sql, params, (rs, rowNum) -> {
            String featureList = rs.getString("featureList");
            List<String> features = (featureList == null || featureList.isBlank())
                    ? List.of() : List.of(featureList.split("\\|"));
            Object avgObj = rs.getObject("avgRating");
            Double avgRating = avgObj == null ? null : ((Number) avgObj).doubleValue();
            Integer reviewCount = rs.getInt("reviewCount");
            return new VehicleView(
                    rs.getInt("vehicle_id"),
                    rs.getInt("category_id"),
                    rs.getString("categoryName"),
                    rs.getString("brand"),
                    rs.getString("model"),
                    rs.getInt("model_year"),
                    rs.getString("license_plate"),
                    rs.getBigDecimal("daily_price"),
                    rs.getString("status"),
                    rs.getString("fuel_type"),
                    rs.getString("transmission"),
                    rs.getInt("current_location_id"),
                    rs.getString("locationName"),
                    rs.getString("cityName"),
                    features,
                    avgRating,
                    reviewCount
            );
        });
    }
    public List<CategoryOption> findAllCategoriesWithId() {
        String sql = "SELECT category_id, name FROM vehicle_categories ORDER BY name ASC";
        return jdbc.query(sql, (rs, rowNum) -> new CategoryOption(
                rs.getInt("category_id"),
                rs.getString("name")
        ));
    }

    public int deleteVehicleById(Integer vehicleId) {
        String sql = "DELETE FROM vehicles WHERE vehicle_id = :id";
        MapSqlParameterSource params = new MapSqlParameterSource("id", vehicleId);
        System.out.println("\n[SQL] " + sql);
        System.out.println("[PARAMS] " + params.getValues());
        return jdbc.update(sql, params);
    }
    public boolean isCurrentlyRented(Integer vehicleId) {
        String sql = "SELECT EXISTS (" +
                "SELECT 1 FROM vehicles WHERE vehicle_id = :id AND status = 'RENTED' " +
                "UNION " +
                "SELECT 1 FROM rentals WHERE vehicle_id = :id AND rental_status = 'ACTIVE'" +
                ")";
        MapSqlParameterSource params = new MapSqlParameterSource("id", vehicleId);
        System.out.println("\n[SQL] " + sql);
        System.out.println("[PARAMS] " + params.getValues());
        Integer result = jdbc.queryForObject(sql, params, Integer.class);
        return result != null && result == 1;
    }

    /** Marka + model adından model_id bulur; yoksa brands/models tablolarına ekler. */
    public Integer resolveModelId(String brandName, String modelName) {
        String brand = brandName.trim();
        String model = modelName.trim();
        MapSqlParameterSource p = new MapSqlParameterSource()
                .addValue("brand", brand).addValue("model", model);

        jdbc.update("INSERT IGNORE INTO brands (name) VALUES (:brand)", p);
        jdbc.update("INSERT IGNORE INTO models (brand_id, name) " +
                "SELECT brand_id, :model FROM brands WHERE name = :brand", p);
        return jdbc.queryForObject(
                "SELECT m.model_id FROM models m JOIN brands b ON b.brand_id = m.brand_id " +
                        "WHERE b.name = :brand AND m.name = :model", p, Integer.class);
    }

    public boolean locationExists(Integer locationId) {
        Integer count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM locations WHERE location_id = :id",
                new MapSqlParameterSource("id", locationId),
                Integer.class
        );
        return count != null && count > 0;
    }
}