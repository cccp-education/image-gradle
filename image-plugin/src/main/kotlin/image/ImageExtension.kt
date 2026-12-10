package image

import org.gradle.api.provider.Property

/**
 * Configuration for the Image plugin.
 *
 * Currently minimal — will grow as EPIC IMG (generation, derivatives,
 * provider pool) is implemented.
 */
interface ImageExtension {
    /** Root directory for generated images and derivatives. */
    val outputDir: Property<String>
}
