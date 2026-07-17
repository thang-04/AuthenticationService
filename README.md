# AuthenticationService

Dịch vụ xác thực theo mô hình **BFF (Backend-for-Frontend)** cho SPA. Service đứng trước **Keycloak** (Identity Provider), quản lý phiên đăng nhập cho trình duyệt và lưu **user profile mở rộng** trong MySQL riêng.

- Keycloak là nguồn sự thật cho **danh tính, mật khẩu, roles**.
- Service này bổ sung: **điều phối đăng ký**, **lưu profile**, **quản lý phiên bằng session cookie** (token không lộ ra JavaScript).

**Stack:** Java 21 · Spring Boot 4.1.0 · Spring Security (OAuth2 Client) · Spring Data JPA · Flyway · MySQL · Keycloak 26.

---

## Kiến trúc tổng thể

```
┌─────────────────────────────────────────────────────────────┐
│                       SPA (Frontend)                        │
│                    http://localhost:5173                    │
└──────────────────────────┬──────────────────────────────────┘
                           │  session cookie (JSESSIONID, HttpOnly)
                           │  + XSRF-TOKEN
                           ▼
┌─────────────────────────────────────────────────────────────┐
│              AuthenticationService (BFF)  :8080             │
│  ┌───────────────────────────────────────────────────────┐  │
│  │ Security  - OAuth2 Login (Auth Code + PKCE), CSRF,     │  │
│  │             CORS, RP-Initiated Logout, RBAC            │  │
│  ├───────────────────────────────────────────────────────┤  │
│  │ Controller - AuthController / ProfileController /      │  │
│  │              AdminController                           │  │
│  ├───────────────────────────────────────────────────────┤  │
│  │ Service   - RegistrationService / ProfileService /     │  │
│  │             KeycloakUserService                        │  │
│  ├───────────────────────────────────────────────────────┤  │
│  │ Data      - JPA repository + Flyway migration          │  │
│  └───────────────────────────────────────────────────────┘  │
└──────────┬──────────────────────────────────┬───────────────┘
           │ OAuth2 login + Admin API          │ JPA
           ▼                                   ▼
   ┌──────────────────┐               ┌──────────────────┐
   │     Keycloak     │               │  MySQL (app-db)  │
   │  realm: capstone │               │   authprofile    │
   │      :8081       │               │      :3308       │
   └──────────────────┘               └──────────────────┘
```

Nguyên tắc cốt lõi: **OAuth token luôn ở phía server**. SPA chỉ giữ session cookie `JSESSIONID` (HttpOnly) — JavaScript không bao giờ chạm access/refresh token.

---

## Cấu trúc dự án

```
AuthenticationService/
├── pom.xml                # Maven, Spring Boot 4, Java 21
├── docker-compose.yml     # keycloak + kc-db + app-db (dev)
├── docs/                  # Tài liệu (hướng dẫn cấu hình Keycloak)
└── src/
    ├── main/java/.../authenticationservice/
    │   ├── config/        # Bảo mật (BFF) & tích hợp Keycloak
    │   ├── controller/    # REST endpoints (auth, profile, admin)
    │   ├── service/       # Nghiệp vụ (đăng ký, profile, Keycloak Admin)
    │   ├── repository/    # Spring Data JPA
    │   ├── entity/        # UserProfile
    │   ├── dto/           # Request/Response records
    │   └── exception/     # Xử lý lỗi tập trung
    ├── main/resources/    # application.yaml + Flyway migration
    └── test/              # Unit test chạy offline (H2 in-memory)
```

---

## Mô hình bảo mật (BFF)

Toàn bộ cấu hình ở `config/SecurityConfig.java`. Các quyết định thiết kế chính:

| Khía cạnh | Cách làm | Lý do |
|-----------|----------|-------|
| Đăng nhập | `oauth2Login` — OAuth2 **Authorization Code + PKCE** tới Keycloak | Chuẩn cho web app; không lộ token cho browser |
| Lưu token | Server-side (trong phiên) | Browser chỉ nhận cookie `JSESSIONID` HttpOnly |
| CSRF | Cookie `XSRF-TOKEN` + `CsrfCookieFilter` | SPA đọc cookie, gửi lại qua header `X-XSRF-TOKEN` |
| CORS | Chỉ origin của SPA (`APP_SPA_BASE_URL`), kèm credentials | Cho phép gọi cross-origin mang cookie |
| `/api/**` khi chưa auth | Trả **401** (`HttpStatusEntryPoint`), không redirect | SPA tự xử lý, không nhảy sang trang login Keycloak |
| Đăng xuất | **OIDC RP-Initiated Logout** tại `/api/auth/logout` | Kết thúc cả phiên Keycloak |
| Phân quyền | `@EnableMethodSecurity` + `@PreAuthorize` | RBAC ở mức method |

**Mapping role:** Keycloak đặt realm roles trong **access token** (`realm_access.roles`), không phải ID token. `KeycloakOidcUserService` parse access token, thêm vào authorities. Roles đặt sẵn dạng `ROLE_USER` / `ROLE_ADMIN` nên `hasRole('ADMIN')` chạy trực tiếp.

**Ma trận truy cập:**

