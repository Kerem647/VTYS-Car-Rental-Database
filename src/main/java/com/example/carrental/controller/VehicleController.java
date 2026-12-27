package com.example.carrental.controller;

import com.example.carrental.dto.CategoryOption;
import com.example.carrental.dto.ReviewDtos.VehicleQuickUpdateRequest;
import com.example.carrental.dto.VehicleRequest;
import com.example.carrental.dto.VehicleView;
import com.example.carrental.model.Vehicle;
import com.example.carrental.repository.VehicleRepository;
import com.example.carrental.repository.VehicleSearchRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@RestController
@RequestMapping("/api/vehicles")
@CrossOrigin(origins = "*")
public class VehicleController {

    private static final Set<String> ALLOWED_STATUSES = Set.of("AVAILABLE", "RENTED", "MAINTENANCE");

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
            @RequestParam(defaultValue = "default") String sort,
            @RequestParam(required = false) Integer locationId) {
        return vehicleSearchRepository.filterVehicles(
                q, category, brand, minYear, maxYear,
                minPrice, maxPrice, status, onlyAvailable,
                startDate, endDate, sort, locationId
        );
    }

    @GetMapping("/recommended")
    public List<VehicleView> getRecommendedVehicles(@RequestParam(defaultValue = "4") int limit) {
        return vehicleSearchRepository.findTopRatedVehicles(limit);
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
    @Transactional
    public Vehicle createVehicle(@RequestBody VehicleRequest req) {
        Vehicle vehicle = new Vehicle();
        apply(vehicle, req);
        if (vehicle.getStatus() == null || vehicle.getStatus().isBlank()) {
            vehicle.setStatus("AVAILABLE");
        }
        return vehicleRepository.save(vehicle);
    }

    @PutMapping("/{id}")
    @Transactional
    public Vehicle updateVehicle(@PathVariable Integer id, @RequestBody VehicleRequest req) {
        Vehicle existing = vehicleRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Araç bulunamadı: " + id));
        apply(existing, req);
        return vehicleRepository.save(existing);
    }

    @PatchMapping("/{id}/quick-update")
    @Transactional
    public Vehicle quickUpdateVehicle(@PathVariable Integer id, @RequestBody VehicleQuickUpdateRequest req) {
        Vehicle existing = vehicleRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Araç bulunamadı: " + id));
        if (req == null) {
            throw new IllegalArgumentException("Güncelleme bilgisi eksik.");
        }
        if (req.dailyPrice() != null) {
            if (req.dailyPrice().compareTo(BigDecimal.ZERO) <= 0) {
                throw new IllegalArgumentException("Günlük fiyat 0'dan büyük olmalıdır.");
            }
            existing.setDailyPrice(req.dailyPrice());
        }
        if (req.status() != null) {
            String normalizedStatus = req.status().trim().toUpperCase(Locale.ROOT);
            if (!ALLOWED_STATUSES.contains(normalizedStatus)) {
                throw new IllegalArgumentException("Geçersiz araç durumu. İzin verilen değerler: AVAILABLE, RENTED, MAINTENANCE.");
            }
            existing.setStatus(normalizedStatus);
        }
        if (req.locationId() != null) {
            if (!vehicleSearchRepository.locationExists(req.locationId())) {
                throw new IllegalArgumentException("Lokasyon bulunamadı: " + req.locationId());
            }
            existing.setCurrentLocationId(req.locationId());
        }
        return vehicleRepository.saveAndFlush(existing);
    }

    private void apply(Vehicle v, VehicleRequest req) {
        if (req.brand() == null || req.brand().isBlank() || req.model() == null || req.model().isBlank()) {
            throw new IllegalArgumentException("Marka ve model zorunludur.");
        }
        if (req.locationId() == null) {
            throw new IllegalArgumentException("Lokasyon zorunludur.");
        }
        v.setCategoryId(req.categoryId());
        v.setModelId(vehicleSearchRepository.resolveModelId(req.brand(), req.model()));
        v.setModelYear(req.modelYear());
        v.setLicensePlate(req.licensePlate());
        v.setDailyPrice(req.dailyPrice());
        v.setStatus(req.status());
        v.setCurrentLocationId(req.locationId());
    }

    @GetMapping("/categories-full")
    public List<CategoryOption> getCategoriesFull() {
        return vehicleSearchRepository.findAllCategoriesWithId();
    }

    @DeleteMapping("/{id}")
    @Transactional
    public ResponseEntity<?> deleteVehicle(@PathVariable Integer id) {
        if (vehicleSearchRepository.isCurrentlyRented(id)) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body("Bu araç şu anda kirada olduğu için silinemez. Önce iade edilmesi gerekir.");
        }

        int deleted;
        try {
            deleted = vehicleSearchRepository.deleteVehicleById(id);
        } catch (DataIntegrityViolationException e) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body("Araç ilişkili kayıtlar nedeniyle silinemedi: " + e.getMostSpecificCause().getMessage());
        }
        if (deleted == 0) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body("Araç bulunamadı: " + id);
        }
        return ResponseEntity.noContent().build();
    }
}