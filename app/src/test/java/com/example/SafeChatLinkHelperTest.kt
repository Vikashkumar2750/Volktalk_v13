package com.example

import com.example.ui.components.SafeChatLinkHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SafeChatLinkHelperTest {

    @Test
    fun extractsHttpsHttpWwwAndBareDomainLinks() {
        val msg = "Check https://youtu.be/AbC_123, www.instagram.com/voktalk/, and google.com/search?q=hi!"
        val urls = SafeChatLinkHelper.extractSafeWebUrls(msg)

        assertEquals(3, urls.size)
        assertEquals("https://youtu.be/AbC_123", urls[0].displayText)
        assertEquals("https://youtu.be/AbC_123", urls[0].launchUrl)

        assertEquals("www.instagram.com/voktalk/", urls[1].displayText)
        assertEquals("https://www.instagram.com/voktalk/", urls[1].launchUrl)

        assertEquals("google.com/search?q=hi", urls[2].displayText)
        assertEquals("https://google.com/search?q=hi", urls[2].launchUrl)
    }

    @Test
    fun preservesBalancedParenthesesAndAtInPath() {
        val msg = "See (https://en.wikipedia.org/wiki/Kotlin_(programming_language)) and https://youtube.com/@Voktalk"
        val urls = SafeChatLinkHelper.extractSafeWebUrls(msg)

        assertEquals(2, urls.size)
        assertEquals("https://en.wikipedia.org/wiki/Kotlin_(programming_language)", urls[0].launchUrl)
        assertEquals("https://youtube.com/@Voktalk", urls[1].launchUrl)
    }

    @Test
    fun ignoresEmailAddressesAndBlocksUnsafeSchemes() {
        val msg = "Contact me at test@gmail.com or try javascript:alert(1) javascript:https://evil.com file:///etc/passwd content://app/data intent://example.com"
        val urls = SafeChatLinkHelper.extractSafeWebUrls(msg)

        assertTrue("Expected no unsafe links to be extracted, got: $urls", urls.isEmpty())
        assertNull(SafeChatLinkHelper.normalizeSafeHttpUrl("javascript:alert(1)"))
        assertNull(SafeChatLinkHelper.normalizeSafeHttpUrl("file:///sdcard/test.apk"))
        assertNull(SafeChatLinkHelper.normalizeSafeHttpUrl("content://com.example/private"))
        assertNull(SafeChatLinkHelper.normalizeSafeHttpUrl("https://google.com@evil.com/phish"))
    }
}
