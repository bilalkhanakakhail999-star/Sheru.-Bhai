package com.example.engine

import com.example.data.CharacterType
import com.example.data.OutfitColor
import com.example.data.VehicleType
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

data class BuildingDef(
    val id: String,
    val x: Float,
    val z: Float,
    val width: Float,
    val depth: Float,
    val height: Float,
    val r: Float,
    val g: Float,
    val b: Float,
    val hasLitWindows: Boolean = true,
    val roofAccentColor: Triple<Float, Float, Float>? = null
)

data class RoadDef(
    val x: Float,
    val z: Float,
    val width: Float,
    val length: Float,
    val isEastWest: Boolean
)

data class PalmTreeDef(
    val x: Float,
    val z: Float,
    val height: Float
)

data class StuntRampDef(
    val x: Float,
    val z: Float,
    val width: Float,
    val length: Float,
    val height: Float,
    val facingNorth: Boolean
)

data class LandmarkDef(
    val id: String,
    val name: String,
    val subtitle: String,
    val x: Float,
    val z: Float
)

data class VehicleEntity(
    val id: String,
    val type: VehicleType,
    var x: Float,
    var y: Float,
    var z: Float,
    var yaw: Float,
    var speed: Float = 0f,
    var vy: Float = 0f,
    var leanDeg: Float = 0f,
    var wheelSpin: Float = 0f,
    var driverId: String? = null
)

data class NpcPedestrian(
    val id: String,
    val characterType: CharacterType,
    val outfitColor: OutfitColor,
    var x: Float,
    var z: Float,
    var yaw: Float,
    val speed: Float,
    val anchorX: Float,
    val anchorZ: Float,
    val patrolRadius: Float,
    var phase: Float
)

object WorldMap {
    const val WORLD_HALF_SIZE = 440f
    const val WATER_LEVEL = -0.35f

    val landmarks: List<LandmarkDef> = listOf(
        LandmarkDef("downtown", "Downtown Chowk", "Skyscrapers & Neon Plaza", 0f, 0f),
        LandmarkDef("beach", "Juhu Golden Beach", "Ocean Swimming & Sunsets", 136f, -35f),
        LandmarkDef("pier", "Marine Boat Pier", "Speedboats & Deep Dive", 195f, 0f),
        LandmarkDef("mansion", "Sheru Bhai Villa", "Luxury Hilltop Mansion", -210f, -195f),
        LandmarkDef("helipad", "Stunt Airfield", "High-Speed Ramps & Drifting", -190f, 165f),
        LandmarkDef("bazaar", "Spice Bazaar", "Bustling City Market", -55f, -120f)
    )

    val roads: List<RoadDef> = listOf(
        // Coastal Marine Drive (North-South highway along the beach)
        RoadDef(x = 96f, z = 0f, width = 18f, length = 760f, isEastWest = false),
        // Central Avenue (North-South)
        RoadDef(x = 0f, z = 0f, width = 18f, length = 760f, isEastWest = false),
        // West Boulevard (North-South)
        RoadDef(x = -110f, z = 0f, width = 16f, length = 760f, isEastWest = false),
        // Hilltop Access Road
        RoadDef(x = -210f, z = -10f, width = 14f, length = 560f, isEastWest = false),
        // Main East-West Expressway (connects to Pier!)
        RoadDef(x = -50f, z = 0f, width = 18f, length = 330f, isEastWest = true),
        // North Ring Road
        RoadDef(x = -60f, z = -130f, width = 16f, length = 340f, isEastWest = true),
        // South Stunt Expressway
        RoadDef(x = -60f, z = 140f, width = 16f, length = 340f, isEastWest = true),
        // Outer North Expressway
        RoadDef(x = -60f, z = -260f, width = 14f, length = 340f, isEastWest = true),
        // Outer South Expressway
        RoadDef(x = -60f, z = 270f, width = 14f, length = 340f, isEastWest = true)
    )

    val ramps: List<StuntRampDef> = listOf(
        StuntRampDef(x = -175f, z = 175f, width = 12f, length = 22f, height = 5.5f, facingNorth = true),
        StuntRampDef(x = -145f, z = 175f, width = 12f, length = 22f, height = 6.5f, facingNorth = false),
        StuntRampDef(x = 128f, z = -80f, width = 10f, length = 18f, height = 4.5f, facingNorth = true),
        StuntRampDef(x = 18f, z = 75f, width = 10f, length = 16f, height = 4.0f, facingNorth = true)
    )

