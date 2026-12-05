package com.isra16.movienight.ui.library

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.isra16.movienight.net.LibraryItem
import com.isra16.movienight.net.LibrarySource
import java.text.Collator
import java.util.Locale

internal enum class DriveSort(val label: String) {
    RECENT("Más recientes"),
    TITLE("Nombre"),
}

internal fun List<LibraryItem>.driveTapes(query: String, sort: DriveSort): List<LibraryItem> {
    val tapes = filter { it.source == LibrarySource.DRIVE && it.displayName.contains(query.trim(), ignoreCase = true) }
    return when (sort) {
        DriveSort.RECENT -> tapes.sortedByDescending { it.modifiedMillis }
        DriveSort.TITLE -> {
            val spanish = Collator.getInstance(Locale.forLanguageTag("es"))
            tapes.sortedWith { first, second -> spanish.compare(first.displayName, second.displayName) }
        }
    }
}

@Composable
internal fun DriveFilters(query: String, onQuery: (String) -> Unit, sort: DriveSort, onSort: (DriveSort) -> Unit) {
    var showSort by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = query,
            onValueChange = onQuery,
            label = { Text("Buscar en Mi Drive") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Box(Modifier.align(Alignment.End)) {
            TextButton(onClick = { showSort = true }) { Text("Orden: ${sort.label}") }
            DropdownMenu(expanded = showSort, onDismissRequest = { showSort = false }) {
                DriveSort.entries.forEach { option ->
                    DropdownMenuItem(
                        text = { Text(option.label) },
                        onClick = {
                            onSort(option)
                            showSort = false
                        },
                    )
                }
            }
        }
    }
}

@Composable
internal fun DriveTapeCard(
    item: LibraryItem,
    action: String,
    loadThumbnail: suspend (String) -> Bitmap?,
    enabled: Boolean,
    onSelect: () -> Unit,
) {
    val thumbnail by produceState<Bitmap?>(null, item.id, item.available, item.hasThumbnail) {
        value = if (item.available && item.hasThumbnail) loadThumbnail(item.id) else null
    }
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.9f),
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(12.dp)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val bitmap = thumbnail
                val frame = Modifier.width(96.dp).height(60.dp).clip(RoundedCornerShape(8.dp))
                if (bitmap != null) {
                    Image(bitmap.asImageBitmap(), contentDescription = null, modifier = frame, contentScale = ContentScale.Crop)
                } else {
                    Box(frame.background(MaterialTheme.colorScheme.surface), contentAlignment = Alignment.Center) {
                        Text(
                            "Sin miniatura",
                            style = MaterialTheme.typography.labelSmall,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        item.displayName,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(item.durationMs?.let(::driveDuration) ?: "Duración no disponible", style = MaterialTheme.typography.bodySmall)
                    if (!item.available) Text("Cinta no disponible", style = MaterialTheme.typography.bodySmall)
                }
            }
            if (item.available) {
                TextButton(onClick = onSelect, enabled = enabled, modifier = Modifier.align(Alignment.End)) {
                    Text(action)
                }
            }
        }
    }
}

internal fun driveDuration(durationMs: Long): String {
    val seconds = durationMs / 1000
    val minutes = seconds / 60
    val remainder = (seconds % 60).toString().padStart(2, '0')
    if (minutes < 60) return "$minutes:$remainder"
    return "${minutes / 60}:${(minutes % 60).toString().padStart(2, '0')}:$remainder"
}