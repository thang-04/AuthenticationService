CREATE TABLE user_profile (
    id               CHAR(36)     NOT NULL,
    keycloak_user_id VARCHAR(36)  NOT NULL,
    email            VARCHAR(255) NOT NULL,
    full_name        VARCHAR(255),
    phone            VARCHAR(30),
    avatar_url       VARCHAR(512),
    status           VARCHAR(30)  NOT NULL DEFAULT 'ACTIVE',
    created_at       DATETIME(6)  NOT NULL,
    updated_at       DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uq_user_profile_keycloak_user_id UNIQUE (keycloak_user_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;
