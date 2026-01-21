package com.nedhuo.customtv.data.remote

import com.nedhuo.customtv.data.remote.model.TvBoxConfigDto
import com.nedhuo.customtv.data.remote.model.TvBoxSiteDto
import io.mockk.every
import io.mockk.mockkStatic
import io.mockk.unmockkStatic
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.Base64 as JavaBase64

class JsonConfigParserTest {

    private val parser = JsonConfigParser()

    @Before
    fun setup() {
        mockkStatic(android.util.Base64::class)
        // Mock Base64.decode
        every { android.util.Base64.decode(any<String>(), any()) } answers {
            try {
                JavaBase64.getDecoder().decode(firstArg<String>())
            } catch (e: Exception) {
                // If standard decoder fails (e.g. invalid chars), return empty or rethrow
                // Java Base64 is stricter than Android Base64
                // For our test case, we need to handle potential newlines or MIME types if Android.DEFAULT implies it
                // But for the simple case of the test data, basic decoder should work.
                throw e
            }
        }
    }

    @After
    fun tearDown() {
        unmockkStatic(android.util.Base64::class)
    }

    @Test
    fun `isJsonConfig detects valid json`() {
        val json = """
            {
                "sites": []
            }
        """.trimIndent()
        assertTrue(parser.isJsonConfig(json))
    }

    @Test
    fun `parseConfig parses meowtv sample`() {
        val json = """
            {
              "sites": [
                {"key": "dbtj","name": "豆瓣┃推荐","type": 3,"api": "csp_DouDou","searchable": 0,"quickSearch": 0,"filterable": 0},
                {"key": "nmys","name": "柠檬┃影视","type": 3,"api": "csp_Nmvod","searchable": 1,"quickSearch": 1,"changeable": 1,"playerType": 2,"ext": "https://vip.wwgz.cn:5200/nmplay/webcloud/relay.php?url=","jar": "http://m1839732.ca.caoni.ru/8/meow.php;md5;CC57F10CB80E1BC9DF179A6129BD07B3"}
              ]
            }
        """.trimIndent()

        val sources = parser.parseConfig(json)
        
        assertEquals(2, sources.size)
        
        val source1 = sources[0]
        assertEquals("dbtj", source1.id)
        assertEquals("豆瓣┃推荐", source1.name)
        assertEquals("csp_DouDou", source1.baseUrl) // Fallback to api as url
        
        val source2 = sources[1]
        assertEquals("nmys", source2.id)
        assertEquals("柠檬┃影视", source2.name)
        assertEquals("https://vip.wwgz.cn:5200/nmplay/webcloud/relay.php?url=", source2.baseUrl) // Uses ext because it starts with http
    }

    @Test
    fun `parseConfig parses real meowtv config`() {
        val json = javaClass.classLoader?.getResource("meowtv.json")?.readText()
        org.junit.Assert.assertNotNull("meowtv.json not found in resources", json)
        
        val sources = parser.parseConfig(json!!)
        assertTrue("Should have parsed sources", sources.isNotEmpty())
        
        // Verify some known keys from the fetched data
        val dbtj = sources.find { it.id == "dbtj" }
        org.junit.Assert.assertNotNull(dbtj)
        assertEquals("豆瓣┃推荐", dbtj?.name)

        val nmys = sources.find { it.id == "nmys" }
        org.junit.Assert.assertNotNull(nmys)
        assertEquals("柠檬┃影视", nmys?.name)
        assertEquals("https://vip.wwgz.cn:5200/nmplay/webcloud/relay.php?url=", nmys?.baseUrl)
    }
}
