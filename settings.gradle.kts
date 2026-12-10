pluginManagement {
    repositories {
        mavenLocal()
        mavenCentral()
        gradlePluginPortal()
    }
}

// GBL-014 — the publication channel is a build property, never a branch.
val publicationChannel = providers.gradleProperty("channel").getOrElse("central")

if (publicationChannel == "jitpack") {
    // CNV-16 — JitPack mirror for the `education.cccp.build.*` conventions and
    // the product plugin (JitPack does not serve the plugin marker at the
    // plugin-id group; resolve the module explicitly).
    pluginManagement.repositories.maven("https://jitpack.io")
    pluginManagement.resolutionStrategy.eachPlugin {
        if (requested.id.id.startsWith("education.cccp.build.")) {
            useModule("com.github.cccp-education.conventions-gradle:conventions-plugin:0.0.19")
        }
        if (requested.id.id == "education.cccp.image") {
            useModule("com.github.cccp-education.image-gradle:image-plugin:${requested.version}")
        }
    }
}

rootProject.name = "image-gradle"

if (publicationChannel == "jitpack") {
    dependencyResolutionManagement.repositories.maven("https://jitpack.io")
}
