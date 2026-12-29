plugins {
    alias(libs.plugins.kotlin.serialization)
    id("com.gradle.plugin-publish") version libs.versions.plugin.publish
    id("education.cccp.build.gradle-plugin")
    id("education.cccp.build.publishing")
    id("education.cccp.build.lint")
    id("education.cccp.build.functional-test")
    id("education.cccp.build.cucumber")
    id("education.cccp.build.quality")
}

group = "education.cccp"
version = "0.0.2"

dependencies {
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
