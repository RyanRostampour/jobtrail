package dev.jobtrail.resume;

import com.fasterxml.jackson.databind.JsonNode;
import dev.jobtrail.user.AuthRequest;
import dev.jobtrail.user.TokenResponse;
import org.apache.pdfbox.cos.COSName;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDStream;
import org.apache.pdfbox.pdmodel.encryption.AccessPermission;
import org.apache.pdfbox.pdmodel.encryption.StandardProtectionPolicy;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.*;
import org.springframework.util.LinkedMultiValueMap;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** Run the same HTTP requests against embedded Tomcat and the packaged Docker image. */
abstract class PdfUploadContract {
    static final int LIMIT = 2 * 1024 * 1024;
    static final String TEXT = "JobTrail PDF marker 4917";
    static final String METADATA = "JobTrail metadata marker 6382";
    private final TestRestTemplate http = new TestRestTemplate();
    private final HttpHeaders auth = new HttpHeaders();

    abstract String baseUrl();

    @BeforeEach
    void register() {
        var response = http.postForEntity(baseUrl() + "/api/auth/register",
                new AuthRequest(UUID.randomUUID() + "@example.com", "test-password"), TokenResponse.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        auth.setBearerAuth(response.getBody().token());
    }

    private ResponseEntity<JsonNode> upload(byte[] bytes, HttpHeaders headers) {
        var parts = new LinkedMultiValueMap<String, Object>();
        parts.add("file", new ByteArrayResource(bytes) {
            @Override public String getFilename() { return "resume.pdf"; }
        });
        var request = new HttpHeaders();
        request.putAll(headers);
        request.setContentType(MediaType.MULTIPART_FORM_DATA);
        return http.postForEntity(baseUrl() + "/api/resume/extract", new HttpEntity<>(parts, request), JsonNode.class);
    }

    ResponseEntity<JsonNode> upload(byte[] bytes) {
        return upload(bytes, auth);
    }

    private ResponseEntity<JsonNode> readResume() {
        return http.exchange(baseUrl() + "/api/resume", HttpMethod.GET, new HttpEntity<>(auth), JsonNode.class);
    }

    @Test
    void extractsTextWithoutCreatingOrChangingTheResume() throws IOException {
        byte[] pdf = pdf(TEXT, 1, false, 0);
        assertThat(readResume().getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        var result = upload(pdf);
        assertThat(result.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(result.getBody().size()).isOne();
        assertThat(result.getBody().path("content").asText()).isEqualTo(TEXT);
        assertThat(readResume().getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);

        var saved = http.exchange(baseUrl() + "/api/resume", HttpMethod.PUT,
                new HttpEntity<>(new ResumeRequest("Original resume"), auth), JsonNode.class);
        assertThat(saved.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(upload(pdf).getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(readResume().getBody()).isEqualTo(saved.getBody());
    }

    @Test
    void requiresBearerToken() throws IOException {
        assertThat(upload(pdf(TEXT, 1, false, 0), new HttpHeaders()).getStatusCode())
                .isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void rejectsEmptyAndDisguisedNonPdfFiles() {
        assertThat(upload(new byte[0]).getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(upload("plain text".getBytes(StandardCharsets.UTF_8)).getStatusCode())
                .isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void enforcesTheFileLimitAtTheMultipartBoundary() throws IOException {
        // Use an uncompressed stream for padding so the xref remains near the end.
        byte[] original = pdf(TEXT, 1, false, LIMIT - 2048);
        assertThat(original.length).isBetween(LIMIT - 2048, LIMIT);
        byte[] exact = Arrays.copyOf(original, LIMIT);
        Arrays.fill(exact, original.length, exact.length, (byte) ' ');
        assertThat(upload(exact).getStatusCode()).isEqualTo(HttpStatus.OK);
        var tooBig = upload(Arrays.copyOf(exact, LIMIT + 1));
        assertThat(tooBig.getStatusCode()).isEqualTo(HttpStatus.PAYLOAD_TOO_LARGE);
        assertThat(tooBig.getBody().path("detail").asText()).contains("2 MB");
        // Exceed the 3 MiB request limit, leaving room for framing under the 10 MiB drain cap.
        var oversized = upload(Arrays.copyOf(exact, 9 * 1024 * 1024));
        assertThat(oversized.getStatusCode()).isEqualTo(HttpStatus.PAYLOAD_TOO_LARGE);
        assertThat(oversized.getBody().path("detail").asText()).contains("2 MB");
    }

    @Test
    void rejectsBlankPage() throws IOException {
        assertUnprocessable(pdf("", 1, false, 0), "No text");
    }

    @Test
    void rejectsCorruptPdf() {
        assertUnprocessable(("%PDF-1.7\n" + METADATA).getBytes(StandardCharsets.US_ASCII), "damaged");
    }

    @Test
    void rejectsPasswordProtectedPdf() throws IOException {
        assertUnprocessable(pdf(TEXT, 1, true, 0), "password");
    }

    @Test
    void enforcesPageLimit() throws IOException {
        assertThat(upload(pdf(TEXT, 15, false, 0)).getStatusCode()).isEqualTo(HttpStatus.OK);
        assertUnprocessable(pdf(TEXT, 16, false, 0), "15 pages");
    }

    @Test
    void enforcesExtractedCharacterLimit() throws IOException {
        String text = ("A".repeat(49) + "\n").repeat(399) + "B".repeat(50);
        var accepted = upload(pdf(text, 10, false, 0));
        assertThat(accepted.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(accepted.getBody().path("content").asText()).hasSize(20_000);
        assertUnprocessable(pdf(text + "C", 10, false, 0), "20000");
    }

    private void assertUnprocessable(byte[] pdf, String detail) {
        var result = upload(pdf);
        assertThat(result.getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
        assertThat(result.getBody().path("detail").asText()).contains(detail);
    }

    static byte[] pdf(String text, int pages, boolean encrypted, int padding) throws IOException {
        try (var doc = new PDDocument(); var bytes = new ByteArrayOutputStream()) {
            doc.getDocumentInformation().setTitle(METADATA);
            var font = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
            var lines = text.lines().iterator();
            for (int i = 0; i < pages; i++) {
                var page = new PDPage();
                doc.addPage(page);
                if (!lines.hasNext()) continue;
                try (var stream = new PDPageContentStream(doc, page)) {
                    stream.beginText();
                    stream.setFont(font, 10);
                    stream.setLeading(14);
                    stream.newLineAtOffset(40, 740);
                    for (int row = 0; row < 40 && lines.hasNext(); row++) {
                        stream.showText(lines.next());
                        stream.newLine();
                    }
                    stream.endText();
                }
            }
            if (padding > 0) {
                var pad = new PDStream(doc);
                try (var out = pad.createOutputStream()) {
                    out.write(new byte[padding]);
                }
                doc.getDocumentCatalog().getCOSObject().setItem(COSName.getPDFName("Padding"), pad);
            }
            if (encrypted) {
                doc.protect(new StandardProtectionPolicy("owner-password", "reader-password", new AccessPermission()));
            }
            doc.save(bytes);
            return bytes.toByteArray();
        }
    }
}
