package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ActionState
import com.example.data.CharacterType
import com.example.data.CityWeather
import com.example.data.GameRoom
import com.example.data.MultiplayerRepository
import com.example.data.OutfitColor
import com.example.data.RoomMessage
import com.example.data.RoomPlayer
import com.example.data.RoomVisibility
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.data.VehicleType
import com.example.engine.LandmarkDef
import com.example.engine.WorldPhysics
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs

class GameViewModel(
    private val repository: MultiplayerRepository,
    private val currentUserId: String,
    private val roomId: String,
    private val roomVisibility: RoomVisibility,
    initialProfile: UserProfile,
    initialWeather: CityWeather
) : ViewModel() {

    val physics = WorldPhysics().apply {
        playerId = currentUserId
        playerName = initialProfile.displayName.ifBlank { "Sheru" }
        characterType = CharacterType.fromRaw(initialProfile.characterType)
        outfitColor = OutfitColor.fromRaw(initialProfile.outfitColor)
        weather = initialWeather
    }

    val roomState: StateFlow<UiState<GameRoom?>> = repository.observeRoom(roomId)
        .map<GameRoom?, UiState<GameRoom?>> { room ->
            if (room != null) {
                physics.weather = CityWeather.fromRaw(room.weather)
            }
            UiState.Success(room)
        }
        .catch { error ->
            handleStreamError(error, "room")?.let { emit(UiState.Error(it)) }
                ?: throw error
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val playersState: StateFlow<UiState<List<RoomPlayer>>> = repository.observeRoomPlayers(roomId)
        .map<List<RoomPlayer>, UiState<List<RoomPlayer>>> { list ->
            physics.updateRemotePlayers(list, currentUserId)
            UiState.Success(list)
        }
        .catch { error ->
            handleStreamError(error, "players")?.let { emit(UiState.Error(it)) }
                ?: throw error
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val messagesState: StateFlow<UiState<List<RoomMessage>>> = repository.observeRoomMessages(roomId)
        .map<List<RoomMessage>, UiState<List<RoomMessage>>> { UiState.Success(it) }
        .catch { error ->
            handleStreamError(error, "messages")?.let { emit(UiState.Error(it)) }
                ?: throw error
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _selectedCharacter = MutableStateFlow(physics.characterType)
    val selectedCharacter: StateFlow<CharacterType> = _selectedCharacter.asStateFlow()

    private val _selectedOutfit = MutableStateFlow(physics.outfitColor)
    val selectedOutfit: StateFlow<OutfitColor> = _selectedOutfit.asStateFlow()

    private val _hudHiddenForPhoto = MutableStateFlow(false)
    val hudHiddenForPhoto: StateFlow<Boolean> = _hudHiddenForPhoto.asStateFlow()

    private var hasLeft = false

    init {
        viewModelScope.launch {
            repository.joinRoomAsPlayer(
                roomId = roomId,
                roomVisibility = roomVisibility,
                profile = initialProfile,
                x = physics.playerX.toDouble(),
                y = physics.playerY.toDouble(),
                z = physics.playerZ.toDouble()
            )
            startSyncLoop()
        }
    }

    private fun startSyncLoop() {
        viewModelScope.launch {
            var lastX = physics.playerX
            var lastY = physics.playerY
            var lastZ = physics.playerZ
            var lastYaw = physics.playerYaw
            var lastAction = physics.actionState
            var lastVeh = VehicleType.NONE
            var lastEmote: String? = null
            var ticksSinceSync = 0

            while (isActive && !hasLeft) {
                delay(160L)
                ticksSinceSync++
                val curVeh = physics.activeVehicle()?.type ?: VehicleType.NONE
                val moved = abs(physics.playerX - lastX) > 0.15f ||
                    abs(physics.playerY - lastY) > 0.15f ||
                    abs(physics.playerZ - lastZ) > 0.15f ||
                    abs(physics.playerYaw - lastYaw) > 3f ||
                    physics.actionState != lastAction ||
                    curVeh != lastVeh ||
                    physics.emoteText != lastEmote

                if (moved || ticksSinceSync >= 8) {
                    ticksSinceSync = 0
                    lastX = physics.playerX
                    lastY = physics.playerY
                    lastZ = physics.playerZ
                    lastYaw = physics.playerYaw
                    lastAction = physics.actionState
                    lastVeh = curVeh
                    lastEmote = physics.emoteText

                    repository.syncPlayerState(
                        roomId = roomId,
                        roomVisibility = roomVisibility,
                        displayName = physics.playerName,
                        characterType = physics.characterType,
                        outfitColor = physics.outfitColor,
                        x = physics.playerX.toDouble(),
                        y = physics.playerY.toDouble(),
                        z = physics.playerZ.toDouble(),
                        yaw = physics.playerYaw.toDouble(),
                        speed = physics.playerSpeed.toDouble(),
                        actionState = physics.actionState,
                        vehicleType = curVeh,
                        emoteText = physics.emoteText
                    )
                }
            }
        }
    }

    fun spawnVehicle(type: VehicleType) {
        physics.spawnVehicleInFront(type)
        showToast("${type.displayName} spawned!")
    }

    fun switchCharacter(characterType: CharacterType, outfitColor: OutfitColor) {
        physics.characterType = characterType
        physics.outfitColor = outfitColor
        _selectedCharacter.value = characterType
        _selectedOutfit.value = outfitColor
        viewModelScope.launch {
            repository.updateUserProfile(physics.playerName, characterType, outfitColor)
        }
        showToast("Switched to ${characterType.displayName}!")
    }

    fun changeWeather(weather: CityWeather) {
        physics.weather = weather
        viewModelScope.launch {
            repository.updateRoomWeather(roomId, weather)
        }
        showToast("Weather: ${weather.label}")
    }

    fun sendChatMessage(text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        physics.triggerEmote(clean)
        viewModelScope.launch {
            repository.sendRoomMessage(roomId, roomVisibility, physics.playerName, clean)
                .onFailure { showToast("Message failed to send") }
        }
    }

    fun sendQuickEmote(emote: String) {
        physics.triggerEmote(emote)
        viewModelScope.launch {
            repository.sendRoomMessage(roomId, roomVisibility, physics.playerName, emote)
        }
    }

    fun teleportTo(landmark: LandmarkDef) {
        physics.teleportToLandmark(landmark)
        showToast("Arrived at ${landmark.name}")
    }

    fun togglePhotoMode() {
        _hudHiddenForPhoto.value = !_hudHiddenForPhoto.value
    }

    fun showToast(msg: String) {
        viewModelScope.launch {
            _statusBanner.value = msg
            delay(2600L)
            if (_statusBanner.value == msg) _statusBanner.value = null
        }
    }

    fun leaveRoom(onDone: () -> Unit) {
        if (hasLeft) {
            onDone()
            return
        }
        hasLeft = true
        viewModelScope.launch {
            repository.leaveRoomPlayer(roomId)
            onDone()
        }
    }

    override fun onCleared() {
        super.onCleared()
        if (!hasLeft) {
            hasLeft = true
            CoroutineScope(Dispatchers.IO + NonCancellable).launch {
                repository.leaveRoomPlayer(roomId)
            }
        }
    }

    private fun handleStreamError(error: Throwable, tag: String): String? {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) return null
        val rootError = firestoreError ?: error
        Log.w(TAG, "Stream error ($tag)", rootError)
        return rootError.message ?: "Connection interrupted"
    }

    private companion object {
        const val TAG = "GameVM"
    }
}
