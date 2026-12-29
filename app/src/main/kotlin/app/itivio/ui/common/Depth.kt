package app.itivio.ui.common

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

internal object Elevation {
    val Sheet = 1.dp
    val Raised = 3.dp
    val Floating = 6.dp
}

@Composable
internal fun MapButton(
    onClick: () -> Unit,
    size: Dp = 48.dp,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    icon: @Composable () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceBright,
        contentColor = contentColor,
        shadowElevation = Elevation.Floating,
        modifier = Modifier.size(size).semantics { role = Role.Button },
    ) {
        Box(contentAlignment = Alignment.Center) { icon() }
    }
}

internal fun Modifier.tucked(overlap: Dp): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    val hidden = overlap.roundToPx().coerceIn(0, placeable.height)
    layout(placeable.width, placeable.height - hidden) { placeable.place(0, -hidden) }
}

internal fun Modifier.shadowBelow(elevation: Dp): Modifier =
    if (elevation <= 0.dp) this
    else graphicsLayer {
        clip = true
        shape = BelowTopEdge
    }.shadow(elevation, clip = false)

private object BelowTopEdge : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density) =
        Outline.Rectangle(Rect(0f, 0f, size.width, size.height + with(density) { 24.dp.toPx() }))
}
