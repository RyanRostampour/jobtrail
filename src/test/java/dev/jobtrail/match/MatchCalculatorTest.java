package dev.jobtrail.match;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class MatchCalculatorTest {
    @Test
    void matchesPunctuationLiterallyAndRoundsTheScore() {
        var result = MatchCalculator.score("Languages: c++, C#.", List.of("C++", "C#", "Java"));
        assertThat(result.score()).isEqualTo(67);
        assertThat(result.matched()).containsExactly("C++", "C#");
        assertThat(result.missing()).containsExactly("Java");
    }

    @Test
    void rejectsPartialWordsOnEitherSide() {
        var skills = List.of("Java", "SQL", "Go", "React", "C++", "C#");
        var result = MatchCalculator.score("JavaScript PostgreSQL Django React2 Objective-C++17 ABC#", skills);
        assertThat(result.score()).isZero();
        assertThat(result.matched()).isEmpty();
        assertThat(result.missing()).containsExactlyElementsOf(skills);
    }

    @Test
    void noSkillsMeansNoScore() {
        assertThat(MatchCalculator.score("Java", List.of()))
                .isEqualTo(new MatchResult(null, List.of(), List.of()));
    }
}
