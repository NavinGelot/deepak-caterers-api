package com.deepakcaterers.api.inventory;

import com.deepakcaterers.api.recipe.RecipeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** "Is this raw material used somewhere?" – then it can only be hidden, not deleted. */
@Component
@RequiredArgsConstructor
public class ProductUsage {

    private final RecipeRepository recipes;

    public boolean productUsed(Long productId) {
        return recipes.productUsed(productId);
    }
}
