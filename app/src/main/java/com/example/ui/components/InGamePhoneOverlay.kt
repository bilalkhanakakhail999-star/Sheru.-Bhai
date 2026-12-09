package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Female
import androidx.compose.material.icons.filled.Male
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.CharacterType
import com.example.data.CityWeather
import com.example.data.OutfitColor
import com.example.data.RoomMessage
import com.example.data.VehicleType
import com.example.engine.LandmarkDef
import com.example.engine.RemotePlayerVisual
import com.example.engine.WorldMap

private enum class PhoneApp {
    HOME, GARAGE_DIALER, WARDROBE, GPS_MAP, CITY_CHAT, WEATHER
}

@Composable
fun InGamePhoneOverlay(
    zoneName: String,
    playerX: Float,
    playerZ: Float,
    selectedCharacter: CharacterType,
    selectedOutfit: OutfitColor,
    currentWeather: CityWeather,
    messages: List<RoomMessage>,
    remotePlayers: Collection<RemotePlayerVisual>,
    onSpawnVehicle: (VehicleType) -> Unit,
    onSwitchCharacter: (CharacterType, OutfitColor) -> Unit,
    onTeleport: (LandmarkDef) -> Unit,
    onSendMessage: (String) -> Unit,
    onSendEmote: (String) -> Unit,
    onChangeWeather: (CityWeather) -> Unit,
    onTogglePhotoMode: () -> Unit,
    onClose: () -> Unit
) {
    var activeApp by remember { mutableStateOf(PhoneApp.HOME) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0x99000000))
            .pointerInput(Unit) { detectTapGestures { onClose() } },
        contentAlignment = Alignment.Center
    ) {
        // Smartphone Frame
        Surface(
            modifier = Modifier
                .width(330.dp)
                .height(590.dp)
                .pointerInput(Unit) { detectTapGestures { /* absorb taps inside phone */ } }
                .testTag("bhai_phone_frame"),
            shape = RoundedCornerShape(34.dp),
            color = Color(0xFF0A0F1C),
            border = BorderStroke(3.dp, Color(0xFF334155)),
            shadowElevation = 24.dp
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                Image(
                    painter = painterResource(id = R.drawable.img_phone_wallpaper_1796780415379),
                    contentDescription = "BhaiPhone wallpaper",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            if (activeApp == PhoneApp.HOME) Color(0x55090D16)
                            else Color(0xDD090D16)
                        )
                )

                Column(modifier = Modifier.fillMaxSize()) {
                    // Phone Status Bar & Notch
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (activeApp != PhoneApp.HOME) {
                            IconButton(
                                onClick = { activeApp = PhoneApp.HOME },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Phone home",
                                    tint = Color.White
                                )
                            }
                        } else {
                            Text(
                                text = "5G • BhaiOS",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White
                            )
                        }

                        Box(
                            modifier = Modifier
                                .width(72.dp)
                                .height(16.dp)
                                .clip(RoundedCornerShape(50))
                                .background(Color.Black)
                        )

                        IconButton(
                            onClick = onClose,
                            modifier = Modifier
                                .size(32.dp)
                                .testTag("phone_close_button")
                        ) {
                            Icon(Icons.Filled.Close, contentDescription = "Close phone", tint = Color.White)
                        }
                    }

                    // Active App Content
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 6.dp)
                    ) {
                        when (activeApp) {
                            PhoneApp.HOME -> PhoneHomeContent(
                                zoneName = zoneName,
                                playerCount = remotePlayers.size + 1,
                                onOpenApp = { app ->
                                    activeApp = app
                                },
                                onPhotoMode = {
                                    onTogglePhotoMode()
                                    onClose()
                                }
                            )
                            PhoneApp.GARAGE_DIALER -> GarageDialerContent(
                                onSpawnVehicle = {
                                    onSpawnVehicle(it)
                                    onClose()
                                }
                            )
                            PhoneApp.WARDROBE -> WardrobeAppContent(
                                selectedCharacter = selectedCharacter,
                                selectedOutfit = selectedOutfit,
                                onSelect = onSwitchCharacter
                            )
                            PhoneApp.GPS_MAP -> GpsMapAppContent(
                                playerX = playerX,
                                playerZ = playerZ,
                                remotePlayers = remotePlayers,
                                onTeleport = {
                                    onTeleport(it)
                                    onClose()
                                }
                            )
                            PhoneApp.CITY_CHAT -> ChatAppContent(
                                messages = messages,
                                onSendMessage = onSendMessage,
                                onSendEmote = onSendEmote
                            )
                            PhoneApp.WEATHER -> WeatherAppContent(
                                currentWeather = currentWeather,
                                onChangeWeather = onChangeWeather
                            )
                        }
                    }

                    // Home Pill Bar
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .width(96.dp)
                                .height(4.dp)
                                .clip(RoundedCornerShape(50))
                                .background(Color.White.copy(alpha = 0.55f))
                                .clickable { activeApp = PhoneApp.HOME }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PhoneHomeContent(
    zoneName: String,
    playerCount: Int,
    onOpenApp: (PhoneApp) -> Unit,
    onPhotoMode: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = zoneName,
                style = MaterialTheme.typography.titleLarge,
                color = Color.White
            )
            Text(
                text = "$playerCount Players Online in City",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.secondary
            )
        }

        val apps = listOf(
            Triple("Dial Ride", Icons.Filled.DirectionsCar, Color(0xFFFF8F00)) to { onOpenApp(PhoneApp.GARAGE_DIALER) },
            Triple("Boys/Girls", Icons.Filled.Checkroom, Color(0xFFEC4899)) to { onOpenApp(PhoneApp.WARDROBE) },
            Triple("GPS Map", Icons.Filled.Explore, Color(0xFF10B981)) to { onOpenApp(PhoneApp.GPS_MAP) },
            Triple("City Chat", Icons.AutoMirrored.Filled.Chat, Color(0xFF00E5FF)) to { onOpenApp(PhoneApp.CITY_CHAT) },
            Triple("Weather", Icons.Filled.WbSunny, Color(0xFFF59E0B)) to { onOpenApp(PhoneApp.WEATHER) },
            Triple("Photo Cam", Icons.Filled.CameraAlt, Color(0xFF8B5CF6)) to onPhotoMode
        )

        LazyVerticalGrid(
            columns = GridCells.Fixed(3),
            verticalArrangement = Arrangement.spacedBy(18.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            items(apps) { (meta, action) ->
                val (label, icon, bg) = meta
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .clickable { action() }
                        .testTag("phone_app_${label.lowercase().replace(" ", "_").replace("/", "_")}")
                ) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = bg,
                        modifier = Modifier.size(62.dp),
                        shadowElevation = 6.dp
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(icon, contentDescription = label, tint = Color.White, modifier = Modifier.size(30.dp))
                        }
                    }
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

