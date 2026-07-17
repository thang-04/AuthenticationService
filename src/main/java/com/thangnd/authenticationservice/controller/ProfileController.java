package com.thangnd.authenticationservice.controller;

import com.thangnd.authenticationservice.dto.ProfileResponse;
import com.thangnd.authenticationservice.dto.UpdateProfileRequest;
import com.thangnd.authenticationservice.service.ProfileService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Đọc/cập nhật profile của chính người dùng đang đăng nhập. */
@RestController
@RequestMapping("/api/profile")
@RequiredArgsConstructor
public class ProfileController {

    private final ProfileService profileService;

    @GetMapping("/me")
    public ProfileResponse getMyProfile(@AuthenticationPrincipal OidcUser user) {
        return ProfileResponse.from(profileService.getByKeycloakUserId(user.getSubject()));
    }

    @PutMapping("/me")
    public ProfileResponse updateMyProfile(@AuthenticationPrincipal OidcUser user,
                                           @Valid @RequestBody UpdateProfileRequest request) {
        return ProfileResponse.from(profileService.updateProfile(user.getSubject(), request));
    }
}
