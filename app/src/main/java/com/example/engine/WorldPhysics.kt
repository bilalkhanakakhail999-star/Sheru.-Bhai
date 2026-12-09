package com.example.engine

import com.example.data.ActionState
import com.example.data.CharacterType
import com.example.data.CityWeather
import com.example.data.OutfitColor
import com.example.data.RoomPlayer
import com.example.data.VehicleType
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

data class SplashRipple(
    var x: Float,
    var z: Float,
    var age: Float,
    val maxAge: Float = 0.85f
)

data class RemotePlayerVisual(
    val userId: String,
    val displayName: String,
    val characterType: CharacterType,
    val outfitColor: OutfitColor,
    var x: Float,
    var y: Float,
    var z: Float,
    var yaw: Float,
    var targetX: Float,
    var targetY: Float,
    var targetZ: Float,
    var targetYaw: Float,
    var speed: Float,
    var actionState: ActionState,
    var vehicleType: VehicleType,
    var emoteText: String?,
    var walkPhase: Float = 0f
)

data class PlayerHudSnapshot(
    val x: Float = 0f,
    val y: Float = 0f,
    val z: Float = 0f,
    val yaw: Float = 0f,
    val speedKmh: Int = 0,
    val actionState: ActionState = ActionState.IDLE,
    val activeVehicle: VehicleType = VehicleType.NONE,
    val nearbyVehicle: VehicleType? = null,
    val inWater: Boolean = false,
    val nitroFuel: Float = 1f,
    val zoneName: String = "Downtown Chowk"
)

data class ControlInputState(
    var joyX: Float = 0f,
    var joyY: Float = 0f,
    var sprintHeld: Boolean = false,
    var jumpQueued: Boolean = false,
    var gasHeld: Boolean = false,
    var brakeHeld: Boolean = false,
    var steerInput: Float = 0f, // -1 left .. +1 right
    var nitroHeld: Boolean = false
)

class WorldPhysics {
    val input = ControlInputState()

    var playerId: String = "local"
    var playerName: String = "Sheru"
    var characterType: CharacterType = CharacterType.BOY_SHERU
    var outfitColor: OutfitColor = OutfitColor.AMBER
    var emoteText: String? = null
    var emoteTimer: Float = 0f

    var weather: CityWeather = CityWeather.SUNSET

    var playerX: Float = 0f
    var playerY: Float = 0f
    var playerZ: Float = 4f
    var playerYaw: Float = 0f
    var playerVy: Float = 0f
    var playerSpeed: Float = 0f
    var walkPhase: Float = 0f
    var actionState: ActionState = ActionState.IDLE

    var activeVehicleId: String? = null
    var nitroFuel: Float = 1f

    // Camera orbit controls
    var cameraYawOffset: Float = 0f
    var cameraPitchDeg: Float = 18f
    var cameraZoomMode: Int = 0 // 0=Chase, 1=Wide, 2=Close
    var currentCameraYaw: Float = 0f

    val vehicles: MutableList<VehicleEntity> = WorldMap.createInitialVehicles()
    val npcs: List<NpcPedestrian> = WorldMap.createInitialNpcs()
    val remotePlayers: MutableMap<String, RemotePlayerVisual> = mutableMapOf()
    val ripples: MutableList<SplashRipple> = mutableListOf()

    var worldTime: Float = 0f
    private var rippleTimer: Float = 0f

    @Volatile
    var hudSnapshot: PlayerHudSnapshot = PlayerHudSnapshot()
        private set

    @Volatile
    var projectedTags: List<ProjectedTag> = emptyList()

    fun activeVehicle(): VehicleEntity? =
        activeVehicleId?.let { id -> vehicles.firstOrNull { it.id == id } }

