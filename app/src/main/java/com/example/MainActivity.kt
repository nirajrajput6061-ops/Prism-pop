package com.example

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.game.ActiveModal
import com.example.game.AppScreen
import com.example.game.PrismPopViewModel
import com.example.ui.components.AppBannerAd
import com.example.ui.screens.GameModalOverlay
import com.example.ui.screens.GameScreen
import com.example.ui.screens.LoadingScreen
import com.example.ui.screens.MenuScreen
import com.example.ui.theme.BgRoyalBottom
import com.example.ui.theme.GameBgBottom
import com.example.ui.theme.PrismPopTheme
import com.google.android.gms.ads.MobileAds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val isMobileAdsInitialized = MutableStateFlow(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        volumeControlStream = android.media.AudioManager.STREAM_MUSIC
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )

        // Initialize Google Mobile Ads SDK off the main thread so app startup remains smooth.
        val appContext = applicationContext
        val configuredAppId = getString(R.string.admob_app_id)
        val configuredBannerId = getString(R.string.admob_banner_ad_unit_id)
        lifecycleScope.launch(Dispatchers.IO) {
            android.util.Log.d(
                "PrismPopAds",
                "Initializing MobileAds (appId=$configuredAppId, bannerId=$configuredBannerId)",
            )
            runCatching {
                MobileAds.initialize(appContext) { initStatus ->
                    val statusSummary = initStatus.adapterStatusMap.entries.joinToString { (adapter, st) ->
                        "$adapter=${st.initializationState}(${st.description})"
                    }
                    android.util.Log.d("PrismPopAds", "MobileAds initialized: $statusSummary")
                    isMobileAdsInitialized.value = true
                }
            }.onFailure { error ->
                android.util.Log.e("PrismPopAds", "MobileAds.initialize failed", error)
            }
        }

        setContent {
            PrismPopTheme {
                val viewModel: PrismPopViewModel = viewModel()
                val state by viewModel.uiState.collectAsStateWithLifecycle()
                val isAdsReady by isMobileAdsInitialized.collectAsStateWithLifecycle()
                val lifecycleOwner = LocalLifecycleOwner.current

                // Keep ambient background music & active gameplay synchronized with app lifecycle
                DisposableEffect(lifecycleOwner) {
                    val observer = LifecycleEventObserver { _, event ->
                        when (event) {
                            Lifecycle.Event.ON_START -> viewModel.onAppForegrounded()
                            Lifecycle.Event.ON_STOP -> viewModel.onAppBackgrounded()
                            else -> Unit
                        }
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
                }

                PrismPopAppShell(
                    state = state,
                    isAdsReady = isAdsReady,
                    viewModel = viewModel,
                )
            }
        }
    }
}

@androidx.compose.runtime.Composable
internal fun PrismPopAppShell(
    state: com.example.game.GameUiState,
    isAdsReady: Boolean,
    viewModel: PrismPopViewModel,
) {
    val showBanner = state.screen != AppScreen.LOADING
    val bannerBackground by animateColorAsState(
        targetValue = if (state.screen == AppScreen.GAME) GameBgBottom else BgRoyalBottom,
        animationSpec = tween(durationMillis = 280),
        label = "banner_dock_bg",
    )

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            AnimatedContent(
                targetState = state.screen,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                transitionSpec = {
                    (fadeIn(tween(300, easing = FastOutSlowInEasing)) +
                        scaleIn(initialScale = 0.96f, animationSpec = tween(300, easing = FastOutSlowInEasing))) togetherWith
                        (fadeOut(tween(220, easing = FastOutSlowInEasing)) +
                            scaleOut(targetScale = 1.03f, animationSpec = tween(220, easing = FastOutSlowInEasing)))
                },
                label = "screen_transition",
            ) { screen ->
                when (screen) {
                    AppScreen.LOADING -> LoadingScreen(
                        progress = state.loadingProgress,
                    )
                    AppScreen.MENU -> MenuScreen(
                        bestScores = state.bestScores,
                        settings = state.settings,
                        onStartMode = viewModel::startGame,
                        onOpenSettings = { viewModel.openModal(ActiveModal.SETTINGS) },
                        onOpenRules = { viewModel.openModal(ActiveModal.RULES) },
                        onToggleSound = viewModel::toggleSound,
                        onToggleMusic = viewModel::toggleMusic,
                        applyBottomSafePadding = !showBanner,
                    )
                    AppScreen.GAME -> GameScreen(
                        state = state,
                        viewModel = viewModel,
                        applyBottomSafePadding = !showBanner,
                    )
                }
            }

            if (showBanner) {
                AppBannerAd(
                    adUnitId = stringResource(R.string.admob_banner_ad_unit_id),
                    isSdkReady = isAdsReady,
                    backgroundColor = bannerBackground,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        GameModalOverlay(
            state = state,
            onClose = viewModel::closeModal,
            onToggleSound = viewModel::toggleSound,
            onToggleMusic = viewModel::toggleMusic,
            onToggleHaptics = viewModel::toggleHaptics,
            onResetScores = viewModel::resetBestScores,
            onRestart = viewModel::restartGame,
            onMainMenu = viewModel::returnToMenu,
            onButtonClick = viewModel.soundEngine::playButton,
        )
    }
}
