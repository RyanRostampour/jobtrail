package dev.jobtrail.parser;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * The skills JobTrail recognizes, each with the other names people use for it. The heuristic parser uses it to
 * find skills in a posting, and the match score uses it so that "Postgres" on a resume satisfies a posting that
 * asks for "PostgreSQL". Skills that are not in the catalog still match by their own name.
 */
public final class SkillCatalog {

    // canonical name -> every term that counts as that skill (canonical name first)
    private static final Map<String, List<String>> TERMS = new LinkedHashMap<>();
    // lower-cased term -> canonical name
    private static final Map<String, String> CANONICAL_BY_TERM = new HashMap<>();

    static {
        define("Java");
        define("Spring", "Spring Boot", "Spring Framework");
        define("Python");
        define("TypeScript");
        define("JavaScript", "JS", "ECMAScript");
        define("React", "ReactJS");
        define("SQL");
        define("PostgreSQL", "Postgres");
        define("Docker");
        define("Kubernetes", "K8s");
        define("AWS", "Amazon Web Services");
        define("Kafka", "Apache Kafka");
        define("Go", "Golang");
        define("Rust");
        define("C++", "CPP");
        define("Machine Learning", "ML");
    }

    private SkillCatalog() {}

    private static void define(String canonical, String... aliases) {
        List<String> terms = new ArrayList<>();
        terms.add(canonical);
        terms.addAll(List.of(aliases));
        TERMS.put(canonical, List.copyOf(terms));
        for (String term : terms) {
            CANONICAL_BY_TERM.put(key(term), canonical);
        }
    }

    /** The catalog's skills, in a stable order. */
    public static List<String> canonicalSkills() {
        return List.copyOf(TERMS.keySet());
    }

    /** The canonical name for a skill or alias, or the skill itself (trimmed) when it is not in the catalog. */
    public static String canonical(String skill) {
        String stripped = skill.strip();
        return CANONICAL_BY_TERM.getOrDefault(key(stripped), stripped);
    }

    /** Every term to look for when checking whether a text mentions this skill. */
    public static List<String> termsFor(String skill) {
        List<String> terms = TERMS.get(canonical(skill));
        return terms != null ? terms : List.of(skill.strip());
    }

    /** Case-insensitive identity of a skill name, used to treat "java" and "Java" as one skill. */
    public static String key(String skill) {
        return skill.strip().toLowerCase(Locale.ROOT);
    }
}
