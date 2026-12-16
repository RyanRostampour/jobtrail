package dev.jobtrail.user;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class AuthApiTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;

    private final String email = UUID.randomUUID() + "@example.com";
    private static final String PASSWORD = "test-password";

    private ResultActions authenticate(String endpoint, String password) throws Exception {
        return mvc.perform(post("/api/auth/" + endpoint)
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(new AuthRequest(email, password))));
    }

    @Test
    void registerAndLoginIssueBearerTokens() throws Exception {
        authenticate("register", PASSWORD)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.token").isNotEmpty());

        String response = authenticate("login", PASSWORD)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andReturn().getResponse().getContentAsString();
        String token = mapper.readTree(response).get("token").asText();
        mvc.perform(get("/api/applications").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk());
    }

    @Test
    void duplicateEmailReturnsConflict() throws Exception {
        authenticate("register", PASSWORD).andExpect(status().isCreated());
        authenticate("register", PASSWORD).andExpect(status().isConflict());
    }

    @Test
    void wrongPasswordReturnsUnauthorized() throws Exception {
        authenticate("register", PASSWORD).andExpect(status().isCreated());
        authenticate("login", "wrong-password").andExpect(status().isUnauthorized());
    }

    @Test
    void missingTokenReturnsUnauthorized() throws Exception {
        mvc.perform(get("/api/applications")).andExpect(status().isUnauthorized());
    }

    @Test
    void tokenIsRejectedOnceTheAccountIsDeleted() throws Exception {
        String response = authenticate("register", PASSWORD)
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String bearer = "Bearer " + mapper.readTree(response).get("token").asText();

        mvc.perform(get("/api/applications").header(HttpHeaders.AUTHORIZATION, bearer)).andExpect(status().isOk());
        mvc.perform(delete("/api/account").header(HttpHeaders.AUTHORIZATION, bearer)).andExpect(status().isNoContent());

        mvc.perform(get("/api/applications").header(HttpHeaders.AUTHORIZATION, bearer)).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/applications").header(HttpHeaders.AUTHORIZATION, bearer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"company\":\"Acme\",\"title\":\"Engineer\"}"))
                .andExpect(status().isUnauthorized());
        mvc.perform(put("/api/resume").header(HttpHeaders.AUTHORIZATION, bearer)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"content\":\"Java\"}"))
                .andExpect(status().isUnauthorized());
    }
}
