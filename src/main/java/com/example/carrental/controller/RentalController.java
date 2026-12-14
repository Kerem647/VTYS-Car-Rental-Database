package com.example.carrental.controller;

import com.example.carrental.dto.CustomerRentalView;
import com.example.carrental.model.Rental;
import com.example.carrental.service.RentalService;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/rentals")
@CrossOrigin(origins = "*")
public class RentalController {

    private final RentalService rentalService;
    private final NamedParameterJdbcTemplate jdbc;

    public RentalController(RentalService rentalService, NamedParameterJdbcTemplate jdbc) {
        this.rentalService = rentalService;
        this.jdbc=jdbc;
    }

    @GetMapping
    public List<Rental> getRentals() {
        return rentalService.getAllRentals();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Rental createRental(@RequestBody Rental rental) {
        return rentalService.createRental(rental);
    }

    @PutMapping("/{id}")
    public Rental updateRental(@PathVariable Integer id, @RequestBody Rental rental) {
        return rentalService.updateRental(id, rental);
    }
    @GetMapping("/customer/{customerId}")
    public List<CustomerRentalView> getRentalsByCustomer(@PathVariable Integer customerId) {
        String sql = "SELECT r.rental_id, r.vehicle_id, v.brand, v.model, c.name AS categoryName, " +
                "v.license_plate, r.start_date, r.end_date, r.return_date, r.total_price, r.rental_status " +
                "FROM rentals r " +
                "INNER JOIN vehicles v ON r.vehicle_id = v.vehicle_id " +
                "INNER JOIN vehicle_categories c ON v.category_id = c.category_id " +
                "WHERE r.customer_id = :customerId " +
                "ORDER BY r.rental_id DESC";

        MapSqlParameterSource params = new MapSqlParameterSource("customerId", customerId);
        System.out.println("\n[SQL] " + sql);
        System.out.println("[PARAMS] " + params.getValues());

        return jdbc.query(sql, params, (rs, rowNum) -> new CustomerRentalView(
                rs.getInt("rental_id"),
                rs.getInt("vehicle_id"),
                rs.getString("brand"),
                rs.getString("model"),
                rs.getString("categoryName"),
                rs.getString("license_plate"),
                rs.getDate("start_date").toLocalDate(),
                rs.getDate("end_date").toLocalDate(),
                rs.getDate("return_date") != null ? rs.getDate("return_date").toLocalDate() : null,
                rs.getBigDecimal("total_price"),
                rs.getString("rental_status")
        ));
    }
}