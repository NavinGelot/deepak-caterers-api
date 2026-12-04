package com.deepakcaterers.api.menu.category;

import com.deepakcaterers.api.menu.item.ItemRepository;
import com.deepakcaterers.api.menu.lookup.LookupService;
import com.deepakcaterers.api.order.MenuUsageRepository;
import org.springframework.stereotype.Service;

@Service
public class CategoryService extends LookupService<Category> {

    private final ItemRepository items;
    private final MenuUsageRepository usage;

    public CategoryService(CategoryRepository repository, ItemRepository items, MenuUsageRepository usage) {
        super(repository);
        this.items = items;
        this.usage = usage;
    }

    @Override
    protected Category newEntity() {
        return new Category();
    }

    /** A category that dishes or orders use can only be hidden, not deleted. */
    @Override
    protected boolean isInUse(Long id) {
        return items.existsByCategoryId(id) || usage.categoryUsed(id);
    }
}
