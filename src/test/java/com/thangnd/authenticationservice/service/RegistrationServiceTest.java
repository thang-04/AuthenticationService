package com.thangnd.authenticationservice.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.thangnd.authenticationservice.dto.RegisterRequest;
import com.thangnd.authenticationservice.entity.UserProfile;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class RegistrationServiceTest {

    @Mock
    private KeycloakUserService keycloakUserService;

    @Mock
    private ProfileService profileService;

    @InjectMocks
    private RegistrationService registrationService;

    private final RegisterRequest req =
            new RegisterRequest("john", "john@example.com", "password123", "John Doe", "0900000000");

    @Test
    void register_createsUserThenProfile() {
        when(keycloakUserService.createUser(req)).thenReturn("kc-123");
        when(profileService.createProfile(eq("kc-123"), eq(req))).thenReturn(new UserProfile());

        String userId = registrationService.register(req);

        assertThat(userId).isEqualTo("kc-123");
        verify(profileService).createProfile("kc-123", req);
    }

    @Test
    void register_whenProfileFails_rollsBackKeycloakUser() {
        when(keycloakUserService.createUser(req)).thenReturn("kc-123");
        when(profileService.createProfile(any(), any())).thenThrow(new RuntimeException("db down"));

        assertThatThrownBy(() -> registrationService.register(req))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("db down");

        verify(keycloakUserService).deleteUser("kc-123");
    }
}