    fun step(dtRaw: Float) {
        val dt = dtRaw.coerceIn(0.001f, 0.05f)
        worldTime += dt

        if (emoteTimer > 0f) {
            emoteTimer -= dt
            if (emoteTimer <= 0f) emoteText = null
        }

        val currentVeh = activeVehicle()
        if (currentVeh != null) {
            stepDriving(currentVeh, dt)
        } else {
            stepOnFootOrSwim(dt)
        }

        stepParkedVehicles(dt)
        stepNpcs(dt)
        stepRemotePlayers(dt)
        stepRipples(dt)

        val targetCamYaw = playerYaw + cameraYawOffset
        currentCameraYaw = Math3D.lerpAngle(currentCameraYaw, targetCamYaw, dt * 6.5f)

        val nearby = if (currentVeh == null) findNearestVehicle(7.5f)?.type else null
        val inWater = actionState == ActionState.SWIM ||
            (currentVeh?.type == VehicleType.SPEEDBOAT && WorldMap.isWaterAt(playerX, playerZ))

        hudSnapshot = PlayerHudSnapshot(
            x = playerX,
            y = playerY,
            z = playerZ,
            yaw = playerYaw,
            speedKmh = abs((playerSpeed * 3.2f).toInt()),
            actionState = actionState,
            activeVehicle = currentVeh?.type ?: VehicleType.NONE,
            nearbyVehicle = nearby,
            inWater = inWater,
            nitroFuel = nitroFuel,
            zoneName = detectZoneName(playerX, playerZ)
        )
    }

    private fun stepOnFootOrSwim(dt: Float) {
        val jx = input.joyX
        val jy = input.joyY
        val mag = hypot(jx, jy).coerceAtMost(1f)

        val waterAtPos = WorldMap.isWaterAt(playerX, playerZ)
        val groundY = WorldMap.groundHeight(playerX, playerZ)
        val inDeepWater = waterAtPos && playerY <= WorldMap.WATER_LEVEL + 0.35f

        if (inDeepWater) {
            val baseSwimSpeed = if (input.sprintHeld) 13.5f else 7.8f
            val targetSpeed = mag * baseSwimSpeed
            playerSpeed = Math3D.lerp(playerSpeed, targetSpeed, dt * 7f)

            if (mag > 0.08f) {
                val camRad = Math3D.degToRad(currentCameraYaw)
                val forwardX = sin(camRad)
                val forwardZ = -cos(camRad)
                val rightX = cos(camRad)
                val rightZ = sin(camRad)

                val moveDirX = rightX * jx + forwardX * (-jy)
                val moveDirZ = rightZ * jx + forwardZ * (-jy)
                val desiredYaw = Math.toDegrees(atan2(moveDirX.toDouble(), -moveDirZ.toDouble())).toFloat()
                playerYaw = Math3D.lerpAngle(playerYaw, desiredYaw, dt * 9f)

                val nextX = playerX + moveDirX * playerSpeed * dt
                val nextZ = playerZ + moveDirZ * playerSpeed * dt
                val (cx, cz) = WorldMap.resolveBuildingCollisions(nextX, nextZ, 0.7f)
                playerX = cx
                playerZ = cz
            }

            // Buoyant wave bobbing
            val waveBob = sin(worldTime * 3.2f + playerX * 0.1f) * 0.08f
            val targetSwimY = (WorldMap.WATER_LEVEL - 0.18f + waveBob).coerceAtLeast(groundY + 0.1f)
            playerY = Math3D.lerp(playerY, targetSwimY, dt * 8f)
            playerVy = 0f

            if (input.jumpQueued) {
                input.jumpQueued = false
                playerVy = 6.5f
                playerY += 0.25f
            }

            walkPhase += dt * (4f + playerSpeed * 0.7f)
            actionState = ActionState.SWIM
            rippleTimer -= dt
            if (rippleTimer <= 0f) {
                ripples.add(SplashRipple(playerX, playerZ, 0f))
                rippleTimer = if (mag > 0.1f) 0.28f else 0.75f
            }
        } else {
            val maxRun = if (input.sprintHeld) 16.5f else 9.2f
            val targetSpeed = mag * maxRun
            playerSpeed = Math3D.lerp(playerSpeed, targetSpeed, dt * 10f)

            if (mag > 0.08f) {
                val camRad = Math3D.degToRad(currentCameraYaw)
                val forwardX = sin(camRad)
                val forwardZ = -cos(camRad)
                val rightX = cos(camRad)
                val rightZ = sin(camRad)

                val moveDirX = rightX * jx + forwardX * (-jy)
                val moveDirZ = rightZ * jx + forwardZ * (-jy)
                val desiredYaw = Math.toDegrees(atan2(moveDirX.toDouble(), -moveDirZ.toDouble())).toFloat()
                playerYaw = Math3D.lerpAngle(playerYaw, desiredYaw, dt * 12f)

                val nextX = playerX + moveDirX * playerSpeed * dt
                val nextZ = playerZ + moveDirZ * playerSpeed * dt
                val (cx, cz) = WorldMap.resolveBuildingCollisions(nextX, nextZ, 0.65f)
                playerX = cx
                playerZ = cz
            }

            val newGround = WorldMap.groundHeight(playerX, playerZ)
            val onGround = playerY <= newGround + 0.08f && playerVy <= 0.1f

            if (input.jumpQueued) {
                input.jumpQueued = false
                if (onGround) {
                    playerVy = 10.5f
                }
            }

            playerVy -= 26f * dt
            playerY += playerVy * dt
            if (playerY <= newGround) {
                playerY = newGround
                playerVy = 0f
            }

            // Re-check if we stepped off into ocean
            if (WorldMap.isWaterAt(playerX, playerZ) && playerY < WorldMap.WATER_LEVEL + 0.15f) {
                actionState = ActionState.SWIM
                ripples.add(SplashRipple(playerX, playerZ, 0f))
            } else {
                walkPhase += dt * (playerSpeed * 1.15f)
                actionState = when {
                    playerSpeed > 11f -> ActionState.RUN
                    playerSpeed > 0.8f -> ActionState.WALK
                    else -> ActionState.IDLE
                }
            }
        }

        nitroFuel = (nitroFuel + dt * 0.15f).coerceAtMost(1f)
    }

