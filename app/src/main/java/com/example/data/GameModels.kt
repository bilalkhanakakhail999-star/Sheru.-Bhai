package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class CharacterType(
    val displayName: String,
    val isFemale: Boolean,
    val tagline: String,
    val skinR: Float,
    val skinG: Float,
    val skinB: Float,
    val hairR: Float,
    val hairG: Float,
    val hairB: Float
) {
    BOY_SHERU("Sheru", false, "Street King", 0.78f, 0.56f, 0.42f, 0.08f, 0.08f, 0.10f),
    BOY_ARJUN("Arjun", false, "City Racer", 0.84f, 0.63f, 0.48f, 0.14f, 0.10f, 0.08f),
    GIRL_PRIYA("Priya", true, "Coast Rider", 0.86f, 0.66f, 0.52f, 0.10f, 0.07f, 0.06f),
    GIRL_ZOYA("Zoya", true, "Drift Queen", 0.76f, 0.55f, 0.41f, 0.22f, 0.09f, 0.07f);

    companion object {
        fun fromRaw(raw: String?): CharacterType =
            entries.firstOrNull { it.name == raw } ?: BOY_SHERU
    }
}

enum class OutfitColor(
    val label: String,
    val r: Float,
    val g: Float,
    val b: Float,
    val hexColor: Long
) {
    AMBER("Sunset Amber", 1.0f, 0.56f, 0.0f, 0xFFFF8F00),
    CYAN("Electric Cyan", 0.0f, 0.85f, 1.0f, 0xFF00E5FF),
    CRIMSON("Mumbai Red", 0.92f, 0.22f, 0.25f, 0xFFEB3840),
    EMERALD("Goa Emerald", 0.06f, 0.78f, 0.52f, 0xFF10C785),
    GOLD("Royal Gold", 1.0f, 0.80f, 0.16f, 0xFFFFCC29);

    companion object {
        fun fromRaw(raw: String?): OutfitColor =
            entries.firstOrNull { it.name == raw } ?: AMBER
    }
}

enum class RoomVisibility {
    PUBLIC, PRIVATE;

    companion object {
        fun fromRaw(raw: String?): RoomVisibility =
            entries.firstOrNull { it.name == raw } ?: PUBLIC
    }
}

enum class CityWeather(val label: String) {
    SUNSET("Golden Sunset"),
    DAY("Sunny Coast"),
    NIGHT("Neon Night"),
    RAIN("Monsoon Rain");

    companion object {
        fun fromRaw(raw: String?): CityWeather =
            entries.firstOrNull { it.name == raw } ?: SUNSET
    }
}

enum class ActionState {
    IDLE, WALK, RUN, SWIM, DRIVE_CAR, DRIVE_BIKE, DRIVE_JEEP, DRIVE_BOAT;

    companion object {
        fun fromRaw(raw: String?): ActionState =
            entries.firstOrNull { it.name == raw } ?: IDLE
    }
}

enum class VehicleType(
    val displayName: String,
    val dialCode: String,
    val maxSpeed: Float,
    val accel: Float,
    val turnRate: Float,
    val waterCapable: Boolean,
    val r: Float,
    val g: Float,
    val b: Float
) {
    NONE("On Foot", "", 0f, 0f, 0f, false, 1f, 1f, 1f),
    SUPERCAR("Sheru GT Supercar", "101", 62f, 36f, 115f, false, 0.95f, 0.28f, 0.08f),
    DESI_BIKE("Desi Bullet Bike", "202", 52f, 42f, 145f, false, 0.14f, 0.78f, 0.96f),
    SUV_JEEP("Thar 4x4 Jeep", "303", 46f, 28f, 105f, false, 0.16f, 0.18f, 0.22f),
    SPEEDBOAT("Marine Speedboat", "404", 50f, 30f, 95f, true, 0.96f, 0.96f, 0.98f);

    companion object {
        fun fromRaw(raw: String?): VehicleType =
            entries.firstOrNull { it.name == raw } ?: NONE

        fun fromDialCode(code: String): VehicleType? =
            entries.firstOrNull { it.dialCode == code.trim() }
    }
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Sheru",
    val characterType: String = CharacterType.BOY_SHERU.name,
    val outfitColor: String = OutfitColor.AMBER.name,
    val coins: Long = 500L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class GameRoom(
    @DocumentId val id: String = "",
    val hostId: String = "",
    val name: String = "Bhai City Central",
    val visibility: String = RoomVisibility.PUBLIC.name,
    val weather: String = CityWeather.SUNSET.name,
    val playerCount: Long = 1L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class RoomPlayer(
    @DocumentId val id: String = "",
    val userId: String = "",
    val roomVisibility: String = RoomVisibility.PUBLIC.name,
    val displayName: String = "Player",
    val characterType: String = CharacterType.BOY_SHERU.name,
    val outfitColor: String = OutfitColor.AMBER.name,
    val x: Double = 0.0,
    val y: Double = 0.0,
    val z: Double = 0.0,
    val yaw: Double = 0.0,
    val speed: Double = 0.0,
    val actionState: String = ActionState.IDLE.name,
    val vehicleType: String = VehicleType.NONE.name,
    val emoteText: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class RoomMessage(
    @DocumentId val id: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val roomVisibility: String = RoomVisibility.PUBLIC.name,
    val text: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)
