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
    private volatile String template;

    byte[] render(MenuPrint menu) {
        Map<String, byte[]> files = new LinkedHashMap<>(assets());
        // "</" inside the data must not close the <script>
        String data = JSON.writeValueAsString(menu).replace("</", "<\\/");
        files.put("index.html", template().replace(PLACEHOLDER, data).getBytes(StandardCharsets.UTF_8));
        return htmlToPdf.print(files);
    }

    /** Package-private for tests: the HTML that would be printed. */
    String html(MenuPrint menu) {
        return template().replace(PLACEHOLDER, JSON.writeValueAsString(menu).replace("</", "<\\/"));
    }

    private String template() {
        if (template == null) {
            try (InputStream in = getClass().getResourceAsStream("/pdf/menu.html")) {
                template = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
            if (!template.contains(PLACEHOLDER)) throw new IllegalStateException("menu.html has no data placeholder");
        }
        return template;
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
