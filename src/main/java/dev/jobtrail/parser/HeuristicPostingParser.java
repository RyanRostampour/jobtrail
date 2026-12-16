package dev.jobtrail.parser;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Offline fallback: cheap line/keyword heuristics, used when no LLM key is configured or the call fails. */
public class HeuristicPostingParser implements PostingParser {

    private static final Pattern AT = Pattern.compile("^(.+?)\\s+(?:at|@)\\s+(.+)$", Pattern.CASE_INSENSITIVE);

    @Override
    public ParsedPosting parse(String text) {
        String firstLine = text.lines().map(String::strip).filter(l -> !l.isEmpty()).findFirst().orElse("");
        String title = firstLine;
        String company = null;
        Matcher m = AT.matcher(firstLine);
        if (m.matches()) {
            title = m.group(1).strip();
            company = m.group(2).strip();
        }
        List<String> skills = new ArrayList<>();
        for (String skill : SkillCatalog.canonicalSkills()) {
            // A posting that says "Postgres" or "K8s" asks for PostgreSQL or Kubernetes, so any alias counts.
            if (SkillCatalog.termsFor(skill).stream().anyMatch(term -> mentions(text, term))) {
                skills.add(skill);
            }
        }
        return new ParsedPosting(company, title.isEmpty() ? null : title, null, skills, "heuristic");
    }

    private static boolean mentions(String text, String term) {
        return Pattern.compile("(?<![\\w+])" + Pattern.quote(term) + "(?![\\w])", Pattern.CASE_INSENSITIVE)
                .matcher(text).find();
    }
}
