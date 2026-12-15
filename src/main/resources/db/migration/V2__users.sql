CREATE TABLE app_user (
    id            BIGSERIAL PRIMARY KEY,
    email         VARCHAR(255) NOT NULL UNIQUE,
    password_hash VARCHAR(100) NOT NULL,
    created_at    TIMESTAMP WITH TIME ZONE NOT NULL
);

-- Nullable so rows created before auth existed survive; they belong to no user and are not returned by the API.
ALTER TABLE job_application ADD COLUMN user_id BIGINT REFERENCES app_user (id) ON DELETE CASCADE;
CREATE INDEX idx_job_application_user ON job_application (user_id);
