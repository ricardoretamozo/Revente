package com.revente.backend.infrastructure.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Base64;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import com.revente.backend.infrastructure.persistence.entity.UserEntity;

import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.security.SignatureException;

class JwtServiceTest {

    private static final String SECRET = Base64.getEncoder()
            .encodeToString("test-secret-key-with-at-least-32-bytes!!".getBytes());

    private JwtService jwtService;
    private UserEntity user;

    @BeforeEach
    void setUp() {
        jwtService = newService(SECRET, 60_000);
        user = new UserEntity();
        user.setId(UUID.randomUUID());
        user.setPhone("+51999888777");
    }

    private static JwtService newService(String secret, long expiration) {
        JwtService service = new JwtService();
        ReflectionTestUtils.setField(service, "secretKey", secret);
        ReflectionTestUtils.setField(service, "expirationTime", expiration);
        return service;
    }

    @Test
    void generatedToken_hasUserIdAsSubject_andIsValid() {
        String token = jwtService.generateToken(user);

        assertThat(jwtService.extractUsername(token)).isEqualTo(user.getId().toString());
        assertThat(jwtService.isTokenValid(token, user.getId().toString())).isTrue();
    }

    @Test
    void token_isInvalidForAnotherUser() {
        String token = jwtService.generateToken(user);

        assertThat(jwtService.isTokenValid(token, UUID.randomUUID().toString())).isFalse();
    }

    @Test
    void expiredToken_isRejected() {
        String token = newService(SECRET, -1_000).generateToken(user);

        assertThatThrownBy(() -> jwtService.extractUsername(token)).isInstanceOf(ExpiredJwtException.class);
    }

    @Test
    void tokenSignedWithAnotherKey_isRejected() {
        String otherSecret = Base64.getEncoder().encodeToString("another-secret-key-with-32-bytes-min!!".getBytes());
        String token = newService(otherSecret, 60_000).generateToken(user);

        assertThatThrownBy(() -> jwtService.extractUsername(token)).isInstanceOf(SignatureException.class);
    }

    @Test
    void weakSecret_failsFastAtStartup() {
        JwtService weak = newService(Base64.getEncoder().encodeToString("short".getBytes()), 60_000);

        assertThatThrownBy(weak::validateSecret).isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("32 bytes");
    }

    @Test
    void strongSecret_passesValidation() {
        jwtService.validateSecret();
    }
}
