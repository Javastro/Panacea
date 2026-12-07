package org.javastro.app.registry.images;

import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static io.restassured.RestAssured.given;
import static org.hamcrest.CoreMatchers.is;
import static org.hamcrest.CoreMatchers.notNullValue;

@QuarkusTest
public class ImageRegistryResourceTest {

    @ConfigProperty(name = "registry.project") String registryProject;

    @Test
  //  @Disabled("Requires a real registry or a complex mock of Jib static methods")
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

    @Test
 //   @Disabled("Requires a valid OCI tarball and a real registry")
    public void testAddImageUpload() throws IOException {
        byte[] tarball = Files.readAllBytes(Path.of("src/test/resources/minimal-test.tar"));
        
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
