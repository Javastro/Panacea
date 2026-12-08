package org.javastro.app.registry.images;

//https://hub.docker.com/_/registry

import io.quarkus.arc.profile.UnlessBuildProfile;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.client.Client;
import jakarta.ws.rs.client.ClientBuilder;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.eclipse.microprofile.config.inject.ConfigProperty;

import java.util.ArrayList;
import java.util.List;

@ApplicationScoped
@UnlessBuildProfile("prod")
public class DistributionImageRegistry implements ImageRegistry {

    @ConfigProperty(name = "registry.url") String registryUrl;
    @ConfigProperty(name = "registry.project") String registryProject;

    private Client client;

    @PostConstruct
    void init() {
        client = ClientBuilder.newClient();
    }

    @PreDestroy
    void close() {
        client.close();
    }

    @Override
    public List<String> getRepositories(String project) {
        try (Response response = client.target(registryUrl)
                .path("/v2/_catalog")
                .request(MediaType.APPLICATION_JSON)
                .get()) {

            if (response.getStatus() != Response.Status.OK.getStatusCode()) {
                throw new WebApplicationException(
                        "Failed to retrieve registry catalogue: HTTP "
                                + response.getStatus(),
                        response.getStatus()
                );
            }

            RepositoryCatalog catalog = response.readEntity(RepositoryCatalog.class);

            String prefix = registryProject + "/" + project + "/";
            List<String> imageReferences = new ArrayList<>();

            for (String repository : catalog.repositories()) {
                if (!repository.startsWith(prefix)) {
                    continue;
                }

                for (String tag : getTags(repository)) {
                    imageReferences.add("%s/%s:%s".formatted(registryHost(), repository, tag));
                }
            }

            return imageReferences;
        }
    }

    private List<String> getTags(String repository) {
        try (Response response = client.target(registryUrl)
                .path("/v2/" + repository + "/tags/list")
                .request(MediaType.APPLICATION_JSON)
                .get()) {

            if (response.getStatus() == Response.Status.NOT_FOUND.getStatusCode()) {
                return List.of();
            }

            if (response.getStatus() != Response.Status.OK.getStatusCode()) {
                throw new WebApplicationException(
                        "Failed to retrieve tags for repository '%s': HTTP %d"
                                .formatted(repository, response.getStatus()),
                        response.getStatus()
                );
            }

            RepositoryTags repositoryTags = response.readEntity(RepositoryTags.class);

            if (repositoryTags.tags() == null) {
                return List.of();
            }

            return repositoryTags.tags();
        }
    }

    private String registryHost() {
        return registryUrl
                .replaceFirst("^https?://", "")
                .replaceFirst("/$", "");
    }

    private record RepositoryCatalog(List<String> repositories) {
    }

    private record RepositoryTags(String name, List<String> tags) {
    }
}
 