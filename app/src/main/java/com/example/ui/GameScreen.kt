package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.BrightnessAuto
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.filled.WbTwilight
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.game.GameConfig
import com.example.game.GamePhase
import com.example.game.SkyMode
import com.example.ui.theme.ArcadeAmberText
import com.example.ui.theme.ArcadeGold
import com.example.ui.theme.ArcadeGreen
import com.example.ui.theme.ArcadeGreenDark
import com.example.ui.theme.ArcadeGreenLight
import com.example.ui.theme.ArcadeOrange
import com.example.ui.theme.ArcadeOrangeDark
import com.example.ui.theme.ArcadeOrangeLight
import com.example.ui.theme.ArcadeRed
import com.example.ui.theme.PixelCream
import com.example.ui.theme.PixelInk
import com.example.ui.theme.PixelWhite

@Composable
fun GameScreen(viewModel: GameViewModel) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snapshot by viewModel.snapshot.collectAsStateWithLifecycle()
    val haptics = LocalHapticFeedback.current
    val lifecycleOwner = LocalLifecycleOwner.current

    // Pause automatically when app moves to background
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) {
                viewModel.onPauseIfPlaying()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Back button behavior for secondary game phases
    BackHandler(enabled = uiState.phase != GamePhase.READY) {
        when (uiState.phase) {
            GamePhase.PLAYING -> viewModel.onTogglePause()
            GamePhase.PAUSED -> viewModel.onTogglePause()
            GamePhase.GAME_OVER -> viewModel.onReturnHome()
            GamePhase.DYING -> Unit
            GamePhase.READY -> Unit
        }
    }

    val canvasCd = stringResource(R.string.cd_game_canvas)

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val widthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
        val heightPx = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)
        val virtualWidth by rememberUpdatedState(
            (GameConfig.VIRTUAL_HEIGHT * (widthPx / heightPx)).coerceAtLeast(300f)
        )

        // Frame-synced 60/90/120Hz game simulation loop
        LaunchedEffect(Unit) {
            var lastNanos = 0L
            while (true) {
                withFrameNanos { frameNanos ->
                    if (lastNanos != 0L) {
                        val dt = (frameNanos - lastNanos) / 1_000_000_000f
                        viewModel.onFrame(dt, virtualWidth)
                    } else {
                        viewModel.onFrame(0f, virtualWidth)
                    }
                    lastNanos = frameNanos
                }
            }
        }

        // Full-bleed pixel art canvas
        GameCanvas(
            snapshot = snapshot,
            selectedSkin = uiState.selectedSkin,
            modifier = Modifier
                .fillMaxSize()
                .testTag("game_canvas")
                .semantics { contentDescription = canvasCd }
                .pointerInput(Unit) {
                    // Trigger flap immediately on pointer DOWN for zero-latency arcade responsiveness
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        val didAct = viewModel.onCanvasTap()
                        if (didAct) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                    }
                }
        )

        // Safe-area-aware floating HUD & Overlays
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            // Top bar: Pause/Sky on left, Live score centered, Sound toggle on right
            TopHudRow(
                phase = uiState.phase,
                score = uiState.score,
                scorePopScale = uiState.scorePopScale,
                skyMode = uiState.skyMode,
                isMuted = uiState.isMuted,
                onPause = viewModel::onTogglePause,
                onCycleSky = viewModel::onCycleSkyMode,
                onToggleMute = viewModel::onToggleMute,
                modifier = Modifier.align(Alignment.TopCenter)
            )

            // Ready / Title Overlay
            AnimatedVisibility(
                visible = uiState.phase == GamePhase.READY,
                enter = fadeIn(tween(220)),
                exit = fadeOut(tween(150)),
                modifier = Modifier.fillMaxSize()
            ) {
                ReadyOverlay(
                    bestScore = uiState.bestScore,
                    selectedSkin = uiState.selectedSkin,
                    onSelectSkin = viewModel::onSelectSkin,
                    onStart = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        viewModel.onStartOrRetry()
                    }
                )
            }

            // Pause Overlay
            AnimatedVisibility(
                visible = uiState.phase == GamePhase.PAUSED,
                enter = fadeIn(tween(160)) + scaleIn(
                    initialScale = 0.9f,
                    animationSpec = spring(stiffness = Spring.StiffnessMedium)
                ),
                exit = fadeOut(tween(120)) + scaleOut(targetScale = 0.92f),
                modifier = Modifier.fillMaxSize()
            ) {
                PausedOverlay(
                    score = uiState.score,
                    bestScore = uiState.bestScore,
                    onResume = viewModel::onTogglePause,
                    onRestart = viewModel::onStartOrRetry,
                    onHome = viewModel::onReturnHome
                )
            }

            // Game Over Scoreboard Overlay
            AnimatedVisibility(
                visible = uiState.phase == GamePhase.GAME_OVER,
                enter = fadeIn(tween(180)) + scaleIn(
                    initialScale = 0.85f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessMediumLow
                    )
                ),
                exit = fadeOut(tween(140)),
                modifier = Modifier.fillMaxSize()
            ) {
                GameOverOverlay(
                    score = uiState.score,
                    bestScore = uiState.bestScore,
                    isNewBest = uiState.isNewBest,
                    totalRuns = uiState.totalRuns,
                    medal = uiState.medal,
                    onRetry = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        viewModel.onStartOrRetry()
                    },
                    onHome = viewModel::onReturnHome
                )
            }
        }
    }
}

