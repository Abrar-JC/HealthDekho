package com.healthdekho.exception;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * The JSON body returned for every error, e.g.
 * { "timestamp": "...", "status": 400, "message": "...", "fieldErrors": { "email": "must not be blank" } }
 */
public record ErrorResponse(
        LocalDateTime timestamp,
        int status,
        String message,
        Map<String, String> fieldErrors
) {
    public static ErrorResponse of(int status, String message) {
        return new ErrorResponse(LocalDateTime.now(), status, message, Map.of());
    }
}
