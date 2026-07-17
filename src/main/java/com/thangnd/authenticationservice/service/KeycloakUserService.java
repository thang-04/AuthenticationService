package com.thangnd.authenticationservice.service;

import com.thangnd.authenticationservice.config.KeycloakAdminProperties;
import com.thangnd.authenticationservice.dto.RegisterRequest;
import com.thangnd.authenticationservice.exception.ApiException;
import jakarta.ws.rs.core.Response;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.keycloak.admin.client.CreatedResponseUtil;
import org.keycloak.admin.client.Keycloak;
import org.keycloak.admin.client.resource.RealmResource;
import org.keycloak.representations.idm.CredentialRepresentation;
import org.keycloak.representations.idm.RoleRepresentation;
import org.keycloak.representations.idm.UserRepresentation;
import org.springframework.stereotype.Service;

/** Bao bọc Keycloak Admin API cho các thao tác quản lý user (đăng ký, gán role). */
@Slf4j
@Service
@RequiredArgsConstructor
public class KeycloakUserService {

    private final Keycloak keycloak;
    private final KeycloakAdminProperties props;

    /**
     * Tạo user trong Keycloak và gán role mặc định.
     *
     * @return keycloak user id (sub) của user vừa tạo
     */
    public String createUser(RegisterRequest req) {
        RealmResource realm = keycloak.realm(props.getRealm());

        UserRepresentation user = new UserRepresentation();
        user.setUsername(req.username());
        user.setEmail(req.email());
        user.setFirstName(req.fullName());
        user.setEnabled(true);
        user.setEmailVerified(false);

        CredentialRepresentation credential = new CredentialRepresentation();
        credential.setType(CredentialRepresentation.PASSWORD);
        credential.setValue(req.password());
        credential.setTemporary(false);
        user.setCredentials(List.of(credential));

        String userId;
        try (Response response = realm.users().create(user)) {
            int status = response.getStatus();
            if (status == Response.Status.CONFLICT.getStatusCode()) {
                throw ApiException.conflict("Username hoặc email đã tồn tại");
            }
            if (status != Response.Status.CREATED.getStatusCode()) {
                log.error("Tạo user Keycloak thất bại, HTTP {}", status);
                throw ApiException.badGateway("Không tạo được user trên Keycloak");
            }
            userId = CreatedResponseUtil.getCreatedId(response);
        }

        assignRealmRole(userId, props.getDefaultRole());
        return userId;
    }

    /** Gán một realm role cho user; bỏ qua nếu role không tồn tại (chỉ log). */
    public void assignRealmRole(String userId, String roleName) {
        RealmResource realm = keycloak.realm(props.getRealm());
        try {
            RoleRepresentation role = realm.roles().get(roleName).toRepresentation();
            realm.users().get(userId).roles().realmLevel().add(List.of(role));
        } catch (Exception e) {
            log.warn("Không gán được role {} cho user {}: {}", roleName, userId, e.getMessage());
        }
    }

    /** Xoá user (dùng để rollback khi bước tạo profile thất bại). */
    public void deleteUser(String userId) {
        try (Response ignored = keycloak.realm(props.getRealm()).users().delete(userId)) {
            log.info("Đã rollback (xoá) user Keycloak {}", userId);
        } catch (Exception e) {
            log.error("Rollback xoá user Keycloak {} thất bại: {}", userId, e.getMessage());
        }
    }
}
