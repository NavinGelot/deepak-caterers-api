package com.deepakcaterers.api.auth;

import java.time.Instant;

/** Shape expected by the React app: { token, name } (+ expiry). */
public record LoginResponse(String token, String name, Instant expiresAt) {
}
