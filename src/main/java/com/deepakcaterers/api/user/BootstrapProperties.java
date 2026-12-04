package com.deepakcaterers.api.user;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** First account, created on startup only when there are no users yet. */
@ConfigurationProperties(prefix = "app.bootstrap")
public record BootstrapProperties(String username, String password, String name) {

    boolean isConfigured() {
        return username != null && !username.isBlank() && password != null && !password.isBlank();
    }
}
