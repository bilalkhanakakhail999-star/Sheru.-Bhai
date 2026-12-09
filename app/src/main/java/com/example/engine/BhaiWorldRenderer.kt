package com.example.engine

import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import com.example.data.ActionState
import com.example.data.CharacterType
import com.example.data.CityWeather
import com.example.data.OutfitColor
import com.example.data.VehicleType
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

class BhaiWorldRenderer(
    private val physics: WorldPhysics
) : GLSurfaceView.Renderer {

    private lateinit var worldShader: WorldShaderProgram
    private lateinit var terrainShader: TerrainShaderProgram
    private lateinit var waterShader: WaterShaderProgram

    private lateinit var cubeMesh: MeshData
    private lateinit var cylinderMesh: MeshData
    private lateinit var coneMesh: MeshData
    private lateinit var rampMesh: MeshData
    private lateinit var terrainMesh: MeshData
    private lateinit var waterMesh: MeshData

    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)
    private val tempProjOut = FloatArray(4)

    private var viewportW = 1080
    private var viewportH = 1920
    private var lastTimeNs = System.nanoTime()

    private var sunDir = floatArrayOf(0.55f, 0.55f, -0.62f)
    private var sunColor = floatArrayOf(1.0f, 0.78f, 0.52f)
    private var fogColor = floatArrayOf(0.95f, 0.62f, 0.45f)
    private var waterColor = floatArrayOf(0.04f, 0.48f, 0.62f)
    private var camX = 0f
    private var camY = 6f
    private var camZ = 18f

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)

        worldShader = WorldShaderProgram()
        terrainShader = TerrainShaderProgram()
        waterShader = WaterShaderProgram()

        cubeMesh = MeshBuilder.createUnitCube()
        cylinderMesh = MeshBuilder.createCylinder()
        coneMesh = MeshBuilder.createCone()
        rampMesh = MeshBuilder.createRampWedge()
        terrainMesh = MeshBuilder.createTerrainPatch()
        waterMesh = MeshBuilder.createWaterGrid(124f, 450f, -450f, 450f, 36, 48)
        lastTimeNs = System.nanoTime()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        viewportW = width.coerceAtLeast(1)
        viewportH = height.coerceAtLeast(1)
        GLES20.glViewport(0, 0, viewportW, viewportH)
        val ratio = viewportW.toFloat() / viewportH.toFloat()
        Matrix.perspectiveM(projMatrix, 0, 56f, ratio, 0.5f, 680f)
    }

    override fun onDrawFrame(gl: GL10?) {
        val now = System.nanoTime()
        val dt = ((now - lastTimeNs) / 1_000_000_000.0).toFloat()
        lastTimeNs = now

        physics.step(dt)
        applyWeatherAtmosphere(physics.weather)

        GLES20.glClearColor(fogColor[0], fogColor[1], fogColor[2], 1f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)

        // Third-person chase camera
        val inVehicle = physics.activeVehicleId != null
        val baseDist = when (physics.cameraZoomMode) {
            1 -> if (inVehicle) 18f else 13f
            2 -> if (inVehicle) 9.5f else 6.0f
            else -> if (inVehicle) 13.5f else 8.8f
        }
        val speedZoom = (abs(physics.playerSpeed) * 0.08f).coerceAtMost(4f)
        val camDist = baseDist + speedZoom
        val pitchRad = Math3D.degToRad(physics.cameraPitchDeg.coerceIn(5f, 55f))
        val yawRad = Math3D.degToRad(physics.currentCameraYaw)

        val horizDist = camDist * cos(pitchRad)
        val vertDist = camDist * sin(pitchRad)
        camX = physics.playerX - sin(yawRad) * horizDist
        camZ = physics.playerZ + cos(yawRad) * horizDist
        val targetY = physics.playerY + if (inVehicle) 1.8f else 1.55f
        val minCamY = (WorldMap.groundHeight(camX, camZ) + 1.1f).coerceAtLeast(WorldMap.WATER_LEVEL + 0.9f)
        camY = (targetY + vertDist).coerceAtLeast(minCamY)

        Matrix.setLookAtM(
            viewMatrix, 0,
            camX, camY, camZ,
            physics.playerX, targetY, physics.playerZ,
            0f, 1f, 0f
        )
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

        drawTerrain()
        drawRoadsAndPier()
        drawRamps()
        drawBuildings()
        drawPalmTrees()
        drawVehicles()
        drawNpcs()
        drawLocalAndRemotePlayers()
        drawWaterAndRipples()
        if (physics.weather == CityWeather.RAIN) {
            drawRainStreaks()
        }
        updateProjectedTags()
    }

    private fun applyWeatherAtmosphere(w: CityWeather) {
        when (w) {
            CityWeather.SUNSET -> {
                sunDir = floatArrayOf(0.68f, 0.36f, -0.58f)
                sunColor = floatArrayOf(1.0f, 0.72f, 0.42f)
                fogColor = floatArrayOf(0.92f, 0.56f, 0.42f)
                waterColor = floatArrayOf(0.05f, 0.44f, 0.58f)
            }
            CityWeather.DAY -> {
                sunDir = floatArrayOf(0.45f, 0.85f, -0.30f)
                sunColor = floatArrayOf(1.0f, 0.96f, 0.88f)
                fogColor = floatArrayOf(0.55f, 0.80f, 0.96f)
                waterColor = floatArrayOf(0.04f, 0.55f, 0.76f)
            }
            CityWeather.NIGHT -> {
                sunDir = floatArrayOf(-0.40f, 0.75f, 0.50f)
                sunColor = floatArrayOf(0.32f, 0.42f, 0.72f)
                fogColor = floatArrayOf(0.05f, 0.08f, 0.16f)
                waterColor = floatArrayOf(0.02f, 0.14f, 0.28f)
            }
            CityWeather.RAIN -> {
                sunDir = floatArrayOf(0.25f, 0.78f, -0.25f)
                sunColor = floatArrayOf(0.58f, 0.64f, 0.72f)
                fogColor = floatArrayOf(0.30f, 0.36f, 0.44f)
                waterColor = floatArrayOf(0.05f, 0.28f, 0.38f)
            }
        }
    }

    private fun drawTerrain() {
        GLES20.glUseProgram(terrainShader.programId)
        GLES20.glUniformMatrix4fv(terrainShader.uMvpMatrix, 1, false, vpMatrix, 0)
        GLES20.glUniform3fv(terrainShader.uSunDir, 1, sunDir, 0)
        GLES20.glUniform3fv(terrainShader.uSunColor, 1, sunColor, 0)
        GLES20.glUniform3f(terrainShader.uCameraPos, camX, camY, camZ)
        GLES20.glUniform3fv(terrainShader.uFogColor, 1, fogColor, 0)
        bindAndDrawMesh(terrainMesh, terrainShader.aPosition, terrainShader.aNormal)
    }

    private fun beginWorldShader() {
        GLES20.glUseProgram(worldShader.programId)
        GLES20.glUniform3fv(worldShader.uSunDir, 1, sunDir, 0)
        GLES20.glUniform3fv(worldShader.uSunColor, 1, sunColor, 0)
        GLES20.glUniform3f(worldShader.uCameraPos, camX, camY, camZ)
        GLES20.glUniform3fv(worldShader.uFogColor, 1, fogColor, 0)
    }

    private fun drawBox(
        x: Float, y: Float, z: Float,
        sx: Float, sy: Float, sz: Float,
        yaw: Float,
        r: Float, g: Float, b: Float,
        spec: Float = 0.25f,
        emissive: Float = 0f,
        pitch: Float = 0f,
        roll: Float = 0f
    ) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, y, z)
        if (yaw != 0f) Matrix.rotateM(modelMatrix, 0, -yaw, 0f, 1f, 0f)
        if (roll != 0f) Matrix.rotateM(modelMatrix, 0, roll, 0f, 0f, 1f)
        if (pitch != 0f) Matrix.rotateM(modelMatrix, 0, pitch, 1f, 0f, 0f)
        Matrix.scaleM(modelMatrix, 0, sx, sy, sz)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)

        GLES20.glUniformMatrix4fv(worldShader.uMvpMatrix, 1, false, mvpMatrix, 0)
        GLES20.glUniformMatrix4fv(worldShader.uModelMatrix, 1, false, modelMatrix, 0)
        GLES20.glUniform3f(worldShader.uColor, r, g, b)
        GLES20.glUniform1f(worldShader.uSpecularStrength, spec)
        GLES20.glUniform1f(worldShader.uEmissive, emissive)
        bindAndDrawMesh(cubeMesh, worldShader.aPosition, worldShader.aNormal)
    }

    private fun drawCylinder(
        x: Float, y: Float, z: Float,
        sx: Float, sy: Float, sz: Float,
        yaw: Float, rotZ: Float,
        r: Float, g: Float, b: Float,
        spec: Float = 0.35f
    ) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, y, z)
        if (yaw != 0f) Matrix.rotateM(modelMatrix, 0, -yaw, 0f, 1f, 0f)
        if (rotZ != 0f) Matrix.rotateM(modelMatrix, 0, rotZ, 0f, 0f, 1f)
        Matrix.scaleM(modelMatrix, 0, sx, sy, sz)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)

        GLES20.glUniformMatrix4fv(worldShader.uMvpMatrix, 1, false, mvpMatrix, 0)
        GLES20.glUniformMatrix4fv(worldShader.uModelMatrix, 1, false, modelMatrix, 0)
        GLES20.glUniform3f(worldShader.uColor, r, g, b)
        GLES20.glUniform1f(worldShader.uSpecularStrength, spec)
        GLES20.glUniform1f(worldShader.uEmissive, 0f)
        bindAndDrawMesh(cylinderMesh, worldShader.aPosition, worldShader.aNormal)
    }

    private fun drawCone(
        x: Float, y: Float, z: Float,
        sx: Float, sy: Float, sz: Float,
        r: Float, g: Float, b: Float
    ) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, y, z)
        Matrix.scaleM(modelMatrix, 0, sx, sy, sz)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(worldShader.uMvpMatrix, 1, false, mvpMatrix, 0)
        GLES20.glUniformMatrix4fv(worldShader.uModelMatrix, 1, false, modelMatrix, 0)
        GLES20.glUniform3f(worldShader.uColor, r, g, b)
        GLES20.glUniform1f(worldShader.uSpecularStrength, 0.1f)
        GLES20.glUniform1f(worldShader.uEmissive, 0f)
        bindAndDrawMesh(coneMesh, worldShader.aPosition, worldShader.aNormal)
    }

    private fun drawRoadsAndPier() {
        beginWorldShader()
        for (road in WorldMap.roads) {
            val w = if (road.isEastWest) road.length else road.width
            val l = if (road.isEastWest) road.width else road.length
            drawBox(road.x, 0.08f, road.z, w, 0.16f, l, 0f, 0.13f, 0.14f, 0.17f, spec = 0.18f)
            // Center dashed stripe
            val dashCount = 18
            val span = if (road.isEastWest) road.length else road.length
            val step = span / dashCount
            for (i in 0 until dashCount) {
                val offset = -span * 0.5f + (i + 0.5f) * step
                val dx = if (road.isEastWest) road.x + offset else road.x
                val dz = if (road.isEastWest) road.z else road.z + offset
                val dw = if (road.isEastWest) 12f else 0.7f
                val dl = if (road.isEastWest) 0.7f else 12f
                drawBox(dx, 0.17f, dz, dw, 0.03f, dl, 0f, 0.95f, 0.78f, 0.25f, spec = 0.05f, emissive = 0.1f)
            }
        }

        // Coastal Pier / Wooden Deck over ocean
        drawBox(176f, 1.2f, 0f, 120f, 0.45f, 13f, 0f, 0.52f, 0.36f, 0.22f, spec = 0.15f)
        // Pier support pilings
        for (px in 125..230 step 25) {
            drawCylinder(px.toFloat(), -1.5f, -5.5f, 1.0f, 5.5f, 1.0f, 0f, 0f, 0.35f, 0.24f, 0.16f)
            drawCylinder(px.toFloat(), -1.5f, 5.5f, 1.0f, 5.5f, 1.0f, 0f, 0f, 0.35f, 0.24f, 0.16f)
        }

        // Stunt Helipad circle
        drawCylinder(-190f, 0.15f, 165f, 26f, 0.18f, 26f, 0f, 0f, 0.18f, 0.22f, 0.26f)
        drawBox(-190f, 0.26f, 165f, 12f, 0.04f, 2.2f, 0f, 1f, 0.8f, 0.1f, emissive = 0.2f)
    }

    private fun drawRamps() {
        beginWorldShader()
        for (ramp in WorldMap.ramps) {
            val baseY = WorldMap.baseTerrainHeight(ramp.x, ramp.z)
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, ramp.x, baseY, ramp.z)
            if (!ramp.facingNorth) Matrix.rotateM(modelMatrix, 0, 180f, 0f, 1f, 0f)
            Matrix.scaleM(modelMatrix, 0, ramp.width, ramp.height, ramp.length)
            Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)

            GLES20.glUniformMatrix4fv(worldShader.uMvpMatrix, 1, false, mvpMatrix, 0)
            GLES20.glUniformMatrix4fv(worldShader.uModelMatrix, 1, false, modelMatrix, 0)
            GLES20.glUniform3f(worldShader.uColor, 0.96f, 0.56f, 0.12f)
            GLES20.glUniform1f(worldShader.uSpecularStrength, 0.3f)
            GLES20.glUniform1f(worldShader.uEmissive, 0.08f)
            bindAndDrawMesh(rampMesh, worldShader.aPosition, worldShader.aNormal)
        }
    }

    private fun drawBuildings() {
        beginWorldShader()
        val isNight = physics.weather == CityWeather.NIGHT || physics.weather == CityWeather.SUNSET
        for (b in WorldMap.buildings) {
            val baseY = WorldMap.baseTerrainHeight(b.x, b.z)
            val dist = kotlin.math.hypot(b.x - camX, b.z - camZ)
            if (dist > 460f) continue

            drawBox(
                x = b.x,
                y = baseY + b.height * 0.5f,
                z = b.z,
                sx = b.width,
                sy = b.height,
                sz = b.depth,
                yaw = 0f,
                r = b.r,
                g = b.g,
                b = b.b,
                spec = 0.45f
            )

            // Glowing roof trim / neon crown
            b.roofAccentColor?.let { (ar, ag, ab) ->
                drawBox(
                    x = b.x,
                    y = baseY + b.height + 0.7f,
                    z = b.z,
                    sx = b.width * 0.92f,
                    sy = 1.2f,
                    sz = b.depth * 0.92f,
                    yaw = 0f,
                    r = ar,
                    g = ag,
                    b = ab,
                    spec = 0.6f,
                    emissive = if (isNight) 0.75f else 0.25f
                )
            }

            // Lit window bands on nearby towers
            if (b.hasLitWindows && dist < 240f) {
                val floors = (b.height / 8f).toInt().coerceIn(2, 7)
                val emissive = if (physics.weather == CityWeather.NIGHT) 0.85f else 0.22f
                for (f in 1 until floors) {
                    val wy = baseY + f * (b.height / floors)
                    drawBox(
                        x = b.x,
                        y = wy,
                        z = b.z,
                        sx = b.width + 0.25f,
                        sy = 1.6f,
                        sz = b.depth + 0.25f,
                        yaw = 0f,
                        r = 0.98f,
                        g = 0.86f,
                        b = 0.55f,
                        spec = 0.8f,
                        emissive = emissive
                    )
                }
            }
        }
    }

    private fun drawPalmTrees() {
        beginWorldShader()
        for (tree in WorldMap.palmTrees) {
            val dist = kotlin.math.hypot(tree.x - camX, tree.z - camZ)
            if (dist > 260f) continue
            val baseY = WorldMap.baseTerrainHeight(tree.x, tree.z)
            drawCylinder(
                tree.x, baseY + tree.height * 0.42f, tree.z,
                0.75f, tree.height * 0.85f, 0.75f,
                0f, 0f,
                0.46f, 0.30f, 0.18f,
                spec = 0.08f
            )
            // Layered green palm crown cones
            drawCone(tree.x, baseY + tree.height * 0.86f, tree.z, 5.2f, 2.4f, 5.2f, 0.14f, 0.58f, 0.22f)
            drawCone(tree.x, baseY + tree.height * 0.98f, tree.z, 3.8f, 2.2f, 3.8f, 0.18f, 0.68f, 0.26f)
        }
    }

    private fun drawVehicles() {
        beginWorldShader()
        for (v in physics.vehicles) {
            val isDriving = v.id == physics.activeVehicleId
            val braking = isDriving && physics.input.brakeHeld
            drawVehicleModel(v.type, v.x, v.y, v.z, v.yaw, v.leanDeg, v.wheelSpin, braking, isNight = physics.weather == CityWeather.NIGHT)
        }
    }

    private fun drawVehicleModel(
        type: VehicleType,
        x: Float, y: Float, z: Float,
        yaw: Float, leanDeg: Float, wheelSpin: Float,
        braking: Boolean, isNight: Boolean
    ) {
        val rad = Math3D.degToRad(yaw)
        val fwdX = sin(rad)
        val fwdZ = -cos(rad)
        val rightX = cos(rad)
        val rightZ = sin(rad)
        val headlightEmissive = if (isNight) 0.95f else 0.35f
        val tailEmissive = if (braking) 1.0f else if (isNight) 0.7f else 0.25f

        when (type) {
            VehicleType.SUPERCAR -> {
                // Lower sleek chassis
                drawBox(x, y + 0.65f, z, 2.25f, 0.65f, 4.7f, yaw, type.r, type.g, type.b, spec = 0.9f, roll = leanDeg)
                // Glass cockpit cabin
                drawBox(x - fwdX * 0.2f, y + 1.15f, z - fwdZ * 0.2f, 1.75f, 0.55f, 2.15f, yaw, 0.10f, 0.14f, 0.20f, spec = 0.95f, roll = leanDeg)
                // Rear spoiler
                drawBox(x - fwdX * 2.15f, y + 1.18f, z - fwdZ * 2.15f, 2.1f, 0.12f, 0.42f, yaw, 0.12f, 0.12f, 0.14f, spec = 0.6f, roll = leanDeg)
                // Headlights & taillights
                drawBox(x + fwdX * 2.34f + rightX * 0.75f, y + 0.68f, z + fwdZ * 2.34f + rightZ * 0.75f, 0.42f, 0.18f, 0.1f, yaw, 1f, 0.96f, 0.8f, emissive = headlightEmissive)
                drawBox(x + fwdX * 2.34f - rightX * 0.75f, y + 0.68f, z + fwdZ * 2.34f - rightZ * 0.75f, 0.42f, 0.18f, 0.1f, yaw, 1f, 0.96f, 0.8f, emissive = headlightEmissive)
                drawBox(x - fwdX * 2.34f, y + 0.72f, z - fwdZ * 2.34f, 1.85f, 0.14f, 0.1f, yaw, 1f, 0.12f, 0.12f, emissive = tailEmissive)
                // 4 Wheels
                for ((wx, wz) in listOf(-1.08f to 1.45f, 1.08f to 1.45f, -1.08f to -1.45f, 1.08f to -1.45f)) {
                    drawCylinder(x + rightX * wx + fwdX * wz, y + 0.42f, z + rightZ * wx + fwdZ * wz, 0.84f, 0.36f, 0.84f, yaw, 90f, 0.1f, 0.1f, 0.12f, spec = 0.4f)
                }
            }
            VehicleType.DESI_BIKE -> {
                // Frame + tank
                drawBox(x, y + 0.72f, z, 0.52f, 0.55f, 2.1f, yaw, type.r, type.g, type.b, spec = 0.85f, roll = leanDeg)
                drawBox(x + fwdX * 0.3f, y + 1.06f, z + fwdZ * 0.3f, 0.46f, 0.32f, 0.72f, yaw, 1.0f, 0.56f, 0.0f, spec = 0.85f, roll = leanDeg)
                // Handlebars & headlight
                drawBox(x + fwdX * 0.72f, y + 1.18f, z + fwdZ * 0.72f, 0.95f, 0.10f, 0.12f, yaw, 0.85f, 0.85f, 0.9f, roll = leanDeg)
                drawBox(x + fwdX * 0.98f, y + 1.05f, z + fwdZ * 0.98f, 0.24f, 0.24f, 0.18f, yaw, 1f, 0.95f, 0.75f, emissive = headlightEmissive, roll = leanDeg)
                // Front & rear wheel
                drawCylinder(x + fwdX * 0.85f, y + 0.40f, z + fwdZ * 0.85f, 0.80f, 0.24f, 0.80f, yaw, 90f, 0.08f, 0.08f, 0.1f)
                drawCylinder(x - fwdX * 0.82f, y + 0.40f, z - fwdZ * 0.82f, 0.80f, 0.28f, 0.80f, yaw, 90f, 0.08f, 0.08f, 0.1f)
            }
            VehicleType.SUV_JEEP -> {
                drawBox(x, y + 0.95f, z, 2.35f, 0.85f, 4.4f, yaw, type.r, type.g, type.b, spec = 0.55f, roll = leanDeg)
                drawBox(x - fwdX * 0.3f, y + 1.65f, z - fwdZ * 0.3f, 2.05f, 0.72f, 2.4f, yaw, 0.15f, 0.18f, 0.22f, spec = 0.6f, roll = leanDeg)
                // Spare tire on back
                drawCylinder(x - fwdX * 2.25f, y + 1.15f, z - fwdZ * 2.25f, 0.82f, 0.32f, 0.82f, yaw + 90f, 90f, 0.1f, 0.1f, 0.1f)
                // Headlights
                drawBox(x + fwdX * 2.22f + rightX * 0.7f, y + 1.0f, z + fwdZ * 2.22f + rightZ * 0.7f, 0.34f, 0.24f, 0.1f, yaw, 1f, 0.95f, 0.75f, emissive = headlightEmissive)
                drawBox(x + fwdX * 2.22f - rightX * 0.7f, y + 1.0f, z + fwdZ * 2.22f - rightZ * 0.7f, 0.34f, 0.24f, 0.1f, yaw, 1f, 0.95f, 0.75f, emissive = headlightEmissive)
                for ((wx, wz) in listOf(-1.15f to 1.45f, 1.15f to 1.45f, -1.15f to -1.45f, 1.15f to -1.45f)) {
                    drawCylinder(x + rightX * wx + fwdX * wz, y + 0.52f, z + rightZ * wx + fwdZ * wz, 1.04f, 0.42f, 1.04f, yaw, 90f, 0.1f, 0.1f, 0.1f)
                }
            }
            VehicleType.SPEEDBOAT -> {
                // Sleek boat hull + cyan racing stripe
                drawBox(x, y + 0.45f, z, 2.3f, 0.72f, 5.4f, yaw, 0.96f, 0.96f, 0.98f, spec = 0.9f, roll = leanDeg)
                drawBox(x + fwdX * 0.4f, y + 0.85f, z + fwdZ * 0.4f, 1.8f, 0.18f, 3.6f, yaw, 0.0f, 0.82f, 1.0f, spec = 0.8f, roll = leanDeg)
                drawBox(x + fwdX * 0.6f, y + 1.08f, z + fwdZ * 0.6f, 1.6f, 0.42f, 1.2f, yaw, 0.12f, 0.18f, 0.28f, spec = 0.95f, roll = leanDeg)
                // Outboard engine
                drawBox(x - fwdX * 2.75f, y + 0.70f, z - fwdZ * 2.75f, 0.55f, 0.80f, 0.55f, yaw, 0.18f, 0.20f, 0.24f)
            }
            VehicleType.NONE -> Unit
        }
    }

    private fun drawNpcs() {
        beginWorldShader()
        for (npc in physics.npcs) {
            val gy = WorldMap.groundHeight(npc.x, npc.z)
            drawCharacterModel(
                charType = npc.characterType,
                outfit = npc.outfitColor,
                x = npc.x,
                y = gy,
                z = npc.z,
                yaw = npc.yaw,
                phase = npc.phase,
                actionState = ActionState.WALK
            )
        }
    }

    private fun drawLocalAndRemotePlayers() {
        beginWorldShader()
        val localVeh = physics.activeVehicle()
        drawCharacterModel(
            charType = physics.characterType,
            outfit = physics.outfitColor,
            x = physics.playerX,
            y = if (localVeh != null) physics.playerY + 0.65f else physics.playerY,
            z = physics.playerZ,
            yaw = physics.playerYaw,
            phase = physics.walkPhase,
            actionState = physics.actionState
        )

        for (rp in physics.remotePlayers.values) {
            if (rp.vehicleType != VehicleType.NONE) {
                drawVehicleModel(
                    type = rp.vehicleType,
                    x = rp.x,
                    y = rp.y,
                    z = rp.z,
                    yaw = rp.yaw,
                    leanDeg = 0f,
                    wheelSpin = 0f,
                    braking = false,
                    isNight = physics.weather == CityWeather.NIGHT
                )
            }
            drawCharacterModel(
                charType = rp.characterType,
                outfit = rp.outfitColor,
                x = rp.x,
                y = if (rp.vehicleType != VehicleType.NONE) rp.y + 0.65f else rp.y,
                z = rp.z,
                yaw = rp.yaw,
                phase = rp.walkPhase,
                actionState = rp.actionState
            )
        }
    }

    private fun drawCharacterModel(
        charType: CharacterType,
        outfit: OutfitColor,
        x: Float, y: Float, z: Float,
        yaw: Float,
        phase: Float,
        actionState: ActionState
    ) {
        val rad = Math3D.degToRad(yaw)
        val fwdX = sin(rad)
        val fwdZ = -cos(rad)
        val rightX = cos(rad)
        val rightZ = sin(rad)

        val isDriving = actionState == ActionState.DRIVE_CAR ||
            actionState == ActionState.DRIVE_BIKE ||
            actionState == ActionState.DRIVE_JEEP ||
            actionState == ActionState.DRIVE_BOAT
        val isSwimming = actionState == ActionState.SWIM
        val isMoving = actionState == ActionState.WALK || actionState == ActionState.RUN

        val swing = if (isMoving) sin(phase) * 0.42f else if (isSwimming) sin(phase * 1.4f) * 0.65f else 0f

        if (isSwimming) {
            // Horizontal freestyle swimming pose at water surface
            val bob = sin(phase * 0.8f) * 0.06f
            // Torso horizontal
            drawBox(x, y + 0.25f + bob, z, 0.56f, 0.28f, 0.78f, yaw, outfit.r, outfit.g, outfit.b)
            // Head forward
            drawBox(x + fwdX * 0.52f, y + 0.42f + bob, z + fwdZ * 0.52f, 0.36f, 0.36f, 0.36f, yaw, charType.skinR, charType.skinG, charType.skinB)
            // Hair
            drawBox(x + fwdX * 0.48f, y + 0.58f + bob, z + fwdZ * 0.48f, 0.39f, 0.14f, 0.39f, yaw, charType.hairR, charType.hairG, charType.hairB)
            if (charType.isFemale) {
                drawBox(x + fwdX * 0.25f, y + 0.50f + bob, z + fwdZ * 0.25f, 0.20f, 0.16f, 0.32f, yaw, charType.hairR, charType.hairG, charType.hairB)
            }
            // Crawling arms
            drawBox(x + rightX * 0.36f + fwdX * (0.25f + swing * 0.45f), y + 0.28f + bob, z + rightZ * 0.36f + fwdZ * (0.25f + swing * 0.45f), 0.18f, 0.18f, 0.62f, yaw, charType.skinR, charType.skinG, charType.skinB)
            drawBox(x - rightX * 0.36f + fwdX * (0.25f - swing * 0.45f), y + 0.28f + bob, z - rightZ * 0.36f + fwdZ * (0.25f - swing * 0.45f), 0.18f, 0.18f, 0.62f, yaw, charType.skinR, charType.skinG, charType.skinB)
            return
        }

        if (isDriving) {
            // Upper torso + head seated inside car/on bike
            drawBox(x, y + 0.68f, z, 0.54f, 0.58f, 0.34f, yaw, outfit.r, outfit.g, outfit.b)
            drawBox(x, y + 1.18f, z, 0.36f, 0.36f, 0.36f, yaw, charType.skinR, charType.skinG, charType.skinB)
            drawBox(x, y + 1.38f, z, 0.39f, 0.14f, 0.39f, yaw, charType.hairR, charType.hairG, charType.hairB)
            if (charType.isFemale) {
                drawBox(x - fwdX * 0.20f, y + 1.20f, z - fwdZ * 0.20f, 0.22f, 0.36f, 0.16f, yaw, charType.hairR, charType.hairG, charType.hairB)
            }
            return
        }

        // Standing / Walking / Running articulated character
        val shoulderW = if (charType.isFemale) 0.52f else 0.62f
        val waistW = if (charType.isFemale) 0.42f else 0.52f

        // Legs (pants/jeans)
        val legOffset = 0.15f
        drawBox(
            x + rightX * legOffset + fwdX * (swing * 0.35f),
            y + 0.42f,
            z + rightZ * legOffset + fwdZ * (swing * 0.35f),
            0.20f, 0.84f, 0.22f, yaw,
            0.12f, 0.14f, 0.22f, pitch = swing * 32f
        )
        drawBox(
            x - rightX * legOffset - fwdX * (swing * 0.35f),
            y + 0.42f,
            z - rightZ * legOffset - fwdZ * (swing * 0.35f),
            0.20f, 0.84f, 0.22f, yaw,
            0.12f, 0.14f, 0.22f, pitch = -swing * 32f
        )

        // Torso (outfit color)
        drawBox(x, y + 1.16f, z, waistW, 0.68f, 0.32f, yaw, outfit.r, outfit.g, outfit.b, spec = 0.3f)

        // Arms
        val armDist = shoulderW * 0.5f + 0.08f
        drawBox(
            x + rightX * armDist - fwdX * (swing * 0.32f),
            y + 1.14f,
            z + rightZ * armDist - fwdZ * (swing * 0.32f),
            0.16f, 0.62f, 0.18f, yaw,
            outfit.r * 0.85f, outfit.g * 0.85f, outfit.b * 0.85f, pitch = -swing * 30f
        )
        drawBox(
            x - rightX * armDist + fwdX * (swing * 0.32f),
            y + 1.14f,
            z - rightZ * armDist + fwdZ * (swing * 0.32f),
            0.16f, 0.62f, 0.18f, yaw,
            outfit.r * 0.85f, outfit.g * 0.85f, outfit.b * 0.85f, pitch = swing * 30f
        )

        // Head
        drawBox(x, y + 1.72f, z, 0.38f, 0.38f, 0.38f, yaw, charType.skinR, charType.skinG, charType.skinB)
        // Hair crown
        drawBox(x, y + 1.94f, z, 0.41f, 0.14f, 0.41f, yaw, charType.hairR, charType.hairG, charType.hairB)

        if (charType.isFemale) {
            // Long back hair / ponytail for female characters
            drawBox(x - fwdX * 0.22f, y + 1.66f, z - fwdZ * 0.22f, 0.24f, 0.48f, 0.16f, yaw, charType.hairR, charType.hairG, charType.hairB)
        } else if (charType == CharacterType.BOY_SHERU) {
            // Iconic Sheru sunglasses visor
            drawBox(x + fwdX * 0.19f, y + 1.74f, z + fwdZ * 0.19f, 0.34f, 0.10f, 0.06f, yaw, 0.05f, 0.05f, 0.08f, spec = 0.9f)
        }
    }

    private fun drawWaterAndRipples() {
        GLES20.glUseProgram(waterShader.programId)
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, 0f, WorldMap.WATER_LEVEL, 0f)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)

        GLES20.glUniformMatrix4fv(waterShader.uMvpMatrix, 1, false, mvpMatrix, 0)
        GLES20.glUniform1f(waterShader.uTime, physics.worldTime)
        GLES20.glUniform3fv(waterShader.uSunDir, 1, sunDir, 0)
        GLES20.glUniform3fv(waterShader.uSunColor, 1, sunColor, 0)
        GLES20.glUniform3f(waterShader.uCameraPos, camX, camY, camZ)
        GLES20.glUniform3fv(waterShader.uFogColor, 1, fogColor, 0)
        GLES20.glUniform3fv(waterShader.uWaterColor, 1, waterColor, 0)
        bindAndDrawMesh(waterMesh, waterShader.aPosition, waterShader.aNormal)

        // Draw water splash ripple rings
        if (physics.ripples.isNotEmpty()) {
            beginWorldShader()
            for (r in physics.ripples) {
                val p = (r.age / r.maxAge).coerceIn(0f, 1f)
                val radius = 0.8f + p * 3.8f
                val fade = 1f - p
                drawCylinder(
                    r.x, WorldMap.WATER_LEVEL + 0.04f, r.z,
                    radius, 0.05f, radius,
                    0f, 0f,
                    0.85f * fade + waterColor[0] * (1f - fade),
                    0.95f * fade + waterColor[1] * (1f - fade),
                    1.0f * fade + waterColor[2] * (1f - fade),
                    spec = 0.6f
                )
            }
        }
    }

    private fun drawRainStreaks() {
        beginWorldShader()
        val px = physics.playerX
        val pz = physics.playerZ
        for (i in 0 until 45) {
            val rx = px + ((i * 73) % 46) - 23f
            val rz = pz + ((i * 41) % 46) - 23f
            val fall = ((physics.worldTime * 34f + i * 3.7f) % 24f)
            val ry = 22f - fall
            drawBox(rx, ry, rz, 0.05f, 1.4f, 0.05f, 0f, 0.72f, 0.84f, 0.96f, emissive = 0.25f)
        }
    }

    private fun updateProjectedTags() {
        val list = ArrayList<ProjectedTag>()
        for (rp in physics.remotePlayers.values) {
            val ok = Math3D.projectToScreen(
                rp.x, rp.y + 2.45f, rp.z,
                vpMatrix, viewportW, viewportH, tempProjOut
            )
            if (ok) {
                list.add(
                    ProjectedTag(
                        id = rp.userId,
                        name = rp.displayName,
                        emote = rp.emoteText,
                        screenX = tempProjOut[0],
                        screenY = tempProjOut[1],
                        isFemale = rp.characterType.isFemale,
                        vehicleLabel = if (rp.vehicleType != VehicleType.NONE) rp.vehicleType.displayName else null
                    )
                )
            }
        }
        // Also project local emote if active
        physics.emoteText?.let { emote ->
            val ok = Math3D.projectToScreen(
                physics.playerX, physics.playerY + 2.55f, physics.playerZ,
                vpMatrix, viewportW, viewportH, tempProjOut
            )
            if (ok) {
                list.add(
                    ProjectedTag(
                        id = "local_emote",
                        name = physics.playerName,
                        emote = emote,
                        screenX = tempProjOut[0],
                        screenY = tempProjOut[1],
                        isFemale = physics.characterType.isFemale,
                        vehicleLabel = null
                    )
                )
            }
        }
        physics.projectedTags = list
    }

    private fun bindAndDrawMesh(mesh: MeshData, aPos: Int, aNorm: Int) {
        val buf = mesh.buffer
        val stride = 6 * 4
        buf.position(0)
        GLES20.glEnableVertexAttribArray(aPos)
        GLES20.glVertexAttribPointer(aPos, 3, GLES20.GL_FLOAT, false, stride, buf)

        buf.position(3)
        GLES20.glEnableVertexAttribArray(aNorm)
        GLES20.glVertexAttribPointer(aNorm, 3, GLES20.GL_FLOAT, false, stride, buf)

        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, mesh.vertexCount)
        GLES20.glDisableVertexAttribArray(aPos)
        GLES20.glDisableVertexAttribArray(aNorm)
    }
}
