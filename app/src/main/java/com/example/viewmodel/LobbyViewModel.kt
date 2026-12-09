package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.CharacterType
import com.example.data.CityWeather
import com.example.data.GameRoom
import com.example.data.MultiplayerRepository
import com.example.data.OutfitColor
import com.example.data.RoomVisibility
import com.example.data.UiState
import com.example.data.UserProfile
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class LobbyViewModel(
    private val repository: MultiplayerRepository,
    private val currentUserId: String,
    private val defaultDisplayName: String
) : ViewModel() {

    val profileState: StateFlow<UiState<UserProfile>> = repository.observeUserProfile(currentUserId)
        .map<UserProfile?, UiState<UserProfile>> { profile ->
            if (profile != null) {
                UiState.Success(profile)
            } else {
                UiState.Success(
                    UserProfile(
                        id = currentUserId,
                        userId = currentUserId,
                        displayName = defaultDisplayName.ifBlank { "Sheru" }
                    )
                )
            }
        }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing profile", rootError)
            emit(UiState.Error(rootError.message ?: "Failed to load profile"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    val roomsState: StateFlow<UiState<List<GameRoom>>> = repository.observePublicRooms()
        .map<List<GameRoom>, UiState<List<GameRoom>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing rooms", rootError)
            emit(UiState.Error(rootError.message ?: "Failed to load multiplayer rooms"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    private val _actionError = MutableStateFlow<String?>(null)
    val actionError: StateFlow<String?> = _actionError.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    init {
        viewModelScope.launch {
            repository.ensureUserProfile(defaultDisplayName)
                .onFailure { e -> _actionError.value = e.localizedMessage }
        }
    }

    fun clearError() {
        _actionError.value = null
    }

    fun updateCharacterAndStyle(
        displayName: String,
        characterType: CharacterType,
        outfitColor: OutfitColor
    ) {
        viewModelScope.launch {
            repository.updateUserProfile(displayName, characterType, outfitColor)
                .onFailure { e -> _actionError.value = e.localizedMessage }
        }
    }

    fun createAndEnterRoom(
        roomName: String,
        weather: CityWeather,
        onRoomReady: (GameRoom) -> Unit
    ) {
        if (_isBusy.value) return
        _isBusy.value = true
        viewModelScope.launch {
            val result = repository.createRoom(roomName, weather, RoomVisibility.PUBLIC)
            _isBusy.value = false
            result.onSuccess { room -> onRoomReady(room) }
                .onFailure { e -> _actionError.value = e.localizedMessage ?: "Could not create room" }
        }
    }

    fun quickPlayOrJoin(
        rooms: List<GameRoom>,
        onRoomReady: (GameRoom) -> Unit
    ) {
        val existing = rooms.firstOrNull { it.playerCount < 20L }
        if (existing != null) {
            onRoomReady(existing)
        } else {
            createAndEnterRoom("Bhai City Public #1", CityWeather.SUNSET, onRoomReady)
        }
    }

    private companion object {
        const val TAG = "LobbyVM"
    }
}
