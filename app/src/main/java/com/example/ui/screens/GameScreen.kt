package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Pool
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.CityWeather
import com.example.data.GameRoom
import com.example.data.RoomMessage
import com.example.data.RoomPlayer
import com.example.data.UiState
import com.example.data.VehicleType
import com.example.engine.GameGLSurfaceView
import com.example.engine.PlayerHudSnapshot
import com.example.engine.ProjectedTag
import com.example.ui.components.HoldActionButton
import com.example.ui.components.InGamePhoneOverlay
import com.example.ui.components.MinimapRadar
import com.example.ui.components.ProjectedTagsOverlay
import com.example.ui.components.VirtualJoystick
import com.example.viewmodel.GameViewModel
import kotlinx.coroutines.delay

@Composable
fun GameScreen(
    viewModel: GameViewModel,
    roomName: String,
    onExitToLobby: () -> Unit
) {
    val haptics = LocalHapticFeedback.current
    val roomState by viewModel.roomState.collectAsStateWithLifecycle()
    val playersState by viewModel.playersState.collectAsStateWithLifecycle()
    val messagesState by viewModel.messagesState.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()
    val selectedChar by viewModel.selectedCharacter.collectAsStateWithLifecycle()
    val selectedOutfit by viewModel.selectedOutfit.collectAsStateWithLifecycle()
    val hudHidden by viewModel.hudHiddenForPhoto.collectAsStateWithLifecycle()

    var showPhone by remember { mutableStateOf(false) }
    var hudSnapshot by remember { mutableStateOf(PlayerHudSnapshot()) }
    var tags by remember { mutableStateOf<List<ProjectedTag>>(emptyList()) }

    // Smooth 30Hz HUD mirror from 60fps 3D physics thread
    LaunchedEffect(Unit) {
        while (true) {
            hudSnapshot = viewModel.physics.hudSnapshot
            tags = viewModel.physics.projectedTags
            delay(33L)
        }
    }

    BackHandler {
        if (showPhone) {
            showPhone = false
        } else if (hudHidden) {
            viewModel.togglePhotoMode()
        } else {
            viewModel.leaveRoom { onExitToLobby() }
        }
    }

    val activePlayers: List<RoomPlayer> = (playersState as? UiState.Success)?.data.orEmpty()
    val messages: List<RoomMessage> = (messagesState as? UiState.Success)?.data.orEmpty()
    val activeRoom: GameRoom? = (roomState as? UiState.Success)?.data
    val activeWeather = activeRoom?.let { CityWeather.fromRaw(it.weather) } ?: viewModel.physics.weather

    Box(modifier = Modifier.fillMaxSize()) {
        // 60 FPS OpenGL ES 3D World
        GameGLSurfaceView(
            physics = viewModel.physics,
            modifier = Modifier.fillMaxSize()
        )

        // 3D Projected Multiplayer Nametags & Emote Bubbles
        if (!hudHidden) {
            ProjectedTagsOverlay(tags = tags)
        }

        if (hudHidden) {
            // Photo mode exit chip
            Surface(
                color = Color(0xBB090D16),
                shape = RoundedCornerShape(50),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(16.dp)
                    .clickable { viewModel.togglePhotoMode() }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Filled.CameraAlt, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                    Text("Exit Photo Mode", style = MaterialTheme.typography.labelLarge, color = Color.White)
                }
            }
        } else {
            // Top HUD Bar (Minimap + Zone/Multiplayer Chip + Controls)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
                    MinimapRadar(
                        playerX = hudSnapshot.x,
                        playerZ = hudSnapshot.z,
                        playerYaw = hudSnapshot.yaw,
                        vehicles = viewModel.physics.vehicles,
                        remotePlayers = viewModel.physics.remotePlayers.values
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Surface(
                            color = Color(0xCC090D16),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, Color(0x55FFFFFF))
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                                Text(
                                    text = hudSnapshot.zoneName,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color.White
                                )
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.Filled.Groups,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = "${activePlayers.size.coerceAtLeast(1)} Online • $roomName",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.secondary
                                    )
                                }
                            }
                        }

                        if (hudSnapshot.inWater && hudSnapshot.activeVehicle == VehicleType.NONE) {
                            Surface(
                                color = Color(0xCC0284C7),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(Icons.Filled.Pool, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                    Text("SWIMMING MODE", style = MaterialTheme.typography.labelSmall, color = Color.White)
                                }
                            }
                        }
                    }
                }

                // Right Top Utility Buttons (Camera, Leave City)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    IconButton(
                        onClick = { viewModel.physics.cycleCameraMode() },
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(Color(0xCC090D16))
                            .testTag("camera_toggle_button")
                    ) {
                        Icon(Icons.Filled.Videocam, contentDescription = "Switch camera angle", tint = Color.White)
                    }

                    IconButton(
                        onClick = { viewModel.leaveRoom { onExitToLobby() } },
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(Color(0xCC090D16))
                            .testTag("leave_room_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = "Leave city", tint = Color(0xFFEF4444))
                    }
                }
            }

            // Center-Top Toast Banner
            AnimatedVisibility(
                visible = statusBanner != null,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 74.dp)
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.primary,
                    shape = RoundedCornerShape(50),
                    shadowElevation = 8.dp
                ) {
                    Text(
                        text = statusBanner.orEmpty(),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                }
            }

            // Bottom Controls Area
            val isDriving = hudSnapshot.activeVehicle != VehicleType.NONE
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                // Bottom-Left: Steering (Driving) OR Analog Joystick (Walk/Swim)
                if (isDriving) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        HoldActionButton(
                            onHoldChanged = { held ->
                                viewModel.physics.input.steerInput = if (held) -1f else 0f
                            },
                            containerColor = Color(0xFF1E293B),
                            modifier = Modifier
                                .size(66.dp)
                                .testTag("steer_left_button")
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                contentDescription = "Steer left",
                                tint = Color.White,
                                modifier = Modifier.size(36.dp)
                            )
                        }
                        HoldActionButton(
                            onHoldChanged = { held ->
                                viewModel.physics.input.steerInput = if (held) 1f else 0f
                            },
                            containerColor = Color(0xFF1E293B),
                            modifier = Modifier
                                .size(66.dp)
                                .testTag("steer_right_button")
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = "Steer right",
                                tint = Color.White,
                                modifier = Modifier.size(36.dp)
                            )
                        }
                    }
                } else {
                    VirtualJoystick(
                        onMove = { jx, jy ->
                            viewModel.physics.input.joyX = jx
                            viewModel.physics.input.joyY = jy
                        },
                        modifier = Modifier.testTag("virtual_joystick")
                    )
                }

                // Center-Bottom: Speedometer (when driving) + BhaiPhone Trigger
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (isDriving) {
                        Surface(
                            color = Color(0xCC090D16),
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.7f))
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = "${hudSnapshot.speedKmh} KM/H",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold
                                )
                                LinearProgressIndicator(
                                    progress = { hudSnapshot.nitroFuel },
                                    color = MaterialTheme.colorScheme.secondary,
                                    trackColor = Color(0xFF1E293B),
                                    modifier = Modifier
                                        .width(72.dp)
                                        .height(4.dp)
                                        .clip(RoundedCornerShape(50))
                                )
                            }
                        }
                    }

                    // BhaiPhone Button
                    Surface(
                        color = Color(0xEE0F172A),
                        shape = RoundedCornerShape(20.dp),
                        border = BorderStroke(2.dp, MaterialTheme.colorScheme.secondary),
                        shadowElevation = 10.dp,
                        modifier = Modifier
                            .clickable {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                showPhone = true
                            }
                            .testTag("open_phone_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                Icons.Filled.PhoneAndroid,
                                contentDescription = "Open BhaiPhone",
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(22.dp)
                            )
                            Text("PHONE", style = MaterialTheme.typography.labelLarge, color = Color.White)
                        }
                    }
                }

                // Bottom-Right: Driving Pedals OR Foot/Swim Action Cluster
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Context-sensitive Enter / Exit Vehicle button
                    if (isDriving || hudSnapshot.nearbyVehicle != null) {
                        Surface(
                            color = if (isDriving) Color(0xFFEF4444) else MaterialTheme.colorScheme.primary,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .clickable {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    viewModel.physics.toggleEnterExitVehicle()
                                }
                                .testTag("enter_exit_vehicle_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Filled.DirectionsCar, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                                Text(
                                    text = if (isDriving) "EXIT" else "DRIVE ${hudSnapshot.nearbyVehicle?.name?.take(4) ?: ""}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color.White
                                )
                            }
                        }
                    }

                    if (isDriving) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Bottom) {
                            // Horn + Nitro column
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Surface(
                                    color = Color(0xCC1E293B),
                                    shape = CircleShape,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clickable {
                                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                            viewModel.sendQuickEmote("PEEP PEEP!")
                                        }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(Icons.Filled.NotificationsActive, contentDescription = "Horn", tint = Color.White)
                                    }
                                }
                                HoldActionButton(
                                    onHoldChanged = { viewModel.physics.input.nitroHeld = it },
                                    containerColor = Color(0xFF0284C7),
                                    modifier = Modifier
                                        .size(54.dp)
                                        .testTag("nitro_button")
                                ) {
                                    Icon(Icons.Filled.Bolt, contentDescription = "Nitro boost", tint = Color.White)
                                }
                            }

                            // Brake & Gas pedals
                            HoldActionButton(
                                onHoldChanged = { viewModel.physics.input.brakeHeld = it },
                                containerColor = Color(0xFFDC2626),
                                modifier = Modifier
                                    .width(58.dp)
                                    .height(74.dp)
                                    .testTag("brake_pedal")
                            ) {
                                Text("BRAKE", style = MaterialTheme.typography.labelSmall, color = Color.White)
                            }
                            HoldActionButton(
                                onHoldChanged = { viewModel.physics.input.gasHeld = it },
                                containerColor = Color(0xFF10B981),
                                modifier = Modifier
                                    .width(64.dp)
                                    .height(94.dp)
                                    .testTag("gas_pedal")
                            ) {
                                Text("GAS", style = MaterialTheme.typography.labelLarge, color = Color.White)
                            }
                        }
                    } else {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Bottom) {
                            HoldActionButton(
                                onHoldChanged = { viewModel.physics.input.sprintHeld = it },
                                containerColor = if (hudSnapshot.inWater) Color(0xFF0284C7) else Color(0xFF1E293B),
                                modifier = Modifier
                                    .size(58.dp)
                                    .testTag("sprint_button")
                            ) {
                                Icon(
                                    imageVector = if (hudSnapshot.inWater) Icons.Filled.Pool else Icons.AutoMirrored.Filled.DirectionsRun,
                                    contentDescription = if (hudSnapshot.inWater) "Fast swim" else "Sprint",
                                    tint = Color.White,
                                    modifier = Modifier.size(28.dp)
                                )
                            }

                            Surface(
                                color = MaterialTheme.colorScheme.primary,
                                shape = CircleShape,
                                modifier = Modifier
                                    .size(68.dp)
                                    .clickable {
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        viewModel.physics.input.jumpQueued = true
                                    }
                                    .testTag("jump_button")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        Icons.Filled.KeyboardArrowUp,
                                        contentDescription = "Jump",
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(36.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // In-Game BhaiPhone Overlay
        if (showPhone) {
            InGamePhoneOverlay(
                zoneName = hudSnapshot.zoneName,
                playerX = hudSnapshot.x,
                playerZ = hudSnapshot.z,
                selectedCharacter = selectedChar,
                selectedOutfit = selectedOutfit,
                currentWeather = activeWeather,
                messages = messages,
                remotePlayers = viewModel.physics.remotePlayers.values,
                onSpawnVehicle = { viewModel.spawnVehicle(it) },
                onSwitchCharacter = { ch, col -> viewModel.switchCharacter(ch, col) },
                onTeleport = { viewModel.teleportTo(it) },
                onSendMessage = { viewModel.sendChatMessage(it) },
                onSendEmote = { viewModel.sendQuickEmote(it) },
                onChangeWeather = { viewModel.changeWeather(it) },
                onTogglePhotoMode = { viewModel.togglePhotoMode() },
                onClose = { showPhone = false }
            )
        }
    }
}
