package org.javastro.app.registry.registries;

import java.util.List;

/**
 * Provides access to container image registry data.
 *
 * Implementations resolve repository or image reference information associated
 * with a project from a backing registry service. The concrete implementation
 * determines how project names are mapped to registry namespaces and how returned
 * entries are formatted.
 */
public interface ImageRegistry {

    List<String> getRepositories(String project);

}