    private fun stepDriving(veh: VehicleEntity, dt: Float) {
        val type = veh.type
        val nitroActive = input.nitroHeld && nitroFuel > 0.04f && input.gasHeld
        if (nitroActive) {
            nitroFuel = (nitroFuel - dt * 0.28f).coerceAtLeast(0f)
        } else {
            nitroFuel = (nitroFuel + dt * 0.12f).coerceAtMost(1f)
        }

        val maxSpd = type.maxSpeed * if (nitroActive) 1.38f else 1f
        val accelRate = type.accel * if (nitroActive) 1.55f else 1f

        when {
            input.gasHeld -> veh.speed = (veh.speed + accelRate * dt).coerceAtMost(maxSpd)
            input.brakeHeld -> {
                if (veh.speed > 1f) {
                    veh.speed = (veh.speed - accelRate * 1.8f * dt).coerceAtLeast(0f)
                } else {
                    veh.speed = (veh.speed - accelRate * 0.65f * dt).coerceAtLeast(-maxSpd * 0.35f)
                }
            }
            else -> {
                val drag = if (type.waterCapable) 1.4f else 2.2f
                veh.speed = Math3D.lerp(veh.speed, 0f, dt * drag)
                if (abs(veh.speed) < 0.25f) veh.speed = 0f
            }
        }

        val effectiveSteer = if (abs(input.steerInput) > 0.05f) input.steerInput else input.joyX
        val speedFactor = (abs(veh.speed) / 8f).coerceIn(0f, 1f)
        val reverseSign = if (veh.speed >= -0.1f) 1f else -1f
        veh.yaw = Math3D.normalizeAngle(veh.yaw + effectiveSteer * type.turnRate * speedFactor * reverseSign * dt)

        val targetLean = if (type == VehicleType.DESI_BIKE) -effectiveSteer * 26f * speedFactor else -effectiveSteer * 5f * speedFactor
        veh.leanDeg = Math3D.lerp(veh.leanDeg, targetLean, dt * 8f)

        val rad = Math3D.degToRad(veh.yaw)
        val dirX = sin(rad)
        val dirZ = -cos(rad)

        val nextX = veh.x + dirX * veh.speed * dt
        val nextZ = veh.z + dirZ * veh.speed * dt

        val (cx, cz) = WorldMap.resolveBuildingCollisions(nextX, nextZ, 2.0f)
        if (abs(cx - nextX) > 0.05f || abs(cz - nextZ) > 0.05f) {
            veh.speed *= 0.35f
        }
        veh.x = cx
        veh.z = cz

        val waterAtPos = WorldMap.isWaterAt(veh.x, veh.z)
        val terrainY = WorldMap.groundHeight(veh.x, veh.z)

        if (type.waterCapable) {
            // Speedboat stays on water, or beaches gently near shore
            val targetY = if (waterAtPos) {
                WorldMap.WATER_LEVEL + sin(worldTime * 3.5f + veh.x * 0.1f) * 0.10f
            } else {
                terrainY
            }
            if (!waterAtPos && terrainY > 0.4f) {
                veh.speed *= 0.7f
            }
            veh.y = Math3D.lerp(veh.y, targetY, dt * 10f)
            veh.vy = 0f
            if (waterAtPos && abs(veh.speed) > 4f) {
                rippleTimer -= dt
                if (rippleTimer <= 0f) {
                    ripples.add(SplashRipple(veh.x - dirX * 2.5f, veh.z - dirZ * 2.5f, 0f))
                    rippleTimer = 0.14f
                }
            }
        } else {
            // Land vehicle gravity & stunt ramp jumps
            veh.vy -= 26f * dt
            veh.y += veh.vy * dt
            if (veh.y <= terrainY) {
                // Ramp launch boost if moving quickly up slope
                val slopeBoost = if (terrainY > veh.y + 0.25f && veh.speed > 18f) veh.speed * 0.28f else 0f
                veh.y = terrainY
                veh.vy = slopeBoost
            }
            // If land car enters deep water -> auto-eject into swim mode!
            if (waterAtPos && terrainY < WorldMap.WATER_LEVEL - 0.9f) {
                veh.driverId = null
                veh.speed = 0f
                activeVehicleId = null
                playerX = veh.x
                playerY = WorldMap.WATER_LEVEL - 0.15f
                playerZ = veh.z
                actionState = ActionState.SWIM
                ripples.add(SplashRipple(playerX, playerZ, 0f))
                return
            }
        }

        veh.wheelSpin += veh.speed * dt * 28f

        playerX = veh.x
        playerY = veh.y
        playerZ = veh.z
        playerYaw = veh.yaw
        playerSpeed = veh.speed
        actionState = when (type) {
            VehicleType.SUPERCAR -> ActionState.DRIVE_CAR
            VehicleType.DESI_BIKE -> ActionState.DRIVE_BIKE
            VehicleType.SUV_JEEP -> ActionState.DRIVE_JEEP
            VehicleType.SPEEDBOAT -> ActionState.DRIVE_BOAT
            VehicleType.NONE -> ActionState.IDLE
        }
    }

