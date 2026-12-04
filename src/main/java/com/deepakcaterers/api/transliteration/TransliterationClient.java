package com.deepakcaterers.api.transliteration;

import java.util.List;

/** Candidates for ONE latin word in a target script, best first. Empty when unknown or unavailable. */
public interface TransliterationClient {

    List<String> candidates(String word, Lang lang);

    enum Lang {
        GU("gu-t-i0-und"),
        HI("hi-t-i0-und");

        /** Google Input Tools "input tool code" */
        final String itc;

        Lang(String itc) {
            this.itc = itc;
        }
    }
}
