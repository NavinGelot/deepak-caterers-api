package com.deepakcaterers.api.pdf;

import com.deepakcaterers.api.inventory.MaterialGroup;
import com.deepakcaterers.api.inventory.MaterialGroupRepository;
import com.deepakcaterers.api.inventory.Supplier;
import com.deepakcaterers.api.inventory.SupplierRepository;
import com.deepakcaterers.api.inventory.Unit;
import com.deepakcaterers.api.inventory.UnitRepository;
import com.deepakcaterers.api.order.OrderDtos.FunctionResponse;
import com.deepakcaterers.api.order.OrderDtos.Names;
import com.deepakcaterers.api.order.OrderDtos.OrderResponse;
import com.deepakcaterers.api.order.OrderService;
import com.deepakcaterers.api.requirement.RequirementDtos.Material;
import com.deepakcaterers.api.requirement.RequirementDtos.Requirements;
import com.deepakcaterers.api.requirement.RequirementService;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.NumberFormat;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Purchase list PDF of an order: the "whole order" raw materials (quantity, packs, supplier),
 * grouped by material group, optionally with rate, cost and total. No stock is taken into account.
 */
@Service
@RequiredArgsConstructor
public class PurchaseListService {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd-MM-yyyy");

    private final OrderService orders;
    private final RequirementService requirements;
    private final UnitRepository units;
    private final MaterialGroupRepository groups;
    private final SupplierRepository suppliers;
    private final MenuPagesRenderer renderer;
    private final Clock clock;

    record Sheet(String lang, boolean prices, String title, String party, String summary, String orderNo,
                 String printed, Words words, List<Row> rows, String totalCost, List<String> notes) {
    }

    record Words(String rawMaterial, String qty, String packs, String supplier, String rate, String cost, String total) {
    }

    /** A raw material row, or a group heading row when {@code group} is set. */
    record Row(String group, String name, String qty, String packs, String supplier, String rate, String cost) {
    }

    private static final Map<PdfLanguage, Words> WORDS = Map.of(
            PdfLanguage.GU, new Words("કાચો માલ", "જથ્થો", "પેક", "સપ્લાયર", "ભાવ", "રકમ", "કુલ અંદાજિત ખર્ચ"),
            PdfLanguage.HI, new Words("कच्चा माल", "मात्रा", "पैक", "सप्लायर", "भाव", "रकम", "कुल अनुमानित खर्च"),
            PdfLanguage.EN, new Words("Raw material", "Quantity", "Packs", "Supplier", "Rate", "Cost", "Estimated total"));
    private static final Map<PdfLanguage, String> TITLE = Map.of(
            PdfLanguage.GU, "ખરીદી યાદી", PdfLanguage.HI, "खरीद सूची", PdfLanguage.EN, "Purchase list");
    private static final Map<PdfLanguage, String> NO_RECIPE = Map.of(
            PdfLanguage.GU, "⚠ %d વાનગીની રેસિપી નથી – તેનો કાચો માલ આ યાદીમાં નથી.",
            PdfLanguage.HI, "⚠ %d व्यंजनों की रेसिपी नहीं – उनका कच्चा माल इस सूची में नहीं है।",
            PdfLanguage.EN, "⚠ %d dishes have no recipe – their raw materials are not on this list.");
    private static final Map<PdfLanguage, String> NO_RATE = Map.of(
            PdfLanguage.GU, "⚠ ભાવ વગરના કાચા માલનો ખર્ચ કુલમાં ગણાયો નથી.",
            PdfLanguage.HI, "⚠ बिना भाव वाले कच्चे माल का खर्च कुल में नहीं गिना गया।",
            PdfLanguage.EN, "⚠ Raw materials without a rate are not in the total.");

    public record File(String fileName, byte[] content) {
    }

