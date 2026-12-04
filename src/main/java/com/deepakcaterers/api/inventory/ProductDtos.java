package com.deepakcaterers.api.inventory;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

public final class ProductDtos {

    private ProductDtos() {
    }

    public record ProductRequest(
            @NotBlank @Size(max = 150) String nameGu,
            @Size(max = 150) String nameHi,
            @Size(max = 150) String nameEn,
            Long groupId,
            /* base unit (kg, L, pc, bunch, bottle, cylinder, packet) */
            @NotNull Long unitId,
            /* a pack (tin, bag, box, crate, can) and how many base units are in one; both or neither */
            Long purchaseUnitId,
            @DecimalMin(value = "0.001") @Digits(integer = 9, fraction = 3) BigDecimal purchaseSize,
            /* ₹ per base unit; null = no rate yet */
            @DecimalMin(value = "0") @Digits(integer = 10, fraction = 2) BigDecimal rate,
            /* from when a changed rate applies; null = today */
            LocalDate rateFrom,
            @DecimalMin(value = "0") @Digits(integer = 9, fraction = 3) BigDecimal minStock,
            Long supplierId,
            Boolean active) {
    }

    public record ProductResponse(
            Long id, String nameGu, String nameHi, String nameEn, Long groupId, Long unitId, String unitCode,
            Long purchaseUnitId, BigDecimal purchaseSize, BigDecimal rate, LocalDate rateFrom, BigDecimal minStock,
            Long supplierId, boolean active) {
    }

    public record RateResponse(Long id, BigDecimal rate, LocalDate effectiveFrom, Instant createdAt) {
        static RateResponse of(ProductRate r) {
            return new RateResponse(r.getId(), r.getRate(), r.getEffectiveFrom(), r.getCreatedAt());
        }
    }
}
