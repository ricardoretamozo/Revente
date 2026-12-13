package com.revente.backend.infrastructure.external;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import com.revente.backend.infrastructure.exception.custom.FirebaseAuthenticationException;

class GoogleIdentityServiceTest {

    private GoogleIdentityService service;

    @BeforeEach
    void setUp() {
        service = new GoogleIdentityService();
        ReflectionTestUtils.setField(service, "mockMode", true);
    }

    @Test
    void mockMode_sendAndVerifyWithFixedCode_returnsMockIdToken() {
        String session = service.sendOtp("+51999888777");

        assertThat(session).isEqualTo("MOCK_SESSION_+51999888777");
        assertThat(service.verifyOtp(session, "123456")).isEqualTo("MOCK_ID_TOKEN:+51999888777");
    }

    @Test
    void mockMode_wrongCode_isRejected() {
        String session = service.sendOtp("+51999888777");

        assertThatThrownBy(() -> service.verifyOtp(session, "000000"))
                .isInstanceOf(FirebaseAuthenticationException.class);
    }
}