@Composable
private fun GarageDialerContent(onSpawnVehicle: (VehicleType) -> Unit) {
    var dialedCode by remember { mutableStateOf("") }
    var invalidMsg by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = "Dial Cheat Code or Tap Ride",
            style = MaterialTheme.typography.titleMedium,
            color = Color.White
        )

        // Quick-tap vehicle cards
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(VehicleType.entries.filter { it != VehicleType.NONE }) { v ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .clickable { onSpawnVehicle(v) }
                        .testTag("spawn_${v.name.lowercase()}")
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(v.dialCode, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        Text(v.displayName, style = MaterialTheme.typography.labelSmall, color = Color.White)
                    }
                }
            }
        }

        // Code display
        Surface(
            color = Color(0xFF1E293B),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (dialedCode.isEmpty()) "Enter 101 / 202 / 303 / 404"
                    else if (invalidMsg) "Try 101, 202, 303, 404"
                    else dialedCode,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (invalidMsg) MaterialTheme.colorScheme.error else Color.White
                )
                IconButton(
                    onClick = {
                        if (dialedCode.isNotEmpty()) dialedCode = dialedCode.dropLast(1)
                        invalidMsg = false
                    },
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(Icons.AutoMirrored.Filled.Backspace, contentDescription = "Backspace", tint = Color.White)
                }
            }
        }

        // Keypad
        val rows = listOf(
            listOf("1", "2", "3"),
            listOf("4", "5", "6"),
            listOf("7", "8", "9"),
            listOf("*", "0", "#")
        )
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            rows.forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    row.forEach { digit ->
                        Surface(
                            shape = CircleShape,
                            color = Color(0xFF1E293B),
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                                .clickable {
                                    invalidMsg = false
                                    if (dialedCode.length < 4) dialedCode += digit
                                }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(digit, style = MaterialTheme.typography.titleMedium, color = Color.White)
                            }
                        }
                    }
                }
            }
        }

        Button(
            onClick = {
                val match = VehicleType.fromDialCode(dialedCode)
                if (match != null) {
                    onSpawnVehicle(match)
                } else {
                    invalidMsg = true
                }
            },
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981)),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
        ) {
            Icon(Icons.Filled.Call, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("CALL & SPAWN RIDE", style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun WardrobeAppContent(
    selectedCharacter: CharacterType,
    selectedOutfit: OutfitColor,
    onSelect: (CharacterType, OutfitColor) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("Switch Boy or Girl", style = MaterialTheme.typography.titleMedium, color = Color.White)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            CharacterType.entries.forEach { char ->
                val active = char == selectedCharacter
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (active) MaterialTheme.colorScheme.primary.copy(alpha = 0.24f) else Color(0xFF1E293B),
                    border = BorderStroke(1.dp, if (active) MaterialTheme.colorScheme.primary else Color.Transparent),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelect(char, selectedOutfit) }
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = if (char.isFemale) Icons.Filled.Female else Icons.Filled.Male,
                            contentDescription = null,
                            tint = if (char.isFemale) Color(0xFF00E5FF) else Color(0xFFFF8F00)
                        )
                        Column {
                            Text(char.displayName, style = MaterialTheme.typography.titleMedium, color = Color.White)
                            Text(
                                if (char.isFemale) "Girl • ${char.tagline}" else "Boy • ${char.tagline}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF94A3B8)
                            )
                        }
                    }
                }
            }
        }

        Text("Outfit Color", style = MaterialTheme.typography.titleMedium, color = Color.White)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutfitColor.entries.forEach { c ->
                val picked = c == selectedOutfit
                Box(
                    modifier = Modifier
                        .size(if (picked) 38.dp else 32.dp)
                        .clip(CircleShape)
                        .background(Color(c.hexColor))
                        .clickable { onSelect(selectedCharacter, c) },
                    contentAlignment = Alignment.Center
                ) {
                    if (picked) {
                        Box(Modifier.size(12.dp).clip(CircleShape).background(Color.White))
                    }
                }
            }
        }
    }
}

