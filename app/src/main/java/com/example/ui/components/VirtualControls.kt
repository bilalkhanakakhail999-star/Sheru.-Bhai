package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.engine.ProjectedTag
import com.example.engine.RemotePlayerVisual
import com.example.engine.VehicleEntity
import com.example.engine.WorldMap
import kotlin.math.hypot
import kotlin.math.roundToInt

@Composable
fun VirtualJoystick(
    onMove: (Float, Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val sizeDp = 128.dp
    val maxRadiusPx = with(LocalDensity.current) { 42.dp.toPx() }
    var knobX by remember { mutableFloatStateOf(0f) }
    var knobY by remember { mutableFloatStateOf(0f) }

    Box(
        modifier = modifier
            .size(sizeDp)
            .clip(CircleShape)
            .background(Color(0x660F172A))
            .border(2.dp, Color(0x8838BDF8), CircleShape)
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val center = Offset(size.width / 2f, size.height / 2f)
                    fun updateFromPos(pos: Offset) {
                        val dx = pos.x - center.x
                        val dy = pos.y - center.y
                        val dist = hypot(dx, dy)
                        val clampedDist = dist.coerceAtMost(maxRadiusPx)
                        val scale = if (dist > 0.001f) clampedDist / dist else 0f
                        knobX = dx * scale
                        knobY = dy * scale
                        onMove((knobX / maxRadiusPx).coerceIn(-1f, 1f), (knobY / maxRadiusPx).coerceIn(-1f, 1f))
                    }
                    updateFromPos(down.position)
                    down.consume()
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            change.consume()
                            break
                        }
                        updateFromPos(change.position)
                        change.consume()
                    }
                    knobX = 0f
                    knobY = 0f
                    onMove(0f, 0f)
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(sizeDp)) {
            drawCircle(
                color = Color(0x22FFFFFF),
                radius = maxRadiusPx,
                style = Stroke(width = 2f)
            )
            drawCircle(
                color = Color(0xDDFF8F00),
                radius = 22.dp.toPx(),
                center = Offset(center.x + knobX, center.y + knobY)
            )
            drawCircle(
                color = Color.White,
                radius = 22.dp.toPx(),
                center = Offset(center.x + knobX, center.y + knobY),
                style = Stroke(width = 3f)
            )
        }
    }
}

@Composable
fun HoldActionButton(
    onHoldChanged: (Boolean) -> Unit,
    containerColor: Color,
    borderColor: Color = Color.White.copy(alpha = 0.35f),
    modifier: Modifier = Modifier,
    content: @Composable (Boolean) -> Unit
) {
    var pressed by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(if (pressed) containerColor else containerColor.copy(alpha = 0.78f))
            .border(1.5.dp, borderColor, RoundedCornerShape(18.dp))
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    pressed = true
                    onHoldChanged(true)
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            change.consume()
                            break
                        }
                        change.consume()
                    }
                    pressed = false
                    onHoldChanged(false)
                }
            },
        contentAlignment = Alignment.Center
    ) {
        content(pressed)
    }
}

@Composable
fun MinimapRadar(
    playerX: Float,
    playerZ: Float,
    playerYaw: Float,
    vehicles: List<VehicleEntity>,
    remotePlayers: Collection<RemotePlayerVisual>,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.size(116.dp),
        shape = RoundedCornerShape(18.dp),
        color = Color(0xCC090D16),
        border = androidx.compose.foundation.BorderStroke(1.5.dp, Color(0x8800E5FF))
    ) {
        Canvas(modifier = Modifier.size(116.dp)) {
            val scale = 0.42f // shows ~270m radius around player
            val cx = size.width * 0.5f
            val cy = size.height * 0.5f

            // Ocean zone on East (x > 124)
            val oceanLeft = cx + (124f - playerX) * scale
            if (oceanLeft < size.width) {
                drawRect(
                    color = Color(0xAA0284C7),
                    topLeft = Offset(oceanLeft.coerceAtLeast(0f), 0f),
                    size = Size(size.width - oceanLeft.coerceAtLeast(0f), size.height)
                )
            }

            // Roads
            for (road in WorldMap.roads) {
                val rw = (if (road.isEastWest) road.length else road.width) * scale
                val rl = (if (road.isEastWest) road.width else road.length) * scale
                val rx = cx + (road.x - playerX) * scale - rw * 0.5f
                val rz = cy + (road.z - playerZ) * scale - rl * 0.5f
                drawRect(
                    color = Color(0xFF334155),
                    topLeft = Offset(rx, rz),
                    size = Size(rw, rl)
                )
            }

            // Buildings
            for (b in WorldMap.buildings) {
                val bx = cx + (b.x - playerX) * scale
                val bz = cy + (b.z - playerZ) * scale
                if (bx in -20f..(size.width + 20f) && bz in -20f..(size.height + 20f)) {
                    val bw = b.width * scale
                    val bd = b.depth * scale
                    drawRect(
                        color = Color(0x8864748B),
                        topLeft = Offset(bx - bw * 0.5f, bz - bd * 0.5f),
                        size = Size(bw, bd)
                    )
                }
            }

            // Nearby vehicles
            for (v in vehicles) {
                val vx = cx + (v.x - playerX) * scale
                val vz = cy + (v.z - playerZ) * scale
                if (vx in 4f..(size.width - 4f) && vz in 4f..(size.height - 4f)) {
                    drawCircle(
                        color = Color(0xFFFFCA28),
                        radius = 3.2f,
                        center = Offset(vx, vz)
                    )
                }
            }

            // Remote multiplayer players
            for (rp in remotePlayers) {
                val px = cx + (rp.x - playerX) * scale
                val pz = cy + (rp.z - playerZ) * scale
                drawCircle(
                    color = Color(0xFF00E5FF),
                    radius = 5f,
                    center = Offset(
                        px.coerceIn(6f, size.width - 6f),
                        pz.coerceIn(6f, size.height - 6f)
                    )
                )
            }

            // Local player directional arrow
            rotate(degrees = playerYaw, pivot = Offset(cx, cy)) {
                val path = Path().apply {
                    moveTo(cx, cy - 8f)
                    lineTo(cx + 6f, cy + 6f)
                    lineTo(cx, cy + 3f)
                    lineTo(cx - 6f, cy + 6f)
                    close()
                }
                drawPath(path, color = Color(0xFFFF8F00))
                drawPath(path, color = Color.White, style = Stroke(width = 1.5f))
            }
        }
    }
}

@Composable
fun ProjectedTagsOverlay(tags: List<ProjectedTag>) {
    Box(modifier = Modifier) {
        tags.forEach { tag ->
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.offset {
                    IntOffset(
                        (tag.screenX - 60f).roundToInt(),
                        (tag.screenY - 56f).roundToInt()
                    )
                }
            ) {
                tag.emote?.let { msg ->
                    Surface(
                        color = Color(0xEEFFFFFF),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.padding(bottom = 3.dp)
                    ) {
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF0F172A),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
                if (tag.id != "local_emote") {
                    Surface(
                        color = Color(0xBB090D16),
                        shape = RoundedCornerShape(8.dp),
                        border = androidx.compose.foundation.BorderStroke(
                            1.dp,
                            if (tag.isFemale) Color(0xFF00E5FF) else Color(0xFFFF8F00)
                        )
                    ) {
                        Text(
                            text = if (tag.vehicleLabel != null) "${tag.name} • ${tag.vehicleLabel}" else tag.name,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }
        }
    }
}
