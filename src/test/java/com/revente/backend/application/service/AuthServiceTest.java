package com.revente.backend.application.service;

import java.util.Optional;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;

import com.revente.backend.application.dto.AuthCheckResponseDTO;
import com.revente.backend.infrastructure.persistence.entity.UserEntity;
import com.revente.backend.infrastructure.persistence.repository.UserRepository;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private com.revente.backend.infrastructure.security.JwtService jwtService;

    @Mock
    private com.revente.backend.infrastructure.external.GoogleIdentityService googleIdentityService;

    @Mock
    private OtpSessionManager otpSessionManager;

    @InjectMocks
    private AuthService authService;

    @Test
    void checkStatus_WhenUserExists_ShouldReturnExistsTrue() {
        // Arrange
        String phone = "+51999888777";
        UserEntity mockUser = new UserEntity();
        mockUser.setPhone(phone);
        mockUser.setUsername("ricardo"); // Profile complete

        Mockito.when(userRepository.findByPhone(phone)).thenReturn(Optional.of(mockUser));

        // Act
        AuthCheckResponseDTO response = authService.checkStatus(phone);

        // Assert
        Assertions.assertTrue(response.isExists());
        Assertions.assertTrue(response.isProfileComplete());
        Assertions.assertFalse(response.isKyVerified());
    }

    @Test
    void checkStatus_WhenUserDoesNotExist_ShouldReturnExistsFalse() {
        // Arrange
        String phone = "+51000000000";
        Mockito.when(userRepository.findByPhone(phone)).thenReturn(Optional.empty());

        // Act
        AuthCheckResponseDTO response = authService.checkStatus(phone);

        // Assert
        Assertions.assertFalse(response.isExists());
    }

    @Test
    void sendOtp_storesSessionReturnedByProvider() {
        Mockito.when(googleIdentityService.sendOtp("+51999888777")).thenReturn("MOCK_SESSION_+51999888777");

        authService.sendOtp("+51999888777");

        Mockito.verify(otpSessionManager).saveSession("+51999888777", "MOCK_SESSION_+51999888777");
    }

    @Test
    void loginWithPhone_newUser_registersAndReturnsToken() {
        String phone = "+51911222333";
        Mockito.when(otpSessionManager.getSession(phone)).thenReturn("MOCK_SESSION_" + phone);
        Mockito.when(googleIdentityService.verifyOtp("MOCK_SESSION_" + phone, "123456"))
                .thenReturn("MOCK_ID_TOKEN:" + phone);
        Mockito.when(userRepository.findByPhone(phone)).thenReturn(Optional.empty());
        Mockito.when(userRepository.save(Mockito.any(UserEntity.class))).thenAnswer(inv -> {
            UserEntity saved = inv.getArgument(0);
            saved.setId(java.util.UUID.randomUUID());
            return saved;
        });
        Mockito.when(jwtService.generateToken(Mockito.any(UserEntity.class))).thenReturn("jwt-token");

        com.revente.backend.application.dto.AuthResponseDTO response = authService.loginWithPhone(
                new com.revente.backend.application.dto.LoginRequestDTO(phone, "123456"));

        Assertions.assertEquals("jwt-token", response.getToken());
        org.mockito.ArgumentCaptor<UserEntity> captor = org.mockito.ArgumentCaptor.forClass(UserEntity.class);
        Mockito.verify(userRepository).save(captor.capture());
        Assertions.assertEquals("firebase_uid_51911222333", captor.getValue().getFirebaseUid());
        Assertions.assertEquals("User 2333", captor.getValue().getFullName());
        Mockito.verify(otpSessionManager).removeSession(phone);
    }

    @Test
    void loginWithPhone_existingUser_doesNotCreateAnother() {
        String phone = "+51999888777";
        UserEntity existing = new UserEntity();
        existing.setId(java.util.UUID.randomUUID());
        existing.setPhone(phone);
        Mockito.when(otpSessionManager.getSession(phone)).thenReturn("MOCK_SESSION_" + phone);
        Mockito.when(googleIdentityService.verifyOtp("MOCK_SESSION_" + phone, "123456"))
                .thenReturn("MOCK_ID_TOKEN:" + phone);
        Mockito.when(userRepository.findByPhone(phone)).thenReturn(Optional.of(existing));
        Mockito.when(jwtService.generateToken(existing)).thenReturn("jwt-token");

        authService.loginWithPhone(new com.revente.backend.application.dto.LoginRequestDTO(phone, "123456"));

        Mockito.verify(userRepository, Mockito.never()).save(Mockito.any());
    }

    @Test
    void loginWithPhone_withoutOtpSession_isRejected() {
        Mockito.when(otpSessionManager.getSession("+51900000000")).thenReturn(null);

        Assertions.assertThrows(
                com.revente.backend.infrastructure.exception.custom.FirebaseAuthenticationException.class,
                () -> authService.loginWithPhone(
                        new com.revente.backend.application.dto.LoginRequestDTO("+51900000000", "123456")));
    }

    @Test
    void loginWithPhone_wrongCode_countsFailedAttempt() {
        String phone = "+51999888777";
        Mockito.when(otpSessionManager.getSession(phone)).thenReturn("MOCK_SESSION_" + phone);
        Mockito.when(googleIdentityService.verifyOtp("MOCK_SESSION_" + phone, "000000"))
                .thenThrow(new com.revente.backend.infrastructure.exception.custom.FirebaseAuthenticationException("bad"));

        Assertions.assertThrows(
                com.revente.backend.infrastructure.exception.custom.FirebaseAuthenticationException.class,
                () -> authService.loginWithPhone(
                        new com.revente.backend.application.dto.LoginRequestDTO(phone, "000000")));
        Mockito.verify(otpSessionManager).registerFailedAttempt(phone);
        Mockito.verify(otpSessionManager, Mockito.never()).removeSession(phone);
    }
}
