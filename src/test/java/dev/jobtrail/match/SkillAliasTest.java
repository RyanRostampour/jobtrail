package dev.jobtrail.match;

import dev.jobtrail.parser.HeuristicPostingParser;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class SkillAliasTest {
    @Test
    void matchesInBothDirectionsRegardlessOfCase() {
        var skills = List.of("PostgreSQL", "K8s", "gOLAng", "AWS");
        assertThat(MatchCalculator.score("POSTGRES, kubernetes, Go and Amazon Web Services", skills))
                .isEqualTo(new MatchResult(100, skills, List.of()));
    }

    @Test
    void scoresEachSkillOnceAndKeepsTheFirstSpelling() {
        var result = MatchCalculator.score("PostgreSQL",
                List.of(" Postgres ", "postgresql", "POSTGRES", "K8s", "Kubernetes"));
        assertThat(result).isEqualTo(new MatchResult(50, List.of("Postgres"), List.of("K8s")));
    }

    @Test
    void unknownSkillsUseTheirOwnWholeNameAndAliasesRequireWordBoundaries() {
        var result = MatchCalculator.score("Terraform, XML and K8sTools",
                List.of("terraform", "Machine Learning", "Kubernetes", "Terra"));
        assertThat(result).isEqualTo(new MatchResult(25, List.of("terraform"),
                List.of("Machine Learning", "Kubernetes", "Terra")));
    }

    @Test
    void heuristicParserReturnsCanonicalNamesOnlyOnce() {
        var posting = new HeuristicPostingParser().parse("Developer at Acme\nPostgres, PostgreSQL, K8s, Golang and XML");
        assertThat(posting.skills()).containsExactlyInAnyOrder("PostgreSQL", "Kubernetes", "Go");
    }
}
