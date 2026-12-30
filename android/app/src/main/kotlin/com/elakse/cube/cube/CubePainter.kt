package com.elakse.cube.cube

import android.content.res.AssetManager
import android.opengl.GLES30.*
import com.elakse.cube.core.Board
import com.elakse.cube.core.Face
import com.elakse.cube.core.Spot
import com.elakse.cube.core.Stance
import com.elakse.cube.core.V3
import com.elakse.cube.data.Core
import com.elakse.cube.data.CubeLook
import com.elakse.cube.data.Model
import com.elakse.cube.data.Quality
import kotlin.math.atan
import kotlin.math.max
import kotlin.math.pow

/** What to draw: a pose, how it is held and how it looks. */
class Scene(val pose: Pose, val look: CubeLook, val pitch: Float, val yaw: Float, val zoom: Float = 1f)

/** Draws the realistic cubes. Lives on the drawing thread; keeps what it has loaded so changing cube is instant. */
internal class CubePainter(private val assets: AssetManager) {
    private val lighting = Lighting(assets)
    private val cube = Program(assets, "cube.vert", "cube.frag")
    private val depth = Program(assets, "shadow.vert", "shadow.frag")
    private val shapes = HashMap<String, Shape>()
    private val maps = HashMap<String?, Int>()
    private val environments = LinkedHashMap<String, Int>()
    private val shadowTexture = IntArray(1)
    private val shadowTarget = IntArray(1)

    /** Real pieces never sit perfectly square: a fixed small offset and tilt for each, which it takes with it as it is turned. */
    private val rest: Map<V3, FloatArray> = assets.open("cube/jitter.txt").bufferedReader().readLines().associate { line ->
        val p = line.split(' '); val (x, y, z) = p[0].split(',').map(String::toInt)
        V3(x, y, z) to M.rest(FloatArray(7) { p[it + 1].toFloat() })
    }
    private val pieces = Board.of(3).homes
    private val order = pieces.withIndex().associate { it.value to it.index }

    private class Item(val part: Shape.Part, val model: FloatArray, val kind: Int, val face: Face?)

