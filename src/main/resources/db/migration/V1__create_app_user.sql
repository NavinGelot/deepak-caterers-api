-- Login accounts. No roles: every user can use both Menu Builder and Admin.
CREATE TABLE app_user (
    id            BIGSERIAL PRIMARY KEY,
    username      VARCHAR(60)  NOT NULL,
    mobile        VARCHAR(15),
    display_name  VARCHAR(100) NOT NULL,
    password_hash VARCHAR(100) NOT NULL,
    active        BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at    TIMESTAMPTZ  NOT NULL DEFAULT now()
);

-- Usernames are stored lower-case; mobile is optional but unique when present.
CREATE UNIQUE INDEX ux_app_user_username ON app_user (username);
CREATE UNIQUE INDEX ux_app_user_mobile   ON app_user (mobile) WHERE mobile IS NOT NULL;
