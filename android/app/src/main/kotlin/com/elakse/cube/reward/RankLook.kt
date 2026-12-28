package com.elakse.cube.reward

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.elakse.cube.core.Titles

/** The colours of the words on a rank's card. [low] is the banner gone quiet, behind them. From CT/assets/rank-cards.css. */
@Immutable
class RankLook(val name: String, val low: Color, val ink: Color, val sub: Color, val accent: Color) {
    /** Whether the phone's clock has to be light over it. */
    val dark = low.luminance() < .3f

    companion object {
        private class Dye(low: Long, ink: Long, sub: Long, accent: Long, rustyLow: Long, rustySub: Long = sub) {
            val clean = arrayOf(low, ink, sub, accent); val rusty = arrayOf(rustyLow, ink, rustySub, accent)
        }
        private val DYES = listOf(
            Dye(0xd9bf9c, 0x3a2115, 0x6b4a34, 0x94380f, 0xc3b096), Dye(0x1f3a2c, 0xf6f8f1, 0xc3d5c6, 0xf6f8f1, 0x2b372e), Dye(0x04282c, 0xfff1e2, 0xa3ccc7, 0xffc18a, 0x28403f),
            Dye(0x0b2360, 0xffffff, 0xbcd0f5, 0xffffff, 0x26334e), Dye(0x43060f, 0xfff0cf, 0xeeb0a6, 0xffd277, 0x3d2022), Dye(0x120705, 0xffeadb, 0xd99b84, 0xff8a3d, 0x1b1512),
            Dye(0xf0ad3c, 0x1a1206, 0x5c3f06, 0x1a1206, 0xba9857, 0x46310a), Dye(0xefae9f, 0x1a2170, 0x6d4058, 0x1f38c4, 0xd9b5ab), Dye(0xe6e4ec, 0x15141c, 0x5f5c6b, 0x15141c, 0xc9c6c6),
            Dye(0x06264f, 0xecfffa, 0xa4c9dc, 0x6dffc9, 0x24303a), Dye(0x05061a, 0xfff4ee, 0xb9b0ea, 0xffb3d6, 0x0d0d18), Dye(0x050303, 0xfff6e2, 0xc9a679, 0xffd28a, 0x0f0c0b),
        )
        private fun make(name: String, c: Array<Long>) = c.map { Color(0xFF000000 or it) }.let { (low, ink, sub, accent) -> RankLook(name, low, ink, sub, accent) }
        private val clean = DYES.mapIndexed { i, d -> make(Titles.material(i + 1), d.clean) }
        private val rusty = DYES.mapIndexed { i, d -> make(Titles.material(i + 1), d.rusty) }
        /** Before the first title: a plaster mould. */
        private val mould = make("mould", arrayOf(0xdbd5cb, 0x2b211b, 0x6d635a, 0xa2482a))

        fun of(level: Int, rust: Boolean = false) = if (level == 0) mould else (if (rust) rusty else clean)[level - 1]
    }
}
