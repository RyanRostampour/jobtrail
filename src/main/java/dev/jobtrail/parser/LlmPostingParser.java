package dev.jobtrail.parser;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Calls the Anthropic Messages API and falls back to heuristics on any failure. */
public class LlmPostingParser implements PostingParser {

    private static final Logger log = LoggerFactory.getLogger(LlmPostingParser.class);
    private static final String PROMPT = """
            Extract fields from the job posting below. Reply with ONLY a JSON object:
            {"company": string|null, "title": string|null, "location": string|null, "skills": [string]}

            Posting:
            """;

    private final RestClient client;
    private final LlmProperties props;
    private final PostingParser fallback;
    private final ObjectMapper mapper = new ObjectMapper();

    public LlmPostingParser(RestClient.Builder builder, LlmProperties props, PostingParser fallback) {
        this.client = builder.baseUrl(props.baseUrl()).build();
        this.props = props;
        this.fallback = fallback;
    }

    @Override
    public ParsedPosting parse(String text) {
        try {
            JsonNode response = client.post().uri("/v1/messages")
                    .header("x-api-key", props.apiKey())
                    .header("anthropic-version", "2023-06-01")
                    .body(Map.of(
                            "model", props.model(),
                            "max_tokens", 512,
                            "messages", List.of(Map.of("role", "user", "content", PROMPT + text))))
                    .retrieve()
                    .body(JsonNode.class);
            String json = response.path("content").path(0).path("text").asText();
            JsonNode n = mapper.readTree(json.substring(json.indexOf('{'), json.lastIndexOf('}') + 1));
            List<String> skills = new ArrayList<>();
            if (n.path("skills").isArray()) {
                for (JsonNode skill : n.path("skills")) {
                    if (skill.isTextual() && !skill.asText().isBlank()) skills.add(skill.asText());
                }
            }
            String company = textOrNull(n, "company");
            String title = textOrNull(n, "title");
            String location = textOrNull(n, "location");
            if (company == null && title == null && location == null && skills.isEmpty()) {
                return fallback.parse(text);
            }
            return new ParsedPosting(company, title, location, skills, "llm");
        } catch (Exception e) {
            // Exception messages and response bodies may echo the posting.
            String type = e.getClass().getSimpleName();
            if (e instanceof RestClientResponseException upstream) {
                log.warn("LLM parsing failed ({}, HTTP {}), using heuristic fallback",
                        type, upstream.getStatusCode().value());
            } else {
                log.warn("LLM parsing failed ({}), using heuristic fallback", type);
            }
            return fallback.parse(text);
        }
    }

    private static String textOrNull(JsonNode n, String field) {
        JsonNode v = n.path(field);
        return v.isTextual() && !v.asText().isBlank() ? v.asText() : null;
    }
}
