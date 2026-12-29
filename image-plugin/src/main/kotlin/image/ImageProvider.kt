package image

/**
 * Port for an image generation provider.
 *
 * Implementations live in `image.provider` and perform the remote call; the
 * domain stays free of transport and JSON concerns.
 */
interface ImageProvider {
    val id: String

    fun generate(request: ImageRequest): ImageAsset
}
