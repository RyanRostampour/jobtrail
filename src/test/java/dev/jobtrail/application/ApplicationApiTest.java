package dev.jobtrail.application;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class ApplicationApiTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;

    private static final String BODY = """
            {"company":"Acme","title":"Backend Intern","status":"APPLIED","appliedOn":"2026-12-01"}""";

    private String ownerToken;

    @BeforeEach
    void registerOwner() throws Exception {
        ownerToken = registerUser();
    }

    private String registerUser() throws Exception {
        String credentials = """
                {"email":"%s@example.com","password":"test-password"}""".formatted(UUID.randomUUID());
        String response = mvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON).content(credentials))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andReturn().getResponse().getContentAsString();
        return mapper.readTree(response).get("token").asText();
    }

    private ResultActions asOwner(MockHttpServletRequestBuilder request) throws Exception {
        return mvc.perform(request.header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken));
    }

    @Test
    void hidesApplicationFromAnotherUser() throws Exception {
        String response = asOwner(post("/api/applications").contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long id = mapper.readTree(response).get("id").asLong();
        asOwner(get("/api/applications/{id}", id)).andExpect(status().isOk());

        String otherToken = registerUser();
        mvc.perform(get("/api/applications/{id}", id)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + otherToken))
                .andExpect(status().isNotFound());
    }

    @Test
    void createsAndFetchesAnApplication() throws Exception {
        String response = asOwner(post("/api/applications").contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.company").value("Acme"))
                .andExpect(jsonPath("$.status").value("APPLIED"))
                .andReturn().getResponse().getContentAsString();
        long id = mapper.readTree(response).get("id").asLong();

        asOwner(get("/api/applications/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Backend Intern"));
    }

    @Test
    void rejectsInvalidPayload() throws Exception {
        asOwner(post("/api/applications").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"company\":\"\",\"title\":\"x\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail", containsString("company")));
    }

    @Test
    void malformedJsonReturnsProblemDetails() throws Exception {
        asOwner(post("/api/applications").contentType(MediaType.APPLICATION_JSON).content("{"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.detail", containsString("JSON")));
    }

    @Test
    void invalidStatusReturnsProblemDetails() throws Exception {
        asOwner(get("/api/applications?status=UNKNOWN"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.detail", containsString("status")));
    }

    @Test
    void returns404ForUnknownId() throws Exception {
        asOwner(get("/api/applications/999999")).andExpect(status().isNotFound());
    }

    @Test
    void updatesAndDeletes() throws Exception {
        String res = asOwner(post("/api/applications").contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andReturn().getResponse().getContentAsString();
        var created = mapper.readTree(res);
        long id = created.get("id").asLong();

        String response = asOwner(put("/api/applications/" + id).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"company\":\"Acme\",\"title\":\"Backend Intern\",\"status\":\"OFFER\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("OFFER"))
                .andReturn().getResponse().getContentAsString();
        String updatedAt = mapper.readTree(response).get("updatedAt").asText();
        assertThat(Instant.parse(updatedAt)).isAfter(Instant.parse(created.get("updatedAt").asText()));
        asOwner(get("/api/applications/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.updatedAt").value(updatedAt));

        asOwner(delete("/api/applications/" + id)).andExpect(status().isNoContent());
        asOwner(get("/api/applications/" + id)).andExpect(status().isNotFound());
    }

    @Test
    void filtersByStatus() throws Exception {
        asOwner(post("/api/applications").contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isCreated());
        asOwner(post("/api/applications").contentType(MediaType.APPLICATION_JSON)
                .content("{\"company\":\"Zed\",\"title\":\"Dev\",\"status\":\"REJECTED\"}"))
                .andExpect(status().isCreated());
        asOwner(get("/api/applications?status=REJECTED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].company", hasItem("Zed")))
                .andExpect(jsonPath("$.content[*].status", everyItem(is("REJECTED"))));
    }
}
