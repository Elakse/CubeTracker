package com.elakse.cube.ui

import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import com.elakse.cube.App
import com.elakse.cube.core.Reward
import com.elakse.cube.data.Settings
import com.elakse.cube.data.Workspace
import com.elakse.cube.design.Cover
import com.elakse.cube.design.UndoState

/** The tabs, in the order they sit side by side. */
enum class Tab { Timer, Solves, Stats, Train }

/** Everything that opens over a tab. To add a screen: add it here and in [PageHost]. */
sealed interface Page {
    data object Settings : Page
    data object Appearance : Page
    data object Ranks : Page
    data class Insight(val topic: com.elakse.cube.stats.Topic) : Page
    data object Blind : Page
    data object VideoSetup : Page
    data object Debug : Page
    data object Haptics : Page
    data object Account : Page
    /** Guides a real cube to solved. With [scramble] it starts as if that cube had been photographed. */
    data class Solver(val scramble: String? = null) : Page
    data class Letters(val scheme: String) : Page
    data class SolveDetail(val category: String, val id: String) : Page
    data class Case(val set: String, val id: String) : Page
    data class Round(val set: String, val ids: List<String>) : Page
}

/** Where the person is in the app. */
@Stable
class AppState(tab: Tab = Tab.Timer) {
    /** Where the tabs are, also halfway between two while a finger drags them. */
    val tabs = PagerState(tab.ordinal) { Tab.entries.size }
    val tab get() = Tab.entries[tabs.currentPage]
    /** Tabs reached by a tap, which appear in place instead of sliding past the ones between. */
    var jumps by mutableIntStateOf(0); private set
    fun go(tab: Tab) { if (tab != this.tab) { jumps++; tabs.requestScrollToPage(tab.ordinal) } }
    val pages = mutableStateListOf<Page>()
    var categories by mutableStateOf(false)
    /** The last library that was not the virtual cube's, to go back to when leaving it. */
    var library: String? = null
    val undo = UndoState()
    val cover = Cover()
    /** An effect to show on opening, for debug previews. */
    var demo: Reward? = null
    /** Set while a screen wants the whole display, so the navigation steps aside. */
    var immersed by mutableStateOf(false)
    /** Set while a screen needs sideways drags for itself: the tabs change by tapping only. */
    var steady by mutableStateOf(false)

    /** Whether what sits behind the phone's clock is dark; null while it is just the page. */
    var darkTop by mutableStateOf<Boolean?>(null)
    /** Set while the startup animation plays over everything. */
    var intro by mutableStateOf(false)
    /** Debug previews: the moment, in seconds, at which the startup animation stands still. */
    var introAt: Float? = null

    val top: Page? get() = pages.lastOrNull()
    fun open(page: Page) { if (top != page) pages += page }
    fun back() { if (pages.isNotEmpty()) pages.removeAt(pages.lastIndex) }
    /** Swaps the page on top, for moving between neighbours without stacking them. */
    fun replace(page: Page) { back(); pages += page }
}

val LocalApp = staticCompositionLocalOf<App> { error("No app") }
val LocalState = staticCompositionLocalOf<AppState> { error("No state") }

@Composable fun settings(): Settings { val s by LocalApp.current.prefs.state.collectAsState(); return s }
@Composable fun workspace(): Workspace { val w by LocalApp.current.store.state.collectAsState(); return w }
