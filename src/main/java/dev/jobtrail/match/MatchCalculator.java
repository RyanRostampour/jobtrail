package dev.jobtrail.match;

import dev.jobtrail.parser.SkillCatalog;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Scores a resume against the skills extracted from a posting: the share of those skills that appear in the
 * resume text (case-insensitive, whole-token). Known skills also match their common aliases (see
 * {@link SkillCatalog}), so "Postgres" counts for "PostgreSQL". Deliberately simple and explainable; skills
 * outside the catalog only match by their own name.
 */
public final class MatchCalculator {

    private MatchCalculator() {}

    public static MatchResult score(String resumeText, List<String> postingSkills) {
        // One entry per skill, however it is spelled: "Postgres" and "PostgreSQL" are the same requirement.
        Map<String, String> unique = new LinkedHashMap<>();
        for (String raw : postingSkills) {
            String skill = raw == null ? "" : raw.strip();
            if (!skill.isEmpty()) {
                unique.putIfAbsent(SkillCatalog.key(SkillCatalog.canonical(skill)), skill);
            }
        }
        List<String> matched = new ArrayList<>();
        List<String> missing = new ArrayList<>();
        for (String skill : unique.values()) {
            boolean found = SkillCatalog.termsFor(skill).stream().anyMatch(term -> mentions(resumeText, term));
            (found ? matched : missing).add(skill);
        }
        int total = matched.size() + missing.size();
        Integer score = total == 0 ? null : (int) Math.round(100.0 * matched.size() / total);
        return new MatchResult(score, matched, missing);
    }

    private static boolean mentions(String text, String term) {
        // Lookarounds instead of \b so skills like "C++" and "C#" match correctly.
        return Pattern.compile("(?<![\\p{L}\\p{N}+#])" + Pattern.quote(term) + "(?![\\p{L}\\p{N}])",
                Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE).matcher(text).find();
    }
}
