package dev.jobtrail.parser;

import java.util.List;

public record ParsedPosting(String company, String title, String location, List<String> skills, String source) {
}
