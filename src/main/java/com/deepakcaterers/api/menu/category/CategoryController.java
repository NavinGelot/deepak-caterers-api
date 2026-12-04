package com.deepakcaterers.api.menu.category;

import com.deepakcaterers.api.menu.lookup.LookupController;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/categories")
public class CategoryController extends LookupController<Category> {

    public CategoryController(CategoryService service) {
        super(service);
    }
}
