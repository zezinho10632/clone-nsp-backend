-- Contexto identity: usuários, catálogo de permissões, vínculo papel -> permissão
-- e refresh tokens.

CREATE TABLE users (
    id                uuid         PRIMARY KEY,
    name              varchar(120) NOT NULL,
    -- D2: o e-mail é guardado sempre normalizado (minúsculas).
    email             varchar(320) NOT NULL,
    password_hash     varchar(100) NOT NULL,
    role              varchar(20)  NOT NULL,
    active            boolean      NOT NULL DEFAULT true,
    profile_image_url varchar(2048),
    created_by        uuid,
    created_at        timestamptz  NOT NULL,
    updated_at        timestamptz  NOT NULL,
    CONSTRAINT uq_users_email UNIQUE (email),
    CONSTRAINT ck_users_email_normalized CHECK (email = lower(email)),
    CONSTRAINT ck_users_role CHECK (role IN ('ADMIN', 'MANAGER'))
);

CREATE TABLE permissions (
    id          uuid         PRIMARY KEY,
    name        varchar(100) NOT NULL,
    description varchar(255) NOT NULL,
    active      boolean      NOT NULL DEFAULT true,
    -- Ordem de listagem do catálogo (a do sistema analisado).
    sort_order  integer      NOT NULL,
    CONSTRAINT uq_permissions_name UNIQUE (name)
);

CREATE TABLE role_permissions (
    role          varchar(20) NOT NULL,
    permission_id uuid        NOT NULL REFERENCES permissions (id) ON DELETE CASCADE,
    PRIMARY KEY (role, permission_id),
    CONSTRAINT ck_role_permissions_role CHECK (role IN ('ADMIN', 'MANAGER'))
);

CREATE TABLE refresh_tokens (
    jti        uuid        PRIMARY KEY,
    user_id    uuid        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    expires_at timestamptz NOT NULL,
    revoked    boolean     NOT NULL DEFAULT false,
    created_at timestamptz NOT NULL
);

CREATE INDEX ix_refresh_tokens_user ON refresh_tokens (user_id);
