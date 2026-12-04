package com.deepakcaterers.api.menu.category;

import com.deepakcaterers.api.menu.lookup.LookupService;
import org.springframework.stereotype.Service;

@Service
public class CategoryService extends LookupService<Category> {

    public CategoryService(CategoryRepository repository) {
        super(repository);
    }

    @Override
    protected Category newEntity() {
        return new Category();
    }
}
