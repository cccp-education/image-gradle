package image.provider

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ImageProviderResolverTest {
    private val fullEnv =
        mapOf(
            "FAL_KEY" to "fal",
            "HF_TOKEN" to "hf",
            "QWEN_API_KEY" to "qwen",
            "CLOUDFLARE_ACCOUNT_ID" to "account",
            "CLOUDFLARE_API_TOKEN" to "cf",
            "GEMINI_API_KEY" to "gemini",
        )

    @Test
    fun `auto resolves the free-first order with fal last`() {
        val providers =
            ImageProviderResolver.resolve(
                ImageProvidersConfig(),
                { fullEnv[it] },
                FakeImageHttp(),
            )
        assertEquals(
            listOf("pollinations", "huggingface", "qwen-image", "cloudflare-flux", "gemini", "fal"),
            providers.map { it.id },
        )
    }

    @Test
    fun `providers without credentials are skipped`() {
        val providers =
            ImageProviderResolver.resolve(
                ImageProvidersConfig(),
                { env -> if (env == "FAL_KEY") "fal" else null },
                FakeImageHttp(),
            )
        assertEquals(listOf("pollinations", "fal"), providers.map { it.id })
    }

    @Test
    fun `only pollinations is always available without credentials`() {
        val providers =
            ImageProviderResolver.resolve(
                ImageProvidersConfig(),
                { null },
                FakeImageHttp(),
            )
        assertEquals(listOf("pollinations"), providers.map { it.id })
    }

    @Test
    fun `an explicit provider restricts the pool to that provider`() {
        val providers =
            ImageProviderResolver.resolve(
                ImageProvidersConfig(provider = "fal"),
                { fullEnv[it] },
                FakeImageHttp(),
            )
        assertEquals(listOf("fal"), providers.map { it.id })
    }

    @Test
    fun `an explicit provider without credentials resolves to empty`() {
        val providers =
            ImageProviderResolver.resolve(
                ImageProvidersConfig(provider = "fal"),
                { null },
                FakeImageHttp(),
            )
        assertTrue(providers.isEmpty())
    }

    @Test
    fun `a custom provider order is respected`() {
        val providers =
            ImageProviderResolver.resolve(
                ImageProvidersConfig(providerOrder = listOf("fal", "pollinations")),
                { fullEnv[it] },
                FakeImageHttp(),
            )
        assertEquals(listOf("fal", "pollinations"), providers.map { it.id })
    }

    @Test
    fun `an unknown provider is ignored`() {
        val providers =
            ImageProviderResolver.resolve(
                ImageProvidersConfig(provider = "nope"),
                { fullEnv[it] },
                FakeImageHttp(),
            )
        assertTrue(providers.isEmpty())
    }

    @Test
    fun `environment variable names are configurable`() {
        val config = ImageProvidersConfig(provider = "fal", falApiKeyEnv = "MY_FAL")
        val providers =
            ImageProviderResolver.resolve(
                config,
                { env -> if (env == "MY_FAL") "secret" else null },
                FakeImageHttp(),
            )
        assertEquals(listOf("fal"), providers.map { it.id })
    }

    @Test
    fun `cloudflare account and token environment names are configurable`() {
        val config =
            ImageProvidersConfig(
                provider = "cloudflare-flux",
                cloudflareAccountIdEnv = "MY_CF_ACCOUNT",
                cloudflareTokenEnv = "MY_CF_TOKEN",
            )
        val env =
            mapOf(
                "MY_CF_ACCOUNT" to "account",
                "MY_CF_TOKEN" to "token",
            )
        val providers = ImageProviderResolver.resolve(config, { env[it] }, FakeImageHttp())
        assertEquals(listOf("cloudflare-flux"), providers.map { it.id })
    }

    @Test
    fun `paid providers are excluded when allow paid is false`() {
        val config = ImageProvidersConfig(allowPaid = false)
        val providers = ImageProviderResolver.resolve(config, { fullEnv[it] }, FakeImageHttp())
        assertEquals(
            listOf("pollinations", "huggingface", "qwen-image", "cloudflare-flux", "gemini"),
            providers.map { it.id },
        )
    }

    @Test
    fun `provider model overrides are applied`() {
        val config = ImageProvidersConfig(provider = "pollinations", models = mapOf("pollinations" to "turbo"))
        val providers = ImageProviderResolver.resolve(config, { null }, FakeImageHttp())
        assertEquals("turbo", providers.single().model)
    }
}