@Composable
private fun TopHudRow(
    phase: GamePhase,
    score: Int,
    scorePopScale: Float,
    skyMode: SkyMode,
    isMuted: Boolean,
    onPause: () -> Unit,
    onCycleSky: () -> Unit,
    onToggleMute: () -> Unit,
    modifier: Modifier = Modifier
) {
    val skyIcon = when (skyMode) {
        SkyMode.AUTO -> Icons.Filled.BrightnessAuto
        SkyMode.DAY -> Icons.Filled.WbSunny
        SkyMode.DUSK -> Icons.Filled.WbTwilight
        SkyMode.NIGHT -> Icons.Filled.DarkMode
    }
    val skyLabel = stringResource(skyMode.labelRes)
    val skyCd = "${stringResource(R.string.cd_cycle_sky)}: $skyLabel"

    Box(modifier = modifier.fillMaxWidth()) {
        // Left action button
        when (phase) {
            GamePhase.PLAYING, GamePhase.PAUSED -> {
                PixelIconButton(
                    icon = if (phase == GamePhase.PAUSED) Icons.Filled.PlayArrow else Icons.Filled.Pause,
                    contentDescription = stringResource(
                        if (phase == GamePhase.PAUSED) R.string.cd_resume_game else R.string.cd_pause_game
                    ),
                    onClick = onPause,
                    testTag = "pause_button",
                    modifier = Modifier.align(Alignment.TopStart)
                )
            }
            GamePhase.READY -> {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.align(Alignment.TopStart)
                ) {
                    PixelIconButton(
                        icon = skyIcon,
                        contentDescription = skyCd,
                        onClick = onCycleSky,
                        testTag = "sky_mode_button"
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Box(
                        modifier = Modifier
                            .background(PixelInk)
                            .padding(2.dp)
                    ) {
                        Text(
                            text = skyLabel,
                            style = MaterialTheme.typography.labelSmall.copy(color = PixelWhite),
                            modifier = Modifier
                                .background(Color(0xFF42313A))
                                .padding(horizontal = 6.dp, vertical = 3.dp)
                        )
                    }
                }
            }
            else -> Unit
        }

        // Center live score counter during active play
        if (phase == GamePhase.PLAYING || phase == GamePhase.DYING) {
            OutlinedPixelText(
                text = score.toString(),
                fontSize = 36.sp,
                outlineWidthPx = 10f,
                shadowOffset = 4.dp,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 6.dp)
                    .testTag("live_score_text")
                    .graphicsLayer {
                        scaleX = scorePopScale
                        scaleY = scorePopScale
                    }
            )
        }

        // Right mute/unmute toggle
        PixelIconButton(
            icon = if (isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
            contentDescription = stringResource(
                if (isMuted) R.string.cd_sound_off else R.string.cd_sound_on
            ),
            onClick = onToggleMute,
            testTag = "mute_button",
            modifier = Modifier.align(Alignment.TopEnd)
        )
    }
}

