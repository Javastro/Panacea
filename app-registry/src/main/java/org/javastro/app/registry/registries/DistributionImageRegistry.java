package org.javastro.app.registry.registries;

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

import java.util.List;

/**
 * Image registry implementation used outside the production build profile (intended for dev/test initially).
 *
 * Retrieves repository and tag information from a Docker Registry HTTP API v2
 * compatible registry. Repository names are filtered by the configured registry
 * project namespace and the supplied project name, then expanded into fully
 * qualified image references in the form registry-host/repository:tag.
 *
 * This implementation queries the registry catalog endpoint and, for each
 * matching repository, queries the tags endpoint. Missing tag lists are treated
 * as empty. Non-successful registry responses result in a
 * {@link WebApplicationException}.
 *
 * @see ImageRegistry
 * @see <a href="https://docs.docker.com/registry/spec/api/">Docker Registry HTTP API v2</a>
 */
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
                        "Failed to retrieve registry catalogue: HTTP " + response.getStatus(),
                        response.getStatus()
                );
            }

            String prefix = registryProject + "/" + project + "/";

            RepositoryCatalog catalog = response.readEntity(RepositoryCatalog.class);

            return catalog.repositories().stream()
                    .filter(repository -> repository.startsWith(prefix))
                    .flatMap(repository -> getTags(repository).stream()
                            .map(tag -> "%s/%s:%s".formatted(registryHost(), repository, tag)))
                    .toList();
        }
    }

    /**
     * Retrieves the tags associated with the specified repository from the container registry.
     *
     * Returns an empty list when the repository is not found or when the registry response
     * contains no tag data. Throws a WebApplicationException if the registry returns any
     * non-success status other than not found.
     *
     * @param repository the repository name or path whose tags should be retrieved
     * @return the list of tag names associated with the repository, or an empty list if none are available
     */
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

            RepositoryTags tags = response.readEntity(RepositoryTags.class);
            return tags.tags() == null ? List.of() : tags.tags();
        }
    }

    /**
     * Returns the registry host portion of the configured registry URL by removing
     * any HTTP or HTTPS scheme prefix and a trailing slash, if present.
     *
     * @return the normalised registry host without a protocol scheme or trailing slash
     */
    private String registryHost() {
        return registryUrl
                .replaceFirst("^https?://", "")
                .replaceFirst("/$", "");
    }

    /**
     * Represents the response body returned by a container registry catalog request.
     *
     * The catalog contains the repository names reported by the registry and is used
     * to filter repositories belonging to the configured registry project and
     * requested application project.
     */
    private record RepositoryCatalog(List<String> repositories) {
    }

    /**
     * Represents the response returned by a container registry tag listing endpoint.
     *
     * Contains the repository identifier reported by the registry and the tag names
     * currently associated with that repository. Used when deserializing registry
     * responses before converting missing or absent tag data to an empty result.
     */
    private record RepositoryTags(String name, List<String> tags) {
    }
}
 