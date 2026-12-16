-- Snapshot of the posting an application was created from and how well it matched the resume at that time.
ALTER TABLE job_application ADD COLUMN posting_text VARCHAR(20000);
ALTER TABLE job_application ADD COLUMN match_score INTEGER;
ALTER TABLE job_application ADD CONSTRAINT ck_job_application_match_score
    CHECK (match_score IS NULL OR (match_score >= 0 AND match_score <= 100));
