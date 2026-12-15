package com.aike.crm.security;

import com.aike.crm.service.JwtService;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class JwtServiceTest {

    private static final String SECRET = "test-secret-key-for-unit-tests-0123456789abcdef";
    private final JwtService jwtService = new JwtService(SECRET, 1);

    @Test
    void issuesAndParsesValidToken() {
        String token = jwtService.issue(7L, "alice", "Alice", "ADMIN");

        var claims = jwtService.parse(token);

        assertEquals("7", claims.getSubject());
        assertEquals("alice", claims.get("username", String.class));
        assertEquals("Alice", claims.get("realName", String.class));
        assertEquals("ADMIN", claims.get("role", String.class));
    }

    @Test
    void rejectsTamperedToken() {
        String token = jwtService.issue(1L, "bob", "Bob", "EMPLOYEE");
        String tampered = token.substring(0, token.length() - 2)
                + (token.endsWith("A") ? "BB" : "AA");

        assertThrows(JwtException.class, () -> jwtService.parse(tampered));
    }

    @Test
    void rejectsTokenSignedWithDifferentKey() {
        SecretKey otherKey = Keys.hmacShaKeyFor(
                "another-secret-key-0123456789-abcdefghijklmnop".getBytes(StandardCharsets.UTF_8));
        String forged = Jwts.builder().subject("1").signWith(otherKey).compact();

        assertThrows(JwtException.class, () -> jwtService.parse(forged));
    }

    @Test
    void rejectsExpiredToken() {
        SecretKey key = Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8));
        String expired = Jwts.builder()
                .subject("1")
                .issuedAt(Date.from(Instant.now().minusSeconds(7200)))
                .expiration(Date.from(Instant.now().minusSeconds(3600)))
                .signWith(key)
                .compact();

        assertThrows(JwtException.class, () -> jwtService.parse(expired));
    }
}
