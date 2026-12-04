package com.deepakcaterers.api.recipe;

import com.deepakcaterers.api.recipe.RecipeDtos.RecipeRequest;
import com.deepakcaterers.api.recipe.RecipeDtos.RecipeResponse;
import com.deepakcaterers.api.recipe.RecipeDtos.RecipeSummary;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * GET /api/v1/items/{id}/recipe  (exists=false when none yet)
 * PUT /api/v1/items/{id}/recipe  replace (no lines = remove)
 * GET /api/v1/recipes            which dishes have a recipe, with how many raw materials
 */
@RestController
@RequiredArgsConstructor
public class RecipeController {

    private final RecipeService service;

    @GetMapping("/api/v1/items/{itemId}/recipe")
    public RecipeResponse get(@PathVariable Long itemId) {
        return service.get(itemId);
    }

    @PutMapping("/api/v1/items/{itemId}/recipe")
    public RecipeResponse save(@PathVariable Long itemId, @Valid @RequestBody RecipeRequest req,
                               @AuthenticationPrincipal Jwt jwt) {
        return service.save(itemId, req, Long.valueOf(jwt.getSubject()));
    }

    @GetMapping("/api/v1/recipes")
    public List<RecipeSummary> summary() {
        return service.summary();
    }
}
