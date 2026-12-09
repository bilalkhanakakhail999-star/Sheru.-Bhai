package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.CityWeather
import com.example.data.GameRoom
import com.example.data.MultiplayerRepository
import com.example.data.RoomVisibility
import com.example.data.UserProfile
import com.example.data.attemptAutoSignIn
import com.example.data.signOut
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.GameScreen
import com.example.ui.screens.LobbyScreen
import com.example.ui.theme.BhaiCityTheme
import com.example.viewmodel.GameViewModel
import com.example.viewmodel.LobbyViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            BhaiCityTheme {
                AppContent()
            }
        }
    }
}

@Composable
fun AppContent() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose {
            Firebase.auth.removeAuthStateListener(listener)
        }
    }

    LaunchedEffect(Unit) {
        if (currentUser == null) {
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = { currentUser = Firebase.auth.currentUser },
                onUnauthenticated = { /* stay on AuthScreen */ },
                scope = scope
            )
        }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        val uid = user.uid
        val defaultName = user.displayName?.split(" ")?.firstOrNull()?.take(20) ?: "Sheru"

        key(uid) {
            var activeSession by remember { mutableStateOf<Pair<GameRoom, UserProfile>?>(null) }

            val session = activeSession
            if (session == null) {
                val lobbyViewModel: LobbyViewModel = viewModel(
                    key = uid,
                    factory = viewModelFactory {
                        initializer {
                            val app = checkNotNull(this[APPLICATION_KEY])
                            val dbId = app.getString(R.string.firestore_database_id)
                            val db = FirebaseFirestore.getInstance(dbId)
                            LobbyViewModel(MultiplayerRepository(db), uid, defaultName)
                        }
                    }
                )
                LobbyScreen(
                    viewModel = lobbyViewModel,
                    onEnterRoom = { room, profile -> activeSession = room to profile },
                    onSignOutClick = {
                        signOut(credentialManager, scope) {
                            activeSession = null
                        }
                    }
                )
            } else {
                val (room, profile) = session
                val gameViewModel: GameViewModel = viewModel(
                    key = "${uid}_${room.id}",
                    factory = viewModelFactory {
                        initializer {
                            val app = checkNotNull(this[APPLICATION_KEY])
                            val dbId = app.getString(R.string.firestore_database_id)
                            val db = FirebaseFirestore.getInstance(dbId)
                            GameViewModel(
                                repository = MultiplayerRepository(db),
                                currentUserId = uid,
                                roomId = room.id,
                                roomVisibility = RoomVisibility.fromRaw(room.visibility),
                                initialProfile = profile,
                                initialWeather = CityWeather.fromRaw(room.weather)
                            )
                        }
                    }
                )
                GameScreen(
                    viewModel = gameViewModel,
                    roomName = room.name,
                    onExitToLobby = { activeSession = null }
                )
            }
        }
    }
}
