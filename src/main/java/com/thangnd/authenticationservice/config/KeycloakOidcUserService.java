package com.thangnd.authenticationservice.config;

import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserRequest;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserService;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.stereotype.Service;

/**
 * Trích xuất realm roles của Keycloak từ access token và thêm vào authorities của user.
 *
 * <p>Keycloak mặc định đặt {@code realm_access.roles} trong <b>access token</b> (không phải ID token),
 * nên ta parse access token thay vì phụ thuộc mapper "Add to ID token". Role đã đặt sẵn dạng
 * {@code ROLE_USER} / {@code ROLE_ADMIN} trong Keycloak nên map trực tiếp thành authority, giúp
 * {@code hasRole('ADMIN')} hoạt động.
 */
@Slf4j
@Service
public class KeycloakOidcUserService extends OidcUserService {

    @Override
    public OidcUser loadUser(OidcUserRequest userRequest) throws OAuth2AuthenticationException {
        OidcUser oidcUser = super.loadUser(userRequest);

        Collection<GrantedAuthority> authorities = new LinkedHashSet<>(oidcUser.getAuthorities());
        authorities.addAll(extractRealmRoles(userRequest.getAccessToken().getTokenValue()));

        String nameAttributeKey = userRequest.getClientRegistration()
                .getProviderDetails()
                .getUserInfoEndpoint()
                .getUserNameAttributeName();
        if (nameAttributeKey == null || nameAttributeKey.isBlank()) {
            nameAttributeKey = "preferred_username";
        }

        return new DefaultOidcUser(authorities, oidcUser.getIdToken(), oidcUser.getUserInfo(), nameAttributeKey);
    }

    @SuppressWarnings("unchecked")
    private Collection<GrantedAuthority> extractRealmRoles(String accessTokenValue) {
        try {
            JWTClaimsSet claims = SignedJWT.parse(accessTokenValue).getJWTClaimsSet();
            Object realmAccess = claims.getClaim("realm_access");
            if (realmAccess instanceof Map<?, ?> map && map.get("roles") instanceof List<?> roles) {
                return roles.stream()
                        .map(String::valueOf)
                        .map(SimpleGrantedAuthority::new)
                        .map(GrantedAuthority.class::cast)
                        .toList();
            }
        } catch (Exception e) {
            log.warn("Không đọc được realm_access.roles từ access token: {}", e.getMessage());
        }
        return List.of();
    }
}
