package dev.jobtrail.match;

import java.util.List;

/**
 * @param score   percentage (0-100) of the posting's skills that the resume mentions, or null when the
 *                posting yielded no skills to compare
 * @param matched posting skills found in the resume
 * @param missing posting skills not found in the resume
 */
public record MatchResult(Integer score, List<String> matched, List<String> missing) {
}
