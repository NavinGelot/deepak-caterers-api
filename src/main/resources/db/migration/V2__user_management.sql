-- User management: delete protection + soft delete.

-- "Protected" accounts cannot be deleted until someone removes the protection.
ALTER TABLE app_user ADD COLUMN delete_locked BOOLEAN NOT NULL DEFAULT FALSE;

-- Soft delete: the row stays (orders keep their "created by"), but the user can't log in
-- and no longer appears in lists.
ALTER TABLE app_user ADD COLUMN deleted_at TIMESTAMPTZ;

-- Username / mobile only need to be unique among users that are not deleted,
-- so a deleted user's username can be given to someone new.
DROP INDEX ux_app_user_username;
DROP INDEX ux_app_user_mobile;
CREATE UNIQUE INDEX ux_app_user_username ON app_user (username) WHERE deleted_at IS NULL;
CREATE UNIQUE INDEX ux_app_user_mobile   ON app_user (mobile)   WHERE mobile IS NOT NULL AND deleted_at IS NULL;

-- The first account (created at setup) starts protected so it can't be deleted by accident.
UPDATE app_user SET delete_locked = TRUE WHERE id = (SELECT min(id) FROM app_user);
