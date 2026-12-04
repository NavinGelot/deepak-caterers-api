package com.deepakcaterers.api.order;

import com.deepakcaterers.api.common.LocalizedName;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.AttributeOverrides;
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
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** One meal / event of an order: "તા.14-02-2027 બપોરે જમણવાર – 500 માણસો". */
@Entity
@Table(name = "menu_function")
@Getter
@Setter
@NoArgsConstructor
public class MenuFunction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_id")
    private MenuOrder order;

    @Column(nullable = false)
    private int position;

    @Column(name = "event_date", nullable = false)
    private LocalDate date;

    @Column(name = "time_of_day_id")
    private Long timeOfDayId;

    @Embedded
    @AttributeOverrides({
        @AttributeOverride(name = "gu", column = @Column(name = "time_gu")),
        @AttributeOverride(name = "hi", column = @Column(name = "time_hi")),
        @AttributeOverride(name = "en", column = @Column(name = "time_en"))
    })
    private LocalizedName timeName;

    @Column(name = "function_type_id")
    private Long functionTypeId;

    @Embedded
    @AttributeOverrides({
        @AttributeOverride(name = "gu", column = @Column(name = "type_gu")),
        @AttributeOverride(name = "hi", column = @Column(name = "type_hi")),
        @AttributeOverride(name = "en", column = @Column(name = "type_en"))
    })
    private LocalizedName typeName;

    /** Free text instead of the function type, e.g. "પાટ નો સવાર નો નાસ્તો". */
    @Column(name = "custom_title", length = 150)
    private String customTitle;

    @Column(nullable = false)
    private int persons;

    @OneToMany(mappedBy = "function", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("position")
    private List<MenuSection> sections = new ArrayList<>();

    public void addSection(MenuSection s) {
        s.setFunction(this);
        s.setPosition(sections.size());
        sections.add(s);
    }
}
