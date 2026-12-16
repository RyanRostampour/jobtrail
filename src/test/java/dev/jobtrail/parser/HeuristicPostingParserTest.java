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

    @Test
    void keepsOnlyTheCompanyNameWhenTheFirstLineRunsOn() {
        ParsedPosting p = parser.parse(
                "Backend Engineer at Acme Cloud, Toronto, ON (Hybrid). We are looking for a Backend Engineer.");
        assertThat(p.title()).isEqualTo("Backend Engineer");
        assertThat(p.company()).isEqualTo("Acme Cloud");
    }

    @Test
    void trimsCompanyAtSeparatorsButKeepsNamesIntact() {
        assertThat(parser.parse("SRE at Globex - Remote").company()).isEqualTo("Globex");
        assertThat(parser.parse("SRE at Globex | Remote").company()).isEqualTo("Globex");
        assertThat(parser.parse("Developer at Hooli in Palo Alto").company()).isEqualTo("Hooli");
        assertThat(parser.parse("Analyst at Johnson & Johnson").company()).isEqualTo("Johnson & Johnson");
        assertThat(parser.parse("Analyst at Acme Inc. We build things").company()).isEqualTo("Acme Inc");
    }

    @Test
    void capsRunawayCompanyAndTitleLengths() {
        String long80 = "y".repeat(80);
        assertThat(parser.parse("Dev at word " + long80).company()).hasSizeLessThanOrEqualTo(60);
        assertThat(parser.parse("t ".repeat(80) + "at Foo").title()).hasSizeLessThanOrEqualTo(100);
    }

    @Test
    void leavesCompanyEmptyWhenThereIsNoAtClause() {
        assertThat(parser.parse("Senior Developer").company()).isNull();
    }
}
