package com.deepakcaterers.api.transliteration;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Where English → Gujarati / Hindi suggestions come from (Google Input Tools, the engine behind
 * Google's Indic keyboards). Unofficial but free; if it is slow or down, suggestions are simply empty.
 */
@ConfigurationProperties(prefix = "app.transliteration")
public record TransliterationProperties(String url, Duration timeout, boolean enabled) {

    public TransliterationProperties {
        if (url == null || url.isBlank()) url = "https://inputtools.google.com/request";
        if (timeout == null) timeout = Duration.ofSeconds(3);
    }
}
