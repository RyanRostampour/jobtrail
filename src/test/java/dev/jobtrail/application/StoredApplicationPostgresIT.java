package dev.jobtrail.application;

import org.junit.jupiter.api.Test;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;

/** Repeat the snapshot and V4 constraint tests on the PostgreSQL Testcontainers datasource. */
@ActiveProfiles("postgres")
class StoredApplicationPostgresIT extends StoredApplicationTest {
    @Test
    void postgresValidatedTheV4CheckConstraint() {
        assertThat(db.queryForObject("""
                select convalidated from pg_constraint
                where conrelid = 'job_application'::regclass
                  and conname = 'ck_job_application_match_score' and contype = 'c'
                """, Boolean.class)).isTrue();
    }
}
