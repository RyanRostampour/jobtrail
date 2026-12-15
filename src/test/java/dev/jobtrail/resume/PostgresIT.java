package dev.jobtrail.resume;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import javax.sql.DataSource;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;

@ActiveProfiles("postgres")
class PostgresIT extends ResumeApiTest {
    @Autowired DataSource dataSource;
    @Autowired JdbcTemplate db;
    @Autowired Flyway flyway;

    @Test
    void validatesMigrationHistoryAndPreservesPreAuthApplications() {
        assertThat(db.queryForObject("select version()", String.class)).startsWith("PostgreSQL 16.");
        flyway.validate();
        assertThat(flyway.info().applied()).extracting(m -> m.getVersion().toString())
                .startsWith("1", "2", "3");

        // Use a separate schema to replay the upgrade without touching the API tests' data.
        String schema = "legacy_" + UUID.randomUUID().toString().replace("-", "");
        var config = Flyway.configure().dataSource(dataSource).schemas(schema);
        config.target("1").load().migrate();
        db.update("insert into " + schema + ".job_application (company,title,status,created_at,updated_at) "
                + "values ('Acme','Engineer','APPLIED',now(),now())");
        Flyway.configure().dataSource(dataSource).schemas(schema).target("3").load().migrate();
        assertThat(db.queryForObject("select count(*) from " + schema
                + ".job_application where company='Acme' and user_id is null", Long.class)).isOne();
    }

    @Test
    void enforcesOneResumePerUserAndCascadesUserDeletion() {
        Long id = db.queryForObject("insert into app_user (email,password_hash,created_at) "
                + "values (?, 'unused', now()) returning id", Long.class, UUID.randomUUID() + "@example.com");
        String insert = "insert into resume (user_id,content,updated_at) values (?, 'Java', now())";
        db.update(insert, id);
        assertThatThrownBy(() -> db.update(insert, id)).isInstanceOf(DuplicateKeyException.class);
        db.update("insert into job_application (user_id,company,title,status,created_at,updated_at) "
                + "values (?, 'Acme', 'Engineer', 'APPLIED', now(), now())", id);
        db.update("delete from app_user where id=?", id);
        assertThat(db.queryForObject("select count(*) from resume where user_id=?", Long.class, id)).isZero();
        assertThat(db.queryForObject("select count(*) from job_application where user_id=?", Long.class, id)).isZero();
    }
}
