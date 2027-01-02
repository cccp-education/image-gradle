package image

/**
 * Port for an image generation provider.
 *
 * Implementations live in `image.provider` and perform the remote call; the
 * domain stays free of transport and JSON concerns.
 */
public enum class ImageCostTier {
    FREE,
    PAID,
}

public interface ImageProvider {
    public val id: String

    /** Model identifier reported in provenance; defaults to [id] for custom providers. */
    public val model: String get() = id

    /** Cost tier reported in provenance and used for paid-provider gating. */
    public val costTier: ImageCostTier get() = ImageCostTier.FREE

    public fun generate(request: ImageRequest): ImageAsset
}
