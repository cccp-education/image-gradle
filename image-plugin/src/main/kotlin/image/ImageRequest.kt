package image

/** A provider-agnostic request to generate one image. */
public data class ImageRequest(
    public val prompt: String,
    public val dimensions: ImageDimensions,
    public val format: ImageFormat,
    public val purpose: ImagePurpose,
    public val seed: Long? = null,
) {
    init {
        require(prompt.isNotBlank()) { "prompt must not be blank" }
    }

    public companion object {
        /** Builds a request using [purpose]'s default dimensions and format. */
        public fun forPurpose(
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
