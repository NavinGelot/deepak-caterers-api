package com.deepakcaterers.api.user;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Instant;

/** Request / response bodies for /api/v1/users. */
public final class UserDtos {

    private UserDtos() {
    }

    static final String USERNAME_RULE = "^[A-Za-z0-9._-]{3,60}$";
    /** Optional: empty, or a 10-digit Indian mobile number. */
    static final String MOBILE_RULE = "^$|^[0-9]{10}$";

    public record UserResponse(
            Long id,
            String name,
            String username,
            String mobile,
            boolean deleteLocked,
            /* true for the logged-in user – the screen shows "You" and hides Delete */
            boolean me,
            Instant createdAt) {

        static UserResponse of(AppUser u, Long currentUserId) {
            return new UserResponse(u.getId(), u.getDisplayName(), u.getUsername(), u.getMobile(),
                    u.isDeleteLocked(), u.getId().equals(currentUserId), u.getCreatedAt());
        }
    }

    public record CreateUserRequest(
            @NotBlank @Size(max = 100) String name,
            @NotBlank @Pattern(regexp = USERNAME_RULE,
                    message = "3–60 letters, digits, dot, dash or underscore") String username,
            @Pattern(regexp = MOBILE_RULE, message = "10 digits") String mobile,
            @NotBlank @Size(min = 6, max = 72, message = "6–72 characters") String password) {
    }

    public record UpdateUserRequest(
            @NotBlank @Size(max = 100) String name,
            @NotBlank @Pattern(regexp = USERNAME_RULE,
                    message = "3–60 letters, digits, dot, dash or underscore") String username,
            @Pattern(regexp = MOBILE_RULE, message = "10 digits") String mobile) {
    }

    public record ResetPasswordRequest(
            @NotBlank @Size(min = 6, max = 72, message = "6–72 characters") String newPassword) {
    }

    public record DeleteLockRequest(@NotNull Boolean deleteLocked) {
    }

    public record ChangeOwnPasswordRequest(
            @NotBlank String currentPassword,
            @NotBlank @Size(min = 6, max = 72, message = "6–72 characters") String newPassword) {
    }
}
