package com.deepakcaterers.api.inventory;

import com.deepakcaterers.api.common.ApiException;
import com.deepakcaterers.api.inventory.ProductDtos.ProductRequest;
import com.deepakcaterers.api.inventory.ProductDtos.ProductResponse;
import com.deepakcaterers.api.inventory.ProductDtos.RateResponse;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Raw materials: names in 3 languages, unit, pack, rate (with history), minimum stock, supplier. */
@Service
@RequiredArgsConstructor
public class ProductService {

    static final ZoneId INDIA = ZoneId.of("Asia/Kolkata");

    private final ProductRepository products;
    private final ProductRateRepository rates;
    private final UnitRepository units;
    private final MaterialGroupRepository groups;
    private final SupplierRepository suppliers;
    private final ProductUsage usage;
    private final Clock clock;

    public record Filter(String q, Long groupId, boolean activeOnly) {
    }

    /** By group order, then Gujarati name. A few hundred rows at most – filtered in memory. */
    @Transactional(readOnly = true)
    public List<ProductResponse> list(Filter f) {
        Map<Long, Integer> groupOrder = groups.findAll().stream()
                .collect(Collectors.toMap(MaterialGroup::getId, MaterialGroup::getSortOrder));
        Map<Long, Unit> unitById = unitsById();
        Map<Long, LocalDate> rateFrom = latestRateDates();
        String needle = f.q() == null || f.q().isBlank() ? null : f.q().trim().toLowerCase();
        Stream<Product> s = products.findAll().stream();
        if (f.activeOnly()) s = s.filter(Product::isActive);
        if (f.groupId() != null) s = s.filter(p -> f.groupId().equals(p.getGroupId()));
        if (needle != null) s = s.filter(p -> p.matches(needle));
        return s.sorted(Comparator
                        .comparing((Product p) -> p.getGroupId() == null ? Integer.MAX_VALUE
                                : groupOrder.getOrDefault(p.getGroupId(), Integer.MAX_VALUE - 1))
                        .thenComparing(Product::getNameGu))
                .map(p -> response(p, unitById, rateFrom.get(p.getId())))
                .toList();
    }

    @Transactional
    public ProductResponse create(ProductRequest req, Long userId) {
        if (products.existsByNameGuIgnoreCase(req.nameGu().trim())) throw nameTaken();
        Product p = new Product();
        apply(p, req);
        p.setActive(req.active() == null || req.active());
        products.saveAndFlush(p);
        if (req.rate() != null) addRate(p, req.rate(), req.rateFrom(), userId);
        return get(p.getId());
    }

    @Transactional
    public ProductResponse update(Long id, ProductRequest req, Long userId) {
        Product p = find(id);
        if (products.existsByNameGuIgnoreCaseAndIdNot(req.nameGu().trim(), id)) throw nameTaken();
        apply(p, req);
        if (req.active() != null) p.setActive(req.active());
        if (req.rate() != null && (p.getRate() == null || req.rate().compareTo(p.getRate()) != 0)) {
            addRate(p, req.rate(), req.rateFrom(), userId);
        }
        products.saveAndFlush(p);
        return get(id);
    }

    /** Deletes the raw material – unless a recipe uses it; then it can only be hidden. */
    @Transactional
    public void delete(Long id) {
        Product p = find(id);
        if (usage.productUsed(id)) {
            throw ApiException.conflict("IN_USE", "A recipe uses this raw material – hide it instead of deleting");
        }
        products.delete(p);
    }

    @Transactional(readOnly = true)
    public List<RateResponse> rateHistory(Long id) {
        find(id);
        return rates.findAllByProductIdOrderByEffectiveFromDescIdDesc(id).stream().map(RateResponse::of).toList();
    }

    @Transactional(readOnly = true)
    public ProductResponse get(Long id) {
        Product p = find(id);
        LocalDate from = rates.findFirstByProductIdOrderByEffectiveFromDescIdDesc(id).map(ProductRate::getEffectiveFrom).orElse(null);
        return response(p, unitsById(), from);
    }

