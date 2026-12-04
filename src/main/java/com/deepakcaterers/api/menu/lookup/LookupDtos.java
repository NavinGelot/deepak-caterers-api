package com.deepakcaterers.api.menu.lookup;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import java.util.List;

public final class LookupDtos {

    private LookupDtos() {
    }

    public record LookupResponse(Long id, String nameGu, String nameHi, String nameEn, int sortOrder, boolean active) {

        static LookupResponse of(LookupEntity e) {
            return new LookupResponse(e.getId(), e.getNameGu(), e.getNameHi(), e.getNameEn(),
                    e.getSortOrder(), e.isActive());
        }
    }

    /** Gujarati is required (PDF falls back to it); Hindi / English are optional. */
    public record LookupRequest(
            @NotBlank @Size(max = 100) String nameGu,
            @Size(max = 100) String nameHi,
            @Size(max = 100) String nameEn,
            /* null = keep current (or true for new) */
            Boolean active) {
    }

    /** The full list of ids in the new order. */
    public record ReorderRequest(@NotEmpty List<Long> ids) {
    }
}
