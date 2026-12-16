package com.example

import com.example.localization.AppLanguage
import com.example.localization.EnglishZaraStrings
import com.example.localization.HindiZaraStrings
import com.example.localization.stringsFor
import com.example.model.ZaraConversation
import com.example.model.ZaraPost
import com.example.model.ZaraUser
import com.example.ui.theme.ThemeMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun `language enum and localized strings cover English and Hindi Devanagari`() {
        assertEquals(AppLanguage.ENGLISH, AppLanguage.fromCode("en"))
        assertEquals(AppLanguage.HINDI, AppLanguage.fromCode("hi"))
        assertEquals(AppLanguage.ENGLISH, AppLanguage.fromCode("unknown"))

        val en = stringsFor(AppLanguage.ENGLISH)
        val hi = stringsFor(AppLanguage.HINDI)

        assertEquals("ZARA", en.appName)
        assertEquals("ZARA", hi.appName)
        assertTrue(hi.tagline.contains("जुड़ें"))
        assertEquals(EnglishZaraStrings.navHome, en.navHome)
        assertEquals(HindiZaraStrings.navHome, hi.navHome)
    }

    @Test
    fun `theme mode round trips properly`() {
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromCodeOrNull("system") ?: ThemeMode.fromKey("system"))
        assertEquals(ThemeMode.LIGHT, ThemeMode.fromKey("light"))
        assertEquals(ThemeMode.DARK, ThemeMode.fromKey("dark"))
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromKey("invalid"))
    }

    @Test
    fun `models have safe non-null defaults for Firestore deserialization`() {
        val user = ZaraUser()
        assertFalse(user.privateAccount)
        assertFalse(user.suspended)
        assertFalse(user.verified)
        assertEquals(0L, user.followersCount)

        val post = ZaraPost()
        assertEquals("text", post.mediaType)
        assertEquals("public", post.visibility)
        assertEquals("active", post.status)
        assertFalse(post.reel)

        val conv = ZaraConversation()
        assertTrue(conv.participantIds.isEmpty())
    }
}

private fun ThemeMode.Companion.fromCodeOrNull(key: String): ThemeMode? =
    ThemeMode.entries.firstOrNull { it.key == key }
