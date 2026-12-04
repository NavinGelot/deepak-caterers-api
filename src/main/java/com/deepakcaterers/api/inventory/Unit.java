package com.deepakcaterers.api.inventory;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Fixed list (seeded): kg / L / pc / bunch … are base units, g / quintal / ml / dozen convert to one,
 * tin / bag / box / crate / can are packs whose size is set per product.
 */
@Entity
@Table(name = "unit")
@Getter
@NoArgsConstructor
public class Unit {

    public enum Kind { WEIGHT, VOLUME, COUNT, PACK }

    @Id
    private Long id;

    @Column(nullable = false, unique = true, length = 10)
    private String code;

    @Column(name = "name_gu", nullable = false)
    private String nameGu;

    @Column(name = "name_hi")
    private String nameHi;

    @Column(name = "name_en")
    private String nameEn;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 6)
    private Kind kind;

    /** Unit this one converts to; null for packs. */
    @Column(name = "base_code")
    private String baseCode;

    /** 1 of this unit = factor × base unit. */
    private BigDecimal factor;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    public boolean isBase() {
        return kind != Kind.PACK && code.equals(baseCode);
    }
}
