package com.thangnd.authenticationservice.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** Ánh xạ các thuộc tính {@code keycloak.admin.*} dùng để gọi Keycloak Admin API. */
@Getter
@Setter
@ConfigurationProperties(prefix = "keycloak.admin")
public class KeycloakAdminProperties {

    /** URL gốc của Keycloak, ví dụ http://localhost:8081 */
    private String serverUrl;

    /** Tên realm quản lý user, ví dụ "capstone" */
    private String realm;

    /** Client (service account) dùng để gọi Admin API, ví dụ "auth-admin" */
    private String clientId;

    /** Secret của client service account */
    private String clientSecret;

    /** Realm role gán mặc định cho user mới đăng ký */
    private String defaultRole = "ROLE_USER";
}
