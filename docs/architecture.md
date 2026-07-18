# Kiến trúc

## Mô hình BFF (Backend-for-Frontend)

Service này là **BFF** cho một SPA: nó không phải REST API "thuần token" mà đứng giữa trình duyệt và Keycloak, chịu trách nhiệm giữ token và quản lý phiên thay cho SPA.

```
┌──────────────┐   session cookie    ┌──────────────────────────┐   OAuth2 / Admin API   ┌─────────────┐
│  SPA (browser)│ ──────────────────▶ │  AuthenticationService   │ ─────────────────────▶ │   Keycloak  │
│    :5173     │   (JSESSIONID)       │        (BFF) :8080       │                        │  realm      │
└──────────────┘ ◀────────────────── └────────────┬─────────────┘                        │  capstone   │
                   JSON + XSRF-TOKEN               │ JPA                                   │   :8081     │
                                                   ▼                                       └─────────────┘
                                          ┌──────────────────┐
                                          │  MySQL (app-db)  │
                                          │  authprofile     │
                                          │     :3308        │
                                          └──────────────────┘
```

### Vì sao BFF thay vì SPA giữ token?
- **Token không lộ ra JavaScript** → chống XSS đánh cắp access/refresh token.
- SPA chỉ cầm cookie `JSESSIONID` (HttpOnly) → JS không đọc được.
- Đổi lại phải xử lý **CSRF** (vì dùng cookie) và **CORS** (SPA khác origin).

## Phân tầng (bên trong service)

| Tầng | Package | Vai trò |
|------|---------|---------|
| Security | `config` | Cấu hình Spring Security (login, logout, CSRF, CORS, RBAC), tích hợp Keycloak |
| Controller | `controller` | REST endpoints, chỉ nhận/trả DTO, không chứa nghiệp vụ |
| Service | `service` | Nghiệp vụ: điều phối đăng ký, CRUD profile, gọi Keycloak Admin API |
| Data | `repository`, `entity` | Spring Data JPA + entity, schema quản bằng Flyway |
| Hợp đồng | `dto` | `record` request/response — biên giới với client |
| Lỗi | `exception` | `ApiException` + `GlobalExceptionHandler` chuẩn hoá JSON lỗi |

## Vòng đời một request `/api/**` đã đăng nhập

1. Browser gửi request kèm cookie `JSESSIONID` (+ header `X-XSRF-TOKEN` nếu là POST/PUT/DELETE).
2. Spring Security khôi phục phiên → dựng `OidcUser` (đã gắn authorities `ROLE_*`).
3. Filter CSRF kiểm tra token (trừ các endpoint được miễn).
4. Controller lấy danh tính qua `@AuthenticationPrincipal OidcUser` — `user.getSubject()` chính là `keycloakUserId`.
5. Service xử lý nghiệp vụ, đọc/ghi MySQL qua repository.
6. Lỗi (nếu có) ném `ApiException` → `GlobalExceptionHandler` trả JSON chuẩn.

## Hai nguồn dữ liệu, một danh tính

- **Keycloak** giữ: username, password, email, realm roles. `sub` (subject) là ID định danh.
- **MySQL `user_profile`** giữ: thông tin mở rộng (fullName, phone, avatarUrl, status), liên kết Keycloak qua cột `keycloak_user_id` = `sub` (UNIQUE).
- Không có foreign key vật lý giữa 2 hệ thống → đồng bộ bằng nghiệp vụ (xem [auth-flows.md](auth-flows.md), phần đăng ký & bù trừ).

## Quyết định thiết kế đáng nhớ

| Quyết định | Lý do |
|------------|-------|
| Parse realm roles từ **access token** (không phải ID token) | Keycloak đặt `realm_access.roles` trong access token. Xem `KeycloakOidcUserService`. |
| Role đặt sẵn dạng `ROLE_USER` / `ROLE_ADMIN` trong Keycloak | Map thẳng thành Spring authority, `hasRole('ADMIN')` chạy không cần đổi tên |
| `/api/**` trả **401** thay vì redirect Keycloak | Để SPA (client JS) tự xử, không bị nhảy trang giữa lúc gọi API |
| Đăng ký dùng **bù trừ thủ công** (xoá user Keycloak nếu tạo profile lỗi) | Không có distributed transaction giữa Keycloak và MySQL |
| Schema quản bằng **Flyway**, JPA `ddl-auto: validate` | Hibernate không tự đổi schema; mọi thay đổi bảng phải qua migration |
