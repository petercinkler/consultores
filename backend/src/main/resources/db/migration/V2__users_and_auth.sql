-- Users and refresh tokens (phase 1).

CREATE TABLE app_user (
    id            bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    email         varchar(254) NOT NULL,
    password_hash varchar(100) NOT NULL,
    display_name  varchar(120) NOT NULL,
    role          varchar(20)  NOT NULL CHECK (role IN ('ADMIN', 'MANAGER', 'CONTRACTOR')),
    enabled       boolean      NOT NULL DEFAULT true,
    created_at    timestamptz  NOT NULL DEFAULT now(),
    updated_at    timestamptz  NOT NULL DEFAULT now()
);

-- Emails are stored lower-cased by the application; the index also guards against case variants.
CREATE UNIQUE INDEX app_user_email_uk ON app_user (lower(email));

-- Only a SHA-256 hash of each refresh token is stored. Tokens issued from one login share a
-- family_id: presenting an already-rotated token revokes the whole family (reuse detection).
CREATE TABLE refresh_token (
    id         bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id    bigint      NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    family_id  uuid        NOT NULL,
    token_hash varchar(64) NOT NULL UNIQUE,
    expires_at timestamptz NOT NULL,
    revoked_at timestamptz,
    created_at timestamptz NOT NULL DEFAULT now()
);

CREATE INDEX refresh_token_family_idx ON refresh_token (family_id);
CREATE INDEX refresh_token_user_idx ON refresh_token (user_id);
