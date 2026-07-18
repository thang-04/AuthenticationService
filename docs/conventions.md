# Quy ước code

Đọc trước khi viết hoặc nhờ AI sinh code mới, để giữ codebase nhất quán.

## Ngôn ngữ & phong cách

- **Comment và log viết bằng tiếng Việt.** Sửa file có sẵn thì theo đúng phong cách file đó.
- Base package: `com.thangnd.authenticationservice`.
- **Lombok** đã bật annotation processor — dùng `@RequiredArgsConstructor`, `@Getter`, `@Builder`, `@Slf4j`… thay vì viết tay boilerplate. Constructor injection qua `@RequiredArgsConstructor` (field `private final`).

## Phân tầng — trách nhiệm rõ ràng

| Tầng | Được làm | Không được làm |
|------|----------|----------------|
| `controller` | Nhận/trả DTO, lấy `@AuthenticationPrincipal`, validate `@Valid` | Chứa nghiệp vụ, gọi repository trực tiếp (trừ demo đơn giản) |
| `service` | Nghiệp vụ, transaction, gọi Keycloak/repository | Biết về HTTP request/response |
| `repository` | Truy vấn dữ liệu (Spring Data JPA) | Nghiệp vụ |
| `dto` | `record` bất biến, ràng buộc `jakarta.validation` | Logic |

## DTO

- Dùng **`record`** cho request/response (xem `RegisterRequest`, `ProfileResponse`).
- Ràng buộc bằng annotation validation: `@NotBlank`, `@Email`, `@Size`… đặt ngay trên field record.
- Response có factory `from(entity)` để map từ entity (xem `ProfileResponse.from`).

## Xử lý lỗi

- **Ném `ApiException`** với factory sẵn có: `ApiException.notFound(...)`, `.conflict(...)`, `.badGateway(...)` — mỗi cái mang sẵn `HttpStatus`.
- **Không** tự `return ResponseEntity.status(...)` cho case lỗi trong service — để `GlobalExceptionHandler` chuẩn hoá.
- Mọi lỗi ra JSON dạng `{ timestamp, status, error, message, [fields] }`. `fields` chỉ có khi lỗi bean-validation.

## Cơ sở dữ liệu & migration

- Schema quản bằng **Flyway**; JPA chạy `ddl-auto: validate` → Hibernate **không** tự tạo/sửa bảng.
- Đổi entity (thêm cột, bảng…) → **bắt buộc** thêm file migration mới: `src/main/resources/db/migration/V<n>__mo_ta.sql` (tăng số `<n>`).
- Khoá liên kết với Keycloak luôn là `keycloak_user_id` (= OIDC `sub`), UNIQUE.

## Bảo mật

- Endpoint mới mặc định rơi vào `/api/**` → **yêu cầu đăng nhập**. Muốn công khai phải khai báo `permitAll` trong `SecurityConfig`.
- Lấy danh tính qua `@AuthenticationPrincipal OidcUser user`; `user.getSubject()` là `keycloakUserId`.
- Endpoint theo role: dùng `@PreAuthorize("hasRole('ADMIN')")` (đã bật `@EnableMethodSecurity`).
- Endpoint công khai + không dựa vào phiên (như `/register`) cần cân nhắc **miễn CSRF** trong `SecurityConfig`.

## Cấu hình

- Giá trị cấu hình đọc từ env var qua `${VAR}` trong `application.yaml` (**không** hardcode default).
- Local: điền vào `.env` (xem `.env.example`). Thêm biến mới → cập nhật cả `.env.example` và `.env`.
- **Không commit secret.** `.env` đã `.gitignore`.

## Test

- Test chạy offline trên H2 (xem [local-development.md](local-development.md)).
- Test hiện có là unit test tầng service (`ProfileServiceTest`, `RegistrationServiceTest`) — theo mẫu đó khi thêm.
- Có sẵn `spring-security-test` cho test endpoint cần đăng nhập.