@Composable
private fun ReadyOverlay(
    bestScore: Int,
    selectedSkin: com.example.game.BirdSkin,
    onSelectSkin: (com.example.game.BirdSkin) -> Unit,
    onStart: () -> Unit
) {
    val infinite = rememberInfiniteTransition(label = "ready_pulse")
    val titleFloat by infinite.animateFloat(
        initialValue = -5f,
        targetValue = 5f,
        animationSpec = infiniteRepeatable(
            animation = tween(1100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "title_float"
    )
    val tapAlpha by infinite.animateFloat(
        initialValue = 1f,
        targetValue = 0.35f,
        animationSpec = infiniteRepeatable(
            animation = tween(680, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "tap_blink"
    )

    Box(modifier = Modifier.fillMaxSize()) {
        // Floating retro pixel title logo positioned cleanly above the bobbing bird
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 68.dp)
                .offset(y = titleFloat.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            OutlinedPixelText(
                text = "PIXEL",
                fontSize = 34.sp,
                color = ArcadeGold,
                outlineWidthPx = 11f,
                shadowOffset = 4.dp
            )
            Spacer(modifier = Modifier.height(4.dp))
            OutlinedPixelText(
                text = "FLAP",
                fontSize = 40.sp,
                color = PixelWhite,
                outlineWidthPx = 12f,
                shadowOffset = 4.dp
            )
            if (bestScore > 0) {
                Spacer(modifier = Modifier.height(14.dp))
                Box(
                    modifier = Modifier
                        .background(PixelInk)
                        .padding(2.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .background(PixelCream)
                            .border(1.5.dp, Color(0xFFF5F0C6))
                            .padding(horizontal = 12.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.label_best),
                            style = MaterialTheme.typography.labelMedium.copy(color = ArcadeAmberText)
                        )
                        Text(
                            text = bestScore.toString(),
                            style = MaterialTheme.typography.labelLarge.copy(color = PixelInk)
                        )
                    }
                }
            }
        }

        // Bottom prompt + skin swatches + start button anchored cleanly above nav bars
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 18.dp)
                .widthIn(max = 360.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedPixelText(
                text = stringResource(R.string.label_tap_to_flap),
                fontSize = 14.sp,
                color = PixelWhite,
                outlineWidthPx = 8f,
                shadowOffset = 2.dp,
                modifier = Modifier.alpha(tapAlpha)
            )

            // Compact bird skin picker
            BirdSkinSelector(
                selectedSkin = selectedSkin,
                onSelectSkin = onSelectSkin
            )

            PixelButton(
                text = stringResource(R.string.label_play),
                icon = Icons.Filled.PlayArrow,
                onClick = onStart,
                testTag = "play_button",
                backgroundColor = ArcadeGreen,
                highlightColor = ArcadeGreenLight,
                shadowColor = ArcadeGreenDark,
                modifier = Modifier.width(196.dp)
            )
        }
    }
}

@Composable
private fun PausedOverlay(
    score: Int,
    bestScore: Int,
    onResume: () -> Unit,
    onRestart: () -> Unit,
    onHome: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0x661A1014)),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 310.dp)
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            OutlinedPixelText(
                text = stringResource(R.string.label_paused),
                fontSize = 26.sp,
                color = ArcadeGold,
                outlineWidthPx = 10f,
                shadowOffset = 4.dp
            )

            PixelCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 18.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    StatColumn(label = stringResource(R.string.label_score), value = score.toString())
                    StatColumn(label = stringResource(R.string.label_best), value = bestScore.toString())
                }
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                PixelButton(
                    text = stringResource(R.string.label_resume),
                    icon = Icons.Filled.PlayArrow,
                    onClick = onResume,
                    testTag = "resume_button",
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    PixelButton(
                        text = stringResource(R.string.label_restart),
                        icon = Icons.Filled.Refresh,
                        onClick = onRestart,
                        testTag = "pause_retry_button",
                        backgroundColor = ArcadeOrange,
                        highlightColor = ArcadeOrangeLight,
                        shadowColor = ArcadeOrangeDark,
                        modifier = Modifier.weight(1f),
                        fontSize = 11.sp
                    )
                    PixelButton(
                        text = stringResource(R.string.label_home),
                        icon = Icons.Filled.Home,
                        onClick = onHome,
                        testTag = "pause_home_button",
                        backgroundColor = PixelCream,
                        highlightColor = Color(0xFFF5F0C6),
                        shadowColor = Color(0xFFB5AE6B),
                        textColor = PixelInk,
                        modifier = Modifier.weight(1f),
                        fontSize = 11.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun GameOverOverlay(
    score: Int,
    bestScore: Int,
    isNewBest: Boolean,
    totalRuns: Int,
    medal: com.example.game.MedalTier,
    onRetry: () -> Unit,
    onHome: () -> Unit
) {
    val infinite = rememberInfiniteTransition(label = "new_badge")
    val badgeAlpha by infinite.animateFloat(
        initialValue = 1f,
        targetValue = 0.55f,
        animationSpec = infiniteRepeatable(
            animation = tween(420),
            repeatMode = RepeatMode.Reverse
        ),
        label = "new_badge_blink"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0x441A1014)),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 330.dp)
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            OutlinedPixelText(
                text = stringResource(R.string.label_game_over),
                fontSize = 26.sp,
                color = ArcadeOrange,
                outlineWidthPx = 10f,
                shadowOffset = 4.dp
            )

            PixelCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    // Medal Slot
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.label_medal),
                            style = MaterialTheme.typography.labelMedium.copy(color = ArcadeAmberText)
                        )
                        MedalBadge(tier = medal)
                        Text(
                            text = stringResource(medal.labelRes),
                            style = MaterialTheme.typography.labelSmall.copy(color = PixelInk)
                        )
                    }

                    // Score / Best / Runs stats
                    Column(
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = stringResource(R.string.label_score),
                                style = MaterialTheme.typography.labelMedium.copy(color = ArcadeAmberText)
                            )
                            Text(
                                text = score.toString(),
                                style = MaterialTheme.typography.displayMedium.copy(color = PixelInk),
                                modifier = Modifier.testTag("game_over_score")
                            )
                        }

                        Column(horizontalAlignment = Alignment.End) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (isNewBest) {
                                    Text(
                                        text = stringResource(R.string.label_new),
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            color = PixelWhite
                                        ),
                                        modifier = Modifier
                                            .alpha(badgeAlpha)
                                            .background(ArcadeRed)
                                            .padding(horizontal = 5.dp, vertical = 2.dp)
                                    )
                                }
                                Text(
                                    text = stringResource(R.string.label_best),
                                    style = MaterialTheme.typography.labelMedium.copy(color = ArcadeAmberText)
                                )
                            }
                            Text(
                                text = bestScore.toString(),
                                style = MaterialTheme.typography.headlineMedium.copy(color = PixelInk),
                                modifier = Modifier.testTag("game_over_best")
                            )
                        }

                        Text(
                            text = "${stringResource(R.string.label_flights)} $totalRuns",
                            style = MaterialTheme.typography.labelSmall.copy(color = Color(0xFF7B7348))
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PixelButton(
                    text = stringResource(R.string.label_play),
                    icon = Icons.Filled.PlayArrow,
                    onClick = onRetry,
                    testTag = "retry_button",
                    backgroundColor = ArcadeGreen,
                    highlightColor = ArcadeGreenLight,
                    shadowColor = ArcadeGreenDark,
                    modifier = Modifier.weight(1f)
                )
                PixelIconButton(
                    icon = Icons.Filled.Home,
                    contentDescription = stringResource(R.string.cd_home),
                    onClick = onHome,
                    testTag = "game_over_home_button"
                )
            }
        }
    }
}

@Composable
private fun StatColumn(label: String, value: String) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(color = ArcadeAmberText)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.headlineMedium.copy(color = PixelInk)
        )
    }
}
