package com.example.carrental.controller;

import com.example.carrental.dto.AdminReportDtos.*;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.sql.Date;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Admin denetim kayıtları (audit_logs) ve ileri düzey SQL rapor uç noktaları. */
@RestController
@RequestMapping("/api/admin")
@CrossOrigin(origins = "*")
public class AdminReportController {

    private static final Locale TR_LOCALE = Locale.forLanguageTag("tr-TR");
    private static final DateTimeFormatter TR_DATETIME = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm");

    private static final String BRANCH_REVENUE_SQL = """
            SELECT ci.name AS city_name,
                   l.name AS branch_name,
                   COUNT(r.rental_id) AS rental_count,
                   COALESCE(SUM(r.total_price), 0) AS total_revenue,
                   COALESCE(ROUND(AVG(r.total_price), 2), 0) AS avg_rental_price,
                   GROUPING(ci.name) AS is_city_rollup,
                   GROUPING(l.name) AS is_branch_rollup
            FROM rentals r
            INNER JOIN locations l ON l.location_id = r.pickup_location_id
            INNER JOIN cities ci ON ci.city_id = l.city_id
            WHERE r.rental_status <> 'CANCELLED'
            GROUP BY ci.name, l.name WITH ROLLUP
            ORDER BY GROUPING(ci.name) ASC, ci.name ASC, GROUPING(l.name) ASC, l.name ASC""";

    private static final String MONTHLY_REVENUE_SQL = """
            WITH monthly AS (
                SELECT DATE_FORMAT(r.start_date, '%Y-%m') AS month_key,
                       COUNT(r.rental_id) AS rental_count,
                       COALESCE(SUM(r.total_price), 0) AS revenue
                FROM rentals r
                WHERE r.rental_status <> 'CANCELLED'
                GROUP BY DATE_FORMAT(r.start_date, '%Y-%m')
            )
            SELECT month_key,
                   rental_count,
                   revenue,
                   LAG(revenue) OVER (ORDER BY month_key) AS previous_revenue,
                   CASE
                       WHEN LAG(revenue) OVER (ORDER BY month_key) IS NULL
                         OR LAG(revenue) OVER (ORDER BY month_key) = 0 THEN NULL
                       ELSE ROUND(
                           ((revenue - LAG(revenue) OVER (ORDER BY month_key))
                               / LAG(revenue) OVER (ORDER BY month_key)) * 100,
                           2
                       )
                   END AS growth_percent,
                   SUM(revenue) OVER (ORDER BY month_key) AS cumulative_revenue
            FROM monthly
            ORDER BY month_key ASC""";

    private static final String TOP_VEHICLES_SQL = """
            WITH rental_stats AS (
                SELECT vehicle_id,
                       COUNT(rental_id) AS rental_count,
                       COALESCE(SUM(total_price), 0) AS total_revenue
                FROM rentals
                WHERE rental_status <> 'CANCELLED'
                GROUP BY vehicle_id
            ),
            review_stats AS (
                SELECT vehicle_id,
                       COUNT(review_id) AS review_count,
                       ROUND(AVG(rating), 2) AS avg_rating
                FROM reviews
                GROUP BY vehicle_id
            )
            SELECT v.vehicle_id,
                   b.name AS brand,
                   m.name AS model,
                   v.model_year,
                   v.license_plate,
                   c.name AS category_name,
                   l.name AS location_name,
                   ci.name AS city_name,
                   v.daily_price,
                   v.status,
                   COALESCE(rs.rental_count, 0) AS rental_count,
                   COALESCE(rs.total_revenue, 0) AS total_revenue,
                   rv.avg_rating,
                   COALESCE(rv.review_count, 0) AS review_count
            FROM vehicles v
            INNER JOIN models m ON m.model_id = v.model_id
            INNER JOIN brands b ON b.brand_id = m.brand_id
            INNER JOIN vehicle_categories c ON c.category_id = v.category_id
            INNER JOIN locations l ON l.location_id = v.current_location_id
            INNER JOIN cities ci ON ci.city_id = l.city_id
            LEFT JOIN rental_stats rs ON rs.vehicle_id = v.vehicle_id
            LEFT JOIN review_stats rv ON rv.vehicle_id = v.vehicle_id
            ORDER BY total_revenue DESC, rental_count DESC, v.vehicle_id ASC""";

