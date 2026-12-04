package com.deepakcaterers.api.pdf;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** A PDF made for an order: its menu pages + which fixed pages it used, so it can be rebuilt exactly. */
@Entity
@Table(name = "generated_pdf")
@Getter
@Setter
@NoArgsConstructor
public class GeneratedPdf {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "order_id", nullable = false)
    private Long orderId;

    @Column(nullable = false, length = 2)
    private String language;

    @Column(name = "order_version", nullable = false)
    private int orderVersion;

    @Column(name = "file_name", nullable = false, length = 200)
    private String fileName;

    @Column(name = "menu_pages", nullable = false)
    private byte[] menuPages;

    @Column(name = "menu_page_count", nullable = false)
    private int menuPageCount;

    @Column(name = "front_id", nullable = false)
    private Long frontId;

    @Column(name = "back_id", nullable = false)
    private Long backId;

    @Column(name = "created_by")
    private Long createdBy;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @PrePersist
    void onCreate() {
        if (createdAt == null) createdAt = Instant.now();
    }
}
