# Luồng xác thực (Auth Flows)

Toàn bộ cấu hình security ở `config/SecurityConfig.java`. Login/logout do Spring Security xử lý — **không** có controller viết tay cho 2 việc này.

## 1. Đăng nhập (OAuth2 Authorization Code + PKCE)

```
SPA                         BFF                          Keycloak
 │  GET /oauth2/authorization/keycloak                     │
 │ ──────────────────────────▶│                            │
 │      302 → Keycloak (code + PKCE challenge)             │
 │ ◀──────────────────────────│                            │
 │  mở trang login Keycloak, nhập user/pass                │
 │ ───────────────────────────────────────────────────────▶│
 │      302 → /login/oauth2/code/keycloak?code=...        │
 │ ◀───────────────────────────────────────────────────────│
 │  callback kèm code         │                            │
 │ ──────────────────────────▶│  đổi code lấy token        │
 │                            │ ──────────────────────────▶│
 │                            │  access_token + id_token   │
 │                            │ ◀──────────────────────────│
 │                            │ parse realm_access.roles   │
 │   Set-Cookie JSESSIONID + 302 → SPA base-url           │
 │ ◀──────────────────────────│                            │
```

- Token được lưu **server-side**; browser chỉ nhận `JSESSIONID`.
- Sau login thành công, `SimpleUrlAuthenticationSuccessHandler` redirect về `APP_SPA_BASE_URL`.
- `KeycloakOidcUserService.loadUser` parse access token, trích `realm_access.roles`, gắn vào authorities → `hasRole(...)` hoạt động.

## 2. Đăng ký (`POST /api/auth/register`)

Ghi vào **2 hệ thống** (Keycloak + MySQL), không có distributed transaction → **bù trừ thủ công**. Xem `RegistrationService`.

```
Client → BFF: POST /api/auth/register {username,email,password,fullName?,phone?}
  │
  ├─ 1. KeycloakUserService.createUser  → tạo user Keycloak + gán ROLE_USER
  │        └─ lỗi 409 (trùng user/email) → ApiException.conflict → 409
  │        └─ lỗi khác                    → ApiException.badGateway → 502
  │
  ├─ 2. ProfileService.createProfile     → INSERT user_profile (MySQL)
  │        └─ nếu lỗi:
  │             KeycloakUserService.deleteUser(keycloakUserId)  ← BÙ TRỪ (xoá user vừa tạo)
  │             ném lại lỗi
  │
  └─ thành công → 201 {userId}
```

- Endpoint này **công khai** (permitAll) và **miễn CSRF** (không dựa vào phiên).
- Bean `Keycloak` admin client dùng grant **client-credentials**, dựng ở `KeycloakAdminConfig`, cấu hình qua prefix `keycloak.admin.*`.
- `sub` trả về từ Keycloak trở thành `keycloakUserId` của profile.

## 3. Đăng xuất (`POST /api/auth/logout` — OIDC RP-Initiated)

```
SPA → BFF: POST /api/auth/logout (kèm CSRF token)
  │
  ├─ huỷ phiên local (JSESSIONID)
  ├─ 302 → Keycloak end-session endpoint      (OidcClientInitiatedLogoutSuccessHandler)
  │        └─ Keycloak kết thúc phiên của nó
  └─ 302 → SPA base-url (post-logout redirect)
```

Không chỉ xoá phiên local mà còn **kết thúc phiên Keycloak** → lần sau phải đăng nhập lại thật sự.

## 4. Phiên & CSRF & CORS

| Cơ chế | Cấu hình | Ghi chú cho client |
|--------|----------|--------------------|
| Phiên | Cookie `JSESSIONID` (HttpOnly) | SPA không đọc được — đúng ý đồ |
| CSRF | Cookie `XSRF-TOKEN` (JS đọc được) + `CsrfCookieFilter` | SPA đọc cookie, gửi lại qua header `X-XSRF-TOKEN` ở mọi request thay đổi dữ liệu |
| CORS | Chỉ origin `APP_SPA_BASE_URL`, `allowCredentials=true` | Fetch phải `credentials: 'include'` |
| Chưa auth gọi `/api/**` | Trả **401** (không redirect) | SPA bắt 401 → tự điều hướng sang `/oauth2/authorization/keycloak` |

## 5. Phân quyền (RBAC)

- `@EnableMethodSecurity` bật ở `SecurityConfig`.
- Realm roles Keycloak (`ROLE_USER`, `ROLE_ADMIN`) → Spring authorities.
- Ví dụ: `AdminController#listUsers` gắn `@PreAuthorize("hasRole('ADMIN')")` → chỉ `ROLE_ADMIN` gọi được `GET /api/admin/users`.

## Ma trận truy cập

| Pattern | Yêu cầu |
|---------|---------|
| `POST /api/auth/register`, `/actuator/health/**` | Công khai |
| `/api/**` | Đã đăng nhập |
| `GET /api/admin/users` | `ROLE_ADMIN` |
| còn lại | permitAll |
