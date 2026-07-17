package com.thangnd.authenticationservice.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import com.thangnd.authenticationservice.dto.RegisterRequest;
import com.thangnd.authenticationservice.dto.UpdateProfileRequest;
import com.thangnd.authenticationservice.entity.UserProfile;
import com.thangnd.authenticationservice.exception.ApiException;
import com.thangnd.authenticationservice.repository.UserProfileRepository;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ProfileServiceTest {

    @Mock
    private UserProfileRepository repository;

    @InjectMocks
    private ProfileService profileService;

    @Test
    void createProfile_persistsWithKeycloakUserId() {
        RegisterRequest req = new RegisterRequest("john", "john@example.com", "password123", "John Doe", "0900000000");
        when(repository.save(any(UserProfile.class))).thenAnswer(inv -> inv.getArgument(0));

        UserProfile saved = profileService.createProfile("kc-123", req);

        assertThat(saved.getKeycloakUserId()).isEqualTo("kc-123");
        assertThat(saved.getEmail()).isEqualTo("john@example.com");
        assertThat(saved.getStatus()).isEqualTo("ACTIVE");
    }

    @Test
    void getByKeycloakUserId_whenMissing_throwsNotFound() {
        when(repository.findByKeycloakUserId("missing")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> profileService.getByKeycloakUserId("missing"))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("Không tìm thấy");
    }

    @Test
    void updateProfile_onlyUpdatesNonNullFields() {
        UserProfile existing = UserProfile.builder()
                .keycloakUserId("kc-1")
                .email("a@example.com")
                .fullName("Old Name")
                .phone("111")
                .build();
        when(repository.findByKeycloakUserId("kc-1")).thenReturn(Optional.of(existing));
        when(repository.save(any(UserProfile.class))).thenAnswer(inv -> inv.getArgument(0));

        UserProfile updated = profileService.updateProfile("kc-1", new UpdateProfileRequest("New Name", null, "http://img"));

        assertThat(updated.getFullName()).isEqualTo("New Name");
        assertThat(updated.getPhone()).isEqualTo("111"); // giữ nguyên vì null
        assertThat(updated.getAvatarUrl()).isEqualTo("http://img");
    }
}
