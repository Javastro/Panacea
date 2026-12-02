package org.javastro.app.registry.images;

import com.google.cloud.tools.jib.api.*;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.eclipse.microprofile.config.inject.ConfigProperty;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.Map;
import java.util.Optional;

@Path("/image")
public class ImageRegistryResource {

    @ConfigProperty(name = "harbor.url") String harborUrl;
    @ConfigProperty(name = "harbor.project") String harborProject;
    @ConfigProperty(name = "harbor.robot.name") String robotName;
    @ConfigProperty(name = "harbor.robot.secret") String robotSecret;
    @ConfigProperty(name = "harbor.insecure", defaultValue = "false")
    boolean harborInsecure;


    //One for existing images, one for new images
    @POST
    public void addImage() {
        // Implementation for adding an image to the registry
    }

    @POST
    @Path("/upload/{repo}/{tag}")
    @Consumes(MediaType.APPLICATION_OCTET_STREAM)
    @Produces(MediaType.APPLICATION_JSON)
    public Response addImageUpload(@PathParam("repo") String repo,
                                   @PathParam("tag") String tag,
                                   InputStream tarballStream) throws Exception {
        java.nio.file.Path tempTar = Files.createTempFile("candidate-", ".tar");
        try {
            // 1. Spool incoming HTTP stream to temp disk
            Files.copy(tarballStream, tempTar, StandardCopyOption.REPLACE_EXISTING);

            // 2. Push to Harbor using Jib Core + Robot Account
            String targetRef = String.format("%s/%s/%s:%s", harborUrl, harborProject, repo, tag);
            CredentialRetriever auth = () -> Optional.of(Credential.from(robotName, robotSecret));

            JibContainer container = Jib.from(TarImage.at(tempTar).named("candidate"))
                    .containerize(Containerizer.to(
                            RegistryImage.named(targetRef).addCredentialRetriever(auth))
                                    .setAllowInsecureRegistries(harborInsecure)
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

    //Do we need to add a delete method? will a PUT method be used as it will replace an image already in use?
}
