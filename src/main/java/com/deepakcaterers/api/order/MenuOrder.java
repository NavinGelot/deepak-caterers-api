package com.deepakcaterers.api.order;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** One party booking: party details + functions (each with categories and dishes). */
@Entity
@Table(name = "menu_order")
@Getter
@Setter
@NoArgsConstructor
public class MenuOrder {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "order_no", nullable = false, unique = true, updatable = false, length = 20)
    private String orderNo;

    @Column(name = "party_name", nullable = false, length = 150)
    private String partyName;

    @Column(length = 150)
    private String locality;

    @Column(length = 250)
    private String venue;

    @Column(name = "party_name_gu", length = 150)
    private String partyNameGu;

    @Column(name = "party_name_hi", length = 150)
    private String partyNameHi;

    @Column(name = "locality_gu", length = 150)
    private String localityGu;

    @Column(name = "locality_hi", length = 150)
    private String localityHi;

    @Column(name = "venue_gu", length = 250)
    private String venueGu;

    @Column(name = "venue_hi", length = 250)
    private String venueHi;

    @Column(length = 15)
    private String mobile;

    @Column(length = 100)
    private String invocation;

    @Column(columnDefinition = "text")
    private String notes;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private OrderStatus status = OrderStatus.DRAFT;

    @Column(name = "created_by", updatable = false)
    private Long createdBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    private int version;

    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("position")
    private List<MenuFunction> functions = new ArrayList<>();

    public void replaceFunctions(List<MenuFunction> newFunctions) {
        functions.clear();
        for (int i = 0; i < newFunctions.size(); i++) {
            MenuFunction f = newFunctions.get(i);
            f.setOrder(this);
            f.setPosition(i);
            functions.add(f);
        }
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
