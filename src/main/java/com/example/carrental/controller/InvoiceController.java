package com.example.carrental.controller;

import com.lowagie.text.*;
import com.lowagie.text.pdf.BaseFont;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.web.bind.annotation.*;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.math.BigDecimal;
import java.sql.Date;
import java.sql.Timestamp;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Faturayı sabit bir şablonda PDF olarak dışa aktarır. */
@RestController
@RequestMapping("/api/invoices")
@CrossOrigin(origins = "*")
public class InvoiceController {

    private static final DateTimeFormatter TR_DATE = DateTimeFormatter.ofPattern("dd.MM.yyyy");
    private static final DecimalFormat MONEY =
            new DecimalFormat("#,##0.00", DecimalFormatSymbols.getInstance(new Locale("tr", "TR")));
    private static final Color ACCENT = new Color(33, 133, 208);

    private final NamedParameterJdbcTemplate jdbc;

    public InvoiceController(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @GetMapping("/{rentalId}/pdf")
    public ResponseEntity<?> pdf(@PathVariable Integer rentalId) throws Exception {
        MapSqlParameterSource p = new MapSqlParameterSource("r", rentalId);
        String sql = "SELECT i.*, r.start_date, r.end_date, r.return_date, r.used_km, r.late_fee, r.km_overage_fee, " +
                "cu.first_name, cu.last_name, cu.email, cu.phone, cu.driver_license_no, " +
                "b.name AS brand, m.name AS model, v.license_plate, v.daily_price, " +
                "pk.name AS package_name, pk.daily_fee, pk.insurance_level, pk.km_limit, " +
                "lp.name AS pickup_name, cp.name AS pickup_city, ld.name AS drop_name, cd.name AS drop_city, " +
                "pay.card_holder, pay.card_brand, pay.card_last4, pay.paid_at " +
                "FROM invoices i " +
                "JOIN rentals r ON r.rental_id = i.rental_id " +
                "JOIN customers cu ON cu.customer_id = r.customer_id " +
                "JOIN vehicles v ON v.vehicle_id = r.vehicle_id " +
                "JOIN models m ON m.model_id = v.model_id " +
                "JOIN brands b ON b.brand_id = m.brand_id " +
                "JOIN rental_packages pk ON pk.package_id = r.package_id " +
                "JOIN locations lp ON lp.location_id = r.pickup_location_id " +
                "JOIN cities cp ON cp.city_id = lp.city_id " +
                "JOIN locations ld ON ld.location_id = r.dropoff_location_id " +
                "JOIN cities cd ON cd.city_id = ld.city_id " +
                "LEFT JOIN payments pay ON pay.rental_id = r.rental_id AND pay.status = 'APPROVED' " +
                "WHERE i.rental_id = :r LIMIT 1";
        System.out.println("\n[SQL] " + sql);
        List<Map<String, Object>> rows = jdbc.queryForList(sql, p);
        if (rows.isEmpty()) {
            return ResponseEntity.status(404).body("Bu kiralama için fatura bulunamadı.");
        }
        Map<String, Object> f = rows.get(0);
        List<Map<String, Object>> extras = jdbc.queryForList(
                "SELECT es.name, re.quantity, re.unit_price FROM rental_extras re " +
                        "JOIN extra_services es ON es.service_id = re.service_id WHERE re.rental_id = :r", p);

        var start = ((Date) f.get("start_date")).toLocalDate();
        var end = ((Date) f.get("end_date")).toLocalDate();
        long days = ChronoUnit.DAYS.between(start, end);
        BigDecimal d = BigDecimal.valueOf(days);

        BaseFont bf = loadFont();
        Font title = new Font(bf, 20, Font.BOLD, ACCENT);
        Font h = new Font(bf, 10, Font.BOLD);
        Font n = new Font(bf, 10);
        Font small = new Font(bf, 8, Font.NORMAL, Color.GRAY);
        Font white = new Font(bf, 10, Font.BOLD, Color.WHITE);

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Document doc = new Document(PageSize.A4, 40, 40, 40, 40);
        PdfWriter.getInstance(doc, out);
        doc.open();

        // Başlık
        PdfPTable head = new PdfPTable(new float[]{3, 2});
        head.setWidthPercentage(100);
        PdfPCell left = new PdfPCell();
        left.setBorder(Rectangle.NO_BORDER);
        left.addElement(new Paragraph("Araç Kiralama A.Ş.", title));
        left.addElement(new Paragraph("Vergi No: 1234567890  •  destek@arackiralama.com", small));
        head.addCell(left);
        PdfPCell right = new PdfPCell();
        right.setBorder(Rectangle.NO_BORDER);
        right.setHorizontalAlignment(Element.ALIGN_RIGHT);
        Paragraph inv = new Paragraph("FATURA", new Font(bf, 16, Font.BOLD));
        inv.setAlignment(Element.ALIGN_RIGHT);
        right.addElement(inv);
        Paragraph meta = new Paragraph("No: " + f.get("invoice_no") + "\nTarih: " +
                ((Timestamp) f.get("issued_at")).toLocalDateTime().format(TR_DATE), n);
        meta.setAlignment(Element.ALIGN_RIGHT);
        right.addElement(meta);
        head.addCell(right);
        doc.add(head);
        doc.add(new Paragraph(" "));

        // Müşteri / Kiralama bilgileri
        PdfPTable info = new PdfPTable(2);
        info.setWidthPercentage(100);
        info.addCell(box("MÜŞTERİ", f.get("first_name") + " " + f.get("last_name") + "\n" +
                f.get("email") + "\n" + f.get("phone") + "\nEhliyet: " + f.get("driver_license_no"), h, n));
        String km = f.get("km_limit") == null ? "Sınırsız" : f.get("km_limit") + " km/gün";
        info.addCell(box("KİRALAMA", f.get("brand") + " " + f.get("model") + " (" + f.get("license_plate") + ")\n" +
                start.format(TR_DATE) + " - " + end.format(TR_DATE) + " (" + days + " gün)\n" +
                "Alış: " + f.get("pickup_name") + " / " + f.get("pickup_city") + "\n" +
                "Bırakış: " + f.get("drop_name") + " / " + f.get("drop_city") + "\n" +
                "Paket: " + f.get("package_name") + " (" + f.get("insurance_level") + ", " + km + ")", h, n));
        doc.add(info);
        doc.add(new Paragraph(" "));

        // Kalemler
        PdfPTable items = new PdfPTable(new float[]{5, 1.2f, 1.2f, 2, 2});
        items.setWidthPercentage(100);
        for (String c : new String[]{"Açıklama", "Gün", "Adet", "Birim (TL)", "Tutar (TL)"}) {
            PdfPCell cell = new PdfPCell(new Phrase(c, white));
            cell.setBackgroundColor(ACCENT);
            cell.setPadding(6);
            items.addCell(cell);
        }
        BigDecimal dailyPrice = (BigDecimal) f.get("daily_price");
        BigDecimal pkgFee = (BigDecimal) f.get("daily_fee");
        BigDecimal sum = BigDecimal.ZERO;
        sum = sum.add(row(items, "Araç kiralama - " + f.get("brand") + " " + f.get("model"), days, 1, dailyPrice, n));
        sum = sum.add(row(items, "Paket: " + f.get("package_name"), days, 1, pkgFee, n));
        for (Map<String, Object> e : extras) {
            int qty = ((Number) e.get("quantity")).intValue();
            sum = sum.add(row(items, "Ekstra: " + e.get("name"), days, qty, (BigDecimal) e.get("unit_price"), n));
        }
        BigDecimal subtotal = (BigDecimal) f.get("subtotal");
        BigDecimal lateFee = f.get("late_fee") != null ? (BigDecimal) f.get("late_fee") : BigDecimal.ZERO;
        BigDecimal kmOverageFee = f.get("km_overage_fee") != null ? (BigDecimal) f.get("km_overage_fee") : BigDecimal.ZERO;
        BigDecimal oneWay = subtotal.subtract(sum).subtract(lateFee).subtract(kmOverageFee);
        if (oneWay.signum() > 0) {
            addCells(items, n, "Farklı şehre bırakma ücreti", "-", "1", MONEY.format(oneWay), MONEY.format(oneWay));
        }
        if (lateFee.signum() > 0) {
            addCells(items, n, "Geç teslim ücreti (Stored Procedure)", "-", "1", MONEY.format(lateFee), MONEY.format(lateFee));
        }
        if (kmOverageFee.signum() > 0) {
            String kmNote = f.get("used_km") != null ? " (" + f.get("used_km") + " km)" : "";
            addCells(items, n, "KM aşım ücreti" + kmNote, "-", "1", MONEY.format(kmOverageFee), MONEY.format(kmOverageFee));
        }
        doc.add(items);

        // Toplamlar
        PdfPTable totals = new PdfPTable(new float[]{4, 2});
        totals.setWidthPercentage(45);
        totals.setHorizontalAlignment(Element.ALIGN_RIGHT);
        totals.setSpacingBefore(10);
        totalRow(totals, "Ara Toplam", subtotal, n, false);
        totalRow(totals, "KDV (%" + ((BigDecimal) f.get("tax_rate")).stripTrailingZeros().toPlainString() + ")",
                (BigDecimal) f.get("tax_amount"), n, false);
        totalRow(totals, "GENEL TOPLAM", (BigDecimal) f.get("total"), h, true);
        doc.add(totals);

        // Ödeme
        doc.add(new Paragraph(" "));
        if (f.get("card_last4") != null) {
            doc.add(new Paragraph("Ödeme: Kredi Kartı - " + f.get("card_brand") + " **** **** **** " + f.get("card_last4") +
                    " (" + f.get("card_holder") + ")  •  " +
                    ((Timestamp) f.get("paid_at")).toLocalDateTime().format(DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm")), n));
        }
        doc.add(new Paragraph(" "));
        doc.add(new Paragraph("Bu belge elektronik olarak oluşturulmuştur. Bizi tercih ettiğiniz için teşekkür ederiz.", small));
        doc.close();

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + f.get("invoice_no") + ".pdf\"")
                .contentType(MediaType.APPLICATION_PDF)
                .body(out.toByteArray());
    }

    private static BaseFont loadFont() throws Exception {
        // Türkçe karakterler için sistemdeki Arial; yoksa Cp1254 (Türkçe) kodlamalı Helvetica
        for (String path : new String[]{"C:/Windows/Fonts/arial.ttf", "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf"}) {
            if (new File(path).exists()) return BaseFont.createFont(path, BaseFont.IDENTITY_H, BaseFont.EMBEDDED);
        }
        return BaseFont.createFont(BaseFont.HELVETICA, "Cp1254", BaseFont.NOT_EMBEDDED);
    }

    private static PdfPCell box(String heading, String body, Font h, Font n) {
        PdfPCell c = new PdfPCell();
        c.setPadding(8);
        c.setBorderColor(new Color(220, 220, 220));
        c.addElement(new Paragraph(heading, h));
        c.addElement(new Paragraph(body, n));
        return c;
    }

    private static BigDecimal row(PdfPTable t, String desc, long days, int qty, BigDecimal unit, Font n) {
        BigDecimal amount = unit.multiply(BigDecimal.valueOf(days)).multiply(BigDecimal.valueOf(qty));
        addCells(t, n, desc, String.valueOf(days), String.valueOf(qty), MONEY.format(unit), MONEY.format(amount));
        return amount;
    }

    private static void addCells(PdfPTable t, Font n, String... values) {
        for (int i = 0; i < values.length; i++) {
            PdfPCell c = new PdfPCell(new Phrase(values[i], n));
            c.setPadding(5);
            c.setBorderColor(new Color(220, 220, 220));
            if (i > 0) c.setHorizontalAlignment(Element.ALIGN_RIGHT);
            t.addCell(c);
        }
    }

    private static void totalRow(PdfPTable t, String label, BigDecimal v, Font f, boolean highlight) {
        PdfPCell a = new PdfPCell(new Phrase(label, f));
        PdfPCell b = new PdfPCell(new Phrase(MONEY.format(v) + " TL", f));
        b.setHorizontalAlignment(Element.ALIGN_RIGHT);
        for (PdfPCell c : new PdfPCell[]{a, b}) {
            c.setPadding(5);
            c.setBorderColor(new Color(220, 220, 220));
            if (highlight) c.setBackgroundColor(new Color(235, 244, 252));
            t.addCell(c);
        }
    }
}
