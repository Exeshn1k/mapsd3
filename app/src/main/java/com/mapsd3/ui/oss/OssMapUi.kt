package com.mapsd3.ui.oss

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/**
 * Custom compass button drawn inside the app's safe-content controls (the built-in MapLibre
 * compass ignores status-bar insets and overlapped the system status bar). The needle rotates with
 * the map bearing; tapping resets bearing to north and tilt to zero.
 */
@Composable
fun CompassMapButton(
    bearingDegrees: Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val rotated = kotlin.math.abs(((bearingDegrees % 360f) + 540f) % 360f - 180f) > 0.5f
    Surface(
        onClick = onClick,
        modifier = modifier
            .size(44.dp)
            .semantics { contentDescription = "Выровнять по компасу" },
        shape = CircleShape,
        color = if (rotated) scheme.primaryContainer else scheme.surfaceContainerHigh.copy(alpha = 0.96f),
        contentColor = if (rotated) scheme.onPrimaryContainer else scheme.onSurface,
        shadowElevation = 4.dp,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.size(22.dp)) {
                val cx = size.width / 2f
                val cy = size.height / 2f
                rotate(degrees = -bearingDegrees, pivot = Offset(cx, cy)) {
                    // North half (red).
                    val north = Path().apply {
                        moveTo(cx, cy - size.height * 0.44f)
                        lineTo(cx + size.width * 0.19f, cy + size.height * 0.04f)
                        lineTo(cx - size.width * 0.19f, cy + size.height * 0.04f)
                        close()
                    }
                    drawPath(north, Color(0xFFD93025))
                    // South half (neutral / onSurface).
                    val south = Path().apply {
                        moveTo(cx, cy + size.height * 0.46f)
                        lineTo(cx + size.width * 0.19f, cy + size.height * 0.04f)
                        lineTo(cx - size.width * 0.19f, cy + size.height * 0.04f)
                        close()
                    }
                    drawPath(south, scheme.onSurface.copy(alpha = 0.72f))
                    drawCircle(scheme.surface, radius = size.width * 0.055f, center = Offset(cx, cy + size.height * 0.04f))
                }
            }
        }
    }
}

/**
 * Required OpenStreetMap attribution, placed inside the app's safe layout.
 * [text] lets the screen add provider credits (e.g. "© OpenStreetMap contributors · OpenFreeMap"
 * from [com.mapsd3.geo.GeoConfig.attributionFor] when a third-party style is used).
 */
@Composable
fun OssAttributionPill(
    modifier: Modifier = Modifier,
    text: String = "© OpenStreetMap contributors",
) {
    val scheme = MaterialTheme.colorScheme
    val uriHandler = LocalUriHandler.current
    Surface(
        onClick = { runCatching { uriHandler.openUri("https://www.openstreetmap.org/copyright") } },
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = scheme.surfaceContainerHigh.copy(alpha = 0.92f),
        contentColor = scheme.onSurfaceVariant,
        shadowElevation = 2.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
            )
        }
    }
}
