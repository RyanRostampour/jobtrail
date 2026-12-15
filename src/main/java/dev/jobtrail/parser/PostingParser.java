package dev.jobtrail.parser;

/** Extracts structured fields from raw job-posting text. */
public interface PostingParser {
    ParsedPosting parse(String text);
}
