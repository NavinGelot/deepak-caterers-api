package com.deepakcaterers.api.pdf;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** Where Gotenberg (Chromium as a service) runs; it turns the menu HTML into PDF pages. */
@ConfigurationProperties(prefix = "app.pdf")
public record PdfProperties(String gotenbergUrl, Duration timeout) {

    public PdfProperties {
        if (gotenbergUrl == null || gotenbergUrl.isBlank()) gotenbergUrl = "http://localhost:3000";
        if (timeout == null) timeout = Duration.ofSeconds(30);
    }
}
