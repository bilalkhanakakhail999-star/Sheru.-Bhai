package com.example.engine

import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

class MeshData(vertices: FloatArray) {
    val vertexCount: Int = vertices.size / 6
    val buffer: FloatBuffer = ByteBuffer
        .allocateDirect(vertices.size * 4)
        .order(ByteOrder.nativeOrder())
        .asFloatBuffer()
        .apply {
            put(vertices)
            position(0)
        }
}

object MeshBuilder {
    // Format per vertex: x, y, z, nx, ny, nz (6 floats)
    fun createUnitCube(): MeshData {
        val verts = ArrayList<Float>(36 * 6)
        fun addTri(
            x1: Float, y1: Float, z1: Float,
            x2: Float, y2: Float, z2: Float,
            x3: Float, y3: Float, z3: Float,
            nx: Float, ny: Float, nz: Float
        ) {
            verts.add(x1); verts.add(y1); verts.add(z1); verts.add(nx); verts.add(ny); verts.add(nz)
            verts.add(x2); verts.add(y2); verts.add(z2); verts.add(nx); verts.add(ny); verts.add(nz)
            verts.add(x3); verts.add(y3); verts.add(z3); verts.add(nx); verts.add(ny); verts.add(nz)
        }

        fun addQuad(
            x1: Float, y1: Float, z1: Float,
            x2: Float, y2: Float, z2: Float,
            x3: Float, y3: Float, z3: Float,
            x4: Float, y4: Float, z4: Float,
            nx: Float, ny: Float, nz: Float
        ) {
            addTri(x1, y1, z1, x2, y2, z2, x3, y3, z3, nx, ny, nz)
            addTri(x1, y1, z1, x3, y3, z3, x4, y4, z4, nx, ny, nz)
        }

        val h = 0.5f
        // Front (+Z)
        addQuad(-h, -h, h, h, -h, h, h, h, h, -h, h, h, 0f, 0f, 1f)
        // Back (-Z)
        addQuad(h, -h, -h, -h, -h, -h, -h, h, -h, h, h, -h, 0f, 0f, -1f)
        // Right (+X)
        addQuad(h, -h, h, h, -h, -h, h, h, -h, h, h, h, 1f, 0f, 0f)
        // Left (-X)
        addQuad(-h, -h, -h, -h, -h, h, -h, h, h, -h, h, -h, -1f, 0f, 0f)
        // Top (+Y)
        addQuad(-h, h, h, h, h, h, h, h, -h, -h, h, -h, 0f, 1f, 0f)
        // Bottom (-Y)
        addQuad(-h, -h, -h, h, -h, -h, h, -h, h, -h, -h, h, 0f, -1f, 0f)

        return MeshData(verts.toFloatArray())
    }

    fun createCylinder(segments: Int = 14): MeshData {
        val verts = ArrayList<Float>()
        for (i in 0 until segments) {
            val a0 = (2.0 * PI * i / segments).toFloat()
            val a1 = (2.0 * PI * (i + 1) / segments).toFloat()
            val x0 = cos(a0) * 0.5f
            val z0 = sin(a0) * 0.5f
            val x1 = cos(a1) * 0.5f
            val z1 = sin(a1) * 0.5f
            val nx0 = cos(a0)
            val nz0 = sin(a0)
            val nx1 = cos(a1)
            val nz1 = sin(a1)

            // Side quad
            verts.addAll(listOf(x0, -0.5f, z0, nx0, 0f, nz0))
            verts.addAll(listOf(x1, -0.5f, z1, nx1, 0f, nz1))
            verts.addAll(listOf(x1, 0.5f, z1, nx1, 0f, nz1))

            verts.addAll(listOf(x0, -0.5f, z0, nx0, 0f, nz0))
            verts.addAll(listOf(x1, 0.5f, z1, nx1, 0f, nz1))
            verts.addAll(listOf(x0, 0.5f, z0, nx0, 0f, nz0))

            // Top cap
            verts.addAll(listOf(0f, 0.5f, 0f, 0f, 1f, 0f))
            verts.addAll(listOf(x1, 0.5f, z1, 0f, 1f, 0f))
            verts.addAll(listOf(x0, 0.5f, z0, 0f, 1f, 0f))

            // Bottom cap
            verts.addAll(listOf(0f, -0.5f, 0f, 0f, -1f, 0f))
            verts.addAll(listOf(x0, -0.5f, z0, 0f, -1f, 0f))
            verts.addAll(listOf(x1, -0.5f, z1, 0f, -1f, 0f))
        }
        return MeshData(verts.toFloatArray())
    }

    fun createCone(segments: Int = 12): MeshData {
        val verts = ArrayList<Float>()
        for (i in 0 until segments) {
            val a0 = (2.0 * PI * i / segments).toFloat()
            val a1 = (2.0 * PI * (i + 1) / segments).toFloat()
            val x0 = cos(a0) * 0.5f
            val z0 = sin(a0) * 0.5f
            val x1 = cos(a1) * 0.5f
            val z1 = sin(a1) * 0.5f
            val nx = cos((a0 + a1) * 0.5f)
            val nz = sin((a0 + a1) * 0.5f)

            verts.addAll(listOf(0f, 0.5f, 0f, nx, 0.45f, nz))
            verts.addAll(listOf(x1, -0.5f, z1, nx, 0.45f, nz))
            verts.addAll(listOf(x0, -0.5f, z0, nx, 0.45f, nz))

            verts.addAll(listOf(0f, -0.5f, 0f, 0f, -1f, 0f))
            verts.addAll(listOf(x0, -0.5f, z0, 0f, -1f, 0f))
            verts.addAll(listOf(x1, -0.5f, z1, 0f, -1f, 0f))
        }
        return MeshData(verts.toFloatArray())
    }

