package com.healthdekho.dto;

/** Returned after a successful login. The frontend stores the token and sends it with every request. */
public record LoginResponse(
        String token,
        String name,
        String email,
        String role
) {
}
