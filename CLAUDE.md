# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Detailed docs

`docs/` holds the full flow/context reference — read the relevant one before non-trivial work:
- `docs/architecture.md` — BFF layers, request lifecycle, design decisions.
- `docs/auth-flows.md` — login / register / logout / session / RBAC in detail.
- `docs/local-development.md` — setup, `.env`, run, test, common errors.
- `docs/conventions.md` — coding conventions to follow when generating code.
- `docs/keycloak-setup.md` — step-by-step Keycloak Admin Console setup.

## What this service is

A **Backend-for-Frontend (BFF) authentication service** for a SPA (default origin `http://localhost:5173`). It fronts a **Keycloak** identity provider and owns an extended **user profile** in its own MySQL DB. Keycloak is the source of truth for identity/credentials/roles; this service adds registration orchestration, profile storage, and session management for the browser.

- **Java 21**, **Spring Boot 4.1.0**, Maven (via wrapper). Base package `com.thangnd.authenticationservice`.
- Servlet MVC (`spring-boot-starter-webmvc`), not WebFlux.
- **Lombok** is wired as an annotation processor — use `@RequiredArgsConstructor`, `@Getter`, `@Builder`, `@Slf4j` etc. rather than hand-writing boilerplate.
- Comments and log messages in the codebase are written in Vietnamese; match that when editing existing files.

## Architecture

### BFF session model (the core design)
Login/logout are handled by Spring Security, **not** by hand-written controllers — see `config/SecurityConfig.java`:
- Browser logs in via **OAuth2 Authorization Code + PKCE** to Keycloak (`oauth2Login`). On success the user is redirected back to the SPA base URL.
- OAuth tokens stay **server-side**; the SPA holds only a `JSESSIONID` (HttpOnly) session cookie.
- **CSRF** uses the cookie strategy (`XSRF-TOKEN`, readable by JS) so the SPA can echo it back. `CsrfCookieFilter` forces the token to materialize each request. `POST /api/auth/register` is CSRF-exempt (public, no session).
- **CORS** allows exactly the SPA origin with credentials.
- Logout is **OIDC RP-Initiated** at `POST /api/auth/logout` — it ends the Keycloak session too.
- `/api/**` returns **401** (via `HttpStatusEntryPoint`) instead of redirecting to Keycloak, so the SPA can react to unauthenticated calls.

### Role mapping (why there's a custom OIDC user service)
`config/KeycloakOidcUserService.java` parses **realm roles out of the access token** (`realm_access.roles`), because Keycloak puts them there, not in the ID token. Roles are already stored as `ROLE_USER` / `ROLE_ADMIN` in Keycloak, so they map straight to Spring authorities and `@PreAuthorize("hasRole('ADMIN')")` / `hasRole('USER')` work. `@EnableMethodSecurity` is on in `SecurityConfig`.

### Registration flow (two systems, manual compensation)
`POST /api/auth/register` → `RegistrationService`:
1. `KeycloakUserService.createUser` creates the user via the **Keycloak Admin API** (client-credentials grant, bean built in `KeycloakAdminConfig`) and assigns the default realm role.
2. `ProfileService.createProfile` inserts the profile row in MySQL.
3. If step 2 throws, step 1 is **compensated** by deleting the Keycloak user (there is no distributed transaction — this is deliberate "v1" best-effort rollback).

### Profile domain
`entity/UserProfile` ↔ `user_profile` table, keyed by `keycloakUserId` (the OIDC `sub`, unique). `ProfileService` / `ProfileController` let a logged-in user read and update **their own** profile (`sub` comes from `@AuthenticationPrincipal OidcUser`). `AdminController` (`GET /api/admin/users`) is the RBAC demo — `ROLE_ADMIN` only.

### Cross-cutting
- **Errors**: throw `ApiException` (factory methods `notFound` / `conflict` / `badGateway`, each carrying an `HttpStatus`). `GlobalExceptionHandler` (`@RestControllerAdvice`) renders all errors — and bean-validation failures — as a uniform JSON body `{ timestamp, status, error, message, [fields] }`.
- **Schema is Flyway-managed**; JPA runs with `ddl-auto: validate` (Hibernate never creates/alters tables). Any entity change needs a matching migration under `src/main/resources/db/migration/` (`V<n>__desc.sql`).

## Local infrastructure

`docker-compose.yml` starts three containers (dev only):

```powershell
docker compose up -d      # keycloak + kc-db + app-db
```

- `keycloak` → `http://localhost:8081` (mapped from container 8080). Realm `capstone`.
- `app-db` (this service's profile MySQL) → **host port 3308** (3306/3307 avoided to dodge native/other-project MySQL).
- `kc-db` → Keycloak's own MySQL, internal only.

Keycloak realm/client setup (realm `capstone`, clients `auth-bff` and `auth-admin`, roles) is documented in `docs/keycloak-setup.md` — the app assumes those exist.

## Commands

Use the Maven wrapper (`mvnw.cmd` on Windows PowerShell, `./mvnw` on POSIX).

```powershell
.\mvnw.cmd clean package          # compile, run tests, build jar into target/
.\mvnw.cmd spring-boot:run        # run the app locally (port 8080)
.\mvnw.cmd test                   # run all tests
.\mvnw.cmd test -Dtest=ClassName            # single test class
.\mvnw.cmd test -Dtest=ClassName#methodName # single test method
java -jar target\AuthenticationService-0.0.1-SNAPSHOT.jar   # run the built jar
```

**Build requires JDK 21.** The machine defaults to JDK 17/1.8 — set `JAVA_HOME` to the jdk-21 install before building or `spring-boot:run` fails.

## Tests

Tests run **fully offline** — no MySQL, no Keycloak needed. `src/test/resources/application.yaml` overrides the datasource to **H2 in-memory (MySQL mode)**, disables Flyway (`ddl-auto: create-drop`), and declares Keycloak OIDC endpoints **explicitly** (not via `issuer-uri`) so startup does no OIDC discovery network call. `spring-security-test` is available for authenticated-request tests. Existing tests are service-layer unit tests (`ProfileServiceTest`, `RegistrationServiceTest`).

## Configuration

`src/main/resources/application.yaml` (YAML, not `.properties`). Every external value is an env-var override with a dev default:
- `APP_DB_URL` / `APP_DB_USERNAME` / `APP_DB_PASSWORD` — profile MySQL (default `jdbc:mysql://localhost:3308/authprofile`).
- `KEYCLOAK_ISSUER_URI`, `KEYCLOAK_BFF_CLIENT_ID` / `_SECRET` — OAuth2 login client.
- `KEYCLOAK_SERVER_URL`, `KEYCLOAK_REALM`, `KEYCLOAK_ADMIN_CLIENT_ID` / `_SECRET` — Admin API client under the custom `keycloak.admin.*` prefix (bound by `KeycloakAdminProperties`).
- `APP_SPA_BASE_URL` — SPA origin, used for CORS, login-success redirect, and post-logout redirect.

The committed client secrets are **dev-only defaults**; real secrets come from env vars.

## Spring Boot 4 note

SB4 splits autoconfiguration into separate modules. Flyway needs **`spring-boot-flyway`** (the autoconfig module) *plus* `flyway-mysql` (engine + MySQL support) — both are in `pom.xml`; dropping the autoconfig module silently stops migrations from running at startup.

## pom.xml note

The empty `<license>`, `<developers>`, and `<scm>` blocks are intentional overrides that suppress inheritance from the Spring Boot parent POM (see `HELP.md`) — don't delete them unless changing the parent.

## Not project code

`.agents/` holds the Superpowers skills bundle — ignore it when reasoning about the application.
