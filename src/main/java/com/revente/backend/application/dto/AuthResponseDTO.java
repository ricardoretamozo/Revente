package com.revente.backend.application.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.revente.backend.infrastructure.persistence.entity.UserEntity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Login result. Either {@code token} is set, or {@code twoFactorRequired} is true and the
 * client must call /auth/2fa/verify with {@code challengeId} and the authenticator code.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class AuthResponseDTO {

    private String token;
    private UserSummary user;
    private boolean twoFactorRequired;
    private String challengeId;

    @Data
    @Builder
    @AllArgsConstructor
    public static class UserSummary {
        private String id;
        private String email;
        private String fullName;
        private String username;
        private String profileImageUrl;
        private String role;
        private boolean verified;
        private boolean profileComplete;
        private boolean twoFactorEnabled;

        public static UserSummary fromEntity(UserEntity u) {
            return UserSummary.builder()
                    .id(u.getId() != null ? u.getId().toString() : null)
                    .email(u.getEmail())
                    .fullName(u.getFullName())
                    .username(u.getUsername())
                    .profileImageUrl(u.getProfileImageUrl())
                    .role(u.getRole().name())
                    .verified(u.isVerified())
                    .profileComplete(u.getUsername() != null && !u.getUsername().isBlank())
                    .twoFactorEnabled(u.isTotpEnabled())
                    .build();
        }
    }
}
