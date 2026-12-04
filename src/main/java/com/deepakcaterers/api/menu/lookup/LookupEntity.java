package com.deepakcaterers.api.menu.lookup;

import jakarta.persistence.Column;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.MappedSuperclass;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import java.time.Instant;
import lombok.Getter;
import lombok.Setter;

/**
 * Shared shape of the small master lists (category, function type, time of day):
 * Gujarati name (required – the PDF's main language), optional Hindi / English names,
 * display order and an active flag. Hidden (inactive) entries stay valid on old orders.
 */
@MappedSuperclass
@Getter
public abstract class LookupEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "name_gu", nullable = false, length = 100)
    private String nameGu;

    @Column(name = "name_hi", length = 100)
    private String nameHi;

    @Column(name = "name_en", length = 100)
    private String nameEn;

    @Setter
    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    @Setter
    @Column(nullable = false)
    private boolean active = true;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public void setNames(String nameGu, String nameHi, String nameEn) {
        this.nameGu = nameGu.trim();
        this.nameHi = blankToNull(nameHi);
        this.nameEn = blankToNull(nameEn);
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    @PrePersist
    void onCreate() {
        createdAt = Instant.now();
        updatedAt = createdAt;
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = Instant.now();
    }
}