    val buildings: List<BuildingDef> = listOf(
        // Downtown Skyscrapers
        BuildingDef("tower_1", -34f, -38f, 22f, 22f, 56f, 0.16f, 0.22f, 0.32f, true, Triple(1f, 0.56f, 0f)),
        BuildingDef("tower_2", 42f, -40f, 24f, 20f, 64f, 0.14f, 0.25f, 0.36f, true, Triple(0f, 0.9f, 1f)),
        BuildingDef("tower_3", -38f, 44f, 22f, 24f, 48f, 0.20f, 0.24f, 0.30f, true, Triple(1f, 0.8f, 0.2f)),
        BuildingDef("tower_4", 44f, 46f, 24f, 22f, 52f, 0.18f, 0.21f, 0.28f, true, Triple(0.95f, 0.25f, 0.3f)),
        BuildingDef("tower_5", 46f, -92f, 20f, 18f, 40f, 0.25f, 0.28f, 0.35f),
        BuildingDef("tower_6", -46f, -88f, 24f, 18f, 34f, 0.28f, 0.26f, 0.24f),
        BuildingDef("tower_7", 48f, 96f, 22f, 20f, 44f, 0.17f, 0.26f, 0.34f),
        BuildingDef("tower_8", -52f, 98f, 24f, 20f, 38f, 0.24f, 0.22f, 0.32f),

        // Marine Drive Hotels & Apartments
        BuildingDef("marine_1", 66f, -180f, 18f, 26f, 42f, 0.85f, 0.78f, 0.68f, true, Triple(1f, 0.6f, 0.1f)),
        BuildingDef("marine_2", 66f, -65f, 18f, 24f, 36f, 0.82f, 0.72f, 0.64f),
        BuildingDef("marine_3", 66f, 65f, 18f, 24f, 38f, 0.76f, 0.80f, 0.84f),
        BuildingDef("marine_4", 66f, 195f, 20f, 28f, 46f, 0.20f, 0.30f, 0.42f, true, Triple(0f, 0.9f, 1f)),
        BuildingDef("marine_5", 66f, -295f, 20f, 24f, 32f, 0.86f, 0.68f, 0.56f),

        // Spice Bazaar & Mid-City District
        BuildingDef("bazaar_1", -72f, -165f, 20f, 18f, 14f, 0.82f, 0.44f, 0.28f),
        BuildingDef("bazaar_2", -36f, -168f, 18f, 16f, 12f, 0.88f, 0.64f, 0.30f),
        BuildingDef("bazaar_3", -72f, -205f, 22f, 18f, 18f, 0.72f, 0.35f, 0.32f),
        BuildingDef("bazaar_4", -148f, -45f, 22f, 24f, 28f, 0.34f, 0.36f, 0.42f),
        BuildingDef("bazaar_5", -152f, 42f, 24f, 22f, 32f, 0.26f, 0.32f, 0.38f),
        BuildingDef("bazaar_6", -150f, -92f, 20f, 18f, 22f, 0.78f, 0.66f, 0.54f),

        // North & South City Blocks
        BuildingDef("north_1", -34f, -212f, 22f, 22f, 48f, 0.20f, 0.26f, 0.36f),
        BuildingDef("north_2", 38f, -215f, 24f, 22f, 52f, 0.18f, 0.28f, 0.34f),
        BuildingDef("north_3", -42f, -310f, 24f, 22f, 36f, 0.28f, 0.30f, 0.36f),
        BuildingDef("north_4", 36f, -312f, 22f, 24f, 44f, 0.22f, 0.24f, 0.34f),
        BuildingDef("south_1", -40f, 205f, 24f, 22f, 42f, 0.22f, 0.25f, 0.34f),
        BuildingDef("south_2", 36f, 205f, 22f, 22f, 38f, 0.26f, 0.28f, 0.36f),
        BuildingDef("south_3", -42f, 315f, 24f, 20f, 30f, 0.30f, 0.32f, 0.38f),
        BuildingDef("south_4", 36f, 318f, 22f, 20f, 34f, 0.24f, 0.30f, 0.36f),

        // Sheru Bhai Hilltop Mansion (Northwest plateau)
        BuildingDef("mansion_main", -245f, -205f, 36f, 26f, 18f, 0.94f, 0.90f, 0.84f, true, Triple(1f, 0.78f, 0.15f)),
        BuildingDef("mansion_wing", -245f, -172f, 18f, 18f, 14f, 0.90f, 0.86f, 0.78f),

        // Helipad Control Tower
        BuildingDef("heli_tower", -250f, 165f, 16f, 16f, 32f, 0.24f, 0.30f, 0.36f, true, Triple(0f, 0.9f, 1f)),

        // Coastal Lighthouse
        BuildingDef("lighthouse", 142f, -235f, 10f, 10f, 38f, 0.96f, 0.92f, 0.88f, false, Triple(1f, 0.35f, 0.1f)),

        // Beach Shack / Surf Club
        BuildingDef("beach_club", 122f, 75f, 14f, 18f, 7f, 0.82f, 0.58f, 0.34f, false)
    )

