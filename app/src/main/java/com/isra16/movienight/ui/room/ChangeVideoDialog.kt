package com.isra16.movienight.ui.room

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.isra16.movienight.home.LibraryState
import com.isra16.movienight.net.LibraryItem
import com.isra16.movienight.net.MAX_SIMPLE_PUT_LABEL
import com.isra16.movienight.net.MSG_PICK_VIDEO_FROM_PHONE
import com.isra16.movienight.net.UploadState
import com.isra16.movienight.net.canCancel
import com.isra16.movienight.net.finishingLabel
import com.isra16.movienight.net.LibrarySource
import com.isra16.movienight.net.isBusy
import com.isra16.movienight.net.progressLabel
import com.isra16.movienight.room.RoomViewModel
import com.isra16.movienight.ui.auth.ErrorText
import com.isra16.movienight.ui.auth.GlassButton
import com.isra16.movienight.ui.auth.GlassDialog
import com.isra16.movienight.ui.auth.GlassLinkButton
import com.isra16.movienight.ui.library.DriveFilters
import com.isra16.movienight.ui.library.DriveSort
import com.isra16.movienight.ui.library.DriveTapeCard
import com.isra16.movienight.ui.library.driveTapes
import com.isra16.movienight.ui.upload.UploadStatusBody
import com.isra16.movienight.ui.upload.rememberNotificationGate

/**
 * "Cambiar video" (solo el host, Fase 4B): elegir uno de la biblioteca (pide confirmar, porque lo ven todos y
 * arranca desde el principio) o subir uno nuevo del teléfono, que al terminar pasa a ser el video de la sala.
 *
 * Una subida en curso se puede ocultar con "Ocultar": sigue, y [RoomUploadBanner] muestra cómo va.
 */
