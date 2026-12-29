package image

import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.Property

/** Configuration for the Image plugin. */
public interface ImageExtension {
    /** Root directory for generated images and derivatives. */
    public val outputDir: Property<String>

    /** Prompt used by the `generateImage` task. */
    public val prompt: Property<String>

    /** Purpose name (`ARTICLE`, `OG_CARD`, `THUMBNAIL`). */
    public val purpose: Property<String>

    /** Output format name (`PNG`, `JPEG`, `WEBP`). */
    public val format: Property<String>

    /** Provider id or `auto` (free-first order). */
    public val provider: Property<String>

    /** Ordered provider ids used when [provider] is `auto`. */
    public val providerOrder: ListProperty<String>

    /** Optional deterministic seed. */
    public val seed: Property<Long>

    /** Optional explicit width (must be paired with height). */
    public val width: Property<Int>

    /** Optional explicit height (must be paired with width). */
    public val height: Property<Int>

    /** Daily generation budget consumed per provider attempt. */
    public val dailyImageBudget: Property<Int>

    /** Search text used by the `sourceImage` task (Creative Commons / royalty-free banks). */
    public val sourceQuery: Property<String>

    /** Purpose name for the sourced image (`ARTICLE`, `OG_CARD`, `THUMBNAIL`). */
    public val sourcePurpose: Property<String>

    /** Bank id or `auto` (free-first banks without key first). */
    public val sourceBank: Property<String>

    /** Ordered bank ids used when [sourceBank] is `auto`. */
    public val sourceBankOrder: ListProperty<String>

    /** Unsplash attribution `utm_source` value. */
    public val sourceUnsplashUtmSource: Property<String>

    /** Unsplash search `order_by` value (`relevant` or `latest`). */
    public val sourceUnsplashOrderBy: Property<String>

    /** Unsplash search `content_filter` value (`high` or `low`). */
    public val sourceUnsplashContentFilter: Property<String>

    /** Unsplash search `lang` value (ISO language code). */
    public val sourceUnsplashLang: Property<String>
}
