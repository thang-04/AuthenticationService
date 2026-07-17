package com.thangnd.authenticationservice.controller;

import com.thangnd.authenticationservice.dto.CurrentUserResponse;
import com.thangnd.authenticationservice.dto.RegisterRequest;
import com.thangnd.authenticationservice.service.RegistrationService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Các endpoint xác thực: đăng ký (facade qua Keycloak Admin API) và thông tin phiên hiện tại.
 * Đăng nhập/đăng xuất do Spring Security xử lý (oauth2Login, logoutUrl {@code /api/auth/logout}).
 */
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final RegistrationService registrationService;

    @PostMapping("/register")
    public ResponseEntity<Map<String, String>> register(@Valid @RequestBody RegisterRequest request) {
        String userId = registrationService.register(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("userId", userId));
    }

    @GetMapping("/me")
    public CurrentUserResponse me(@AuthenticationPrincipal OidcUser user) {
        List<String> roles = user.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .filter(a -> a.startsWith("ROLE_"))
                .toList();
        return new CurrentUserResponse(
                user.getSubject(),
                user.getPreferredUsername(),
                user.getEmail(),
                roles);
    }
}