@Composable
private fun GpsMapAppContent(
    playerX: Float,
    playerZ: Float,
    remotePlayers: Collection<RemotePlayerVisual>,
    onTeleport: (LandmarkDef) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("City GPS & Fast Travel", style = MaterialTheme.typography.titleMedium, color = Color.White)

        // Full 900m x 900m Radar Canvas
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = Color(0xFF0F172A),
            border = BorderStroke(1.dp, Color(0xFF334155)),
            modifier = Modifier
                .fillMaxWidth()
                .height(170.dp)
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val scaleX = size.width / 880f
                val scaleZ = size.height / 880f
                fun toMx(wx: Float) = (wx + 440f) * scaleX
                fun toMz(wz: Float) = (wz + 440f) * scaleZ

                // Ocean east of x = 124
                val oceanX = toMx(124f)
                drawRect(
                    color = Color(0xFF0369A1),
                    topLeft = Offset(oceanX, 0f),
                    size = Size(size.width - oceanX, size.height)
                )

                for (road in WorldMap.roads) {
                    val w = (if (road.isEastWest) road.length else road.width) * scaleX
                    val h = (if (road.isEastWest) road.width else road.length) * scaleZ
                    drawRect(
                        color = Color(0xFF475569),
                        topLeft = Offset(toMx(road.x) - w * 0.5f, toMz(road.z) - h * 0.5f),
                        size = Size(w, h)
                    )
                }

                for (lm in WorldMap.landmarks) {
                    drawCircle(Color(0xFF10B981), radius = 5f, center = Offset(toMx(lm.x), toMz(lm.z)))
                }
                for (rp in remotePlayers) {
                    drawCircle(Color(0xFF00E5FF), radius = 5f, center = Offset(toMx(rp.x), toMz(rp.z)))
                }
                drawCircle(Color(0xFFFF8F00), radius = 7f, center = Offset(toMx(playerX), toMz(playerZ)))
            }
        }

        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(WorldMap.landmarks) { lm ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFF1E293B),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onTeleport(lm) }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(lm.name, style = MaterialTheme.typography.bodyLarge, color = Color.White, fontWeight = FontWeight.SemiBold)
                            Text(lm.subtitle, style = MaterialTheme.typography.labelSmall, color = Color(0xFF94A3B8))
                        }
                        Text("GO", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary)
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatAppContent(
    messages: List<RoomMessage>,
    onSendMessage: (String) -> Unit,
    onSendEmote: (String) -> Unit
) {
    var draft by remember { mutableStateOf("") }
    val quickEmotes = listOf("Aaja Beach Pe!", "Race Karein?", "Mast Gaadi!", "GG Bhai!")

    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("City Multiplayer Chat", style = MaterialTheme.typography.titleMedium, color = Color.White)

        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(quickEmotes) { em ->
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f),
                    modifier = Modifier.clickable { onSendEmote(em) }
                ) {
                    Text(em, style = MaterialTheme.typography.labelSmall, color = Color.White, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
                }
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items(messages) { msg ->
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color(0xFF1E293B),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(8.dp)) {
                        Text(msg.senderName, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                        Text(msg.text, style = MaterialTheme.typography.bodyMedium, color = Color.White)
                    }
                }
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedTextField(
                value = draft,
                onValueChange = { if (it.length <= 140) draft = it },
                placeholder = { Text("Say hi...") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = {
                    if (draft.isNotBlank()) {
                        onSendMessage(draft)
                        draft = ""
                    }
                }
            ) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send", tint = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

@Composable
private fun WeatherAppContent(
    currentWeather: CityWeather,
    onChangeWeather: (CityWeather) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("City Time & Weather", style = MaterialTheme.typography.titleMedium, color = Color.White)
        Text("Changes sync across the multiplayer server.", style = MaterialTheme.typography.bodyMedium, color = Color(0xFF94A3B8))
        Spacer(Modifier.height(4.dp))
        CityWeather.entries.forEach { w ->
            val active = w == currentWeather
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (active) MaterialTheme.colorScheme.secondary.copy(alpha = 0.25f) else Color(0xFF1E293B),
                border = BorderStroke(1.dp, if (active) MaterialTheme.colorScheme.secondary else Color.Transparent),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onChangeWeather(w) }
            ) {
                Text(
                    text = w.label,
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                    modifier = Modifier.padding(16.dp)
                )
            }
        }
    }
}
