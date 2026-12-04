package com.deepakcaterers.api.template;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** A ready-made menu for one function, e.g. "Standard Gujarati Lunch – 2 sweets, 2 farsan, main course". */
@Entity
@Table(name = "menu_template")
@Getter
@Setter
@NoArgsConstructor
public class MenuTemplate {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100)
    private String name;

    /** Occasion / time filled into an empty function when the template is applied (optional). */
    @Column(name = "function_type_id")
    private Long functionTypeId;

    @Column(name = "time_of_day_id")
    private Long timeOfDayId;

    /** Hidden templates are not offered in the Menu Builder. */
    @Column(nullable = false)
    private boolean active = true;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    @OneToMany(mappedBy = "template", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("position")
    private List<TemplateSection> sections = new ArrayList<>();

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

    public void replaceSections(List<TemplateSection> newSections) {
        sections.clear();
        for (TemplateSection s : newSections) {
            s.setTemplate(this);
            s.setPosition(sections.size());
            sections.add(s);
        }
        updatedAt = Instant.now(); // child-only changes don't fire @PreUpdate
    }
}
