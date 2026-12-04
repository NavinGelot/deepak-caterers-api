package com.deepakcaterers.api.inventory;

import org.springframework.stereotype.Component;

/** "Is this raw material used somewhere?" – recipes (next step) will answer here. */
@Component
public class ProductUsage {

    public boolean productUsed(Long productId) {
        return false;
    }
}
