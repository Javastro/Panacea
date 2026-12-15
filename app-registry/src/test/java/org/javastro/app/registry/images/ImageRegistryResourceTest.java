package org.javastro.app.registry.images;

import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static io.restassured.RestAssured.given;
import static org.hamcrest.CoreMatchers.is;
import static org.hamcrest.CoreMatchers.notNullValue;

/**
 * Quarkus integration test for image registry endpoints.
 *
 * Verifies that images can be added to the registry API either by importing an
 * existing image reference or by uploading an OCI image tarball. The tests assert
 * that accepted registry operations return image metadata, including a registry
 * reference and digest.
 */
@QuarkusTest
public class ImageRegistryResourceTest {

    @ConfigProperty(name = "registry.project") String registryProject;

    /**
     * Verifies that an image can be added to the registry by importing an existing
     * image reference from an external registry, such as Docker Hub.
     *
     * The test submits a request to add the busybox:latest image under the specified
     * repository, image name, and tag, then asserts that the registry accepts the
     * operation and returns non-null image metadata, including a reference and digest.
     */
    @Test
    public void testAddImage() {
        given()
                .when()
                .queryParam("from", "busybox:latest")
                .post("/image/test-repo/busybox/test-tag")
                .then()
                .statusCode(202)
                .body("reference", is(notNullValue()))
                .body("digest", is(notNullValue()));
    }

    /**
     * Verifies that an OCI image tarball can be uploaded to the registry.
     *
     * The test reads the bundled tiny-vuln.tar resource, uploads it as binary
     * content to the image upload endpoint under the specified repository, image
     * name, and tag, then asserts that the registry accepts the operation and
     * returns non-null image metadata, including a reference and digest.
     *
     * @throws IOException if the test image tarball cannot be read from the test resources
     */
    @Test
    public void testAddImageUpload() throws IOException {
        byte[] tarball = Files.readAllBytes(Path.of("src/test/resources/tiny-vuln.tar"));
        
        given()
                .contentType(ContentType.BINARY)
                .body(new ByteArrayInputStream(tarball))
                .when()
                .post("/image/upload/test-repo/minimal-test/test-tag")
                .then()
                .statusCode(202)
                .body("reference", is(notNullValue()))
                .body("digest", is(notNullValue()));
    }
}