    val palmTrees: List<PalmTreeDef> = buildList {
        // Line Marine Drive & Beachfront with lush palm trees
        for (z in -340..340 step 28) {
            if (abs(z) > 16) {
                add(PalmTreeDef(111f, z.toFloat(), 9.5f + ((abs(z) * 7) % 4)))
            }
            if (abs(z) > 20 && abs(z - 75) > 16) {
                add(PalmTreeDef(124f, (z + 12).toFloat(), 8.5f + ((abs(z) * 3) % 4)))
            }
        }
        // Central park & mansion palms
        val extra = listOf(
            -18f to -16f, 18f to -16f, -18f to 16f, 18f to 16f,
            -188f to -180f, -188f to -220f, -225f to -150f, -265f to -150f,
            -85f to 45f, -85f to -45f, 12f to -165f, 12f to 165f
        )
        for ((px, pz) in extra) {
            add(PalmTreeDef(px, pz, 9.5f))
        }
    }

    fun groundHeight(x: Float, z: Float): Float {
        // Pier / Coastal Bridge along z in [-6..6], x in [110..235]
        if (z in -6.5f..6.5f && x in 108f..235f) {
            return if (x < 118f) {
                Math3D.lerp(0.15f, 1.4f, (x - 108f) / 10f)
            } else {
                1.4f
            }
        }

        // Stunt Ramps
        for (ramp in ramps) {
            val halfW = ramp.width * 0.5f
            val halfL = ramp.length * 0.5f
            if (x in (ramp.x - halfW)..(ramp.x + halfW) &&
                z in (ramp.z - halfL)..(ramp.z + halfL)
            ) {
                val t = if (ramp.facingNorth) {
                    (ramp.z + halfL - z) / ramp.length
                } else {
                    (z - (ramp.z - halfL)) / ramp.length
                }
                val base = baseTerrainHeight(x, z)
                return base + t.coerceIn(0f, 1f) * ramp.height
            }
        }

        return baseTerrainHeight(x, z)
    }

    fun baseTerrainHeight(x: Float, z: Float): Float {
        // Northwest Hilltop Villa plateau
        var hill = 0f
        if (x < -130f && z < -110f) {
            val dx = ((-130f - x) / 90f).coerceIn(0f, 1f)
            val dz = ((-110f - z) / 90f).coerceIn(0f, 1f)
            val blend = dx * dz
            hill = blend * blend * 10.5f
        }

        // Coastline on the East (x > 114f)
        if (x > 114f) {
            val shoreT = ((x - 114f) / 56f).coerceIn(0f, 1f)
            val beachFloor = Math3D.lerp(0.15f, -4.4f, shoreT)
            val dune = sin(z * 0.04f) * 0.15f * (1f - shoreT)
            return beachFloor + dune
        }

        // Gentle coastal promenade lip
        if (x in 86f..114f) {
            return 0.15f
        }

        return hill
    }

    fun isWaterAt(x: Float, z: Float): Boolean {
        // Not water when standing on the pier above water!
        if (z in -6.5f..6.5f && x in 108f..235f) return false
        return baseTerrainHeight(x, z) < WATER_LEVEL - 0.18f
    }

