package com.example.engine

import android.opengl.Matrix
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

data class Vec3(val x: Float, val y: Float, val z: Float)

data class ProjectedTag(
    val id: String,
    val name: String,
    val emote: String?,
    val screenX: Float,
    val screenY: Float,
    val isFemale: Boolean,
    val vehicleLabel: String?
)

object Math3D {
    fun degToRad(deg: Float): Float = (deg * PI / 180.0).toFloat()

    fun sinDeg(deg: Float): Float = sin(degToRad(deg))

    fun cosDeg(deg: Float): Float = cos(degToRad(deg))

    fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t.coerceIn(0f, 1f)

    fun lerpAngle(current: Float, target: Float, t: Float): Float {
        var diff = ((target - current + 180f) % 360f)
        if (diff < 0f) diff += 360f
        diff -= 180f
        return current + diff * t.coerceIn(0f, 1f)
    }

    fun normalizeAngle(deg: Float): Float {
        var a = deg % 360f
        if (a > 180f) a -= 360f
        if (a < -180f) a += 360f
        return a
    }

    fun projectToScreen(
        worldX: Float,
        worldY: Float,
        worldZ: Float,
        vpMatrix: FloatArray,
        viewportW: Int,
        viewportH: Int,
        outVec: FloatArray
    ): Boolean {
        val inVec = floatArrayOf(worldX, worldY, worldZ, 1f)
        Matrix.multiplyMV(outVec, 0, vpMatrix, 0, inVec, 0)
        val w = outVec[3]
        if (w <= 0.1f) return false
        val ndcX = outVec[0] / w
        val ndcY = outVec[1] / w
        val ndcZ = outVec[2] / w
        if (ndcZ < -1f || ndcZ > 1f) return false
        outVec[0] = (ndcX * 0.5f + 0.5f) * viewportW
        outVec[1] = (1f - (ndcY * 0.5f + 0.5f)) * viewportH
        return outVec[0] in -120f..(viewportW + 120f) && outVec[1] in -80f..(viewportH + 80f)
    }
}
