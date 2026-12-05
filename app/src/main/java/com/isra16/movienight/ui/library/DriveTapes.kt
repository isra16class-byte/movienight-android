package com.isra16.movienight.ui.library

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.isra16.movienight.R
import com.isra16.movienight.net.LibraryItem
import com.isra16.movienight.net.LibrarySource
import com.isra16.movienight.ui.auth.GLASS_CARD_TINT_ALPHA
import com.isra16.movienight.ui.auth.GlassButton
import com.isra16.movienight.ui.auth.GlassFieldGroup
import com.isra16.movienight.ui.auth.GlassPanel
import com.isra16.movienight.ui.auth.GlassTextField
import com.isra16.movienight.ui.theme.LocalGlassColors
import java.text.Collator
import java.util.Locale

internal enum class TapeSort(val label: String) {
    RECENT("Más recientes"),
    TITLE("Nombre"),
}

internal fun List<LibraryItem>.filterTapes(query: String, source: LibrarySource?, sort: TapeSort): List<LibraryItem> {
    val search = query.trim()
    val tapes = filter { (source == null || it.source == source) && it.displayName.contains(search, ignoreCase = true) }
    return when (sort) {
        TapeSort.RECENT -> tapes.sortedByDescending { it.modifiedMillis }
        TapeSort.TITLE -> {
            val spanish = Collator.getInstance(Locale.forLanguageTag("es"))
            tapes.sortedWith { first, second -> spanish.compare(first.displayName, second.displayName) }
        }
    }
}

@Composable
internal fun TapeFilters(
    query: String,
    onQuery: (String) -> Unit,
    source: LibrarySource?,
    onSource: (LibrarySource?) -> Unit,
    sort: TapeSort,
    onSort: (TapeSort) -> Unit,
    showOrigins: Boolean = true,
) {
    var showSort by remember { mutableStateOf(false) }
    val glass = LocalGlassColors.current
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        GlassFieldGroup {
            GlassTextField(
                value = query,
                onValueChange = onQuery,
                label = "Buscar cintas",
                error = null,
                leadingIcon = {
                    Icon(painterResource(R.drawable.ic_library_search), contentDescription = null, modifier = Modifier.size(20.dp))
                },
                trailingIcon = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        VerticalDivider(modifier = Modifier.height(24.dp), color = glass.barDivider)
                        Box {
                            IconButton(onClick = { showSort = true }) {
                                Icon(
                                    painterResource(R.drawable.ic_library_sort),
                                    contentDescription = "Orden: ${sort.label}",
                                    modifier = Modifier.size(20.dp),
                                    tint = glass.buttonContent,
                                )
                            }
                            DropdownMenu(expanded = showSort, onDismissRequest = { showSort = false }) {
                                TapeSort.entries.forEach { option ->
                                    DropdownMenuItem(
                                        text = { Text(option.label, fontWeight = if (sort == option) FontWeight.SemiBold else FontWeight.Normal) },
                                        onClick = {
                                            onSort(option)
                                            showSort = false
                                        },
                                        modifier = Modifier.semantics { selected = sort == option },
                                    )
                                }
                            }
                        }
                    }
                },
            )
        }
        if (showOrigins) Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            for ((option, label) in tapeOrigins) {
                val isSelected = source == option
                FilterChip(
                    selected = isSelected,
                    onClick = { onSource(option) },
                    label = { Text(label, fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal) },
                    leadingIcon = if (isSelected) {
                        {
                            Icon(
                                painterResource(R.drawable.ic_library_check),
                                contentDescription = null,
                                modifier = Modifier.size(FilterChipDefaults.IconSize),
                            )
                        }
                    } else null,
                    shape = RoundedCornerShape(12.dp),
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = glass.barTint,
                        labelColor = glass.buttonContent,
                        selectedContainerColor = glass.buttonFill,
                        selectedLabelColor = glass.buttonContent,
                        selectedLeadingIconColor = glass.accent,
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = isSelected,
                        borderColor = glass.barBorder,
                        selectedBorderColor = glass.accent,
                    ),
                )
            }
        }
    }
}

private val tapeOrigins = listOf(null to "Todas", LibrarySource.DRIVE to "Mi Drive", LibrarySource.R2 to "R2", LibrarySource.LOCAL to "Disco")

@Composable
internal fun LibraryListPanel(
    roundTop: Boolean,
    roundBottom: Boolean,
    content: @Composable ColumnScope.() -> Unit,
) {
    val topRadius = if (roundTop) 24.dp else 0.dp
    val bottomRadius = if (roundBottom) 24.dp else 0.dp
    GlassPanel(
        horizontalAlignment = Alignment.Start,
        contentPadding = 0.dp,
        spacing = 0.dp,
        panelShape = RoundedCornerShape(topRadius, topRadius, bottomRadius, bottomRadius),
        showBorder = false,
        tint = LocalGlassColors.current.panelTint.copy(alpha = GLASS_CARD_TINT_ALPHA),
        content = content,
    )
}

