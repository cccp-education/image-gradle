package image

/** A provider-agnostic request to generate one image. */
data class ImageRequest(
    val prompt: String,
    val dimensions: ImageDimensions,
    val format: ImageFormat,
    val purpose: ImagePurpose,
    val seed: Long? = null,
) {
    init {
        require(prompt.isNotBlank()) { "prompt must not be blank" }
    }

    companion object {
        /** Builds a request using [purpose]'s default dimensions and format. */
        fun forPurpose(
            prompt: String,
            purpose: ImagePurpose,
            seed: Long? = null,
        ): ImageRequest =
            ImageRequest(
                prompt = prompt,
                dimensions = purpose.defaultDimensions,
                format = purpose.defaultFormat,
                purpose = purpose,
                seed = seed,
            )
    }
}
