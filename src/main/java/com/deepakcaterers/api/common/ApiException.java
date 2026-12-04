package com.deepakcaterers.api.common;

import lombok.Getter;
import org.springframework.http.HttpStatus;

/**
 * A business-rule error with a stable {@code code} the frontend translates
 * (e.g. USERNAME_TAKEN → "આ યુઝરનેમ પહેલેથી વપરાય છે").
 */
@Getter
public class ApiException extends RuntimeException {

    private final HttpStatus status;
    private final String code;

    public ApiException(HttpStatus status, String code, String message) {
        super(message);
        this.status = status;
        this.code = code;
    }

    public static ApiException notFound(String code, String message) {
        return new ApiException(HttpStatus.NOT_FOUND, code, message);
    }

    public static ApiException conflict(String code, String message) {
        return new ApiException(HttpStatus.CONFLICT, code, message);
    }

    public static ApiException badRequest(String code, String message) {
        return new ApiException(HttpStatus.BAD_REQUEST, code, message);
    }
}