    fun createInitialVehicles(): MutableList<VehicleEntity> = mutableListOf(
        VehicleEntity("car_downtown", VehicleType.SUPERCAR, 10f, 0f, 14f, 0f),
        VehicleEntity("bike_downtown", VehicleType.DESI_BIKE, -12f, 0f, 12f, 90f),
        VehicleEntity("jeep_marine", VehicleType.SUV_JEEP, 88f, 0.15f, -22f, 180f),
        VehicleEntity("car_mansion", VehicleType.SUPERCAR, -210f, groundHeight(-210f, -155f), -155f, 0f),
        VehicleEntity("bike_bazaar", VehicleType.DESI_BIKE, -50f, 0f, -128f, -90f),
        VehicleEntity("jeep_helipad", VehicleType.SUV_JEEP, -190f, 0f, 138f, 180f),
        VehicleEntity("boat_pier_1", VehicleType.SPEEDBOAT, 225f, WATER_LEVEL, 14f, 90f),
        VehicleEntity("boat_pier_2", VehicleType.SPEEDBOAT, 195f, WATER_LEVEL, -18f, 45f)
    )

    fun createInitialNpcs(): List<NpcPedestrian> = listOf(
        NpcPedestrian("npc_1", CharacterType.GIRL_PRIYA, OutfitColor.CYAN, 22f, -14f, 0f, 2.4f, 22f, -14f, 28f, 0.1f),
        NpcPedestrian("npc_2", CharacterType.BOY_ARJUN, OutfitColor.AMBER, -22f, 18f, 90f, 2.5f, -22f, 18f, 30f, 1.2f),
        NpcPedestrian("npc_3", CharacterType.GIRL_ZOYA, OutfitColor.CRIMSON, 106f, -45f, 180f, 2.3f, 106f, -45f, 35f, 2.4f),
        NpcPedestrian("npc_4", CharacterType.BOY_SHERU, OutfitColor.GOLD, 106f, 45f, 0f, 2.4f, 106f, 45f, 35f, 0.7f),
        NpcPedestrian("npc_5", CharacterType.GIRL_PRIYA, OutfitColor.EMERALD, 128f, -15f, 45f, 2.1f, 128f, -15f, 22f, 3.0f),
        NpcPedestrian("npc_6", CharacterType.BOY_ARJUN, OutfitColor.CYAN, -55f, -125f, 270f, 2.5f, -55f, -125f, 28f, 1.8f),
        NpcPedestrian("npc_7", CharacterType.GIRL_ZOYA, OutfitColor.AMBER, 12f, 125f, 120f, 2.2f, 12f, 125f, 25f, 0.9f),
        NpcPedestrian("npc_8", CharacterType.BOY_SHERU, OutfitColor.CRIMSON, -110f, 15f, 30f, 2.4f, -110f, 15f, 30f, 2.1f),
        NpcPedestrian("npc_9", CharacterType.GIRL_PRIYA, OutfitColor.GOLD, 122f, 55f, 160f, 2.2f, 122f, 55f, 20f, 1.5f),
        NpcPedestrian("npc_10", CharacterType.BOY_ARJUN, OutfitColor.EMERALD, 86f, -120f, 0f, 2.6f, 86f, -120f, 30f, 2.8f)
    )

    fun resolveBuildingCollisions(x: Float, z: Float, radius: Float): Pair<Float, Float> {
        var rx = x.coerceIn(-WORLD_HALF_SIZE + 4f, WORLD_HALF_SIZE - 4f)
        var rz = z.coerceIn(-WORLD_HALF_SIZE + 4f, WORLD_HALF_SIZE - 4f)

        for (b in buildings) {
            val minX = b.x - b.width * 0.5f - radius
            val maxX = b.x + b.width * 0.5f + radius
            val minZ = b.z - b.depth * 0.5f - radius
            val maxZ = b.z + b.depth * 0.5f + radius
            if (rx > minX && rx < maxX && rz > minZ && rz < maxZ) {
                val dLeft = abs(rx - minX)
                val dRight = abs(maxX - rx)
                val dTop = abs(rz - minZ)
                val dBottom = abs(maxZ - rz)
                val minD = min(min(dLeft, dRight), min(dTop, dBottom))
                when (minD) {
                    dLeft -> rx = minX
                    dRight -> rx = maxX
                    dTop -> rz = minZ
                    else -> rz = maxZ
                }
            }
        }
        return rx to rz
    }
}
