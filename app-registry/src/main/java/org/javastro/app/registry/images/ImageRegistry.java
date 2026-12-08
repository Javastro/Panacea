package org.javastro.app.registry.images;

import java.util.List;

public interface ImageRegistry {

    List<String> getRepositories(String project);

}