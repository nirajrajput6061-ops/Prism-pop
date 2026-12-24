package com.example

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.game.ActiveModal
import com.example.game.AppScreen
import com.example.game.PrismPopViewModel
import com.example.ui.screens.GameModalOverlay
import com.example.ui.screens.GameScreen
import com.example.ui.screens.LoadingScreen
import com.example.ui.screens.MenuScreen
import com.example.ui.theme.PrismPopTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        setContent {
            PrismPopTheme {
                val viewModel: PrismPopViewModel = viewModel()
                val state by viewModel.uiState.collectAsStateWithLifecycle()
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

                Box(modifier = Modifier.fillMaxSize()) {
                    AnimatedContent(
                        targetState = state.screen,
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
                            )
                            AppScreen.GAME -> GameScreen(
                                state = state,
                                viewModel = viewModel,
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
                    )
                }
            }
        }
    }
}
