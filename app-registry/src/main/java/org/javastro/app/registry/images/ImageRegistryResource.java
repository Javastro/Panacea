package org.javastro.app.registry.images;

import com.google.cloud.tools.jib.api.*;
import jakarta.inject.Inject;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.javastro.app.registry.registries.ImageRegistry;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.Map;
import java.util.Optional;

//curl -X POST \
//http://localhost:8081/image/upload/test-repo/minimal-test/test-tag \
//        -H "Content-Type: application/octet-stream" \
//        --data-binary @minimal-test.tar

@Path("/image")
public class ImageRegistryResource {

    @ConfigProperty(name = "registry.url") String registryUrl;
    @ConfigProperty(name = "registry.project") String registryProject;
    @ConfigProperty(name = "registry.robot.name") String registryName;
    @ConfigProperty(name = "registry.robot.secret") String registrySecret;
    @ConfigProperty(name = "registry.insecure", defaultValue = "false") boolean registryInsecure;

    @Inject
    ImageRegistry imageRegistry;

    @POST
    @Path("/{project}/{repository}/{tag}")
    @Produces(MediaType.APPLICATION_JSON)
    public Response addImage(@PathParam("project") String project,
                             @PathParam("repository") String repository,
                             @PathParam("tag") String tag,
                             @QueryParam("from") String fromImage) throws Exception {
        // 1. Push to Registry using Jib Core + Robot Account
        String targetRef = String.format("%s/%s/%s/%s:%s", registryHost(), registryProject, project, repository, tag);
        CredentialRetriever auth = () -> Optional.of(Credential.from(registryName, registrySecret));

        JibContainer container = Jib.from(RegistryImage.named(fromImage))
                .containerize(Containerizer.to(
                                RegistryImage.named(targetRef).addCredentialRetriever(auth))
                        .setAllowInsecureRegistries(registryInsecure)
                );

        // 2. Return the exact 64-char digest for Trivy scan lookup
        String fullDigest = container.getDigest().toString();
        return Response.accepted(Map.of(
                "reference", targetRef,
                "digest", fullDigest
        )).build();
    }

    @POST
    @Path("/upload/{project}/{repository}/{tag}")
    @Consumes(MediaType.APPLICATION_OCTET_STREAM)
    @Produces(MediaType.APPLICATION_JSON)
    public Response addImageUpload(@PathParam("project") String project,
                                   @PathParam("repository") String repository,
                                   @PathParam("tag") String tag,
                                   InputStream tarballStream) throws Exception {
        java.nio.file.Path tempTar = Files.createTempFile("candidate-", ".tar");
        try {
            // 1. Spool incoming HTTP stream to temp disk
            Files.copy(tarballStream, tempTar, StandardCopyOption.REPLACE_EXISTING);

            // 2. Push to Harbor using Jib Core + Robot Account
            String targetRef = String.format("%s/%s/%s/%s:%s", registryHost(), registryProject, project, repository, tag);
            CredentialRetriever auth = () -> Optional.of(Credential.from(registryName, registrySecret));

            JibContainer container = Jib.from(TarImage.at(tempTar).named("candidate"))
                    .containerize(Containerizer.to(
                            RegistryImage.named(targetRef).addCredentialRetriever(auth))
                                    .setAllowInsecureRegistries(registryInsecure)
                    );

            // 3. Return the exact 64-char digest for Trivy scan lookup
            String fullDigest = container.getDigest().toString();
            return Response.accepted(Map.of(
                    "reference", targetRef,
                    "digest", fullDigest
            )).build();

        } finally {
            // 4. Always clean up ephemeral storage
            Files.deleteIfExists(tempTar);
        }
    }

    /**
     * tool           # ExecutionDM Tool metadata (form data)
     * │
     * tool-submission/     TAR file
     * │
     * │
     * ├── Dockerfile             # Build instructions
     * │
     * └── src/
     *     ├── main.py
     *     ├── requirements.txt
     *     └── modules/
     *         └── helper.py
     *
     */

    @POST
    @Path("/upload/containerFile")
    @Consumes(MediaType.APPLICATION_OCTET_STREAM)
    @Produces(MediaType.APPLICATION_JSON)
    public Response addContainerUpload(InputStream containerFile) throws IOException {
        //TODO read the container file (Dockerfile)
        java.nio.file.Path dockerFile = Files.createTempFile("Dockerfile", "");
        try {
            // 1. Spool incoming HTTP stream to temp disk
            Files.copy(containerFile, dockerFile, StandardCopyOption.REPLACE_EXISTING);
        }
        finally {
            // 4. Always clean up ephemeral storage
            Files.deleteIfExists(dockerFile);
        }
        //TODO check the docker file
        //docker buildx build --check -f Dockerfile .
        //and/or - docker run --rm -i hadolint/hadolint < Dockerfile (requires https://github.com/hadolint/hadolint)
        //possibly add own security policies such as only allowing approaved base images in the FROM and non-root user for USER
        //TODO build validation
        //docker buildx build --file Dockerfile --tag test-image:validation --load .
        //TODO build the docker file via UWS
        //TODO make the UWS docker file build result available to the user
        //TODO push the image to the registry (staging)
        //Do we need to keep the dockerfile somewhere?
        //TODO also accept the Tool definition to be uploaded to the database once the image has built and pushed to the registry
        return Response.accepted().build();
    }

    //http://localhost:8081/image/test-repo/busybox/test-tag?from=busybox:latest (POST)
    //<harbor url>/api/v2.0/projects/library/repositories
    //curl -s http://localhost:5000/v2/test-staging/test-repo/busybox/tags/list | jq .
    //docker pull localhost:5000/test-staging/test-repo/busybox:<actual-tag>

    @GET
    @Path("/{project}")
    public Response getProjectImages(@PathParam("project") String project) {
        return Response.ok(
                imageRegistry.getRepositories(project)
        ).build();
    }

    //Do we need to add a delete method? will a PUT method be used as it will replace an image already in use?

    private String registryHost() {
        return registryUrl
                .replaceFirst("^https?://", "")
                .replaceFirst("/$", "");
    }
}
