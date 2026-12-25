package com.example

import android.app.Application
import android.content.Context
import android.content.pm.PackageManager
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.core.app.ApplicationProvider
import com.example.game.AppScreen
import com.example.game.BestScores
import com.example.game.GameMode
import com.example.game.GameUiState
import com.example.game.PrismPopViewModel
import com.example.ui.theme.PrismPopTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BannerAdIntegrationTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `admob resources follow valid app and banner unit id formats`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appId = context.getString(R.string.admob_app_id)
        val bannerUnitId = context.getString(R.string.admob_banner_ad_unit_id)

        assertTrue(
            "Expected valid AdMob App ID format, got: $appId",
            Regex("""^ca-app-pub-\d{16}~\d{10}$""").matches(appId),
        )
        assertTrue(
            "Expected valid AdMob Banner Ad Unit ID format, got: $bannerUnitId",
            Regex("""^ca-app-pub-\d{16}/\d{10}$""").matches(bannerUnitId),
        )
        assertFalse("Test AdMob App ID should be replaced", appId.contains("3940256099942544"))
        assertFalse("Test Banner Ad Unit ID should be replaced", bannerUnitId.contains("3940256099942544"))
        assertEquals("ca-app-pub-7820395871496572~2012412947", appId)
        assertEquals("ca-app-pub-7820395871496572/2656419935", bannerUnitId)
    }

    @Test
    fun `manifest declares admob app id and network permissions`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appInfo = context.packageManager.getApplicationInfo(
            context.packageName,
            PackageManager.GET_META_DATA,
        )
        val metaData = appInfo.metaData
        assertNotNull("Expected application meta-data", metaData)

        val expectedAppId = context.getString(R.string.admob_app_id)
        assertEquals(
            expectedAppId,
            metaData.getString("com.google.android.gms.ads.APPLICATION_ID"),
        )
        assertTrue(metaData.getBoolean("com.google.android.gms.ads.flag.OPTIMIZE_INITIALIZATION"))
        assertTrue(metaData.getBoolean("com.google.android.gms.ads.flag.OPTIMIZE_AD_LOADING"))

        val packageInfo = context.packageManager.getPackageInfo(
            context.packageName,
            PackageManager.GET_PERMISSIONS,
        )
        val permissions = packageInfo.requestedPermissions?.toSet().orEmpty()
        assertTrue(permissions.contains(android.Manifest.permission.INTERNET))
        assertTrue(permissions.contains(android.Manifest.permission.ACCESS_NETWORK_STATE))
    }

    @Test
    fun `source code only uses banner ads and excludes other ad formats`() {
        val mainJavaDir = File("src/main/java")
        assertTrue("Expected src/main/java to exist", mainJavaDir.exists())

        val forbiddenTokens = listOf(
            "InterstitialAd",
            "RewardedAd",
            "RewardedInterstitialAd",
            "AppOpenAd",
            "NativeAd",
        )
        val violations = mutableListOf<String>()
        mainJavaDir.walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .forEach { file ->
                val content = file.readText()
                forbiddenTokens.forEach { token ->
                    if (content.contains(token)) {
                        violations.add("${file.path} contains $token")
                    }
                }
            }

        assertTrue("Unexpected non-banner ad formats found: $violations", violations.isEmpty())
    }

    @Test
    fun `loading screen does not render banner ad`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val viewModel = PrismPopViewModel(context as Application)
        val state = GameUiState(screen = AppScreen.LOADING)

        composeTestRule.setContent {
            PrismPopTheme {
                PrismPopAppShell(
                    state = state,
                    isAdsReady = false,
                    viewModel = viewModel,
                )
            }
        }

        val bannerNodes = composeTestRule.onAllNodesWithTag("app_banner_ad_container").fetchSemanticsNodes()
        assertFalse("Banner ad must not appear on Loading screen", bannerNodes.isNotEmpty())
    }

    @Test
    fun `home screen displays buttons and banner container without overlap`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val viewModel = PrismPopViewModel(context as Application)
        val state = GameUiState(
            screen = AppScreen.MENU,
            bestScores = BestScores(blitz = 1200, classic = 2400, surge = 1800),
        )

        composeTestRule.setContent {
            PrismPopTheme {
                PrismPopAppShell(
                    state = state,
                    isAdsReady = false,
                    viewModel = viewModel,
                )
            }
        }

        composeTestRule.onNodeWithTag("mode_blitz_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("mode_classic_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("mode_surge_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("app_banner_ad_container").assertExists()

        val rulesChipBottom = composeTestRule.onNodeWithTag("menu_rules_chip").getBoundsInRoot().bottom
        val bannerTop = composeTestRule.onNodeWithTag("app_banner_ad_container").getBoundsInRoot().top
        assertTrue(
            "Expected visible menu footer chips ($rulesChipBottom) strictly above banner ($bannerTop)",
            rulesChipBottom <= bannerTop,
        )
    }

    @Test
    @Config(sdk = [36], qualifiers = "w412dp-h915dp-xxhdpi")
    fun `home screen fits all controls cleanly above banner on standard phone viewport`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val viewModel = PrismPopViewModel(context as Application)
        val state = GameUiState(
            screen = AppScreen.MENU,
            bestScores = BestScores(blitz = 1200, classic = 2400, surge = 1800),
        )

        composeTestRule.setContent {
            PrismPopTheme {
                PrismPopAppShell(
                    state = state,
                    isAdsReady = false,
                    viewModel = viewModel,
                )
            }
        }

        val rulesChipBottom = composeTestRule.onNodeWithTag("menu_rules_chip").getUnclippedBoundsInRoot().bottom
        val bannerTop = composeTestRule.onNodeWithTag("app_banner_ad_container").getUnclippedBoundsInRoot().top
        assertTrue(
            "Expected unclipped menu footer chips ($rulesChipBottom) strictly above banner ($bannerTop) on 412x915dp phone",
            rulesChipBottom <= bannerTop,
        )
    }

    @Test
    fun `all gameplay modes display banner below tray without overlap and keep single banner node`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val viewModel = PrismPopViewModel(context as Application)
        val uiState = mutableStateOf(GameUiState(screen = AppScreen.MENU))

        composeTestRule.setContent {
            PrismPopTheme {
                PrismPopAppShell(
                    state = uiState.value,
                    isAdsReady = false,
                    viewModel = viewModel,
                )
            }
        }

        val modes = listOf(GameMode.BLITZ, GameMode.CLASSIC, GameMode.SURGE)
        modes.forEach { mode ->
            composeTestRule.runOnUiThread {
                uiState.value = GameUiState(
                    screen = AppScreen.GAME,
                    mode = mode,
                    score = 500,
                    timeRemaining = 90,
                )
            }
            composeTestRule.waitForIdle()

            // Exactly one shared banner container stays mounted across every mode
            val bannerCount = composeTestRule.onAllNodesWithTag("app_banner_ad_container").fetchSemanticsNodes().size
            assertEquals("Expected exactly 1 shared banner container in $mode", 1, bannerCount)

            composeTestRule.onNodeWithTag("game_board_canvas").assertIsDisplayed()
            composeTestRule.onNodeWithTag("game_score_text").assertIsDisplayed()
            composeTestRule.onNodeWithTag("tray_slot_0").assertIsDisplayed()
            composeTestRule.onNodeWithTag("tray_slot_1").assertIsDisplayed()
            composeTestRule.onNodeWithTag("tray_slot_2").assertIsDisplayed()

            if (mode == GameMode.BLITZ) {
                composeTestRule.onNodeWithTag("blitz_timer_pill").assertIsDisplayed()
            }

            val trayBottom = composeTestRule.onNodeWithTag("tray_slot_1").getUnclippedBoundsInRoot().bottom
            val bannerTop = composeTestRule.onNodeWithTag("app_banner_ad_container").getUnclippedBoundsInRoot().top
            assertTrue(
                "Expected piece tray ($trayBottom) strictly above banner ($bannerTop) in $mode",
                trayBottom <= bannerTop,
            )
        }
    }
}
