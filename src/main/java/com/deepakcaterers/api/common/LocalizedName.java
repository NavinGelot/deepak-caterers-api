package com.deepakcaterers.api.common;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * A name in Gujarati / Hindi / English, copied onto an order when it is saved.
 * Column names are set per use with {@code @AttributeOverrides}.
 */
@Embeddable
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
public class LocalizedName {

    @Column(name = "name_gu")
    private String gu;

    @Column(name = "name_hi")
    private String hi;

    @Column(name = "name_en")
    private String en;
}
