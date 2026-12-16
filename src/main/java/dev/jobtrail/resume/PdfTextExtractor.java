package dev.jobtrail.resume;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

/**
 * Pulls plain text out of an uploaded PDF. Everything happens in memory: the upload is never written to disk
 * or stored, and neither the file contents nor the extracted text are logged.
 */
@Component
public class PdfTextExtractor {

    static final int MAX_CHARS = 20_000;
    static final int MAX_PAGES = 15;

    public String extract(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new ResumeUploadException(HttpStatus.BAD_REQUEST, "The file is empty.");
        }
        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException e) {
            throw new ResumeUploadException(HttpStatus.BAD_REQUEST, "The file could not be read.");
        }
        if (!looksLikePdf(bytes)) {
            throw new ResumeUploadException(HttpStatus.BAD_REQUEST, "Only PDF files are supported.");
        }

        String text;
        try (PDDocument document = Loader.loadPDF(bytes)) {
            if (document.getNumberOfPages() > MAX_PAGES) {
                throw new ResumeUploadException(HttpStatus.UNPROCESSABLE_ENTITY,
                        "The PDF has more than " + MAX_PAGES + " pages. Upload just your resume.");
            }
            text = new PDFTextStripper().getText(document);
        } catch (IOException e) {
            // Covers corrupt files and password-protected ones (InvalidPasswordException is an IOException).
            throw new ResumeUploadException(HttpStatus.UNPROCESSABLE_ENTITY,
                    "The PDF could not be read. It may be damaged or password protected.");
        }

        String cleaned = tidy(text);
        if (cleaned.isEmpty()) {
            throw new ResumeUploadException(HttpStatus.UNPROCESSABLE_ENTITY,
                    "No text was found in this PDF. It may be a scan. Paste your resume text instead.");
        }
        if (cleaned.length() > MAX_CHARS) {
            throw new ResumeUploadException(HttpStatus.UNPROCESSABLE_ENTITY,
                    "The PDF text is longer than " + MAX_CHARS + " characters. Paste a shorter version instead.");
        }
        return cleaned;
    }

    private static boolean looksLikePdf(byte[] bytes) {
        // Real PDFs start with "%PDF-" (some writers put a little junk before it, so look near the start).
        int limit = Math.min(bytes.length, 1024);
        String head = new String(bytes, 0, limit, StandardCharsets.ISO_8859_1);
        return head.contains("%PDF-");
    }

    /** Normalizes line endings, drops control characters and collapses runs of blank lines. */
    static String tidy(String raw) {
        return raw.replace("\r\n", "\n").replace('\r', '\n')
                .replaceAll("[\\p{Cntrl}&&[^\\n\\t]]", "")
                .replaceAll("[ \\t]+\\n", "\n")
                .replaceAll("\\n{3,}", "\n\n")
                .strip();
    }
}
