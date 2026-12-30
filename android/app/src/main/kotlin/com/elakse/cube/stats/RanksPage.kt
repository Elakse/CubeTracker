package com.elakse.cube.stats

import com.elakse.cube.design.arrive
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.elakse.cube.core.Times
import com.elakse.cube.core.Titles
import com.elakse.cube.design.Label
import com.elakse.cube.design.LocalMotion
import com.elakse.cube.design.TopRow
import com.elakse.cube.reward.RankArt
import com.elakse.cube.reward.RankLook
import com.elakse.cube.reward.RankPictures
import com.elakse.cube.ui.LocalState
import com.elakse.cube.ui.workspace
import kotlinx.coroutines.delay

/** Every rank, hardest first. The current one is taller and carries the average that earned it. */
@Composable
fun RanksPage() {
    val state = LocalState.current; val status = workspace().active?.profile?.status ?: return
    val levels = (status.puzzle.ladder.size downTo 1).toList(); val list = rememberLazyListState((levels.size - status.level - 2).coerceIn(0, levels.lastIndex))
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        TopRow("Ranks", state::back)
        LazyColumn(Modifier.fillMaxSize(), list, PaddingValues(16.dp, 8.dp, 16.dp, 24.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(levels.size) { i ->
                val level = levels[i]; val mine = level == status.level; val look = RankLook.of(level, mine && status.rusty)
                // A piece fetches its frames once the list rests, so scrolling never waits for them.
                var awake by remember { mutableStateOf(false) }
                LaunchedEffect(list.isScrollInProgress) { if (!list.isScrollInProgress) { delay(150); awake = true } }
                Box(Modifier.arrive(i - list.firstVisibleItemIndex).fillMaxWidth().height(if (mine) 168.dp else 124.dp).clip(RoundedCornerShape(30.dp))) {
                    RankArt(level, Modifier.fillMaxSize(), mine && status.rusty, detail = if (mine) RankPictures.Detail.Full else RankPictures.Detail.List, shift = 12.dp, follow = awake && LocalMotion.current)
                    Column(Modifier.align(Alignment.CenterStart).padding(start = 24.dp)) {
                        Label("Sub ${Titles.label(status.puzzle.ladder[level - 1])}", if (mine) 36.sp else 28.sp, weight = 800, color = look.accent, tight = true)
                        if (mine) Label(Times.format(status.best), 18.sp, weight = 600, color = look.sub)
                    }
                }
            }
        }
    }
}
