package com.example.game

import android.graphics.Bitmap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb

/**
 * Generates crisp nearest-neighbor pixel art ImageBitmaps from clean character matrices.
 * All sprites are cached once so rendering stays zero-allocation at 60/120fps.
 */
object PixelSprites {

    private val outline = Color(0xFF2B1B17)
    private val eyeWhite = Color(0xFFFFFFFF)
    private val eyeShade = Color(0xFFE6EBF0)
    private val pupil = Color(0xFF1A1014)

    // 17x12 pixel art bird frames (wing up, mid, down)
    // Legend:
    // . transparent | O outline | H highlight | M main body | S shadow body
    // W wing light | w wing shadow | E eye white | e eye shade | P pupil
    // B beak top | b beak bottom | C cheek blush

    private val cleanBirdFrames: List<Array<String>> = listOf(
        // Frame 0: Wing Up
        arrayOf(
            "......OOOOOO.....",
            "....OOHHMMMEEO...",
            "...OHHMMMEeEEOO..",
            ".OOOHMMMMEEEEPO..",
            "OWWOHMMMMEEEEPO..",
            "OWWwOMMMMEEEEOO..",
            ".OwwOMMMMCBBBBBO.",
            ".OOSSMMMMCbOOObO.",
            "..OOSSSSSSbOOObO.",
            "...OOSSSSSSbbbO..",
            "....OOSSSSSSOO...",
            "......OOOOOO....."
        ),
        // Frame 1: Wing Mid
        arrayOf(
            "......OOOOOO.....",
            "....OOHHMMMEEO...",
            "...OHHMMMEeEEOO..",
            "..OHMMMMMEEEEPO..",
            ".OOHMMMMMEEEEPO..",
            ".OOWWWWMMEEEEOO..",
            "OWWWWWwOMMCBBBBBO",
            "OWwwwwOOMCbOOObO.",
            ".OOwwOSSSSbOOObO.",
            "..OOSSSSSSSbbbO..",
            "...OOSSSSSSOOO...",
            ".....OOOOOO......"
        ),
        // Frame 2: Wing Down
        arrayOf(
            "......OOOOOO.....",
            "....OOHHMMMEEO...",
            "...OHHMMMEeEEOO..",
            "..OHMMMMMEEEEPO..",
            ".OOHMMMMMEEEEPO..",
            ".OHMMMMMMEEEEOO..",
            ".OHMMMMMMMCBBBBBO",
            ".OOWWWWSSCbOOObO.",
            "OWWWwwOSSSSbOObO.",
            ".OwwwOSSSSSbbbO..",
            "..OOOSSSSSSOOO...",
            ".....OOOOOO......"
        )
    )

    private val cloudLarge = arrayOf(
        "........OOOOOO..........",
        "......OOXXXXXXOO........",
        ".....OXXXXXXXXXXO..OOO..",
        "...OOXXXXXXXXXXXXOOXXXO.",
        ".OOXXXXXXXXXXXXXXXXXXXXO",
        "OXXXXXXXXXXXXXXXXXXXXXXO",
        "OXXXXXXXXXXXXXXXXXXXXXXO",
        "OxxxxxxxxxxxxxxxxxxxxxxO",
        ".OOxxxxxxxxxxxxxxxxxxOO.",
        "...OOOOOOOOOOOOOOOOOO..."
    )

    private val cloudSmall = arrayOf(
        ".....OOOOO........",
        "...OOXXXXXOO......",
        "..OXXXXXXXXXO.OO..",
        ".OXXXXXXXXXXXOXXO.",
        "OXXXXXXXXXXXXXXXXO",
        "OxxxxxxxxxxxxxxxxO",
        ".OOxxxxxxxxxxxxOO.",
        "...OOOOOOOOOOOO..."
    )

    private val medalMatrix = arrayOf(
        ".....OOOOOO.....",
        "...OOHHHHHHOO...",
        "..OHHMMMMMMMdO..",
        ".OHHMMMMMMMMddO.",
        ".OHMMMLHMMMMddO.",
        "OHMMMLLHMMMMMmdO",
        "OHMMLLHHMMMMMMdO",
        "OHMMMHMM*MMMMMdO",
        "OHMMMMM***MMMMdO",
        "OHMMMM**M**MMMdO",
        ".OdMMMM*M*MMMddO",
        ".OdMMMM*M*MMMddO",
        "..OddMMMMMMMddO.",
        "...OOdddddddOO..",
        ".....OOOOOO.....",
        "................"
    )

