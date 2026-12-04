package com.deepakcaterers.api.transliteration;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

/**
 * Calls https://inputtools.google.com/request?text=lalitbhai&itc=gu-t-i0-und&num=5 which answers
 * ["SUCCESS",[["lalitbhai",["લલિતભાઈ","લલીતભાઈ",…],[],{…}]]]. Any problem → empty list (logged).
 */
@Slf4j
@Component
class GoogleInputToolsClient implements TransliterationClient {

    private static final ObjectMapper JSON = JsonMapper.builder().build();

    private final TransliterationProperties props;
    private final HttpClient http;

    GoogleInputToolsClient(TransliterationProperties props) {
        this.props = props;
        this.http = HttpClient.newBuilder().connectTimeout(props.timeout()).build();
    }

    @Override
    public List<String> candidates(String word, Lang lang) {
        if (!props.enabled()) return List.of();
        String url = props.url() + "?text=" + URLEncoder.encode(word, StandardCharsets.UTF_8)
                + "&itc=" + lang.itc + "&num=5&cp=0&cs=1&ie=utf-8&oe=utf-8&app=deepak-caterers";
        try {
            HttpRequest req = HttpRequest.newBuilder(URI.create(url)).timeout(props.timeout()).GET().build();
            HttpResponse<String> res = http.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (res.statusCode() != 200) {
                log.warn("Transliteration service answered {} for '{}'", res.statusCode(), word);
                return List.of();
            }
            return parse(res.body());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return List.of();
        } catch (Exception e) {
            log.warn("Transliteration service unavailable: {}", e.toString());
            return List.of();
        }
    }

    /** Package-private for tests. */
    static List<String> parse(String body) {
        JsonNode root = JSON.readTree(body);
        if (!root.isArray() || !"SUCCESS".equals(root.path(0).asString(""))) return List.of();
        List<String> out = new ArrayList<>();
        for (JsonNode c : root.path(1).path(0).path(1)) {
            String s = c.asString("").trim();
            if (!s.isEmpty() && !out.contains(s)) out.add(s);
        }
        return out;
    }
}
