package com.deepakcaterers.api.menu.item;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public final class ItemDtos {

    private ItemDtos() {
    }

    public record ItemResponse(Long id, String nameGu, String nameHi, String nameEn,
                               Long categoryId, boolean live, boolean active) {

        static ItemResponse of(Item i) {
            return new ItemResponse(i.getId(), i.getNameGu(), i.getNameHi(), i.getNameEn(),
                    i.getCategoryId(), i.isLive(), i.isActive());
        }
    }

    public record ItemRequest(
            @NotBlank @Size(max = 150) String nameGu,
            @Size(max = 150) String nameHi,
            @Size(max = 150) String nameEn,
            /* default category; null = none */
            Long categoryId,
            /* missing = false */
            Boolean live,
            /* null = keep current (or true for new) */
            Boolean active) {
    }
}
