# Hướng dẫn cấu hình Keycloak Admin Console (cho người mới bắt đầu)

Tài liệu này hướng dẫn **từng click** để cấu hình Keycloak cho `AuthenticationService`.
Giao diện Keycloak mặc định bằng **tiếng Anh**, nên bên dưới tôi ghi đúng nhãn tiếng Anh + giải thích.

> Trước khi bắt đầu: đảm bảo đã `docker compose up -d` và chờ tới khi log hiện
> `started in ...s. Listening on: http://0.0.0.0:8080` (khoảng 50 giây).

---

## 0. Khái niệm cần biết trong 1 phút

| Thuật ngữ | Nghĩa đơn giản |
|-----------|----------------|
| **Realm** | Một "vương quốc" chứa users, roles, clients riêng biệt. Ta tạo realm `capstone` cho dự án. `master` là realm quản trị, **không** dùng cho app. |
| **Client** | Một ứng dụng được phép nói chuyện với Keycloak. Backend BFF của bạn là 1 client (`auth-bff`). |
| **Client authentication = On** | Client dạng **confidential** (có secret) — dùng cho backend. Off = public (cho SPA thuần). |
| **Realm role** | Quyền/vai trò gán cho user, ví dụ `ROLE_USER`, `ROLE_ADMIN`. |
| **Service account** | "Tài khoản máy" của một client, để backend tự gọi Keycloak Admin API (dùng khi `/register`). |
| **Redirect URI** | URL Keycloak được phép chuyển hướng về sau khi đăng nhập. Phải khớp tuyệt đối. |

---

## 1. Đăng nhập Admin Console

1. Mở trình duyệt: **http://localhost:8081/**
   → Keycloak tự chuyển hướng tới trang đăng nhập admin (đây là hành vi đúng, không phải lỗi).
2. Đăng nhập: **Username `admin` / Password `admin`** (đặt trong `docker-compose.yml`).
3. Giao diện: **góc trên bên trái** có ô chọn realm (đang là **"Keycloak – master"**). **Thanh menu trái**
   chia 2 nhóm: **Manage** (Clients, Realm roles, Users…) và **Configure** (Realm settings, Authentication…).

---

## 2. Tạo Realm `capstone`

1. Bấm vào ô chọn realm ở **góc trên trái** (đang ghi *master*).
2. Bấm nút **Create realm**.
3. **Realm name**: gõ `capstone` (viết thường, đúng như trong `application.yaml`).
4. Bấm **Create**.
5. Sau khi tạo, ô chọn realm sẽ hiển thị **capstone** — từ giờ mọi thao tác làm **trong realm này**
   (kiểm tra lại góc trên trái luôn là `capstone`, đừng cấu hình nhầm vào `master`).

---

## 3. Tạo 2 Realm Roles

Làm 2 lần cho 2 role:

1. Menu trái → **Realm roles**.
2. Bấm **Create role**.
3. **Role name**: `ROLE_USER` → **Save**.
4. Quay lại **Realm roles** → **Create role** lần nữa → **Role name**: `ROLE_ADMIN` → **Save**.

> Vì sao đặt tiền tố `ROLE_`? Spring Security khi kiểm tra `hasRole('ADMIN')` sẽ tìm quyền tên
> `ROLE_ADMIN`. Đặt sẵn tên này trong Keycloak giúp map thẳng, không cần đổi tên.

---

## 4. Đặt `ROLE_USER` làm role mặc định (auto gán cho user mới)

1. Menu trái → **Realm settings**.
2. Chọn tab **User registration** (ở hàng tab phía trên).
3. Mục **Default roles** → bấm **Assign role**.
4. Trong hộp thoại, tick chọn **ROLE_USER** → bấm **Assign**.

Từ giờ mọi user mới (kể cả tạo qua `/api/auth/register`) tự động có `ROLE_USER`.

---

## 5. Tạo Client `auth-bff` (để đăng nhập – BFF)

1. Menu trái → **Clients** → bấm **Create client**.
2. **Bước General settings:**
   - **Client type**: `OpenID Connect` (mặc định).
   - **Client ID**: `auth-bff`  ← phải khớp `application.yaml`.
   - Bấm **Next**.
3. **Bước Capability config:**
   - **Client authentication**: bật **On**  ← biến nó thành confidential (có secret).
   - **Authorization**: để **Off**.
   - **Authentication flow**: giữ tick **Standard flow**; **bỏ tick** *Direct access grants*, *Implicit*, *Service accounts roles*.
   - Bấm **Next**.