    private static final String LOYAL_CUSTOMERS_SQL = """
            SELECT DENSE_RANK() OVER (ORDER BY SUM(r.total_price) DESC) AS customer_rank,
                   cu.customer_id,
                   CONCAT(cu.first_name, ' ', cu.last_name) AS full_name,
                   cu.email,
                   cu.phone,
                   COUNT(r.rental_id) AS rental_count,
                   COALESCE(SUM(r.total_price), 0) AS total_spent,
                   COALESCE(ROUND(AVG(r.total_price), 2), 0) AS avg_spent,
                   COUNT(rv.review_id) AS review_count,
                   ROUND(AVG(rv.rating), 2) AS avg_rating_given,
                   MAX(r.start_date) AS last_rental_date
            FROM customers cu
            INNER JOIN rentals r ON r.customer_id = cu.customer_id AND r.rental_status <> 'CANCELLED'
            LEFT JOIN reviews rv ON rv.rental_id = r.rental_id
            GROUP BY cu.customer_id, cu.first_name, cu.last_name, cu.email, cu.phone
            HAVING COUNT(r.rental_id) >= 1
            ORDER BY customer_rank ASC, rental_count DESC, cu.customer_id ASC""";

    private final NamedParameterJdbcTemplate jdbc;

    public AdminReportController(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @GetMapping("/audit-logs")
    public List<AuditLogEntry> getAuditLogs(
            @RequestParam(required = false) String tableName,
            @RequestParam(required = false) String action,
            @RequestParam(defaultValue = "100") Integer limit) {

        int safeLimit = limit == null ? 100 : Math.max(1, Math.min(limit, 500));

        StringBuilder sql = new StringBuilder(
                "SELECT log_id, table_name, record_id, action, old_value, new_value, changed_at " +
                "FROM audit_logs"
        );
        List<String> conditions = new ArrayList<>();
        MapSqlParameterSource params = new MapSqlParameterSource();

        if (tableName != null && !tableName.isBlank()) {
            conditions.add("table_name = :tableName");
            params.addValue("tableName", tableName.trim());
        }
        if (action != null && !action.isBlank()) {
            conditions.add("action = :action");
            params.addValue("action", action.trim().toUpperCase(Locale.ROOT));
        }
        if (!conditions.isEmpty()) {
            sql.append(" WHERE ").append(String.join(" AND ", conditions));
        }
        sql.append(" ORDER BY log_id DESC LIMIT :limit");
        params.addValue("limit", safeLimit);

        System.out.println("\n[SQL] " + sql);
        System.out.println("[PARAMS] " + params.getValues());

        return jdbc.query(sql.toString(), params, (rs, rowNum) -> {
            Timestamp ts = rs.getTimestamp("changed_at");
            return new AuditLogEntry(
                    rs.getInt("log_id"),
                    rs.getString("table_name"),
                    rs.getInt("record_id"),
                    rs.getString("action"),
                    rs.getString("old_value"),
                    rs.getString("new_value"),
                    ts != null ? ts.toLocalDateTime() : null
            );
        });
    }

    @GetMapping("/reports/summary")
    public DashboardSummary getSummary() {
        String sql = """
                SELECT
                    (SELECT COALESCE(SUM(CASE WHEN rental_status <> 'CANCELLED' THEN total_price ELSE 0 END), 0) FROM rentals) AS total_revenue,
                    (SELECT COUNT(*) FROM rentals) AS total_rentals,
                    (SELECT COALESCE(SUM(CASE WHEN rental_status = 'ACTIVE' THEN 1 ELSE 0 END), 0) FROM rentals) AS active_rentals,
                    (SELECT COALESCE(SUM(CASE WHEN rental_status = 'RETURNED' THEN 1 ELSE 0 END), 0) FROM rentals) AS returned_rentals,
                    (SELECT COUNT(*) FROM vehicles) AS total_vehicles,
                    (SELECT COUNT(*) FROM customers) AS total_customers,
                    (SELECT ROUND(AVG(rating), 2) FROM reviews) AS avg_rating,
                    (SELECT COUNT(*) FROM reviews) AS total_reviews,
                    (SELECT COUNT(*) FROM audit_logs) AS total_audit_logs""";

        System.out.println("\n[SQL] " + sql);
        return jdbc.queryForObject(sql, Map.of(), (rs, rowNum) -> new DashboardSummary(
                getBigDecimalOrZero(rs, "total_revenue"),
                rs.getLong("total_rentals"),
                rs.getLong("active_rentals"),
                rs.getLong("returned_rentals"),
                rs.getLong("total_vehicles"),
                rs.getLong("total_customers"),
                getNullableDouble(rs, "avg_rating"),
                rs.getLong("total_reviews"),
                rs.getLong("total_audit_logs")
        ));
    }

    @GetMapping("/reports/branch-revenue")
    public ReportResponse<BranchRevenueRow> getBranchRevenue() {
        List<BranchRevenueRow> rows = fetchBranchRevenueRows();
        return new ReportResponse<>(
                "Şube Bazlı Gelir Raporu",
                "GROUP BY ... WITH ROLLUP & GROUPING()",
                BRANCH_REVENUE_SQL,
                rows
        );
    }

    @GetMapping("/reports/monthly-revenue")
    public ReportResponse<MonthlyRevenueRow> getMonthlyRevenue() {
        System.out.println("\n[SQL] " + MONTHLY_REVENUE_SQL);
        List<MonthlyRevenueRow> rows = jdbc.query(MONTHLY_REVENUE_SQL, Map.of(), (rs, rowNum) ->
                new MonthlyRevenueRow(
                        rs.getString("month_key"),
                        rs.getLong("rental_count"),
                        getBigDecimalOrZero(rs, "revenue"),
                        rs.getBigDecimal("previous_revenue"),
                        getNullableDouble(rs, "growth_percent"),
                        getBigDecimalOrZero(rs, "cumulative_revenue")
                ));
        return new ReportResponse<>(
                "Aylık Gelir ve Büyüme Raporu",
                "CTE + Window Functions (LAG, Running SUM OVER)",
                MONTHLY_REVENUE_SQL,
                rows
        );
    }

    @GetMapping("/reports/top-vehicles")
    public ReportResponse<TopVehicleRow> getTopVehicles() {
        List<TopVehicleRow> rows = fetchTopVehicleRows();
        return new ReportResponse<>(
                "Araç Performans ve Değerlendirme Raporu",
                "Çoklu CTE (WITH) + Çok Tablolu JOIN",
                TOP_VEHICLES_SQL,
                rows
        );
    }

    @GetMapping("/reports/loyal-customers")
    public ReportResponse<LoyalCustomerRow> getLoyalCustomers() {
        System.out.println("\n[SQL] " + LOYAL_CUSTOMERS_SQL);
        List<LoyalCustomerRow> rows = jdbc.query(LOYAL_CUSTOMERS_SQL, Map.of(), (rs, rowNum) -> {
            Date lastDate = rs.getDate("last_rental_date");
            return new LoyalCustomerRow(
                    rs.getInt("customer_rank"),
                    rs.getInt("customer_id"),
                    rs.getString("full_name"),
                    rs.getString("email"),
                    rs.getString("phone"),
                    rs.getLong("rental_count"),
                    getBigDecimalOrZero(rs, "total_spent"),
                    getBigDecimalOrZero(rs, "avg_spent"),
                    rs.getLong("review_count"),
                    getNullableDouble(rs, "avg_rating_given"),
                    lastDate != null ? lastDate.toLocalDate() : null
            );
        });
        return new ReportResponse<>(
                "Sadık Müşteri Sıralaması",
                "GROUP BY + HAVING + DENSE_RANK() OVER",
                LOYAL_CUSTOMERS_SQL,
                rows
        );
    }

    @GetMapping("/reports/export/csv")
    public ResponseEntity<byte[]> exportCsv() {
        List<BranchRevenueRow> branchRows = fetchBranchRevenueRows();
        List<TopVehicleRow> vehicleRows = fetchTopVehicleRows();

        StringBuilder csv = new StringBuilder();
        // UTF-8 BOM (Türkçe karakterlerin Excel'de bozulmadan açılması için)
        csv.append('\uFEFF');
        appendCsvRow(csv, "VTYS Araç Kiralama - Yönetici Raporu", LocalDateTime.now().format(TR_DATETIME));
        csv.append("\r\n");

        // Bölüm 1: Şube Bazlı Gelir Raporu (WITH ROLLUP)
        appendCsvRow(csv, "ŞUBE BAZLI GELİR RAPORU (WITH ROLLUP)");
        appendCsvRow(csv, "Şehir", "Şube", "Kiralama Sayısı", "Toplam Gelir (TL)", "Ortalama Kiralama (TL)", "Satır Tipi");
        for (BranchRevenueRow row : branchRows) {
            String rowType = row.isGrandTotal()
                    ? "GENEL TOPLAM"
                    : (row.isCitySubtotal() ? "Şehir Ara Toplamı" : "Şube");
            appendCsvRow(csv,
                    row.cityName(),
                    row.branchName(),
                    String.valueOf(row.rentalCount()),
                    formatDecimal(row.totalRevenue()),
                    formatDecimal(row.avgRentalPrice()),
                    rowType);
        }
        csv.append("\r\n");

        // Bölüm 2: Araç Performans Raporu (CTE)
        appendCsvRow(csv, "ARAÇ PERFORMANS RAPORU (CTE)");
        appendCsvRow(csv,
                "Araç ID", "Marka", "Model", "Yıl", "Plaka", "Kategori",
                "Şehir", "Şube", "Günlük Fiyat (TL)", "Durum",
                "Kiralama Sayısı", "Toplam Gelir (TL)", "Ortalama Puan", "Yorum Sayısı");
        for (TopVehicleRow row : vehicleRows) {
            appendCsvRow(csv,
                    String.valueOf(row.vehicleId()),
                    row.brand(),
                    row.model(),
                    String.valueOf(row.modelYear()),
                    row.licensePlate(),
                    row.categoryName(),
                    row.cityName(),
                    row.locationName(),
                    formatDecimal(row.dailyPrice()),
                    row.status(),
                    String.valueOf(row.rentalCount()),
                    formatDecimal(row.totalRevenue()),
                    row.avgRating() != null ? String.format(TR_LOCALE, "%.2f", row.avgRating()) : "-",
                    String.valueOf(row.reviewCount()));
        }

        byte[] bytes = csv.toString().getBytes(StandardCharsets.UTF_8);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"vtys-rapor.csv\"")
                .contentType(MediaType.parseMediaType("text/csv; charset=UTF-8"))
                .body(bytes);
    }

