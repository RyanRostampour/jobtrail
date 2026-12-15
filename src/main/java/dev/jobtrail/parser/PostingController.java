package dev.jobtrail.parser;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/postings")
public class PostingController {

    public record ParseRequest(@NotBlank @Size(max = 20000) String text) {}

    private final PostingParser parser;

    public PostingController(PostingParser parser) {
        this.parser = parser;
    }

    @PostMapping("/parse")
    public ParsedPosting parse(@Valid @RequestBody ParseRequest req) {
        return parser.parse(req.text());
    }
}
