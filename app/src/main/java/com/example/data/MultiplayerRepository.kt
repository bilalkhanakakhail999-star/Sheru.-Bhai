package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class MultiplayerRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        require(uid == userId) { "Refusing cross-user profile listen." }
        val docRef = db.collection("users").document(userId)
        emitAll(
            docRef.snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error ->
                    logStreamError(error, OperationType.GET, docRef.path, uid)
                    throw error
                }
        )
    }

    suspend fun ensureUserProfile(defaultName: String): Result<UserProfile> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid"
        return try {
            val docRef = db.collection("users").document(uid)
            val existing = docRef.get().await()
            if (existing.exists()) {
                val parsed = existing.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                if (parsed != null) return Result.success(parsed)
            }
            val safeName = defaultName.trim().ifBlank { "Sheru" }.take(30)
            val payload = mapOf(
                "userId" to uid,
                "displayName" to safeName,
                "characterType" to CharacterType.BOY_SHERU.name,
                "outfitColor" to OutfitColor.AMBER.name,
                "coins" to 500L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(
                UserProfile(
                    id = uid,
                    userId = uid,
                    displayName = safeName,
                    characterType = CharacterType.BOY_SHERU.name,
                    outfitColor = OutfitColor.AMBER.name,
                    coins = 500L
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateUserProfile(
        displayName: String,
        characterType: CharacterType,
        outfitColor: OutfitColor
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid"
        return try {
            val cleanName = displayName.trim().ifBlank { "Sheru" }.take(30)
            db.collection("users").document(uid).update(
                mapOf(
                    "displayName" to cleanName,
                    "characterType" to characterType.name,
                    "outfitColor" to outfitColor.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observePublicRooms(): Flow<List<GameRoom>> = flow {
        val uid = requireUserId()
        val path = "rooms"
        emitAll(
            db.collection(path)
                .whereEqualTo("visibility", RoomVisibility.PUBLIC.name)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(GameRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt?.seconds ?: 0L }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    suspend fun createRoom(
        name: String,
        weather: CityWeather,
        visibility: RoomVisibility = RoomVisibility.PUBLIC
    ): Result<GameRoom> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val cleanName = name.trim().let {
            if (it.length < 3) "Bhai City Lobby" else it.take(40)
        }
        val docRef = db.collection("rooms").document()
        return try {
            val payload = mapOf(
                "hostId" to uid,
                "name" to cleanName,
                "visibility" to visibility.name,
                "weather" to weather.name,
                "playerCount" to 1L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(
                GameRoom(
                    id = docRef.id,
                    hostId = uid,
                    name = cleanName,
                    visibility = visibility.name,
                    weather = weather.name,
                    playerCount = 1L
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun updateRoomWeather(roomId: String, weather: CityWeather): Result<Unit> {
        val path = "rooms/$roomId"
        return try {
            requireUserId()
            require(roomId.isNotBlank())
            db.collection("rooms").document(roomId).update(
                mapOf(
                    "weather" to weather.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateRoomPlayerCount(roomId: String, count: Long): Result<Unit> {
        val path = "rooms/$roomId"
        return try {
            requireUserId()
            val clamped = count.coerceIn(1L, 20L)
            db.collection("rooms").document(roomId).update(
                mapOf(
                    "playerCount" to clamped,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeRoom(roomId: String): Flow<GameRoom?> = flow {
        val uid = requireUserId()
        val docRef = db.collection("rooms").document(roomId)
        emitAll(
            docRef.snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(GameRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error ->
                    logStreamError(error, OperationType.GET, docRef.path, uid)
                    throw error
                }
        )
    }

    fun observeRoomPlayers(roomId: String): Flow<List<RoomPlayer>> = flow {
        val uid = requireUserId()
        val path = "rooms/$roomId/players"
        emitAll(
            db.collection("rooms").document(roomId).collection("players")
                .whereEqualTo("roomVisibility", RoomVisibility.PUBLIC.name)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(RoomPlayer::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    suspend fun joinRoomAsPlayer(
        roomId: String,
        roomVisibility: RoomVisibility,
        profile: UserProfile,
        x: Double,
        y: Double,
        z: Double
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val docRef = db.collection("rooms").document(roomId).collection("players").document(uid)
        return try {
            val payload = mapOf(
                "userId" to uid,
                "roomVisibility" to roomVisibility.name,
                "displayName" to profile.displayName.take(30).ifBlank { "Sheru" },
                "characterType" to profile.characterType,
                "outfitColor" to profile.outfitColor,
                "x" to x.coerceIn(-550.0, 550.0),
                "y" to y.coerceIn(-40.0, 200.0),
                "z" to z.coerceIn(-550.0, 550.0),
                "yaw" to 0.0,
                "speed" to 0.0,
                "actionState" to ActionState.IDLE.name,
                "vehicleType" to VehicleType.NONE.name,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun syncPlayerState(
        roomId: String,
        roomVisibility: RoomVisibility,
        displayName: String,
        characterType: CharacterType,
        outfitColor: OutfitColor,
        x: Double,
        y: Double,
        z: Double,
        yaw: Double,
        speed: Double,
        actionState: ActionState,
        vehicleType: VehicleType,
        emoteText: String?
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val docRef = db.collection("rooms").document(roomId).collection("players").document(uid)
        return try {
            val payload = mutableMapOf<String, Any>(
                "roomVisibility" to roomVisibility.name,
                "displayName" to displayName.take(30).ifBlank { "Sheru" },
                "characterType" to characterType.name,
                "outfitColor" to outfitColor.name,
                "x" to x.coerceIn(-550.0, 550.0),
                "y" to y.coerceIn(-40.0, 200.0),
                "z" to z.coerceIn(-550.0, 550.0),
                "yaw" to yaw.coerceIn(-360.0, 360.0),
                "speed" to speed.coerceIn(-80.0, 160.0),
                "actionState" to actionState.name,
                "vehicleType" to vehicleType.name,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!emoteText.isNullOrBlank()) {
                payload["emoteText"] = emoteText.take(60)
            } else {
                payload["emoteText"] = ""
            }
            docRef.update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun leaveRoomPlayer(roomId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        val docRef = db.collection("rooms").document(roomId).collection("players").document(uid)
        return try {
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            Result.failure(e)
        }
    }

    fun observeRoomMessages(roomId: String): Flow<List<RoomMessage>> = flow {
        val uid = requireUserId()
        val path = "rooms/$roomId/messages"
        emitAll(
            db.collection("rooms").document(roomId).collection("messages")
                .whereEqualTo("roomVisibility", RoomVisibility.PUBLIC.name)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(RoomMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt?.seconds ?: Long.MAX_VALUE }
                        .takeLast(30)
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    suspend fun sendRoomMessage(
        roomId: String,
        roomVisibility: RoomVisibility,
        senderName: String,
        text: String
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val cleanText = text.trim().take(160)
        if (cleanText.isEmpty()) return Result.failure(IllegalArgumentException("Empty message"))
        val docRef = db.collection("rooms").document(roomId).collection("messages").document()
        return try {
            docRef.set(
                mapOf(
                    "senderId" to uid,
                    "senderName" to senderName.take(30).ifBlank { "Sheru" },
                    "roomVisibility" to roomVisibility.name,
                    "text" to cleanText,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    private fun logStreamError(error: Throwable, op: OperationType, path: String, uid: String) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) return
        val ex = firestoreError ?: (error as? Exception)
        if (ex != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(ex, op, path)
        }
    }
}
