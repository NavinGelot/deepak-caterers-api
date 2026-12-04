package com.deepakcaterers.api.inventory;

import com.deepakcaterers.api.menu.lookup.LookupService;
import org.springframework.stereotype.Service;

@Service
public class MaterialGroupService extends LookupService<MaterialGroup> {

    private final ProductRepository products;

    public MaterialGroupService(MaterialGroupRepository repository, ProductRepository products) {
        super(repository);
        this.products = products;
    }

    @Override
    protected MaterialGroup newEntity() {
        return new MaterialGroup();
    }

    /** A group with raw materials can only be hidden. */
    @Override
    protected boolean isInUse(Long id) {
        return products.existsByGroupId(id);
    }
}
