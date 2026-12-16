package dev.jobtrail.account;

import dev.jobtrail.application.JobApplicationRepository;
import dev.jobtrail.resume.ResumeRepository;
import dev.jobtrail.user.AppUser;
import dev.jobtrail.user.AppUserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class AccountApiTest {

    @Autowired MockMvc mvc;
    @Autowired AppUserRepository users;
    @Autowired JobApplicationRepository applications;
    @Autowired ResumeRepository resumes;

    private AppUser newUser() {
        return users.saveAndFlush(new AppUser(UUID.randomUUID() + "@example.com", "unused"));
    }

    private static RequestPostProcessor as(AppUser user) {
        return jwt().jwt(j -> j.subject(user.getId().toString()));
    }

    private void addApplicationAndResume(AppUser user) throws Exception {
        mvc.perform(post("/api/applications").with(as(user)).contentType(APPLICATION_JSON)
                        .content("{\"company\":\"Acme\",\"title\":\"Engineer\",\"postingText\":\"stored text\",\"matchScore\":80}"))
                .andExpect(status().isCreated());
        mvc.perform(put("/api/resume").with(as(user)).contentType(APPLICATION_JSON).content("{\"content\":\"Java\"}"))
                .andExpect(status().isOk());
    }

    @Test
    void requiresAuthentication() throws Exception {
        mvc.perform(delete("/api/account")).andExpect(status().isUnauthorized());
    }

    @Test
    void deletesTheUserAndEverythingTheyOwn() throws Exception {
        AppUser user = newUser();
        addApplicationAndResume(user);
        assertThat(applications.findByOwnerId(user.getId(), org.springframework.data.domain.Pageable.unpaged()))
                .isNotEmpty();

        mvc.perform(delete("/api/account").with(as(user))).andExpect(status().isNoContent());

        assertThat(users.findById(user.getId())).isEmpty();
        assertThat(applications.findByOwnerId(user.getId(), org.springframework.data.domain.Pageable.unpaged()))
                .isEmpty();
        assertThat(resumes.findByOwnerId(user.getId())).isEmpty();
    }

    @Test
    void leavesOtherUsersUntouched() throws Exception {
        AppUser leaving = newUser();
        AppUser staying = newUser();
        addApplicationAndResume(leaving);
        addApplicationAndResume(staying);

        mvc.perform(delete("/api/account").with(as(leaving))).andExpect(status().isNoContent());

        assertThat(users.findById(staying.getId())).isPresent();
        assertThat(applications.findByOwnerId(staying.getId(), org.springframework.data.domain.Pageable.unpaged()))
                .hasSize(1);
        assertThat(resumes.findByOwnerId(staying.getId())).isPresent();
    }

    @Test
    void deletingTwiceIsHarmless() throws Exception {
        AppUser user = newUser();
        mvc.perform(delete("/api/account").with(as(user))).andExpect(status().isNoContent());
        mvc.perform(delete("/api/account").with(as(user))).andExpect(status().isNoContent());
    }
}
