package com.revente.backend.application.service;

import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

import com.revente.backend.application.dto.AuthRequests.TwoFactorSetup;
import com.revente.backend.application.dto.AuthResponseDTO;
import com.revente.backend.infrastructure.exception.custom.AuthenticationFailedException;
import com.revente.backend.infrastructure.exception.custom.EntityNotFoundException;
import com.revente.backend.infrastructure.external.EmailSender;
import com.revente.backend.infrastructure.external.GoogleTokenVerifier;
import com.revente.backend.infrastructure.persistence.entity.UserEntity;
import com.revente.backend.infrastructure.persistence.repository.UserRepository;
import com.revente.backend.infrastructure.security.JwtService;

import jakarta.transaction.Transactional;

/** Email code login, Google login and optional TOTP second factor. */
@Service
public class AuthService {

    private static final String EMAIL_KEY = "email:";
    private static final String CHALLENGE_KEY = "2fa:";

    private final UserRepository userRepository;
    private final JwtService jwtService;
    private final OtpSessionManager codes;
    private final EmailSender emailSender;
    private final GoogleTokenVerifier googleTokenVerifier;
    private final TotpService totpService;
    private final String fixedCode;
    private final List<String> adminEmails;
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
    private final SecureRandom random = new SecureRandom();

    public AuthService(UserRepository userRepository, JwtService jwtService, OtpSessionManager codes,
            EmailSender emailSender, GoogleTokenVerifier googleTokenVerifier, TotpService totpService,
            @Value("${app.otp.fixed-code:}") String fixedCode,
            @Value("${app.admin-emails:}") List<String> adminEmails) {
        this.userRepository = userRepository;
        this.jwtService = jwtService;
        this.codes = codes;
        this.emailSender = emailSender;
        this.googleTokenVerifier = googleTokenVerifier;
        this.totpService = totpService;
        // A real email provider wins over the demo's fixed code
        this.fixedCode = emailSender.isConfigured() ? "" : fixedCode;
        this.adminEmails = adminEmails.stream().map(AuthService::normalize).toList();
    }

    // ---- Email code ----

    public void sendEmailCode(String email) {
        String to = normalize(email);
        String code = fixedCode.isBlank() ? String.format("%06d", random.nextInt(1_000_000)) : fixedCode;
        codes.saveSession(EMAIL_KEY + to, code);
        if (fixedCode.isBlank()) {
            emailSender.send(to, "Tu código de Revente: " + code,
                    "Tu código para entrar a Revente es " + code + ". Vence en 5 minutos.");
        }
    }

    @Transactional
    public AuthResponseDTO loginWithEmail(String email, String code) {
        String key = EMAIL_KEY + normalize(email);
        String expected = codes.getSession(key);
        if (expected == null) {
            throw new AuthenticationFailedException("No hay un código activo para este correo. Solicita uno nuevo.");
        }
        if (!expected.equals(code.trim())) {
            codes.registerFailedAttempt(key);
            throw new AuthenticationFailedException("Código incorrecto");
        }
        codes.removeSession(key);
        return completeLogin(findOrCreate(normalize(email), null, null));
    }

    // ---- Google ----

    @Transactional
    public AuthResponseDTO loginWithGoogle(String idToken) {
        GoogleTokenVerifier.GoogleUser google = googleTokenVerifier.verify(idToken);
        return completeLogin(findOrCreate(normalize(google.email()), google.name(), google.picture()));
    }

    // ---- Second factor ----

    public AuthResponseDTO verifyTwoFactor(String challengeId, String code) {
        String key = CHALLENGE_KEY + challengeId;
        String userId = codes.getSession(key);
        if (userId == null) {
            throw new AuthenticationFailedException("La verificación expiró. Vuelve a iniciar sesión.");
        }
        UserEntity user = getUser(userId);
        if (!totpService.isValid(user.getTotpSecret(), code) && !useRecoveryCode(user, code)) {
            codes.registerFailedAttempt(key);
            throw new AuthenticationFailedException("Código de verificación incorrecto");
        }
        codes.removeSession(key);
        return tokenFor(user);
    }

