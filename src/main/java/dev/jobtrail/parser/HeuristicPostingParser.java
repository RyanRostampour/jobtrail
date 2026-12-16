package dev.jobtrail.parser;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Offline fallback: cheap line/keyword heuristics, used when no LLM key is configured or the call fails. */
public class HeuristicPostingParser implements PostingParser {

    private static final Pattern AT = Pattern.compile("^(.+?)\\s+(?:at|@)\\s+(.+)$", Pattern.CASE_INSENSITIVE);

    /** Where a company name ends when the first line runs on: a comma, bracket, dash, sentence break or filler word. */
    private static final Pattern COMPANY_END = Pattern.compile(
            "[,(|;:]|\\s[-\u2013\u2014]\\s|[.!?]\\s|\\s(?:in|is|are|we|who)\\s", Pattern.CASE_INSENSITIVE);
    private static final int MAX_COMPANY = 60;
    private static final int MAX_TITLE = 100;

    @Override
    public ParsedPosting parse(String text) {
        String firstLine = text.lines().map(String::strip).filter(l -> !l.isEmpty()).findFirst().orElse("");
        String title = firstLine;
        String company = null;
        Matcher m = AT.matcher(firstLine);
        if (m.matches()) {
            title = m.group(1).strip();
            company = tidyCompany(m.group(2));
        }
        title = shorten(title, MAX_TITLE);
        List<String> skills = new ArrayList<>();
        for (String skill : SkillCatalog.canonicalSkills()) {
            // A posting that says "Postgres" or "K8s" asks for PostgreSQL or Kubernetes, so any alias counts.
            if (SkillCatalog.termsFor(skill).stream().anyMatch(term -> mentions(text, term))) {
                skills.add(skill);
            }
        }
        return new ParsedPosting(company, title.isEmpty() ? null : title, null, skills, "heuristic");
    }

    /** Keeps just the company name from text like "Acme Cloud, Toronto, ON (Hybrid). We are looking for...". */
    static String tidyCompany(String raw) {
        String text = raw.strip();
        Matcher end = COMPANY_END.matcher(text);
        if (end.find()) text = text.substring(0, end.start());
        text = shorten(text.strip(), MAX_COMPANY);
        return text.isEmpty() ? null : text;
    }

    /** Cuts to at most max characters at a word boundary. */
    private static String shorten(String text, int max) {
        if (text.length() <= max) return text;
        int cut = text.lastIndexOf(' ', max);
        return text.substring(0, cut > 0 ? cut : max).strip();
    }

    private static boolean mentions(String text, String term) {
        return Pattern.compile("(?<![\\w+])" + Pattern.quote(term) + "(?![\\w])", Pattern.CASE_INSENSITIVE)
                .matcher(text).find();
    }
}
