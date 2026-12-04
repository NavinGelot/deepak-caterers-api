package com.deepakcaterers.api.order;

import com.deepakcaterers.api.common.LocalizedName;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * The order is sent and saved as one document (party + functions + sections + lines),
 * exactly like the screen edits it.
 */
public final class OrderDtos {

    private OrderDtos() {
    }

    // ---------------------------------------------------------------- requests

    public record OrderRequest(
            @NotBlank @Size(max = 150) String partyName,
            @Size(max = 150) String locality,
            @Size(max = 250) String venue,
            @Pattern(regexp = "^$|^[0-9]{10}$", message = "10 digits") String mobile,
            @Size(max = 100) String invocation,
            @Size(max = 4000) String notes,
            /* Gujarati / Hindi versions of party name, locality and venue (optional; PDF falls back to the typed text) */
            @Valid PartyText gu,
            @Valid PartyText hi,
            /* version the screen loaded; null when creating */
            Integer version,
            @NotNull @Size(max = 50) List<@Valid FunctionRequest> functions) {
    }

    /** Party name, locality and venue in one language. */
    public record PartyText(
            @Size(max = 150) String partyName,
            @Size(max = 150) String locality,
            @Size(max = 250) String venue) {
    }

    public record FunctionRequest(
            @NotNull LocalDate date,
            Long timeOfDayId,
            Long functionTypeId,
            @Size(max = 150) String customTitle,
            @NotNull @Min(1) @Max(100_000) Integer persons,
            @NotNull @Size(max = 30) List<@Valid SectionRequest> sections) {
    }

    public record SectionRequest(
            /* null = dishes without a heading */
            Long categoryId,
            @NotNull @Size(max = 100) List<@Valid LineRequest> lines) {
    }

    /** Missing yes/no fields mean "no". */
    public record LineRequest(
            @NotNull Long itemId,
            Boolean live,
            Boolean choiceWithPrevious,
            @Size(max = 150) String note) {

        public boolean isLive() {
            return Boolean.TRUE.equals(live);
        }

        public boolean isChoiceWithPrevious() {
            return Boolean.TRUE.equals(choiceWithPrevious);
        }
    }

    public record StatusRequest(@NotNull OrderStatus status) {
    }

    // ---------------------------------------------------------------- responses

    public record Names(String gu, String hi, String en) {
        static Names of(LocalizedName n) {
            return n == null || n.getGu() == null ? null : new Names(n.getGu(), n.getHi(), n.getEn());
        }
    }

    public record OrderResponse(
            Long id, String orderNo, String partyName, String locality, String venue, String mobile,
            String invocation, String notes, PartyText gu, PartyText hi, OrderStatus status, int version,
            Instant createdAt, Instant updatedAt, List<FunctionResponse> functions) {
    }

    public record FunctionResponse(
            LocalDate date, Long timeOfDayId, Names timeName, Long functionTypeId, Names typeName,
            String customTitle, int persons, List<SectionResponse> sections) {
    }

    public record SectionResponse(Long categoryId, Names name, List<LineResponse> lines) {
    }

    public record LineResponse(Long itemId, Names name, boolean live, boolean choiceWithPrevious, String note) {
    }

    /** Row in the orders list. */
    public record OrderSummary(
            Long id, String orderNo, String partyName, String locality, String mobile, OrderStatus status,
            LocalDate firstDate, LocalDate lastDate, int functionCount, int totalPersons, Instant updatedAt) {
    }
}