    @Transactional(readOnly = true)
    public File make(Long orderId, PdfLanguage lang, boolean prices) {
        OrderResponse order = orders.get(orderId);
        Requirements req = requirements.calculate(order);
        String name = PdfService.fileName(order, lang).replaceFirst("^DeepakCaterers_", "Purchase_");
        return new File(name, renderer.render("purchase.html", sheet(order, req, lang, prices)));
    }

    Sheet sheet(OrderResponse order, Requirements req, PdfLanguage lang, boolean prices) {
        Map<Long, Unit> unitById = units.findAll().stream().collect(Collectors.toMap(Unit::getId, Function.identity()));
        Map<String, Unit> unitByCode = unitById.values().stream().collect(Collectors.toMap(Unit::getCode, Function.identity()));
        Map<Long, MaterialGroup> groupById = groups.findAll().stream().collect(Collectors.toMap(MaterialGroup::getId, Function.identity()));
        Map<Long, String> supplierName = suppliers.findAll().stream().collect(Collectors.toMap(Supplier::getId, Supplier::getName));

        List<Row> rows = new ArrayList<>();
        Long lastGroup = -1L;
        for (Material m : req.total()) {
            if (!Objects.equals(m.groupId(), lastGroup)) {
                MaterialGroup g = m.groupId() == null ? null : groupById.get(m.groupId());
                rows.add(new Row(g == null ? "—" : lang.pick(new Names(g.getNameGu(), g.getNameHi(), g.getNameEn())),
                        null, null, null, null, null, null));
                lastGroup = m.groupId();
            }
            String packs = m.packs() == null ? "" : m.packs() + " " + KitchenSheetService.unitName(unitById.get(m.purchaseUnitId()), lang);
            Unit base = unitById.get(m.unitId());
            String rate = !prices || m.rate() == null ? null : money(m.rate()) + " / " + KitchenSheetService.unitName(base, lang);
            String cost = !prices || m.cost() == null ? null : money(m.cost().setScale(0, RoundingMode.HALF_UP));
            rows.add(new Row(null, KitchenSheetService.name(m, lang), KitchenSheetService.qty(m, unitById, unitByCode, lang),
                    packs, m.supplierId() == null ? null : supplierName.get(m.supplierId()), rate, cost));
        }

        List<LocalDate> dates = order.functions().stream().map(FunctionResponse::date).filter(Objects::nonNull)
                .sorted(Comparator.naturalOrder()).toList();
        String when = dates.isEmpty() ? "" : dates.getFirst().equals(dates.getLast()) ? dates.getFirst().format(DATE)
                : dates.getFirst().format(DATE) + " – " + dates.getLast().format(DATE);
        String summary = (when.isEmpty() ? "" : when + " · ") + req.totalPersons() + " " + lang.persons;
        List<String> notes = new ArrayList<>();
        if (!req.dishesWithoutRecipe().isEmpty()) notes.add(NO_RECIPE.get(lang).formatted(req.dishesWithoutRecipe().size()));
        if (prices && !req.withoutRate().isEmpty()) notes.add(NO_RATE.get(lang));
        String printed = LocalDateTime.now(clock.withZone(ZoneId.of("Asia/Kolkata"))).format(DateTimeFormatter.ofPattern("dd-MM-yyyy HH:mm"));
        return new Sheet(lang.code, prices, TITLE.get(lang), MenuPrint.of(order, lang).party().name(), summary,
                order.orderNo(), printed, WORDS.get(lang), rows,
                prices ? money(req.totalCost().setScale(0, RoundingMode.HALF_UP)) : null, notes);
    }

    /** "₹ 1,23,456" / "₹ 45.50" – Indian grouping. */
    static String money(BigDecimal n) {
        NumberFormat f = NumberFormat.getNumberInstance(Locale.forLanguageTag("en-IN"));
        f.setMaximumFractionDigits(2);
        f.setMinimumFractionDigits(n.stripTrailingZeros().scale() > 0 ? 2 : 0);
        return "₹ " + f.format(n);
    }
}
