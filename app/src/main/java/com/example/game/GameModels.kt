package com.example.game

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import com.example.R

enum class GamePhase {
    READY,
    PLAYING,
    PAUSED,
    DYING,
    GAME_OVER
}

enum class BirdSkin(
    val id: String,
    val labelRes: Int,
    val bodyHighlight: Color,
    val bodyMain: Color,
    val bodyShadow: Color,
    val wingLight: Color,
    val wingShadow: Color,
    val beakTop: Color,
    val beakBottom: Color,
    val cheekColor: Color
) {
    CLASSIC(
        id = "classic",
        labelRes = R.string.skin_classic,
        bodyHighlight = Color(0xFFFFF394),
        bodyMain = Color(0xFFFAD02C),
        bodyShadow = Color(0xFFD68E1A),
        wingLight = Color(0xFFFFFBE6),
        wingShadow = Color(0xFFD9CFA3),
        beakTop = Color(0xFFFF9A3D),
        beakBottom = Color(0xFFE05A2B),
        cheekColor = Color(0xFFF78A8A)
    ),
    EMBER(
        id = "ember",
        labelRes = R.string.skin_ember,
        bodyHighlight = Color(0xFFFFB899),
        bodyMain = Color(0xFFF25C3B),
        bodyShadow = Color(0xFFB52E24),
        wingLight = Color(0xFFFFE5B8),
        wingShadow = Color(0xFFE3B176),
        beakTop = Color(0xFFFFD84D),
        beakBottom = Color(0xFFD98B1E),
        cheekColor = Color(0xFFFFC1CC)
    ),
    AZURE(
        id = "azure",
        labelRes = R.string.skin_azure,
        bodyHighlight = Color(0xFF9EE8FF),
        bodyMain = Color(0xFF39A9EB),
        bodyShadow = Color(0xFF1B64A8),
        wingLight = Color(0xFFF0FBFF),
        wingShadow = Color(0xFFB0D6E8),
        beakTop = Color(0xFFFFB84D),
        beakBottom = Color(0xFFD97222),
        cheekColor = Color(0xFFFFA6C9)
    ),
    MINT(
        id = "mint",
        labelRes = R.string.skin_mint,
        bodyHighlight = Color(0xFFB8FFD6),
        bodyMain = Color(0xFF47D18C),
        bodyShadow = Color(0xFF1D8C57),
        wingLight = Color(0xFFF0FFF5),
        wingShadow = Color(0xFFA8D9B8),
        beakTop = Color(0xFFFFB347),
        beakBottom = Color(0xFFD96D24),
        cheekColor = Color(0xFFFFA8A8)
    );

    companion object {
        fun fromId(id: String?): BirdSkin = entries.firstOrNull { it.id == id } ?: CLASSIC
    }
}

enum class SkyMode(val id: String, val labelRes: Int) {
    AUTO("auto", R.string.label_sky_auto),
    DAY("day", R.string.label_sky_day),
    DUSK("dusk", R.string.label_sky_sunset),
    NIGHT("night", R.string.label_sky_night);

    fun next(): SkyMode {
        val list = entries
        return list[(ordinal + 1) % list.size]
    }

    companion object {
        fun fromId(id: String?): SkyMode = entries.firstOrNull { it.id == id } ?: AUTO
    }
}

enum class MedalTier(val labelRes: Int) {
    NONE(R.string.medal_none),
    BRONZE(R.string.medal_bronze),
    SILVER(R.string.medal_silver),
    GOLD(R.string.medal_gold),
    PLATINUM(R.string.medal_platinum);

    companion object {
        fun forScore(score: Int): MedalTier = when {
            score >= 40 -> PLATINUM
            score >= 30 -> GOLD
            score >= 20 -> SILVER
            score >= 10 -> BRONZE
            else -> NONE
        }
    }
}

@Immutable
data class Pipe(
    val id: Int,
    val x: Float,
    val gapCenterY: Float,
    val gapHeight: Float,
    val width: Float,
    val passed: Boolean = false
)

