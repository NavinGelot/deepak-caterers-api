package com.deepakcaterers.api.order;

import com.deepakcaterers.api.common.LocalizedName;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** One dish on the menu. Consecutive lines with {@code choiceWithPrevious} print as "A / B / C". */
@Entity
@Table(name = "menu_line")
@Getter
@Setter
@NoArgsConstructor
public class MenuLine {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "section_id")
    private MenuSection section;

    @Column(nullable = false)
    private int position;

    @Column(name = "item_id", nullable = false)
    private Long itemId;

    /** Copy of the dish name at save time. */
    @Embedded
    private LocalizedName name;

    @Column(nullable = false)
    private boolean live;

    @Column(name = "choice_with_previous", nullable = false)
    private boolean choiceWithPrevious;

    @Column(length = 150)
    private String note;
}
