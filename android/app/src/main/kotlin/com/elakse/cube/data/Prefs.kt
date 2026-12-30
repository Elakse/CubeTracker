package com.elakse.cube.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

enum class Mode { System, Light, Dark, Contrast }
/** Qbo is the logo's own pink. Custom takes its colour from [Settings.accentColor]. */
enum class Accent { Qbo, Ocean, Green, Custom }
enum class Model(val label: String, val file: String) { Standard("Standard", ""), Tiles("Tiles", "tiles"), Stickers("Stickers", "stickers"), Speedcube("Speedcube", "speedcube"), Uv("UV", "uv"), Og("OG", "og") }
enum class Core { White, Black, Green }
enum class Quality { Low, Balanced, High }

/** How the timer moves while it inspects, starts and stops. What each one draws is in timer/TimerLooks.kt. */
enum class TimerStyle { Water, Seconds, Thread }

/** What the phone's knocks are made of. */
enum class Character { Crisp, Soft, Deep }
/** What is felt while the timer is held: it grows, it beats, or nothing until it is ready. */
enum class Hold { Rise, Beat, Quiet }
/** Vibration. [touch] is for controls and [cube] for turning it, felt only as each turn is completed with [landing]; the timer follows [on] alone. */
data class FeelSettings(val on: Boolean = true, val strength: Float = .8f, val character: Character = Character.Crisp, val hold: Hold = Hold.Rise, val touch: Boolean = true, val cube: Boolean = true, val landing: Boolean = false)

/** The cube's look, shared by every screen that shows one. */
data class CubeLook(
    val model: Model = Model.Speedcube, val vivid: Boolean = true, val core: Core = Core.Black, val cross: String = "D",
    val environment: String = "cabin", val quality: Quality = Quality.High, val worn: Boolean = false, val shadow: Boolean = true,
    /** Lighting changes by name; anything absent uses the model's own calibration. */
    val tuning: Map<String, Float> = emptyMap(),
    /** The model of the 2x2 and the 4x4, one of [EVEN]; until one is chosen it follows [model]. */
    val even: Model? = null,
) {
    /** This look on a cube [size] wide. */
    fun on(size: Int) = if (size % 2 == 0) copy(model = even ?: if (model == Model.Standard) model else Model.Speedcube) else this
    /** With [model] for the cubes [size] wide. */
    fun with(model: Model, size: Int) = if (size % 2 == 0) copy(even = model) else copy(model = model)
    companion object {
        val EVEN = listOf(Model.Standard, Model.Speedcube)
        fun models(size: Int): List<Model> = if (size % 2 == 0) EVEN else Model.entries
    }
}

data class Settings(
    val mode: Mode = Mode.System, val accent: Accent = Accent.Qbo, val cube: CubeLook = CubeLook(),
    /** The custom accent, as 0xRRGGBB. */
    val accentColor: Int = 0xFF9A3D,
    val inspection: Boolean = false, val voice: Boolean = false, val tapToStart: Boolean = false, val hideTime: Boolean = true,
    val manual: Boolean = false, val effects: Boolean = true, val scrambleAnimation: Boolean = true, val net: Boolean = false,
    val video: Boolean = false, val videoHeight: Int = 720, val videoFps: Int = 30, val videoInspection: Boolean = true, val videoFront: Boolean = true,
    /** Keep only recordings of solves up to this many seconds; 0 keeps all. */
    val videoMax: Int = 0,
    val category: String? = null, val range: Int = 1000, val targets: Map<String, Float> = emptyMap(),
    val algSet: String? = null, val speed: Float = 1f, val roundEvery: Boolean = false, val reps: Int = 12,
    val scheme: String? = null, val blindFront: String? = null, val blindLetters: Boolean = true,
    val computer: String? = null, val computerKey: String? = null, val lastSync: Long = 0,
    /** The computer's version of the library this phone last saw, and categories taken off this phone only. */
    val revision: Long = 0, val hidden: Set<String> = emptySet(),
    val feel: FeelSettings = FeelSettings(),
    /** Whether the person has already chosen a case by holding it, so the Trainer stops showing how. */
    val heldCase: Boolean = false,
    val timerStyle: TimerStyle = TimerStyle.Water,
)

/** Preferences on this phone. They are never synced. */
class Prefs(context: Context) {
    private val file = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
    private val _state = MutableStateFlow(read())
    val state: StateFlow<Settings> = _state
    val value get() = _state.value

    fun update(block: (Settings) -> Settings) { val next = block(_state.value); _state.value = next; write(next) }

    private inline fun <reified T : Enum<T>> pick(key: String, default: T) = enumValues<T>().firstOrNull { it.name == file.getString(key, null) } ?: default
    /** Accents that no longer exist, by what took their place. */
    private fun accent(default: Accent) = when (file.getString("accent", null)) { "Forest", "Red" -> Accent.Qbo; "Violet", "Fuchsia" -> Accent.Green; "Ember" -> Accent.Custom; else -> pick("accent", default) }
    private fun map(key: String) = file.getString(key, "")!!.split(';').filter { '=' in it }.associate { it.substringBefore('=') to it.substringAfter('=').toFloat() }
    private fun text(map: Map<String, Float>) = map.entries.joinToString(";") { "${it.key}=${it.value}" }

