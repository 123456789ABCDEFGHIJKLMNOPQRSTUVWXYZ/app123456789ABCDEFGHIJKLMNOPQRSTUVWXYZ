package com.example.ui

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.BirdSkin
import com.example.game.MedalTier
import com.example.game.PixelSprites
import com.example.ui.theme.ArcadeGreen
import com.example.ui.theme.ArcadeGreenDark
import com.example.ui.theme.ArcadeGreenLight
import com.example.ui.theme.PixelCream
import com.example.ui.theme.PixelCreamLight
import com.example.ui.theme.PixelCreamShadow
import com.example.ui.theme.PixelInk
import com.example.ui.theme.PixelWhite
import com.example.ui.theme.PressStartFontFamily
import com.example.ui.theme.SilkscreenFontFamily

/**
 * Bold retro pixel text rendered with a thick crisp dark outline and hard drop shadow.
 */
@Composable
fun OutlinedPixelText(
    text: String,
    fontSize: TextUnit,
    modifier: Modifier = Modifier,
    color: Color = PixelWhite,
    outlineColor: Color = PixelInk,
    shadowOffset: Dp = 3.dp,
    outlineWidthPx: Float = 8f,
    useDisplayFont: Boolean = true,
    textAlign: TextAlign = TextAlign.Center
) {
    val family = if (useDisplayFont) PressStartFontFamily else SilkscreenFontFamily
    val baseStyle = TextStyle(
        fontFamily = family,
        fontSize = fontSize,
        textAlign = textAlign,
        letterSpacing = 1.sp
    )
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        // Hard drop shadow
        Text(
            text = text,
            style = baseStyle.copy(
                color = outlineColor,
                drawStyle = Stroke(width = outlineWidthPx, join = StrokeJoin.Round)
            ),
            modifier = Modifier.offset(x = shadowOffset, y = shadowOffset)
        )
        // Outer crisp outline
        Text(
            text = text,
            style = baseStyle.copy(
                color = outlineColor,
                drawStyle = Stroke(width = outlineWidthPx, join = StrokeJoin.Round)
            )
        )
        // Bright foreground fill
        Text(
            text = text,
            style = baseStyle.copy(color = color)
        )
    }
}

/**
 * Layered retro arcade parchment card with crisp ink border and inner bevel highlight.
 */
@Composable
fun PixelCard(
    modifier: Modifier = Modifier,
    backgroundColor: Color = PixelCream,
    content: @Composable () -> Unit
) {
    Box(modifier = modifier) {
        // Hard offset shadow
        Box(
            modifier = Modifier
                .matchParentSize()
                .offset(x = 5.dp, y = 5.dp)
                .background(Color(0x662B1B17))
        )
        // Outer ink frame
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(PixelInk)
                .padding(3.dp)
        ) {
            // Inner bevel surface
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(backgroundColor)
                    .border(2.dp, PixelCreamLight)
                    .padding(bottom = 2.dp)
            ) {
                content()
                Spacer(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .background(PixelCreamShadow)
                )
            }
        }
    }
}

/**
 * Tactile beveled retro pixel button with visible press depression and 48dp+ touch target.
 */
@Composable
fun PixelButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String = "pixel_button",
    backgroundColor: Color = ArcadeGreen,
    highlightColor: Color = ArcadeGreenLight,
    shadowColor: Color = ArcadeGreenDark,
    textColor: Color = PixelWhite,
    icon: ImageVector? = null,
    fontSize: TextUnit = 13.sp
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressOffset by animateDpAsState(
        targetValue = if (isPressed) 3.dp else 0.dp,
        animationSpec = spring(stiffness = 1200f),
        label = "pixel_btn_press"
    )

    Box(
        modifier = modifier
            .defaultMinSize(minWidth = 88.dp, minHeight = 52.dp)
            .testTag(testTag)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = true, color = PixelWhite),
                role = Role.Button,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        // Hard bottom shadow plinth
        Box(
            modifier = Modifier
                .matchParentSize()
                .padding(top = 4.dp)
                .background(PixelInk)
        )
        // Raised button face
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 4.dp)
                .offset(y = pressOffset)
                .background(PixelInk)
                .padding(3.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Top bevel highlight
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .background(highlightColor)
                )
                // Main face
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(backgroundColor)
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (icon != null) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = textColor,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Text(
                        text = text,
                        style = MaterialTheme.typography.labelLarge.copy(
                            color = textColor,
                            fontSize = fontSize
                        ),
                        maxLines = 1
                    )
                }
                // Bottom bevel shade
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .background(shadowColor)
                )
            }
        }
    }
}