@Immutable
data class Cloud(
    val x: Float,
    val y: Float,
    val scale: Float,
    val speedFactor: Float,
    val variant: Int
)

@Immutable
data class Particle(
    val x: Float,
    val y: Float,
    val vx: Float,
    val vy: Float,
    val size: Float,
    val life: Float,
    val maxLife: Float,
    val color: Color,
    val gravityScale: Float = 0.25f
)

@Immutable
data class FloatingScore(
    val x: Float,
    val y: Float,
    val text: String,
    val life: Float,
    val maxLife: Float
)

@Immutable
data class GameStar(
    val xFraction: Float,
    val yFraction: Float,
    val sizePx: Float,
    val twinkleOffset: Float,
    val twinkleSpeed: Float
)

@Immutable
data class GameSnapshot(
    val phase: GamePhase = GamePhase.READY,
    val worldWidth: Float = 360f,
    val worldHeight: Float = GameConfig.VIRTUAL_HEIGHT,
    val groundY: Float = GameConfig.GROUND_Y,
    val birdX: Float = 104f,
    val birdY: Float = 260f,
    val birdVelocity: Float = 0f,
    val birdRotationDeg: Float = 0f,
    val birdScaleX: Float = 1f,
    val birdScaleY: Float = 1f,
    val wingFrame: Int = 1,
    val groundOffset: Float = 0f,
    val skylineOffset: Float = 0f,
    val bushOffset: Float = 0f,
    val skyBlend: Float = 0f, // 0 = day, 1 = dusk, 2 = night
    val score: Int = 0,
    val bestScore: Int = 0,
    val isNewBest: Boolean = false,
    val totalRuns: Int = 0,
    val scorePopScale: Float = 1f,
    val flashAlpha: Float = 0f,
    val shakeX: Float = 0f,
    val shakeY: Float = 0f,
    val elapsedTime: Float = 0f,
    val pipes: List<Pipe> = emptyList(),
    val clouds: List<Cloud> = emptyList(),
    val particles: List<Particle> = emptyList(),
    val floatingScores: List<FloatingScore> = emptyList()
)

@Immutable
data class GameUiState(
    val phase: GamePhase = GamePhase.READY,
    val score: Int = 0,
    val bestScore: Int = 0,
    val isNewBest: Boolean = false,
    val totalRuns: Int = 0,
    val selectedSkin: BirdSkin = BirdSkin.CLASSIC,
    val skyMode: SkyMode = SkyMode.AUTO,
    val isMuted: Boolean = false,
    val medal: MedalTier = MedalTier.NONE,
    val scorePopScale: Float = 1f
)

object GameConfig {
    const val VIRTUAL_HEIGHT = 640f
    const val GROUND_HEIGHT = 96f
    const val GROUND_Y = VIRTUAL_HEIGHT - GROUND_HEIGHT

    // Physics tuning (smooth, crisp, fair arcade feel)
    const val FIXED_DT = 1f / 120f
    const val MAX_FRAME_DT = 0.05f
    const val GRAVITY = 1520f
    const val FLAP_VELOCITY = -475f
    const val MAX_FALL_SPEED = 660f
    const val BIRD_VISUAL_WIDTH = 42f
    const val BIRD_VISUAL_HEIGHT = 30f
    const val BIRD_HIT_RADIUS = 11.5f
    const val HIT_STOP_SECONDS = 0.075f

    // Pipe pacing
    const val BASE_PIPE_SPEED = 162f
    const val MAX_PIPE_SPEED = 248f
    const val PIPE_SPEED_PER_POINT = 2.6f
    const val PIPE_WIDTH = 62f
    const val BASE_PIPE_GAP = 148f
    const val MIN_PIPE_GAP = 118f
    const val GAP_SHRINK_PER_POINT = 0.7f
    const val BASE_PIPE_SPACING = 218f
    const val MIN_PIPE_SPACING = 186f
    const val FIRST_PIPE_DELAY_OFFSET = 250f
    const val MIN_GAP_MARGIN_TOP = 92f
    const val MIN_GAP_MARGIN_BOTTOM = 94f
    const val MAX_GAP_DELTA_Y = 140f
}
