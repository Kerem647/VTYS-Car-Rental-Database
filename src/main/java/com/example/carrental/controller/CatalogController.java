package com.example.carrental.controller;

import com.example.carrental.dto.CheckoutDtos.ExtraOption;
import com.example.carrental.dto.CheckoutDtos.LocationOption;
import com.example.carrental.dto.CheckoutDtos.PackageOption;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api")
@CrossOrigin(origins = "*")
public class CatalogController {

    private final NamedParameterJdbcTemplate jdbc;

    public CatalogController(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @GetMapping("/locations")
    public List<LocationOption> locations() {
        String sql = "SELECT l.location_id, l.name, c.name AS city, l.address, l.phone " +
                "FROM locations l INNER JOIN cities c ON c.city_id = l.city_id ORDER BY c.name, l.name";
        System.out.println("\n[SQL] " + sql);
        return jdbc.query(sql, (rs, i) -> new LocationOption(
                rs.getInt("location_id"), rs.getString("name"), rs.getString("city"),
                rs.getString("address"), rs.getString("phone")));
    }

    @GetMapping("/packages")
    public List<PackageOption> packages() {
        String sql = "SELECT * FROM rental_packages ORDER BY daily_fee ASC";
        System.out.println("\n[SQL] " + sql);
        return jdbc.query(sql, (rs, i) -> new PackageOption(
                rs.getInt("package_id"), rs.getString("name"), rs.getString("description"),
                rs.getBigDecimal("daily_fee"), (Integer) rs.getObject("km_limit"),
                rs.getString("insurance_level")));
    }

    @GetMapping("/extras")
    public List<ExtraOption> extras() {
        String sql = "SELECT * FROM extra_services ORDER BY name ASC";
        System.out.println("\n[SQL] " + sql);
        return jdbc.query(sql, (rs, i) -> new ExtraOption(
                rs.getInt("service_id"), rs.getString("name"), rs.getBigDecimal("daily_price")));
    }
}
