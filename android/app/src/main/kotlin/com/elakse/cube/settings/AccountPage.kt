package com.elakse.cube.settings

import com.elakse.cube.design.Swap
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.elakse.cube.data.Cloud
import com.elakse.cube.design.Field
import com.elakse.cube.design.Fmt
import com.elakse.cube.design.Glyph
import com.elakse.cube.design.Grid
import com.elakse.cube.design.IconKey
import com.elakse.cube.design.Label
import com.elakse.cube.design.MainKey
import com.elakse.cube.design.TopRow
import com.elakse.cube.design.palette
import com.elakse.cube.design.press
import com.elakse.cube.feel.Cue
import com.elakse.cube.feel.LocalFeel
import com.elakse.cube.ui.LocalApp
import com.elakse.cube.ui.LocalState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** What the page is asking for. Each step knows what comes after it. */
private sealed interface Step {
    /** An address: [send] mails it a code and answers how long until another. */
    class Email(val title: String, val lead: String, val send: suspend (String) -> Int, val check: suspend (String, String) -> Unit) : Step
    /** The six figures that were sent to [email]. */
    class Code(val email: String, val lead: String, val wait: Int, val again: suspend () -> Int, val check: suspend (String) -> Unit) : Step
    data object Home : Step
}

/** The account: signing in with a code, no password, and then the devices that share the library. Only reached when there is a cloud. */
@Composable
fun AccountPage() {
    val app = LocalApp.current; val state = LocalState.current; val cloud = app.cloud; val status by cloud.status.collectAsState()
    fun signIn() = Step.Email("Sync", "Your solves on every device. We send you a code, no password.", cloud::code) { email, code -> cloud.verify(email, code) }
    var step by remember { mutableStateOf<Step>(if (cloud.on) Step.Home else signIn()) }
    LaunchedEffect(status.email) { if (status.email == null && step is Step.Home) step = signIn() }
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()) {
        TopRow("", state::back)
        AnimatedContent(step, Modifier.weight(1f), label = "step") { now ->
            Column(Modifier.fillMaxSize().padding(horizontal = Grid.margin)) {
                when (now) {
                    is Step.Email -> EmailStep(now) { email, wait -> step = Step.Code(email, "", wait, { now.send(email) }) { code -> now.check(email, code); step = Step.Home } }
                    is Step.Code -> CodeStep(now)
                    Step.Home -> Home(status, { step = Step.Email("New address", "Where should the codes go from now on?", cloud::newEmail) { email, code -> cloud.confirmEmail(email, code) } }) { wait ->
                        step = Step.Code(status.email.orEmpty(), "Typing it deletes the account and everything stored with it. What is on your devices stays.", wait, cloud::deletionCode) { code -> cloud.delete(code); state.back() }
                    }
                }
            }
        }
    }
}

@Composable
private fun ColumnScope.EmailStep(step: Step.Email, onSent: (String, Int) -> Unit) {
    var email by remember { mutableStateOf("") }; var busy by remember { mutableStateOf(false) }; var wrong by remember { mutableStateOf<String?>(null) }; val scope = rememberCoroutineScope()
    fun send() { if (busy || '@' !in email) return; busy = true; wrong = null; scope.launch { try { onSent(email.trim(), step.send(email.trim())) } catch (e: Exception) { wrong = e.message }; busy = false } }
    Label(step.title, 44.sp, Modifier.padding(top = 20.dp), weight = 700)
    Label(step.lead, 17.sp, Modifier.padding(top = 10.dp, bottom = 28.dp), color = palette.muted, lines = 3)
    Field(email, { email = it.take(254); wrong = null }, "you@example.com", Modifier.fillMaxWidth(), focus = true, size = 20.sp, onDone = { send() })
    Problem(wrong)
    Spacer(Modifier.weight(1f))
    MainKey("Continue", { send() }, Modifier.fillMaxWidth().padding(bottom = 20.dp), enabled = '@' in email && !busy) { Label("Continue", 17.sp, weight = 700, color = it) }
}