4. **Bước Login settings:** điền chính xác:
   - **Valid redirect URIs**: `http://localhost:8080/login/oauth2/code/keycloak`
   - **Valid post logout redirect URIs**: `http://localhost:8080/*`
   - **Web origins**: `http://localhost:8080`
   - Bấm **Save**.
5. **Lấy secret:** vào tab **Credentials** (của client `auth-bff`) → copy **Client Secret**.
   → Đây là giá trị cho biến `KEYCLOAK_BFF_CLIENT_SECRET`.

---

## 6. Tạo Client `auth-admin` (để backend gọi Admin API khi `/register`)

1. Menu trái → **Clients** → **Create client**.
2. **General settings:** Client ID = `auth-admin` → **Next**.
3. **Capability config:**
   - **Client authentication**: **On**.
   - **Bỏ tick** *Standard flow* và *Direct access grants* (client này không dùng để user đăng nhập).
   - **Bật tick** **Service accounts roles**  ← quan trọng, cho phép "tài khoản máy".
   - Bấm **Next** → (Login settings để trống) → **Save**.
4. **Gán quyền quản lý user cho service account:**
   - Mở client `auth-admin` → tab **Service account roles**.
   - Bấm **Assign role**.
   - Ở hộp thoại, đổi bộ lọc từ *Filter by realm roles* sang **Filter by clients**.
   - Tìm và tick: **`manage-users`** và **`view-users`** (thuộc client `realm-management`).
   - Bấm **Assign**.
5. **Lấy secret:** tab **Credentials** của `auth-admin` → copy **Client Secret**.
   → Đây là giá trị cho biến `KEYCLOAK_ADMIN_CLIENT_SECRET`.

---

## 7. (Tuỳ chọn) Tạo 1 user quản trị để test RBAC

Bạn có thể đăng ký qua API, nhưng để test nhanh vai trò ADMIN thì tạo tay 1 user:

1. Menu trái → **Users** → **Create new user**.
2. **Username**: `adminuser`, **Email**: `admin@example.com`, **Email verified**: On → **Create**.
3. Tab **Credentials** → **Set password** → nhập password, tắt **Temporary** (Off) → **Save**.
4. Tab **Role mapping** → **Assign role** → chọn **Filter by realm roles** → tick **ROLE_ADMIN**
   (và **ROLE_USER** nếu muốn) → **Assign**.

---

## 8. Điền 2 secret vào ứng dụng và chạy

`application.yaml` đọc secret từ biến môi trường. Cách nhanh nhất khi chạy local (PowerShell):

```powershell
$env:JAVA_HOME = 'C:\Program Files\Java\jdk-21.0.10'
$env:KEYCLOAK_BFF_CLIENT_SECRET   = '<secret của auth-bff ở bước 5>'
$env:KEYCLOAK_ADMIN_CLIENT_SECRET = '<secret của auth-admin ở bước 6>'
.\mvnw.cmd spring-boot:run
```

> Các giá trị khác (issuer, client-id, realm…) đã có sẵn giá trị mặc định đúng trong `application.yaml`,
> chỉ 2 secret là bắt buộc phải điền.

---

## 9. Kiểm tra realm đã đúng

Chạy lệnh sau, kỳ vọng **HTTP 200**:

```powershell
curl.exe -s -o NUL -w "HTTP %{http_code}\n" http://localhost:8081/realms/capstone/.well-known/openid-configuration
```

Nếu 200 → realm `capstone` đã sẵn sàng. Sau đó test luồng:

1. `POST http://localhost:8080/api/auth/register` (JSON: username, email, password) → **201**.
2. Mở `http://localhost:8080/oauth2/authorization/keycloak` → hiện **trang login của Keycloak** →
   đăng nhập → được chuyển về SPA base-url.
3. `GET http://localhost:8080/api/auth/me` (cùng trình duyệt/cookie) → thấy username + `ROLE_USER`.

---

## Lỗi thường gặp

| Triệu chứng | Nguyên nhân & cách sửa |
|-------------|------------------------|
| `Invalid redirect_uri` khi login | Redirect URI ở bước 5 không khớp. Phải đúng `http://localhost:8080/login/oauth2/code/keycloak`. |
| App báo 401 khi gọi Admin API lúc `/register` | Chưa gán `manage-users` cho `auth-admin` (bước 6.4) hoặc sai `KEYCLOAK_ADMIN_CLIENT_SECRET`. |
| `hasRole('ADMIN')` luôn 403 | User chưa được gán `ROLE_ADMIN`, hoặc role đặt sai tên (phải là `ROLE_ADMIN`). |
| Cấu hình xong nhưng "không thấy đâu" | Kiểm tra góc trên trái đang ở realm **capstone**, không phải **master**. |