    fun createRampWedge(): MeshData {
        // Slopes up from Z=+0.5 (y=0) to Z=-0.5 (y=1)
        val verts = ArrayList<Float>()
        fun tri(
            x1: Float, y1: Float, z1: Float,
            x2: Float, y2: Float, z2: Float,
            x3: Float, y3: Float, z3: Float,
            nx: Float, ny: Float, nz: Float
        ) {
            verts.addAll(listOf(x1, y1, z1, nx, ny, nz))
            verts.addAll(listOf(x2, y2, z2, nx, ny, nz))
            verts.addAll(listOf(x3, y3, z3, nx, ny, nz))
        }
        // Slope top
        val sn = 0.707f
        tri(-0.5f, 0f, 0.5f, 0.5f, 0f, 0.5f, 0.5f, 1f, -0.5f, 0f, sn, sn)
        tri(-0.5f, 0f, 0.5f, 0.5f, 1f, -0.5f, -0.5f, 1f, -0.5f, 0f, sn, sn)
        // Back wall (-Z)
        tri(0.5f, 0f, -0.5f, -0.5f, 0f, -0.5f, -0.5f, 1f, -0.5f, 0f, 0f, -1f)
        tri(0.5f, 0f, -0.5f, -0.5f, 1f, -0.5f, 0.5f, 1f, -0.5f, 0f, 0f, -1f)
        // Left (-X)
        tri(-0.5f, 0f, -0.5f, -0.5f, 0f, 0.5f, -0.5f, 1f, -0.5f, -1f, 0f, 0f)
        // Right (+X)
        tri(0.5f, 0f, 0.5f, 0.5f, 0f, -0.5f, 0.5f, 1f, -0.5f, 1f, 0f, 0f)
        return MeshData(verts.toFloatArray())
    }

    fun createWaterGrid(minX: Float, maxX: Float, minZ: Float, maxZ: Float, nx: Int, nz: Int): MeshData {
        val verts = ArrayList<Float>(nx * nz * 6 * 6)
        val dx = (maxX - minX) / nx
        val dz = (maxZ - minZ) / nz
        for (ix in 0 until nx) {
            for (iz in 0 until nz) {
                val x0 = minX + ix * dx
                val x1 = x0 + dx
                val z0 = minZ + iz * dz
                val z1 = z0 + dz
                verts.addAll(listOf(x0, 0f, z0, 0f, 1f, 0f))
                verts.addAll(listOf(x0, 0f, z1, 0f, 1f, 0f))
                verts.addAll(listOf(x1, 0f, z1, 0f, 1f, 0f))

                verts.addAll(listOf(x0, 0f, z0, 0f, 1f, 0f))
                verts.addAll(listOf(x1, 0f, z1, 0f, 1f, 0f))
                verts.addAll(listOf(x1, 0f, z0, 0f, 1f, 0f))
            }
        }
        return MeshData(verts.toFloatArray())
    }

    fun createTerrainPatch(): MeshData {
        // Sampled terrain grid across -440..440 (38x38 cells for smooth coastal slope & hills)
        val steps = 40
        val minCoord = -440f
        val maxCoord = 440f
        val step = (maxCoord - minCoord) / steps
        val verts = ArrayList<Float>(steps * steps * 6 * 6)

        fun height(x: Float, z: Float) = WorldMap.baseTerrainHeight(x, z)
        fun normal(x: Float, z: Float): Triple<Float, Float, Float> {
            val hL = height(x - 2f, z)
            val hR = height(x + 2f, z)
            val hD = height(x, z - 2f)
            val hU = height(x, z + 2f)
            val nx = hL - hR
            val ny = 4f
            val nz = hD - hU
            val len = kotlin.math.sqrt(nx * nx + ny * ny + nz * nz)
            return Triple(nx / len, ny / len, nz / len)
        }

        for (ix in 0 until steps) {
            for (iz in 0 until steps) {
                val x0 = minCoord + ix * step
                val x1 = x0 + step
                val z0 = minCoord + iz * step
                val z1 = z0 + step

                val y00 = height(x0, z0); val n00 = normal(x0, z0)
                val y01 = height(x0, z1); val n01 = normal(x0, z1)
                val y11 = height(x1, z1); val n11 = normal(x1, z1)
                val y10 = height(x1, z0); val n10 = normal(x1, z0)

                verts.addAll(listOf(x0, y00, z0, n00.first, n00.second, n00.third))
                verts.addAll(listOf(x0, y01, z1, n01.first, n01.second, n01.third))
                verts.addAll(listOf(x1, y11, z1, n11.first, n11.second, n11.third))

                verts.addAll(listOf(x0, y00, z0, n00.first, n00.second, n00.third))
                verts.addAll(listOf(x1, y11, z1, n11.first, n11.second, n11.third))
                verts.addAll(listOf(x1, y10, z0, n10.first, n10.second, n10.third))
            }
        }
        return MeshData(verts.toFloatArray())
    }
}
