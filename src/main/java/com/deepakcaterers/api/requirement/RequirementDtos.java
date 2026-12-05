package com.deepakcaterers.api.requirement;

import com.deepakcaterers.api.order.OrderDtos.Names;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public final class RequirementDtos {

    private RequirementDtos() {
    }

    /**
     * One raw material needed: quantity in its own unit (kg, L, piece …) with wastage, the rate
     * (as of the function's date; for the whole order the current rate) and the cost.
     * {@code rate} and {@code cost} are null when the raw material has no rate.
     */
    public record Material(Long productId, String nameGu, String nameHi, String nameEn, Long groupId, Long unitId,
                           String unitCode, BigDecimal qty, BigDecimal rate, BigDecimal cost,
                           Long purchaseUnitId, BigDecimal purchaseSize, Integer packs, Long supplierId) {
    }

    /** A dish of the menu; {@code hasRecipe} = false means it adds nothing to the raw materials. */
    public record Dish(Long itemId, Names name, boolean hasRecipe, String recipeNotes) {
    }

    public record FunctionNeeds(int number, LocalDate date, Names timeName, Names typeName, String customTitle,
                                int persons, List<Dish> dishes, List<Material> materials, BigDecimal cost,
                                BigDecimal costPerPlate) {
    }

    /** Everything an order needs: per function and added up. Costs leave out raw materials without a rate. */
    public record Requirements(Long orderId, String orderNo, String partyName, int totalPersons, BigDecimal totalCost,
                               BigDecimal costPerPlate, List<FunctionNeeds> functions, List<Material> total,
                               List<Dish> dishesWithoutRecipe, List<Material> withoutRate) {
    }
}
