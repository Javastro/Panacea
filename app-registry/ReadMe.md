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