    init {
        glGenTextures(1, shadowTexture, 0); glActiveTexture(GL_TEXTURE1); glBindTexture(GL_TEXTURE_2D, shadowTexture[0])
        glTexStorage2D(GL_TEXTURE_2D, 1, GL_DEPTH_COMPONENT24, SHADOW, SHADOW)
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_COMPARE_MODE, GL_COMPARE_REF_TO_TEXTURE); glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_COMPARE_FUNC, GL_LEQUAL)
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR); glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR)
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE); glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE)
        glGenFramebuffers(1, shadowTarget, 0); glBindFramebuffer(GL_FRAMEBUFFER, shadowTarget[0])
        glFramebufferTexture2D(GL_FRAMEBUFFER, GL_DEPTH_ATTACHMENT, GL_TEXTURE_2D, shadowTexture[0], 0)
        glDrawBuffers(1, intArrayOf(GL_NONE), 0); glReadBuffer(GL_NONE); glBindFramebuffer(GL_FRAMEBUFFER, 0)
    }

    /** Loading binds to a spare unit, so it never displaces a texture the frame is using. */
    private fun map(unit: Int, name: String?) { val id = maps.getOrPut(name) { glActiveTexture(SPARE); Textures.map(assets, name) }; glActiveTexture(GL_TEXTURE0 + unit); glBindTexture(GL_TEXTURE_2D, id) }

    fun draw(scene: Scene, width: Int, height: Int) {
        val look = scene.look; val model = look.model
        val vinyl = model == Model.Stickers || model == Model.Og; val sculpted = model == Model.Speedcube || model == Model.Uv || model == Model.Og; val coated = model == Model.Uv
        val worn = look.worn
        val board = scene.pose.board; val even = board.size % 2 == 0
        val file = when {
            even -> "speedcube-" + board.size
            vinyl && worn -> model.file + "-worn"
            else -> model.file
        }
        val shape = shapes.getOrPut(file) { Shape(assets, file) }
        val light = lighting.of(look)
        var gloss = light["gloss"]; var spread = light["glossRough"]
        if (worn) { gloss = if (vinyl) gloss * .85f else max(0f, gloss - .34f); spread += if (vinyl) .02f else .05f }

        // ---- Where everything is ----
        val root = M.mul(M.mul(M.spin(1f, 0f, 0f, Math.toRadians(-scene.pitch - 25.0).toFloat()), M.spin(0f, 1f, 0f, Math.toRadians(scene.yaw.toDouble()).toFloat())), M.scale(scene.zoom))
        val turn = scene.pose.turn
        val spin = turn?.let { M.spin(it.axis.x.toFloat(), it.axis.y.toFloat(), it.axis.z.toFloat(), scene.pose.angle) }
        // Everything is laid out where the piece lives when solved ([own]) and then carried, whole, to where it is now.
        fun carried(home: V3, stance: Stance?, own: FloatArray?): FloatArray {
            val held = stance?.let(M::stance); val at = if (held == null) own ?: M.identity() else if (own == null) held else M.mul(held, own)
            return M.mul(root, if (spin != null && turn.moves(stance?.of(home) ?: home)) M.mul(spin, at) else at)
        }
        fun place(home: V3, m: FloatArray) = carried(home, scene.pose.pieces?.get(order.getValue(home)), M.mul(M.move(home.x.toFloat(), home.y.toFloat(), home.z.toFloat()), if (sculpted) M.mul(rest.getValue(home), m) else m))
        val cap = if (sculpted) .487f else if (vinyl) .486f else .478f
        val items = ArrayList<Item>(160)
        if (even) {
            // Their mould has every piece in place already, resting pose and all: the caps, the bodies and the core.
            val at = board.homes.mapIndexed { i, home -> carried(home, scene.pose.pieces?.get(i), null) }; val caps = board.spots.size
            board.pieces.forEachIndexed { i, spots -> for (s in spots) items += Item(shape.parts[s.index], at[i], CAP, if (scene.pose.pieces != null) s.face else scene.pose.faces[s.index]) }
            at.forEachIndexed { i, m -> items += Item(shape.parts[caps + i], m, BODY, null) }
            items += Item(shape.parts[caps + at.size], root, BODY, null)
        } else {
            for (spot in Spot.all) {
                val at = place(spot.cubie, M.basis(spot.face.right, -spot.face.down, spot.face.normal, cap))
                items += Item(shape.parts[spot.index], at, CAP, if (scene.pose.pieces != null) spot.face else scene.pose.faces[spot.index])
                if (model == Model.Og) items += Item(shape.parts[54 + spot.cell], at, HOLDER, null)
            }
            pieces.forEachIndexed { i, p -> items += Item(shape.parts[63 + i], place(p, M.identity()), BODY, null) }
            items += Item(shape.parts[89], root, BODY, null)
        }

        glEnable(GL_DEPTH_TEST); glDepthMask(true); glEnable(GL_CULL_FACE); glDisable(GL_BLEND)
        shape.bind()
        val eye = floatArrayOf(0f, 4.2f, 9f)
        val sun = M.mul(M.ortho(4f, .5f, 24f), M.look(floatArrayOf(-3.5f, 6f, 7f), floatArrayOf(0f, 0f, 0f)))
        val shadows = look.quality != Quality.Low

        // ---- Shadow of the key light ----
        if (shadows) {
            glBindFramebuffer(GL_FRAMEBUFFER, shadowTarget[0]); glViewport(0, 0, SHADOW, SHADOW); glClear(GL_DEPTH_BUFFER_BIT)
            depth.use(); depth.set("uShadow", sun); glEnable(GL_POLYGON_OFFSET_FILL); glPolygonOffset(2f, 4f)
            for (item in items) { depth.set("uModel", item.model); shape.draw(item.part) }
            glDisable(GL_POLYGON_OFFSET_FILL); glBindFramebuffer(GL_FRAMEBUFFER, 0)
        }

        // ---- The cube ----
        glViewport(0, 0, width, height); glClearColor(0f, 0f, 0f, 0f); glClear(GL_COLOR_BUFFER_BIT or GL_DEPTH_BUFFER_BIT)
        cube.use()
        val aspect = width.toFloat() / height
        cube.set("uViewProjection", M.mul(M.perspective(2 * atan(2.65f / (9.93f * minOf(1f, aspect))), aspect, .1f, 60f), M.look(eye, floatArrayOf(0f, -.06f, 0f))))
        cube.set("uShadow", sun); cube.set("uEye", eye); cube.set("uShadowOn", if (shadows) 1f else 0f); cube.set("uOpacity", 1f)
        cube.set("uExposure", light["exposure"]); cube.set("uLamps", light["hemi"], light["key"], light["rim"], light["fill"])
        cube.set("uSky", linear(if (sculpted) 0xF5F6FF else 0xE5EEFF))
        val place = if (look.environment == "studio" && coated) "studio-uv" else look.environment
        if (place !in environments && environments.size >= 4) environments.keys.first().let { glDeleteTextures(1, intArrayOf(environments.remove(it)!!), 0) }
        val environment = environments.getOrPut(place) { glActiveTexture(SPARE); Textures.environment(assets, place) }
        glActiveTexture(GL_TEXTURE0); glBindTexture(GL_TEXTURE_CUBE_MAP, environment)
        glActiveTexture(GL_TEXTURE1); glBindTexture(GL_TEXTURE_2D, shadowTexture[0])
        map(2, if (vinyl) (if (worn) "sticker-normal" else "sticker-clean") else if (worn) "plastic-normal" else null)
        map(3, if (coated) (if (worn) "coat-worn" else "coat") else if (vinyl && !worn) "sticker-clean" else null)
        map(4, if (worn) (if (vinyl) "sticker-rough" else "plastic-rough") else null)
        map(5, if (worn && vinyl) "sticker-mask" else null); map(6, if (worn && vinyl) "sticker-edge" else null)
        map(7, if (worn) "plastic-normal" else null); map(8, if (worn) "plastic-rough" else null)
        cube.unit("uEnv", 0); cube.unit("uShadowMap", 1); cube.unit("uCoatMap", 3); cube.unit("uMaskMap", 5); cube.unit("uLipMap", 6)

        val floor = if (worn) .72f else 1f
        val colours = Stickers.of(look.vivid)
        var last = -1
        for (item in items) {
            if (item.kind != last) {
                last = item.kind
                if (item.kind == CAP) {
                    cube.unit("uNormalMap", 2); cube.unit("uRoughMap", 4)
                    val (rough, index) = when (model) { Model.Tiles, Model.Standard -> .235f to 1.46f; Model.Speedcube -> .30f to 1.46f; Model.Uv -> .17f to 1.52f; else -> .32f to 1.46f }
                    cube.set("uSurface", rough / floor, index, gloss, spread / floor)
                    cube.set("uEnvLight", light["env"] * light.scale); cube.set("uCoated", if (coated) 1f else 0f); cube.set("uNormalFilm", if (vinyl && worn) 1f else 0f)
                    val normal = if (vinyl) (if (worn) .42f else .30f) else if (!worn) 0f else if (model == Model.Tiles) 1.25f else if (coated) .7f else 1.3f
                    cube.set("uMaps", normal, if (coated) .8f else if (vinyl && !worn) .12f else 0f, if (worn) 1f else 0f, if (worn && vinyl) 1f else 0f)
                } else {
                    val holder = item.kind == HOLDER
                    val (colour, rough, env) = when (look.core) { Core.White -> Triple(0x4A4D50, .34f, .52f); Core.Black -> Triple(0x16181B, .32f, .34f); Core.Green -> Triple(0x1D7A45, .33f, .40f) }
                    cube.unit("uNormalMap", 7); cube.unit("uRoughMap", 8)
                    cube.set("uBase", linear(colour)); cube.set("uSurface", (if (holder) .23f else rough) / floor, if (holder) 1.49f else 1.5f, if (holder) .42f else .3f, (if (holder) .12f else .16f) / floor)
                    cube.set("uEnvLight", env); cube.set("uCoated", 0f); cube.set("uNormalFilm", 0f); cube.set("uMaps", if (worn) 1.3f else 0f, 0f, if (worn) 1f else 0f, 0f)
                }
            }
            if (item.face != null) {
                val c = colours.getValue(item.face)
                // The exporter reserves five byte levels for tints above 1.0.
                val gain = if (even) 255f / 250f else 1f
                cube.set("uBase", linear(c.red) * gain, linear(c.green) * gain, linear(c.blue) * gain)
            }
            cube.set("uModel", item.model); shape.draw(item.part)
        }
        glBindVertexArray(0)
    }

    private fun linear(v: Float) = if (v <= .04045f) v / 12.92f else ((v + .055f) / 1.055f).pow(2.4f)
    private fun linear(hex: Int) = floatArrayOf(linear((hex shr 16 and 255) / 255f), linear((hex shr 8 and 255) / 255f), linear((hex and 255) / 255f))

    private companion object { const val CAP = 0; const val HOLDER = 1; const val BODY = 2; const val SHADOW = 1024; const val SPARE = GL_TEXTURE15 }
}
