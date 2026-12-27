package com.example.carrental.controller;

import com.example.carrental.dto.CustomerRentalView;
import com.example.carrental.dto.ReviewDtos.OverageCalculationRequest;
import com.example.carrental.dto.ReviewDtos.OverageCalculationResult;
import com.example.carrental.dto.ReviewDtos.ReturnWithReviewRequest;
import com.example.carrental.model.Rental;
import com.example.carrental.service.RentalService;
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
        this.jdbc = jdbc;
    }

    @GetMapping
    public List<Rental> getRentals() {
        return rentalService.getAllRentals();
    }

    // Yeni kiralama: POST /api/checkout (CheckoutController)

    @PutMapping("/{id}")
    public Rental updateRental(@PathVariable Integer id, @RequestBody Rental rental) {
        return rentalService.updateRental(id, rental);
    }

    @PostMapping("/{id}/return")
    public Rental returnRental(@PathVariable Integer id,
                               @RequestBody(required = false) ReturnWithReviewRequest req) {
        return rentalService.returnWithReview(id, req);
    }

    /** Gerekli olduğunda geç teslim ve KM aşım ücreti Stored Procedure'ünü doğrudan çağırır. */
    @PostMapping("/{id}/calculate-overage")
    public OverageCalculationResult calculateOverage(@PathVariable Integer id,
                                                     @RequestBody(required = false) OverageCalculationRequest req) {
        return rentalService.calculateAndApplyOverage(
                id,
                req != null ? req.returnDate() : null,
                req != null ? req.usedKm() : null
        );
    }

    @GetMapping("/customer/{customerId}")
    public List<CustomerRentalView> getRentalsByCustomer(@PathVariable Integer customerId) {
        String sql = "SELECT r.rental_id, r.vehicle_id, b.name AS brand, m.name AS model, c.name AS categoryName, " +
                "v.license_plate, r.start_date, r.end_date, r.return_date, r.total_price, r.rental_status, " +
                "p.name AS packageName, p.km_limit AS packageKmLimit, " +
                "lp.name AS pickupLocation, ld.name AS dropoffLocation, i.invoice_no, " +
                "rv.rating, rv.comment AS reviewComment, " +
                "r.used_km, r.late_fee, r.km_overage_fee " +
                "FROM rentals r " +
                "INNER JOIN vehicles v ON r.vehicle_id = v.vehicle_id " +
                "INNER JOIN models m ON v.model_id = m.model_id " +
                "INNER JOIN brands b ON m.brand_id = b.brand_id " +
                "INNER JOIN vehicle_categories c ON v.category_id = c.category_id " +
                "INNER JOIN rental_packages p ON r.package_id = p.package_id " +
                "INNER JOIN locations lp ON r.pickup_location_id = lp.location_id " +
                "INNER JOIN locations ld ON r.dropoff_location_id = ld.location_id " +
                "LEFT JOIN invoices i ON i.rental_id = r.rental_id " +
                "LEFT JOIN reviews rv ON rv.rental_id = r.rental_id " +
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
                rs.getString("rental_status"),
                rs.getString("packageName"),
                rs.getString("pickupLocation"),
                rs.getString("dropoffLocation"),
                rs.getString("invoice_no"),
                rs.getObject("rating", Integer.class),
                rs.getString("reviewComment"),
                rs.getObject("packageKmLimit", Integer.class),
                rs.getObject("used_km", Integer.class),
                rs.getBigDecimal("late_fee"),
                rs.getBigDecimal("km_overage_fee")
        ));
    }
}
