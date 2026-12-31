import build.workspace.WorkspaceCatalogCoordinates

plugins {
    alias(libs.plugins.kotlin.serialization)
    id("com.gradle.plugin-publish") version libs.versions.plugin.publish
    id("education.cccp.build.gradle-plugin")
    id("education.cccp.build.publishing")
    id("education.cccp.build.lint")
    id("education.cccp.build.functional-test")
    id("education.cccp.build.cucumber")
    id("education.cccp.build.quality")
    // CNV-HYG-3 — engineering hygiene convention resolved from the conventions
    // source tree (see `settings.gradle.kts` source substitution).
    id("education.cccp.build.hygiene")
}

// CNV-HYG-3 — `image-plugin/` is the Gradle build directory while the git
// repository root holds `.github/` and `CHANGELOG.md`.
hygieneConventions {
    actionsPinned {
        enabled = true
        rootDir = rootProject.projectDir.parentFile
    }
    changelog {
        enabled = true
        file = "../CHANGELOG.md"
    }
    evals {
        enabled = true
    }
}

group = "education.cccp"
version = "0.0.2"

// PINS-BOM-5 — channel-aware workspace-bom platform derived from the `ws` catalogue.
val workspaceBomPlatform: String =
    WorkspaceCatalogCoordinates.workspaceBomNotation(
        providers.gradleProperty("channel").getOrElse("central"),
        ws.versions.workspace.bom
            .get(),
    )

dependencies {
    compileOnly(platform(workspaceBomPlatform))
    testImplementation(platform(workspaceBomPlatform))

    implementation(libs.kotlin.gradle.plugin)
    implementation(libs.kotlinx.serialization.json)
}

gradlePlugin {
    website.set("https://github.com/cccp-education/image-gradle")
    vcsUrl.set("https://github.com/cccp-education/image-gradle.git")
    plugins {
        register("image") {
            id = "education.cccp.image"
            displayName = "Image Gradle Plugin"
            description = "Image generation and derivatives (illustrations, Open Graph cards, thumbnails) behind a provider pool"
            implementationClass = "image.ImagePlugin"
            tags = listOf("cccp", "image", "llm", "open-graph", "thumbnail")
        }
    }
}

publishingConventions {
    pomName = gradlePlugin.plugins.getByName("image").displayName
    pomDescription = gradlePlugin.plugins.getByName("image").description
    developerEmail = "cccp.edu@gmail.com"
}
