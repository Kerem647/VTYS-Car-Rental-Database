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
            String sort) {

        StringBuilder sql = new StringBuilder(
                "SELECT v.*, c.name AS categoryName " +
                        "FROM vehicles v " +
                        "INNER JOIN vehicle_categories c ON v.category_id = c.category_id"
        );

        List<String> conditions = new ArrayList<>();
        MapSqlParameterSource params = new MapSqlParameterSource();

        if (q != null && !q.isBlank()) {
            conditions.add("(LOWER(v.brand) LIKE :q OR LOWER(v.model) LIKE :q OR LOWER(v.license_plate) LIKE :q OR LOWER(c.name) LIKE :q)");
            params.addValue("q", "%" + q.toLowerCase() + "%");
        }
        if (category != null && !category.isBlank()) {
            conditions.add("c.name = :category");
            params.addValue("category", category);
        }
        if (brand != null && !brand.isBlank()) {
            conditions.add("v.brand = :brand");
            params.addValue("brand", brand);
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
            case "priceAsc"  -> "v.daily_price ASC";
            case "priceDesc" -> "v.daily_price DESC";
            case "yearDesc"  -> "v.model_year DESC";
            case "yearAsc"   -> "v.model_year ASC";
            case "modelAsc"  -> "v.brand ASC, v.model ASC";
            default          -> "v.vehicle_id ASC";
        };
        sql.append(" ORDER BY ").append(orderBy);

        System.out.println("\n[SQL] " + sql);
        if (!params.getValues().isEmpty()) {
            System.out.println("[PARAMS] " + params.getValues());
        }

        return jdbc.query(sql.toString(), params, (rs, rowNum) -> new VehicleView(
                rs.getInt("vehicle_id"),
                rs.getInt("category_id"),
                rs.getString("categoryName"),
                rs.getString("brand"),
                rs.getString("model"),
                rs.getInt("model_year"),
                rs.getString("license_plate"),
                rs.getBigDecimal("daily_price"),
                rs.getString("status")
        ));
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
}