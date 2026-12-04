package com.deepakcaterers.api.template;

import com.deepakcaterers.api.order.OrderDtos.SectionRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;

public final class TemplateDtos {

    private TemplateDtos() {
    }

    /** Sections / dishes have the same shape as in an order. {@code active} null = shown. */
    public record TemplateRequest(
            @NotBlank @Size(max = 100) String name,
            Long functionTypeId,
            Long timeOfDayId,
            Boolean active,
            @NotNull @Size(max = 50) List<@Valid SectionRequest> sections) {
    }

    public record TemplateResponse(
            Long id, String name, Long functionTypeId, Long timeOfDayId, boolean active, int sortOrder,
            int dishCount, Instant updatedAt, List<SectionResponse> sections) {
    }

    public record SectionResponse(Long categoryId, List<LineResponse> lines) {
    }

    public record LineResponse(Long itemId, boolean live, boolean choiceWithPrevious, String note) {
    }
}
