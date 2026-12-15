package dev.jobtrail.resume;

import com.fasterxml.jackson.databind.ObjectMapper;
import dev.jobtrail.user.AppUser;
import dev.jobtrail.user.AppUserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.util.UUID;

import static org.hamcrest.Matchers.contains;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class ResumeApiTest {
    @Autowired MockMvc mvc;
    @Autowired AppUserRepository users;
    @Autowired ObjectMapper mapper;

    private RequestPostProcessor owner;

    private RequestPostProcessor newUser() {
        var user = users.saveAndFlush(new AppUser(UUID.randomUUID() + "@example.com", "unused"));
        return jwt().jwt(j -> j.subject(user.getId().toString()));
    }

    @BeforeEach
    void setUp() {
        owner = newUser();
    }

    private ResultActions save(String text) throws Exception {
        return mvc.perform(put("/api/resume").with(owner).contentType(APPLICATION_JSON)
                .content(mapper.writeValueAsString(new ResumeRequest(text))));
    }

    private ResultActions match(RequestPostProcessor user) throws Exception {
        return mvc.perform(post("/api/postings/match").with(user).contentType(APPLICATION_JSON)
                .content("""
                        {"text":"Developer at Acme. Java and Python required."}"""));
    }

    @Test
    void createsReplacesReadsAndDeletesResume() throws Exception {
        mvc.perform(get("/api/resume").with(owner)).andExpect(status().isNotFound());
        save("Python").andExpect(status().isOk()).andExpect(jsonPath("$.content").value("Python"));
        save("Java").andExpect(status().isOk()).andExpect(jsonPath("$.updatedAt").isNotEmpty());
        mvc.perform(get("/api/resume").with(owner)).andExpect(status().isOk())
                .andExpect(jsonPath("$.content").value("Java"));
        match(owner).andExpect(status().isOk())
                .andExpect(jsonPath("$.score").value(50))
                .andExpect(jsonPath("$.matched", contains("Java")))
                .andExpect(jsonPath("$.missing", contains("Python")));
        mvc.perform(delete("/api/resume").with(owner)).andExpect(status().isNoContent());
        mvc.perform(get("/api/resume").with(owner)).andExpect(status().isNotFound());
        match(owner).andExpect(status().isUnprocessableEntity());
    }

    @Test
    void anotherUsersResumeDoesNotEnableMatching() throws Exception {
        save("Java").andExpect(status().isOk());
        var other = newUser();
        mvc.perform(get("/api/resume").with(other)).andExpect(status().isNotFound());
        match(other).andExpect(status().isUnprocessableEntity());
        mvc.perform(delete("/api/resume").with(other)).andExpect(status().isNoContent());
        mvc.perform(get("/api/resume").with(owner)).andExpect(status().isOk())
                .andExpect(jsonPath("$.content").value("Java"));
    }

    @Test
    void rejectsBlankAndOversizeTextWithoutReplacingSavedContent() throws Exception {
        String limit = "a".repeat(20000);
        save(limit).andExpect(status().isOk());
        save("  ").andExpect(status().isBadRequest());
        save(limit + "b").andExpect(status().isBadRequest());
        mvc.perform(get("/api/resume").with(owner)).andExpect(jsonPath("$.content").value(limit));
    }

    @Test
    void requiresAuthentication() throws Exception {
        mvc.perform(get("/api/resume")).andExpect(status().isUnauthorized());
        mvc.perform(put("/api/resume")).andExpect(status().isUnauthorized());
        mvc.perform(delete("/api/resume")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/postings/match")).andExpect(status().isUnauthorized());
    }
}