    // 16x24 seamless repeating retro ground tile
    private val groundTileMatrix = arrayOf(
        "OOOOOOOOOOOOOOOO",
        "LLLLLLLLLLLLLLLL",
        "LLLLLLLLLLLLLLLL",
        "GGGLLLGGGGLLLGGG",
        "GGGGLLGGGGGLLGGG",
        "GGGGGGGGGGGGGGGG",
        "DDDDGGGGDDDDGGGG",
        "DDDDDDDDDDDDDDDD",
        "tttttttttttttttt",
        "SSSSSSSSSSSSSSSS",
        "SSSssSSSSSSssSSS",
        "SSSSSSSSSSSSSSSS",
        "SSSSSSSSSSSsSSSS",
        "SsSSSSSSSSSSSSSS",
        "SSSSSSSSsSSSSSSS",
        "SSSSSSSSSSSSSSSS",
        "SSsSSSSSSSSSSSss",
        "SSSSSSSSSSSSSSSS",
        "SSSSSSSssSSSSSSS",
        "SSSSSSSSSSSSSSSS",
        "ssSSSSSSSSsSSSSS",
        "SSSSSSSSSSSSSSSS",
        "SSSSSSSSSSSSsSSS",
        "SSSSSSSSSSSSSSSS"
    )

    private val birdCache = mutableMapOf<BirdSkin, List<ImageBitmap>>()
    private val medalCache = mutableMapOf<MedalTier, ImageBitmap>()
    private var cloudLargeCache: ImageBitmap? = null
    private var cloudSmallCache: ImageBitmap? = null
    private var groundTileCache: ImageBitmap? = null

    fun getBirdFrames(skin: BirdSkin): List<ImageBitmap> {
        return birdCache.getOrPut(skin) {
            val palette = mapOf(
                'O' to outline,
                'H' to skin.bodyHighlight,
                'M' to skin.bodyMain,
                'S' to skin.bodyShadow,
                'W' to skin.wingLight,
                'w' to skin.wingShadow,
                'E' to eyeWhite,
                'e' to eyeShade,
                'P' to pupil,
                'B' to skin.beakTop,
                'b' to skin.beakBottom,
                'C' to skin.cheekColor
            )
            cleanBirdFrames.map { matrix -> rasterize(matrix, palette) }
        }
    }

    fun getCloud(variant: Int): ImageBitmap {
        if (variant % 2 == 0) {
            cloudLargeCache?.let { return it }
            val palette = mapOf(
                'O' to Color(0x45355C7D),
                'X' to Color(0xF5FFFFFF),
                'x' to Color(0xFFD7EEF4)
            )
            return rasterize(cloudLarge, palette).also { cloudLargeCache = it }
        } else {
            cloudSmallCache?.let { return it }
            val palette = mapOf(
                'O' to Color(0x40355C7D),
                'X' to Color(0xEEFFFFFF),
                'x' to Color(0xFFCEEAF2)
            )
            return rasterize(cloudSmall, palette).also { cloudSmallCache = it }
        }
    }

    fun getGroundTile(): ImageBitmap {
        groundTileCache?.let { return it }
        val palette = mapOf(
            'O' to Color(0xFF2B1B17),
            'L' to Color(0xFF9CE659),
            'G' to Color(0xFF73BF2E),
            'D' to Color(0xFF558022),
            't' to Color(0xFFC29E4A),
            'S' to Color(0xFFDED895),
            's' to Color(0xFFC9BC71)
        )
        return rasterize(groundTileMatrix, palette).also { groundTileCache = it }
    }

    fun getMedal(tier: MedalTier): ImageBitmap? {
        if (tier == MedalTier.NONE) return null
        return medalCache.getOrPut(tier) {
            val (light, main, dark, star) = when (tier) {
                MedalTier.BRONZE -> Quad(
                    Color(0xFFF7B583), Color(0xFFCE7B42), Color(0xFF8A471E), Color(0xFFFFE0C2)
                )
                MedalTier.SILVER -> Quad(
                    Color(0xFFF5F8FA), Color(0xFFBFCAD4), Color(0xFF6E7E8C), Color(0xFFFFFFFF)
                )
                MedalTier.GOLD -> Quad(
                    Color(0xFFFFF299), Color(0xFFF7C93B), Color(0xFFB88014), Color(0xFFFFFFDE)
                )
                MedalTier.PLATINUM -> Quad(
                    Color(0xFFE3FDFF), Color(0xFF78E3F5), Color(0xFF2C8CA6), Color(0xFFFFFFFF)
                )
                MedalTier.NONE -> Quad(Color.Transparent, Color.Transparent, Color.Transparent, Color.Transparent)
            }
            val palette = mapOf(
                'O' to outline,
                'H' to light,
                'M' to main,
                'L' to star,
                'd' to dark,
                'm' to dark,
                '*' to star
            )
            rasterize(medalMatrix, palette)
        }
    }

    private fun rasterize(matrix: Array<String>, palette: Map<Char, Color>): ImageBitmap {
        val height = matrix.size
        val width = matrix.maxOf { it.length }
        val pixels = IntArray(width * height)
        for (y in 0 until height) {
            val row = matrix[y]
            for (x in row.indices) {
                val color = palette[row[x]]
                if (color != null) {
                    pixels[y * width + x] = color.toArgb()
                }
            }
        }
        val bitmap = Bitmap.createBitmap(pixels, width, height, Bitmap.Config.ARGB_8888)
        return bitmap.asImageBitmap()
    }

    private data class Quad(
        val first: Color,
        val second: Color,
        val third: Color,
        val fourth: Color
    )
}
