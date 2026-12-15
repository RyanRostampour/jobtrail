package dev.jobtrail.parser;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;

@Configuration
class ParserConfig {

    @Bean
    PostingParser postingParser(RestClient.Builder builder, LlmProperties props) {
        PostingParser heuristic = new HeuristicPostingParser();
        return props.enabled() ? new LlmPostingParser(builder, props, heuristic) : heuristic;
    }
}
