package com.revente.backend.application.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.revente.backend.application.dto.AuthRequests;
import com.revente.backend.application.dto.AuthResponseDTO;
import com.revente.backend.application.dto.UpdateProfileRequestDTO;
import com.revente.backend.application.service.AuthService;
import com.revente.backend.application.service.UserService;
import com.revente.backend.common.ApiResponse;
import com.revente.backend.common.CurrentUser;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/v1/users")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;
    private final AuthService authService;

    @GetMapping("/me")
    public ResponseEntity<ApiResponse<AuthResponseDTO.UserSummary>> me() {
        return ResponseEntity.ok(ApiResponse.success(
                AuthResponseDTO.UserSummary.fromEntity(userService.getById(CurrentUser.id())), "Usuario actual"));
    }

    @PatchMapping("/profile")
    public ResponseEntity<ApiResponse<AuthResponseDTO.UserSummary>> updateProfile(
            @Valid @RequestBody UpdateProfileRequestDTO request) {
        return ResponseEntity.ok(ApiResponse.success(
                AuthResponseDTO.UserSummary.fromEntity(userService.updateProfile(CurrentUser.id(), request)),
                "Perfil actualizado correctamente"));
    }

    /** 2FA step 1: returns the secret and a QR to scan with an authenticator app. */
    @PostMapping("/me/2fa/setup")
    public ResponseEntity<ApiResponse<AuthRequests.TwoFactorSetup>> setupTwoFactor() {
        return ResponseEntity.ok(ApiResponse.success(authService.setupTwoFactor(CurrentUser.id()),
                "Escanea el QR y confirma con un código"));
    }

    /** 2FA step 2: confirms with a code and returns recovery codes (shown only once). */
    @PostMapping("/me/2fa/enable")
    public ResponseEntity<ApiResponse<AuthRequests.RecoveryCodes>> enableTwoFactor(
            @Valid @RequestBody AuthRequests.TwoFactorCode request) {
        return ResponseEntity.ok(ApiResponse.success(
                new AuthRequests.RecoveryCodes(authService.enableTwoFactor(CurrentUser.id(), request.code())),
                "Verificación en dos pasos activada. Guarda los códigos de respaldo."));
    }

    @PostMapping("/me/2fa/disable")
    public ResponseEntity<ApiResponse<Void>> disableTwoFactor(@Valid @RequestBody AuthRequests.TwoFactorCode request) {
        authService.disableTwoFactor(CurrentUser.id(), request.code());
        return ResponseEntity.ok(ApiResponse.success(null, "Verificación en dos pasos desactivada"));
    }
}
