package com.deepakcaterers.api.user;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * A login account. There are no roles: every user has full access, including managing users.
 * Note: no @Data / @EqualsAndHashCode on entities – they break Hibernate proxies.
 */
@Entity
@Table(name = "app_user")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED) // for JPA
public class AppUser {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 60)
    private String username;

    @Column(length = 15)
    private String mobile;

    @Column(name = "display_name", nullable = false, length = 100)
    private String displayName;

    @Column(name = "password_hash", nullable = false, length = 100)
    private String passwordHash;

    @Setter
    @Column(nullable = false)
    private boolean active = true;

    /** "Protected": cannot be deleted until this is switched off. */
    @Setter
    @Column(name = "delete_locked", nullable = false)
    private boolean deleteLocked;

    /** Set when soft-deleted; such a user can't log in and is hidden from lists. */
    @Column(name = "deleted_at")
    private Instant deletedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public AppUser(String username, String mobile, String displayName, String passwordHash) {
        this.username = normalizeUsername(username);
        this.mobile = normalizeMobile(mobile);
        this.displayName = displayName.trim();
        this.passwordHash = passwordHash;
    }

    /** Usernames are case-insensitive: always stored and compared lower-case. */
    public static String normalizeUsername(String username) {
        return username == null ? null : username.trim().toLowerCase();
    }

    /** Blank mobile means "no mobile". */
    public static String normalizeMobile(String mobile) {
        return mobile == null || mobile.isBlank() ? null : mobile.trim();
    }

    public void updateDetails(String displayName, String username, String mobile) {
        this.displayName = displayName.trim();
        this.username = normalizeUsername(username);
        this.mobile = normalizeMobile(mobile);
    }

    public void changePasswordHash(String passwordHash) {
        this.passwordHash = passwordHash;
    }

    public void markDeleted(Instant when) {
        this.deletedAt = when;
        this.active = false;
    }

    public boolean isDeleted() {
        return deletedAt != null;
    }

    /** Can log in and use the API. */
    public boolean canLogIn() {
        return active && !isDeleted();
    }

    @PrePersist
    void onCreate() {
        createdAt = Instant.now();
        updatedAt = createdAt;
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = Instant.now();
    }
}
