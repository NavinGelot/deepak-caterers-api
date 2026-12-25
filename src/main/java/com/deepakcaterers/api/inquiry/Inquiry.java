package com.deepakcaterers.api.inquiry;

import com.deepakcaterers.api.menu.functiontype.FunctionType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** A visitor of the public website who wants to be called back. */
@Entity
@Table(name = "inquiry")
@Getter
@NoArgsConstructor
public class Inquiry {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(length = 100)
    private String name;

    /** 10 digits, without +91 or a leading 0. */
    @Column(nullable = false, length = 10)
    private String mobile;

    @Column(name = "function_type_id")
    private Long functionTypeId;

    @Column(name = "type_gu", length = 100)
    private String typeGu;

    @Column(name = "type_hi", length = 100)
    private String typeHi;

    @Column(name = "type_en", length = 100)
    private String typeEn;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private InquiryStatus status = InquiryStatus.NEW;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public Inquiry(String name, String mobile, FunctionType type, Instant now) {
        this.name = name;
        this.mobile = mobile;
        if (type != null) {
            this.functionTypeId = type.getId();
            this.typeGu = type.getNameGu();
            this.typeHi = type.getNameHi();
            this.typeEn = type.getNameEn();
        }
        this.createdAt = now;
        this.updatedAt = now;
    }

    public void setStatus(InquiryStatus status, Instant now) {
        this.status = status;
        this.updatedAt = now;
    }
}
