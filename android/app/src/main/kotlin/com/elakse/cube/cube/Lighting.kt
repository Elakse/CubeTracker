package com.elakse.cube.cube

import android.content.res.AssetManager
import com.elakse.cube.core.Json
import com.elakse.cube.data.CubeLook

/** Lamp strengths and gloss for each photograph and cube, exported from the web app's own calibration. */
class Lighting(assets: AssetManager) {
    class Setting(val scale: Float, val values: Map<String, Float>) { operator fun get(name: String) = values[name] ?: 0f }
    /** A slider: its name on screen, the value it moves and its limits. */
    enum class Control(val key: String, val label: String, val min: Float, val max: Float) {
        Brightness("exposure", "Light", .3f, 1.6f), Ambient("hemi", "Ambient", 0f, 2.5f), Key("key", "Key", 0f, 4f), Rim("rim", "Rim", 0f, 3f), Fill("fill", "Fill", 0f, 3f),
        Reflections("env", "Reflections", 0f, 2.5f), Coat("gloss", "Coat", 0f, 1f), Spread("glossRough", "Spread", .03f, .5f),
    }

    private val table = Json.parse(assets.open("cube/lights.json").bufferedReader().readText()).entries
    val environments: Map<String, String> = table.mapValues { it.value["label"].text }

    fun of(look: CubeLook): Setting {
        val place = table[look.environment] ?: table.getValue("cabin")
        val base = place[look.model.file.ifEmpty { "tiles" }].entries.mapValues { it.value.number.toFloat() }
        return Setting(place["scale"].number.toFloat(), base + look.tuning)
    }
}
