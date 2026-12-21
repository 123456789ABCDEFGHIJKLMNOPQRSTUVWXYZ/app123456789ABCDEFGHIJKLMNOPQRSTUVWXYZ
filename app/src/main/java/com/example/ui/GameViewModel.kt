package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.example.game.BirdSkin
import com.example.game.GameEngine
import com.example.game.GamePhase
import com.example.game.GamePrefs
import com.example.game.GameSnapshot
import com.example.game.GameUiState
import com.example.game.MedalTier
import com.example.game.RetroAudio
import com.example.game.SkyMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class GameViewModel(
    private val prefs: GamePrefs,
    private val audio: RetroAudio
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        GameUiState(
            phase = GamePhase.READY,
            score = 0,
            bestScore = prefs.bestScore,
            totalRuns = prefs.totalRuns,
            selectedSkin = prefs.selectedSkin,
            skyMode = prefs.skyMode,
            isMuted = prefs.isMuted
        )
    )
    val uiState: StateFlow<GameUiState> = _uiState.asStateFlow()

    private val _snapshot = MutableStateFlow(GameSnapshot(bestScore = prefs.bestScore, totalRuns = prefs.totalRuns))
    val snapshot: StateFlow<GameSnapshot> = _snapshot.asStateFlow()

    // Short lockout after crash prevents accidental instant skip of the Game Over scoreboard
    private var gameOverLockoutUntilMs: Long = 0L

    val engine: GameEngine

    init {
        audio.isMuted = prefs.isMuted
        engine = GameEngine(
            initialBestScore = prefs.bestScore,
            initialTotalRuns = prefs.totalRuns,
            initialSkyMode = prefs.skyMode,
            onFlap = { audio.playFlap() },
            onScore = { newScore ->
                audio.playScore()
                _uiState.update { it.copy(score = newScore) }
            },
            onHit = { audio.playHit() },
            onFall = { audio.playFall() },
            onGameOver = { finalScore, bestScore, isNewBest, totalRuns ->
                prefs.bestScore = bestScore
                prefs.totalRuns = totalRuns
                gameOverLockoutUntilMs = System.currentTimeMillis() + 550L
                if (isNewBest && finalScore > 0) {
                    audio.playNewBest()
                }
                _uiState.update {
                    it.copy(
                        phase = GamePhase.GAME_OVER,
                        score = finalScore,
                        bestScore = bestScore,
                        isNewBest = isNewBest,
                        totalRuns = totalRuns,
                        medal = MedalTier.forScore(finalScore)
                    )
                }
            }
        )
    }

    fun onFrame(dtSeconds: Float, virtualWidth: Float) {
        engine.setWorldWidth(virtualWidth)
        val snap = engine.step(dtSeconds)
        _snapshot.value = snap

        val current = _uiState.value
        if (current.phase != snap.phase ||
            current.score != snap.score ||
            current.scorePopScale != snap.scorePopScale
        ) {
            _uiState.update {
                it.copy(
                    phase = snap.phase,
                    score = snap.score,
                    bestScore = snap.bestScore,
                    isNewBest = snap.isNewBest,
                    totalRuns = snap.totalRuns,
                    scorePopScale = snap.scorePopScale,
                    medal = MedalTier.forScore(snap.score)
                )
            }
        }
    }

    fun onCanvasTap(): Boolean {
        val currentPhase = engine.getPhase()
        if (currentPhase == GamePhase.GAME_OVER) {
            if (System.currentTimeMillis() >= gameOverLockoutUntilMs) {
                audio.playClick()
                onStartOrRetry()
                return true
            }
            return false
        }
        return engine.tap()
    }

    fun onStartOrRetry() {
        audio.playClick()
        engine.startGame(immediateFlap = true)
        _uiState.update {
            it.copy(
                phase = GamePhase.PLAYING,
                score = 0,
                isNewBest = false,
                medal = MedalTier.NONE
            )
        }
    }

    fun onTogglePause() {
        audio.playClick()
        when (engine.getPhase()) {
            GamePhase.PLAYING -> {
                engine.pause()
                _uiState.update { it.copy(phase = GamePhase.PAUSED) }
            }
            GamePhase.PAUSED -> {
                engine.resume()
                _uiState.update { it.copy(phase = GamePhase.PLAYING) }
            }
            else -> Unit
        }
    }

    fun onPauseIfPlaying() {
        if (engine.getPhase() == GamePhase.PLAYING) {
            engine.pause()
            _uiState.update { it.copy(phase = GamePhase.PAUSED) }
        }
    }

    fun onReturnHome() {
        audio.playClick()
        engine.resetToReady()
        _uiState.update {
            it.copy(
                phase = GamePhase.READY,
                score = 0,
                isNewBest = false,
                medal = MedalTier.NONE
            )
        }
    }

    fun onToggleMute() {
        val next = !_uiState.value.isMuted
        prefs.isMuted = next
        audio.isMuted = next
        if (!next) audio.playClick()
        _uiState.update { it.copy(isMuted = next) }
    }

    fun onSelectSkin(skin: BirdSkin) {
        if (skin == _uiState.value.selectedSkin) return
        prefs.selectedSkin = skin
        audio.playClick()
        _uiState.update { it.copy(selectedSkin = skin) }
    }

    fun onCycleSkyMode() {
        val next = _uiState.value.skyMode.next()
        prefs.skyMode = next
        engine.setSkyMode(next)
        audio.playClick()
        _uiState.update { it.copy(skyMode = next) }
    }

    override fun onCleared() {
        audio.release()
        super.onCleared()
    }

    class Factory(private val prefs: GamePrefs) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return GameViewModel(prefs = prefs, audio = RetroAudio()) as T
        }
    }
}
