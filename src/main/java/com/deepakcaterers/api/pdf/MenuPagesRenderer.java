package com.deepakcaterers.api.pdf;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

/** Fills pdf/menu.html with the menu and has it printed: the middle (menu) pages of the PDF. */
@Component
@RequiredArgsConstructor
class MenuPagesRenderer {

    private static final ObjectMapper JSON = JsonMapper.builder().build();
    private static final String PLACEHOLDER = "/*__MENU_DATA__*/null";

    private final HtmlToPdf htmlToPdf;
    private volatile Map<String, byte[]> assets;
    private final Map<String, String> templates = new java.util.concurrent.ConcurrentHashMap<>();

    byte[] render(MenuPrint menu) {
        return render("menu.html", menu);
    }

    /** Fills /pdf/{template} with {@code data} (as JSON) and prints it with the embedded fonts. */
    byte[] render(String template, Object data) {
        Map<String, byte[]> files = new LinkedHashMap<>(assets());
        files.put("index.html", html(template, data).getBytes(StandardCharsets.UTF_8));
        return htmlToPdf.print(files);
    }

    /** Package-private for tests: the HTML that would be printed. */
    String html(MenuPrint menu) {
        return html("menu.html", menu);
    }

    String html(String template, Object data) {
        // "</" inside the data must not close the <script>
        return template(template).replace(PLACEHOLDER, JSON.writeValueAsString(data).replace("</", "<\\/"));
    }

    private String template(String name) {
        return templates.computeIfAbsent(name, n -> {
            String t;
            try (InputStream in = getClass().getResourceAsStream("/pdf/" + n)) {
                t = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
            if (!t.contains(PLACEHOLDER)) throw new IllegalStateException(n + " has no data placeholder");
            return t;
        });
    }

    /** fonts.css + font files, sent along with the page. */
    private Map<String, byte[]> assets() {
        if (assets == null) {
            Map<String, byte[]> m = new LinkedHashMap<>();
            try {
                for (Resource r : new PathMatchingResourcePatternResolver().getResources("classpath:/pdf/fonts/*")) {
                    String name = r.getFilename();
                    if (name == null || !(name.endsWith(".css") || name.endsWith(".woff2"))) continue;
                    try (InputStream in = r.getInputStream()) {
                        m.put(name, in.readAllBytes());
                    }
                }
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
            if (!m.containsKey("fonts.css")) throw new IllegalStateException("pdf/fonts/fonts.css missing");
            assets = Map.copyOf(m);
        }
        return assets;
    }
}
