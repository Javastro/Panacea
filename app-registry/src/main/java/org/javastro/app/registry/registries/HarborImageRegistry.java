package org.javastro.app.registry.registries;

import io.quarkus.arc.profile.IfBuildProfile;
import jakarta.enterprise.context.ApplicationScoped;

import java.util.List;

@ApplicationScoped
@IfBuildProfile("prod")
public class HarborImageRegistry implements ImageRegistry {

    @Override
    public List<String> getRepositories(String project) {
        // Call Harbor API
        // /api/v2.0/projects/{project}/repositories
        return new java.util.ArrayList<>();
    }
}