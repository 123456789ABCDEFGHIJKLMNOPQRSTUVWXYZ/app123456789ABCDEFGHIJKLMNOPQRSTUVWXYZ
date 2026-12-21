package com.example.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.sp
import com.example.game.BirdSkin
import com.example.game.GameConfig
import com.example.game.GameSnapshot
import com.example.game.GameStar
import com.example.game.Pipe
import com.example.game.PixelSprites
import com.example.ui.theme.GroundSoil
import com.example.ui.theme.PipeDeep
import com.example.ui.theme.PipeLight
import com.example.ui.theme.PipeMid
import com.example.ui.theme.PipeOutline
import com.example.ui.theme.PipeDark
import com.example.ui.theme.PipeShadow
import com.example.ui.theme.PressStartFontFamily
import com.example.ui.theme.SkyDayHorizon
import com.example.ui.theme.SkyDayLow
import com.example.ui.theme.SkyDayMid
import com.example.ui.theme.SkyDayTop
import com.example.ui.theme.SkyDuskHorizon
import com.example.ui.theme.SkyDuskLow
import com.example.ui.theme.SkyDuskMid
import com.example.ui.theme.SkyDuskTop
import com.example.ui.theme.SkyNightHorizon
import com.example.ui.theme.SkyNightLow
import com.example.ui.theme.SkyNightMid
import com.example.ui.theme.SkyNightTop
import kotlin.math.ceil
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/**
 * Full-bleed nearest-neighbor retro pixel art game renderer.
 */
@Composable
fun GameCanvas(
    snapshot: GameSnapshot,
    selectedSkin: BirdSkin,
    modifier: Modifier = Modifier
) {
    val birdFrames = remember(selectedSkin) { PixelSprites.getBirdFrames(selectedSkin) }
    val cloudLarge = remember { PixelSprites.getCloud(0) }
    val cloudSmall = remember { PixelSprites.getCloud(1) }
    val groundTile = remember { PixelSprites.getGroundTile() }
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current

    val stars = remember {
        val rng = Random(1337)
        List(34) {
            GameStar(
                xFraction = rng.nextFloat(),
                yFraction = rng.nextFloat() * 0.62f,
                sizePx = if (it % 4 == 0) 4f else if (it % 2 == 0) 3f else 2f,
                twinkleOffset = rng.nextFloat() * 6.28f,
                twinkleSpeed = 1.6f + rng.nextFloat() * 2.4f
            )
        }
    }

    val floatingScoreStyle = remember(density) {
        TextStyle(
            fontFamily = PressStartFontFamily,
            fontSize = 11.sp,
            color = Color.White
        )
    }
    val floatingShadowStyle = remember(density) {
        TextStyle(
            fontFamily = PressStartFontFamily,
            fontSize = 11.sp,
            color = Color(0xFF2B1B17)
        )
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        val scale = size.height / GameConfig.VIRTUAL_HEIGHT
        val virtualWidth = size.width / scale

        // Apply world shake transform
        withTransform({
            scale(scale, scale, pivot = Offset.Zero)
            translate(left = snapshot.shakeX, top = snapshot.shakeY)
        }) {
            val blend = snapshot.skyBlend.coerceIn(0f, 2f)

            // 1. Stepped retro sky bands
            drawSkyBands(virtualWidth, snapshot.groundY, blend)

            // 2. Stars (visible at dusk/night)
            val starAlpha = ((blend - 0.55f) / 1.1f).coerceIn(0f, 1f)
            if (starAlpha > 0.02f) {
                drawStars(stars, virtualWidth, snapshot.groundY, snapshot.elapsedTime, starAlpha)
            }

            // 3. Sun or Pixel Moon
            drawCelestialBody(virtualWidth, snapshot.groundY, blend)

            // 4. Parallax drifting pixel clouds
            val cloudTintAlpha = lerpFloat(1f, 0.42f, (blend / 2f).coerceIn(0f, 1f))
            for (cloud in snapshot.clouds) {
                val bmp = if (cloud.variant % 2 == 0) cloudLarge else cloudSmall
                val dstW = (bmp.width * cloud.scale).roundToInt()
                val dstH = (bmp.height * cloud.scale).roundToInt()
                drawImage(
                    image = bmp,
                    srcOffset = IntOffset.Zero,
                    srcSize = IntSize(bmp.width, bmp.height),
                    dstOffset = IntOffset(cloud.x.roundToInt(), cloud.y.roundToInt()),
                    dstSize = IntSize(dstW, dstH),
                    alpha = cloudTintAlpha,
                    filterQuality = FilterQuality.None
                )
            }

            // 5. Parallax pixel city skyline
            drawCitySkyline(virtualWidth, snapshot.groundY, snapshot.skylineOffset, blend)

            // 6. Layered pixel bushes right behind ground
            drawBushes(virtualWidth, snapshot.groundY, snapshot.bushOffset, blend)

            // 7. Pipes
            for (pipe in snapshot.pipes) {
                drawRetroPipe(pipe, snapshot.groundY)
            }

            // 8. Scrolling pixel ground tile
            drawGround(groundTile, virtualWidth, snapshot.groundY, snapshot.groundOffset)

            // 9. Particles behind/around bird
            for (p in snapshot.particles) {
                val alpha = (p.life / p.maxLife).coerceIn(0f, 1f)
                val half = p.size * 0.5f
                drawRect(
                    color = p.color.copy(alpha = p.color.alpha * alpha),
                    topLeft = Offset(p.x - half, p.y - half),
                    size = Size(p.size, p.size)
                )
            }

            // 10. Animated pixel bird
            val frameBmp = birdFrames[snapshot.wingFrame.coerceIn(0, birdFrames.lastIndex)]
            drawBird(frameBmp, snapshot)

            // 11. Floating "+1" pixel score popups
            for (fs in snapshot.floatingScores) {
                val alpha = (fs.life / fs.maxLife).coerceIn(0f, 1f)
                val layoutShadow = textMeasurer.measure(fs.text, floatingShadowStyle)
                val layoutMain = textMeasurer.measure(fs.text, floatingScoreStyle)
                val tx = fs.x - layoutMain.size.width * 0.5f
                val ty = fs.y - layoutMain.size.height * 0.5f
                drawText(
                    textLayoutResult = layoutShadow,
                    topLeft = Offset(tx + 2f, ty + 2f),
                    alpha = alpha
                )
                drawText(
                    textLayoutResult = layoutMain,
                    topLeft = Offset(tx, ty),
                    alpha = alpha
                )
            }
        }

        // 12. Full-screen white impact flash
        if (snapshot.flashAlpha > 0.01f) {
            drawRect(
                color = Color.White.copy(alpha = snapshot.flashAlpha),
                topLeft = Offset.Zero,
                size = size
            )
        }
    }
}

