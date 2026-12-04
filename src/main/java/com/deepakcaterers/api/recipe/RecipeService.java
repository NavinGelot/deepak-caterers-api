package com.deepakcaterers.api.recipe;

import com.deepakcaterers.api.common.ApiException;
import com.deepakcaterers.api.inventory.Product;
import com.deepakcaterers.api.inventory.ProductRepository;
import com.deepakcaterers.api.inventory.Unit;
import com.deepakcaterers.api.inventory.UnitRepository;
import com.deepakcaterers.api.menu.item.ItemRepository;
import com.deepakcaterers.api.recipe.RecipeDtos.LineRequest;
import com.deepakcaterers.api.recipe.RecipeDtos.LineResponse;
import com.deepakcaterers.api.recipe.RecipeDtos.RecipeRequest;
import com.deepakcaterers.api.recipe.RecipeDtos.RecipeResponse;
import com.deepakcaterers.api.recipe.RecipeDtos.RecipeSummary;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class RecipeService {

    private final RecipeRepository recipes;
    private final ItemRepository items;
    private final ProductRepository products;
    private final UnitRepository units;

    @Transactional(readOnly = true)
    public RecipeResponse get(Long itemId) {
        checkItem(itemId);
        return recipes.findByItemId(itemId).map(RecipeService::response)
                .orElse(new RecipeResponse(itemId, false, 100, null, null, List.of()));
    }

    @Transactional(readOnly = true)
    public List<RecipeSummary> summary() {
        return recipes.lineCounts().stream()
                .map(r -> new RecipeSummary((Long) r[0], ((Number) r[1]).intValue()))
                .toList();
    }

    /** Replaces the recipe. An empty list of lines removes it. */
    @Transactional
    public RecipeResponse save(Long itemId, RecipeRequest req, Long userId) {
        checkItem(itemId);
        if (req.lines().isEmpty()) {
            recipes.findByItemId(itemId).ifPresent(recipes::delete);
            return new RecipeResponse(itemId, false, 100, null, null, List.of());
        }
        Map<Long, Product> productById = products.findAllById(
                        req.lines().stream().map(LineRequest::productId).collect(Collectors.toSet()))
                .stream().collect(Collectors.toMap(Product::getId, Function.identity()));
        Map<Long, Unit> unitById = units.findAll().stream().collect(Collectors.toMap(Unit::getId, Function.identity()));
        Set<Long> seen = new HashSet<>();
        List<RecipeLine> lines = new ArrayList<>();
        for (LineRequest lr : req.lines()) {
            Product p = productById.get(lr.productId());
            if (p == null) throw ApiException.badRequest("PRODUCT_NOT_FOUND", "Unknown raw material " + lr.productId());
            if (!seen.add(p.getId())) {
                throw ApiException.badRequest("DUPLICATE_PRODUCT", p.getNameGu() + " is in the recipe twice");
            }
            Unit unit = unitById.get(lr.unitId());
            Unit base = unitById.get(p.getUnitId());
            if (unit == null || base == null || unit.getBaseCode() == null || !unit.getBaseCode().equals(base.getCode())) {
                throw ApiException.badRequest("UNIT_DOES_NOT_FIT",
                        p.getNameGu() + " is measured in " + (base == null ? "?" : base.getCode()));
            }
            RecipeLine l = new RecipeLine();
            l.setProductId(p.getId());
            l.setQty(lr.qty());
            l.setUnitId(unit.getId());
            l.setWastagePct(lr.wastagePct() == null ? BigDecimal.ZERO : lr.wastagePct());
            l.setFixed(Boolean.TRUE.equals(lr.fixed()));
            lines.add(l);
        }
        Recipe r = recipes.findByItemId(itemId).orElseGet(() -> {
            Recipe n = new Recipe();
            n.setItemId(itemId);
            return n;
        });
        r.setBatchPersons(req.batchPersons());
        r.setNotes(req.notes() == null || req.notes().isBlank() ? null : req.notes().trim());
        r.setUpdatedBy(userId);
        r.setUpdatedAt(Instant.now());
        r.replaceLines(lines);
        return response(recipes.saveAndFlush(r));
    }

    private void checkItem(Long itemId) {
        if (!items.existsById(itemId)) throw ApiException.notFound("NOT_FOUND", "Dish not found");
    }

    static RecipeResponse response(Recipe r) {
        return new RecipeResponse(r.getItemId(), true, r.getBatchPersons(), r.getNotes(), r.getUpdatedAt(),
                r.getLines().stream().map(l -> new LineResponse(l.getProductId(), l.getQty(), l.getUnitId(),
                        l.getWastagePct(), l.isFixed())).toList());
    }
}
