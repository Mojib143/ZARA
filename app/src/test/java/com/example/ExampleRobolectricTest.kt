package com.example

import android.content.Context
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.localization.AppLanguage
import com.example.localization.LocalZaraStrings
import com.example.localization.stringsFor
import com.example.ui.screens.LanguageSelectionScreen
import com.example.ui.screens.ThemeSelectionScreen
import com.example.ui.theme.ThemeMode
import com.example.ui.theme.ZaraTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `app resources and database config exist`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("ZARA", context.getString(R.string.app_name))
        assertTrue(context.getString(R.string.firestore_database_id).isNotBlank())
    }

    @Test
    fun `language selection switches between English and Hindi`() {
        var selected = AppLanguage.ENGLISH
        var continued = false

        composeRule.setContent {
            CompositionLocalProvider(LocalZaraStrings provides stringsFor(selected)) {
                ZaraTheme {
                    LanguageSelectionScreen(
                        selectedLanguage = selected,
                        onSelectLanguage = { selected = it },
                        onContinue = { continued = true }
                    )
                }
            }
        }

        composeRule.onNodeWithTag("lang_option_hi").assertIsDisplayed().performClick()
        assertEquals(AppLanguage.HINDI, selected)

        composeRule.onNodeWithTag("language_continue_btn").assertIsDisplayed().performClick()
        assertTrue(continued)
    }

    @Test
    fun `theme selection exposes system light and dark modes`() {
        var selected = ThemeMode.SYSTEM
        composeRule.setContent {
            CompositionLocalProvider(LocalZaraStrings provides stringsFor(AppLanguage.ENGLISH)) {
                ZaraTheme(themeMode = selected) {
                    ThemeSelectionScreen(
                        selectedTheme = selected,
                        onSelectTheme = { selected = it },
                        onContinue = {}
                    )
                }
            }
        }

        composeRule.onNodeWithTag("theme_option_dark").assertIsDisplayed().performClick()
        assertEquals(ThemeMode.DARK, selected)

        composeRule.onNodeWithTag("theme_option_light").assertIsDisplayed().performClick()
        assertEquals(ThemeMode.LIGHT, selected)
    }
}
