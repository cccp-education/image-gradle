package image

import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.Property

/** Configuration for the Image plugin. */
interface ImageExtension {
    /** Root directory for generated images and derivatives. */
    val outputDir: Property<String>

    /** Prompt used by the `generateImage` task. */
    val prompt: Property<String>

    /** Purpose name (`ARTICLE`, `OG_CARD`, `THUMBNAIL`). */
    val purpose: Property<String>

    /** Output format name (`PNG`, `JPEG`, `WEBP`). */
    val format: Property<String>

    /** Provider id or `auto` (free-first order). */
    val provider: Property<String>

    /** Ordered provider ids used when [provider] is `auto`. */
    val providerOrder: ListProperty<String>

    /** Optional deterministic seed. */
    val seed: Property<Long>

    /** Optional explicit width (must be paired with height). */
    val width: Property<Int>

    /** Optional explicit height (must be paired with width). */
    val height: Property<Int>

    /** Daily generation budget consumed per provider attempt. */
    val dailyImageBudget: Property<Int>

    /** Search text used by the `sourceImage` task (Creative Commons / royalty-free banks). */
    val sourceQuery: Property<String>

    /** Purpose name for the sourced image (`ARTICLE`, `OG_CARD`, `THUMBNAIL`). */
    val sourcePurpose: Property<String>

    /** Bank id or `auto` (free-first banks without key first). */
    val sourceBank: Property<String>

    /** Ordered bank ids used when [sourceBank] is `auto`. */
    val sourceBankOrder: ListProperty<String>

    /** Unsplash attribution `utm_source` value. */
    val sourceUnsplashUtmSource: Property<String>

    /** Unsplash search `order_by` value (`relevant` or `latest`). */
    val sourceUnsplashOrderBy: Property<String>

    /** Unsplash search `content_filter` value (`high` or `low`). */
    val sourceUnsplashContentFilter: Property<String>

    /** Unsplash search `lang` value (ISO language code). */
    val sourceUnsplashLang: Property<String>
}
