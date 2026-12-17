package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Games
import androidx.compose.material.icons.filled.Lan
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.remote.MinecraftSessionDto
import com.example.ui.theme.DangerRed
import com.example.ui.theme.OnlineGreen
import com.example.ui.theme.WarningAmber

@Composable
fun KabootarBrandLogo(modifier: Modifier = Modifier, size: Dp = 44.dp) {
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = Stroke(width = w * 0.055f, cap = StrokeCap.Round, join = StrokeJoin.Round)

        val wing = Path().apply {
            moveTo(w * 0.14f, h * 0.25f)
            lineTo(w * 0.50f, h * 0.42f)
            lineTo(w * 0.36f, h * 0.62f)
            close()
        }
        drawPath(wing, color = primary, style = stroke)

        val body = Path().apply {
            moveTo(w * 0.36f, h * 0.62f)
            lineTo(w * 0.50f, h * 0.42f)
            lineTo(w * 0.66f, h * 0.58f)
            lineTo(w * 0.44f, h * 0.74f)
            close()
        }
        drawPath(body, color = secondary, style = stroke)

        val head = Path().apply {
            moveTo(w * 0.50f, h * 0.42f)
            lineTo(w * 0.70f, h * 0.30f)
            lineTo(w * 0.78f, h * 0.41f)
            lineTo(w * 0.66f, h * 0.58f)
            close()
        }
        drawPath(head, color = primary, style = stroke)

        val nodeCenter = Offset(w * 0.84f, h * 0.44f)
        drawCircle(color = secondary, radius = w * 0.095f, center = nodeCenter, style = stroke)
        drawCircle(color = primary, radius = w * 0.035f, center = nodeCenter)
    }
}

@Composable
fun StatusPill(label: String, isActive: Boolean, modifier: Modifier = Modifier) {
    val dotColor = if (isActive) OnlineGreen else DangerRed
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(dotColor.copy(alpha = 0.14f))
            .border(1.dp, dotColor.copy(alpha = 0.45f), RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(dotColor))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = dotColor,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
fun LatencyBadge(latencyMs: Int?, modifier: Modifier = Modifier) {
    val color = when {
        latencyMs == null -> MaterialTheme.colorScheme.onSurfaceVariant
        latencyMs < 60 -> OnlineGreen
        latencyMs < 140 -> WarningAmber
        else -> DangerRed
    }
    Text(
        text = latencyMs?.let { "${it} ms" } ?: "-- ms",
        style = MaterialTheme.typography.labelSmall,
        color = color,
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(color.copy(alpha = 0.12f))
            .padding(horizontal = 8.dp, vertical = 4.dp),
    )
}

@Composable
fun MinecraftWorldInfoCard(
    session: MinecraftSessionDto,
    onCopyAddress: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val clipboard = LocalClipboardManager.current
    val address = "${session.hostVirtualIp}:${session.port}"
    val editionLabel = if (session.edition == "java") "Java Edition" else "Bedrock Edition"

    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.Games, contentDescription = "Minecraft world", tint = MaterialTheme.colorScheme.primary)
                    Column {
                        Text(session.worldName, style = MaterialTheme.typography.titleMedium)
                        Text("Host: ${session.hostUsername} • $editionLabel", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                LatencyBadge(session.latencyMs)
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text("Virtual IP & Port", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(address, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("Players", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("${session.playerCount}/${session.maxPlayers}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                StatusPill(label = if (session.isActive) "World Reachable" else "Offline", isActive = session.isActive)
                OutlinedButton(
                    onClick = {
                        clipboard.setText(AnnotatedString(address))
                        onCopyAddress(address)
                    },
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    Icon(Icons.Filled.ContentCopy, contentDescription = "Copy server address", modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Copy $address")
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Filled.Lan, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.secondary)
                Text(
                    text = if (session.edition == "java") {
                        "Join via Multiplayer -> LAN World or Direct Connect to $address (Java players only)"
                    } else {
                        "Join via Friends / Servers tab using IP ${session.hostVirtualIp} Port ${session.port} (Bedrock players only)"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
