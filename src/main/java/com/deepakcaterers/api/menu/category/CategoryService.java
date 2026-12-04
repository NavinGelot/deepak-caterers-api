package com.deepakcaterers.api.menu.category;

import com.deepakcaterers.api.menu.item.ItemRepository;
import com.deepakcaterers.api.menu.lookup.LookupService;
import org.springframework.stereotype.Service;

@Service
public class CategoryService extends LookupService<Category> {

    private final ItemRepository items;

    public CategoryService(CategoryRepository repository, ItemRepository items) {
        super(repository);
        this.items = items;
    }

    @Override
    protected Category newEntity() {
        return new Category();
    }

    /** A category that dishes still use can only be hidden, not deleted. */
    @Override
    protected boolean isInUse(Long id) {
        return items.existsByCategoryId(id);
    }
}
