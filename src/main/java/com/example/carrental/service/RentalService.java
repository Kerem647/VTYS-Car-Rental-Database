package com.example.carrental.service;

import com.example.carrental.model.Rental;
import com.example.carrental.model.Vehicle;
import com.example.carrental.repository.RentalRepository;
import com.example.carrental.repository.VehicleRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.temporal.ChronoUnit;
import java.util.List;

@Service
public class RentalService {

    private final RentalRepository rentalRepository;
    private final VehicleRepository vehicleRepository;

    public RentalService(RentalRepository rentalRepository, VehicleRepository vehicleRepository) {
        this.rentalRepository = rentalRepository;
        this.vehicleRepository = vehicleRepository;
    }

    public List<Rental> getAllRentals() {
        return rentalRepository.findAll();
    }

    @Transactional
    public Rental createRental(Rental rental) {
        Vehicle vehicle = vehicleRepository.findById(rental.getVehicleId())
                .orElseThrow(() -> new IllegalArgumentException("Araç bulunamadı: " + rental.getVehicleId()));

        long days = ChronoUnit.DAYS.between(rental.getStartDate(), rental.getEndDate());
        if (days <= 0) {
            days = 1;
        }

        BigDecimal computedTotal = vehicle.getDailyPrice().multiply(BigDecimal.valueOf(days));
        rental.setTotalPrice(computedTotal);
        if (rental.getRentalStatus() == null || rental.getRentalStatus().isBlank()) {
            rental.setRentalStatus("ACTIVE");
        }

        vehicle.setStatus("RENTED");
        vehicleRepository.save(vehicle);

        return rentalRepository.save(rental);
    }

    @Transactional
    public Rental updateRental(Integer id, Rental updated) {
        Rental existing = rentalRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Kiralama bulunamadı: " + id));

        if (updated.getReturnDate() != null) {
            existing.setReturnDate(updated.getReturnDate());
        }
        if (updated.getRentalStatus() != null) {
            existing.setRentalStatus(updated.getRentalStatus());
            if ("RETURNED".equalsIgnoreCase(updated.getRentalStatus()) || "CANCELLED".equalsIgnoreCase(updated.getRentalStatus())) {
                vehicleRepository.findById(existing.getVehicleId()).ifPresent(v -> {
                    v.setStatus("AVAILABLE");
                    vehicleRepository.save(v);
                });
            }
        }
        if (updated.getTotalPrice() != null) {
            existing.setTotalPrice(updated.getTotalPrice());
        }

        return rentalRepository.save(existing);
    }
}