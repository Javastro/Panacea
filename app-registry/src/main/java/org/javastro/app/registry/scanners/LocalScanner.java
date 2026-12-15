package org.javastro.app.registry.scanners;

import jakarta.enterprise.context.ApplicationScoped;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.jspecify.annotations.NonNull;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.TimeUnit;

/**
 * Application-scoped image scanner implementation that invokes Trivy through the
 * local Docker environment.
 *
 * The scanner executes Trivy inside the configured client container, delegates
 * scanning to the configured Trivy server, and returns the scanner output in JSON
 * format. Only vulnerability scanning is requested. Process output and error
 * streams are written to temporary files that are removed after the scan
 * completes.
 */
@ApplicationScoped
public class LocalScanner implements ImageScanner {

    @ConfigProperty(name = "registry.trivy-server-url")
    String trivyUrl;

    public String scan(String image) throws Exception {

        Path output = Files.createTempFile("trivy-", ".json");
        Path error = Files.createTempFile("trivy-", ".log");

        try {
            final Process process = getProcess(image, output, error);

            if (!process.waitFor(2, TimeUnit.MINUTES)) {
                process.destroyForcibly();
                process.waitFor();
                throw new RuntimeException("Trivy scan timed out");
            }

            String errors = Files.readString(error);

            if (process.exitValue() != 0) {
                throw new RuntimeException("Trivy scan failed: " + errors);
            }

            return Files.readString(output);

        } finally {
            Files.deleteIfExists(output);
            Files.deleteIfExists(error);
        }
    }

    /**
     * Starts a Docker process that executes Trivy against the specified container image.
     *
     * @param image the container image name or reference to scan
     * @param output the file path where the Trivy JSON output is written
     * @param error the file path where the Trivy error output is written
     * @return the started process used to run the Trivy scan
     * @throws IOException if the process cannot be started or output redirection cannot be configured
     */
    private @NonNull Process getProcess(String image, Path output, Path error) throws IOException {
        ProcessBuilder builder = new ProcessBuilder(
                "docker", "exec",
                "quarkus-trivy-client",
                "trivy", "image",
                "--server", trivyUrl,
                "--scanners", "vuln",
                "--insecure",
                "--format", "json",
                image
        );

        builder.redirectOutput(output.toFile());
        builder.redirectError(error.toFile());

        return builder.start();
    }
}
