package com.deepakcaterers.api.pdf;

import com.deepakcaterers.api.common.ApiException;
import com.deepakcaterers.api.order.OrderDtos.Names;

/** Language of the generated menu pages (the fixed pages are always Gujarati). */
public enum PdfLanguage {
    GU("gu", "તા.", "માણસો", "લાઈવ", "શ્રી ગણેશાય નમઃ"),
    HI("hi", "दि.", "व्यक्ति", "लाइव", "श्री गणेशाय नमः"),
    EN("en", "", "Persons", "Live", "Shree Ganeshay Namah");

    public final String code;
    /** printed before the date: "તા.14-02-2027" */
    final String datePrefix;
    public final String persons;
    final String live;
    /** the standard invocation line in this language */
    final String invocation;

    PdfLanguage(String code, String datePrefix, String persons, String live, String invocation) {
        this.code = code;
        this.datePrefix = datePrefix;
        this.persons = persons;
        this.live = live;
        this.invocation = invocation;
    }

    public static PdfLanguage of(String code) {
        for (PdfLanguage l : values()) if (l.code.equalsIgnoreCase(code)) return l;
        throw ApiException.badRequest("BAD_LANGUAGE", "Language must be gu, hi or en");
    }

    /** Name in this language; Gujarati when the translation is missing. */
    public String pick(Names n) {
        if (n == null) return "";
        String v = switch (this) {
            case GU -> n.gu();
            case HI -> n.hi();
            case EN -> n.en();
        };
        return v == null || v.isBlank() ? n.gu() : v;
    }
}
