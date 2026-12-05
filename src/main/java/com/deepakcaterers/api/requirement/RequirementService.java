package com.deepakcaterers.api.requirement;

import com.deepakcaterers.api.inventory.MaterialGroup;
import com.deepakcaterers.api.inventory.MaterialGroupRepository;
import com.deepakcaterers.api.inventory.Product;
import com.deepakcaterers.api.inventory.ProductRate;
import com.deepakcaterers.api.inventory.ProductRateRepository;
import com.deepakcaterers.api.inventory.ProductRepository;
import com.deepakcaterers.api.inventory.Unit;
import com.deepakcaterers.api.inventory.UnitRepository;
import com.deepakcaterers.api.order.OrderDtos.FunctionResponse;
import com.deepakcaterers.api.order.OrderDtos.LineResponse;
import com.deepakcaterers.api.order.OrderDtos.OrderResponse;
import com.deepakcaterers.api.order.OrderDtos.SectionResponse;
import com.deepakcaterers.api.order.OrderService;
import com.deepakcaterers.api.recipe.Recipe;
import com.deepakcaterers.api.recipe.RecipeLine;
import com.deepakcaterers.api.recipe.RecipeRepository;
import com.deepakcaterers.api.requirement.RequirementDtos.Dish;
import com.deepakcaterers.api.requirement.RequirementDtos.FunctionNeeds;
import com.deepakcaterers.api.requirement.RequirementDtos.Material;
import com.deepakcaterers.api.requirement.RequirementDtos.Requirements;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Raw materials an order needs. For every dish of a function: recipe quantity × persons ÷ recipe
 * persons (a fixed line as it is), + wastage %, in the raw material's own unit. Cost uses the rate
 * that applied on the function's date (dates before the first rate use the first rate).
 * Every dish is counted, also both dishes of a choice "A / B".
 */
@Service
@RequiredArgsConstructor
public class RequirementService {

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    private final OrderService orders;
    private final RecipeRepository recipes;
    private final ProductRepository products;
    private final ProductRateRepository rates;
    private final UnitRepository units;
    private final MaterialGroupRepository groups;

    @Transactional(readOnly = true)
    public Requirements calculate(Long orderId) {
        return calculate(orders.get(orderId));
    }

