package app.itivio.ui.search

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.itivio.R
import app.itivio.domain.Location
import app.itivio.domain.LocationKind
import app.itivio.domain.SavedPlaces
import app.itivio.domain.Shortcut
import app.itivio.ui.common.SkeletonBlock
import app.itivio.ui.common.SkeletonText
import app.itivio.ui.common.icon
import app.itivio.ui.common.shortLabel

/** The shape of row [index] in a group of [count]: round outer corners, small inner ones. */
internal fun groupShape(index: Int, count: Int): Shape {
    val outer = 20.dp
    val inner = 4.dp
    return RoundedCornerShape(
        topStart = if (index == 0) outer else inner,
        topEnd = if (index == 0) outer else inner,
        bottomStart = if (index == count - 1) outer else inner,
        bottomEnd = if (index == count - 1) outer else inner,
    )
}

/** [name] with the first match of [query] in bold, so the eye finds what differs between rows. Case is ignored. */
internal fun highlightMatch(name: String, query: String): AnnotatedString {
    val start = if (query.isBlank()) -1 else name.indexOf(query.trim(), ignoreCase = true)
    if (start < 0) return AnnotatedString(name)
    return buildAnnotatedString {
        append(name)
        addStyle(SpanStyle(fontWeight = FontWeight.Bold), start, start + query.trim().length)
    }
}

@Composable
internal fun SectionHeader(title: String, action: @Composable () -> Unit = {}) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(start = 16.dp, end = 4.dp, top = 8.dp),
    ) {
        Text(
            title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        action()
    }
}

/** Favorite, Home, and Work actions for one place. Each item adds the place, or removes it when it is already there. */
@Composable
internal fun PlaceMenu(location: Location, saved: SavedPlaces, places: SavedPlacesViewModel, onDepartures: (() -> Unit)?) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }) {
            Icon(
                painterResource(R.drawable.ic_more_vert),
                contentDescription = stringResource(R.string.place_options, location.name),
            )
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            if (onDepartures != null) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.place_show_departures)) },
                    onClick = {
                        open = false
                        onDepartures()
                    },
                )
            }
            val favorite = saved.isFavorite(location)
            DropdownMenuItem(
                text = { Text(stringResource(if (favorite) R.string.place_remove_favorite else R.string.place_add_favorite)) },
                onClick = {
                    open = false
                    places.toggleFavorite(location)
                },
            )
            Shortcut.entries.forEach { shortcut ->
                val current = saved.isShortcut(shortcut, location)
                DropdownMenuItem(
                    text = { Text(stringResource(if (current) shortcut.removeRes() else shortcut.setRes())) },
                    onClick = {
                        open = false
                        places.toggleShortcut(shortcut, location)
                    },
                )
            }
        }
    }
}

@Composable
internal fun SuggestionRow(
    icon: Int,
    title: String,
    subtitle: String?,
    shape: Shape,
    outlinedIcon: Boolean = false,
    onClick: () -> Unit,
) = SuggestionRow(icon, AnnotatedString(title), subtitle, shape, outlinedIcon, onClick, null)

/**
 * One row of a group: a tile with the icon, the title and the subtitle, and an optional menu. An
 * [outlinedIcon] marks a row that sets something up, such as "Set home", not a place.
 */
@Composable
internal fun SuggestionRow(
    icon: Int,
    title: AnnotatedString,
    subtitle: String?,
    shape: Shape,
    outlinedIcon: Boolean = false,
    onClick: () -> Unit,
    trailing: (@Composable () -> Unit)?,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        color = scheme.surfaceContainerHigh,
        shape = shape,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 1.dp),
    ) {
        ListItem(
            onClick = onClick,
            leadingContent = {
                Surface(
                    color = if (outlinedIcon) Color.Transparent else scheme.secondaryContainer,
                    contentColor = if (outlinedIcon) scheme.onSurfaceVariant else scheme.onSecondaryContainer,
                    border = if (outlinedIcon) BorderStroke(1.dp, scheme.outlineVariant) else null,
                    shape = MaterialTheme.shapes.extraLarge,
                    modifier = Modifier.size(40.dp),
                ) {
                    Row(horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                        Icon(painterResource(icon), contentDescription = null, modifier = Modifier.size(20.dp))
                    }
                }
            },
            supportingContent = subtitle?.let { { Text(it, maxLines = 1, overflow = TextOverflow.Ellipsis) } },
            trailingContent = trailing,
            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        ) {
            Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** The placeholder of a [SuggestionRow] with a title and a subtitle. Rows differ in width with [wide]. */
@Composable
internal fun SuggestionRowSkeleton(wide: Boolean) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        // The height and the margins of a two-line list item.
        modifier = Modifier.fillMaxWidth().heightIn(min = 72.dp).padding(horizontal = 32.dp, vertical = 8.dp),
    ) {
        SkeletonBlock(Modifier.size(40.dp))
        Column {
            SkeletonText(MaterialTheme.typography.bodyLarge, Modifier.fillMaxWidth(if (wide) 0.6f else 0.45f))
            SkeletonText(MaterialTheme.typography.bodyMedium, Modifier.fillMaxWidth(if (wide) 0.35f else 0.5f))
        }
    }
}

/** The area, or the kind of place. A stop also names its modes, so stops with one name differ. */
@Composable
internal fun Location.subtitle(): String {
    val modes = modes.filter { it.isTransit }.sortedBy { it.ordinal }.map { stringResource(it.shortLabel()) }.distinct()
    return listOfNotNull(area ?: stringResource(kindLabel()).takeIf { modes.isEmpty() }, *modes.toTypedArray()).joinToString(" · ")
}

internal fun Location.iconRes(): Int = when (kind) {
    LocationKind.STOP -> modes.minByOrNull { it.ordinal }?.icon() ?: R.drawable.ic_directions_bus
    LocationKind.ADDRESS -> R.drawable.ic_location_on
    LocationKind.PLACE -> R.drawable.ic_location_on
}

private fun Location.kindLabel(): Int = when (kind) {
    LocationKind.STOP -> R.string.search_kind_stop
    LocationKind.ADDRESS -> R.string.search_kind_address
    LocationKind.PLACE -> R.string.search_kind_place
}
