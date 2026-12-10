package image

import org.gradle.api.Plugin
import org.gradle.api.Project

/**
 * Image Gradle Plugin — the image generation plugin of the workspace.
 *
 * Responsibilities (EPIC IMG, to come):
 *  - generate images from a prompt behind a provider pool
 *    (Pollinations, HuggingFace, Qwen-Image);
 *  - derive assets (Open Graph cards, thumbnails);
 *  - expose them to the other plugins (bakery, slider, capsule, document).
 *
 * This is the skeleton (architecture 0124): the plugin is an independent
 * build in `image-plugin/`, exercised by the consumer root.
 */
class ImagePlugin : Plugin<Project> {
    override fun apply(project: Project) {
        val extension = project.extensions.create("image", ImageExtension::class.java)
        extension.outputDir.convention("build/images")
    }
}