    private fun stepParkedVehicles(dt: Float) {
        for (v in vehicles) {
            if (v.id == activeVehicleId) continue
            if (abs(v.speed) > 0.1f) {
                v.speed = Math3D.lerp(v.speed, 0f, dt * 3f)
            }
            if (v.type == VehicleType.SPEEDBOAT && WorldMap.isWaterAt(v.x, v.z)) {
                v.y = WorldMap.WATER_LEVEL + sin(worldTime * 2.5f + v.x * 0.2f) * 0.08f
            } else {
                val gy = WorldMap.groundHeight(v.x, v.z)
                v.y = Math3D.lerp(v.y, gy, dt * 8f)
            }
        }
    }

    private fun stepNpcs(dt: Float) {
        for (npc in npcs) {
            npc.phase += dt * npc.speed * 1.2f
            val angle = worldTime * 0.25f + npc.phase * 0.05f
            val targetX = npc.anchorX + cos(angle) * npc.patrolRadius * 0.5f
            val targetZ = npc.anchorZ + sin(angle) * npc.patrolRadius * 0.5f
            val dx = targetX - npc.x
            val dz = targetZ - npc.z
            val dist = hypot(dx, dz)
            if (dist > 0.5f) {
                val nx = npc.x + (dx / dist) * npc.speed * dt
                val nz = npc.z + (dz / dist) * npc.speed * dt
                val (cx, cz) = WorldMap.resolveBuildingCollisions(nx, nz, 0.6f)
                npc.x = cx
                npc.z = cz
                npc.yaw = Math.toDegrees(atan2(dx.toDouble(), -dz.toDouble())).toFloat()
            }
        }
    }

