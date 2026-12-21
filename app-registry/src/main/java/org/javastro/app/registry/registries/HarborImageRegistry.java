package org.javastro.app.registry.registries;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.client.Client;
import jakarta.ws.rs.client.ClientBuilder;
import jakarta.ws.rs.core.HttpHeaders;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.eclipse.microprofile.config.inject.ConfigProperty;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;

/**
 * Harbor-backed implementation of {@link ImageRegistry}.
 *
 * Resolves tagged container images from a Harbor registry by querying the Harbor
 * API for repositories in a project and then retrieving tagged artifacts for
 * each repository. Returned entries are formatted as fully qualified image
 * references using the configured registry host, requested project, repository
 * name, and tag name.
 *
 * The registry connection and authentication details are provided through
 * configuration. Authentication is performed with an HTTP Basic authorisation
 * header built from the configured Harbor robot account credentials.
 *
 * Repository names returned by Harbor are expected to include the project
 * namespace. The project prefix is removed before the artifact lookup and restored
 * when composing the final image reference.
 *
 * @see ImageRegistry
 */
@ApplicationScoped
//@IfBuildProfile("prod")
public class HarborImageRegistry implements ImageRegistry {

    @ConfigProperty(name = "registry.url") String registryUrl;
    @ConfigProperty(name = "registry.project") String registryProject;
    @ConfigProperty(name = "registry.robot.name") String robotName;
    @ConfigProperty(name = "registry.robot.secret") String robotSecret;

    private Client client;

    @PostConstruct
    void init() {
        client = ClientBuilder.newClient();
    }

    @PreDestroy
    void close() {
        client.close();
    }

    /**
     * Retrieves the repository names available for the specified Harbor project.
     *
     * @param project the Harbor project whose repositories should be retrieved
     * @return a list of repository names in the project, such as "localhost:8081/library/postgres-pgsphere14:latest"
     * @throws WebApplicationException if the repositories cannot be retrieved from Harbor
     */
    @Override
    public List<String> getRepositories(String project) throws WebApplicationException{
        //Two phase request, gets the repositories and then gets the artifacts for each repository to get the tags
        try (Response response = getRepositoriesResponse(project)) {
            return getRepositoriesFromResponse(response, project);
        }
    }

    /**
     * Retrieves the raw Harbor repositories response for the specified project.
     *
     * @param project the Harbor project whose repositories should be requested
     * @return the Harbor API response containing repository entries for the project
     * @throws WebApplicationException if Harbor does not return a successful response
     */
    private Response getRepositoriesResponse(String project) throws WebApplicationException{
        Response response = client.target(registryUrl)
                .path("/api/v2.0/projects/" + project + "/repositories")
                .queryParam("page_size", 100)
                .request(MediaType.APPLICATION_JSON)
                .header(HttpHeaders.AUTHORIZATION, authorizationHeader())
                .get();

        if (response.getStatus() != Response.Status.OK.getStatusCode()) {
            throw new WebApplicationException(
                    "Failed to retrieve Harbor repositories for project '%s': HTTP %d"
                            .formatted(registryProject, response.getStatus()),
                    response.getStatus()
            );
        }
        return response;
    }

    /**
     * Extracts repository names from the Harbor response for the specified project.
     *
     * @param response the response containing Harbor repository entries
     * @param project the Harbor project used to filter and normalise repository names
     * @return a list of repository names that belong to the project. In the format "localhost:8081/library/postgres-pgsphere14:latest"
     */
    private List<String> getRepositoriesFromResponse(Response response, String project) {
        List<HarborRepository> repositories = response.readEntity(
                new jakarta.ws.rs.core.GenericType<>() {
                }
        );

        String repositoryPrefix = project + "/";

        return repositories.stream()
                .map(HarborRepository::name)
                .filter(repository -> repository != null && !repository.isBlank())
                .filter(repository -> repository.startsWith(repositoryPrefix))
                .map(repository -> stripProjectPrefix(repository, project))
                .flatMap(repository -> getTaggedArtifacts(project, repository).stream()
                        .flatMap(artifact -> artifact.tags().stream()
                                .map(tag -> "%s/%s/%s:%s".formatted(
                                        registryHost(),
                                        project,
                                        repository,
                                        tag.name()
                                ))))
                .toList();
    }

    /**
     * Removes the specified project prefix from a repository name when present.
     *
     * @param repository the repository name that may begin with the project prefix
     * @param project the project name to remove from the beginning of the repository name
     * @return the repository name without the project prefix, or the original repository name if the prefix is not present
     */
    private String stripProjectPrefix(String repository, String project) {
        String projectPrefix = project + "/";
        if (repository.startsWith(projectPrefix)) {
            return repository.substring(projectPrefix.length());
        }

        return repository;
    }

    /**
     * Retrieves tagged artifacts for the specified Harbor repository.
     *
     * @param project the Harbor project that contains the repository
     * @param repository the repository whose artifacts should be retrieved
     * @return a list of artifacts that have at least one tag, or an empty list if the repository is not found
     * @throws WebApplicationException if Harbor returns a non-successful response other than not found
     */
    private List<HarborArtifact> getTaggedArtifacts(String project, String repository) throws WebApplicationException {
        try (Response response = client.target(registryUrl)
                .path("/api/v2.0/projects/" + project + "/repositories/" + encodeRepository(repository) + "/artifacts")
                .queryParam("with_tag", true)
                .queryParam("page_size", 100)
                .request(MediaType.APPLICATION_JSON)
                .header(HttpHeaders.AUTHORIZATION, authorizationHeader())
                .get()) {

            if (response.getStatus() == Response.Status.NOT_FOUND.getStatusCode()) {
                return List.of();
            }

            if (response.getStatus() != Response.Status.OK.getStatusCode()) {
                throw new WebApplicationException(
                        "Failed to retrieve Harbor artifacts for project '%s', repository '%s': HTTP %d"
                                .formatted(project, repository, response.getStatus()),
                        response.getStatus()
                );
            }

            List<HarborArtifact> artifacts = response.readEntity(
                    new jakarta.ws.rs.core.GenericType<>() {
                    }
            );

            return artifacts.stream()
                    .filter(artifact -> artifact.tags() != null && !artifact.tags().isEmpty())
                    .toList();
        }
    }

    /**
     * Creates the HTTP Basic authorisation header value for authenticating Harbor API requests.
     *
     * @return the authorisation header value containing the Base64-encoded robot credentials
     */
    private String authorizationHeader() {
        String credentials = robotName + ":" + robotSecret;
        return "Basic " + Base64.getEncoder().encodeToString(credentials.getBytes(StandardCharsets.UTF_8));
    }

    /**
     * Encodes a repository name for use in Harbor API paths by replacing repository
     * path separators with the double-encoded slash sequence expected by Harbor.
     *
     * @param repository the repository name to encode
     * @return the encoded repository name
     */
    private String encodeRepository(String repository) {
        return repository.replace("/", "%252F");
    }

    /**
     * Returns the configured registry URL normalised to its host form by removing
     * any HTTP or HTTPS scheme prefix and a trailing slash, if present.
     *
     * @return the normalized registry host derived from the configured registry URL
     */
    private String registryHost() {
        return registryUrl
                .replaceFirst("^https?://", "")
                .replaceFirst("/$", "");
    }

    //----------------------------------------- Response records -----------------------------------------------
    private record HarborRepository(String name) {
    }

    private record HarborArtifact(List<HarborTag> tags) {
    }

    private record HarborTag(String name) {
    }
}