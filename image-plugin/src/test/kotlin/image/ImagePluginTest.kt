package image

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class ImagePluginTest {
    @Test
    fun `ImagePlugin class exists and is instantiable`() {
        val plugin = ImagePlugin()
        assertNotNull(plugin)
    }

    @Test
    fun `ImageExtension contract exposes outputDir`() {
        val method = ImageExtension::class.java.getMethod("getOutputDir")
        assertEquals("outputDir", method.name.removePrefix("get").replaceFirstChar { it.lowercaseChar() })
    }
}
