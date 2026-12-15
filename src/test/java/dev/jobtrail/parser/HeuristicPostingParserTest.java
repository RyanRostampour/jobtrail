package dev.jobtrail.parser;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class HeuristicPostingParserTest {

    private final HeuristicPostingParser parser = new HeuristicPostingParser();

    @Test
    void extractsTitleCompanyAndSkills() {
        ParsedPosting p = parser.parse("Software Engineer at Acme Corp\nWe use Java, Spring and PostgreSQL on AWS.");
        assertThat(p.title()).isEqualTo("Software Engineer");
        assertThat(p.company()).isEqualTo("Acme Corp");
        assertThat(p.skills()).contains("Java", "Spring", "PostgreSQL", "AWS");
        assertThat(p.source()).isEqualTo("heuristic");
    }

    @Test
    void doesNotMatchSkillSubstrings() {
        ParsedPosting p = parser.parse("Engineer\nExperience with JavaScript only.");
        assertThat(p.skills()).contains("JavaScript").doesNotContain("Java");
    }
}