| Pattern | Yêu cầu |
|---------|---------|
| `POST /api/auth/register`, `/actuator/health/**` | Công khai |
| `/api/**` | Đã đăng nhập |
| `GET /api/admin/users` | `ROLE_ADMIN` |

---

## Luồng chính (tóm tắt)

- **Đăng nhập:** SPA gọi `/oauth2/authorization/keycloak` → redirect Keycloak (Auth Code + PKCE) → callback đổi code lấy token server-side → set `JSESSIONID` → redirect về SPA.
- **Đăng ký (`POST /api/auth/register`):** tạo user qua Keycloak Admin API + gán `ROLE_USER`, rồi insert `user_profile` vào MySQL. Không có distributed transaction — nếu insert lỗi thì **xoá bù** user Keycloak vừa tạo (best-effort).
- **Đăng xuất (`POST /api/auth/logout`):** huỷ phiên local + RP-Initiated logout kết thúc phiên Keycloak → redirect SPA.

---

## API

| Method | Endpoint | Auth | Body / Trả về |
|--------|----------|------|---------------|
| POST | `/api/auth/register` | Công khai | `{username, email, password, fullName?, phone?}` → `201 {userId}` |
| GET | `/api/auth/me` | Đăng nhập | `{userId, username, email, roles[]}` |
| GET | `/oauth2/authorization/keycloak` | — | Khởi động login (Spring Security) |
| POST | `/api/auth/logout` | Đăng nhập | RP-Initiated logout |
| GET | `/api/profile/me` | Đăng nhập | `ProfileResponse` |
| PUT | `/api/profile/me` | Đăng nhập | `{fullName?, phone?, avatarUrl?}` → `ProfileResponse` |
| GET | `/api/admin/users` | `ROLE_ADMIN` | `ProfileResponse[]` |

**Validation `RegisterRequest`:** `username` 3–50, `email` hợp lệ, `password` 8–100, `fullName` ≤255, `phone` ≤30.

**Lỗi** chuẩn hoá bởi `GlobalExceptionHandler`:
```json
{ "timestamp": "...", "status": 409, "error": "Conflict", "message": "...", "fields": { } }
```
`fields` chỉ có khi lỗi bean-validation.

---

## Dữ liệu

`entity/UserProfile` ↔ bảng `user_profile`, khoá liên kết `keycloakUserId` (OIDC `sub`, UNIQUE). Schema do **Flyway** quản; JPA chạy `ddl-auto: validate` (Hibernate không tự tạo/sửa bảng). Đổi entity → thêm migration `V<n>__mô_tả.sql`.

---

## Chạy local

**1. Hạ tầng (Docker):**
```powershell
docker compose up -d      # keycloak (8081) + kc-db + app-db (3308)
```

**2. Cấu hình Keycloak:** theo `docs/keycloak-setup.md` — tạo realm `capstone`, roles `ROLE_USER`/`ROLE_ADMIN`, client `auth-bff` (login) và `auth-admin` (Admin API), lấy 2 client secret.

**3. Chạy app (cần JDK 21):**
```powershell
$env:JAVA_HOME = 'C:\Program Files\Java\jdk-21.0.10'
$env:KEYCLOAK_BFF_CLIENT_SECRET   = '<secret auth-bff>'
$env:KEYCLOAK_ADMIN_CLIENT_SECRET = '<secret auth-admin>'
.\mvnw.cmd spring-boot:run
```
> Máy mặc định JDK 17/1.8 — bắt buộc set `JAVA_HOME` sang JDK 21, nếu không build lỗi.

**4. Test nhanh:** `register` → `201`; mở `/oauth2/authorization/keycloak` login → về SPA; `GET /api/auth/me` thấy username + `ROLE_USER`.

---

## Cấu hình (env vars)

`src/main/resources/application.yaml` — mọi giá trị có default dev, override bằng env var:

| Biến | Ý nghĩa | Default |
|------|---------|---------|
| `APP_DB_URL` / `_USERNAME` / `_PASSWORD` | Profile MySQL | `jdbc:mysql://localhost:3308/authprofile` |
| `KEYCLOAK_ISSUER_URI` | Issuer OIDC login | `http://localhost:8081/realms/capstone` |
| `KEYCLOAK_BFF_CLIENT_ID` / `_SECRET` | Client đăng nhập | `auth-bff` |
| `KEYCLOAK_SERVER_URL` / `KEYCLOAK_REALM` | Admin API | `http://localhost:8081` / `capstone` |
| `KEYCLOAK_ADMIN_CLIENT_ID` / `_SECRET` | Client Admin API | `auth-admin` |
| `APP_SPA_BASE_URL` | Origin SPA (CORS + redirect) | `http://localhost:5173` |

> Secret trong `application.yaml` chỉ là **default dev** — production truyền qua env var.

---

## Test

```powershell
.\mvnw.cmd test
```
Chạy **offline hoàn toàn** — không cần MySQL/Keycloak. `src/test/resources/application.yaml` dùng **H2 in-memory (MODE=MySQL)**, tắt Flyway (`ddl-auto: create-drop`), khai báo endpoint OIDC tường minh để tránh gọi mạng discovery lúc khởi động. Có sẵn `spring-security-test`.
