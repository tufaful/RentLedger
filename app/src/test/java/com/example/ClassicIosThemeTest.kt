package com.example

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
import com.example.core.datastore.SettingsDataStore
import com.example.core.designsystem.AppTheme
import com.example.core.designsystem.ClassicIosDarkPrimary
import com.example.core.designsystem.ClassicIosLightPrimary
import com.example.core.designsystem.LedgerCard
import com.example.core.designsystem.LocalLedgerStyle
import com.example.core.designsystem.RentLedgerShellTopBar
import com.example.core.designsystem.RentLedgerTheme
import com.example.core.designsystem.TaskFlowTopBar
import com.example.core.designsystem.ThemeMode
import com.example.core.designsystem.ledgerBackdrop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ClassicIosThemeTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun allThemesRenderInLightAndDarkModesWithExpectedStyleFlags() {
        val observed = mutableListOf<Pair<Pair<AppTheme, ThemeMode>, Boolean>>()
        var capturedLightPrimary: androidx.compose.ui.graphics.Color? = null
        var capturedDarkPrimary: androidx.compose.ui.graphics.Color? = null

        composeRule.setContent {
            AppTheme.entries.forEach { appTheme ->
                listOf(ThemeMode.LIGHT, ThemeMode.DARK).forEach { mode ->
                    RentLedgerTheme(themeMode = mode, appTheme = appTheme) {
                        val style = LocalLedgerStyle.current
                        observed += (appTheme to mode) to style.isClassicIos
                        if (appTheme == AppTheme.CLASSIC_IOS && mode == ThemeMode.LIGHT) {
                            capturedLightPrimary = MaterialTheme.colorScheme.primary
                        }
                        if (appTheme == AppTheme.CLASSIC_IOS && mode == ThemeMode.DARK) {
                            capturedDarkPrimary = MaterialTheme.colorScheme.primary
                        }
                        androidx.compose.foundation.layout.Column(
                            modifier = androidx.compose.ui.Modifier.ledgerBackdrop()
                        ) {
                            RentLedgerShellTopBar(
                                hasUnreadReminders = true,
                                onNotificationsClick = {},
                                onCollectClick = {}
                            )
                            TaskFlowTopBar(
                                title = "Test",
                                subtitle = "Sub",
                                onBack = {}
                            )
                            LedgerCard {
                                Text("Card Content")
                            }
                        }
                    }
                }
            }
        }

        composeRule.waitForIdle()
        assertEquals(6, observed.size)
        observed.forEach { (pair, isClassic) ->
            if (pair.first == AppTheme.CLASSIC_IOS) {
                assertTrue("Expected Classic iOS style active for $pair", isClassic)
            } else {
                assertFalse("Expected non-Classic iOS style for $pair", isClassic)
            }
        }
        assertEquals(ClassicIosLightPrimary, capturedLightPrimary)
        assertEquals(ClassicIosDarkPrimary, capturedDarkPrimary)
    }

    @Test
    fun settingsDataStorePersistsClassicIosTheme() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val store = SettingsDataStore(context)
        store.setAppTheme(AppTheme.CLASSIC_IOS)
        val settings = store.settingsFlow.first()
        assertEquals(AppTheme.CLASSIC_IOS, settings.appTheme)
    }
}
