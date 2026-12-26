package com.example

import com.example.core.RichTextFormatter
import com.example.core.ScamAlertHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class V3HelpersTest {

    @Test
    fun richTextFormatter_parsesBoldItalicStrikeMonoAndUrls() {
        val raw = "Hello *bold* _italic_ ~strike~ `code`\n> quote\n- item https://example.com/a."
        val parsed = RichTextFormatter.parseTokens(raw)
        assertTrue(parsed.text.contains("bold"))
        assertFalse(parsed.text.contains("*bold*"))
        assertEquals(1, parsed.boldRanges.size)
        assertEquals(1, parsed.italicRanges.size)
        assertEquals(1, parsed.strikeRanges.size)
        assertEquals(1, parsed.monoRanges.size)
        assertTrue(parsed.text.contains("▎ quote"))
        assertTrue(parsed.text.contains("• item"))
        assertEquals(listOf("https://example.com/a"), parsed.urls)
    }

    @Test
    fun scamAlertHelper_detectsIpUrlsAndCredentialPhishing() {
        assertTrue(ScamAlertHelper.inspect("Visit http://192.168.1.10/login now").suspicious)
        assertTrue(ScamAlertHelper.inspect("أرسل رمز التحقق عبر https://example.xyz/check").suspicious)
        assertFalse(ScamAlertHelper.inspect("مرحباً، كيف حالك اليوم؟").suspicious)
    }
}
