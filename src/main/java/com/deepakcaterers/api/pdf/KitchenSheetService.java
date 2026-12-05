package com.deepakcaterers.api.pdf;

import com.deepakcaterers.api.inventory.MaterialGroup;
import com.deepakcaterers.api.inventory.MaterialGroupRepository;
import com.deepakcaterers.api.inventory.Unit;
import com.deepakcaterers.api.inventory.UnitRepository;
import com.deepakcaterers.api.order.OrderDtos.Names;
import com.deepakcaterers.api.order.OrderDtos.OrderResponse;
import com.deepakcaterers.api.order.OrderService;
import com.deepakcaterers.api.requirement.RequirementDtos.Dish;
import com.deepakcaterers.api.requirement.RequirementDtos.Material;
import com.deepakcaterers.api.requirement.RequirementDtos.Requirements;
import com.deepakcaterers.api.requirement.RequirementService;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** The kitchen sheet PDF: what to cook per function and how much raw material – no prices. */
@Service
@RequiredArgsConstructor
public class KitchenSheetService {

    private final OrderService orders;
    private final RequirementService requirements;
    private final UnitRepository units;
    private final MaterialGroupRepository groups;
    private final MenuPagesRenderer renderer;
    private final Clock clock;

    record Sheet(String lang, String title, String party, String orderNo, String printed, String totalPersons,
                 Words words, List<Fn> functions, List<Row> total, String missingNote) {
    }

    record Words(String rawMaterial, String qty, String packs, String dishes, String rawMaterials, String noRecipe,
                 String none, String totalTitle) {
    }

    record Fn(String heading, String persons, List<DishRow> dishes, List<Row> materials) {
    }

    record DishRow(String name, boolean missing, String note) {
    }

    /** A raw material row, or a group heading row when {@code group} is set. */
    record Row(String group, String name, String qty, String packs) {
    }

    private static final Map<PdfLanguage, Words> WORDS = Map.of(
            PdfLanguage.GU, new Words("કાચો માલ", "જથ્થો", "પેક", "વાનગીઓ", "કાચો માલ", "રેસિપી નથી", "—", "આખા ઓર્ડરનો કુલ કાચો માલ"),
            PdfLanguage.HI, new Words("कच्चा माल", "मात्रा", "पैक", "व्यंजन", "कच्चा माल", "रेसिपी नहीं", "—", "पूरे ऑर्डर का कुल कच्चा माल"),
            PdfLanguage.EN, new Words("Raw material", "Quantity", "Packs", "Dishes", "Raw materials", "no recipe", "—", "Total raw materials for the order"));
    private static final Map<PdfLanguage, String> TITLE = Map.of(
            PdfLanguage.GU, "રસોડા માટે", PdfLanguage.HI, "रसोई के लिए", PdfLanguage.EN, "Kitchen sheet");
    private static final Map<PdfLanguage, String> MISSING = Map.of(
            PdfLanguage.GU, "⚠ જે વાનગીની રેસિપી નથી તેનો કાચો માલ આમાં ગણાયો નથી.",
            PdfLanguage.HI, "⚠ जिन व्यंजनों की रेसिपी नहीं है उनका कच्चा माल इसमें नहीं गिना गया।",
            PdfLanguage.EN, "⚠ Dishes without a recipe add nothing to these quantities.");

    public record File(String fileName, byte[] content) {
    }

    @Transactional(readOnly = true)
    public File make(Long orderId, PdfLanguage lang) {
        OrderResponse order = orders.get(orderId);
        Requirements req = requirements.calculate(order);
        return new File(fileName(order, lang), renderer.render("kitchen.html", sheet(order, req, lang)));
    }

    Sheet sheet(OrderResponse order, Requirements req, PdfLanguage lang) {
        Map<Long, Unit> unitById = units.findAll().stream().collect(Collectors.toMap(Unit::getId, Function.identity()));
        Map<String, Unit> unitByCode = unitById.values().stream().collect(Collectors.toMap(Unit::getCode, Function.identity()));
        Map<Long, MaterialGroup> groupById = groups.findAll().stream().collect(Collectors.toMap(MaterialGroup::getId, Function.identity()));

        List<Fn> functions = new ArrayList<>();
        for (int i = 0; i < req.functions().size(); i++) {
            var f = req.functions().get(i);
            List<DishRow> dishes = f.dishes().stream()
                    .map(d -> new DishRow(lang.pick(d.name()), !d.hasRecipe(), d.recipeNotes())).toList();
            List<Row> materials = f.materials().stream()
                    .map(m -> new Row(null, name(m, lang), qty(m, unitById, unitByCode, lang), null)).toList();
            functions.add(new Fn(MenuPrint.heading(order.functions().get(i), lang), f.persons() + " " + lang.persons,
                    dishes, materials));
        }
        List<Row> total = new ArrayList<>();
        Long lastGroup = -1L;
        for (Material m : req.total()) {
            if (!Objects.equals(m.groupId(), lastGroup)) {
                MaterialGroup g = m.groupId() == null ? null : groupById.get(m.groupId());
                total.add(new Row(g == null ? "—" : lang.pick(new Names(g.getNameGu(), g.getNameHi(), g.getNameEn())), null, null, null));
                lastGroup = m.groupId();
            }
            String packs = m.packs() == null ? "" : m.packs() + " " + unitName(unitById.get(m.purchaseUnitId()), lang);
            total.add(new Row(null, name(m, lang), qty(m, unitById, unitByCode, lang), packs));
        }
        String printed = LocalDateTime.now(clock.withZone(ZoneId.of("Asia/Kolkata"))).format(DateTimeFormatter.ofPattern("dd-MM-yyyy HH:mm"));
        boolean missing = req.functions().stream().flatMap(f -> f.dishes().stream()).anyMatch(d -> !d.hasRecipe());
        return new Sheet(lang.code, TITLE.get(lang), MenuPrint.of(order, lang).party().name(), order.orderNo(), printed,
                req.totalPersons() + " " + lang.persons, WORDS.get(lang), functions, total, missing ? MISSING.get(lang) : null);
    }

    private static String name(Material m, PdfLanguage lang) {
        return lang.pick(new Names(m.nameGu(), m.nameHi(), m.nameEn()));
    }

    private static String unitName(Unit u, PdfLanguage lang) {
        return u == null ? "" : lang.pick(new Names(u.getNameGu(), u.getNameHi(), u.getNameEn()));
    }

    /** "10.5 કિલો", below 1 kg / L in grams / ml: "750 ગ્રામ". */
    static String qty(Material m, Map<Long, Unit> unitById, Map<String, Unit> unitByCode, PdfLanguage lang) {
        Unit u = unitById.get(m.unitId());
        BigDecimal q = m.qty();
        if (u != null && q.compareTo(BigDecimal.ONE) < 0 && q.signum() > 0) {
            String small = "kg".equals(u.getCode()) ? "g" : "L".equals(u.getCode()) ? "ml" : null;
            if (small != null && unitByCode.containsKey(small)) {
                return number(q.multiply(BigDecimal.valueOf(1000)).setScale(0, RoundingMode.HALF_UP)) + " "
                        + unitName(unitByCode.get(small), lang);
            }
        }
        return number(q.setScale(2, RoundingMode.HALF_UP)) + " " + unitName(u, lang);
    }

    private static String number(BigDecimal n) {
        BigDecimal s = n.stripTrailingZeros();
        return (s.scale() < 0 ? s.setScale(0) : s).toPlainString();
    }

    static String fileName(OrderResponse o, PdfLanguage lang) {
        return PdfService.fileName(o, lang).replaceFirst("^DeepakCaterers_", "Kitchen_");
    }
}
