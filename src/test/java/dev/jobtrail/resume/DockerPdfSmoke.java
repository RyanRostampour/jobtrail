package dev.jobtrail.resume;

/** Selected explicitly in CI after Compose starts the production image. */
class DockerPdfSmoke extends PdfUploadContract {
    @Override String baseUrl() { return "http://127.0.0.1:8080"; }
}
