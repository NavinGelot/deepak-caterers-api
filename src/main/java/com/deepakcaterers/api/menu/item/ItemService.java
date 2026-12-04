package com.deepakcaterers.api.menu.item;

import com.deepakcaterers.api.common.ApiException;
import com.deepakcaterers.api.menu.category.Category;
import com.deepakcaterers.api.menu.category.CategoryRepository;
import com.deepakcaterers.api.menu.item.ItemDtos.ItemRequest;
import com.deepakcaterers.api.menu.item.ItemDtos.ItemResponse;
import com.deepakcaterers.api.order.MenuUsageRepository;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ItemService {

    private final ItemRepository items;
    private final CategoryRepository categories;
    private final MenuUsageRepository usage;

    /** What to show in the list. All filters are optional. */
    public record Filter(String q, Long categoryId, boolean uncategorized, boolean activeOnly) {
    }

    /**
     * Dishes in menu order: by category order (dishes without a category last), then Gujarati name.
     * A caterer has a few hundred dishes at most, so filtering happens in memory – simple and fast.
     */
    @Transactional(readOnly = true)
    public List<ItemResponse> list(Filter f) {
        Map<Long, Integer> categoryOrder = categories.findAll().stream()
                .collect(Collectors.toMap(Category::getId, Category::getSortOrder));
        String needle = f.q() == null || f.q().isBlank() ? null : f.q().trim().toLowerCase();

        Stream<Item> stream = items.findAll().stream();
        if (f.activeOnly()) stream = stream.filter(Item::isActive);
        if (f.uncategorized()) stream = stream.filter(i -> i.getCategoryId() == null);
        else if (f.categoryId() != null) stream = stream.filter(i -> f.categoryId().equals(i.getCategoryId()));
        if (needle != null) stream = stream.filter(i -> i.matches(needle));

        return stream
                .sorted(Comparator
                        .comparing((Item i) -> i.getCategoryId() == null
                                ? Integer.MAX_VALUE
                                : categoryOrder.getOrDefault(i.getCategoryId(), Integer.MAX_VALUE - 1))
                        .thenComparing(Item::getNameGu))
                .map(ItemResponse::of)
                .toList();
    }

    @Transactional
    public ItemResponse create(ItemRequest req) {
        if (items.existsByNameGuIgnoreCase(req.nameGu().trim())) throw nameTaken();
        checkCategory(req.categoryId());
        Item item = new Item();
        apply(item, req);
        item.setActive(req.active() == null || req.active());
        return ItemResponse.of(items.save(item));
    }

    @Transactional
    public ItemResponse update(Long id, ItemRequest req) {
        Item item = find(id);
        if (items.existsByNameGuIgnoreCaseAndIdNot(req.nameGu().trim(), id)) throw nameTaken();
        checkCategory(req.categoryId());
        apply(item, req);
        if (req.active() != null) item.setActive(req.active());
        return ItemResponse.of(item);
    }

    /** Deletes the dish – unless an order uses it; then it can only be hidden. */
    @Transactional
    public void delete(Long id) {
        Item item = find(id);
        if (usage.itemUsed(id)) {
            throw ApiException.conflict("IN_USE", "This dish is used on orders or templates – hide it instead of deleting");
        }
        items.delete(item);
    }

    private static void apply(Item item, ItemRequest req) {
        item.setNames(req.nameGu(), req.nameHi(), req.nameEn());
        item.setCategoryId(req.categoryId());
        item.setLive(Boolean.TRUE.equals(req.live()));
    }

    private void checkCategory(Long categoryId) {
        if (categoryId != null && !categories.existsById(categoryId)) {
            throw ApiException.badRequest("CATEGORY_NOT_FOUND", "Category does not exist");
        }
    }

    private Item find(Long id) {
        return items.findById(id).orElseThrow(() -> ApiException.notFound("NOT_FOUND", "Dish not found"));
    }

    private static ApiException nameTaken() {
        return ApiException.conflict("NAME_TAKEN", "A dish with this Gujarati name already exists");
    }
}
