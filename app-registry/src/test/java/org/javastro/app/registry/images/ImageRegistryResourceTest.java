package org.javastro.app.registry.images;

import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;

import static io.restassured.RestAssured.given;
import static org.hamcrest.CoreMatchers.is;
import static org.hamcrest.CoreMatchers.notNullValue;

@QuarkusTest
public class ImageRegistryResourceTest {

    @Test
    @Disabled("Requires a real registry or a complex mock of Jib static methods")
    public void testAddImage() {
        given()
                .when()
                .queryParam("from", "busybox:latest")
                .post("/image/test-repo/test-tag")
                .then()
                .statusCode(202)
                .body("reference", is(notNullValue()))
                .body("digest", is(notNullValue()));
    }

    @Test
    @Disabled("Requires a valid OCI tarball and a real registry")
    public void testAddImageUpload() {
        byte[] dummyTarball = "dummy tarball content".getBytes();
        
        given()
                .contentType(ContentType.BINARY)
                .body(new ByteArrayInputStream(dummyTarball))
                .when()
                .post("/image/upload/test-repo/test-tag")
                .then()
                .statusCode(202)
                .body("reference", is(notNullValue()))
                .body("digest", is(notNullValue()));
    }
}
