package com.deepakcaterers.api.recipe;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public final class RecipeDtos {

    private RecipeDtos() {
    }

    public record RecipeRequest(
            @NotNull @Min(1) @Max(100_000) Integer batchPersons,
            @Size(max = 1000) String notes,
            @NotNull @Size(max = 60) List<@Valid LineRequest> lines) {
    }

    public record LineRequest(
            @NotNull Long productId,
            @NotNull @DecimalMin(value = "0.001") @Digits(integer = 9, fraction = 3) BigDecimal qty,
            @NotNull Long unitId,
            @DecimalMin("0") @DecimalMax("100") @Digits(integer = 3, fraction = 2) BigDecimal wastagePct,
            Boolean fixed) {
    }

    /** {@code exists} = false: the dish has no recipe yet (then lines is empty, batch 100). */
    public record RecipeResponse(Long itemId, boolean exists, int batchPersons, String notes, Instant updatedAt,
                                 List<LineResponse> lines) {
    }

    public record LineResponse(Long productId, BigDecimal qty, Long unitId, BigDecimal wastagePct, boolean fixed) {
    }

    /** For the dishes list: which dishes have a recipe and how many raw materials. */
    public record RecipeSummary(Long itemId, int lineCount) {
    }
}
