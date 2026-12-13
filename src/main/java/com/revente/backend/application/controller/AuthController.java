package com.revente.backend.application.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.revente.backend.application.dto.AuthRequests;
import com.revente.backend.application.dto.AuthResponseDTO;
import com.revente.backend.application.service.AuthService;
import com.revente.backend.common.ApiResponse;
import com.revente.backend.common.CurrentUser;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    /** Sends a 6-digit login code by email (valid 5 minutes). In the demo the code is always 123456. */
    @PostMapping("/email/send-code")
    public ResponseEntity<ApiResponse<Void>> sendEmailCode(@Valid @RequestBody AuthRequests.SendEmailCode request) {
        authService.sendEmailCode(request.email());
        return ResponseEntity.ok(ApiResponse.success(null, "Código enviado al correo"));
    }

    /** Logs in (or signs up) with the emailed code. */
    @PostMapping("/email/login")
    public ResponseEntity<ApiResponse<AuthResponseDTO>> loginWithEmail(
            @Valid @RequestBody AuthRequests.EmailLogin request) {
        return ResponseEntity.ok(ApiResponse.success(
                authService.loginWithEmail(request.email(), request.code()), "Login exitoso"));
    }

    /** Logs in (or signs up) with the ID token from "Sign in with Google". */
    @PostMapping("/google")
    public ResponseEntity<ApiResponse<AuthResponseDTO>> loginWithGoogle(
            @Valid @RequestBody AuthRequests.GoogleLogin request) {
        return ResponseEntity.ok(ApiResponse.success(authService.loginWithGoogle(request.idToken()), "Login exitoso"));
    }

    /** Second step when the login answered twoFactorRequired: authenticator or recovery code. */
    @PostMapping("/2fa/verify")
    public ResponseEntity<ApiResponse<AuthResponseDTO>> verifyTwoFactor(
            @Valid @RequestBody AuthRequests.TwoFactorLogin request) {
        return ResponseEntity.ok(ApiResponse.success(
                authService.verifyTwoFactor(request.challengeId(), request.code()), "Login exitoso"));
    }

    /** Requires a valid (not yet expired) token; returns a new one with a fresh expiration. */
    @PostMapping("/refresh")
    public ResponseEntity<ApiResponse<AuthResponseDTO>> refresh() {
        return ResponseEntity.ok(ApiResponse.success(authService.refresh(CurrentUser.id()), "Token renovado"));
    }
}
