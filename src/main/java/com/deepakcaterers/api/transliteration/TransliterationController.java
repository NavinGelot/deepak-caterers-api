package com.deepakcaterers.api.transliteration;

import com.deepakcaterers.api.common.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** GET /api/v1/transliterate?text=Mewada Lalitbhai → Gujarati + Hindi suggestions. */
@RestController
@RequestMapping("/api/v1/transliterate")
@RequiredArgsConstructor
public class TransliterationController {

    private static final int MAX_LENGTH = 250;

    private final TransliterationService service;

    @GetMapping
    public TransliterationService.Response transliterate(@RequestParam String text) {
        String t = text.trim();
        if (t.isEmpty() || t.length() > MAX_LENGTH) {
            throw ApiException.badRequest("BAD_TEXT", "Text must be 1–" + MAX_LENGTH + " characters");
        }
        return service.transliterate(t);
    }
}
