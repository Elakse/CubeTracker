package com.elakse.cube.design

import androidx.compose.animation.core.tween
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.elakse.cube.R
import com.elakse.cube.data.Accent
import com.elakse.cube.data.Mode

/** Colours by role. The values are the web app's own tokens (CT/assets/style.css). */
@Immutable
data class Palette(
    val dark: Boolean,
    val bg: Color, val paper: Color, val raise: Color, val line: Color,
    val ink: Color, val muted: Color, val faint: Color,
    val accent: Color, val solid: Color, val onSolid: Color, val soft: Color,
    val heat: List<Color>, val holding: Color, val ready: Color, val onFlood: Color,
    val danger: Color, val trend: Color, val gold: Color, val body: Color, val dot: Color,
) {
    /** From the best time to the worst, see [grade]: the accent dying down like an ember, always light enough to be read. */
    private val grades = listOf(lerp(accent, ink, .12f), lerp(accent, ink, .58f), lerp(ink, muted, .55f), muted, lerp(muted, bg, if (dark) .2f else .04f))

    /** The colour of a time by where it stands among the others, 0 the best and 1 the worst. */
    fun grade(standing: Double?): Color {
        val x = (standing ?: return ink).toFloat().coerceIn(0f, 1f) * (grades.size - 1); val i = x.toInt().coerceAtMost(grades.size - 2)
        return lerp(grades[i], grades[i + 1], x - i)
    }
}

private fun c(hex: Long) = Color(0xFF000000 or hex)
private fun heat(vararg hex: Long) = hex.map(::c)

private val Light = Palette(
    false, c(0xf5f6f2), c(0xffffff), c(0xe9ede3), c(0xe6e9e1), c(0x26342e), c(0x666f67), c(0xc6cdc0),
    c(0x315947), c(0x315947), c(0xffffff), c(0xe4ecd8), heat(0xe6ebde, 0xd7e4b7, 0xb5ce8c, 0x88ab6b, 0x507b50),
    c(0xecd3a0), c(0xb9dc84), c(0x1d2b20), c(0xa4552f), c(0x9a6a2e), c(0xa97a2c), c(0x28362f), c(0xb9c3b1),
)
private val Dark = Palette(
    true, c(0x0c0f0d), c(0x141816), c(0x1c2320), c(0x262d29), c(0xe7ece4), c(0x97a294), c(0x39433c),
    c(0xa8cf84), c(0xcbe6a1), c(0x14201a), c(0x1e2a1e), heat(0x1a201c, 0x2b4126, 0x456a37, 0x6c9c4e, 0xa8cf84),
    c(0xd8b775), c(0xcbe6a1), c(0x14201a), c(0xe3906c), c(0xd6a45f), c(0xf0c56a), c(0x050706), c(0x4b5a49),
)
private val Contrast = Dark.copy(
    bg = c(0x000000), paper = c(0x0b0d0c), raise = c(0x1d2320), line = c(0x4a554d), ink = c(0xffffff), muted = c(0xc3ccc0), faint = c(0x5b665d),
    accent = c(0xc4f09b), solid = c(0xdcf7b4), onSolid = c(0x000000), ready = c(0xdcf7b4), onFlood = c(0x000000), danger = c(0xffa982), dot = c(0x6d7d6a),
)

private fun Color.hue(): FloatArray = FloatArray(3).also { android.graphics.Color.colorToHSV(toArgb(), it) }
private fun hsl(h: Float, s: Float, l: Float) = Color.hsl(((h % 360f) + 360f) % 360f, s.coerceIn(0f, 1f), l.coerceIn(0f, 1f))
private fun contrast(a: Color, b: Color): Float { val x = a.luminance() + .05f; val y = b.luminance() + .05f; return maxOf(x, y) / minOf(x, y) }