/** One real field behind six painted places, so pasting and the keyboard's own suggestions just work. */
@Composable
private fun CodeStep(step: Step.Code) {
    val p = palette; val feel = LocalFeel.current; val scope = rememberCoroutineScope(); val focus = remember { FocusRequester() }
    var code by remember { mutableStateOf("") }; var busy by remember { mutableStateOf(false) }; var wrong by remember { mutableStateOf<String?>(null) }; var wait by remember { mutableIntStateOf(step.wait) }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    LaunchedEffect(wait > 0) { while (wait > 0) { delay(1000); wait-- } }
    fun type(text: String) {
        if (busy) return
        code = text.filter { it.isDigit() }.take(6); wrong = null
        if (code.length == 6) { busy = true; scope.launch { try { step.check(code); feel.play(Cue.Success) } catch (e: Exception) { wrong = e.message; code = ""; feel.play(Cue.Mistake) }; busy = false } }
    }
    Label("Code", 44.sp, Modifier.padding(top = 20.dp), weight = 700)
    Label("Sent to ${step.email}. ${step.lead}".trim(), 17.sp, Modifier.padding(top = 10.dp, bottom = 28.dp), color = p.muted, lines = 4)
    Box(Modifier.fillMaxWidth().height(76.dp)) {
        BasicTextField(code, { type(it) }, Modifier.fillMaxSize().focusRequester(focus).semantics { contentDescription = "Six digit code" }.graphicsLayer { alpha = 0f }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword))
        Row(Modifier.fillMaxSize(), Arrangement.spacedBy(10.dp)) {
            repeat(6) { i ->
                if (i == 3) Spacer(Modifier.padding(horizontal = 1.dp))
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.weight(1f), Alignment.Center) { Label(code.getOrNull(i)?.toString().orEmpty(), 40.sp, weight = 600, color = if (busy) p.muted else p.ink) }
                    Box(Modifier.fillMaxWidth().height(3.dp).clip(CircleShape).background(if (i == minOf(5, code.length)) p.accent else p.line))
                }
            }
        }
    }
    Problem(wrong)
    Box(Modifier.height(52.dp).press("Send a new code", wait <= 0) { scope.launch { try { wait = step.again() } catch (e: Exception) { wrong = e.message } } }, Alignment.CenterStart) { Label(if (wait > 0) "New code in $wait s" else "Send a new code", 15.sp, weight = 600, color = if (wait > 0) p.muted else p.accent) }
}

@Composable
private fun Problem(text: String?) = Box(Modifier.fillMaxWidth().height(48.dp), Alignment.CenterStart) { Swap(text) { if (it != null) Label(it, 15.sp, weight = 600, color = palette.danger, lines = 2) } }

@Composable
private fun Home(status: Cloud.Status, onEmail: () -> Unit, onDelete: (Int) -> Unit) {
    val app = LocalApp.current; val cloud = app.cloud; val p = palette; val scope = rememberCoroutineScope()
    var account by remember { mutableStateOf<Cloud.Account?>(null) }; var wrong by remember { mutableStateOf<String?>(null) }
    fun work(block: suspend () -> Unit) { wrong = null; scope.launch { try { block() } catch (e: Exception) { wrong = e.message } } }
    LaunchedEffect(status.at) { try { account = cloud.account() } catch (e: Exception) { wrong = e.message } }
    Row(Modifier.fillMaxWidth().padding(top = 20.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f), Arrangement.spacedBy(4.dp)) {
            Label(status.email.orEmpty(), 26.sp, weight = 700)
            Label(status.problem ?: if (status.working) "Syncing" else if (status.at > 0) "Synced ${Fmt.ago(status.at).lowercase()}" else "", 15.sp, color = if (status.problem != null) p.danger else p.muted, lines = 2)
        }
        val turn by rememberInfiniteTransition(label = "sync").animateFloat(0f, 360f, infiniteRepeatable(tween(1100, easing = LinearEasing)), label = "turn")
        IconKey(Glyph.Loop, "Sync now", Modifier.graphicsLayer { rotationZ = if (status.working) turn else 0f }, color = p.accent) { cloud.now() }
    }
    account?.takeIf { it.videoRoom > 0 }?.let { mine ->
        Row(Modifier.fillMaxWidth().padding(top = 28.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
            Label("Recordings", 15.sp, color = p.muted)
            Box(Modifier.weight(1f).height(5.dp).clip(CircleShape).background(p.line)) { Box(Modifier.fillMaxWidth((mine.videoBytes.toFloat() / mine.videoRoom).coerceIn(0f, 1f)).height(5.dp).background(p.accent)) }
            Label("${mine.videoBytes shr 20} MB", 15.sp, color = p.muted)
        }
    }
    Column(Modifier.padding(top = 24.dp)) {
        for (device in account?.devices.orEmpty()) Row(Modifier.fillMaxWidth().height(56.dp), verticalAlignment = Alignment.CenterVertically) {
            Label(device.name, 18.sp, Modifier.weight(1f)); Label(if (device.here) "this one" else Fmt.ago(device.seen).lowercase(), 14.sp, color = p.muted)
            if (!device.here) IconKey(Glyph.Close, "Sign out ${device.name}") { work { cloud.signOut(device); account = cloud.account() } }
        }
    }
    Problem(wrong)
    for ((text, act) in listOf<Pair<String, () -> Unit>>("Change address" to onEmail, "Sign out" to { work { cloud.leave() } }, "Delete account" to { work { onDelete(cloud.deletionCode()) } }))
        Box(Modifier.height(50.dp).press(text, onClick = act), Alignment.CenterStart) { Label(text, 17.sp, weight = 600, color = p.muted) }
}
