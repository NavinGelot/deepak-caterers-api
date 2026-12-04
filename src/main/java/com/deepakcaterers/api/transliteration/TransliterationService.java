package com.deepakcaterers.api.transliteration;

import com.deepakcaterers.api.transliteration.TransliterationClient.Lang;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * "Mewada Lalitbhai, Deesa" → Gujarati / Hindi. Each latin word is looked up separately
 * (better results for names); spaces, commas, dashes and digits are kept as they are.
 * Results are cached, so typing the same names again is instant.
 */
@Service
@RequiredArgsConstructor
public class TransliterationService {

    private static final Pattern TOKEN = Pattern.compile("[A-Za-z]+|[^A-Za-z]+");
    private static final int MAX_CACHE = 5_000;

    private final TransliterationClient client;
    private final ExecutorService pool = Executors.newVirtualThreadPerTaskExecutor();
    private final Map<String, List<String>> cache = Collections.synchronizedMap(
            new LinkedHashMap<>(256, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<String, List<String>> eldest) {
                    return size() > MAX_CACHE;
                }
            });

    /** One word of the input and the spellings offered for it (best first). */
    public record Word(String source, List<String> options) {
    }

    /** {@code text} = best guess for the whole input; {@code words} lets the screen offer other spellings. */
    public record Result(String text, List<Word> words) {
    }

    public record Response(boolean available, Result gu, Result hi) {
    }

    public Response transliterate(String input) {
        List<String> tokens = new ArrayList<>();
        Matcher m = TOKEN.matcher(input);
        while (m.find()) tokens.add(m.group());

        CompletableFuture<Result> gu = CompletableFuture.supplyAsync(() -> build(tokens, Lang.GU), pool);
        CompletableFuture<Result> hi = CompletableFuture.supplyAsync(() -> build(tokens, Lang.HI), pool);
        Result g = gu.join();
        Result h = hi.join();
        boolean anyLatin = tokens.stream().anyMatch(t -> Character.isLetter(t.charAt(0)) && t.charAt(0) < 128);
        boolean available = !anyLatin || !g.words().stream().allMatch(w -> w.options().isEmpty());
        return new Response(available, g, h);
    }

    private Result build(List<String> tokens, Lang lang) {
        // look the words up in parallel
        Map<String, CompletableFuture<List<String>>> lookups = new LinkedHashMap<>();
        for (String t : tokens) {
            if (isLatinWord(t)) {
                lookups.computeIfAbsent(t.toLowerCase(), w -> CompletableFuture.supplyAsync(() -> lookup(w, lang), pool));
            }
        }
        StringBuilder text = new StringBuilder();
        List<Word> words = new ArrayList<>();
        for (String t : tokens) {
            if (!isLatinWord(t)) {
                text.append(t);
                continue;
            }
            List<String> options = lookups.get(t.toLowerCase()).join();
            words.add(new Word(t, options));
            text.append(options.isEmpty() ? t : options.getFirst());
        }
        return new Result(text.toString(), words);
    }

    private List<String> lookup(String word, Lang lang) {
        String key = lang + ":" + word;
        List<String> hit = cache.get(key);
        if (hit != null) return hit;
        List<String> found = client.candidates(word, lang);
        if (!found.isEmpty()) cache.put(key, List.copyOf(found)); // don't cache failures
        return found;
    }

    private static boolean isLatinWord(String t) {
        char c = t.charAt(0);
        return (c >= 'A' && c <= 'Z') || (c >= 'a' && c <= 'z');
    }
}