/**
 * Compact 48dp square beveled retro icon button for Pause, Sound, Sky Mode, and Home controls.
 */
@Composable
fun PixelIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String = "pixel_icon_button",
    backgroundColor: Color = PixelCream,
    tint: Color = PixelInk
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressOffset by animateDpAsState(
        targetValue = if (isPressed) 2.dp else 0.dp,
        animationSpec = spring(stiffness = 1200f),
        label = "pixel_icon_press"
    )

    Box(
        modifier = modifier
            .size(48.dp)
            .testTag(testTag)
            .semantics { this.contentDescription = contentDescription }
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = true, color = PixelWhite),
                role = Role.Button,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        // Hard shadow
        Box(
            modifier = Modifier
                .size(40.dp)
                .offset(x = 2.dp, y = 3.dp)
                .background(Color(0x662B1B17))
        )
        Box(
            modifier = Modifier
                .size(40.dp)
                .offset(y = pressOffset)
                .background(PixelInk)
                .padding(2.5.dp)
        ) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(backgroundColor)
                    .border(1.5.dp, PixelCreamLight),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

/**
 * Row of live pixel-art bird skin swatches (each enforces a 48dp touch target).
 */
@Composable
fun BirdSkinSelector(
    selectedSkin: BirdSkin,
    onSelectSkin: (BirdSkin) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        BirdSkin.entries.forEach { skin ->
            val isSelected = skin == selectedSkin
            val sprite = remember(skin) { PixelSprites.getBirdFrames(skin)[1] }
            val skinName = stringResource(skin.labelRes)
            val skinLabel = stringResource(com.example.R.string.cd_bird_skin, skinName)
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .testTag("skin_button_${skin.id}")
                    .semantics { contentDescription = skinLabel }
                    .clickable(
                        role = Role.RadioButton,
                        onClick = { onSelectSkin(skin) }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .background(if (isSelected) PixelInk else Color(0x882B1B17))
                        .padding(if (isSelected) 3.dp else 2.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(if (isSelected) PixelCreamLight else Color(0xCCF0EBC0)),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.size(width = 30.dp, height = 22.dp)) {
                            drawImage(
                                image = sprite,
                                srcOffset = IntOffset.Zero,
                                srcSize = IntSize(sprite.width, sprite.height),
                                dstOffset = IntOffset.Zero,
                                dstSize = IntSize(size.width.toInt(), size.height.toInt()),
                                filterQuality = FilterQuality.None
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Crisp pixel medal badge drawn with nearest-neighbor scaling.
 */
@Composable
fun MedalBadge(
    tier: MedalTier,
    modifier: Modifier = Modifier
) {
    val bmp = remember(tier) { PixelSprites.getMedal(tier) }
    Box(
        modifier = modifier
            .size(56.dp)
            .background(PixelCreamShadow)
            .border(2.dp, PixelInk),
        contentAlignment = Alignment.Center
    ) {
        if (bmp != null) {
            Canvas(modifier = Modifier.size(44.dp)) {
                drawImage(
                    image = bmp,
                    srcOffset = IntOffset.Zero,
                    srcSize = IntSize(bmp.width, bmp.height),
                    dstOffset = IntOffset.Zero,
                    dstSize = IntSize(size.width.toInt(), size.height.toInt()),
                    filterQuality = FilterQuality.None
                )
            }
        } else {
            Text(
                text = "?",
                style = MaterialTheme.typography.headlineMedium.copy(
                    color = Color(0xFF8C8454)
                )
            )
        }
    }
}
