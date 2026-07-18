# Chạy dự án ở máy local

## Yêu cầu

- **JDK 21** (bắt buộc). Máy thường mặc định JDK 17/1.8 → phải set `JAVA_HOME` sang JDK 21.
- **Docker** (chạy Keycloak + MySQL).
- Maven wrapper có sẵn (`mvnw.cmd` / `mvnw`), không cần cài Maven.

## Bước 1 — Hạ tầng (Docker)

```powershell
docker compose up -d
```

Dựng 3 container (dev only):

| Container | Cổng host | Vai trò |
|-----------|-----------|---------|
| `keycloak` | `8081` (→ 8080 trong container) | Identity Provider, realm `capstone` |
| `app-db` | `3308` (→ 3306) | MySQL profile của service (`authprofile`). Dùng 3308 để tránh đụng 3306 native / 3307 project khác |
| `kc-db` | nội bộ | MySQL riêng của Keycloak |

Chờ log Keycloak `Listening on: http://0.0.0.0:8080` (~50 giây) rồi mới cấu hình.

## Bước 2 — Cấu hình Keycloak

Làm theo [keycloak-setup.md](keycloak-setup.md) (từng click): tạo realm `capstone`, roles `ROLE_USER`/`ROLE_ADMIN`, đặt `ROLE_USER` mặc định, tạo client `auth-bff` (login) và `auth-admin` (Admin API), lấy 2 client secret.

## Bước 3 — File `.env`

```powershell
Copy-Item .env.example .env
```

Mở `.env`, điền 2 secret vừa lấy:
- `KEYCLOAK_BFF_CLIENT_SECRET` — secret của client `auth-bff`.
- `KEYCLOAK_ADMIN_CLIENT_SECRET` — secret của client `auth-admin`.

> `application.yaml` **không còn giá trị default** — mọi biến đọc từ `.env` (qua `spring.config.import`) hoặc từ env var thật của OS. Thiếu biến → app không khởi động. `.env` đã được `.gitignore`.

## Bước 4 — Chạy app

```powershell
$env:JAVA_HOME = 'C:\Program Files\Java\jdk-21.0.10'   # đổi theo đường dẫn JDK 21 của bạn
.\mvnw.cmd spring-boot:run
```

App chạy ở `http://localhost:8080`. `devtools` bật nên hot-reload khi đổi classpath.

## Bước 5 — Kiểm tra nhanh

1. Realm sẵn sàng (kỳ vọng HTTP 200):
   ```powershell
   curl.exe -s -o NUL -w "HTTP %{http_code}\n" http://localhost:8081/realms/capstone/.well-known/openid-configuration
   ```
2. `POST http://localhost:8080/api/auth/register` (JSON username/email/password) → `201`.
3. Mở `http://localhost:8080/oauth2/authorization/keycloak` → login → redirect về SPA base-url.
4. `GET http://localhost:8080/api/auth/me` (cùng cookie) → thấy username + `ROLE_USER`.

## Lệnh Maven hay dùng

```powershell
.\mvnw.cmd clean package                       # build + test → jar trong target/
.\mvnw.cmd test                                # chạy toàn bộ test
.\mvnw.cmd test -Dtest=ClassName               # 1 test class
.\mvnw.cmd test -Dtest=ClassName#methodName    # 1 test method
java -jar target\AuthenticationService-0.0.1-SNAPSHOT.jar
```

## Test chạy offline

`.\mvnw.cmd test` **không cần** MySQL hay Keycloak. `src/test/resources/application.yaml` dùng **H2 in-memory (MODE=MySQL)**, tắt Flyway (`ddl-auto: create-drop`), khai báo endpoint OIDC tường minh để tránh gọi mạng discovery lúc khởi động. Không đọc `.env`.

## Lỗi thường gặp

| Triệu chứng | Nguyên nhân & cách sửa |
|-------------|------------------------|
| Build lỗi version / `invalid target release: 21` | `JAVA_HOME` chưa trỏ JDK 21 |
| App không start, `Could not resolve placeholder 'KEYCLOAK_...'` | Thiếu `.env` hoặc thiếu biến trong đó |
| `Invalid redirect_uri` khi login | Redirect URI trong client `auth-bff` phải đúng `http://localhost:8080/login/oauth2/code/keycloak` |
| `/register` báo 401 khi gọi Admin API | Chưa gán `manage-users` cho service account `auth-admin`, hoặc sai `KEYCLOAK_ADMIN_CLIENT_SECRET` |
| `hasRole('ADMIN')` luôn 403 | User chưa có `ROLE_ADMIN`, hoặc role sai tên (phải là `ROLE_ADMIN`) |
| Cấu hình Keycloak "không thấy đâu" | Đang ở realm `master` thay vì `capstone` (kiểm tra góc trên trái Admin Console) |
| Kết nối MySQL fail | `app-db` chưa healthy, hoặc `APP_DB_URL` không trỏ cổng `3308` |