    @Transactional(readOnly = true)
    public Requirements calculate(OrderResponse order) {
        List<Long> itemIds = order.functions().stream().flatMap(f -> f.sections().stream())
                .flatMap(s -> s.lines().stream()).map(LineResponse::itemId).filter(Objects::nonNull).distinct().toList();
        Map<Long, Recipe> recipeByItem = recipes.findAllByItemIdIn(itemIds).stream()
                .collect(Collectors.toMap(Recipe::getItemId, Function.identity()));
        Map<Long, Unit> unitById = units.findAll().stream().collect(Collectors.toMap(Unit::getId, Function.identity()));
        Map<Long, Product> productById = products.findAllById(recipeByItem.values().stream()
                        .flatMap(r -> r.getLines().stream()).map(RecipeLine::getProductId).distinct().toList())
                .stream().collect(Collectors.toMap(Product::getId, Function.identity()));
        Map<Long, Integer> groupOrder = groups.findAll().stream()
                .collect(Collectors.toMap(MaterialGroup::getId, MaterialGroup::getSortOrder));
        Comparator<Material> order_ = Comparator
                .comparing((Material m) -> m.groupId() == null ? Integer.MAX_VALUE : groupOrder.getOrDefault(m.groupId(), Integer.MAX_VALUE - 1))
                .thenComparing(Material::nameGu);
        RateLookup rateOn = new RateLookup(rates);

        List<FunctionNeeds> functions = new ArrayList<>();
        Map<Long, BigDecimal> totalQty = new LinkedHashMap<>();
        Map<Long, BigDecimal> totalCost = new HashMap<>();
        Map<Long, Dish> withoutRecipe = new LinkedHashMap<>();
        int number = 0;
        for (FunctionResponse f : order.functions()) {
            number++;
            Map<Long, BigDecimal> qty = new LinkedHashMap<>();
            List<Dish> dishes = new ArrayList<>();
            for (SectionResponse s : f.sections()) {
                for (LineResponse l : s.lines()) {
                    Recipe r = l.itemId() == null ? null : recipeByItem.get(l.itemId());
                    Dish d = new Dish(l.itemId(), l.name(), r != null, r == null ? null : r.getNotes());
                    dishes.add(d);
                    if (r == null) {
                        if (l.itemId() != null) withoutRecipe.putIfAbsent(l.itemId(), d);
                        continue;
                    }
                    for (RecipeLine rl : r.getLines()) {
                        Unit u = unitById.get(rl.getUnitId());
                        BigDecimal base = rl.getQty().multiply(u.getFactor() == null ? BigDecimal.ONE : u.getFactor());
                        if (!rl.isFixed()) {
                            base = base.multiply(BigDecimal.valueOf(f.persons()))
                                    .divide(BigDecimal.valueOf(r.getBatchPersons()), 6, RoundingMode.HALF_UP);
                        }
                        base = base.multiply(BigDecimal.ONE.add(rl.getWastagePct().divide(HUNDRED, 6, RoundingMode.HALF_UP)));
                        qty.merge(rl.getProductId(), base, BigDecimal::add);
                    }
                }
            }
            List<Material> materials = new ArrayList<>();
            BigDecimal cost = BigDecimal.ZERO;
            for (Map.Entry<Long, BigDecimal> e : qty.entrySet()) {
                Product p = productById.get(e.getKey());
                BigDecimal rate = rateOn.rate(p, f.date());
                BigDecimal c = rate == null ? null : e.getValue().multiply(rate).setScale(2, RoundingMode.HALF_UP);
                if (c != null) {
                    cost = cost.add(c);
                    totalCost.merge(p.getId(), c, BigDecimal::add);
                }
                totalQty.merge(p.getId(), e.getValue(), BigDecimal::add);
                materials.add(material(p, unitById, e.getValue(), rate, c));
            }
            materials.sort(order_);
            functions.add(new FunctionNeeds(number, f.date(), f.timeName(), f.typeName(), f.customTitle(), f.persons(),
                    dishes, materials, cost, perPlate(cost, f.persons())));
        }

        List<Material> total = new ArrayList<>();
        for (Map.Entry<Long, BigDecimal> e : totalQty.entrySet()) {
            Product p = productById.get(e.getKey());
            total.add(material(p, unitById, e.getValue(), p.getRate(), totalCost.get(p.getId())));
        }
        total.sort(order_);
        BigDecimal sum = functions.stream().map(FunctionNeeds::cost).reduce(BigDecimal.ZERO, BigDecimal::add);
        int persons = functions.stream().mapToInt(FunctionNeeds::persons).sum();
        return new Requirements(order.id(), order.orderNo(), order.partyName(), persons, sum, perPlate(sum, persons),
                functions, total, List.copyOf(withoutRecipe.values()),
                total.stream().filter(m -> m.rate() == null && m.cost() == null).toList());
    }

    private static Material material(Product p, Map<Long, Unit> unitById, BigDecimal qty, BigDecimal rate, BigDecimal cost) {
        BigDecimal q = qty.setScale(3, RoundingMode.HALF_UP);
        Integer packs = p.getPurchaseSize() == null || p.getPurchaseSize().signum() == 0 ? null
                : qty.divide(p.getPurchaseSize(), 0, RoundingMode.CEILING).intValueExact();
        Unit u = unitById.get(p.getUnitId());
        return new Material(p.getId(), p.getNameGu(), p.getNameHi(), p.getNameEn(), p.getGroupId(), p.getUnitId(),
                u == null ? null : u.getCode(), q, rate, cost, p.getPurchaseUnitId(), p.getPurchaseSize(), packs,
                p.getSupplierId());
    }

    private static BigDecimal perPlate(BigDecimal cost, int persons) {
        return persons <= 0 ? null : cost.divide(BigDecimal.valueOf(persons), 2, RoundingMode.HALF_UP);
    }

    /** Rate of a raw material on a date, looked up once per product and date. */
    private static final class RateLookup {
        private final ProductRateRepository rates;
        private final Map<String, Optional<BigDecimal>> cache = new HashMap<>();

        RateLookup(ProductRateRepository rates) {
            this.rates = rates;
        }

        BigDecimal rate(Product p, LocalDate date) {
            return cache.computeIfAbsent(p.getId() + "@" + date, k -> {
                Optional<ProductRate> r = date == null ? Optional.empty()
                        : rates.findFirstByProductIdAndEffectiveFromLessThanEqualOrderByEffectiveFromDescIdDesc(p.getId(), date);
                if (r.isEmpty()) r = rates.findFirstByProductIdOrderByEffectiveFromAscIdAsc(p.getId());
                return r.map(ProductRate::getRate).or(() -> Optional.ofNullable(p.getRate()));
            }).orElse(null);
        }
    }
}