    private List<BranchRevenueRow> fetchBranchRevenueRows() {
        System.out.println("\n[SQL] " + BRANCH_REVENUE_SQL);
        return jdbc.query(BRANCH_REVENUE_SQL, Map.of(), (rs, rowNum) -> {
            String rawCity = rs.getString("city_name");
            String rawBranch = rs.getString("branch_name");
            int cityRollup = rs.getInt("is_city_rollup");
            int branchRollup = rs.getInt("is_branch_rollup");

            boolean isGrandTotal = (rawCity == null && rawBranch == null) || (cityRollup == 1 && branchRollup == 1);
            boolean isCitySubtotal = !isGrandTotal && (rawBranch == null || branchRollup == 1);

            String cityName = isGrandTotal ? "GENEL TOPLAM" : rawCity;
            String branchName = isGrandTotal ? "Tüm Şubeler" : (isCitySubtotal ? "Şehir Toplamı" : rawBranch);

            return new BranchRevenueRow(
                    cityName,
                    branchName,
                    rs.getLong("rental_count"),
                    getBigDecimalOrZero(rs, "total_revenue"),
                    getBigDecimalOrZero(rs, "avg_rental_price"),
                    isCitySubtotal,
                    isGrandTotal
            );
        });
    }

    private List<TopVehicleRow> fetchTopVehicleRows() {
        System.out.println("\n[SQL] " + TOP_VEHICLES_SQL);
        return jdbc.query(TOP_VEHICLES_SQL, Map.of(), (rs, rowNum) -> new TopVehicleRow(
                rs.getInt("vehicle_id"),
                rs.getString("brand"),
                rs.getString("model"),
                rs.getInt("model_year"),
                rs.getString("license_plate"),
                rs.getString("category_name"),
                rs.getString("location_name"),
                rs.getString("city_name"),
                getBigDecimalOrZero(rs, "daily_price"),
                rs.getString("status"),
                rs.getLong("rental_count"),
                getBigDecimalOrZero(rs, "total_revenue"),
                getNullableDouble(rs, "avg_rating"),
                rs.getLong("review_count")
        ));
    }

    private static BigDecimal getBigDecimalOrZero(ResultSet rs, String column) throws SQLException {
        BigDecimal value = rs.getBigDecimal(column);
        return value != null ? value : BigDecimal.ZERO;
    }

    private static Double getNullableDouble(ResultSet rs, String column) throws SQLException {
        Object value = rs.getObject(column);
        return value == null ? null : ((Number) value).doubleValue();
    }

    private static String formatDecimal(BigDecimal value) {
        return String.format(TR_LOCALE, "%.2f", value != null ? value : BigDecimal.ZERO);
    }

    private static void appendCsvRow(StringBuilder sb, String... cells) {
        for (int i = 0; i < cells.length; i++) {
            if (i > 0) sb.append(';');
            sb.append(csvCell(cells[i]));
        }
        sb.append("\r\n");
    }

    private static String csvCell(String value) {
        if (value == null) return "";
        if (value.indexOf(';') >= 0 || value.indexOf('"') >= 0
                || value.indexOf('\n') >= 0 || value.indexOf('\r') >= 0) {
            return "\"" + value.replace("\"", "\"\"") + "\"";
        }
        return value;
    }
}