private fun DrawScope.drawSkyBands(width: Float, groundY: Float, blend: Float) {
    val (top, mid, low, horizon) = if (blend <= 1f) {
        SkyPalette(
            lerp(SkyDayTop, SkyDuskTop, blend),
            lerp(SkyDayMid, SkyDuskMid, blend),
            lerp(SkyDayLow, SkyDuskLow, blend),
            lerp(SkyDayHorizon, SkyDuskHorizon, blend)
        )
    } else {
        val t = (blend - 1f).coerceIn(0f, 1f)
        SkyPalette(
            lerp(SkyDuskTop, SkyNightTop, t),
            lerp(SkyDuskMid, SkyNightMid, t),
            lerp(SkyDuskLow, SkyNightLow, t),
            lerp(SkyDuskHorizon, SkyNightHorizon, t)
        )
    }

    // Crisp horizontal retro sky bands instead of blurry gradient
    val bands = listOf(
        0f to 0.30f to top,
        0.30f to 0.62f to mid,
        0.62f to 0.84f to low,
        0.84f to 1.0f to horizon
    )
    for ((range, color) in bands) {
        val y0 = groundY * range.first
        val y1 = groundY * range.second
        drawRect(
            color = color,
            topLeft = Offset(-24f, y0 - 1f),
            size = Size(width + 48f, (y1 - y0) + 2f)
        )
    }
    // Subtle retro pixel dither dots on band seams
    val step = 12f
    val seamColors = listOf(mid to 0.30f, low to 0.62f, horizon to 0.84f)
    for ((dotColor, frac) in seamColors) {
        val seamY = groundY * frac
        var x = -12f
        var toggle = false
        while (x < width + 24f) {
            if (toggle) {
                drawRect(
                    color = dotColor,
                    topLeft = Offset(x, seamY - 4f),
                    size = Size(4f, 4f)
                )
            }
            toggle = !toggle
            x += step
        }
    }
}

