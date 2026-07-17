package com.thangnd.authenticationservice.controller;

import com.thangnd.authenticationservice.dto.ProfileResponse;
import com.thangnd.authenticationservice.repository.UserProfileRepository;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Endpoint mẫu minh hoạ RBAC: chỉ ROLE_ADMIN mới gọi được. */
@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminController {

    private final UserProfileRepository userProfileRepository;

    @GetMapping("/users")
    @PreAuthorize("hasRole('ADMIN')")
    public List<ProfileResponse> listUsers() {
        return userProfileRepository.findAll().stream()
                .map(ProfileResponse::from)
                .toList();
    }
}
