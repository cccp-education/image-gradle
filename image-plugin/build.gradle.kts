plugins {
    id("com.gradle.plugin-publish") version libs.versions.plugin.publish
    id("education.cccp.build.gradle-plugin") version "0.0.27"
    id("education.cccp.build.publishing") version "0.0.27"
    id("education.cccp.build.lint") version "0.0.27"
    id("education.cccp.build.functional-test") version "0.0.27"
    id("education.cccp.build.cucumber") version "0.0.27"
}

group = "education.cccp"
version = "0.0.1"

dependencies {
    implementation(libs.kotlin.gradle.plugin)
}

// No `.feature` files yet (IMG-1): keep `check` green. `configureEach` is safe:
// the `cucumber` convention registers the task in `afterEvaluate`.
tasks.withType<Test>().matching { it.name == "cucumberTest" }.configureEach {
    failOnNoDiscoveredTests = false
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