private fun DrawScope.drawStars(
    stars: List<GameStar>,
    width: Float,
    groundY: Float,
    time: Float,
    masterAlpha: Float
) {
    for (s in stars) {
        val twinkle = 0.45f + 0.55f * (0.5f + 0.5f * sin(time * s.twinkleSpeed + s.twinkleOffset))
        val alpha = (masterAlpha * twinkle).coerceIn(0f, 1f)
        drawRect(
            color = Color(0xFFFFFCE0).copy(alpha = alpha),
            topLeft = Offset(s.xFraction * width, s.yFraction * groundY),
            size = Size(s.sizePx, s.sizePx)
        )
    }
}

private fun DrawScope.drawCelestialBody(width: Float, groundY: Float, blend: Float) {
    val bx = width * 0.78f
    if (blend < 1.35f) {
        // Retro stepped pixel Sun sinking gently from Day -> Dusk
        val t = (blend / 1.35f).coerceIn(0f, 1f)
        val by = lerpFloat(92f, groundY - 126f, t)
        val alpha = lerpFloat(1f, 0.25f, ((blend - 0.8f) / 0.55f).coerceIn(0f, 1f))
        val outer = lerp(Color(0xFFFFEA85), Color(0xFFFF8F4A), t).copy(alpha = alpha * 0.35f)
        val core = lerp(Color(0xFFFFF5B8), Color(0xFFFFC15E), t).copy(alpha = alpha)
        // Glow square halo
        drawRect(outer, Offset(bx - 28f, by - 28f), Size(56f, 56f))
        // Pixel octagon sun
        drawRect(core, Offset(bx - 16f, by - 20f), Size(32f, 40f))
        drawRect(core, Offset(bx - 20f, by - 16f), Size(40f, 32f))
        drawRect(Color.White.copy(alpha = alpha * 0.65f), Offset(bx - 10f, by - 12f), Size(10f, 8f))
    } else {
        // Retro pixel crescent Moon at night
        val alpha = ((blend - 1.35f) / 0.5f).coerceIn(0f, 1f)
        val by = 92f
        val moonColor = Color(0xFFFFF6CC).copy(alpha = alpha)
        val cutColor = lerp(SkyDuskTop, SkyNightTop, (blend - 1f).coerceIn(0f, 1f))
        drawRect(Color(0x33FFF6CC).copy(alpha = alpha * 0.25f), Offset(bx - 26f, by - 26f), Size(52f, 52f))
        drawRect(moonColor, Offset(bx - 14f, by - 18f), Size(28f, 36f))
        drawRect(moonColor, Offset(bx - 18f, by - 14f), Size(36f, 28f))
        // Bite cutout for crescent shape
        drawRect(cutColor, Offset(bx - 2f, by - 18f), Size(22f, 26f))
        drawRect(cutColor, Offset(bx + 2f, by - 20f), Size(18f, 22f))
    }
}

private fun DrawScope.drawCitySkyline(
    width: Float,
    groundY: Float,
    offset: Float,
    blend: Float
) {
    val tileWidth = 240f
    val buildingColor = if (blend <= 1f) {
        lerp(Color(0xFF93DCD8), Color(0xFF6B4C72), blend)
    } else {
        lerp(Color(0xFF6B4C72), Color(0xFF1A2C47), (blend - 1f).coerceIn(0f, 1f))
    }
    val highlightColor = if (blend <= 1f) {
        lerp(Color(0xFFB7ECE6), Color(0xFF8C627F), blend)
    } else {
        lerp(Color(0xFF8C627F), Color(0xFF284166), (blend - 1f).coerceIn(0f, 1f))
    }
    val windowAlpha = ((blend - 0.3f) / 1.1f).coerceIn(0f, 1f)
    val windowColor = Color(0xFFFFE57F).copy(alpha = windowAlpha * 0.85f)

    // (x, width, height) within 240px repeating tile
    val blocks = arrayOf(
        floatArrayOf(0f, 32f, 68f),
        floatArrayOf(28f, 26f, 92f),
        floatArrayOf(50f, 38f, 54f),
        floatArrayOf(84f, 30f, 108f),
        floatArrayOf(110f, 34f, 74f),
        floatArrayOf(140f, 24f, 88f),
        floatArrayOf(160f, 40f, 62f),
        floatArrayOf(196f, 28f, 98f),
        floatArrayOf(220f, 24f, 58f)
    )

    var startX = -offset
    while (startX < width + tileWidth) {
        for (b in blocks) {
            val bx = startX + b[0]
            val bw = b[1]
            val bh = b[2]
            val by = groundY - bh - 26f
            drawRect(buildingColor, Offset(bx, by), Size(bw, bh + 30f))
            drawRect(highlightColor, Offset(bx, by), Size(4f, bh + 30f))
            drawRect(highlightColor, Offset(bx, by), Size(bw, 3f))

            if (windowAlpha > 0.05f) {
                var wy = by + 10f
                while (wy < groundY - 40f) {
                    var wx = bx + 7f
                    while (wx < bx + bw - 8f) {
                        if (((wx.toInt() + wy.toInt()) / 7) % 3 != 0) {
                            drawRect(windowColor, Offset(wx, wy), Size(4f, 5f))
                        }
                        wx += 9f
                    }
                    wy += 12f
                }
            }
        }
        startX += tileWidth
    }
}

