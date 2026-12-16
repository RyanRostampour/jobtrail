package dev.jobtrail.ratelimit;

import dev.jobtrail.user.AppUser;
import dev.jobtrail.user.AppUserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.ResultMatcher;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.util.UUID;

import static org.hamcrest.Matchers.*;
import static org.springframework.http.MediaType.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
        "jobtrail.rate-limit.enabled=true", "jobtrail.rate-limit.auth-requests=2",
        "jobtrail.rate-limit.heavy-requests=2", "jobtrail.rate-limit.window=1m",
        "server.forward-headers-strategy=native"
})
@AutoConfigureMockMvc
class RateLimitFilterTest {
    @Autowired MockMvc mvc;
    @Autowired AppUserRepository users;

    private RequestPostProcessor user() {
        var user = users.saveAndFlush(new AppUser(UUID.randomUUID() + "@example.com", "unused"));
        return jwt().jwt(j -> j.subject(user.getId().toString()));
    }

    private void assertLimited(ResultActions response) throws Exception {
        response.andExpect(status().isTooManyRequests())
                .andExpect(header().string("Retry-After", matchesPattern("[1-9]|[1-5][0-9]|60")))
                .andExpect(content().contentTypeCompatibleWith(APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Too Many Requests"))
                .andExpect(jsonPath("$.status").value(429))
                .andExpect(jsonPath("$.detail").isNotEmpty());
    }

    @Test
    void loginAndRegistrationShareTheAddressLimit() throws Exception {
        String body = """
                {"email":"%s@example.com","password":"test-password"}""".formatted(UUID.randomUUID());
        mvc.perform(post("/api/auth/register").contentType(APPLICATION_JSON).content(body))
                .andExpect(status().isCreated());
        mvc.perform(post("/api/auth/login").contentType(APPLICATION_JSON).content(body))
                .andExpect(status().isOk());
        for (String path : new String[]{"/api/auth/login", "/api/auth/register"}) {
            assertLimited(mvc.perform(post(path).contentType(APPLICATION_JSON).content(body)));
        }
    }

    private ResultActions heavy(String path, RequestPostProcessor user) throws Exception {
        if (path.equals("/api/resume/extract")) {
            return mvc.perform(multipart(path).file("file", new byte[0]).with(user));
        }
        return mvc.perform(post(path).with(user).contentType(APPLICATION_JSON)
                .content("""
                        {"text":"Developer at Acme with Java"}"""));
    }

    @ParameterizedTest
    @ValueSource(strings = {"/api/postings/parse", "/api/postings/match", "/api/resume/extract"})
    void limitsOnlyTheUserWhoReachedTheQuota(String path) throws Exception {
        var first = user();
        var second = user();
        if (path.endsWith("/match")) {
            for (var owner : new RequestPostProcessor[]{first, second}) {
                mvc.perform(put("/api/resume").with(owner).contentType(APPLICATION_JSON)
                        .content("""
                                {"content":"Java"}""")).andExpect(status().isOk());
            }
        }
        // An empty file reaches upload validation before the quota is spent.
        ResultMatcher expected = path.endsWith("/extract") ? status().isBadRequest() : status().isOk();
        heavy(path, first).andExpect(expected);
        heavy(path, first).andExpect(expected);
        assertLimited(heavy(path, first));
        heavy(path, second).andExpect(expected);
    }

    @Test
    void ordinaryEndpointsRemainAvailableAfterSharedHeavyQuotaIsSpent() throws Exception {
        var owner = user();
        heavy("/api/postings/parse", owner).andExpect(status().isOk());
        heavy("/api/postings/match", owner).andExpect(status().isUnprocessableEntity());
        assertLimited(heavy("/api/resume/extract", owner));
        for (int i = 0; i < 3; i++) {
            mvc.perform(post("/api/applications").with(owner).contentType(APPLICATION_JSON)
                    .content("""
                            {"company":"Acme","title":"Developer"}""")).andExpect(status().isCreated());
            mvc.perform(get("/api/applications").with(owner)).andExpect(status().isOk());
            mvc.perform(put("/api/resume").with(owner).contentType(APPLICATION_JSON)
                    .content("""
                            {"content":"Java"}""")).andExpect(status().isOk());
        }
    }
}
