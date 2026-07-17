package com.thangnd.authenticationservice.dto;

import java.util.List;

/** Thông tin phiên đăng nhập hiện tại đọc từ Keycloak/OIDC. */
public record CurrentUserResponse(
        String userId,
        String username,
        String email,
        List<String> roles) {
}
