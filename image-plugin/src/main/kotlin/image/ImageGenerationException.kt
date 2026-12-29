package image

/** Raised when an image provider fails to generate or deliver an image. */
public class ImageGenerationException(
    message: String,
    cause: Throwable? = null,
) : RuntimeException(message, cause)