/** The whole palette from one colour, moved lighter or darker until it can be read on this page. */
private fun Palette.dyed(seed: Color): Palette {
    val (h, sv, v) = seed.hue()
    var l = v * (1 - sv / 2); val s = if (l <= 0f || l >= 1f) 0f else (v - l) / minOf(l, 1 - l)
    while (contrast(hsl(h, s, l), bg) < 5f && l in .01f..0.99f) l += if (dark) .01f else -.01f
    val main = hsl(h, s, l); val deep = hsl(h, minOf(s, .6f), .06f)
    // The greys lose their green and lean slightly towards the accent.
    fun calm(c: Color): Color { val (_, cs, cv) = c.hue(); val cl = cv * (1 - cs / 2); return hsl(h, if (s == 0f) 0f else if (dark) .06f else .10f, cl) }
    // "Go" stays green beside a red or orange accent, where it would read as "stop".
    val hot = s > .2f && (h < 48f || h > 335f)
    return copy(
        bg = if (bg == Color.Black) bg else calm(bg), paper = if (paper == Color.White) paper else calm(paper), raise = calm(raise), line = calm(line), ink = calm(ink), muted = calm(muted), faint = calm(faint), dot = calm(dot),
        accent = main, solid = main, onSolid = if (contrast(Color.White, main) >= contrast(deep, main)) Color.White else deep, soft = lerp(paper, main, .16f),
        heat = listOf(0f, .24f, .46f, .72f, 1f).map { lerp(calm(raise), main, it) },
        ready = if (hot) ready else if (dark) main else hsl(h, s * .8f, .78f), onFlood = if (hot || !dark) onFlood else deep,
    )
}

private fun Palette.tinted(accent: Accent, custom: Int): Palette = when (accent) {
    Accent.Qbo -> dyed(c(0xff0059))
    Accent.Ocean -> if (dark) copy(accent = c(0x79dcf3), solid = c(0x8ee8fa), onSolid = c(0x001419), soft = c(0x0b2b34), ready = c(0x8ee8fa), onFlood = c(0x001419), heat = heat(0x102125, 0x17434a, 0x216f79, 0x38a7b5, 0x79dcf3))
        else copy(accent = c(0x205d73), solid = c(0x245f73), soft = c(0xd9eaee), ready = c(0x8fd6cc), heat = heat(0xe3eeee, 0xc8e3e1, 0x91cbc7, 0x56a8ad, 0x28788a))
    Accent.Green -> dyed(if (dark) c(0x17b56c) else c(0x0b7a48))
    Accent.Custom -> dyed(c(custom.toLong() and 0xFFFFFF))
}

/** The colour that stands for an accent, for pickers. */
fun Accent.swatch(dark: Boolean, custom: Int) = (if (dark) Dark else Light).tinted(this, custom).accent

val LocalPalette = staticCompositionLocalOf { Dark }
val palette: Palette @Composable get() = LocalPalette.current

/** False when effects are off or the phone asks for less motion. */
val LocalMotion = staticCompositionLocalOf { true }

@Composable
fun CubeTheme(mode: Mode, accent: Accent, custom: Int, content: @Composable () -> Unit) {
    val base = when (mode) { Mode.Light -> Light; Mode.Dark -> Dark; Mode.Contrast -> Contrast; Mode.System -> if (isSystemInDarkTheme()) Dark else Light }.let { page -> remember(page, accent, custom) { page.tinted(accent, custom) } }
    // Only the large surfaces fade; the rest follows at once.
    val bg = animateColorAsState(base.bg, tween(300), label = "bg").value
    val paper = animateColorAsState(base.paper, tween(300), label = "paper").value
    CompositionLocalProvider(LocalPalette provides base.copy(bg = bg, paper = paper), content = content)
}

/** One spacing grid for every screen. */
object Grid {
    val margin = 24.dp
    val gap = 12.dp
    val section = 44.dp
    val bar = 52.dp
    val nav = 60.dp
    val key = 48.dp
}

@OptIn(ExperimentalTextApi::class)
private fun family(res: Int, vararg weights: Int) = FontFamily(weights.map { Font(res, FontWeight(it), variationSettings = FontVariation.Settings(FontVariation.weight(it))) })
val Inter = family(R.font.inter, 400, 500, 600, 700, 800)
val Mono = family(R.font.jetbrains_mono, 400, 500, 600)

/** All text goes through here: figures always line up. */
@Composable
fun Label(
    text: String, size: TextUnit, modifier: Modifier = Modifier, weight: Int = 500, color: Color = palette.ink, mono: Boolean = false,
    align: TextAlign = TextAlign.Unspecified, tight: Boolean = size.value >= 24, lines: Int = 1, height: TextUnit = TextUnit.Unspecified, shadow: androidx.compose.ui.graphics.Shadow? = null,
) = BasicText(
    text, modifier, maxLines = lines, overflow = TextOverflow.Ellipsis,
    style = TextStyle(color, size, FontWeight(weight), fontFamily = if (mono) Mono else Inter, fontFeatureSettings = "tnum", textAlign = align, lineHeight = height, shadow = shadow,
        letterSpacing = if (mono) 0.sp else if (size.value >= 48) (-0.045).em else if (tight) (-0.03).em else (-0.005).em),
)
