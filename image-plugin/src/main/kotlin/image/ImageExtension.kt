package image

import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.MapProperty
import org.gradle.api.provider.Property

/** Configuration for the Image plugin. */
public interface ImageExtension {
    /** Root directory for generated images and derivatives. */
    public val outputDir: Property<String>

    /** Prompt used by the `generateImage` task. */
    public val prompt: Property<String>

    /** Purpose name (`ARTICLE`, `OG_CARD`, `THUMBNAIL`). */
    public val purpose: Property<String>

    /** Output format name (`PNG`, `JPEG`). */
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

    /** Optional persistent daily budget state file (default `<outputDir>/image-budget.json`). */
    public val budgetFile: Property<String>

    /** JSON batch plan file used by `generateImages` (default `build/images/plan.json`). */
    public val planFile: Property<String>

    /** Whether `generateImages` regenerates outputs that already exist. */
    public val planForce: Property<Boolean>

    /** Provider model overrides keyed by provider id (e.g. `pollinations` -> `flux`). */
    public val providerModels: MapProperty<String, String>

    /** Provider base URL overrides keyed by provider id (testing / self-hosted proxies). */
    public val providerBaseUrls: MapProperty<String, String>

    /**
     * Provider credential environment variable names keyed by provider id
     * (`huggingface`, `qwen-image`, `cloudflare-flux`, `cloudflare-flux-account`,
     * `gemini`, `fal`). CLI: `-Pimage.provider.env.<providerId>=<ENV_NAME>`.
     */
    public val providerEnv: MapProperty<String, String>

    /** Bank base URL overrides keyed by bank id (testing / mirrors). */
    public val bankBaseUrls: MapProperty<String, String>

    /**
     * Bank credential environment variable names keyed by bank id
     * (`unsplash`, `pexels`, `pixabay`).
     * CLI: `-Pimage.bank.env.<bankId>=<ENV_NAME>`.
     */
    public val bankEnv: MapProperty<String, String>

    /** Whether paid providers (fal.ai) may be auto-selected when their key is present. */
    public val allowPaid: Property<Boolean>

    /** HTTP timeout in seconds for provider and bank calls. */
    public val httpTimeoutSeconds: Property<Int>

    /** Maximum attempts for bounded retries (downloads and bank requests). */
    public val retryMaxAttempts: Property<Int>

    /** Base delay in milliseconds between bounded retries. */
    public val retryBaseDelayMillis: Property<Long>

    /** Sourcing licence policy: allow commercial use. */
    public val sourceCommercialUse: Property<Boolean>

    /** Sourcing licence policy: allow licences that require attribution. */
    public val sourceAttributionAllowed: Property<Boolean>

    /** Sourcing licence policy: require attribution even when the licence does not. */
    public val sourceAttributionRequired: Property<Boolean>

    /** Sourcing licence policy: accept NoDerivatives licences (rejected by default). */
    public val sourceAllowNoDerivatives: Property<Boolean>

    /** Search text used by the `sourceImage` task (Creative Commons / royalty-free banks). */
    public val sourceQuery: Property<String>

    /** Purpose name for the sourced image (`ARTICLE`, `OG_CARD`, `THUMBNAIL`). */
    public val sourcePurpose: Property<String>

    /** Bank id or `auto` (free-first banks without key first). */
    public val sourceBank: Property<String>

    /** Ordered bank ids used when [sourceBank] is `auto`. */
    public val sourceBankOrder: ListProperty<String>

    /** 1-based search result page forwarded to image banks (default 1). */
    public val sourcePage: Property<Int>

    /** Optional ISO language code forwarded to banks that support it (empty = bank default). */
    public val sourceLanguage: Property<String>

    /** Minimum candidate width in pixels; candidates below are skipped (0 = no minimum). */
    public val sourceMinWidth: Property<Int>

    /** Minimum candidate height in pixels; candidates below are skipped (0 = no minimum). */
    public val sourceMinHeight: Property<Int>

    /** Unsplash attribution `utm_source` value. */
    public val sourceUnsplashUtmSource: Property<String>

    /** Unsplash search `order_by` value (`relevant` or `latest`). */
    public val sourceUnsplashOrderBy: Property<String>

    /** Unsplash search `content_filter` value (`high` or `low`). */
    public val sourceUnsplashContentFilter: Property<String>

    /** Unsplash search `lang` value (ISO language code). */
    public val sourceUnsplashLang: Property<String>
}
