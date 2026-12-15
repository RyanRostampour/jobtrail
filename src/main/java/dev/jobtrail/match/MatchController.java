package dev.jobtrail.match;

import dev.jobtrail.parser.ParsedPosting;
import dev.jobtrail.parser.PostingParser;
import dev.jobtrail.resume.ResumeService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/postings")
public class MatchController {

    public record MatchRequest(@NotBlank @Size(max = 20000) String text) {}

    private final PostingParser parser;
    private final ResumeService resumes;

    public MatchController(PostingParser parser, ResumeService resumes) {
        this.parser = parser;
        this.resumes = resumes;
    }

    /**
     * Only the posting text goes through the parser (and the LLM when enabled); the resume is compared
     * locally and never leaves the server.
     */
    @PostMapping("/match")
    public MatchResult match(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody MatchRequest req) {
        String resume = resumes.content(Long.valueOf(jwt.getSubject()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,
                        "Save a resume before scoring a posting"));
        ParsedPosting posting = parser.parse(req.text());
        return MatchCalculator.score(resume, posting.skills());
    }
}
