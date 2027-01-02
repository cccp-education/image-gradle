package image.provider

import image.ImageAsset
import image.ImageFormat
import image.ImageInspector
import image.ImageRequest

internal fun providerAsset(
    request: ImageRequest,
    bytes: ByteArray,
    providerId: String,
    contentType: String? = null,
): ImageAsset {
    val inspection = ImageInspector.inspectOrNull(bytes)
    val format =
        inspection?.format
            ?: contentType?.let { ImageFormat.fromMimeType(it) }
            ?: request.format
    val dimensions = inspection?.dimensions ?: request.dimensions
    return ImageAsset(format, dimensions, bytes, providerId, request.prompt)
}
