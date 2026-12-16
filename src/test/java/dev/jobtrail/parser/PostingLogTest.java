package dev.jobtrail.parser;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.io.IOException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withException;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;

@ExtendWith(OutputCaptureExtension.class)
class PostingLogTest {
    private final RestClient.Builder client = RestClient.builder();
    private final MockRestServiceServer server = MockRestServiceServer.bindTo(client).build();
    private final LlmPostingParser parser = new LlmPostingParser(client,
            new LlmProperties("test-key", "test-model", "http://llm.test"), new HeuristicPostingParser());

    @Test
    void omitsPostingEchoedByUpstreamError(CapturedOutput output) {
        String posting = "Developer at LogMarker4357";
        server.expect(requestTo("http://llm.test/v1/messages"))
                .andRespond(withStatus(HttpStatus.BAD_REQUEST).body("Could not parse " + posting));
        assertThat(parser.parse(posting).source()).isEqualTo("heuristic");
        server.verify();
        assertThat(output.getAll())
                .contains("LLM parsing failed (BadRequest, HTTP 400), using heuristic fallback")
                .doesNotContain("LogMarker4357", "Could not parse", "at dev.jobtrail.");
    }

    @Test
    void omitsTransportErrorMessageAndStackTrace(CapturedOutput output) {
        server.expect(requestTo("http://llm.test/v1/messages"))
                .andRespond(withException(new IOException("TransportMarker6382")));
        assertThat(parser.parse("Developer at Acme").source()).isEqualTo("heuristic");
        server.verify();
        assertThat(output.getAll())
                .contains("LLM parsing failed (ResourceAccessException), using heuristic fallback")
                .doesNotContain("TransportMarker6382", "at dev.jobtrail.", "Caused by:");
    }
}