    private fun stepRemotePlayers(dt: Float) {
        for (rp in remotePlayers.values) {
            rp.x = Math3D.lerp(rp.x, rp.targetX, dt * 10f)
            rp.y = Math3D.lerp(rp.y, rp.targetY, dt * 10f)
            rp.z = Math3D.lerp(rp.z, rp.targetZ, dt * 10f)
            rp.yaw = Math3D.lerpAngle(rp.yaw, rp.targetYaw, dt * 10f)
            if (rp.speed > 0.5f) {
                rp.walkPhase += dt * (4f + rp.speed * 0.5f)
            }
        }
    }

    private fun stepRipples(dt: Float) {
        val it = ripples.iterator()
        while (it.hasNext()) {
            val r = it.next()
            r.age += dt
            if (r.age >= r.maxAge) it.remove()
        }
    }

    fun updateRemotePlayers(players: List<RoomPlayer>, localUid: String) {
        val seenIds = HashSet<String>()
        for (p in players) {
            val uid = p.userId.ifBlank { p.id }
            if (uid.isBlank() || uid == localUid) continue
            seenIds.add(uid)
            val existing = remotePlayers[uid]
            if (existing == null) {
                remotePlayers[uid] = RemotePlayerVisual(
                    userId = uid,
                    displayName = p.displayName.ifBlank { "Player" },
                    characterType = CharacterType.fromRaw(p.characterType),
                    outfitColor = OutfitColor.fromRaw(p.outfitColor),
                    x = p.x.toFloat(),
                    y = p.y.toFloat(),
                    z = p.z.toFloat(),
                    yaw = p.yaw.toFloat(),
                    targetX = p.x.toFloat(),
                    targetY = p.y.toFloat(),
                    targetZ = p.z.toFloat(),
                    targetYaw = p.yaw.toFloat(),
                    speed = p.speed.toFloat(),
                    actionState = ActionState.fromRaw(p.actionState),
                    vehicleType = VehicleType.fromRaw(p.vehicleType),
                    emoteText = p.emoteText?.takeIf { it.isNotBlank() }
                )
            } else {
                existing.targetX = p.x.toFloat()
                existing.targetY = p.y.toFloat()
                existing.targetZ = p.z.toFloat()
                existing.targetYaw = p.yaw.toFloat()
                existing.speed = p.speed.toFloat()
                existing.actionState = ActionState.fromRaw(p.actionState)
                existing.vehicleType = VehicleType.fromRaw(p.vehicleType)
                existing.emoteText = p.emoteText?.takeIf { it.isNotBlank() }
                // Create copy/update character visual if changed
                remotePlayers[uid] = existing.copy(
                    displayName = p.displayName.ifBlank { "Player" },
                    characterType = CharacterType.fromRaw(p.characterType),
                    outfitColor = OutfitColor.fromRaw(p.outfitColor)
                )
            }
        }
        remotePlayers.keys.retainAll(seenIds)
    }

    fun findNearestVehicle(maxRadius: Float): VehicleEntity? {
        var best: VehicleEntity? = null
        var bestDist = maxRadius
        for (v in vehicles) {
            val d = hypot(v.x - playerX, v.z - playerZ)
            if (d < bestDist) {
                bestDist = d
                best = v
            }
        }
        return best
    }

