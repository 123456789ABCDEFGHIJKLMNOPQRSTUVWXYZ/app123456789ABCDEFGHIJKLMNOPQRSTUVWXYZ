package com.example.game

import androidx.compose.ui.graphics.Color
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/**
 * Pure Kotlin fixed-timestep physics and arcade game engine.
 * Decoupled from Compose rendering so frame pacing stays silky smooth at 60/90/120Hz.
 */
class GameEngine(
    initialBestScore: Int = 0,
    initialTotalRuns: Int = 0,
    initialSkyMode: SkyMode = SkyMode.AUTO,
    private val onFlap: () -> Unit = {},
    private val onScore: (score: Int) -> Unit = {},
    private val onHit: () -> Unit = {},
    private val onFall: () -> Unit = {},
    private val onGameOver: (score: Int, bestScore: Int, isNewBest: Boolean, totalRuns: Int) -> Unit = { _, _, _, _ -> }
) {
    private val rng = Random.Default

    private var phase: GamePhase = GamePhase.READY
    private var worldWidth: Float = 360f
    private var skyMode: SkyMode = initialSkyMode

    private var birdX: Float = computeBirdX(360f)
    private var birdY: Float = GameConfig.GROUND_Y * 0.44f
    private var birdVelocity: Float = 0f
    private var birdRotationDeg: Float = 0f
    private var birdScaleX: Float = 1f
    private var birdScaleY: Float = 1f

    private var wingTimer: Float = 0f
    private var wingFrameIndex: Int = 0
    private val wingSequence = intArrayOf(0, 1, 2, 1)

    private var groundOffset: Float = 0f
    private var skylineOffset: Float = 0f
    private var bushOffset: Float = 0f

    private var score: Int = 0
    private var bestScore: Int = initialBestScore
    private var isNewBest: Boolean = false
    private var totalRuns: Int = initialTotalRuns
    private var scorePopTimer: Float = 0f

    private var skyBlend: Float = targetSkyFor(initialSkyMode, 0)
    private var hitStopTimer: Float = 0f
    private var flashAlpha: Float = 0f
    private var shakeIntensity: Float = 0f
    private var shakeX: Float = 0f
    private var shakeY: Float = 0f
    private var elapsedTime: Float = 0f
    private var accumulator: Float = 0f
    private var nextPipeId: Int = 1
    private var lastGapCenterY: Float = GameConfig.GROUND_Y * 0.46f
    private var fallSoundPlayed: Boolean = false

    private val pipes = mutableListOf<Pipe>()
    private val clouds = mutableListOf<Cloud>()
    private val particles = mutableListOf<Particle>()
    private val floatingScores = mutableListOf<FloatingScore>()

    init {
        seedClouds()
    }

    fun setWorldWidth(width: Float) {
        val safeWidth = width.coerceAtLeast(300f)
        if (abs(safeWidth - worldWidth) > 0.5f) {
            worldWidth = safeWidth
            birdX = computeBirdX(safeWidth)
            if (clouds.isEmpty()) seedClouds()
        }
    }

    fun setSkyMode(mode: SkyMode) {
        skyMode = mode
    }

    fun getPhase(): GamePhase = phase

    fun tap(): Boolean {
        return when (phase) {
            GamePhase.READY -> {
                startGame(immediateFlap = true)
                true
            }
            GamePhase.PLAYING -> {
                applyFlapImpulse()
                true
            }
            GamePhase.GAME_OVER -> {
                // Handled explicitly by retry button or screen tap after short lockout
                false
            }
            GamePhase.PAUSED, GamePhase.DYING -> false
        }
    }

    fun startGame(immediateFlap: Boolean = true) {
        phase = GamePhase.PLAYING
        score = 0
        isNewBest = false
        scorePopTimer = 0f
        hitStopTimer = 0f
        flashAlpha = 0f
        shakeIntensity = 0f
        shakeX = 0f
        shakeY = 0f
        fallSoundPlayed = false
        pipes.clear()
        particles.clear()
        floatingScores.clear()
        birdX = computeBirdX(worldWidth)
        birdY = GameConfig.GROUND_Y * 0.44f
        birdVelocity = 0f
        birdRotationDeg = 0f
        birdScaleX = 1f
        birdScaleY = 1f
        lastGapCenterY = GameConfig.GROUND_Y * 0.46f
        spawnInitialPipes()
        if (immediateFlap) {
            applyFlapImpulse()
        }
    }

    fun resetToReady() {
        phase = GamePhase.READY
        score = 0
        isNewBest = false
        scorePopTimer = 0f
        hitStopTimer = 0f
        flashAlpha = 0f
        shakeIntensity = 0f
        shakeX = 0f
        shakeY = 0f
        fallSoundPlayed = false
        pipes.clear()
        particles.clear()
        floatingScores.clear()
        birdX = computeBirdX(worldWidth)
        birdY = GameConfig.GROUND_Y * 0.44f
        birdVelocity = 0f
        birdRotationDeg = 0f
        birdScaleX = 1f
        birdScaleY = 1f
        skyBlend = targetSkyFor(skyMode, 0)
    }

    fun pause() {
        if (phase == GamePhase.PLAYING) {
            phase = GamePhase.PAUSED
        }
    }

    fun resume() {
        if (phase == GamePhase.PAUSED) {
            phase = GamePhase.PLAYING
            accumulator = 0f
        }
    }

    fun step(rawDt: Float): GameSnapshot {
        val dt = rawDt.coerceIn(0f, GameConfig.MAX_FRAME_DT)
        if (phase == GamePhase.PAUSED) {
            return snapshot()
        }

        accumulator += dt
        while (accumulator >= GameConfig.FIXED_DT) {
            fixedUpdate(GameConfig.FIXED_DT)
            accumulator -= GameConfig.FIXED_DT
        }
        return snapshot()
    }

    private fun fixedUpdate(dt: Float) {
        elapsedTime += dt

        // Smooth sky transition toward target (Auto cycles every 10 points: Day -> Dusk -> Night)
        val targetSky = targetSkyFor(skyMode, score)
        skyBlend += (targetSky - skyBlend) * (dt * 1.6f).coerceAtMost(1f)

        // Screen flash & shake decay
        if (flashAlpha > 0f) {
            flashAlpha = (flashAlpha - dt * 3.4f).coerceAtLeast(0f)
        }
        if (shakeIntensity > 0f) {
            shakeIntensity = (shakeIntensity - dt * 28f).coerceAtLeast(0f)
            shakeX = (rng.nextFloat() * 2f - 1f) * shakeIntensity
            shakeY = (rng.nextFloat() * 2f - 1f) * shakeIntensity
        } else {
            shakeX = 0f
            shakeY = 0f
        }

        // Score pop bounce decay
        if (scorePopTimer > 0f) {
            scorePopTimer = (scorePopTimer - dt * 4.2f).coerceAtLeast(0f)
        }

        // Hit-stop micro freeze on impact for juicy arcade punch
        if (hitStopTimer > 0f) {
            hitStopTimer -= dt
            return
        }

        updateParticles(dt)
        updateFloatingScores(dt)

        when (phase) {
            GamePhase.READY -> {
                val idleSpeed = 88f
                scrollWorld(idleSpeed, dt)
                birdY = GameConfig.GROUND_Y * 0.44f + sin(elapsedTime * 4.2f) * 9f
                birdRotationDeg = sin(elapsedTime * 4.2f - 0.8f) * 5f
                birdScaleX += (1f - birdScaleX) * (dt * 12f).coerceAtMost(1f)
                birdScaleY += (1f - birdScaleY) * (dt * 12f).coerceAtMost(1f)
                advanceWing(dt, flapRate = 8.5f)
            }

            GamePhase.PLAYING -> {
                val speed = currentPipeSpeed()
                scrollWorld(speed, dt)

                // Bird vertical kinematics
                birdVelocity = (birdVelocity + GameConfig.GRAVITY * dt)
                    .coerceAtMost(GameConfig.MAX_FALL_SPEED)
                birdY += birdVelocity * dt

                // Gentle ceiling clamp (keeps bird visible instead of unfair offscreen death)
                val minBirdY = 20f
                if (birdY < minBirdY) {
                    birdY = minBirdY
                    if (birdVelocity < 0f) birdVelocity = 0f
                }

                // Smooth velocity-coupled pitch rotation
                val targetRot = when {
                    birdVelocity < 110f -> -26f
                    else -> ((birdVelocity - 110f) / 420f * 92f - 26f).coerceIn(-26f, 88f)
                }
                val rotRate = if (targetRot < birdRotationDeg) 18f else 9.5f
                birdRotationDeg += (targetRot - birdRotationDeg) * (dt * rotRate).coerceAtMost(1f)

                // Squash & stretch recovery
                birdScaleX += (1f - birdScaleX) * (dt * 11f).coerceAtMost(1f)
                birdScaleY += (1f - birdScaleY) * (dt * 11f).coerceAtMost(1f)

                // Wing flap speed responds to upward vs falling motion
                val wingRate = if (birdVelocity < 80f) 15f else 6.5f
                advanceWing(dt, wingRate)

                // Update pipes & scoring
                updatePipes(speed, dt)

                // Check ground & pipe collisions
                if (birdY + GameConfig.BIRD_HIT_RADIUS >= GameConfig.GROUND_Y) {
                    birdY = GameConfig.GROUND_Y - GameConfig.BIRD_HIT_RADIUS
                    triggerDeath(hitPipe = false)
                } else if (checkPipeCollision()) {
                    triggerDeath(hitPipe = true)
                }
            }

            GamePhase.DYING -> {
                if (!fallSoundPlayed && birdVelocity > 80f) {
                    fallSoundPlayed = true
                    onFall()
                }
                birdVelocity = (birdVelocity + GameConfig.GRAVITY * 1.15f * dt)
                    .coerceAtMost(GameConfig.MAX_FALL_SPEED * 1.1f)
                birdY += birdVelocity * dt
                birdRotationDeg += (90f - birdRotationDeg) * (dt * 11f).coerceAtMost(1f)
                birdScaleX += (1f - birdScaleX) * (dt * 10f).coerceAtMost(1f)
                birdScaleY += (1f - birdScaleY) * (dt * 10f).coerceAtMost(1f)

                if (birdY + GameConfig.BIRD_HIT_RADIUS >= GameConfig.GROUND_Y) {
                    birdY = GameConfig.GROUND_Y - GameConfig.BIRD_HIT_RADIUS
                    birdVelocity = 0f
                    shakeIntensity = max(shakeIntensity, 5f)
                    spawnGroundDustBurst()
                    finishGameOver()
                }
            }

            GamePhase.GAME_OVER -> {
                // Keep subtle clouds drifting gently on Game Over screen
                updateClouds(18f, dt)
            }

            GamePhase.PAUSED -> Unit
        }
    }

    private fun applyFlapImpulse() {
        birdVelocity = GameConfig.FLAP_VELOCITY
        birdRotationDeg = -28f
        birdScaleX = 1.16f
        birdScaleY = 0.84f
        wingFrameIndex = 0
        wingTimer = 0f
        spawnFlapPuffs()
        onFlap()
    }

    private fun triggerDeath(hitPipe: Boolean) {
        onHit()
        flashAlpha = 0.82f
        shakeIntensity = if (hitPipe) 9.5f else 6.5f
        hitStopTimer = GameConfig.HIT_STOP_SECONDS
        spawnImpactBurst()

        if (hitPipe) {
            phase = GamePhase.DYING
            birdVelocity = -170f // crisp small knock-up bounce before tumbling down
            fallSoundPlayed = false
        } else {
            finishGameOver()
        }
    }

    private fun finishGameOver() {
        phase = GamePhase.GAME_OVER
        totalRuns += 1
        if (score > bestScore) {
            bestScore = score
            isNewBest = true
        }
        onGameOver(score, bestScore, isNewBest, totalRuns)
    }

    private fun scrollWorld(speed: Float, dt: Float) {
        groundOffset = (groundOffset + speed * dt) % 32f
        skylineOffset = (skylineOffset + speed * 0.14f * dt) % 240f
        bushOffset = (bushOffset + speed * 0.32f * dt) % 160f
        updateClouds(speed * 0.18f, dt)
    }

    private fun updateClouds(speed: Float, dt: Float) {
        for (i in clouds.indices) {
            val c = clouds[i]
            var nx = c.x - speed * c.speedFactor * dt
            if (nx < -90f) {
                nx = worldWidth + rng.nextFloat() * 60f + 20f
                clouds[i] = c.copy(
                    x = nx,
                    y = 58f + rng.nextFloat() * 165f,
                    scale = 1.6f + rng.nextFloat() * 1.1f
                )
            } else {
                clouds[i] = c.copy(x = nx)
            }
        }
    }

    private fun updatePipes(speed: Float, dt: Float) {
        val iterator = pipes.listIterator()
        var rightmostX = 0f
        while (iterator.hasNext()) {
            val p = iterator.next()
            val movedX = p.x - speed * dt
            var passed = p.passed
            if (!passed && movedX + p.width < birdX - 4f) {
                passed = true
                score += 1
                scorePopTimer = 1f
                spawnScoreBurst(birdX + 8f, birdY - 12f)
                floatingScores.add(
                    FloatingScore(
                        x = birdX,
                        y = birdY - 26f,
                        text = "+1",
                        life = 0.65f,
                        maxLife = 0.65f
                    )
                )
                onScore(score)
            }
            if (movedX + p.width < -30f) {
                iterator.remove()
            } else {
                iterator.set(p.copy(x = movedX, passed = passed))
                if (movedX > rightmostX) rightmostX = movedX
            }
        }

        val spacing = currentPipeSpacing()
        if (pipes.isEmpty() || rightmostX < worldWidth + GameConfig.PIPE_WIDTH - spacing) {
            val spawnX = max(worldWidth + 24f, rightmostX + spacing)
            pipes.add(createPipe(spawnX))
        }
    }

    private fun spawnInitialPipes() {
        val firstX = worldWidth + 90f
        val spacing = currentPipeSpacing()
        pipes.add(createPipe(firstX))
        pipes.add(createPipe(firstX + spacing))
    }

    private fun createPipe(x: Float): Pipe {
        val gapHeight = currentPipeGap()
        val minCenter = GameConfig.MIN_GAP_MARGIN_TOP + gapHeight * 0.5f
        val maxCenter = GameConfig.GROUND_Y - GameConfig.MIN_GAP_MARGIN_BOTTOM - gapHeight * 0.5f
        val safeMin = min(minCenter, maxCenter)
        val safeMax = max(minCenter, maxCenter)

        val delta = (rng.nextFloat() * 2f - 1f) * GameConfig.MAX_GAP_DELTA_Y
        val target = (lastGapCenterY + delta).coerceIn(safeMin, safeMax)
        // Slight bias away from repeating exact same height
        val finalCenter = if (abs(target - lastGapCenterY) < 24f) {
            if (target > (safeMin + safeMax) * 0.5f) {
                (target - 46f).coerceIn(safeMin, safeMax)
            } else {
                (target + 46f).coerceIn(safeMin, safeMax)
            }
        } else {
            target
        }
        lastGapCenterY = finalCenter

        return Pipe(
            id = nextPipeId++,
            x = x,
            gapCenterY = finalCenter,
            gapHeight = gapHeight,
            width = GameConfig.PIPE_WIDTH,
            passed = false
        )
    }

    private fun checkPipeCollision(): Boolean {
        val cx = birdX
        val cy = birdY
        val r = GameConfig.BIRD_HIT_RADIUS
        for (pipe in pipes) {
            val left = pipe.x + 2f
            val right = pipe.x + pipe.width - 2f
            val topBottom = pipe.gapCenterY - pipe.gapHeight * 0.5f
            val bottomTop = pipe.gapCenterY + pipe.gapHeight * 0.5f

            if (circleRectOverlap(cx, cy, r, left, -200f, right, topBottom) ||
                circleRectOverlap(cx, cy, r, left, bottomTop, right, GameConfig.GROUND_Y + 40f)
            ) {
                return true
            }
        }
        return false
    }

    private fun circleRectOverlap(
        cx: Float,
        cy: Float,
        r: Float,
        left: Float,
        top: Float,
        right: Float,
        bottom: Float
    ): Boolean {
        val closestX = cx.coerceIn(left, right)
        val closestY = cy.coerceIn(top, bottom)
        val dx = cx - closestX
        val dy = cy - closestY
        return dx * dx + dy * dy <= r * r
    }

    private fun advanceWing(dt: Float, flapRate: Float) {
        wingTimer += dt * flapRate
        if (wingTimer >= 1f) {
            wingTimer -= 1f
            wingFrameIndex = (wingFrameIndex + 1) % wingSequence.size
        }
    }

    private fun spawnFlapPuffs() {
        repeat(4) { i ->
            particles.add(
                Particle(
                    x = birdX - 8f + (rng.nextFloat() * 8f - 4f),
                    y = birdY + 10f,
                    vx = -48f - rng.nextFloat() * 44f + i * 6f,
                    vy = 32f + rng.nextFloat() * 52f,
                    size = 4f + rng.nextFloat() * 3f,
                    life = 0.28f + rng.nextFloat() * 0.14f,
                    maxLife = 0.42f,
                    color = if (i % 2 == 0) Color(0xEEFFFFFF) else Color(0xCCD8F0F2),
                    gravityScale = -0.05f
                )
            )
        }
    }

    private fun spawnScoreBurst(x: Float, y: Float) {
        val colors = arrayOf(
            Color(0xFFFFF07C),
            Color(0xFFFFC93C),
            Color(0xFFFFFFFF)
        )
        repeat(8) { i ->
            val angle = (i / 8f) * (2f * PI.toFloat()) + rng.nextFloat() * 0.25f
            val speed = 65f + rng.nextFloat() * 55f
            particles.add(
                Particle(
                    x = x,
                    y = y,
                    vx = kotlin.math.cos(angle) * speed,
                    vy = sin(angle) * speed - 25f,
                    size = 4f + (i % 2) * 2f,
                    life = 0.45f,
                    maxLife = 0.45f,
                    color = colors[i % colors.size],
                    gravityScale = 0.18f
                )
            )
        }
    }

    private fun spawnImpactBurst() {
        val colors = arrayOf(
            Color(0xFFFFFFFF),
            Color(0xFFFFD166),
            Color(0xFFFF6B4A)
        )
        repeat(12) { i ->
            val angle = rng.nextFloat() * (2f * PI.toFloat())
            val speed = 80f + rng.nextFloat() * 140f
            particles.add(
                Particle(
                    x = birdX,
                    y = birdY,
                    vx = kotlin.math.cos(angle) * speed,
                    vy = sin(angle) * speed - 40f,
                    size = 4f + rng.nextFloat() * 4f,
                    life = 0.45f + rng.nextFloat() * 0.25f,
                    maxLife = 0.7f,
                    color = colors[i % colors.size],
                    gravityScale = 0.45f
                )
            )
        }
    }

    private fun spawnGroundDustBurst() {
        repeat(8) {
            particles.add(
                Particle(
                    x = birdX + (rng.nextFloat() * 20f - 10f),
                    y = GameConfig.GROUND_Y - 2f,
                    vx = (rng.nextFloat() * 2f - 1f) * 90f,
                    vy = -40f - rng.nextFloat() * 75f,
                    size = 4f + rng.nextFloat() * 3f,
                    life = 0.38f,
                    maxLife = 0.38f,
                    color = Color(0xFFEAE1A4),
                    gravityScale = 0.35f
                )
            )
        }
    }

    private fun updateParticles(dt: Float) {
        val it = particles.listIterator()
        while (it.hasNext()) {
            val p = it.next()
            val nextLife = p.life - dt
            if (nextLife <= 0f) {
                it.remove()
            } else {
                it.set(
                    p.copy(
                        x = p.x + p.vx * dt,
                        y = p.y + p.vy * dt,
                        vy = p.vy + GameConfig.GRAVITY * p.gravityScale * dt,
                        life = nextLife
                    )
                )
            }
        }
    }

    private fun updateFloatingScores(dt: Float) {
        val it = floatingScores.listIterator()
        while (it.hasNext()) {
            val fs = it.next()
            val nextLife = fs.life - dt
            if (nextLife <= 0f) {
                it.remove()
            } else {
                it.set(fs.copy(y = fs.y - 46f * dt, life = nextLife))
            }
        }
    }

    private fun seedClouds() {
        clouds.clear()
        val count = 5
        for (i in 0 until count) {
            clouds.add(
                Cloud(
                    x = i * (worldWidth / count) + rng.nextFloat() * 40f,
                    y = 64f + (i % 3) * 58f + rng.nextFloat() * 24f,
                    scale = 1.9f + (i % 2) * 0.65f,
                    speedFactor = 0.65f + (i % 3) * 0.25f,
                    variant = i % 2
                )
            )
        }
    }

    private fun currentPipeSpeed(): Float =
        (GameConfig.BASE_PIPE_SPEED + score * GameConfig.PIPE_SPEED_PER_POINT)
            .coerceAtMost(GameConfig.MAX_PIPE_SPEED)

    private fun currentPipeGap(): Float =
        (GameConfig.BASE_PIPE_GAP - score * GameConfig.GAP_SHRINK_PER_POINT)
            .coerceAtLeast(GameConfig.MIN_PIPE_GAP)

    private fun currentPipeSpacing(): Float =
        (GameConfig.BASE_PIPE_SPACING - score * 0.45f)
            .coerceAtLeast(GameConfig.MIN_PIPE_SPACING)

    private fun computeBirdX(width: Float): Float = (width * 0.28f).coerceIn(82f, 220f)

    private fun targetSkyFor(mode: SkyMode, currentScore: Int): Float = when (mode) {
        SkyMode.DAY -> 0f
        SkyMode.DUSK -> 1f
        SkyMode.NIGHT -> 2f
        SkyMode.AUTO -> when ((currentScore / 10) % 3) {
            0 -> 0f
            1 -> 1f
            else -> 2f
        }
    }

    private fun snapshot(): GameSnapshot {
        val popScale = if (scorePopTimer > 0f) {
            1f + sin(scorePopTimer * PI.toFloat()) * 0.34f
        } else {
            1f
        }
        return GameSnapshot(
            phase = phase,
            worldWidth = worldWidth,
            worldHeight = GameConfig.VIRTUAL_HEIGHT,
            groundY = GameConfig.GROUND_Y,
            birdX = birdX,
            birdY = birdY,
            birdVelocity = birdVelocity,
            birdRotationDeg = birdRotationDeg,
            birdScaleX = birdScaleX,
            birdScaleY = birdScaleY,
            wingFrame = wingSequence[wingFrameIndex],
            groundOffset = groundOffset,
            skylineOffset = skylineOffset,
            bushOffset = bushOffset,
            skyBlend = skyBlend,
            score = score,
            bestScore = bestScore,
            isNewBest = isNewBest,
            totalRuns = totalRuns,
            scorePopScale = popScale,
            flashAlpha = flashAlpha,
            shakeX = shakeX,
            shakeY = shakeY,
            elapsedTime = elapsedTime,
            pipes = pipes.toList(),
            clouds = clouds.toList(),
            particles = particles.toList(),
            floatingScores = floatingScores.toList()
        )
    }
}
