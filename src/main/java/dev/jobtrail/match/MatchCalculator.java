package dev.jobtrail.match;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Scores a resume against the skills extracted from a posting: the share of those skills that appear in the
 * resume text (case-insensitive, whole-token). Deliberately simple and explainable; it does not understand synonyms.
 */
public final class MatchCalculator {

    private MatchCalculator() {}

    public static MatchResult score(String resumeText, List<String> postingSkills) {
        List<String> matched = new ArrayList<>();
        List<String> missing = new ArrayList<>();
        for (String skill : postingSkills.stream().map(String::strip).filter(s -> !s.isEmpty()).distinct().toList()) {
            (mentions(resumeText, skill) ? matched : missing).add(skill);
        }
        int total = matched.size() + missing.size();
        Integer score = total == 0 ? null : (int) Math.round(100.0 * matched.size() / total);
        return new MatchResult(score, matched, missing);
    }

    private static boolean mentions(String text, String skill) {
        // Lookarounds instead of \b so skills like "C++" and "C#" match correctly.
        return Pattern.compile("(?<![\\p{L}\\p{N}+#])" + Pattern.quote(skill) + "(?![\\p{L}\\p{N}])",
                Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE).matcher(text).find();
    }
}
