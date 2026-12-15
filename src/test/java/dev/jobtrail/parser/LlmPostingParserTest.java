package dev.jobtrail.parser;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class LlmPostingParserTest {

    private final LlmProperties props = new LlmProperties("test-key", "test-model", "http://llm.test");

    private LlmPostingParser parserWith(MockRestServiceServer[] holder) {
        RestClient.Builder builder = RestClient.builder();
        holder[0] = MockRestServiceServer.bindTo(builder).build();
        return new LlmPostingParser(builder, props, new HeuristicPostingParser());
    }

    @Test
    void parsesModelJson() {
        MockRestServiceServer[] server = new MockRestServiceServer[1];
        LlmPostingParser parser = parserWith(server);
        server[0].expect(requestTo("http://llm.test/v1/messages"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("x-api-key", "test-key"))
                .andRespond(withSuccess("""
                        {"content":[{"type":"text","text":"{\\"company\\":\\"Acme\\",\\"title\\":\\"SWE\\",\\"location\\":\\"Toronto\\",\\"skills\\":[\\"Java\\"]}"}]}""",
                        MediaType.APPLICATION_JSON));

        ParsedPosting p = parser.parse("anything");

        assertThat(p.company()).isEqualTo("Acme");
        assertThat(p.location()).isEqualTo("Toronto");
        assertThat(p.skills()).containsExactly("Java");
        assertThat(p.source()).isEqualTo("llm");
        server[0].verify();
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"company\":null,\"title\":\" \",\"location\":null,\"skills\":[]}",
            "{\"title\":false,\"skills\":[null,\" \",123]}"})
    void fallsBackWhenModelExtractsNothing(String json) throws Exception {
        MockRestServiceServer[] server = new MockRestServiceServer[1];
        LlmPostingParser parser = parserWith(server);
        String body = "{\"content\":[{\"text\":" + new ObjectMapper().writeValueAsString(json) + "}]}";
        server[0].expect(requestTo("http://llm.test/v1/messages"))
                .andRespond(withSuccess(body, MediaType.APPLICATION_JSON));

        ParsedPosting result = parser.parse("Engineer at Acme\nJava");

        assertThat(result.source()).isEqualTo("heuristic");
        assertThat(result.company()).isEqualTo("Acme");
        server[0].verify();
    }

    @Test
    void fallsBackToHeuristicsOnError() {
        MockRestServiceServer[] server = new MockRestServiceServer[1];
        LlmPostingParser parser = parserWith(server);
        server[0].expect(requestTo("http://llm.test/v1/messages")).andRespond(withStatus(HttpStatus.INTERNAL_SERVER_ERROR));

        ParsedPosting p = parser.parse("Engineer at Acme\nJava");

        assertThat(p.source()).isEqualTo("heuristic");
        assertThat(p.company()).isEqualTo("Acme");
    }
}
