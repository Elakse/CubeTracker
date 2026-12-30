package com.elakse.cube.cube

import com.elakse.cube.core.Stance
import com.elakse.cube.core.V3
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

/** Column-major 4x4 matrices, as OpenGL reads them. */
internal object M {
    fun identity() = FloatArray(16).also { it[0] = 1f; it[5] = 1f; it[10] = 1f; it[15] = 1f }
    fun mul(a: FloatArray, b: FloatArray): FloatArray {
        val o = FloatArray(16)
        for (c in 0..3) for (r in 0..3) o[c * 4 + r] = a[r] * b[c * 4] + a[4 + r] * b[c * 4 + 1] + a[8 + r] * b[c * 4 + 2] + a[12 + r] * b[c * 4 + 3]
        return o
    }
    fun move(x: Float, y: Float, z: Float) = identity().also { it[12] = x; it[13] = y; it[14] = z }
    fun scale(k: Float) = identity().also { it[0] = k; it[5] = k; it[10] = k }
    fun spin(x: Float, y: Float, z: Float, angle: Float): FloatArray {
        val c = cos(angle); val s = sin(angle); val k = 1 - c
        return floatArrayOf(x * x * k + c, y * x * k + z * s, z * x * k - y * s, 0f, x * y * k - z * s, y * y * k + c, z * y * k + x * s, 0f, x * z * k + y * s, y * z * k - x * s, z * z * k + c, 0f, 0f, 0f, 0f, 1f)
    }
    fun basis(right: V3, up: V3, normal: V3, at: Float) = floatArrayOf(
        right.x.toFloat(), right.y.toFloat(), right.z.toFloat(), 0f, up.x.toFloat(), up.y.toFloat(), up.z.toFloat(), 0f,
        normal.x.toFloat(), normal.y.toFloat(), normal.z.toFloat(), 0f, normal.x * at, normal.y * at, normal.z * at, 1f,
    )
    /** From a piece's solved place to where it is held now. */
    fun stance(s: Stance) = floatArrayOf(s.x.x.toFloat(), s.x.y.toFloat(), s.x.z.toFloat(), 0f, s.y.x.toFloat(), s.y.y.toFloat(), s.y.z.toFloat(), 0f, s.z.x.toFloat(), s.z.y.toFloat(), s.z.z.toFloat(), 0f, 0f, 0f, 0f, 1f)
    /** A small offset and tilt: offset xyz, then a quaternion. */
    fun rest(v: FloatArray): FloatArray {
        val x = v[3]; val y = v[4]; val z = v[5]; val w = v[6]
        return floatArrayOf(1 - 2 * (y * y + z * z), 2 * (x * y + z * w), 2 * (x * z - y * w), 0f, 2 * (x * y - z * w), 1 - 2 * (x * x + z * z), 2 * (y * z + x * w), 0f, 2 * (x * z + y * w), 2 * (y * z - x * w), 1 - 2 * (x * x + y * y), 0f, v[0], v[1], v[2], 1f)
    }
    fun perspective(fov: Float, aspect: Float, near: Float, far: Float): FloatArray {
        val t = 1 / tan(fov / 2)
        return floatArrayOf(t / aspect, 0f, 0f, 0f, 0f, t, 0f, 0f, 0f, 0f, (far + near) / (near - far), -1f, 0f, 0f, 2 * far * near / (near - far), 0f)
    }
    fun ortho(half: Float, near: Float, far: Float) = floatArrayOf(1 / half, 0f, 0f, 0f, 0f, 1 / half, 0f, 0f, 0f, 0f, -2 / (far - near), 0f, 0f, 0f, -(far + near) / (far - near), 1f)
    fun look(eye: FloatArray, at: FloatArray): FloatArray {
        fun unit(a: FloatArray): FloatArray { val l = sqrt(a[0] * a[0] + a[1] * a[1] + a[2] * a[2]); return floatArrayOf(a[0] / l, a[1] / l, a[2] / l) }
        fun cross(a: FloatArray, b: FloatArray) = floatArrayOf(a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0])
        fun dot(a: FloatArray, b: FloatArray) = a[0] * b[0] + a[1] * b[1] + a[2] * b[2]
        val z = unit(floatArrayOf(eye[0] - at[0], eye[1] - at[1], eye[2] - at[2])); val x = unit(cross(floatArrayOf(0f, 1f, 0f), z)); val y = cross(z, x)
        return floatArrayOf(x[0], y[0], z[0], 0f, x[1], y[1], z[1], 0f, x[2], y[2], z[2], 0f, -dot(x, eye), -dot(y, eye), -dot(z, eye), 1f)
    }
}
