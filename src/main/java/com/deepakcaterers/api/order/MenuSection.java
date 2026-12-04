package com.deepakcaterers.api.order;

import com.deepakcaterers.api.common.LocalizedName;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import java.util.ArrayList;
import java.util.List;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** A category heading inside a function ("➡ સ્વીટ") with its dishes. No category = no heading. */
@Entity
@Table(name = "menu_section")
@Getter
@Setter
@NoArgsConstructor
public class MenuSection {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "function_id")
    private MenuFunction function;

    @Column(nullable = false)
    private int position;

    @Column(name = "category_id")
    private Long categoryId;

    /** Copy of the category name; null when there is no heading. */
    @Embedded
    private LocalizedName name;

    @OneToMany(mappedBy = "section", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("position")
    private List<MenuLine> lines = new ArrayList<>();

    public void addLine(MenuLine l) {
        l.setSection(this);
        l.setPosition(lines.size());
        lines.add(l);
    }
}
