package org.javastro.app.registry.scanner;

import jakarta.enterprise.context.ApplicationScoped;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.TimeUnit;


@ApplicationScoped
public class LocalScanner {

    public String scan(String image) throws Exception {

        Path output = Files.createTempFile("trivy-", ".json");
        Path error = Files.createTempFile("trivy-", ".log");

        try {
            ProcessBuilder builder = new ProcessBuilder(
                    "docker", "exec",
                    "quarkus-trivy-client",
                    "trivy", "image",
                    "--server", "http://quarkus-trivy-server:4954",
                    "--scanners", "vuln",
                    "--insecure",
                    "--format", "json",
                    image
            );

            builder.redirectOutput(output.toFile());
            builder.redirectError(error.toFile());

            Process process = builder.start();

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
}