private fun DrawScope.drawBushes(
    width: Float,
    groundY: Float,
    offset: Float,
    blend: Float
) {
    val tileWidth = 160f
    val mainBush = if (blend <= 1f) {
        lerp(Color(0xFF6EC45C), Color(0xFF477845), blend)
    } else {
        lerp(Color(0xFF477845), Color(0xFF1F4037), (blend - 1f).coerceIn(0f, 1f))
    }
    val topBush = if (blend <= 1f) {
        lerp(Color(0xFF8EE06E), Color(0xFF629452), blend)
    } else {
        lerp(Color(0xFF629452), Color(0xFF2B5948), (blend - 1f).coerceIn(0f, 1f))
    }

    var startX = -offset
    while (startX < width + tileWidth) {
        // Chunky pixel-stepped bush mounds
        val mounds = arrayOf(
            floatArrayOf(6f, 44f, 34f),
            floatArrayOf(40f, 58f, 44f),
            floatArrayOf(90f, 46f, 30f),
            floatArrayOf(128f, 40f, 38f)
        )
        for (m in mounds) {
            val mx = startX + m[0]
            val mw = m[1]
            val mh = m[2]
            drawRect(mainBush, Offset(mx, groundY - mh + 10f), Size(mw, mh))
            drawRect(mainBush, Offset(mx + 6f, groundY - mh + 4f), Size(mw - 12f, mh))
            drawRect(topBush, Offset(mx + 6f, groundY - mh + 4f), Size(mw - 12f, 6f))
            drawRect(topBush, Offset(mx + 12f, groundY - mh), Size(mw - 24f, 6f))
        }
        startX += tileWidth
    }
}

private fun DrawScope.drawRetroPipe(pipe: Pipe, groundY: Float) {
    val border = 3f
    val capHeight = 28f
    val capOverhang = 5f

    val topBottom = pipe.gapCenterY - pipe.gapHeight * 0.5f
    val bottomTop = pipe.gapCenterY + pipe.gapHeight * 0.5f

    // Top Pipe shaft (extends far above top of screen)
    val topShaftTop = -240f
    val topShaftBottom = (topBottom - capHeight).coerceAtLeast(topShaftTop)
    drawPipeShaft(pipe.x, topShaftTop, pipe.width, topShaftBottom - topShaftTop, border)
    // Subtle overhang shadow beneath cap
    drawPipeCap(
        x = pipe.x - capOverhang,
        y = topBottom - capHeight,
        width = pipe.width + capOverhang * 2f,
        height = capHeight,
        border = border
    )
    // Cast shadow strip just above top cap
    drawRect(
        color = Color(0x33000000),
        topLeft = Offset(pipe.x + border, topBottom - capHeight - 5f),
        size = Size(pipe.width - border * 2f, 5f)
    )

    // Bottom Pipe cap & shaft
    drawPipeCap(
        x = pipe.x - capOverhang,
        y = bottomTop,
        width = pipe.width + capOverhang * 2f,
        height = capHeight,
        border = border
    )
    val bottomShaftY = bottomTop + capHeight
    if (bottomShaftY < groundY) {
        drawPipeShaft(pipe.x, bottomShaftY, pipe.width, groundY - bottomShaftY + 2f, border)
        // Overhang shadow strip right under bottom cap
        drawRect(
            color = Color(0x3D000000),
            topLeft = Offset(pipe.x + border, bottomShaftY),
            size = Size(pipe.width - border * 2f, 6f)
        )
    }
}

