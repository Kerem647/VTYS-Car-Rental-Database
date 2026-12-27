package com.example.carrental;

import com.example.carrental.controller.*;
import com.example.carrental.dto.AdminReportDtos.*;
import com.example.carrental.dto.CheckoutDtos.*;
import com.example.carrental.dto.CustomerRentalView;
import com.example.carrental.dto.ReviewDtos.*;
import com.example.carrental.dto.VehicleRequest;
import com.example.carrental.dto.VehicleView;
import com.example.carrental.model.Rental;
import com.example.carrental.model.Vehicle;
import com.example.carrental.monitor.SqlLogStore;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@Transactional
class NewFeaturesTests {

    @Autowired private WebApplicationContext webApplicationContext;
    @Autowired private CatalogController catalogController;
    @Autowired private VehicleController vehicleController;
    @Autowired private CheckoutController checkoutController;
    @Autowired private RentalController rentalController;
    @Autowired private ReviewController reviewController;
    @Autowired private AdminReportController adminReportController;
    @Autowired private InvoiceController invoiceController;
    @Autowired private SqlMonitorController sqlMonitorController;
    @Autowired private NamedParameterJdbcTemplate jdbc;

    private MockMvc mockMvc;

    @BeforeEach
    void setUpMockMvc() {
        this.mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext).build();
    }

    // ------------------------------------------------------------------
    // 1) Audit Log + MySQL Triggers (vehicles quick-update & no-op guard)
    // ------------------------------------------------------------------

    @Test
    void vehicleQuickUpdateFiresTriggerAndNoOpDoesNotSpamAuditLogs() throws Exception {
        VehicleView vehicle = findAnyAvailableVehicle();
        Integer vehicleId = vehicle.vehicleId();
        BigDecimal oldPrice = vehicle.dailyPrice();
        BigDecimal newPrice = oldPrice.add(new BigDecimal("175.00"));

        int beforeCount = countAuditLogs("vehicles", vehicleId, "UPDATE");

        // PATCH /api/vehicles/{id}/quick-update ile günlük fiyatı değiştir
        mockMvc.perform(patch("/api/vehicles/{id}/quick-update", vehicleId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"dailyPrice\":" + newPrice + "}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.vehicleId").value(vehicleId))
                .andExpect(jsonPath("$.dailyPrice").value(newPrice.doubleValue()));

        // Audit logs üzerinden trg_vehicles_after_update kaydını doğrula
        List<AuditLogEntry> updateLogs = adminReportController.getAuditLogs("vehicles", "UPDATE", 50);
        AuditLogEntry latestForVehicle = updateLogs.stream()
                .filter(l -> vehicleId.equals(l.recordId()))
                .findFirst()
                .orElseThrow(() -> new AssertionError("trg_vehicles_after_update audit_logs kaydı oluşturmalıydı"));

        assertEquals("vehicles", latestForVehicle.tableName());
        assertEquals("UPDATE", latestForVehicle.action());
        assertNotNull(latestForVehicle.oldValue());
        assertNotNull(latestForVehicle.newValue());
        assertNotNull(latestForVehicle.changedAt());
        assertTrue(latestForVehicle.oldValue().contains(oldPrice.stripTrailingZeros().toPlainString()),
                "old_value eski fiyatı içermeli: " + latestForVehicle.oldValue());
        assertTrue(latestForVehicle.newValue().contains(newPrice.stripTrailingZeros().toPlainString()),
                "new_value yeni fiyatı içermeli: " + latestForVehicle.newValue());

        int afterChangeCount = countAuditLogs("vehicles", vehicleId, "UPDATE");
        assertEquals(beforeCount + 1, afterChangeCount, "Fiyat değişikliği tam 1 audit log eklemeli");

        // Aynı fiyat/durum/lokasyon ile no-op quick-update -> audit_logs artmamalı
        mockMvc.perform(patch("/api/vehicles/{id}/quick-update", vehicleId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"dailyPrice\":" + newPrice
                                + ",\"status\":\"" + vehicle.status()
                                + "\",\"locationId\":" + vehicle.locationId() + "}"))
                .andExpect(status().isOk());

        assertEquals(afterChangeCount, countAuditLogs("vehicles", vehicleId, "UPDATE"),
                "Değişiklik olmayan quick-update audit_logs'a yeni satır eklememeli");

        // Doğrudan SQL no-op UPDATE ile MySQL trigger IF korumasını da doğrula
        jdbc.update("UPDATE vehicles SET daily_price = daily_price, status = status, current_location_id = current_location_id WHERE vehicle_id = :id",
                new MapSqlParameterSource("id", vehicleId));
        assertEquals(afterChangeCount, countAuditLogs("vehicles", vehicleId, "UPDATE"),
                "MySQL trigger trg_vehicles_after_update no-op UPDATE için log eklememeli");

        // GET /api/admin/audit-logs HTTP endpoint kontrolü
        mockMvc.perform(get("/api/admin/audit-logs")
                        .param("tableName", "vehicles")
                        .param("action", "UPDATE")
                        .param("limit", "20"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].tableName").value("vehicles"))
                .andExpect(jsonPath("$[0].action").value("UPDATE"))
                .andExpect(jsonPath("$[0].recordId").value(vehicleId));
    }

    @Test
    void vehicleQuickUpdateRejectsInvalidInputs() throws Exception {
        VehicleView vehicle = findAnyAvailableVehicle();

        mockMvc.perform(patch("/api/vehicles/{id}/quick-update", vehicle.vehicleId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"dailyPrice\":0}"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(patch("/api/vehicles/{id}/quick-update", vehicle.vehicleId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"INVALID_STATUS\"}"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(patch("/api/vehicles/{id}/quick-update", vehicle.vehicleId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"locationId\":999999}"))
                .andExpect(status().isBadRequest());
    }

    // ------------------------------------------------------------------
    // 2) Checkout -> Return-with-Rating -> Triggers + Vehicle Ratings + Sort
    // ------------------------------------------------------------------

    @Test
    void checkoutAndReturnWithReviewFiresTriggersAndUpdatesVehicleRating() throws Exception {
        VehicleView vehicle = findAnyAvailableVehicle();
        Integer vehicleId = vehicle.vehicleId();
        int initialReviewCount = vehicle.reviewCount() != null ? vehicle.reviewCount() : 0;

        List<LocationOption> locations = catalogController.locations();
        LocationOption dropoffLoc = locations.stream()
                .filter(l -> !l.locationId().equals(vehicle.locationId()))
                .findFirst()
                .orElse(locations.get(0));
        PackageOption pkg = catalogController.packages().get(0);
        Integer customerId = findAnyCustomerId();

        LocalDate start = LocalDate.now().plusDays(15);
        LocalDate end = start.plusDays(2);

        // 1) Checkout -> trg_rentals_after_insert tetiklenmeli
        CheckoutResult checkout = checkoutController.checkout(new CheckoutRequest(
                customerId, vehicleId, start, end, dropoffLoc.locationId(),
                pkg.packageId(), List.of(),
                new CardInfo("TEST KULLANICI", "4111 1111 1111 1111", 12, start.getYear() + 2, "123")
        ));
        assertNotNull(checkout.rentalId());

        List<AuditLogEntry> rentalInsertLogs = adminReportController.getAuditLogs("rentals", "INSERT", 50);
        assertTrue(rentalInsertLogs.stream().anyMatch(l -> checkout.rentalId().equals(l.recordId())),
                "trg_rentals_after_insert audit_logs'a INSERT kaydı eklemeli");

        // 2) POST /api/rentals/{id}/return (5 yıldız + Türkçe yorum)
        String comment = "Şube teslimatı çok hızlıydı, araç tertemizdi!";
        LocalDate returnDate = LocalDate.now();
        mockMvc.perform(post("/api/rentals/{id}/return", checkout.rentalId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"returnDate\":\"" + returnDate + "\",\"rating\":5,\"comment\":\"" + comment + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rentalId").value(checkout.rentalId()))
                .andExpect(jsonPath("$.rentalStatus").value("RETURNED"));

        // Araç durumu AVAILABLE ve konumu dropoffLocationId olmalı
        Map<String, Object> vehicleRow = jdbc.queryForMap(
                "SELECT status, current_location_id FROM vehicles WHERE vehicle_id = :v",
                new MapSqlParameterSource("v", vehicleId));
        assertEquals("AVAILABLE", vehicleRow.get("status"));
        assertEquals(dropoffLoc.locationId(), ((Number) vehicleRow.get("current_location_id")).intValue());

        // Trigger doğrulaması: rentals UPDATE + reviews INSERT
        List<AuditLogEntry> rentalUpdateLogs = adminReportController.getAuditLogs("rentals", "UPDATE", 50);
        AuditLogEntry rentalUpdate = rentalUpdateLogs.stream()
                .filter(l -> checkout.rentalId().equals(l.recordId()))
                .findFirst()
                .orElseThrow(() -> new AssertionError("trg_rentals_after_update audit_logs kaydı oluşturmalıydı"));
        assertTrue(rentalUpdate.oldValue().contains("ACTIVE"));
        assertTrue(rentalUpdate.newValue().contains("RETURNED"));

        Integer reviewId = jdbc.queryForObject(
                "SELECT review_id FROM reviews WHERE rental_id = :r",
                new MapSqlParameterSource("r", checkout.rentalId()),
                Integer.class);
        assertNotNull(reviewId, "İade sırasında review kaydı eklenmeli");

        List<AuditLogEntry> reviewInsertLogs = adminReportController.getAuditLogs("reviews", "INSERT", 50);
        AuditLogEntry reviewLog = reviewInsertLogs.stream()
                .filter(l -> reviewId.equals(l.recordId()))
                .findFirst()
                .orElseThrow(() -> new AssertionError("trg_reviews_after_insert audit_logs kaydı oluşturmalıydı"));
        assertTrue(reviewLog.newValue().contains("\"rating\": 5") || reviewLog.newValue().contains("\"rating\":5"));

        // GET /api/vehicles hemen güncel avgRating & reviewCount yansıtmalı + sort=ratingDesc çalışmalı
        List<VehicleView> sortedByRating = vehicleController.getVehicles(
                null, null, null, null, null, null, null, null, false, null, null, "ratingDesc", null);
        assertFalse(sortedByRating.isEmpty());

        VehicleView updatedVehicle = sortedByRating.stream()
                .filter(v -> vehicleId.equals(v.vehicleId()))
                .findFirst()
                .orElseThrow();
        assertEquals(initialReviewCount + 1, updatedVehicle.reviewCount());
        assertNotNull(updatedVehicle.avgRating());
        assertTrue(updatedVehicle.avgRating() >= 1.0 && updatedVehicle.avgRating() <= 5.0);

        // ratingDesc sıralamasının azalan sırada olduğunu doğrula
        double prevScore = Double.MAX_VALUE;
        for (VehicleView v : sortedByRating) {
            double score = v.avgRating() != null ? v.avgRating() : 0.0;
            assertTrue(score <= prevScore + 1e-9, "sort=ratingDesc yüksekten düşüğe sıralamalı");
            prevScore = score;
        }

        // Müşteri geçmişinde puan ve yorum görünmeli
        List<CustomerRentalView> history = rentalController.getRentalsByCustomer(customerId);
        CustomerRentalView ratedRental = history.stream()
                .filter(r -> checkout.rentalId().equals(r.rentalId()))
                .findFirst()
                .orElseThrow();
        assertEquals(5, ratedRental.rating());
        assertEquals(comment, ratedRental.reviewComment());
    }

    // ------------------------------------------------------------------
    // 3) Reviews: Invalid Rating (400), Duplicate Review (409), Post-Return Review (201)
    // ------------------------------------------------------------------

    @Test
    void invalidRatingsAreRejectedWith400() throws Exception {
        // Geçersiz puan (0 ve 6) - POST /api/reviews
        Integer unratedReturnedRentalId = findOrCreateUnratedReturnedRentalId();
        Integer ownerId = jdbc.queryForObject(
                "SELECT customer_id FROM rentals WHERE rental_id = :r",
                new MapSqlParameterSource("r", unratedReturnedRentalId),
                Integer.class);

        assertThrows(IllegalArgumentException.class, () ->
                reviewController.createReview(new CreateReviewRequest(unratedReturnedRentalId, ownerId, 0, "Kötü")));
        assertThrows(IllegalArgumentException.class, () ->
                reviewController.createReview(new CreateReviewRequest(unratedReturnedRentalId, ownerId, 6, "Fazla")));

        mockMvc.perform(post("/api/reviews")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rentalId\":" + unratedReturnedRentalId
                                + ",\"customerId\":" + ownerId + ",\"rating\":0,\"comment\":\"Geçersiz\"}"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/reviews")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rentalId\":" + unratedReturnedRentalId
                                + ",\"customerId\":" + ownerId + ",\"rating\":6,\"comment\":\"Geçersiz\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void returnWithInvalidRatingIsRejectedWith400() throws Exception {
        CheckoutResult active = createActiveRental();

        mockMvc.perform(post("/api/rentals/{id}/return", active.rentalId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rating\":0,\"comment\":\"Geçersiz\"}"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/rentals/{id}/return", active.rentalId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rating\":6,\"comment\":\"Geçersiz\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void duplicateReviewAndAlreadyReturnedAreRejectedWith409() throws Exception {
        // Zaten puanlanmış bir kiralama bul
        Map<String, Object> ratedRow = jdbc.queryForMap(
                "SELECT rv.rental_id, rv.customer_id FROM reviews rv LIMIT 1", Map.of());
        Integer ratedRentalId = ((Number) ratedRow.get("rental_id")).intValue();
        Integer customerId = ((Number) ratedRow.get("customer_id")).intValue();

        assertThrows(IllegalStateException.class, () ->
                reviewController.createReview(new CreateReviewRequest(ratedRentalId, customerId, 4, "Tekrar yorum")));

        mockMvc.perform(post("/api/reviews")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rentalId\":" + ratedRentalId
                                + ",\"customerId\":" + customerId + ",\"rating\":4,\"comment\":\"Tekrar\"}"))
                .andExpect(status().isConflict());

        // Zaten RETURNED olan kiralamayı tekrar iade etme -> 409
        mockMvc.perform(post("/api/rentals/{id}/return", ratedRentalId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rating\":5}"))
                .andExpect(status().isConflict());
    }

    @Test
    void ratingAlreadyReturnedUnratedRentalSucceedsWith201AndMaskedName() throws Exception {
        Integer unratedRentalId = findOrCreateUnratedReturnedRentalId();
        Map<String, Object> rentalInfo = jdbc.queryForMap(
                "SELECT r.customer_id, r.vehicle_id, c.first_name, c.last_name " +
                        "FROM rentals r JOIN customers c ON c.customer_id = r.customer_id " +
                        "WHERE r.rental_id = :r",
                new MapSqlParameterSource("r", unratedRentalId));
        Integer customerId = ((Number) rentalInfo.get("customer_id")).intValue();
        Integer vehicleId = ((Number) rentalInfo.get("vehicle_id")).intValue();
        String firstName = (String) rentalInfo.get("first_name");
        String lastName = (String) rentalInfo.get("last_name");

        String comment = "Sonradan eklenen değerlendirme: çok memnun kaldım.";

        // POST /api/reviews -> 201 Created
        mockMvc.perform(post("/api/reviews")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rentalId\":" + unratedRentalId
                                + ",\"customerId\":" + customerId
                                + ",\"rating\":4,\"comment\":\"" + comment + "\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.rentalId").value(unratedRentalId))
                .andExpect(jsonPath("$.vehicleId").value(vehicleId))
                .andExpect(jsonPath("$.rating").value(4))
                .andExpect(jsonPath("$.comment").value(comment))
                .andExpect(jsonPath("$.customerName").isNotEmpty());

        // GET /api/reviews/vehicle/{vehicleId} -> maskelenmiş müşteri adı ("Ad S.")
        List<ReviewView> vehicleReviews = reviewController.getReviewsByVehicle(vehicleId);
        ReviewView created = vehicleReviews.stream()
                .filter(rv -> unratedRentalId.equals(rv.rentalId()))
                .findFirst()
                .orElseThrow(() -> new AssertionError("Yeni yorum araç yorumlarında görünmeli"));

        assertEquals(4, created.rating());
        assertEquals(comment, created.comment());
        assertNotNull(created.createdAt());

        String first = firstName == null ? "" : firstName.trim();
        String last = lastName == null ? "" : lastName.trim();
        String expectedMaskedName;
        if (last.isEmpty() || "-".equals(last)) {
            expectedMaskedName = first.isEmpty() ? "Müşteri" : first;
        } else {
            String initial = last.substring(0, 1).toUpperCase(Locale.forLanguageTag("tr-TR"));
            expectedMaskedName = first.isEmpty() ? initial + "." : first + " " + initial + ".";
        }
        assertEquals(expectedMaskedName, created.customerName(),
                "Müşteri adı 'Ad S.' biçiminde maskelenmeli");

        // GET /api/rentals/customer/{customerId} -> rating ve reviewComment dolu
        List<CustomerRentalView> customerRentals = rentalController.getRentalsByCustomer(customerId);
        CustomerRentalView matching = customerRentals.stream()
                .filter(r -> unratedRentalId.equals(r.rentalId()))
                .findFirst()
                .orElseThrow();
        assertEquals(4, matching.rating());
        assertEquals(comment, matching.reviewComment());
    }

    @Test
    void returnWithoutRatingSucceedsWithoutCreatingReview() throws Exception {
        CheckoutResult active = createActiveRental();

        mockMvc.perform(post("/api/rentals/{id}/return", active.rentalId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rentalStatus").value("RETURNED"));

        Integer reviewCount = jdbc.queryForObject(
                "SELECT COUNT(*) FROM reviews WHERE rental_id = :r",
                new MapSqlParameterSource("r", active.rentalId()),
                Integer.class);
        assertEquals(0, reviewCount, "Puansız iade review eklememeli");
    }

    // ------------------------------------------------------------------
    // 4) Admin Reports & CSV Export
    // ------------------------------------------------------------------

    @Test
    void adminSummaryReportReturnsValidTotals() throws Exception {
        DashboardSummary summary = adminReportController.getSummary();
        assertNotNull(summary);
        assertNotNull(summary.totalRevenue());
        assertTrue(summary.totalRevenue().compareTo(BigDecimal.ZERO) > 0, "Toplam gelir pozitif olmalı");
        assertTrue(summary.totalVehicles() > 0, "Araç sayısı pozitif olmalı");
        assertTrue(summary.totalCustomers() > 0, "Müşteri sayısı pozitif olmalı");
        assertTrue(summary.totalRentals() > 0, "Kiralama sayısı pozitif olmalı");
        assertTrue(summary.returnedRentals() >= 0);
        assertTrue(summary.activeRentals() >= 0);
        assertTrue(summary.totalReviews() > 0, "Örnek yorumlar bulunmalı");
        assertNotNull(summary.avgRating());
        assertTrue(summary.avgRating() >= 1.0 && summary.avgRating() <= 5.0);
        assertTrue(summary.totalAuditLogs() > 0, "Başlangıç audit logları bulunmalı");

        mockMvc.perform(get("/api/admin/reports/summary"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalRevenue").isNumber())
                .andExpect(jsonPath("$.totalVehicles").value(greaterThan(0)))
                .andExpect(jsonPath("$.totalCustomers").value(greaterThan(0)));
    }

    @Test
    void branchRevenueReportUsesWithRollupAndPreservesJsonBooleanKeys() throws Exception {
        ReportResponse<BranchRevenueRow> report = adminReportController.getBranchRevenue();
        assertNotNull(report);
        assertNotNull(report.sqlQuery());
        assertTrue(report.sqlQuery().toUpperCase().contains("WITH ROLLUP"),
                "SQL sorgusu WITH ROLLUP içermeli");
        assertFalse(report.rows().isEmpty());

        List<BranchRevenueRow> grandTotals = report.rows().stream()
                .filter(BranchRevenueRow::isGrandTotal)
                .toList();
        assertEquals(1, grandTotals.size(), "Tam 1 adet GENEL TOPLAM satırı olmalı");
        BranchRevenueRow grandTotal = grandTotals.get(0);
        assertEquals("GENEL TOPLAM", grandTotal.cityName());
        assertFalse(grandTotal.isCitySubtotal());
        assertTrue(grandTotal.totalRevenue().compareTo(BigDecimal.ZERO) > 0);

        assertTrue(report.rows().stream().anyMatch(BranchRevenueRow::isCitySubtotal),
                "Şehir ara toplamı satırları bulunmalı");

        // JSON anahtarlarının @JsonProperty ile birebir "isCitySubtotal" / "isGrandTotal" çıktığını doğrula
        mockMvc.perform(get("/api/admin/reports/branch-revenue"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sqlQuery", containsString("WITH ROLLUP")))
                .andExpect(jsonPath("$.rows[*].isCitySubtotal", everyItem(isA(Boolean.class))))
                .andExpect(jsonPath("$.rows[*].isGrandTotal", everyItem(isA(Boolean.class))))
                .andExpect(jsonPath("$.rows[?(@.isGrandTotal == true)].cityName", hasItem("GENEL TOPLAM")));
    }

    @Test
    void monthlyRevenueReportUsesLagWindowFunction() throws Exception {
        ReportResponse<MonthlyRevenueRow> report = adminReportController.getMonthlyRevenue();
        assertNotNull(report);
        assertNotNull(report.sqlQuery());
        String upperSql = report.sqlQuery().toUpperCase();
        assertTrue(upperSql.contains("LAG"), "SQL sorgusu LAG içermeli");
        assertTrue(upperSql.contains("OVER"), "SQL sorgusu OVER içermeli");
        assertFalse(report.rows().isEmpty());

        MonthlyRevenueRow first = report.rows().get(0);
        assertNull(first.previousRevenue(), "İlk ayın önceki geliri null olmalı");
        assertNull(first.growthPercent(), "İlk ayın büyüme yüzdesi null olmalı");
        assertEquals(0, first.revenue().compareTo(first.cumulativeRevenue()),
                "İlk ayın kümülatif geliri o ayın gelirine eşit olmalı");

        BigDecimal runningSum = BigDecimal.ZERO;
        for (MonthlyRevenueRow row : report.rows()) {
            assertNotNull(row.monthKey());
            assertTrue(row.rentalCount() > 0);
            runningSum = runningSum.add(row.revenue());
            assertEquals(0, runningSum.compareTo(row.cumulativeRevenue()),
                    "Kümülatif gelir doğru toplanmalı");
        }

        mockMvc.perform(get("/api/admin/reports/monthly-revenue"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sqlQuery", containsString("LAG")))
                .andExpect(jsonPath("$.rows[0].monthKey").isNotEmpty());
    }

    @Test
    void topVehiclesReportUsesCteAndReturnsRankedVehicles() throws Exception {
        ReportResponse<TopVehicleRow> report = adminReportController.getTopVehicles();
        assertNotNull(report);
        assertNotNull(report.sqlQuery());
        assertTrue(report.sqlQuery().toUpperCase().contains("WITH"), "SQL sorgusu CTE (WITH) içermeli");
        assertFalse(report.rows().isEmpty());

        BigDecimal prevRevenue = null;
        for (TopVehicleRow row : report.rows()) {
            assertNotNull(row.vehicleId());
            assertNotNull(row.brand());
            assertNotNull(row.model());
            assertNotNull(row.totalRevenue());
            if (prevRevenue != null) {
                assertTrue(row.totalRevenue().compareTo(prevRevenue) <= 0,
                        "Araçlar toplam gelire göre azalan sıralanmalı");
            }
            prevRevenue = row.totalRevenue();
        }

        mockMvc.perform(get("/api/admin/reports/top-vehicles"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sqlQuery", containsString("WITH")))
                .andExpect(jsonPath("$.rows", not(empty())));
    }

    @Test
    void loyalCustomersReportUsesDenseRank() throws Exception {
        ReportResponse<LoyalCustomerRow> report = adminReportController.getLoyalCustomers();
        assertNotNull(report);
        assertNotNull(report.sqlQuery());
        assertTrue(report.sqlQuery().toUpperCase().contains("DENSE_RANK"),
                "SQL sorgusu DENSE_RANK içermeli");
        assertFalse(report.rows().isEmpty());

        int prevRank = 0;
        BigDecimal prevSpent = null;
        for (LoyalCustomerRow row : report.rows()) {
            assertTrue(row.rank() >= 1);
            assertTrue(row.rank() >= prevRank, "DENSE_RANK artan sırada olmalı");
            assertTrue(row.rentalCount() >= 1, "HAVING COUNT >= 1 sağlanmalı");
            assertNotNull(row.fullName());
            assertNotNull(row.totalSpent());
            if (prevSpent != null) {
                assertTrue(row.totalSpent().compareTo(prevSpent) <= 0,
                        "Toplam harcama azalan sırada olmalı");
            }
            prevRank = row.rank();
            prevSpent = row.totalSpent();
        }

        mockMvc.perform(get("/api/admin/reports/loyal-customers"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sqlQuery", containsString("DENSE_RANK")))
                .andExpect(jsonPath("$.rows[0].rank").value(1));
    }

    @Test
    void exportCsvReturnsUtf8BomWithTurkishHeadersAndSemicolonRows() throws Exception {
        ResponseEntity<byte[]> resp = adminReportController.exportCsv();
        assertEquals(200, resp.getStatusCode().value());
        byte[] bytes = resp.getBody();
        assertNotNull(bytes);
        assertTrue(bytes.length > 100, "CSV içeriği boş olmamalı");

        // UTF-8 BOM: 0xEF 0xBB 0xBF (\uFEFF)
        String content = new String(bytes, StandardCharsets.UTF_8);
        assertTrue(content.startsWith("\uFEFF"), "CSV UTF-8 BOM (\\uFEFF) ile başlamalı");
        assertTrue(content.contains("ŞUBE BAZLI GELİR RAPORU"), "Şube gelir bölümü başlığı bulunmalı");
        assertTrue(content.contains("ARAÇ PERFORMANS RAPORU"), "Araç performans bölümü başlığı bulunmalı");
        assertTrue(content.contains("Şehir;Şube;Kiralama Sayısı;Toplam Gelir (TL)"),
                "Türkçe noktalı virgüllü başlık satırı bulunmalı");
        assertTrue(content.contains("GENEL TOPLAM;"), "GENEL TOPLAM satırı CSV'de bulunmalı");

        mockMvc.perform(get("/api/admin/reports/export/csv"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", containsString("vtys-rapor.csv")))
                .andExpect(content().contentTypeCompatibleWith("text/csv"));
    }

    // ------------------------------------------------------------------
    // Yardımcı metotlar
    // ------------------------------------------------------------------

    private VehicleView findAnyAvailableVehicle() {
        List<VehicleView> vehicles = vehicleController.getVehicles(
                null, null, null, null, null, null, null, "AVAILABLE", false, null, null, "default", null);
        assertFalse(vehicles.isEmpty(), "En az bir AVAILABLE araç bulunmalı");
        return vehicles.get(0);
    }

    private Integer findAnyCustomerId() {
        Integer id = jdbc.queryForObject("SELECT customer_id FROM customers ORDER BY customer_id ASC LIMIT 1",
                Map.of(), Integer.class);
        assertNotNull(id);
        return id;
    }

    private int countAuditLogs(String tableName, Integer recordId, String action) {
        Integer count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM audit_logs WHERE table_name = :t AND record_id = :r AND action = :a",
                new MapSqlParameterSource()
                        .addValue("t", tableName)
                        .addValue("r", recordId)
                        .addValue("a", action),
                Integer.class);
        return count != null ? count : 0;
    }

    private CheckoutResult createActiveRental() {
        VehicleView vehicle = findAnyAvailableVehicle();
        LocationOption loc = catalogController.locations().get(0);
        PackageOption pkg = catalogController.packages().get(0);
        Integer customerId = findAnyCustomerId();
        LocalDate start = LocalDate.now().plusDays(25);
        LocalDate end = start.plusDays(2);
        return checkoutController.checkout(new CheckoutRequest(
                customerId, vehicle.vehicleId(), start, end, loc.locationId(),
                pkg.packageId(), List.of(),
                new CardInfo("TEST KULLANICI", "4111 1111 1111 1111", 12, start.getYear() + 2, "123")
        ));
    }

    private Integer findOrCreateUnratedReturnedRentalId() {
        List<Integer> existing = jdbc.queryForList(
                "SELECT r.rental_id FROM rentals r " +
                        "LEFT JOIN reviews rv ON rv.rental_id = r.rental_id " +
                        "WHERE r.rental_status = 'RETURNED' AND rv.review_id IS NULL " +
                        "ORDER BY r.rental_id ASC LIMIT 1",
                Map.of(),
                Integer.class);
        if (!existing.isEmpty()) {
            return existing.get(0);
        }
        CheckoutResult active = createActiveRental();
        Rental returned = rentalController.returnRental(active.rentalId(), new ReturnWithReviewRequest(LocalDate.now(), null, null));
        return returned.getRentalId();
    }

    // ------------------------------------------------------------------
    // 4) Araç Silme Kuralları: Kiradaysa 409, Müsaitse Geçmiş Kayıtlarla Kaskad Silme
    // ------------------------------------------------------------------

    @Test
    void deletingCurrentlyRentedVehicleIsBlockedWith409() throws Exception {
        CheckoutResult active = createActiveRental();
        Integer vehicleId = jdbc.queryForObject(
                "SELECT vehicle_id FROM rentals WHERE rental_id = :r",
                new MapSqlParameterSource("r", active.rentalId()),
                Integer.class);
        assertNotNull(vehicleId);

        mockMvc.perform(delete("/api/vehicles/{id}", vehicleId))
                .andExpect(status().isConflict())
                .andExpect(content().string(containsString("kirada olduğu için silinemez")));

        Integer stillExists = jdbc.queryForObject(
                "SELECT COUNT(*) FROM vehicles WHERE vehicle_id = :v",
                new MapSqlParameterSource("v", vehicleId),
                Integer.class);
        assertEquals(1, stillExists, "Aktif kiradaki araç silinmemeli");
    }

    @Test
    void deletingAvailableVehicleWithPastInvoicesPaymentsExtrasAndReviewsCascadesAll() throws Exception {
        Integer categoryId = catalogController != null
                ? vehicleController.getCategoriesFull().get(0).categoryId()
                : 1;
        LocationOption loc = catalogController.locations().get(0);
        PackageOption pkg = catalogController.packages().get(0);
        ExtraOption extra = catalogController.extras().get(0);
        Integer customerId = findAnyCustomerId();

        // 1) Yeni bir test aracı oluştur
        Vehicle created = vehicleController.createVehicle(new VehicleRequest(
                categoryId, "Toyota", "Corolla", 2024, "34DEL999",
                new BigDecimal("1750.00"), "AVAILABLE", loc.locationId()
        ));
        Integer vehicleId = created.getVehicleId();
        assertNotNull(vehicleId);

        // 2) Kiralama + ekstra + ödeme + fatura oluştur
        LocalDate start = LocalDate.now().plusDays(30);
        LocalDate end = start.plusDays(2);
        CheckoutResult checkout = checkoutController.checkout(new CheckoutRequest(
                customerId, vehicleId, start, end, loc.locationId(),
                pkg.packageId(), List.of(new ExtraSelection(extra.serviceId(), 1)),
                new CardInfo("SILME TEST", "4111 1111 1111 1111", 12, start.getYear() + 2, "123")
        ));
        Integer rentalId = checkout.rentalId();

        // 3) İade et ve 5 yıldız puanla (artık araç AVAILABLE, fakat geçmiş fatura/ödeme/ekstra/yorum kayıtları var)
        rentalController.returnRental(rentalId, new ReturnWithReviewRequest(LocalDate.now(), 5, "Harika araçtı."));

        MapSqlParameterSource vp = new MapSqlParameterSource("v", vehicleId).addValue("r", rentalId);
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM rentals WHERE vehicle_id = :v", vp, Integer.class));
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM invoices WHERE rental_id = :r", vp, Integer.class));
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM payments WHERE rental_id = :r", vp, Integer.class));
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM rental_extras WHERE rental_id = :r", vp, Integer.class));
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM reviews WHERE rental_id = :r", vp, Integer.class));

        int deleteLogsBefore = countAuditLogs("vehicles", vehicleId, "DELETE");

        // 4) Admin modunda aracı sil -> 204 No Content ve tüm bağlı kayıtlar kaskad silinmeli
        mockMvc.perform(delete("/api/vehicles/{id}", vehicleId))
                .andExpect(status().isNoContent());

        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM vehicles WHERE vehicle_id = :v", vp, Integer.class));
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM rentals WHERE vehicle_id = :v", vp, Integer.class));
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM invoices WHERE rental_id = :r", vp, Integer.class));
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM payments WHERE rental_id = :r", vp, Integer.class));
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM rental_extras WHERE rental_id = :r", vp, Integer.class));
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM reviews WHERE vehicle_id = :v", vp, Integer.class));
        assertEquals(deleteLogsBefore + 1, countAuditLogs("vehicles", vehicleId, "DELETE"),
                "Silinen araç trg_vehicles_after_delete ile audit_logs tablosuna kaydedilmeli");
    }

    // ------------------------------------------------------------------
    // 5) Stored Procedure (sp_calculate_late_and_km_fee) & Canlı SQL Log Monitörü
    // ------------------------------------------------------------------

    @Test
    void onTimeReturnWithinKmLimitDoesNotCallStoredProcedure() throws Exception {
        VehicleView vehicle = findAnyAvailableVehicle();
        LocationOption loc = catalogController.locations().get(0);
        // Temel paket: 200 km/gün
        PackageOption basicPkg = catalogController.packages().stream()
                .filter(p -> p.kmLimit() != null && p.kmLimit() > 0)
                .findFirst().orElseThrow();
        Integer customerId = findAnyCustomerId();

        LocalDate start = LocalDate.now().plusDays(40);
        LocalDate end = start.plusDays(2); // 2 gün -> 400 km hak

        CheckoutResult checkout = checkoutController.checkout(new CheckoutRequest(
                customerId, vehicle.vehicleId(), start, end, loc.locationId(),
                basicPkg.packageId(), List.of(),
                new CardInfo("SP TEST", "4111 1111 1111 1111", 12, start.getYear() + 2, "123")
        ));

        sqlMonitorController.clearLogs();

        // Zamanında iade (return_date == end_date) ve limit dahilinde KM (350 <= 400)
        mockMvc.perform(post("/api/rentals/{id}/return", checkout.rentalId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"returnDate\":\"" + end + "\",\"usedKm\":350}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lateFee").value(0.0))
                .andExpect(jsonPath("$.kmOverageFee").value(0.0))
                .andExpect(jsonPath("$.totalPrice").value(checkout.total().doubleValue()));

        SqlLogStore.SqlLogSnapshot callLogs = sqlMonitorController.listLogs(null, "CALL", 50);
        assertTrue(callLogs.entries().isEmpty(),
                "Zamanında ve KM limiti dahilindeki iadede Stored Procedure çağrılmamalı");
    }

    @Test
    void lateReturnAndKmOverageInvokesStoredProcedureUpdatesInvoiceAndLogsToSqlMonitor() throws Exception {
        VehicleView vehicle = findAnyAvailableVehicle();
        LocationOption loc = catalogController.locations().get(0);
        // Günlük km sınırı olan paket (örn. Temel = 200 km/gün)
        PackageOption limitedPkg = catalogController.packages().stream()
                .filter(p -> p.kmLimit() != null && p.kmLimit() > 0)
                .findFirst().orElseThrow();
        Integer customerId = findAnyCustomerId();

        LocalDate start = LocalDate.now().plusDays(45);
        LocalDate end = start.plusDays(2); // 2 gün sözleşme
        int allowedKm = limitedPkg.kmLimit() * 2;
        int usedKm = allowedKm + 120; // +120 km aşım -> 120 * 5 = 600.00 TL (+KDV)
        LocalDate lateReturnDate = end.plusDays(2); // 2 gün geç teslim (return_date > end_date)

        CheckoutResult checkout = checkoutController.checkout(new CheckoutRequest(
                customerId, vehicle.vehicleId(), start, end, loc.locationId(),
                limitedPkg.packageId(), List.of(),
                new CardInfo("GEC TESLIM TEST", "4111 1111 1111 1111", 12, start.getYear() + 2, "123")
        ));

        sqlMonitorController.clearLogs();

        // Geç teslim + KM aşımı ile iade -> sp_calculate_late_and_km_fee otomatik çağrılmalı
        mockMvc.perform(post("/api/rentals/{id}/return", checkout.rentalId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"returnDate\":\"" + lateReturnDate + "\",\"usedKm\":" + usedKm + ",\"rating\":4,\"comment\":\"Geç teslim testi\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rentalStatus").value("RETURNED"))
                .andExpect(jsonPath("$.usedKm").value(usedKm));

        BigDecimal expectedLateFee = vehicle.dailyPrice()
                .multiply(new BigDecimal("2"))
                .multiply(new BigDecimal("1.25"))
                .setScale(2);
        BigDecimal expectedKmFee = new BigDecimal("600.00"); // 120 km * 5.00 TL

        Map<String, Object> rentalRow = jdbc.queryForMap(
                "SELECT late_fee, km_overage_fee, total_price FROM rentals WHERE rental_id = :r",
                new MapSqlParameterSource("r", checkout.rentalId()));
        assertEquals(0, expectedLateFee.compareTo((BigDecimal) rentalRow.get("late_fee")));
        assertEquals(0, expectedKmFee.compareTo((BigDecimal) rentalRow.get("km_overage_fee")));
        assertTrue(((BigDecimal) rentalRow.get("total_price")).compareTo(checkout.total()) > 0,
                "Toplam tutar geç teslim ve KM aşım ücretiyle artmalı");

        // Fatura güncellenmiş ve PDF üretilebilir olmalı
        ResponseEntity<?> pdfResp = invoiceController.pdf(checkout.rentalId());
        assertEquals(200, pdfResp.getStatusCode().value());
        byte[] pdfBytes = (byte[]) pdfResp.getBody();
        assertNotNull(pdfBytes);
        assertEquals("%PDF-", new String(pdfBytes, 0, 5, StandardCharsets.US_ASCII));

        // Canlı SQL Log Monitörü hem normal sorguları hem de CALL sp_calculate_late_and_km_fee çağrısını yakalamalı
        SqlLogStore.SqlLogSnapshot allLogs = sqlMonitorController.listLogs(null, null, 100);
        assertFalse(allLogs.entries().isEmpty(), "SQL Monitörü çalışan sorguları yakalamalı");

        SqlLogStore.SqlLogSnapshot callLogs = sqlMonitorController.listLogs(null, "CALL", 50);
        assertFalse(callLogs.entries().isEmpty(), "SQL Monitörü CALL sp_calculate_late_and_km_fee çağrısını yakalamalı");
        assertTrue(callLogs.entries().get(0).sql().contains("sp_calculate_late_and_km_fee"));
        assertFalse(callLogs.entries().get(0).params().isEmpty(), "Bağlı parametreler kaydedilmeli");

        // Doğrudan POST /api/rentals/{id}/calculate-overage çağrısı idempotent çalışmalı
        mockMvc.perform(post("/api/rentals/{id}/calculate-overage", checkout.rentalId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"returnDate\":\"" + lateReturnDate + "\",\"usedKm\":" + usedKm + "}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lateDays").value(2))
                .andExpect(jsonPath("$.overKm").value(120))
                .andExpect(jsonPath("$.kmOverageFee").value(600.0));

        // DELETE /api/sql-logs tamponu temizlemeli
        mockMvc.perform(delete("/api/sql-logs"))
                .andExpect(status().isNoContent());
        assertTrue(sqlMonitorController.listLogs(null, null, 50).entries().isEmpty());
    }

    @Test
    void recommendedVehiclesReturnsAtMostTopFourSortedByBestRating() throws Exception {
        mockMvc.perform(get("/api/vehicles/recommended"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(lessThanOrEqualTo(4))));

        List<VehicleView> topFour = vehicleController.getRecommendedVehicles(4);
        assertFalse(topFour.isEmpty());
        assertTrue(topFour.size() <= 4, "Tavsiye edilen araçlar en fazla 4 adet olmalı");

        double prevRating = Double.MAX_VALUE;
        int prevCount = Integer.MAX_VALUE;
        for (VehicleView v : topFour) {
            double rating = v.avgRating() != null ? v.avgRating() : 0.0;
            int count = v.reviewCount() != null ? v.reviewCount() : 0;
            assertTrue(rating < prevRating + 1e-9, "Puan yüksekten düşüğe sıralı olmalı");
            if (Math.abs(rating - prevRating) < 1e-9) {
                assertTrue(count <= prevCount, "Eşit puanda yorum sayısı yüksek olan önce gelmeli");
            }
            prevRating = rating;
            prevCount = count;
        }
    }
}
