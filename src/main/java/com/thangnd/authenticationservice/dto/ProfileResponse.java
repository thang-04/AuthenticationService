package com.thangnd.authenticationservice.dto;

import com.thangnd.authenticationservice.entity.UserProfile;

/** Thông tin profile trả về cho client. */
public record ProfileResponse(
        String keycloakUserId,
        String email,
        String fullName,
        String phone,
        String avatarUrl,
        String status) {

    public static ProfileResponse from(UserProfile p) {
        return new ProfileResponse(
                p.getKeycloakUserId(),
                p.getEmail(),
                p.getFullName(),
                p.getPhone(),
                p.getAvatarUrl(),
                p.getStatus());
    }
}
