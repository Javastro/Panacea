package org.javastro.app.registry.registries;

import io.quarkus.arc.profile.IfBuildProfile;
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

@ApplicationScoped
//@IfBuildProfile("prod")
public class HarborImageRegistry implements ImageRegistry {

    @ConfigProperty(name = "registry.url") String registryUrl;
    @ConfigProperty(name = "registry.project") String registryProject;
    @ConfigProperty(name = "registry.robot.name") String registryName;
    @ConfigProperty(name = "registry.robot.secret") String registrySecret;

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
                .path("/api/v2.0/projects/" + project + "/repositories")
                .queryParam("page_size", 100)
                .request(MediaType.APPLICATION_JSON)
                .header(HttpHeaders.AUTHORIZATION, authorizationHeader())
                .get()) {

            if (response.getStatus() != Response.Status.OK.getStatusCode()) {
                throw new WebApplicationException(
                        "Failed to retrieve Harbor repositories for project '%s': HTTP %d"
                                .formatted(registryProject, response.getStatus()),
                        response.getStatus()
                );
            }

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
    }

    private String stripProjectPrefix(String repository, String project) {
        String projectPrefix = project + "/";
        if (repository.startsWith(projectPrefix)) {
            return repository.substring(projectPrefix.length());
        }

        return repository;
    }

    private List<HarborArtifact> getTaggedArtifacts(String project, String repository) {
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

    private String authorizationHeader() {
        String credentials = registryName + ":" + registrySecret;
        return "Basic " + Base64.getEncoder().encodeToString(credentials.getBytes(StandardCharsets.UTF_8));
    }

    private String encodeRepository(String repository) {
        return repository.replace("/", "%252F");
    }

    private String registryHost() {
        return registryUrl
                .replaceFirst("^https?://", "")
                .replaceFirst("/$", "");
    }

    private record HarborRepository(String name) {
    }

    private record HarborArtifact(List<HarborTag> tags) {
    }

    private record HarborTag(String name) {
    }
}