@Composable
fun ChangeVideoDialog(vm: RoomViewModel) {
    var confirming by remember { mutableStateOf<LibraryItem?>(null) }
    var driveQuery by rememberSaveable { mutableStateOf("") }
    var driveSort by rememberSaveable { mutableStateOf(DriveSort.RECENT) }
    val pickVideo = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        vm.onVideoPicked(uri)
    }
    val askNotifications = rememberNotificationGate()
    val upload = vm.upload
    val busy = upload.isBusy() || vm.isChangingVideo

    // Ventana de vidrio (Fase 8, paso 5f): misma lista con desplazamiento (alto máximo 440 dp) y mismos textos.
    GlassDialog(
        onDismissRequest = vm::hideChangeVideo,
        title = "Cambiar el video de la sala",
        confirmButton = {
            GlassButton(
                if (upload.isBusy()) "Ocultar" else "Cerrar",
                busy = false,
                onClick = vm::hideChangeVideo,
                modifier = Modifier.width(120.dp),
            )
        },
    ) {
        LazyColumn(
            modifier = Modifier.heightIn(max = 440.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                UploadStatusBody(
                    state = upload,
                    idle = {
                        Text(
                            "$MSG_PICK_VIDEO_FROM_PHONE Máximo $MAX_SIMPLE_PUT_LABEL. Se sube y pasa a ser el video de la sala.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        GlassButton(
                            "Subir uno nuevo",
                            busy = false,
                            onClick = { askNotifications { pickVideo.launch(arrayOf("video/*")) } },
                            enabled = !vm.isChangingVideo,
                        )
                    },
                    onPick = { askNotifications { pickVideo.launch(arrayOf("video/*")) } },
                    onCancel = vm::cancelUpload,
                    onRetry = vm::retryUpload,
                    onDismiss = vm::dismissUpload,
                    uploadingHint = "Puedes usar otras apps, pero no salgas de la sala: la subida se cortaría.",
                )
            }
            if (vm.isChangingVideo) {
                item {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                        Text("Cambiando el video de la sala…", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
            vm.changeVideoError?.let { message -> item { ErrorText(message) } }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "O elige uno de la biblioteca",
                            style = MaterialTheme.typography.titleSmall,
                            modifier = Modifier.weight(1f).padding(end = 8.dp),
                        )
                        GlassLinkButton(
                            "Actualizar",
                            enabled = vm.changeLibrary !is LibraryState.Loading,
                            onClick = vm::loadChangeLibrary,
                        )
                    }
                }
            }
            when (val library = vm.changeLibrary) {
                LibraryState.Loading -> item {
                    Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
                is LibraryState.Error -> item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        ErrorText(library.message)
                        GlassLinkButton("Reintentar", enabled = true, onClick = vm::loadChangeLibrary)
                    }
                }
                is LibraryState.Loaded -> if (library.items.isEmpty()) {
                    item {
                        Text(
                            "La biblioteca está vacía.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    if (library.items.any { it.source == LibrarySource.DRIVE }) {
                        item(key = "my-drive") {
                            Column {
                                Text("Mi Drive", style = MaterialTheme.typography.titleMedium)
                                DriveFilters(driveQuery, { driveQuery = it }, driveSort, { driveSort = it })
                            }
                        }
                        val tapes = library.items.driveTapes(driveQuery, driveSort)
                        if (tapes.isEmpty()) item { Text("No hay cintas que coincidan con la búsqueda.") }
                        items(tapes, key = { it.key }) { item ->
                            DriveTapeCard(item, "Usar en esta sala", vm::driveThumbnail, !busy) { confirming = item }
                        }
                    }
                    val otherItems = library.items.filter { it.source != LibrarySource.DRIVE }
                    otherItems.groupBy { it.source }.forEach { (source, tapes) ->
                        if (source != null) item(key = source.wire) {
                            Text(source.label, style = MaterialTheme.typography.titleMedium)
                        }
                        items(tapes, key = { it.key }) { item ->
                            LibraryRow(item, enabled = !busy && item.available) { confirming = item }
                        }
                    }
                }
            }
        }
    }

    confirming?.let { item ->
        GlassDialog(
            onDismissRequest = { confirming = null },
            title = "¿Cambiar el video?",
            confirmButton = {
                GlassButton(
                    "Cambiar",
                    busy = false,
                    onClick = {
                        confirming = null
                        vm.changeVideoTo(item)
                    },
                    modifier = Modifier.width(120.dp),
                )
            },
            dismissButton = { GlassLinkButton("Cancelar", enabled = true, onClick = { confirming = null }) },
        ) {
            Text(
                "La sala pasará a «${item.displayName}» y empezará en pausa." +
                    if (item.source == LibrarySource.DRIVE) " Los invitados admitidos podrán ver esta cinta privada."
                    else " Todos verán el cambio.",
                style = MaterialTheme.typography.bodyLarge,
            )
        }
    }
}

@Composable
private fun LibraryRow(item: LibraryItem, enabled: Boolean, onClick: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            item.displayName,
            style = MaterialTheme.typography.bodyLarge,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            item.details,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * Franja de arriba de la sala con el avance de una subida (o su fallo) mientras el cuadro "Cambiar video" está
 * oculto. No muestra nada si no hay subida, ni cuando terminó bien (eso ya lo dice el chat de la sala).
 */
@Composable
fun RoomUploadBanner(vm: RoomViewModel) {
    if (vm.showChangeVideo) return
    val state = vm.upload
    val text = when (state) {
        is UploadState.Preparing -> "Preparando la subida…"
        is UploadState.Uploading -> "Subiendo ${state.fileName} · " + progressLabel(state.sentBytes, state.totalBytes)
        is UploadState.Finishing -> finishingLabel(state.goal)
        is UploadState.Failed -> "No se pudo cambiar el video: ${state.message}"
        else -> return
    }
    // Barra de vidrio (Fase 8, paso 5a), como la cabecera de la sala.
    RoomGlassBar(contentPadding = 4.dp, flat = true) {
        Row(
            Modifier.fillMaxWidth().padding(start = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text,
                modifier = Modifier.weight(1f).padding(vertical = 8.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
            when {
                // Quien ya no es host no puede abrir el cuadro: solo cortar o cerrar el aviso.
                vm.isHost -> TextButton(onClick = vm::openChangeVideo) { Text("Ver") }
                state.canCancel() -> TextButton(onClick = vm::cancelUpload) { Text("Cancelar") }
                !state.isBusy() -> TextButton(onClick = vm::dismissUpload) { Text("Cerrar") }
            }
        }
    }
}
