package com.healthdekho.security;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for JwtService: a token carries the email and role, and is rejected
 * when it was signed with another secret, has expired, or is not a token at all.
 */
class JwtServiceTest {

    private static final String SECRET = "test-secret-that-is-at-least-32-characters-long";

    @Test
    void tokenContainsEmailAndRole() {
        JwtService jwtService = new JwtService(SECRET, 60);

        String token = jwtService.generateToken("rahul@gmail.com", Role.CUSTOMER);

        assertThat(jwtService.isTokenValid(token)).isTrue();
        assertThat(jwtService.extractEmail(token)).isEqualTo("rahul@gmail.com");
        assertThat(jwtService.extractRole(token)).isEqualTo(Role.CUSTOMER);
    }

    @Test
    void tokenSignedWithAnotherSecretIsRejected() {
        JwtService attacker = new JwtService("another-secret-that-is-also-32-characters-long", 60);
        String forgedToken = attacker.generateToken("admin@healthdekho.com", Role.ADMIN);

        assertThat(new JwtService(SECRET, 60).isTokenValid(forgedToken)).isFalse();
    }

    @Test
    void expiredOrBrokenTokenIsRejected() {
        JwtService expiresImmediately = new JwtService(SECRET, -1);   // expiry time is in the past
        String expiredToken = expiresImmediately.generateToken("rahul@gmail.com", Role.CUSTOMER);

        assertThat(expiresImmediately.isTokenValid(expiredToken)).isFalse();
        assertThat(expiresImmediately.isTokenValid("not-a-token")).isFalse();
    }

    @Test
    void shortSecretStopsStartup() {
        assertThatThrownBy(() -> new JwtService("too-short", 60))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("32 characters");
    }
}
