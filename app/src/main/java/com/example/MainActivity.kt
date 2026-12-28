package com.example

import android.content.Intent
import android.opengl.GLSurfaceView
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.game.VoxelRenderer
import com.example.ui.ActiveModal
import com.example.ui.CustomizePlayerModal
import com.example.ui.GameHudOverlay
import com.example.ui.GameViewModel
import com.example.ui.InviteFriendsModal
import com.example.ui.RateAppModal
import com.example.ui.SplashOverlay
import com.example.ui.WorldMenuModal
import com.example.ui.theme.MyApplicationTheme

class MainActivity : ComponentActivity() {

    private val viewModel: GameViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        viewModel.handleDeepLink(intent?.data)

        setContent {
            MyApplicationTheme {
                val state by viewModel.uiState.collectAsStateWithLifecycle()
                val lifecycleOwner = LocalLifecycleOwner.current

                val glView = remember {
                    GLSurfaceView(this).apply {
                        setEGLContextClientVersion(2)
                        setEGLConfigChooser(8, 8, 8, 8, 16, 0)
                        preserveEGLContextOnPause = true
                        setRenderer(VoxelRenderer(viewModel.engine, viewModel.atlasBundle))
                        renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
                    }
                }

                DisposableEffect(lifecycleOwner, glView) {
                    val observer = LifecycleEventObserver { _, event ->
                        when (event) {
                            Lifecycle.Event.ON_RESUME -> glView.onResume()
                            Lifecycle.Event.ON_PAUSE -> glView.onPause()
                            else -> Unit
                        }
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                    onDispose {
                        lifecycleOwner.lifecycle.removeObserver(observer)
                    }
                }

                Box(modifier = Modifier.fillMaxSize()) {
                    AndroidView(
                        factory = { glView },
                        modifier = Modifier.fillMaxSize()
                    )

                    GameHudOverlay(
                        state = state,
                        blockIcons = viewModel.blockIconBitmaps,
                        axeIcons = viewModel.axeIconBitmaps,
                        onSelectSlot = viewModel::selectSlot,
                        onTeleportCity = viewModel::teleportToCity,
                        onOpenPlayer = { viewModel.openModal(ActiveModal.PLAYER) },
                        onOpenInvite = { viewModel.openModal(ActiveModal.INVITE) },
                        onOpenMenu = { viewModel.openModal(ActiveModal.MENU) },
                        onOpenRate = { viewModel.openModal(ActiveModal.RATE) },
                        onToggleNight = viewModel::toggleNight,
                        onToggleFly = viewModel::toggleFly,
                        onSave = viewModel::saveWorld,
                        onLoad = viewModel::loadWorld,
                        onNewWorld = viewModel::newWorld,
                        onLookDelta = viewModel::addLookDelta,
                        onStickChanged = viewModel::setStick,
                        onJumpHeld = viewModel::setJumpHeld,
                        onBreak = viewModel::doBreak,
                        onPlace = viewModel::doPlace
                    )

                    when (state.activeModal) {
                        ActiveModal.PLAYER -> CustomizePlayerModal(
                            currentProfile = state.profile,
                            onSave = viewModel::saveProfile,
                            onDismiss = viewModel::closeModal
                        )
                        ActiveModal.INVITE -> InviteFriendsModal(
                            inviteUrl = viewModel.inviteUrl(),
                            friends = state.friends,
                            onAddFriend = viewModel::addRandomFriend,
                            onToast = viewModel::showToast,
                            onDismiss = viewModel::closeModal
                        )
                        ActiveModal.RATE -> RateAppModal(
                            savedRating = state.savedRating,
                            onSubmit = viewModel::submitRating,
                            onDismiss = viewModel::closeModal
                        )
                        ActiveModal.MENU -> WorldMenuModal(
                            state = state,
                            onTeleportCity = viewModel::teleportToCity,
                            onOpenPlayer = { viewModel.openModal(ActiveModal.PLAYER) },
                            onSave = viewModel::saveWorld,
                            onLoad = viewModel::loadWorld,
                            onNewWorld = viewModel::newWorld,
                            onToggleNight = viewModel::toggleNight,
                            onOpenRate = { viewModel.openModal(ActiveModal.RATE) },
                            onDismiss = viewModel::closeModal
                        )
                        ActiveModal.NONE -> Unit
                    }

                    AnimatedVisibility(
                        visible = state.showSplash,
                        exit = fadeOut(tween(650))
                    ) {
                        SplashOverlay(
                            logoBitmaps = viewModel.splashLogoBitmaps,
                            onSkip = viewModel::dismissSplash
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        viewModel.handleDeepLink(intent.data)
    }
}
