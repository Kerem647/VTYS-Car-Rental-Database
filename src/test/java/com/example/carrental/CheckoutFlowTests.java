package com.example.carrental;

import com.example.carrental.controller.*;
import com.example.carrental.dto.CheckoutDtos.*;
import com.example.carrental.dto.CustomerRentalView;
import com.example.carrental.dto.VehicleView;
import com.example.carrental.model.Rental;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
class CheckoutFlowTests {

    @Autowired private CatalogController catalogController;
    @Autowired private VehicleController vehicleController;
    @Autowired private CheckoutController checkoutController;
    @Autowired private InvoiceController invoiceController;
    @Autowired private RentalController rentalController;
    @Autowired private NamedParameterJdbcTemplate jdbc;

    @Test
    void fullCheckoutInvoiceAndOneWayReturnFlow() throws Exception {
        // 1) Katalog ve araç listesi kontrolü
        List<LocationOption> locations = catalogController.locations();
        List<PackageOption> packages = catalogController.packages();
        List<ExtraOption> extras = catalogController.extras();
        assertTrue(locations.size() >= 6, "En az 6 şube olmalı");
        assertEquals(3, packages.size(), "3 kiralama paketi olmalı");
        assertFalse(extras.isEmpty(), "Ekstra hizmetler dolu olmalı");

        List<VehicleView> vehicles = vehicleController.getVehicles(
                null, null, null, null, null, null, null, "AVAILABLE", false, null, null, "default", null);
        assertFalse(vehicles.isEmpty(), "En az bir müsait araç bulunmalı");
        VehicleView vehicle = vehicles.get(0);
        assertNotNull(vehicle.locationId());
        assertNotNull(vehicle.features());

        // Aracın bulunduğu şehirden farklı bir şehirdeki şubeyi seç (one-way +500 TL testi)
        LocationOption differentCityLoc = locations.stream()
                .filter(l -> !l.cityName().equals(vehicle.cityName()))
                .findFirst().orElseThrow();
        PackageOption comfortPkg = packages.stream()
                .filter(p -> "Konfor".equals(p.name()))
                .findFirst().orElse(packages.get(0));
        ExtraOption extra = extras.get(0);

        Integer customerId = jdbc.queryForObject("SELECT customer_id FROM customers LIMIT 1", Map.of(), Integer.class);
        assertNotNull(customerId);

        LocalDate start = LocalDate.now().plusDays(10);
        LocalDate end = start.plusDays(3);

        // 2) Fiyat teklifi (quote) doğrulama
        Quote quote = checkoutController.quote(new QuoteRequest(
                vehicle.vehicleId(), start, end, differentCityLoc.locationId(),
                comfortPkg.packageId(), List.of(new ExtraSelection(extra.serviceId(), 2))
        ));
        assertEquals(3, quote.days());
        assertTrue(quote.lines().stream().anyMatch(l -> l.label().contains("Farklı şehre bırakma")),
                "Farklı şehir için one-way ücreti eklenmeli");
        assertEquals(0, quote.subtotal().add(quote.taxAmount()).compareTo(quote.total()));

        // 3) Geçersiz kart (Luhn hatası) ve geçmiş SKT reddedilmeli
        assertThrows(IllegalArgumentException.class, () -> checkoutController.checkout(new CheckoutRequest(
                customerId, vehicle.vehicleId(), start, end, differentCityLoc.locationId(),
                comfortPkg.packageId(), List.of(),
                new CardInfo("KEREM TEST", "4111111111111112", 12, start.getYear() + 2, "123")
        )));
        assertThrows(IllegalArgumentException.class, () -> checkoutController.checkout(new CheckoutRequest(
                customerId, vehicle.vehicleId(), start, end, differentCityLoc.locationId(),
                comfortPkg.packageId(), List.of(),
                new CardInfo("KEREM TEST", "4111111111111111", 1, 2023, "123")
        )));

        // 4) Geçerli kart ile satın alma / kiralama
        CheckoutResult res = checkoutController.checkout(new CheckoutRequest(
                customerId, vehicle.vehicleId(), start, end, differentCityLoc.locationId(),
                comfortPkg.packageId(), List.of(new ExtraSelection(extra.serviceId(), 2)),
                new CardInfo("KEREM TEST", "4111 1111 1111 1111", 12, start.getYear() + 2, "123")
        ));
        assertNotNull(res.rentalId());
        assertTrue(res.invoiceNo().startsWith("INV-"));
        assertEquals("VISA", res.cardBrand());
        assertEquals("1111", res.cardLast4());
        assertEquals(0, quote.total().compareTo(res.total()));

        // Veritabanında tam kart numarası tutulmadığını doğrula
        Map<String, Object> payRow = jdbc.queryForMap(
                "SELECT card_last4, card_brand, amount FROM payments WHERE rental_id = :r",
                new MapSqlParameterSource("r", res.rentalId()));
        assertEquals("1111", payRow.get("card_last4"));
        assertEquals("VISA", payRow.get("card_brand"));
        assertEquals(0, quote.total().compareTo((BigDecimal) payRow.get("amount")));

        // 5) Aynı tarihlerde çakışan kiralama engellenmeli
        assertThrows(IllegalStateException.class, () -> checkoutController.checkout(new CheckoutRequest(
                customerId, vehicle.vehicleId(), start.plusDays(1), end.plusDays(1), differentCityLoc.locationId(),
                comfortPkg.packageId(), List.of(),
                new CardInfo("KEREM TEST", "4111111111111111", 12, start.getYear() + 2, "123")
        )));

        // 6) Fatura PDF export testi
        ResponseEntity<?> pdfResp = invoiceController.pdf(res.rentalId());
        assertEquals(200, pdfResp.getStatusCode().value());
        byte[] pdfBytes = (byte[]) pdfResp.getBody();
        assertNotNull(pdfBytes);
        assertTrue(pdfBytes.length > 500, "PDF boyutu anlamlı olmalı");
        String header = new String(pdfBytes, 0, 5, StandardCharsets.US_ASCII);
        assertEquals("%PDF-", header, "Geçerli PDF başlığı dönmeli");

        // 7) Müşteri kiralama geçmişi görünümünde paket, lokasyon ve fatura no yer almalı
        List<CustomerRentalView> myRentals = rentalController.getRentalsByCustomer(customerId);
        assertTrue(myRentals.stream().anyMatch(r ->
                r.rentalId().equals(res.rentalId())
                        && res.invoiceNo().equals(r.invoiceNo())
                        && comfortPkg.name().equals(r.packageName())));

        // 8) Araç iade edildiğinde konumu bırakma şubesine güncellenmeli
        Rental returnUpdate = new Rental();
        returnUpdate.setReturnDate(LocalDate.now());
        returnUpdate.setRentalStatus("RETURNED");
        rentalController.updateRental(res.rentalId(), returnUpdate);

        Integer updatedLocationId = jdbc.queryForObject(
                "SELECT current_location_id FROM vehicles WHERE vehicle_id = :v",
                new MapSqlParameterSource("v", vehicle.vehicleId()), Integer.class);
        assertEquals(differentCityLoc.locationId(), updatedLocationId,
                "İade sonrası aracın güncel lokasyonu bırakma lokasyonuna geçmeli");
    }
}
