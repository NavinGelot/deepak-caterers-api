package com.deepakcaterers.api.menu.item;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * A dish. {@code categoryId} is only the default category (an order may list the dish under
 * another one); it can be empty for things like breakfast items. {@code live} = "લાઈવ" counter.
 */
@Entity
@Table(name = "item")
@Getter
@NoArgsConstructor
public class Item {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "name_gu", nullable = false, length = 150)
    private String nameGu;

    @Column(name = "name_hi", length = 150)
    private String nameHi;

    @Column(name = "name_en", length = 150)
    private String nameEn;

    @Setter
    @Column(name = "category_id")
    private Long categoryId;

    @Setter
    @Column(nullable = false)
    private boolean live;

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

    /** Case-insensitive "contains" on any of the three names. */
    boolean matches(String needle) {
        return contains(nameGu, needle) || contains(nameHi, needle) || contains(nameEn, needle);
    }

    private static boolean contains(String name, String needle) {
        return name != null && name.toLowerCase().contains(needle);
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
