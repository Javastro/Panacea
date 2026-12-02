plugins {
    id("org.javastro.build.module.quarkus-app")
}

dependencies {
    implementation(project(":common"))
    implementation("io.quarkus:quarkus-rest-client-jackson")
    implementation("io.quarkus:quarkus-oidc")

    implementation("io.quarkus:quarkus-hibernate-orm")
    implementation("io.quarkus:quarkus-jdbc-postgresql")

    implementation("commons-beanutils:commons-beanutils:1.11.0")

    //Authentication
    implementation("org.javastro.ivoa.core.quarkus:quarkus-aai:0.1.0")
    implementation("io.quarkus:quarkus-oidc")
    testImplementation("io.quarkus:quarkus-test-security")

    //Required for mock OCI registry
  //  implementation("io.quarkus:quarkus-test-common:3.4.0.Final")
  //  implementation("org.testcontainers:testcontainers:1.19.0")
    implementation("com.google.cloud.tools:jib-core:0.32.0")

}
