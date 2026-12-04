package com.deepakcaterers.api.inventory;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Locale;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** A raw material used in recipes, e.g. બેસન / Besan, kg, bag of 25 kg, ₹ 80 per kg. */
@Entity
@Table(name = "product")
@Getter
@Setter
@NoArgsConstructor
public class Product {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "name_gu", nullable = false, length = 150)
    private String nameGu;

    @Column(name = "name_hi", length = 150)
    private String nameHi;

    @Column(name = "name_en", length = 150)
    private String nameEn;

    @Column(name = "group_id")
    private Long groupId;

    /** Base unit: quantities and the rate are per this unit. */
    @Column(name = "unit_id", nullable = false)
    private Long unitId;

    /** How it is bought (tin, bag …) and how many base units are in one. */
    @Column(name = "purchase_unit_id")
    private Long purchaseUnitId;

    @Column(name = "purchase_size")
    private BigDecimal purchaseSize;

    /** Current rate, ₹ per base unit (the latest entry of the rate history). */
    private BigDecimal rate;

    @Column(name = "min_stock")
    private BigDecimal minStock;

    @Column(name = "supplier_id")
    private Long supplierId;

    @Column(nullable = false)
    private boolean active = true;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @PrePersist
    void onCreate() {
        createdAt = Instant.now();
        updatedAt = createdAt;
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = Instant.now();
    }

    boolean matches(String needle) {
        return contains(nameGu, needle) || contains(nameHi, needle) || contains(nameEn, needle);
    }

    private static boolean contains(String s, String needle) {
        return s != null && s.toLowerCase(Locale.ROOT).contains(needle);
    }
}
