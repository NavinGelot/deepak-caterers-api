package com.deepakcaterers.api.inquiry;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;

public final class InquiryDtos {

    private InquiryDtos() {
    }

    /** From the public form. Only the mobile number is required. */
    public record InquiryRequest(
            @Size(max = 100) String name,
            @NotBlank @Size(max = 20) String mobile,
            /* null = other / not chosen */
            Long functionTypeId) {
    }

    /** What the public form needs to offer an occasion – nothing else about the master data. */
    public record PublicOccasion(Long id, String nameGu, String nameHi, String nameEn) {
    }

    public record InquiryResponse(Long id, String name, String mobile, String typeGu, String typeHi, String typeEn,
                                  InquiryStatus status, Instant createdAt) {

        static InquiryResponse of(Inquiry i) {
            return new InquiryResponse(i.getId(), i.getName(), i.getMobile(), i.getTypeGu(), i.getTypeHi(),
                    i.getTypeEn(), i.getStatus(), i.getCreatedAt());
        }
    }

    public record StatusRequest(@NotNull InquiryStatus status) {
    }

    public record NewCount(long count) {
    }
}
