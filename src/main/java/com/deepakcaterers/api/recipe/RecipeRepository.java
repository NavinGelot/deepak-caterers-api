package com.deepakcaterers.api.recipe;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface RecipeRepository extends JpaRepository<Recipe, Long> {

    Optional<Recipe> findByItemId(Long itemId);

    List<Recipe> findAllByItemIdIn(java.util.Collection<Long> itemIds);

    /** Dish id → number of raw materials in its recipe. */
    @Query("select r.itemId, size(r.lines) from Recipe r")
    List<Object[]> lineCounts();

    @Query("select count(l) > 0 from RecipeLine l where l.productId = :productId")
    boolean productUsed(@org.springframework.data.repository.query.Param("productId") Long productId);
}
