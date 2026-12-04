package com.deepakcaterers.api.support;

import io.zonky.test.db.postgres.embedded.EmbeddedPostgres;
import java.io.IOException;
import java.io.UncheckedIOException;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/**
 * Gives every integration test a real PostgreSQL 16 – no Docker needed.
 * <ul>
 *   <li>Default: starts an embedded PostgreSQL once per test run (zonky).</li>
 *   <li>If TEST_DB_URL is set (e.g. CI, or a machine where embedded PG can't run),
 *       that database is used instead, with TEST_DB_USERNAME / TEST_DB_PASSWORD.</li>
 * </ul>
 */
public abstract class PostgresTestSupport {

    private static EmbeddedPostgres embedded;

    @DynamicPropertySource
    static void datasource(DynamicPropertyRegistry registry) {
        String url = System.getenv("TEST_DB_URL");
        if (url != null && !url.isBlank()) {
            registry.add("spring.datasource.url", () -> url);
            registry.add("spring.datasource.username", () -> env("TEST_DB_USERNAME", "postgres"));
            registry.add("spring.datasource.password", () -> env("TEST_DB_PASSWORD", ""));
            return;
        }
        EmbeddedPostgres pg = start();
        registry.add("spring.datasource.url", () -> pg.getJdbcUrl("postgres", "postgres"));
        registry.add("spring.datasource.username", () -> "postgres");
        registry.add("spring.datasource.password", () -> "");
    }

    private static synchronized EmbeddedPostgres start() {
        if (embedded == null) {
            try {
                embedded = EmbeddedPostgres.builder().start();
                Runtime.getRuntime().addShutdownHook(new Thread(() -> {
                    try {
                        embedded.close();
                    } catch (IOException ignored) {
                        // shutting down anyway
                    }
                }));
            } catch (IOException e) {
                throw new UncheckedIOException(
                        "Could not start embedded PostgreSQL (set TEST_DB_URL to use another database)", e);
            }
        }
        return embedded;
    }

    private static String env(String name, String fallback) {
        String v = System.getenv(name);
        return v == null ? fallback : v;
    }
}