private fun DrawScope.drawPipeShaft(
    x: Float,
    y: Float,
    width: Float,
    height: Float,
    border: Float
) {
    if (height <= 0f) return
    val innerX = x + border
    val innerW = width - border * 2f
    // Outer dark ink border
    drawRect(PipeOutline, Offset(x, y), Size(width, height))
    // Base mid green fill
    drawRect(PipeMid, Offset(innerX, y), Size(innerW, height))
    // Crisp specular highlight bands (left side)
    drawRect(PipeLight, Offset(innerX + 4f, y), Size(10f, height))
    drawRect(Color(0xFFC2F582), Offset(innerX + 6f, y), Size(3f, height))
    // Shaded right edge bands
    drawRect(PipeDark, Offset(innerX + innerW - 18f, y), Size(18f, height))
    drawRect(PipeDeep, Offset(innerX + innerW - 10f, y), Size(10f, height))
    drawRect(PipeShadow, Offset(innerX + innerW - 4f, y), Size(4f, height))
}

private fun DrawScope.drawPipeCap(
    x: Float,
    y: Float,
    width: Float,
    height: Float,
    border: Float
) {
    val innerX = x + border
    val innerY = y + border
    val innerW = width - border * 2f
    val innerH = height - border * 2f
    drawRect(PipeOutline, Offset(x, y), Size(width, height))
    drawRect(PipeMid, Offset(innerX, innerY), Size(innerW, innerH))
    // Highlight bands
    drawRect(PipeLight, Offset(innerX + 5f, innerY), Size(12f, innerH))
    drawRect(Color(0xFFC8F78E), Offset(innerX + 7f, innerY), Size(4f, innerH))
    // Top rim sparkle
    drawRect(PipeLight, Offset(innerX, innerY), Size(innerW, 3f))
    // Dark shading bands (right side)
    drawRect(PipeDark, Offset(innerX + innerW - 20f, innerY), Size(20f, innerH))
    drawRect(PipeDeep, Offset(innerX + innerW - 11f, innerY), Size(11f, innerH))
    drawRect(PipeShadow, Offset(innerX + innerW - 4f, innerY), Size(4f, innerH))
}

private fun DrawScope.drawGround(
    tile: ImageBitmap,
    width: Float,
    groundY: Float,
    groundOffset: Float
) {
    val tileDrawW = 32
    val tileDrawH = 48
    val repeatW = tileDrawW
    val scaledOffset = groundOffset % repeatW
    val count = ceil((width + repeatW * 2f) / repeatW).toInt() + 1

    // Fill deeper area below tile so ultra-tall screens stay solid sand
    drawRect(
        color = GroundSoil,
        topLeft = Offset(-24f, groundY + tileDrawH - 4f),
        size = Size(width + 48f, GameConfig.GROUND_HEIGHT + 64f)
    )

    for (i in -1..count) {
        val dx = (i * repeatW - scaledOffset).roundToInt()
        drawImage(
            image = tile,
            srcOffset = IntOffset.Zero,
            srcSize = IntSize(tile.width, tile.height),
            dstOffset = IntOffset(dx, groundY.roundToInt()),
            dstSize = IntSize(tileDrawW + 1, tileDrawH),
            filterQuality = FilterQuality.None
        )
    }
}

private fun DrawScope.drawBird(frame: ImageBitmap, snapshot: GameSnapshot) {
    val drawW = GameConfig.BIRD_VISUAL_WIDTH
    val drawH = GameConfig.BIRD_VISUAL_HEIGHT
    withTransform({
        translate(left = snapshot.birdX, top = snapshot.birdY)
        rotate(degrees = snapshot.birdRotationDeg, pivot = Offset.Zero)
        scale(snapshot.birdScaleX, snapshot.birdScaleY, pivot = Offset.Zero)
    }) {
        drawImage(
            image = frame,
            srcOffset = IntOffset.Zero,
            srcSize = IntSize(frame.width, frame.height),
            dstOffset = IntOffset((-drawW * 0.5f).roundToInt(), (-drawH * 0.5f).roundToInt()),
            dstSize = IntSize(drawW.roundToInt(), drawH.roundToInt()),
            filterQuality = FilterQuality.None
        )
    }
}

private fun lerpFloat(start: Float, stop: Float, fraction: Float): Float =
    start + (stop - start) * fraction

private data class SkyPalette(
    val top: Color,
    val mid: Color,
    val low: Color,
    val horizon: Color
)