@Composable
internal fun LibraryListDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(horizontal = 12.dp),
        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f),
    )
}

@Composable
internal fun LibraryTapeRow(
    item: LibraryItem,
    loadThumbnail: suspend (String) -> Bitmap?,
    last: Boolean,
    enabled: Boolean,
    onSelect: () -> Unit,
) {
    LibraryListPanel(roundTop = false, roundBottom = last) {
        BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)) {
            val actionFitsNextToTitle = maxWidth >= 270.dp && LocalDensity.current.fontScale <= 1.3f
            val createRoomButton: @Composable () -> Unit = {
                TextButton(
                    onClick = onSelect,
                    enabled = enabled && item.available,
                    modifier = Modifier.heightIn(min = 48.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                ) { Text("Crear sala") }
            }
            Row(
                Modifier.fillMaxWidth().heightIn(min = 48.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TapeThumbnail(item, loadThumbnail, Modifier.width(72.dp).height(40.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    TapeDescription(item)
                    if (!actionFitsNextToTitle) createRoomButton()
                }
                if (actionFitsNextToTitle) createRoomButton()
            }
        }
        if (!last) LibraryListDivider()
    }
}

@Composable
internal fun LibraryRemovalRow(
    item: LibraryItem,
    loadThumbnail: suspend (String) -> Bitmap?,
    last: Boolean,
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    LibraryListPanel(roundTop = false, roundBottom = last) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 56.dp)
                .toggleable(checked, enabled = enabled, role = Role.Checkbox, onValueChange = onCheckedChange)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Checkbox(checked = checked, onCheckedChange = null, enabled = enabled)
            TapeThumbnail(item, loadThumbnail, Modifier.width(72.dp).height(40.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                TapeDescription(item)
            }
        }
        if (!last) LibraryListDivider()
    }
}

@Composable
internal fun TapeCard(
    item: LibraryItem,
    action: String,
    loadThumbnail: suspend (String) -> Bitmap?,
    enabled: Boolean,
    onSelect: () -> Unit,
) {
    GlassPanel(
        horizontalAlignment = Alignment.Start,
        contentPadding = 12.dp,
        cornerRadius = 24.dp,
        tint = LocalGlassColors.current.panelTint.copy(alpha = GLASS_CARD_TINT_ALPHA),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TapeThumbnail(item, loadThumbnail, Modifier.width(96.dp).height(54.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                TapeDescription(item)
                GlassButton(
                    text = action,
                    busy = false,
                    onClick = onSelect,
                    modifier = Modifier.widthIn(max = 176.dp).heightIn(min = 48.dp),
                    enabled = enabled && item.available,
                    compact = true,
                )
            }
        }
    }
}

@Composable
private fun TapeThumbnail(item: LibraryItem, loadThumbnail: suspend (String) -> Bitmap?, modifier: Modifier) {
    val thumbnail by produceState<Bitmap?>(null, item.key, item.available, item.hasThumbnail) {
        value = null
        if (item.source == LibrarySource.DRIVE && item.available && item.hasThumbnail) value = loadThumbnail(item.id)
    }
    val frame = modifier.clip(RoundedCornerShape(8.dp))
    val bitmap = thumbnail
    if (bitmap != null) {
        Image(bitmap.asImageBitmap(), contentDescription = null, modifier = frame, contentScale = ContentScale.Crop)
    } else {
        Box(frame.background(TapeCover), contentAlignment = Alignment.Center) {
            Icon(painterResource(R.drawable.ic_nav_library), contentDescription = "Sin miniatura", tint = Color.White)
        }
    }
}

@Composable
private fun TapeDescription(item: LibraryItem) {
    Text(
        item.displayName,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
    )
    val origin = item.source?.label ?: "Biblioteca"
    val duration = item.durationMs?.takeIf { it > 0 }?.let(::driveDuration) ?: "Duración no disponible"
    Text("$origin · $duration", style = MaterialTheme.typography.bodySmall)
    if (!item.available) {
        Text("Cinta no disponible", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
    }
}

private val TapeCover = Brush.linearGradient(listOf(Color(0xFF2C2050), Color(0xFF793C67), Color(0xFFA85935)))

internal fun driveDuration(durationMs: Long): String {
    val seconds = durationMs / 1000
    val minutes = seconds / 60
    val remainder = (seconds % 60).toString().padStart(2, '0')
    if (minutes < 60) return "$minutes:$remainder"
    return "${minutes / 60}:${(minutes % 60).toString().padStart(2, '0')}:$remainder"
}
