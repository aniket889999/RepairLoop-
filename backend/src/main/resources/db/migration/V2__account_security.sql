-- Account security: token revocation, brute-force lockout, password reset, cluster-safe job locks.

ALTER TABLE users ADD COLUMN token_version INT NOT NULL DEFAULT 0;
ALTER TABLE users ADD COLUMN failed_login_attempts INT NOT NULL DEFAULT 0;
ALTER TABLE users ADD COLUMN locked_until DATETIME(6) NULL;

CREATE TABLE password_reset_tokens (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id     BIGINT      NOT NULL,
    token_hash  VARCHAR(64) NOT NULL,
    expires_at  DATETIME(6) NOT NULL,
    used_at     DATETIME(6) NULL,
    created_at  DATETIME(6) NOT NULL,
    updated_at  DATETIME(6) NOT NULL,
    CONSTRAINT uk_password_reset_token UNIQUE (token_hash),
    CONSTRAINT fk_password_reset_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
);
CREATE INDEX idx_password_reset_user ON password_reset_tokens (user_id);

-- One row per scheduled job; a node runs the job only while it holds the row's lease.
CREATE TABLE job_locks (
    name          VARCHAR(64)  NOT NULL PRIMARY KEY,
    locked_until  DATETIME(6)  NOT NULL,
    locked_at     DATETIME(6)  NOT NULL,
    locked_by     VARCHAR(255) NOT NULL
);
