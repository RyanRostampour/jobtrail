package dev.jobtrail.resume;

import jakarta.servlet.MultipartConfigElement;
import org.apache.coyote.http11.AbstractHttp11Protocol;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.web.embedded.tomcat.TomcatWebServer;
import org.springframework.boot.web.servlet.context.ServletWebServerApplicationContext;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.SpyBean;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;

// Load production multipart configuration first, then overlay the H2 test settings.
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "spring.config.location=file:./src/main/resources/application.yml,classpath:/application.yml")
class PdfUploadTest extends PdfUploadContract {
    @LocalServerPort int port;
    @Autowired MultipartConfigElement multipart;
    @SpyBean PdfTextExtractor extractor;
    @TempDir static Path uploadDirectory;

    @DynamicPropertySource
    static void isolateUploads(DynamicPropertyRegistry registry) {
        registry.add("spring.servlet.multipart.location", () -> uploadDirectory.toString());
    }

    @Override String baseUrl() { return "http://127.0.0.1:" + port; }

    @Test
    void boundsRejectedBodyDraining(@Autowired ServletWebServerApplicationContext context) {
        var server = (TomcatWebServer) context.getWebServer();
        var protocol = (AbstractHttp11Protocol<?>) server.getTomcat().getConnector().getProtocolHandler();
        assertThat(protocol.getMaxSwallowSize()).isEqualTo(10 * 1024 * 1024);
    }

    @Test
    void keepsAllMultipartPartsInMemoryUntilTheRequestLimit() throws IOException {
        assertThat(multipart.getMaxFileSize()).isEqualTo(LIMIT);
        assertThat(multipart.getMaxRequestSize()).isEqualTo(3L * 1024 * 1024);
        assertThat((long) multipart.getFileSizeThreshold()).isGreaterThanOrEqualTo(multipart.getMaxRequestSize());
        // Tomcat removes temporary parts at request completion. Inspect them during extraction.
        var directoryEmpty = new AtomicBoolean();
        doAnswer(call -> {
            try (var files = Files.list(uploadDirectory)) {
                directoryEmpty.set(files.findAny().isEmpty());
            }
            return call.callRealMethod();
        }).when(extractor).extract(any(MultipartFile.class));
        assertThat(upload(pdf(TEXT, 1, false, LIMIT - 2048)).getStatusCode().value()).isEqualTo(200);
        assertThat(directoryEmpty.get()).isTrue();
    }

    @Test
    @ExtendWith(OutputCaptureExtension.class)
    void logsNeitherDocumentMarkersNorExtractedText(CapturedOutput output) throws IOException {
        assertThat(LoggerFactory.getLogger("org.apache.pdfbox").isErrorEnabled()).isFalse();
        assertThat(LoggerFactory.getLogger("org.apache.fontbox").isErrorEnabled()).isFalse();
        assertThat(upload(pdf(TEXT, 1, false, 0)).getStatusCode().value()).isEqualTo(200);
        assertThat(upload(("%PDF-1.7\n" + METADATA).getBytes(StandardCharsets.US_ASCII))
                .getStatusCode().value()).isEqualTo(422);
        assertThat(output.getAll()).doesNotContain(TEXT, METADATA);
    }
}
