package com.deepakcaterers.api.template;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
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

/** Category heading inside a template with its dishes (no category = no heading). */
@Entity
@Table(name = "menu_template_section")
@Getter
@Setter
@NoArgsConstructor
public class TemplateSection {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "template_id")
    private MenuTemplate template;

    @Column(nullable = false)
    private int position;

    @Column(name = "category_id")
    private Long categoryId;

    @OneToMany(mappedBy = "section", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("position")
    private List<TemplateLine> lines = new ArrayList<>();

    public void addLine(TemplateLine l) {
        l.setSection(this);
        l.setPosition(lines.size());
        lines.add(l);
    }
}
