package com.isra16.movienight.ui.room

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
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
import com.isra16.movienight.ui.auth.GLASS_CARD_TINT_ALPHA
import com.isra16.movienight.ui.auth.GlassButton
import com.isra16.movienight.ui.auth.GlassDialog
import com.isra16.movienight.ui.auth.GlassLinkButton
import com.isra16.movienight.ui.auth.GlassPanel
import com.isra16.movienight.ui.library.TapeFilters
import com.isra16.movienight.ui.library.TapeSort
import com.isra16.movienight.ui.library.TapeCard
import com.isra16.movienight.ui.library.filterTapes
import com.isra16.movienight.ui.theme.LocalGlassColors
import com.isra16.movienight.ui.upload.UploadStatusBody
import com.isra16.movienight.ui.upload.rememberNotificationGate


@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChangeVideoDialog(vm: RoomViewModel) {
    var confirming by remember { mutableStateOf<LibraryItem?>(null) }
    var query by rememberSaveable { mutableStateOf("") }
    var source by rememberSaveable { mutableStateOf<LibrarySource?>(null) }
    var sort by rememberSaveable { mutableStateOf(TapeSort.RECENT) }
    val pickVideo = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        vm.onVideoPicked(uri)
    }
    val askNotifications = rememberNotificationGate()
    val openPicker = { askNotifications { pickVideo.launch(arrayOf("video/*")) } }
    val upload = vm.upload
    val busy = upload.isBusy() || vm.isChangingVideo
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val sheetShape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)

    ModalBottomSheet(
        onDismissRequest = vm::hideChangeVideo,
        sheetState = sheetState,
        shape = sheetShape,
        containerColor = Color.Transparent,
        dragHandle = null,
    ) {
        GlassPanel(
            modifier = Modifier.fillMaxHeight(0.94f).imePadding(),
            contentPadding = 0.dp,
            spacing = 0.dp,
            panelShape = sheetShape,
            tint = LocalGlassColors.current.panelTint.copy(alpha = GLASS_CARD_TINT_ALPHA),
        ) {
            BottomSheetDefaults.DragHandle(color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.62f))
            Column(
                Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Cambiar cinta", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                    GlassButton(
                        text = if (upload.isBusy()) "Ocultar" else "Cerrar",
                        busy = false,
                        onClick = vm::hideChangeVideo,
                        modifier = Modifier.widthIn(max = 112.dp),
                        compact = true,
                    )
                }
                TapeFilters(query, { query = it }, source, { source = it }, sort, { sort = it })
                vm.changeVideoError?.let { ErrorText(it) }
                if (vm.isChangingVideo) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                        Text("Cambiando la cinta…")
                    }
                }
                LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    when (val library = vm.changeLibrary) {
                        LibraryState.Loading -> item {
                            Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator()
                            }
                        }
                        is LibraryState.Error -> item {
                            ErrorText(library.message)
                            TextButton(onClick = vm::loadChangeLibrary) { Text("Reintentar") }
                        }
                        is LibraryState.Loaded -> {
                            val tapes = library.items.filterTapes(query, source, sort)
                            if (tapes.isEmpty()) item {
                                Text(
                                    when {
                                        library.items.isEmpty() -> "La biblioteca está vacía."
                                        query.isNotBlank() -> "No hay cintas que coincidan con la búsqueda."
                                        else -> "No hay cintas de este origen."
                                    },
                                    modifier = Modifier.padding(vertical = 8.dp),
                                )
                            }
                            items(tapes, key = { it.key }) { item ->
                                TapeCard(item, "Usar en esta sala", vm::driveThumbnail, !busy) { confirming = item }
                            }
                            item { TextButton(onClick = vm::loadChangeLibrary) { Text("Actualizar biblioteca") } }
                        }
                    }
                    item {
                        Column(
                            Modifier.fillMaxWidth().padding(vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            UploadStatusBody(
                                state = upload,
                                idle = {
                                    Text(
                                        "$MSG_PICK_VIDEO_FROM_PHONE Máximo $MAX_SIMPLE_PUT_LABEL. Se sube y pasa a ser la cinta de la sala.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    GlassButton("Subir una cinta nueva", busy = false, onClick = openPicker, enabled = !vm.isChangingVideo)
                                },
                                onPick = openPicker,
                                onCancel = vm::cancelUpload,
                                onRetry = vm::retryUpload,
                                onDismiss = vm::dismissUpload,
                                uploadingHint = "Puedes usar otras apps, pero no salgas de la sala: la subida se cortaría.",
                            )
                        }
                    }
                }
                confirming?.let { item ->
                    GlassDialog(
                        onDismissRequest = { confirming = null },
                        title = "¿Cambiar la cinta?",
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
                        val sharing = if (item.source == LibrarySource.DRIVE) {
                            " Los invitados admitidos podrán ver esta cinta privada."
                        } else ""
                        Text("La sala pasará a «${item.displayName}» y quedará en pausa desde el inicio.$sharing")
                    }
                }
            }
        }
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
