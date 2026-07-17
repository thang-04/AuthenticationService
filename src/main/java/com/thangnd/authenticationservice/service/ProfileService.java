package com.thangnd.authenticationservice.service;

import com.thangnd.authenticationservice.dto.RegisterRequest;
import com.thangnd.authenticationservice.dto.UpdateProfileRequest;
import com.thangnd.authenticationservice.entity.UserProfile;
import com.thangnd.authenticationservice.exception.ApiException;
import com.thangnd.authenticationservice.repository.UserProfileRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Quản lý profile mở rộng trong MySQL, liên kết với user Keycloak qua keycloakUserId. */
@Service
@RequiredArgsConstructor
public class ProfileService {

    private final UserProfileRepository repository;

    @Transactional
    public UserProfile createProfile(String keycloakUserId, RegisterRequest req) {
        UserProfile profile = UserProfile.builder()
                .keycloakUserId(keycloakUserId)
                .email(req.email())
                .fullName(req.fullName())
                .phone(req.phone())
                .status("ACTIVE")
                .build();
        return repository.save(profile);
    }

    @Transactional(readOnly = true)
    public UserProfile getByKeycloakUserId(String keycloakUserId) {
        return repository.findByKeycloakUserId(keycloakUserId)
                .orElseThrow(() -> ApiException.notFound("Không tìm thấy profile"));
    }

    @Transactional
    public UserProfile updateProfile(String keycloakUserId, UpdateProfileRequest req) {
        UserProfile profile = getByKeycloakUserId(keycloakUserId);
        if (req.fullName() != null) {
            profile.setFullName(req.fullName());
        }
        if (req.phone() != null) {
            profile.setPhone(req.phone());
        }
        if (req.avatarUrl() != null) {
            profile.setAvatarUrl(req.avatarUrl());
        }
        return repository.save(profile);
    }
}
