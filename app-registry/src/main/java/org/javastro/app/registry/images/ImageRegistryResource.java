package org.javastro.app.registry.images;

import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;

@Path("/image")
public class ImageRegistryResource {

    //One for existing images, one for new images
    @POST
    public void addImage() {
        // Implementation for adding an image to the registry
    }

    @POST
    @Path("/upload")
    public void addImageUpload() {
        // Implementation for adding an image to the registry
    }

    //Do we need to add a delete method? will a PUT method be used as it will replace an image already in use?
}
