package dev.jobtrail.application;

import com.fasterxml.jackson.databind.ObjectMapper;
import dev.jobtrail.user.AppUser;
import dev.jobtrail.user.AppUserRepository;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class StoredApplicationTest {
    private static final String PATH = "/api/applications";
    private static final String POSTING = "JobTrail posting marker JTP4357";
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    @Autowired AppUserRepository users;
    @Autowired JdbcTemplate db;
    @Autowired Flyway flyway;
    private RequestPostProcessor owner;

    private RequestPostProcessor newOwner() {
        var user = users.saveAndFlush(new AppUser(UUID.randomUUID() + "@example.com", "unused"));
        return jwt().jwt(j -> j.subject(user.getId().toString()));
    }

    @BeforeEach
    void setUp() {
        owner = newOwner();
    }

    private String body(String text, int score) throws Exception {
        return mapper.writeValueAsString(Map.of("company", "Acme", "title", "Engineer",
                "postingText", text, "matchScore", score));
    }

    private long create() throws Exception {
        var response = mvc.perform(post(PATH).with(owner).contentType(APPLICATION_JSON).content(body(POSTING, 73)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.matchScore").value(73))
                .andExpect(jsonPath("$.hasPosting").value(true))
                .andReturn().getResponse();
        return mapper.readTree(response.getContentAsByteArray()).required("id").asLong();
    }

    private void checkDetail(long id, String text, int score) throws Exception {
        mvc.perform(get(PATH + "/{id}", id).with(owner))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.postingText").value(text))
                .andExpect(jsonPath("$.hasPosting").value(true))
                .andExpect(jsonPath("$.matchScore").value(score));
    }

    @Test
    @ExtendWith(OutputCaptureExtension.class)
    void listsOnlyTheSummaryAndRestrictsDetailsToOwner(CapturedOutput output) throws Exception {
        long id = create();
        mvc.perform(get(PATH).with(owner))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].id").value(id))
                .andExpect(jsonPath("$.content[0].hasPosting").value(true))
                .andExpect(jsonPath("$.content[0].matchScore").value(73))
                .andExpect(jsonPath("$.content[0].postingText").doesNotExist())
                .andExpect(content().string(not(containsString(POSTING))));
        checkDetail(id, POSTING, 73);
        mvc.perform(get(PATH + "/{id}", id).with(newOwner())).andExpect(status().isNotFound());
        assertThat(output.getAll()).doesNotContain(POSTING, "matchScore", "match_score", "73%");
    }

    @Test
    void putPreservesOmittedFieldsAndReplacesExplicitValues() throws Exception {
        long id = create();
        mvc.perform(put(PATH + "/{id}", id).with(owner).contentType(APPLICATION_JSON).content("""
                {"company":"Acme","title":"Engineer","status":"APPLIED"}"""))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("APPLIED"));
        checkDetail(id, POSTING, 73);
        String replacement = "x".repeat(20_000);
        mvc.perform(put(PATH + "/{id}", id).with(owner).contentType(APPLICATION_JSON)
                .content(body(replacement, 0))).andExpect(status().isOk());
        checkDetail(id, replacement, 0);
    }

    @Test
    void rejectsInvalidScoresAndLongPostingsOnCreateAndUpdate() throws Exception {
        long id = create();
        for (String invalid : new String[]{body(POSTING, -1), body(POSTING, 101), body("x".repeat(20_001), 100)}) {
            mvc.perform(post(PATH).with(owner).contentType(APPLICATION_JSON).content(invalid))
                    .andExpect(status().isBadRequest());
            mvc.perform(put(PATH + "/{id}", id).with(owner).contentType(APPLICATION_JSON).content(invalid))
                    .andExpect(status().isBadRequest());
        }
        checkDetail(id, POSTING, 73);
    }

    @Test
    void migrationFourEnforcesScoreBoundsIndependentlyOfBeanValidation() throws Exception {
        flyway.validate();
        assertThat(flyway.info().applied()).extracting(m -> m.getVersion().toString()).contains("4");
        long id = create();
        String update = "update job_application set match_score = ? where id = ?";
        for (Integer score : new Integer[]{null, 0, 100}) {
            assertThat(db.update(update, score, id)).isOne();
        }
        for (int score : new int[]{-1, 101}) {
            assertThatThrownBy(() -> db.update(update, score, id))
                    .isInstanceOf(DataIntegrityViolationException.class)
                    .hasMessageMatching("(?is).*ck_job_application_match_score.*");
        }
        checkDetail(id, POSTING, 100);
    }
}