    // ---------------------------------------------------------------- helpers

    LocalDate today() {
        return LocalDate.now(clock.withZone(INDIA));
    }

    /** Adds a rate change; the product's current rate is always the latest one by date. */
    private void addRate(Product p, BigDecimal rate, LocalDate from, Long userId) {
        ProductRate r = new ProductRate();
        r.setProductId(p.getId());
        r.setRate(rate);
        r.setEffectiveFrom(from == null ? today() : from);
        r.setCreatedBy(userId);
        rates.saveAndFlush(r);
        p.setRate(rates.findFirstByProductIdOrderByEffectiveFromDescIdDesc(p.getId()).orElseThrow().getRate());
    }

    private void apply(Product p, ProductRequest req) {
        Unit unit = units.findById(req.unitId())
                .orElseThrow(() -> ApiException.badRequest("UNIT_NOT_FOUND", "Unit does not exist"));
        if (!unit.isBase()) throw ApiException.badRequest("NOT_A_BASE_UNIT", "Choose kg, L, piece, bunch, bottle, cylinder or packet");
        if ((req.purchaseUnitId() == null) != (req.purchaseSize() == null)) {
            throw ApiException.badRequest("PACK_INCOMPLETE", "Give both the pack and how much is in one pack");
        }
        if (req.purchaseUnitId() != null) {
            Unit pack = units.findById(req.purchaseUnitId())
                    .orElseThrow(() -> ApiException.badRequest("UNIT_NOT_FOUND", "Unit does not exist"));
            if (pack.getKind() != Unit.Kind.PACK) throw ApiException.badRequest("NOT_A_PACK", "Choose tin, bag, box, crate or can");
        }
        if (req.groupId() != null && !groups.existsById(req.groupId())) {
            throw ApiException.badRequest("GROUP_NOT_FOUND", "Group does not exist");
        }
        if (req.supplierId() != null && !suppliers.existsById(req.supplierId())) {
            throw ApiException.badRequest("SUPPLIER_NOT_FOUND", "Supplier does not exist");
        }
        p.setNameGu(req.nameGu().trim());
        p.setNameHi(blank(req.nameHi()));
        p.setNameEn(blank(req.nameEn()));
        p.setGroupId(req.groupId());
        p.setUnitId(unit.getId());
        p.setPurchaseUnitId(req.purchaseUnitId());
        p.setPurchaseSize(req.purchaseSize());
        p.setMinStock(req.minStock());
        p.setSupplierId(req.supplierId());
    }

    private Map<Long, Unit> unitsById() {
        return units.findAll().stream().collect(Collectors.toMap(Unit::getId, Function.identity()));
    }

    private Map<Long, LocalDate> latestRateDates() {
        return rates.findAll().stream().collect(Collectors.toMap(ProductRate::getProductId, ProductRate::getEffectiveFrom,
                (a, b) -> a.isAfter(b) ? a : b));
    }

    private static ProductResponse response(Product p, Map<Long, Unit> unitById, LocalDate rateFrom) {
        Unit u = unitById.get(p.getUnitId());
        return new ProductResponse(p.getId(), p.getNameGu(), p.getNameHi(), p.getNameEn(), p.getGroupId(), p.getUnitId(),
                u == null ? null : u.getCode(), p.getPurchaseUnitId(), p.getPurchaseSize(), p.getRate(), rateFrom,
                p.getMinStock(), p.getSupplierId(), p.isActive());
    }

    private Product find(Long id) {
        return products.findById(id).orElseThrow(() -> ApiException.notFound("NOT_FOUND", "Raw material not found"));
    }

    private static String blank(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    private static ApiException nameTaken() {
        return ApiException.conflict("NAME_TAKEN", "A raw material with this Gujarati name already exists");
    }
}
