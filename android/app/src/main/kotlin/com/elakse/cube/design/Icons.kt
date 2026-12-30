package com.elakse.cube.design

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Line icons on a 24-unit grid, as SVG paths. */
enum class Glyph(val path: String, val filled: Boolean = false) {
    Timer("M9 2h6m-3 0v3m6 2 2-2M12 10v4l3 2M21 14a9 9 0 1 1-18 0 9 9 0 0 1 18 0Z"),
    Chart("m3 17 5-6 5 3 8-10"),
    List("M8 5h13M8 12h13M8 19h13M3 5h.01M3 12h.01M3 19h.01"),
    Layers("m12 3 9 4.5-9 4.5-9-4.5L12 3Zm9 9-9 4.5L3 12m18 4.5-9 4.5-9-4.5"),
    Gear("M10.33 5.30L10.61 2.70L13.39 2.70L13.67 5.30L15.55 6.09L17.59 4.44L19.56 6.41L17.91 8.45L18.70 10.33L21.30 10.61L21.30 13.39L18.70 13.67L17.91 15.55L19.56 17.59L17.59 19.56L15.55 17.91L13.67 18.70L13.39 21.30L10.61 21.30L10.33 18.70L8.45 17.91L6.41 19.56L4.44 17.59L6.09 15.55L5.30 13.67L2.70 13.39L2.70 10.61L5.30 10.33L6.09 8.45L4.44 6.41L6.41 4.44L8.45 6.09ZM15 12a3 3 0 1 1-6 0 3 3 0 0 1 6 0Z"),
    Tune("M4 7h9m5 0h2M4 17h3m5 0h8M15.5 4.5v5M9.5 14.5v5"),
    Dumbbell("M6.5 6.5v11M17.5 6.500v11M3.500 9.500v5M20.500 9.500v5M6.500 12h11"),
    Scan("M4 8V5a1 1 0 0 1 1-1h3M16 4h3a1 1 0 0 1 1 1v3M20 16v3a1 1 0 0 1-1 1h-3M8 20H5a1 1 0 0 1-1-1v-3M12 7.500l4 2.200v4.600l-4 2.200-4-2.200V9.700L12 7.500Zm0 4.500 4-2.300M12 12 8 9.700M12 12v4.500"),
    Dropper("m2.500 21.500 1-1h2.700l8.800-8.800M3.500 20.500v-2.700l8.800-8.800M14.700 6l3.200-3.200a2.100 2.100 0 0 1 3.300 3.300L18 9.300l.4.4a2 2 0 0 1-2.900 2.900l-4.100-4.100a2 2 0 0 1 2.900-2.900Z"),
    Flask("M9 3h6M10 3v6L4.500 18.500A1.700 1.700 0 0 0 6 21h12a1.700 1.700 0 0 0 1.500-2.500L14 9V3M7.500 15h9"),
    Down("m6 9 6 6 6-6"), Back("m15 5-7 7 7 7"), Next("m9 5 7 7-7 7"),
    Plus("M12 5v14M5 12h14"), Minus("M5 12h14"), Close("m6 6 12 12M6 18 18 6"), Check("m5 12.5 4.5 4.5L19 7.5"),
    Trash("M4 6.5h16M9 6.5V4h6v2.5M6.5 6.5 7.5 21h9l1-14.5"),
    Reset("M3.5 11a8.5 8.5 0 1 1 1.9 6.5M3.5 4.5V11H10"),
    Erase("M9 5h12v14H9l-6-7 6-7Zm3.5 4.5 5 5m0-5-5 5"),
    Copy("M9 9h12v12H9zM15 9V3H3v12h6"), Note("M5 5h14v10l-5 5H5zM14 20v-5h5"), Video("M3 7h12v10H3zM15 11l6-3.5v9L15 13"),
    Search("M21 21l-5-5M18 10.5a7.5 7.5 0 1 1-15 0 7.5 7.5 0 0 1 15 0Z"), Calendar("M4 6h16v15H4zM8 3v5M16 3v5M4 11h16"), Sort("M4 7h16M4 12h10M4 17h5"),
    Play("M8 5.5v13L18.5 12Z", true), Pause("M8.5 6v12M15.5 6v12"),
    Star("m12 3.6 2.6 5.4 5.9.8-4.3 4.2 1 5.9-5.2-2.8-5.2 2.8 1-5.9L3.5 9.8l5.9-.8L12 3.6Z"),
    Edit("M4 20h4L19.5 8.5a2.8 2.8 0 0 0-4-4L4 16v4Z"),
    Blind("M3 10c2.2 3 5.3 4.5 9 4.5s6.8-1.5 9-4.5M6 13.2 4 16M12 14.5V18M18 13.2l2 2.8"),
    Parity("M4 8h15m-4-4 4 4-4 4M20 16H5m4-4-4 4 4 4"), Shuffle("M2.500 6.800h2.900c2.300 0 3.800 1.100 5 2.900l3.200 4.800c1.200 1.800 2.700 2.900 5 2.900h2.900M2.500 17.400h2.900c1.900 0 3.200-.7 4.300-2M14.300 8.900c1.100-1.400 2.400-2.100 4.300-2.100h2.900M18.300 3.600l3.200 3.200-3.200 3.200M18.300 14.200l3.200 3.200-3.200 3.200"),
    Notch("M4 7.500v3.500a8 8 0 0 0 16 0V7.500M12 3v9.500M8.500 9l3.500 3.500L15.500 9"), Loop("M4 11a8 8 0 0 1 14-5l2 2M20 3v5h-5M20 13a8 8 0 0 1-14 5l-2-2M4 21v-5h5"),
    Bulb("M9 18h6M10 21h4M8.5 15A6.5 6.5 0 1 1 15.5 15c-.6.5-.9 1.2-1 2h-5c-.1-.8-.4-1.5-1-2Z"),
    System("M3 5h18v11H3zM9 20h6"), Sun("M12 3v2M12 19v2M3 12h2M19 12h2M5.6 5.6 7 7m10 10 1.4 1.4M5.6 18.4 7 17M17 7l1.4-1.4M16 12a4 4 0 1 1-8 0 4 4 0 0 1 8 0Z"),
    Moon("M20 14.5A8.5 8.5 0 0 1 9.5 4a8.5 8.5 0 1 0 10.5 10.5Z"), Contrast("M21 12a9 9 0 1 1-18 0 9 9 0 0 1 18 0ZM12 3v18M12 7l5.5-1M12 11h8.8M12 15h8M12 19h4"),
    Buzz("M8.500 4h7v16h-7zM5 9v6M19 9v6M1.800 10.800v2.400M22.200 10.800v2.400"),
    Clock("M12 7v5l3 2M21 12a9 9 0 1 1-18 0 9 9 0 0 1 18 0Z"), Sound("M4 10v4h4l5 4V6L8 10H4ZM17 9a4.5 4.5 0 0 1 0 6"),
    Tap("M9 12V5.5a2 2 0 0 1 4 0V11l5 1.2c1.2.3 1.8 1.4 1.5 2.6L18.300 21H10l-4.6-5.600c-1-1.300.6-3 2-2.100L9 14.500"),
    Dots("M5 12h.01M12 12h.01M19 12h.01"), Keypad("M4 5h4v4H4zM10 5h4v4h-4zM16 5h4v4h-4zM4 11h4v4H4zM10 11h4v4h-4zM16 11h4v4h-4zM10 17h4v4h-4z"),
    Ripples("M12 9a3 3 0 1 0 0 6 3 3 0 0 0 0-6ZM12 5a7 7 0 1 0 0 14 7 7 0 0 0 0-14ZM12 1.5a10.5 10.5 0 1 0 0 21 10.5 10.5 0 0 0 0-21Z"),
    Marks("M19.0 12.0L22.0 12.0M18.1 15.5L20.7 17.0M15.5 18.1L17.0 20.7M12.0 19.0L12.0 22.0M8.5 18.1L7.0 20.7M5.9 15.5L3.3 17.0M5.0 12.0L2.0 12.0M5.9 8.5L3.3 7.0M8.5 5.9L7.0 3.3M12.0 5.0L12.0 2.0M15.5 5.9L17.0 3.3M18.1 8.5L20.7 7.0"), Thread("M12 3a9 9 0 1 1-8.6 6.3M12 3h.01"),
    Spark("m12 3 2 6.500L20.500 12 14 14l-2 7-2-7-6.500-2L10 9.500 12 3Z"), Net("M9 3h6v6H9zM3 9h6v6H3zM9 9h6v6H9zM15 9h6v6h-6zM9 15h6v6H9z"), Cube("m12 3 8 4.500v9L12 21l-8-4.500v-9L12 3Zm0 9 8-4.500M12 12 4 7.500M12 12v9"),
    Import("M12 16V3m-5 5 5-5 5 5M4 16v5h16v-5"), Export("M12 3v13m-5-5 5 5 5-5M4 16v5h16v-5"), Share("M12 15.500V3.500M7.500 8 12 3.500 16.500 8M5 12v8.500h14V12"), Sync("M3 5h14v10H3zM7 19h6M19 9h3v11h-6v-3"),
    TrendDown("m4 7 6 6 4-4 7 8M21 11v6h-6"), TrendUp("m4 17 6-6 4 4 7-8M21 13V7h-6"), Flip("M4 8V5h4M20 8V5h-4M4 16v3h4M20 16v3h-4M8 12h8M10 9.500 7.500 12 10 14.500M14 9.500l2.500 2.500-2.500 2.500"),
    Shadow("M12 4 18 7.500v6L12 17l-6-3.500v-6L12 4ZM5 20.500h14"), Scratch("M4 20 20 4M4 13l9-9M11 20l9-9"), Globe("M21 12a9 9 0 1 1-18 0 9 9 0 0 1 18 0ZM3 12h18M12 3c2.500 2.500 3.800 5.500 3.800 9S14.500 18.500 12 21c-2.500-2.500-3.800-5.500-3.800-9S9.500 5.500 12 3Z"),
}

@Composable
fun Icon(glyph: Glyph, modifier: Modifier = Modifier, size: Dp = 24.dp, color: Color = palette.ink, weight: Float = 1.9f, fill: Boolean = glyph.filled) {
    val path = remember(glyph) { PathParser().parsePathString(glyph.path).toPath() }
    Canvas(modifier.size(size)) {
        scale(this.size.width / 24f, pivot = androidx.compose.ui.geometry.Offset.Zero) {
            if (fill) drawPath(path, color, style = Fill)
            drawPath(path, color, style = Stroke(weight, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}
