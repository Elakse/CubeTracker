package com.elakse.cube.solves

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.elakse.cube.core.Solve
import com.elakse.cube.core.Times
import com.elakse.cube.design.Glyph
import com.elakse.cube.design.Icon
import com.elakse.cube.design.Label
import com.elakse.cube.design.MainKey
import com.elakse.cube.design.Sheet
import com.elakse.cube.design.palette
import com.elakse.cube.feel.Cue
import com.elakse.cube.feel.LocalFeel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos

/** The solves chosen in the list. Holding one begins; dragging on paints the ones it passes; tapping changes one. */
@Stable
class Selection {
    var ids by mutableStateOf(emptySet<String>()); private set
    val on get() = ids.isNotEmpty()
    fun flip(id: String) { ids = if (id in ids) ids - id else ids + id }
    fun clear() { ids = emptySet() }

    /** One stroke: everything between where it began and where the finger is, on top of what was chosen before. */
    internal inner class Stroke(private val rows: List<Listing.Entry>, private val from: Int) {
        private val before = ids; private val adding = (rows[from] as Listing.Item).id !in before; private var to = -1
        /** True when it reached another row. */
        fun reach(row: Int): Boolean {
            if (row == to || row !in rows.indices) return false
            to = row
            val passed = (minOf(from, to)..maxOf(from, to)).mapNotNull { (rows[it] as? Listing.Item)?.id }
            ids = if (adding) before + passed else before - passed.toSet()
            return true
        }
    }
}

/** Lets a held finger paint over the rows of [list]. Near an edge the list moves along, faster the closer it gets. */
internal fun Modifier.paints(selection: Selection, list: LazyListState, rows: List<Listing.Entry>): Modifier = composed {
    val now by rememberUpdatedState(rows); val feel = LocalFeel.current; val scope = rememberCoroutineScope()
    pointerInput(selection, list) {
        var stroke: Selection.Stroke? = null; var y = 0f; var creep: Job? = null
        fun rowAt(at: Float) = list.layoutInfo.visibleItemsInfo.firstOrNull { at >= it.offset && at < it.offset + it.size }?.index
        fun follow() { val row = rowAt(y - list.layoutInfo.beforeContentPadding) ?: return; if (stroke?.reach(row) == true) feel.play(Cue.Tooth) }
        val edge = 96.dp.toPx(); val floor = 150.dp.toPx()   // the lower edge begins above the bar and the navigation
        // Everything is heard before the row under the finger hears it: once a stroke begins no touch reaches the row, or
        // the row would keep them to itself after its own long press and nothing would ever be painted.
        awaitEachGesture {
            val down = awaitFirstDown(false, PointerEventPass.Initial)
            val left = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) { while (true) { val c = heard(down.id).second ?: break; if ((c.position - down.position).getDistance() > viewConfiguration.touchSlop) break } }
            if (left != null) return@awaitEachGesture
            y = down.position.y; val row = rowAt(y - list.layoutInfo.beforeContentPadding)?.takeIf { now.getOrNull(it) is Listing.Item } ?: return@awaitEachGesture
            stroke = selection.Stroke(now, row); stroke?.reach(row)
            try {
                while (true) {
                    val (event, finger) = heard(down.id); event.changes.forEach { it.consume() }
                    y = (finger ?: break).position.y; follow()
                    val pull = when { y < edge -> (y - edge) / edge; y > size.height - floor - edge -> (y - (size.height - floor - edge)) / edge; else -> 0f }.coerceIn(-1.4f, 1.4f)
                    creep?.cancel(); creep = if (pull == 0f) null else scope.creep(list, pull * 14.dp.toPx(), ::follow)
                }
            } finally { stroke = null; creep?.cancel(); creep = null }
        }
    }
}
/** What happens next anywhere, and the finger followed while it is still down. */
private suspend fun AwaitPointerEventScope.heard(id: PointerId) = awaitPointerEvent(PointerEventPass.Initial).let { e -> e to e.changes.firstOrNull { it.id == id }?.takeIf { it.pressed } }
private fun CoroutineScope.creep(list: LazyListState, step: Float, moved: () -> Unit) = launch { while (isActive) { withFrameNanos {}; if (list.scrollBy(step) == 0f) break; moved() } }

/** Asks before anything is removed, also when it is only one, naming the times that would go. */
@Composable
internal fun RemoveSheet(solves: List<Solve>?, onClose: () -> Unit, onRemove: () -> Unit) {
    var shown by remember { mutableStateOf(solves.orEmpty()) }   // the sheet still shows them while it slides out
    if (solves != null) shown = solves
    Sheet(solves != null, onClose) {
        val p = palette
        Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp), Arrangement.spacedBy(8.dp)) {
            Label("Delete ${counted(shown.size)}?", 28.sp, weight = 700, tight = true)
            Label(shown.take(SOME).joinToString("  ·  ") { Times.format(it.value) } + if (shown.size > SOME) "  +${shown.size - SOME}" else "", 18.sp, color = p.muted, lines = 2)
            Row(Modifier.fillMaxWidth().padding(top = 14.dp).height(60.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                MainKey("Delete", { onRemove(); onClose() }, Modifier.weight(1f)) { Icon(Glyph.Trash, size = 22.dp, color = it); Label("Delete", 17.sp, weight = 700, color = it) }
            }
        }
    }
}
internal fun counted(n: Int) = if (n == 1) "1 solve" else "$n solves"
private const val SOME = 8
