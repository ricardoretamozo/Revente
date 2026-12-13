package com.revente.backend.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.revente.backend.application.dto.AuthResponseDTO;
import com.revente.backend.infrastructure.exception.custom.AuthenticationFailedException;
import com.revente.backend.infrastructure.external.EmailSender;
import com.revente.backend.infrastructure.external.GoogleTokenVerifier;
import com.revente.backend.infrastructure.persistence.entity.UserEntity;
import com.revente.backend.infrastructure.persistence.repository.UserRepository;
import com.revente.backend.infrastructure.security.JwtService;

import dev.samstevens.totp.code.DefaultCodeGenerator;
import dev.samstevens.totp.time.SystemTimeProvider;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock private UserRepository userRepository;
    @Mock private JwtService jwtService;
    @Mock private EmailSender emailSender;
    @Mock private GoogleTokenVerifier googleTokenVerifier;

    private final OtpSessionManager codes = new OtpSessionManager(Duration.ofMinutes(5), 3, java.time.Clock.systemUTC());
    private final TotpService totp = new TotpService();

    private AuthService service(String fixedCode) {
        return new AuthService(userRepository, jwtService, codes, emailSender, googleTokenVerifier, totp,
                fixedCode, List.of("admin@revente.com"));
    }

    @BeforeEach
    void saveReturnsEntityWithId() {
        org.mockito.Mockito.lenient().when(userRepository.save(any(UserEntity.class))).thenAnswer(inv -> {
            UserEntity u = inv.getArgument(0);
            if (u.getId() == null) u.setId(UUID.randomUUID());
            return u;
        });
        org.mockito.Mockito.lenient().when(jwtService.generateToken(any())).thenReturn("jwt");
    }

    @Test
    void emailCode_isSentByEmail_andLogsInNewUser() {
        AuthService auth = service("");
        org.mockito.ArgumentCaptor<String> body = org.mockito.ArgumentCaptor.forClass(String.class);
        when(userRepository.findByEmailIgnoreCase("ana@mail.com")).thenReturn(Optional.empty());

        auth.sendEmailCode(" Ana@Mail.com ");
        verify(emailSender).send(org.mockito.ArgumentMatchers.eq("ana@mail.com"), anyString(), body.capture());
        String code = body.getValue().replaceAll("\\D", "").substring(0, 6);

        AuthResponseDTO result = auth.loginWithEmail("ana@mail.com", code);

        assertThat(result.getToken()).isEqualTo("jwt");
        assertThat(result.getUser().getEmail()).isEqualTo("ana@mail.com");
        assertThat(result.getUser().getFullName()).isEqualTo("ana");
        assertThat(result.getUser().getRole()).isEqualTo("USER");
    }

    @Test
    void fixedCode_sendsNoEmail() {
        service("123456").sendEmailCode("demo@mail.com");

        verify(emailSender, never()).send(anyString(), anyString(), anyString());
        assertThat(codes.getSession("email:demo@mail.com")).isEqualTo("123456");
    }

    @Test
    void wrongCode_isRejected_andCodeDiesAfterMaxAttempts() {
        AuthService auth = service("123456");
        auth.sendEmailCode("x@mail.com");

        for (int i = 0; i < 3; i++) {
            assertThatThrownBy(() -> auth.loginWithEmail("x@mail.com", "000000"))
                    .isInstanceOf(AuthenticationFailedException.class);
        }
        // Even the right code no longer works: the session was dropped
        assertThatThrownBy(() -> auth.loginWithEmail("x@mail.com", "123456"))
                .isInstanceOf(AuthenticationFailedException.class)
                .hasMessageContaining("Solicita uno nuevo");
    }

    @Test
    void configuredEmailProvider_overridesFixedCode() {
        when(emailSender.isConfigured()).thenReturn(true);
        service("123456").sendEmailCode("real@mail.com");

        verify(emailSender).send(org.mockito.ArgumentMatchers.eq("real@mail.com"), anyString(), anyString());
        assertThat(codes.getSession("email:real@mail.com")).isNotEqualTo("123456");
    }

    @Test
    void adminEmail_getsAdminRole() {
        AuthService auth = service("123456");
        when(userRepository.findByEmailIgnoreCase("admin@revente.com")).thenReturn(Optional.empty());
        auth.sendEmailCode("admin@revente.com");

        assertThat(auth.loginWithEmail("admin@revente.com", "123456").getUser().getRole()).isEqualTo("ADMIN");
    }

    @Test
    void googleLogin_usesVerifiedProfile() {
        when(googleTokenVerifier.verify("google-token"))
                .thenReturn(new GoogleTokenVerifier.GoogleUser("Fio@Gmail.com", "Fiorella", "https://img"));
        when(userRepository.findByEmailIgnoreCase("fio@gmail.com")).thenReturn(Optional.empty());

        AuthResponseDTO result = service("").loginWithGoogle("google-token");

        assertThat(result.getUser().getFullName()).isEqualTo("Fiorella");
        assertThat(result.getUser().getProfileImageUrl()).isEqualTo("https://img");
    }

    @Test
    void twoFactor_setupEnable_thenLoginNeedsCode_andRecoveryCodeWorksOnce() throws Exception {
        AuthService auth = service("123456");
        UserEntity user = new UserEntity();
        user.setId(UUID.randomUUID());
        user.setEmail("seller@mail.com");
        when(userRepository.findById(user.getId())).thenReturn(Optional.of(user));
        when(userRepository.findByEmailIgnoreCase("seller@mail.com")).thenReturn(Optional.of(user));
        String id = user.getId().toString();

        String secret = auth.setupTwoFactor(id).secret();
        assertThat(user.isTotpEnabled()).isFalse();
        String[] recovery = auth.enableTwoFactor(id, currentCode(secret));
        assertThat(user.isTotpEnabled()).isTrue();
        assertThat(recovery).hasSize(8);

        auth.sendEmailCode("seller@mail.com");
        AuthResponseDTO step1 = auth.loginWithEmail("seller@mail.com", "123456");
        assertThat(step1.isTwoFactorRequired()).isTrue();
        assertThat(step1.getToken()).isNull();

        assertThat(auth.verifyTwoFactor(step1.getChallengeId(), currentCode(secret)).getToken()).isEqualTo("jwt");

        // Recovery code: valid once
        auth.sendEmailCode("seller@mail.com");
        String challenge2 = auth.loginWithEmail("seller@mail.com", "123456").getChallengeId();
        assertThat(auth.verifyTwoFactor(challenge2, recovery[0]).getToken()).isEqualTo("jwt");
        auth.sendEmailCode("seller@mail.com");
        String challenge3 = auth.loginWithEmail("seller@mail.com", "123456").getChallengeId();
        assertThatThrownBy(() -> auth.verifyTwoFactor(challenge3, recovery[0]))
                .isInstanceOf(AuthenticationFailedException.class);
    }

    @Test
    void enableTwoFactor_withWrongCode_staysOff() {
        AuthService auth = service("");
        UserEntity user = new UserEntity();
        user.setId(UUID.randomUUID());
        user.setEmail("a@mail.com");
        when(userRepository.findById(user.getId())).thenReturn(Optional.of(user));

        auth.setupTwoFactor(user.getId().toString());

        assertThatThrownBy(() -> auth.enableTwoFactor(user.getId().toString(), "000000"))
                .isInstanceOf(AuthenticationFailedException.class);
        assertThat(user.isTotpEnabled()).isFalse();
    }

    static String currentCode(String secret) throws Exception {
        long counter = new SystemTimeProvider().getTime() / 30;
        return new DefaultCodeGenerator().generate(secret, counter);
    }
}
