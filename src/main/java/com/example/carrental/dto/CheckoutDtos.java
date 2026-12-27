package com.example.carrental.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** Ödeme ekranı ile ilgili istek/yanıt tipleri. */
public final class CheckoutDtos {
    private CheckoutDtos() {}

    public record ExtraSelection(Integer serviceId, Integer quantity) {}

    public record CardInfo(String holder, String number, Integer expMonth, Integer expYear, String cvv) {}

    public record QuoteRequest(
            Integer vehicleId,
            LocalDate startDate,
            LocalDate endDate,
            Integer dropoffLocationId,
            Integer packageId,
            List<ExtraSelection> extras
    ) {}

    public record CheckoutRequest(
            Integer customerId,
            Integer vehicleId,
            LocalDate startDate,
            LocalDate endDate,
            Integer dropoffLocationId,
            Integer packageId,
            List<ExtraSelection> extras,
            CardInfo card
    ) {}

    public record QuoteLine(String label, BigDecimal amount) {}

    public record Quote(
            long days,
            List<QuoteLine> lines,
            BigDecimal subtotal,
            BigDecimal taxRate,
            BigDecimal taxAmount,
            BigDecimal total
    ) {}

    public record CheckoutResult(Integer rentalId, String invoiceNo, BigDecimal total, String cardBrand, String cardLast4) {}

    public record LocationOption(Integer locationId, String name, String cityName, String address, String phone) {}

    public record PackageOption(Integer packageId, String name, String description, BigDecimal dailyFee,
                                Integer kmLimit, String insuranceLevel) {}

    public record ExtraOption(Integer serviceId, String name, BigDecimal dailyPrice) {}
}
