package image

/**
 * Port for an image generation provider.
 *
 * Implementations live in `image.provider` and perform the remote call; the
 * domain stays free of transport and JSON concerns.
 */
public interface ImageProvider {
    public val id: String

    public fun generate(request: ImageRequest): ImageAsset
}
