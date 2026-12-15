CREATE TABLE job_application (
    id          BIGSERIAL PRIMARY KEY,
    company     VARCHAR(255)  NOT NULL,
    title       VARCHAR(255)  NOT NULL,
    location    VARCHAR(255),
    url         VARCHAR(1000),
    notes       VARCHAR(4000),
    status      VARCHAR(32)   NOT NULL,
    applied_on  DATE,
    created_at  TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at  TIMESTAMP WITH TIME ZONE NOT NULL
);
CREATE INDEX idx_job_application_status ON job_application (status);
