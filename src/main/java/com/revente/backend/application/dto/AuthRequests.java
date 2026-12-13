package com.revente.backend.application.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

/** Small request bodies for the auth endpoints. */
public final class AuthRequests {

    private AuthRequests() {}

    public record SendEmailCode(@NotBlank @Email String email) {}

    public record EmailLogin(@NotBlank @Email String email, @NotBlank String code) {}

    public record GoogleLogin(@NotBlank String idToken) {}

    public record TwoFactorLogin(@NotBlank String challengeId, @NotBlank String code) {}

    public record TwoFactorCode(@NotBlank String code) {}

    public record TwoFactorSetup(String secret, String otpauthUri, String qrImage) {}

    public record RecoveryCodes(String[] recoveryCodes) {}
}
