package com.thangnd.authenticationservice.service;

import com.thangnd.authenticationservice.dto.RegisterRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * Điều phối luồng đăng ký: tạo user trong Keycloak rồi tạo profile trong MySQL.
 * Nếu tạo profile lỗi thì xoá-bù user Keycloak vừa tạo để tránh trạng thái lệch (v1 dùng bù trừ đơn giản).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RegistrationService {

    private final KeycloakUserService keycloakUserService;
    private final ProfileService profileService;

    public String register(RegisterRequest req) {
        String keycloakUserId = keycloakUserService.createUser(req);
        try {
            profileService.createProfile(keycloakUserId, req);
        } catch (RuntimeException e) {
            log.error("Tạo profile thất bại, rollback user Keycloak {}", keycloakUserId, e);
            keycloakUserService.deleteUser(keycloakUserId);
            throw e;
        }
        return keycloakUserId;
    }
}
