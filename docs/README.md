# Tài liệu AuthenticationService

Bộ tài liệu này giúp thành viên mới (và Claude Code / AI agent) nắm nhanh **flow và context** của dự án trước khi sửa code.

## Đọc theo thứ tự

| Tài liệu | Nội dung | Khi nào đọc |
|----------|----------|-------------|
| [architecture.md](architecture.md) | Kiến trúc BFF, các tầng, vòng đời request, quyết định thiết kế | Trước tiên — hiểu bức tranh tổng |
| [auth-flows.md](auth-flows.md) | Chi tiết luồng đăng nhập / đăng ký / đăng xuất / phiên & role | Khi động vào auth, security, Keycloak |
| [local-development.md](local-development.md) | Dựng môi trường, `.env`, chạy, test, lỗi thường gặp | Khi setup máy để chạy dự án |
| [keycloak-setup.md](keycloak-setup.md) | Cấu hình Keycloak Admin Console từng bước | Lần đầu dựng Keycloak |
| [conventions.md](conventions.md) | Quy ước code: cấu trúc, error, migration, Lombok, DTO | Trước khi viết/sinh code mới |

## Context nhanh

- **Là gì:** dịch vụ xác thực **BFF** đứng trước **Keycloak**, quản lý phiên cho SPA + lưu profile mở rộng trong MySQL.
- **Không tự quản mật khẩu/token:** Keycloak là nguồn sự thật cho danh tính & roles. Service giữ token server-side, SPA chỉ có cookie `JSESSIONID`.
- **Stack:** Java 21 · Spring Boot 4.1.0 · Spring Security (OAuth2 Client) · Spring Data JPA · Flyway · MySQL · Keycloak 26.

> Tổng quan ngắn dành cho AI agent nằm ở `CLAUDE.md` / `AGENTS.md` (thư mục gốc). Bộ `docs/` này là bản chi tiết hơn.
