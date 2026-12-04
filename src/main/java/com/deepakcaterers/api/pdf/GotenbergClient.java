package com.deepakcaterers.api.pdf;

import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * Gotenberg 8: POST /forms/chromium/convert/html with index.html + assets as multipart "files".
 * Chromium waits until the page's layout script sets window.menuReady.
 */
@Slf4j
@Component
class GotenbergClient implements HtmlToPdf {

    private final PdfProperties props;
    private final HttpClient http;

    GotenbergClient(PdfProperties props) {
        this.props = props;
        this.http = HttpClient.newBuilder().connectTimeout(java.time.Duration.ofSeconds(5)).build();
    }

    @Override
    public byte[] print(Map<String, byte[]> files) {
        Map<String, String> fields = new LinkedHashMap<>();
        fields.put("paperWidth", "8.27");     // A4 in inches
        fields.put("paperHeight", "11.69");
        fields.put("marginTop", "0");
        fields.put("marginBottom", "0");
        fields.put("marginLeft", "0");
        fields.put("marginRight", "0");
        fields.put("preferCssPageSize", "true");
        fields.put("printBackground", "true");
        fields.put("waitForExpression", "window.menuReady === true");

        String boundary = "----dc" + UUID.randomUUID().toString().replace("-", "");
        byte[] body = multipart(boundary, fields, files);
        HttpRequest req = HttpRequest.newBuilder(URI.create(trimSlash(props.gotenbergUrl()) + "/forms/chromium/convert/html"))
                .timeout(props.timeout())
                .header("Content-Type", "multipart/form-data; boundary=" + boundary)
                .POST(HttpRequest.BodyPublishers.ofByteArray(body))
                .build();
        try {
            HttpResponse<byte[]> res = http.send(req, HttpResponse.BodyHandlers.ofByteArray());
            if (res.statusCode() != 200) {
                String msg = new String(res.body(), StandardCharsets.UTF_8);
                log.error("Gotenberg answered {}: {}", res.statusCode(), msg.length() > 500 ? msg.substring(0, 500) : msg);
                throw new PdfServiceUnavailable("PDF service answered " + res.statusCode(), null);
            }
            return res.body();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new PdfServiceUnavailable("Interrupted", e);
        } catch (java.io.IOException e) {
            log.error("PDF service not reachable at {}: {}", props.gotenbergUrl(), e.toString());
            throw new PdfServiceUnavailable("PDF service not reachable", e);
        }
    }

    private static byte[] multipart(String boundary, Map<String, String> fields, Map<String, byte[]> files) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        String dash = "--" + boundary + "\r\n";
        fields.forEach((k, v) -> {
            write(out, dash + "Content-Disposition: form-data; name=\"" + k + "\"\r\n\r\n" + v + "\r\n");
        });
        files.forEach((name, content) -> {
            write(out, dash + "Content-Disposition: form-data; name=\"files\"; filename=\"" + name + "\"\r\n"
                    + "Content-Type: application/octet-stream\r\n\r\n");
            out.writeBytes(content);
            write(out, "\r\n");
        });
        write(out, "--" + boundary + "--\r\n");
        return out.toByteArray();
    }

    private static void write(ByteArrayOutputStream out, String s) {
        out.writeBytes(s.getBytes(StandardCharsets.UTF_8));
    }

    private static String trimSlash(String s) {
        return s.endsWith("/") ? s.substring(0, s.length() - 1) : s;
    }
}
