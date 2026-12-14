package com.example.carrental.controller;

import com.example.carrental.dto.CategoryOption;
import com.example.carrental.dto.VehicleView;
import com.example.carrental.model.Vehicle;
import com.example.carrental.repository.VehicleRepository;
import com.example.carrental.repository.VehicleSearchRepository;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/vehicles")
@CrossOrigin(origins = "*")
public class VehicleController {

    private final VehicleRepository vehicleRepository;
    private final VehicleSearchRepository vehicleSearchRepository;

    public VehicleController(VehicleRepository vehicleRepository,  VehicleSearchRepository vehicleSearchRepository) {
        this.vehicleRepository = vehicleRepository;
        this.vehicleSearchRepository = vehicleSearchRepository;
    }

    @GetMapping
    public List<VehicleView> getVehicles(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String brand,
            @RequestParam(required = false) Integer minYear,
            @RequestParam(required = false) Integer maxYear,
            @RequestParam(required = false) BigDecimal minPrice,
            @RequestParam(required = false) BigDecimal maxPrice,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "false") boolean onlyAvailable,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam(defaultValue = "default") String sort) {
        return vehicleSearchRepository.filterVehicles(
                q, category, brand, minYear, maxYear,
                minPrice, maxPrice, status, onlyAvailable,
                startDate, endDate, sort
        );
    }

    @GetMapping("/brands")
    public List<String> getBrands() {
        return vehicleRepository.findDistinctBrands();
    }

    @GetMapping("/categories")
    public List<String> getCategories() {
        return vehicleRepository.findAllCategoryNames();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Vehicle createVehicle(@RequestBody Vehicle vehicle) {
        if (vehicle.getStatus() == null || vehicle.getStatus().isBlank()) {
            vehicle.setStatus("AVAILABLE");
        }
        return vehicleRepository.save(vehicle);
    }

    @PutMapping("/{id}")
    public Vehicle updateVehicle(@PathVariable Integer id, @RequestBody Vehicle updated) {
        Vehicle existing = vehicleRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Araç bulunamadı: " + id));

        existing.setCategoryId(updated.getCategoryId());
        existing.setBrand(updated.getBrand());
        existing.setModel(updated.getModel());
        existing.setModelYear(updated.getModelYear());
        existing.setLicensePlate(updated.getLicensePlate());
        existing.setDailyPrice(updated.getDailyPrice());
        existing.setStatus(updated.getStatus());

        return vehicleRepository.save(existing);
    }
    @GetMapping("/categories-full")
    public List<CategoryOption> getCategoriesFull() {
        return vehicleSearchRepository.findAllCategoriesWithId();
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<?> deleteVehicle(@PathVariable Integer id) {
        if (vehicleSearchRepository.isCurrentlyRented(id)) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body("Bu araç şu anda kirada olduğu için silinemez. Önce iade edilmesi gerekir.");
        }

        int deleted = vehicleSearchRepository.deleteVehicleById(id);
        if (deleted == 0) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body("Araç bulunamadı: " + id);
        }
        return ResponseEntity.noContent().build();
    }
}