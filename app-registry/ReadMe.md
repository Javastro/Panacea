Application-Registry
====================

Details of tools that can be used to perform executable operations.


### Modifications

*application.properties*
```
# Modify values to the groups that need to be in the JWT
resource.roles.view=ivoa/app-registry/viewer,ivoa/app-registry/maintainer,ivoa/app-registry/admin
resource.roles.edit=ivoa/app-registry/maintainer,ivoa/app-registry/admin

# Enable/disable security (can be split over dev/test/prod)
security.roles.enabled=false
```

### Image Registry

The app-registry starts a local image registry (https://hub.docker.com/_/registry) for testing purposes. The registry is configured to use a robot account for authentication. The robot account credentials are stored in the application.properties file and are injected into the ImageRegistryResource class using the @ConfigProperty annotation.

```shell
# TAR an image to prepare for upload
docker save busybox:latest -o /tmp/busybox.tar

# Upload the image to the registry /image/upload/{repo}/{tag}
curl -i -X POST "http://localhost:8081/image/upload/busybox/v1" -H "Content-Type: application/octet-stream" --data-binary "@/tmp/busybox.tar"
 
#Check the image is in the registry
curl -s http://localhost:5000/v2/test-staging/busybox/manifests/<sha256 value> | head -c 200
```

Trivy is used to scan the images in the registry.
```shell
# Use the trivy docker image to scan the image (only deployed in dev mode)
docker exec quarkus-devservices-app-registry-trivy-1   trivy image --server http://localhost:4954 --insecure --scanners vuln --format json   local-registry:5000/test-staging/busybox@sha256:9a5d80e1f1578af053decdcff56064d3f5f7f38ee748405f0632834acf416cdf
```