package com.deepakcaterers.api.pdf;

import com.deepakcaterers.api.order.OrderDtos.FunctionResponse;
import com.deepakcaterers.api.order.OrderDtos.LineResponse;
import com.deepakcaterers.api.order.OrderDtos.OrderResponse;
import com.deepakcaterers.api.order.OrderDtos.PartyText;
import com.deepakcaterers.api.order.OrderDtos.SectionResponse;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * What the menu pages print, in one language – the same rules as the preview in the Menu Builder
 * (menuLayout.ts): headings "તા.14-02-2027 બપોરે જમણવાર", "લાઈવ" before live dishes, "A / B" for
 * choices, dishes without category first, categories balanced over two columns.
 */
public record MenuPrint(String lang, String invocation, Party party, List<Fn> functions) {

    public record Party(String name, String locality, String venue) {
    }

    public record Fn(String heading, String persons, List<String> plain, List<List<Section>> columns) {
    }

    public record Section(String heading, List<String> lines) {
    }

    /** The invocation the order starts with unless changed; printed in the PDF language. */
    static final String DEFAULT_INVOCATION = "શ્રી ગણેશાય નમઃ";
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd-MM-yyyy");

    public static MenuPrint of(OrderResponse o, PdfLanguage lang) {
        String inv = o.invocation() == null ? "" : o.invocation().trim();
        if (inv.equals(DEFAULT_INVOCATION)) inv = lang.invocation;

        PartyText own = switch (lang) {
            case GU -> o.gu();
            case HI -> o.hi();
            case EN -> null;
        };
        Party party = new Party(
                or(own == null ? null : own.partyName(), o.partyName()),
                or(own == null ? null : own.locality(), o.locality()),
                or(own == null ? null : own.venue(), o.venue()));

        List<Fn> functions = o.functions().stream().map(f -> function(f, lang)).toList();
        return new MenuPrint(lang.code, inv, party, functions);
    }

    /** "તા.14-02-2027 બપોરે જમણવાર" – date, time and occasion (or own heading) in the language. */
    public static String heading(FunctionResponse f, PdfLanguage lang) {
        String date = f.date() == null ? "" : lang.datePrefix + f.date().format(DATE);
        String title = f.customTitle() != null && !f.customTitle().isBlank() ? f.customTitle().trim()
                : f.typeName() == null ? "" : lang.pick(f.typeName());
        String time = f.timeName() == null ? "" : lang.pick(f.timeName());
        return Stream.of(date, time, title).filter(s -> !s.isBlank()).collect(Collectors.joining(" "));
    }

    private static Fn function(FunctionResponse f, PdfLanguage lang) {
        String heading = heading(f, lang);

        List<String> plain = new ArrayList<>();
        List<Section> headed = new ArrayList<>();
        for (SectionResponse s : f.sections()) {
            List<String> lines = lines(s.lines(), lang);
            if (s.categoryId() == null || s.name() == null) plain.addAll(lines);
            else headed.add(new Section(lang.pick(s.name()), lines));
        }

        // balance: fill the left column until it holds about half of all lines (+1.5 per heading)
        double total = headed.stream().mapToDouble(MenuPrint::weight).sum();
        List<Section> left = new ArrayList<>();
        List<Section> right = new ArrayList<>();
        double acc = 0;
        for (Section s : headed) {
            if (left.isEmpty() || acc + weight(s) / 2 <= total / 2) {
                left.add(s);
                acc += weight(s);
            } else {
                right.add(s);
            }
        }
        return new Fn(heading, f.persons() + " " + lang.persons, plain, List.of(left, right));
    }

    private static double weight(Section s) {
        return s.lines().size() + 1.5;
    }

    private static List<String> lines(List<LineResponse> lines, PdfLanguage lang) {
        List<String> out = new ArrayList<>();
        for (LineResponse l : lines) {
            String name = (l.live() ? lang.live + " " : "") + lang.pick(l.name());
            if (l.choiceWithPrevious() && !out.isEmpty()) out.set(out.size() - 1, out.getLast() + " / " + name);
            else out.add(name);
        }
        return out;
    }

    private static String or(String preferred, String fallback) {
        return preferred != null && !preferred.isBlank() ? preferred.trim() : Objects.requireNonNullElse(fallback, "");
    }
}
