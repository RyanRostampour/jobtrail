package dev.jobtrail.resume;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/resume")
public class ResumeController {

    /** Text extracted from an uploaded PDF. It is returned for review and is not saved. */
    public record ExtractResponse(String content) {}

    private final ResumeService service;
    private final PdfTextExtractor extractor;

    public ResumeController(ResumeService service, PdfTextExtractor extractor) {
        this.service = service;
        this.extractor = extractor;
    }

    @GetMapping
    public ResumeResponse get(@AuthenticationPrincipal Jwt jwt) {
        return service.get(Long.valueOf(jwt.getSubject()));
    }

    @PutMapping
    public ResumeResponse save(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody ResumeRequest req) {
        return service.save(Long.valueOf(jwt.getSubject()), req.content());
    }

    @PostMapping(value = "/extract", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ExtractResponse extract(@RequestParam("file") MultipartFile file) {
        return new ExtractResponse(extractor.extract(file));
    }

    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal Jwt jwt) {
        service.delete(Long.valueOf(jwt.getSubject()));
    }
}