    fun toggleEnterExitVehicle() {
        val current = activeVehicle()
        if (current != null) {
            current.driverId = null
            activeVehicleId = null
            val sideRad = Math3D.degToRad(current.yaw + 90f)
            val exitX = current.x + sin(sideRad) * 2.8f
            val exitZ = current.z - cos(sideRad) * 2.8f
            val (cx, cz) = WorldMap.resolveBuildingCollisions(exitX, exitZ, 0.7f)
            playerX = cx
            playerZ = cz
            playerY = if (WorldMap.isWaterAt(cx, cz)) WorldMap.WATER_LEVEL - 0.18f else WorldMap.groundHeight(cx, cz)
            playerSpeed = 0f
            playerVy = 0f
        } else {
            val nearest = findNearestVehicle(7.5f) ?: return
            activeVehicleId = nearest.id
            nearest.driverId = playerId
            playerX = nearest.x
            playerY = nearest.y
            playerZ = nearest.z
            playerYaw = nearest.yaw
        }
    }

    fun spawnVehicleInFront(type: VehicleType) {
        if (type == VehicleType.NONE) return
        // Leave current vehicle first if driving
        activeVehicle()?.let {
            it.driverId = null
            activeVehicleId = null
        }

        val rad = Math3D.degToRad(playerYaw)
        val spawnDist = 6.5f
        var sx = playerX + sin(rad) * spawnDist
        var sz = playerZ - cos(rad) * spawnDist
        if (type == VehicleType.SPEEDBOAT && !WorldMap.isWaterAt(sx, sz)) {
            // Place boat on nearby coast ocean if spawned on land
            sx = 185f
            sz = playerZ.coerceIn(-250f, 250f)
        }
        val (cx, cz) = WorldMap.resolveBuildingCollisions(sx, sz, 2.2f)
        val sy = if (type == VehicleType.SPEEDBOAT && WorldMap.isWaterAt(cx, cz)) {
            WorldMap.WATER_LEVEL
        } else {
            WorldMap.groundHeight(cx, cz)
        }

        val id = "spawned_${type.name}_${System.currentTimeMillis()}"
        val spawned = VehicleEntity(
            id = id,
            type = type,
            x = cx,
            y = sy,
            z = cz,
            yaw = playerYaw
        )
        // Keep spawned list clean (max 18 vehicles)
        if (vehicles.size >= 18) {
            vehicles.removeAt(0)
        }
        vehicles.add(spawned)
        if (type == VehicleType.SPEEDBOAT && !WorldMap.isWaterAt(playerX, playerZ)) {
            // Auto-board speedboat so player starts cruising right away!
            activeVehicleId = spawned.id
            spawned.driverId = playerId
            playerX = cx
            playerY = sy
            playerZ = cz
        }
    }

    fun teleportToLandmark(landmark: LandmarkDef) {
        activeVehicle()?.let {
            it.driverId = null
            activeVehicleId = null
        }
        playerX = landmark.x
        playerZ = landmark.z
        playerY = if (WorldMap.isWaterAt(landmark.x, landmark.z)) {
            WorldMap.WATER_LEVEL - 0.15f
        } else {
            WorldMap.groundHeight(landmark.x, landmark.z)
        }
        playerVy = 0f
        playerSpeed = 0f
    }

    fun triggerEmote(text: String) {
        emoteText = text.take(60)
        emoteTimer = 5.5f
    }

    fun cycleCameraMode() {
        cameraZoomMode = (cameraZoomMode + 1) % 3
    }

    private fun detectZoneName(x: Float, z: Float): String = when {
        WorldMap.isWaterAt(x, z) -> "Arabian Sea"
        x > 114f -> "Juhu Golden Beach"
        x > 82f -> "Marine Drive Highway"
        x < -140f && z < -120f -> "Sheru Hilltop Villa"
        x < -140f && z > 100f -> "Stunt Airfield"
        z < -110f && x < -20f -> "Spice Bazaar"
        else -> "Downtown Chowk"
    }
}
