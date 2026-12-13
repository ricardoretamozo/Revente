package com.revente.backend.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.revente.backend.application.dto.UpdateProfileRequestDTO;
import com.revente.backend.infrastructure.exception.custom.EntityNotFoundException;
import com.revente.backend.infrastructure.persistence.entity.UserEntity;
import com.revente.backend.infrastructure.persistence.repository.UserRepository;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock private UserRepository userRepository;
    @InjectMocks private UserService userService;

    private final UUID userId = UUID.randomUUID();

    @Test
    void updateProfile_updatesProvidedFields() {
        UserEntity user = new UserEntity();
        user.setUsername("old");
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(userRepository.existsByUsername("nuevo")).thenReturn(false);
        when(userRepository.save(user)).thenReturn(user);

        UserEntity result = userService.updateProfile(userId.toString(), UpdateProfileRequestDTO.builder()
                .username("nuevo").bio("Fan del rock").profileImageUrl("https://img/1.png").build());

        assertThat(result.getUsername()).isEqualTo("nuevo");
        assertThat(result.getBio()).isEqualTo("Fan del rock");
        assertThat(result.getProfileImageUrl()).isEqualTo("https://img/1.png");
    }

    @Test
    void updateProfile_keepingSameUsername_skipsUniquenessCheck() {
        UserEntity user = new UserEntity();
        user.setUsername("ricardo");
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(userRepository.save(user)).thenReturn(user);

        userService.updateProfile(userId.toString(), UpdateProfileRequestDTO.builder().username("ricardo").build());

        verify(userRepository, never()).existsByUsername(any());
    }

    @Test
    void updateProfile_withTakenUsername_throws() {
        UserEntity user = new UserEntity();
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(userRepository.existsByUsername("tomado")).thenReturn(true);

        assertThatThrownBy(() -> userService.updateProfile(userId.toString(),
                UpdateProfileRequestDTO.builder().username("tomado").build()))
                .isInstanceOf(IllegalArgumentException.class);
        verify(userRepository, never()).save(any());
    }

    @Test
    void updateProfile_whenUserMissing_throwsNotFound() {
        when(userRepository.findById(userId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> userService.updateProfile(userId.toString(),
                UpdateProfileRequestDTO.builder().bio("x").build()))
                .isInstanceOf(EntityNotFoundException.class);
    }
}