    /** Step 1: creates a secret and returns the QR. 2FA stays off until confirmed. */
    @Transactional
    public TwoFactorSetup setupTwoFactor(String userId) {
        UserEntity user = getUser(userId);
        if (user.isTotpEnabled()) {
            throw new IllegalArgumentException("La verificación en dos pasos ya está activada");
        }
        String secret = totpService.newSecret();
        user.setTotpSecret(secret);
        userRepository.save(user);
        String account = user.getEmail() != null ? user.getEmail() : user.getId().toString();
        return new TwoFactorSetup(secret, totpService.otpauthUri(secret, account),
                totpService.qrImage(secret, account));
    }

    /** Step 2: confirms with a code from the app and returns one-time recovery codes. */
    @Transactional
    public String[] enableTwoFactor(String userId, String code) {
        UserEntity user = getUser(userId);
        if (user.isTotpEnabled() || user.getTotpSecret() == null) {
            throw new IllegalArgumentException("Primero genera el código QR");
        }
        if (!totpService.isValid(user.getTotpSecret(), code)) {
            throw new AuthenticationFailedException("Código de verificación incorrecto");
        }
        String[] recovery = totpService.newRecoveryCodes();
        user.setTotpEnabled(true);
        user.setTotpRecoveryCodes(String.join(",", Arrays.stream(recovery).map(encoder::encode).toList()));
        userRepository.save(user);
        return recovery;
    }

    @Transactional
    public void disableTwoFactor(String userId, String code) {
        UserEntity user = getUser(userId);
        if (!user.isTotpEnabled()) {
            return;
        }
        if (!totpService.isValid(user.getTotpSecret(), code) && !useRecoveryCode(user, code)) {
            throw new AuthenticationFailedException("Código de verificación incorrecto");
        }
        user.setTotpEnabled(false);
        user.setTotpSecret(null);
        user.setTotpRecoveryCodes(null);
        userRepository.save(user);
    }

    // ---- Tokens ----

    /** Issues a fresh token for a user whose current token is still valid. */
    public AuthResponseDTO refresh(String userId) {
        return tokenFor(getUser(userId));
    }

    private AuthResponseDTO completeLogin(UserEntity user) {
        if (user.isTotpEnabled()) {
            String challengeId = UUID.randomUUID().toString();
            codes.saveSession(CHALLENGE_KEY + challengeId, user.getId().toString());
            return AuthResponseDTO.builder().twoFactorRequired(true).challengeId(challengeId).build();
        }
        return tokenFor(user);
    }

    private AuthResponseDTO tokenFor(UserEntity user) {
        return AuthResponseDTO.builder()
                .token(jwtService.generateToken(user))
                .user(AuthResponseDTO.UserSummary.fromEntity(user))
                .build();
    }

    private UserEntity findOrCreate(String email, String name, String picture) {
        UserEntity user = userRepository.findByEmailIgnoreCase(email).orElseGet(() -> {
            UserEntity u = new UserEntity();
            u.setEmail(email);
            u.setFullName(name != null ? name : email.substring(0, email.indexOf('@')));
            u.setProfileImageUrl(picture);
            return u;
        });
        if (adminEmails.contains(email)) {
            user.setRole(UserEntity.Role.ADMIN);
        }
        return userRepository.save(user);
    }

    /** Recovery codes work once: a used code is removed. */
    private boolean useRecoveryCode(UserEntity user, String code) {
        if (user.getTotpRecoveryCodes() == null || code == null) {
            return false;
        }
        List<String> hashes = new ArrayList<>(Arrays.asList(user.getTotpRecoveryCodes().split(",")));
        for (String hash : hashes) {
            if (encoder.matches(code.trim(), hash)) {
                hashes.remove(hash);
                user.setTotpRecoveryCodes(String.join(",", hashes));
                userRepository.save(user);
                return true;
            }
        }
        return false;
    }

    private UserEntity getUser(String userId) {
        return userRepository.findById(UUID.fromString(userId))
                .orElseThrow(() -> new EntityNotFoundException("Usuario no encontrado"));
    }

    private static String normalize(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }
}
