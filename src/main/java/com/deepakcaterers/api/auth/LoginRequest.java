package com.deepakcaterers.api.auth;

import jakarta.validation.constraints.NotBlank;

/** {@code username} accepts either the username or the mobile number. */
public record LoginRequest(@NotBlank String username, @NotBlank String password) {
}
