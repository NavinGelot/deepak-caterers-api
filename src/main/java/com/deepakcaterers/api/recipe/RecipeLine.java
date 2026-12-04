package com.deepakcaterers.api.recipe;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** One raw material of a recipe: "Besan 4 kg, 2 % wastage". */
@Entity
@Table(name = "recipe_line")
@Getter
@Setter
@NoArgsConstructor
public class RecipeLine {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "recipe_id")
    private Recipe recipe;

    @Column(nullable = false)
    private int position;

    @Column(name = "product_id", nullable = false)
    private Long productId;

    @Column(nullable = false)
    private BigDecimal qty;

    @Column(name = "unit_id", nullable = false)
    private Long unitId;

    @Column(name = "wastage_pct", nullable = false)
    private BigDecimal wastagePct = BigDecimal.ZERO;

    /** Doesn't grow with persons (e.g. 1 gas cylinder per counter). */
    @Column(nullable = false)
    private boolean fixed;
}