    private fun read(): Settings {
        val d = Settings(); val c = d.cube
        return Settings(
            pick("mode", d.mode), accent(d.accent),
            CubeLook(pick("model", c.model), file.getBoolean("vivid", c.vivid), pick("core", c.core), file.getString("cross", c.cross)!!, file.getString("environment", c.environment)!!,
                pick("quality", c.quality), file.getBoolean("worn", c.worn), file.getBoolean("shadow", c.shadow), map("tuning"), Model.entries.firstOrNull { it.name == file.getString("evenModel", null) }),
            file.getInt("accentColor", d.accentColor),
            file.getBoolean("inspection", d.inspection), file.getBoolean("voice", d.voice), file.getBoolean("tapToStart", d.tapToStart), file.getBoolean("hideTime", d.hideTime),
            file.getBoolean("manual", d.manual), file.getBoolean("effects", d.effects), file.getBoolean("scrambleAnimation", d.scrambleAnimation), file.getBoolean("net", d.net),
            file.getBoolean("video", d.video), file.getInt("videoHeight", d.videoHeight), file.getInt("videoFps", d.videoFps), file.getBoolean("videoInspection", d.videoInspection), file.getBoolean("videoFront", d.videoFront), file.getInt("videoMax", d.videoMax),
            file.getString("category", null), file.getInt("range", d.range), map("targets"),
            file.getString("algSet", null), file.getFloat("speed", d.speed), file.getBoolean("roundEvery", d.roundEvery), file.getInt("reps", d.reps),
            file.getString("scheme", null), file.getString("blindFront", null), file.getBoolean("blindLetters", d.blindLetters),
            file.getString("computer", null), file.getString("computerKey", null), file.getLong("lastSync", 0), if (file.getInt("libraryFormat", 1) < FORMAT) 0 else file.getLong("revision", 0), file.getStringSet("hidden", emptySet())!!.toSet(),
            d.feel.let { f -> FeelSettings(file.getBoolean("feel", f.on), file.getFloat("feelStrength", f.strength), pick("feelCharacter", f.character), pick("feelHold", f.hold), file.getBoolean("feelTouch", f.touch), file.getBoolean("feelCube", f.cube), file.getBoolean("feelLanding", f.landing)) },
            file.getBoolean("heldCase", d.heldCase), pick("timerStyle", d.timerStyle),
        )
    }
    private fun write(s: Settings) = file.edit().apply {
        putString("mode", s.mode.name); putString("accent", s.accent.name); putInt("accentColor", s.accentColor)
        with(s.cube) { putString("model", model.name); putString("evenModel", even?.name); putBoolean("vivid", vivid); putString("core", core.name); putString("cross", cross); putString("environment", environment); putString("quality", quality.name); putBoolean("worn", worn); putBoolean("shadow", shadow); putString("tuning", text(tuning)) }
        putBoolean("inspection", s.inspection); putBoolean("voice", s.voice); putBoolean("tapToStart", s.tapToStart); putBoolean("hideTime", s.hideTime); putBoolean("manual", s.manual)
        putBoolean("effects", s.effects); putBoolean("scrambleAnimation", s.scrambleAnimation); putBoolean("net", s.net)
        putBoolean("video", s.video); putInt("videoHeight", s.videoHeight); putInt("videoFps", s.videoFps); putBoolean("videoInspection", s.videoInspection); putBoolean("videoFront", s.videoFront); putInt("videoMax", s.videoMax)
        putString("category", s.category); putInt("range", s.range); putString("targets", text(s.targets))
        putString("algSet", s.algSet); putFloat("speed", s.speed); putBoolean("roundEvery", s.roundEvery); putInt("reps", s.reps)
        putString("scheme", s.scheme); putString("blindFront", s.blindFront); putBoolean("blindLetters", s.blindLetters)
        putString("computer", s.computer); putString("computerKey", s.computerKey); putLong("lastSync", s.lastSync); putLong("revision", s.revision); putInt("libraryFormat", FORMAT); putStringSet("hidden", s.hidden)
        with(s.feel) { putBoolean("feel", on); putFloat("feelStrength", strength); putString("feelCharacter", character.name); putString("feelHold", hold.name); putBoolean("feelTouch", touch); putBoolean("feelCube", cube); putBoolean("feelLanding", landing) }
        putBoolean("heldCase", s.heldCase); putString("timerStyle", s.timerStyle.name)
    }.apply()

    /** Raised when the phone starts keeping more of the computer's library, so the next sync reads it whole. */
    private companion object { const val FORMAT = 3 }
}
