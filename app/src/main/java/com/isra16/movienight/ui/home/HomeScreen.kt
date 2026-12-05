package com.isra16.movienight.ui.home

import android.annotation.SuppressLint
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.viewmodel.compose.viewModel
import com.isra16.movienight.R
import com.isra16.movienight.auth.limitDisplayNameInput
import com.isra16.movienight.home.HomeViewModel
import com.isra16.movienight.home.LibraryState
import com.isra16.movienight.net.ADMIN_NO_BROWSER_MESSAGE
import com.isra16.movienight.net.DEFAULT_HOME_TAB
import com.isra16.movienight.net.HomeTab
import com.isra16.movienight.net.DriveAccount
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import com.isra16.movienight.ui.library.TapeFilters
import com.isra16.movienight.ui.library.TapeSort
import com.isra16.movienight.ui.library.LibraryListDivider
import com.isra16.movienight.ui.library.LibraryListPanel
import com.isra16.movienight.ui.library.LibraryRemovalRow
import com.isra16.movienight.ui.library.LibraryTapeRow
import com.isra16.movienight.ui.library.filterTapes
import com.isra16.movienight.net.LibraryItem
import com.isra16.movienight.net.LibrarySource
import com.isra16.movienight.net.MAX_SIMPLE_PUT_LABEL
import com.isra16.movienight.net.MSG_PICK_VIDEO_FROM_PHONE
import com.isra16.movienight.net.RecentRoomItem
import com.isra16.movienight.net.UPLOAD_VIDEO_EXTENSIONS
import com.isra16.movienight.net.UploadState
import com.isra16.movienight.net.driveRemovalIds
import com.isra16.movienight.net.homeTabAt
import com.isra16.movienight.net.isBusy
import com.isra16.movienight.net.recentRoomSubtitle
import com.isra16.movienight.net.recentRoomTitle
import com.isra16.movienight.net.shouldShowAdminAccess
import com.isra16.movienight.net.showHomeBottomBar
import com.isra16.movienight.net.showHomeHeader
import com.isra16.movienight.ui.auth.ErrorText
import com.isra16.movienight.ui.auth.GLASS_CARD_TINT_ALPHA
import com.isra16.movienight.ui.auth.GlassButton
import com.isra16.movienight.ui.auth.GlassContent
import com.isra16.movienight.ui.auth.GlassDialog
import com.isra16.movienight.ui.auth.GlassFieldGroup
import com.isra16.movienight.ui.auth.GlassLinkButton
import com.isra16.movienight.ui.auth.GlassPasswordField
import com.isra16.movienight.ui.auth.GlassPanel
import com.isra16.movienight.ui.auth.GlassTextField
import com.isra16.movienight.ui.common.AvatarImage
import com.isra16.movienight.ui.room.findActivity
import com.isra16.movienight.ui.theme.AuthTitleStyle
import com.isra16.movienight.ui.theme.LocalGlassColors
import com.isra16.movienight.ui.upload.KeepScreenOn
import com.isra16.movienight.ui.upload.rememberNotificationGate
import com.isra16.movienight.ui.upload.UploadStatusBody

/**
 * Pantalla principal, con una barra inferior de cuatro pestañas (Fase 8, paso 4): Salas (unirse por código o link),
 * Biblioteca (subir un video del teléfono y crear una sala con uno de la biblioteca), Subidas (estado de la subida en
 * curso) y Perfil (cuenta, modo oscuro, administración y cerrar sesión). Arriba de cada pestaña va la tarjeta de
 * encabezado. El estado (subida, biblioteca, ventanas) vive aquí y no cambia con la pestaña.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(
    email: String,
    isLoggingOut: Boolean,
    onLogout: () -> Unit,
    darkTheme: Boolean,
    onDarkThemeChange: (Boolean) -> Unit,
    onOpenRoom: (roomId: String) -> Unit,
    vm: HomeViewModel = viewModel(),
) {
    var selected by remember { mutableStateOf<LibraryItem?>(null) }
    var openedDrive by rememberSaveable { mutableStateOf(false) }
    var driveBrowserError by remember { mutableStateOf(false) }
    var tapeQuery by rememberSaveable { mutableStateOf("") }
    var tapeSource by rememberSaveable { mutableStateOf<LibrarySource?>(null) }
    var tapeSort by rememberSaveable { mutableStateOf(TapeSort.RECENT) }
    var selectingDriveRemoval by rememberSaveable(email) { mutableStateOf(false) }
    var markedDriveIds by rememberSaveable(email) { mutableStateOf(arrayListOf<String>()) }
    var confirmDriveRemoval by rememberSaveable(email) { mutableStateOf(false) }
    var showAddVideos by rememberSaveable { mutableStateOf(false) }
    var showDeviceOptions by rememberSaveable { mutableStateOf(false) }
    var showDriveSettings by rememberSaveable { mutableStateOf(false) }
    var confirmDriveChange by rememberSaveable { mutableStateOf(false) }
    val driveAvailable = DriveAuthorization(vm)
    val driveTabAvailable = DrivePickerTab(vm)
    var showUploadAndCreate by rememberSaveable { mutableStateOf(false) }

    if (confirmDriveChange) {
        GlassDialog(
            onDismissRequest = { confirmDriveChange = false },
            title = "¿Cambiar la cuenta de Google?",
            confirmButton = {
                GlassButton("Cambiar cuenta", busy = false, onClick = {
                    confirmDriveChange = false
                    vm.connectDrive(replace = true)
                })
            },
            dismissButton = {
                GlassLinkButton("Cancelar", enabled = true, onClick = { confirmDriveChange = false })
            },
        ) {
            Text("Se desconectará la cuenta actual al continuar. Si eliges otra cuenta, Mi Drive mostrará la biblioteca de esa cuenta.")
        }
    }

    // Selector de documentos del sistema (SAF): no pide permisos de almacenamiento, la persona le da
    // acceso a ESE archivo al elegirlo. "video/*" muestra solo videos; el tipo exacto se valida después.
    val pickVideo = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        vm.onVideoPicked(uri)
    }

    // Antes de abrir el selector, si hace falta, explica y pide el permiso de notificaciones (Android 13+, una sola vez).
    val askNotifications = rememberNotificationGate()

    // Acceso al panel de administración (Fase 6B): se pregunta al server al abrir la pantalla y cada vez
    // que se vuelve a ella (por ejemplo al salir de una sala), así un cambio de rol se nota.
    LaunchedEffect(Unit) { vm.refreshAdminAccess() }
    val context = LocalContext.current
    var adminError by remember { mutableStateOf<String?>(null) }

    // Mientras sube, la pantalla no se apaga: apagada, Android puede congelar la app y cortar la subida.
    val uploadState = vm.upload
    KeepScreenOn(uploadState.isBusy())

    // "Subir y crear sala": al terminar entra solo a la sala, pero únicamente si esta pantalla estaba a la
    // vista mientras se creaba. Si la persona se había ido a otra sala, no se la arrastra a esta: queda el
    // botón "Entrar a la sala" en la tarjeta.
    var previousUpload by remember { mutableStateOf(uploadState) }
    LaunchedEffect(uploadState) {
        val before = previousUpload
        previousUpload = uploadState
        val roomId = (uploadState as? UploadState.Done)?.roomId
        if (roomId != null && before is UploadState.Finishing) {
            vm.dismissUpload()
            onOpenRoom(roomId)
        }
    }

    // Pestaña elegida: se guarda como número para sobrevivir al giro (ver `homeTabAt`).
    var tabIndex by rememberSaveable { mutableStateOf(DEFAULT_HOME_TAB.ordinal) }
    val tab = homeTabAt(tabIndex)
    val headerImage = rememberHeaderImage()
    fun closeDriveRemoval() {
        selectingDriveRemoval = false
        markedDriveIds = arrayListOf()
        confirmDriveRemoval = false
    }
    BackHandler(tab == HomeTab.LIBRARY && selectingDriveRemoval && !confirmDriveRemoval) {
        closeDriveRemoval()
    }
    val removalIds = if (selectingDriveRemoval) {
        driveRemovalIds((vm.library as? LibraryState.Loaded)?.items.orEmpty(), markedDriveIds.toSet()).toSet()
    } else emptySet()
    if (confirmDriveRemoval) {
        GlassDialog(
            onDismissRequest = { confirmDriveRemoval = false },
            title = when (removalIds.size) {
                0 -> "Quitar videos de Mi Drive"
                1 -> "¿Quitar 1 video de Mi Drive?"
                else -> "¿Quitar ${removalIds.size} videos de Mi Drive?"
            },
            confirmButton = {
                GlassButton("Quitar", busy = false, enabled = removalIds.isNotEmpty() && !vm.driveBusy, onClick = {
                    vm.removeDriveVideos(removalIds)
                    closeDriveRemoval()
                })
            },
            dismissButton = {
                GlassLinkButton("Cancelar", enabled = true, onClick = { confirmDriveRemoval = false })
            },
        ) {
            Text("Se quitarán de la biblioteca de MovieNight. Los MP4 seguirán en Google Drive.")
        }
    }

    // "Mis salas": se refresca al mostrar la pestaña Salas y cada vez que Home vuelve al frente (al salir de una sala, al volver de
    // otra app): el ON_RESUME de la actividad, como en RoomFullscreen. El ViewModel no repite la comprobación de red si se hizo hace
    // menos de 30 s (la lista guardada sí se relee siempre, así una sala recién visitada aparece de inmediato).
    val lifecycleActivity = LocalContext.current.findActivity()
    LaunchedEffect(tab) { if (tab == HomeTab.ROOMS) vm.refreshRecentRooms() }
    DisposableEffect(lifecycleActivity, tab) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                if (tab == HomeTab.ROOMS) vm.refreshRecentRooms()
                if (openedDrive) {
                    openedDrive = false
                    vm.refresh()
                }
            }
        }
        lifecycleActivity?.lifecycle?.addObserver(observer)
        onDispose { lifecycleActivity?.lifecycle?.removeObserver(observer) }
    }

    // El avatar de la cuenta se vuelve a leer (`GET /auth/me`) cada vez que Home vuelve al frente; al abrirlo ya lo lee el ViewModel.
    DisposableEffect(lifecycleActivity) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) vm.refreshMyAvatar()
        }
        lifecycleActivity?.lifecycle?.addObserver(observer)
        onDispose { lifecycleActivity?.lifecycle?.removeObserver(observer) }
    }

    // Todo lo de Home va dentro de GlassContent: fija los colores del modo y, dentro de cada panel, GlassBarContent los cambia.
    GlassContent {
        // Arriba y a los lados lo respeta esta columna; abajo, la barra de pestañas se extiende bajo la barra del sistema
        // (sus propios insets) y, con el teclado abierto, el contenido sube con `imePadding` y la barra se esconde.
        Column(
            Modifier.fillMaxSize().windowInsetsPadding(
                WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
            ),
        ) {
            Box(Modifier.weight(1f).fillMaxWidth().imePadding(), contentAlignment = Alignment.TopCenter) {
                // `key(tab)`: cada pestaña tiene su propio desplazamiento, que empieza arriba.
                key(tab) {
                    LazyColumn(
                        modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(if (tab == HomeTab.LIBRARY) 0.dp else 12.dp),
                    ) {
                        // En Perfil no hay encabezado: su tarjeta ya muestra el avatar y el nombre y arranca arriba.
                        if (showHomeHeader(tab) && tab != HomeTab.LIBRARY) {
                            item(key = "home-header") {
                                HeaderCard(
                                    image = headerImage,
                                    avatarId = vm.myAvatarId,
                                    name = vm.displayName,
                                    onOpenProfile = { tabIndex = HomeTab.PROFILE.ordinal },
                                )
                            }
                        }
                        when (tab) {
                            HomeTab.ROOMS -> {
                                item { JoinCard(vm, onOpenRoom) }
                                item { MyRoomsCard(vm, onOpenRoom) }
                                if (uploadState.isBusy()) {
                                    item(key = "active-upload") {
                                        UploadsCard(uploadState, {}, vm::cancelUpload, vm::retryUpload, vm::dismissUpload, onOpenRoom)
                                    }
                                }
                            }
                            HomeTab.LIBRARY -> {
                                val catalog = vm.library
                                val account = (catalog as? LibraryState.Loaded)?.driveAccount
                                item {
                                    HomeGlassCard(modifier = Modifier.padding(bottom = 12.dp), padding = 14.dp, spacing = 6.dp) {
                                        val glass = LocalGlassColors.current
                                        FlowRow(
                                            Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            Text(
                                                "Biblioteca",
                                                modifier = Modifier.align(Alignment.CenterVertically),
                                                style = MaterialTheme.typography.titleLarge,
                                            )
                                            TextButton(
                                                onClick = { showAddVideos = true },
                                                enabled = !selectingDriveRemoval,
                                                modifier = Modifier.align(Alignment.CenterVertically),
                                                shape = RoundedCornerShape(12.dp),
                                                colors = ButtonDefaults.textButtonColors(
                                                    containerColor = glass.buttonFill,
                                                    contentColor = glass.buttonContent,
                                                ),
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                            ) {
                                                Icon(painterResource(R.drawable.ic_library_add), contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text("Agregar videos")
                                            }
                                        }
                                        TapeFilters(
                                            tapeQuery, { tapeQuery = it },
                                            tapeSource, { tapeSource = it },
                                            tapeSort, { tapeSort = it },
                                            showOrigins = !selectingDriveRemoval,
                                        )
                                        if (catalog is LibraryState.Loaded && catalog.driveStatus != null) {
                                            val driveStatus = when {
                                                catalog.driveStatus == "error" -> "Mi Drive no responde por ahora"
                                                catalog.driveStatus == "reconnect" -> "Mi Drive necesita reconexión"
                                                account?.connected == true -> "Mi Drive conectado"
                                                else -> "Mi Drive sin conectar"
                                            }
                                            Row(
                                                Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Text(driveStatus, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                                                TextButton(
                                                    onClick = { showDriveSettings = true },
                                                    enabled = !selectingDriveRemoval,
                                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                                ) {
                                                    Icon(painterResource(R.drawable.ic_library_settings), contentDescription = null, modifier = Modifier.size(16.dp))
                                                    Spacer(Modifier.width(6.dp))
                                                    Text("Gestionar", modifier = Modifier.clearAndSetSemantics { contentDescription = "Gestionar Mi Drive" })
                                                }
                                            }
                                        }
                                        if (vm.driveMessage != null || vm.driveError != null || driveBrowserError) {
                                            Column(Modifier.semantics { liveRegion = LiveRegionMode.Polite }) {
                                                vm.driveMessage?.let { Text(it) }
                                                vm.driveError?.let { ErrorText(it) }
                                                if (driveBrowserError) ErrorText("No se encontró un navegador para abrir Mi Drive.")
                                            }
                                        }
                                    }
                                }
                                val items = (catalog as? LibraryState.Loaded)?.items.orEmpty()
                                val visibleSource = if (selectingDriveRemoval) LibrarySource.DRIVE else tapeSource
                                val tapes = items.filterTapes(tapeQuery, visibleSource, tapeSort)
                                item(key = "library-catalog-header") {
                                    LibraryListPanel(roundTop = true, roundBottom = tapes.isEmpty()) {
                                        HomeListHeader(
                                            title = "Mis videos",
                                            refreshing = catalog is LibraryState.Loading,
                                            onRefresh = vm::refresh,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                                        ) {
                                            if (!selectingDriveRemoval && items.any { it.source == LibrarySource.DRIVE }) {
                                                IconButton(
                                                    enabled = !vm.driveBusy,
                                                    onClick = { selectingDriveRemoval = true },
                                                ) {
                                                    Icon(
                                                        painterResource(R.drawable.ic_library_trash),
                                                        contentDescription = "Quitar videos de Mi Drive",
                                                        modifier = Modifier.size(18.dp),
                                                        tint = MaterialTheme.colorScheme.error,
                                                    )
                                                }
                                            }
                                        }
                                        if (selectingDriveRemoval) {
                                            Text(
                                                "Selecciona los videos de Mi Drive que quieres quitar.",
                                                modifier = Modifier.padding(horizontal = 12.dp),
                                                style = MaterialTheme.typography.bodySmall,
                                            )
                                            FlowRow(
                                                Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                                                horizontalArrangement = Arrangement.End,
                                            ) {
                                                TextButton(onClick = ::closeDriveRemoval) { Text("Cancelar") }
                                                TextButton(
                                                    onClick = { confirmDriveRemoval = true },
                                                    enabled = removalIds.isNotEmpty() && !vm.driveBusy,
                                                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                                ) { Text("Quitar (${removalIds.size})") }
                                            }
                                        }
                                        if (tapes.isNotEmpty()) {
                                            LibraryListDivider()
                                        } else {
                                            Box(Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, bottom = 12.dp)) {
                                                when (catalog) {
                                                    LibraryState.Loading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                                                    is LibraryState.Error -> ErrorText(catalog.message)
                                                    is LibraryState.Loaded -> Text(
                                                        when {
                                                            catalog.items.isEmpty() -> "La biblioteca está vacía."
                                                            tapeQuery.isNotBlank() -> "No hay cintas que coincidan con la búsqueda."
                                                            else -> "No hay cintas de este origen."
                                                        },
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                                itemsIndexed(tapes, key = { _, tape -> tape.key }) { index, tape ->
                                    if (selectingDriveRemoval) {
                                        LibraryRemovalRow(
                                            item = tape,
                                            loadThumbnail = vm::driveThumbnail,
                                            last = index == tapes.lastIndex,
                                            checked = tape.id in markedDriveIds,
                                            enabled = !vm.driveBusy,
                                        ) { checked ->
                                            markedDriveIds = ArrayList(
                                                if (checked) markedDriveIds + tape.id else markedDriveIds - tape.id,
                                            )
                                        }
                                    } else {
                                        LibraryTapeRow(
                                            item = tape,
                                            loadThumbnail = vm::driveThumbnail,
                                            last = index == tapes.lastIndex,
                                            enabled = tape.source != LibrarySource.DRIVE || !vm.driveBusy,
                                        ) {
                                            vm.clearCreateRoomError()
                                            selected = tape
                                        }
                                    }
                                }
                                if (uploadState !is UploadState.Idle) item(key = "library-upload") {
                                    Box(Modifier.padding(top = 12.dp)) {
                                        UploadsCard(
                                            uploadState,
                                            { askNotifications { pickVideo.launch(arrayOf("video/*")) } },
                                            vm::cancelUpload, vm::retryUpload, vm::dismissUpload, onOpenRoom,
                                        )
                                    }
                                }
                            }
                            HomeTab.UPLOADS -> item {
                                UploadsCard(
                                    upload = uploadState,
                                    onPick = { askNotifications { pickVideo.launch(arrayOf("video/*")) } },
                                    onCancel = vm::cancelUpload,
                                    onRetry = vm::retryUpload,
                                    onDismiss = vm::dismissUpload,
                                    onOpenRoom = onOpenRoom,
                                )
                            }
                            HomeTab.PROFILE -> {
                                if (adminError != null) item { ErrorText(adminError) }
                                // `key`: el estado de los diálogos (rememberSaveable) no debe depender de la posición del item (con `adminError` cambia).
                                item(key = "profile") {
                                    ProfileSection(
                                        image = headerImage,
                                        email = email,
                                        displayName = vm.displayName,
                                        hasCustomName = vm.hasCustomName,
                                        onSaveName = vm::saveDisplayName,
                                        onResetName = vm::resetDisplayName,
                                        avatarId = vm.myAvatarId,
                                        avatarBusy = vm.isChangingAvatar,
                                        avatarError = vm.avatarError,
                                        onChooseAvatar = vm::chooseAvatar,
                                        onClearAvatarError = vm::clearAvatarError,
                                        isLoggingOut = isLoggingOut,
                                        onLogout = onLogout,
                                        darkTheme = darkTheme,
                                        onDarkThemeChange = onDarkThemeChange,
                                        showAdmin = shouldShowAdminAccess(vm.adminAccess),
                                        onOpenAdmin = {
                                            adminError = if (openInBrowser(context, vm.adminPanelLink)) null else ADMIN_NO_BROWSER_MESSAGE
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
            HomeBottomBar(selected = tab, onSelect = {
                if (it != HomeTab.LIBRARY) closeDriveRemoval()
                tabIndex = it.ordinal
            })
        }

        if (showDriveSettings) {
            val catalog = vm.library as? LibraryState.Loaded
            GlassDialog(
                onDismissRequest = { showDriveSettings = false },
                title = "Mi Drive",
                confirmButton = { GlassLinkButton("Cerrar", enabled = true, onClick = { showDriveSettings = false }) },
            ) {
                HomeDriveSettings(
                    status = catalog?.driveStatus,
                    account = catalog?.driveAccount,
                    available = driveAvailable,
                    busy = vm.driveBusy,
                    onConnect = {
                        showDriveSettings = false
                        vm.connectDrive(replace = false)
                    },
                    onChange = {
                        showDriveSettings = false
                        confirmDriveChange = true
                    },
                    onOpenBrowser = {
                        showDriveSettings = false
                        openedDrive = openInBrowser(context, vm.driveLibraryLink)
                        driveBrowserError = !openedDrive
                    },
                )
            }
        }
        if (showAddVideos) {
            val catalog = vm.library as? LibraryState.Loaded
            GlassDialog(
                onDismissRequest = { showAddVideos = false },
                title = "Agregar videos",
                confirmButton = { GlassLinkButton("Cerrar", enabled = true, onClick = { showAddVideos = false }) },
            ) {
                if (catalog?.driveStatus != null) {
                    GlassButton("Google Drive", busy = vm.driveBusy, enabled = !vm.driveBusy, onClick = {
                        showAddVideos = false
                        vm.pickDriveVideos(browserAvailable = driveTabAvailable, nativeAvailable = driveAvailable)
                    })
                }
                GlassButton("Dispositivo", busy = false, enabled = !uploadState.isBusy(), onClick = {
                    showAddVideos = false
                    showDeviceOptions = true
                })
            }
        }
        if (showDeviceOptions) {
            GlassDialog(
                onDismissRequest = { showDeviceOptions = false },
                title = "Subir desde el dispositivo",
                confirmButton = { GlassLinkButton("Cerrar", enabled = true, onClick = { showDeviceOptions = false }) },
            ) {
                val formats = UPLOAD_VIDEO_EXTENSIONS.joinToString(", ") { it.removePrefix(".").uppercase() }
                Text("$formats · hasta $MAX_SIMPLE_PUT_LABEL", style = MaterialTheme.typography.bodySmall)
                GlassButton("Subir y crear sala", busy = false, onClick = {
                    showDeviceOptions = false
                    showUploadAndCreate = true
                })
                GlassButton("Solo subir", busy = false, onClick = {
                    showDeviceOptions = false
                    askNotifications { pickVideo.launch(arrayOf("video/*")) }
                })
            }
        }

        // "Subir y crear sala": pide la contraseña (opcional) y recién después abre el selector de videos.
        if (showUploadAndCreate) {
            CreateRoomDialog(
                title = "Subir y crear sala",
                subtitle = "$MSG_PICK_VIDEO_FROM_PHONE Se sube a la biblioteca y se crea la sala.",
                confirmLabel = "Elegir video",
                busy = false,
                error = null,
                onDismiss = { showUploadAndCreate = false },
                onCreate = { password ->
                    showUploadAndCreate = false
                    // La contraseña se guarda recién cuando se abre el selector: si el cuadro de permiso se pierde
                    // (por ejemplo al girar el teléfono), no queda una contraseña pendiente para otra subida.
                    askNotifications {
                        vm.prepareUploadAndCreateRoom(password)
                        pickVideo.launch(arrayOf("video/*"))
                    }
                },
            )
        }

        selected?.let { item ->
            CreateRoomDialog(
                title = "Crear sala",
                subtitle = item.displayName + if (item.source == LibrarySource.DRIVE) {
                    "\nLos invitados admitidos podrán ver esta cinta privada en la sala."
                } else "",
                confirmLabel = "Crear sala",
                busy = vm.isCreatingRoom,
                error = vm.createRoomError,
                onDismiss = {
                    if (!vm.isCreatingRoom) {
                        vm.clearCreateRoomError()
                        selected = null
                    }
                },
                onCreate = { password ->
                    vm.createRoom(item, password) { roomId ->
                        selected = null
                        onOpenRoom(roomId)
                    }
                },
            )
        }
    }
}

/** Nombre (sin extensión) del recurso `res/drawable-nodpi/home_header.*` con la imagen del encabezado. Si no existe, el encabezado usa un degradado. */
private const val HOME_HEADER_IMAGE_NAME = "home_header"

private val HOME_HEADER_MIN_HEIGHT = 168.dp

/** Fondo del encabezado mientras no hay imagen (provisional): verdes y azules oscuros, para que el texto blanco se lea. */
private val HomeHeaderFallback = Brush.linearGradient(listOf(Color(0xFF1E5B52), Color(0xFF0B2A3A)))

/** Oscurece la parte de abajo del encabezado (con o sin imagen) para que el texto blanco se lea sobre cualquier foto. */
private val HomeHeaderScrim = Brush.verticalGradient(listOf(Color.Transparent, Color(0xA6000000)))

/**
 * Imagen del encabezado, o `null` si el archivo `home_header` no está en `res/drawable-nodpi`. Se busca por nombre a propósito:
 * así basta con copiar el archivo (por ejemplo `home_header.webp`) para que aparezca, sin tocar el código. Con R8 y
 * `shrinkResources` activados (hoy no lo están) habría que protegerlo con un `res/raw/keep.xml`.
 */
@SuppressLint("DiscouragedApi")
@Composable
private fun rememberHeaderImage(): Painter? {
    val context = LocalContext.current
    val id = remember(context) { context.resources.getIdentifier(HOME_HEADER_IMAGE_NAME, "drawable", context.packageName) }
    return if (id != 0) painterResource(id) else null
}

/**
 * Tarjeta de encabezado: imagen (o degradado) con el nombre y el lema abajo a la izquierda, y el avatar de la cuenta arriba a la
 * derecha, que lleva a la pestaña Perfil ([name] es el nombre efectivo; en blanco, se deja el icono de persona). El texto es siempre
 * blanco: va sobre la imagen oscurecida, no sobre el vidrio. El círculo visible mide 44 dp y su área de toque 48 dp, sin moverlo.
 */
@Composable
private fun HeaderCard(image: Painter?, avatarId: String?, name: String, onOpenProfile: () -> Unit) {
    val shape = RoundedCornerShape(HOME_CARD_CORNER)
    Box(
        Modifier
            .fillMaxWidth()
            .heightIn(min = HOME_HEADER_MIN_HEIGHT)
            .clip(shape)
            .background(HomeHeaderFallback)
            .border(1.dp, LocalGlassColors.current.panelBorder, shape),
    ) {
        if (image != null) {
            Image(image, contentDescription = null, modifier = Modifier.matchParentSize(), contentScale = ContentScale.Crop)
        }
        Box(Modifier.matchParentSize().background(HomeHeaderScrim))
        Column(Modifier.align(Alignment.BottomStart).padding(20.dp)) {
            // El título de las pantallas de entrada (Playfair Display, provisional hasta el paso 6).
            Text("MovieNight", style = AuthTitleStyle.copy(fontSize = 30.sp, lineHeight = 36.sp), color = Color.White)
            Text(stringResource(R.string.home_tagline), style = MaterialTheme.typography.bodyMedium, color = Color.White)
        }
        // Área de toque de 48 dp (12 dp de margen + 48 = el mismo lugar que 14 dp + 44) con el círculo visible de 44 dp dentro. El botón se
        // anuncia «Perfil» con rol de botón; lo que hay dentro (el nombre que lee AvatarImage) no se anuncia.
        Box(
            Modifier
                .align(Alignment.TopEnd)
                .padding(12.dp)
                .size(48.dp)
                .clip(CircleShape)
                .clickable(role = Role.Button, onClick = onOpenProfile)
                .semantics { contentDescription = "Perfil" },
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(Color(0x66FFFFFF))
                    .border(2.dp, Color.White, CircleShape)
                    .clearAndSetSemantics { },
                contentAlignment = Alignment.Center,
            ) {
                if (name.isBlank()) {
                    Icon(painterResource(R.drawable.ic_person), contentDescription = null, tint = Color.White, modifier = Modifier.size(26.dp))
                } else {
                    AvatarImage(avatarId, name, 40.dp)
                }
            }
        }
    }
}

private fun HomeTab.iconRes(): Int = when (this) {
    HomeTab.ROOMS -> R.drawable.ic_group
    HomeTab.LIBRARY -> R.drawable.ic_nav_library
    HomeTab.UPLOADS -> R.drawable.ic_upload
    HomeTab.PROFILE -> R.drawable.ic_person
}

/**
 * Barra de pestañas de vidrio: un [GlassPanel] sin esquinas ni márgenes, del ancho de la ventana, con el mismo tinte que las
 * tarjetas de Home (`HOME_TINT_ALPHA`) y la copia borrosa del fondo por dentro (Fase 8, paso 4j; antes era un tinte liso).
 * El panel incluye la franja bajo la barra del sistema, porque `NavigationBar` pone ahí su propio relleno. Se esconde con
 * el teclado abierto (`showHomeBottomBar`); el alto del teclado se lee solo aquí, para que al animarse no se recomponga
 * toda la pantalla. El texto va con los colores de dentro del panel (oscuros en el modo claro, blancos en el oscuro).
 */
@Composable
private fun HomeBottomBar(selected: HomeTab, onSelect: (HomeTab) -> Unit) {
    if (!showHomeBottomBar(WindowInsets.ime.getBottom(LocalDensity.current))) return
    val glass = LocalGlassColors.current
    GlassPanel(
        cornerRadius = 0.dp,
        contentPadding = 0.dp,
        spacing = 0.dp,
        tint = glass.panelTint.copy(alpha = HOME_TINT_ALPHA),
    ) {
        val ink = MaterialTheme.colorScheme.onSurface
        // Transparente: el vidrio lo dibuja el panel de afuera.
        NavigationBar(containerColor = Color.Transparent, contentColor = ink) {
            HomeTab.entries.forEach { tab ->
                NavigationBarItem(
                    selected = tab == selected,
                    onClick = { onSelect(tab) },
                    icon = { Icon(painterResource(tab.iconRes()), contentDescription = null) },
                    label = { Text(tab.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = ink,
                        selectedTextColor = ink,
                        indicatorColor = ink.copy(alpha = 0.14f),
                        unselectedIconColor = ink.copy(alpha = 0.7f),
                        unselectedTextColor = ink.copy(alpha = 0.7f),
                    ),
                )
            }
        }
    }
}

/** Fila de la pestaña Perfil: texto a la izquierda y, si hace falta, algo a la derecha; toda la fila es el botón (48 dp de alto como mínimo). */
@Composable
private fun ProfileRow(label: String, enabled: Boolean = true, onClick: () -> Unit, trailing: @Composable () -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge)
        trailing()
    }
}

private val PROFILE_COVER_MIN_HEIGHT = 200.dp

/**
 * Oscurecido de la portada de Perfil, más fuerte que el del encabezado porque el texto va al centro y no abajo: desde el 45 % de la
 * altura hacia abajo (donde quedan el nombre y el correo) nunca baja de 0x99 (60 %), así que el texto blanco pasa de 4,5:1 incluso
 * sobre una imagen blanca pura (medido, ver el mensaje del commit). Arriba es más suave, para que se vea la imagen.
 */
private val ProfileCoverScrim = Brush.verticalGradient(
    0f to Color(0x33000000),
    0.45f to Color(0x99000000),
    1f to Color(0xB3000000),
)

/** Tinta del lápiz sobre su círculo blanco (igual a `DarkBackground`, como la inicial del avatar en modo oscuro). */
private val ProfileCoverBadgeInk = Color(0xFF0E1511)

/**
 * Portada de la pestaña Perfil: la misma forma, imagen (o degradado), borde y fondo de respaldo que el encabezado de las otras
 * pestañas, con el avatar grande al centro, el nombre y el correo en blanco. Tocar el avatar abre el selector ([onChangeAvatar]).
 * El área táctil es el círculo completo; se anuncia «Cambiar avatar» como botón y el lápiz (solo una pista visual) no se anuncia aparte.
 */
@Composable
private fun ProfileCover(image: Painter?, avatarId: String?, displayName: String, email: String, onChangeAvatar: () -> Unit) {
    val shape = RoundedCornerShape(HOME_CARD_CORNER)
    Box(
        Modifier
            .fillMaxWidth()
            .heightIn(min = PROFILE_COVER_MIN_HEIGHT)
            .clip(shape)
            .background(HomeHeaderFallback)
            .border(1.dp, LocalGlassColors.current.panelBorder, shape),
    ) {
        if (image != null) {
            Image(image, contentDescription = null, modifier = Modifier.matchParentSize(), contentScale = ContentScale.Crop)
        }
        Box(Modifier.matchParentSize().background(ProfileCoverScrim))
        Column(
            Modifier.align(Alignment.Center).fillMaxWidth().padding(horizontal = 20.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Círculo de 92 dp: borde blanco de 2 dp y el avatar de 88 dp dentro. La capa de arriba es el botón (el ripple se ve sobre la imagen).
            Box(
                Modifier
                    .size(92.dp)
                    .clip(CircleShape)
                    .background(Color(0x66FFFFFF))
                    .border(2.dp, Color.White, CircleShape),
            ) {
                Box(Modifier.align(Alignment.Center).clearAndSetSemantics { }) { AvatarImage(avatarId, displayName, 88.dp) }
                Box(
                    Modifier
                        .align(Alignment.BottomEnd)
                        .padding(12.dp)
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(Color.White)
                        .clearAndSetSemantics { },
                    contentAlignment = Alignment.Center,
                ) {
                    // Glifo de texto (sin iconos nuevos); su tamaño no sigue la letra del sistema para que no se salga del círculo.
                    Text("✎", color = ProfileCoverBadgeInk, fontSize = with(LocalDensity.current) { 14.dp.toSp() })
                }
                Box(
                    Modifier
                        .matchParentSize()
                        .clickable(role = Role.Button, onClick = onChangeAvatar)
                        .semantics { contentDescription = "Cambiar avatar" },
                )
            }
            Text(
                displayName,
                style = MaterialTheme.typography.titleLarge,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 12.dp),
            )
            if (email.isNotBlank()) {
                Text(
                    email,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

/**
 * Pestaña Perfil: la portada (avatar, nombre y correo) y debajo tres tarjetas: «Cuenta» (cambiar avatar y editar nombre), «Preferencias»
 * (modo oscuro y, si corresponde, administración) y «Cerrar sesión». Aquí viven los diálogos de avatar y de nombre, para que los abran
 * la portada y las filas. Reemplaza a la antigua `ProfileCard`.
 */
@Composable
private fun ProfileSection(
    image: Painter?,
    email: String,
    displayName: String,
    hasCustomName: Boolean,
    onSaveName: (String) -> String?,
    onResetName: () -> Unit,
    avatarId: String?,
    avatarBusy: Boolean,
    avatarError: String?,
    onChooseAvatar: (id: String?, onSuccess: () -> Unit) -> Unit,
    onClearAvatarError: () -> Unit,
    isLoggingOut: Boolean,
    onLogout: () -> Unit,
    darkTheme: Boolean,
    onDarkThemeChange: (Boolean) -> Unit,
    showAdmin: Boolean,
    onOpenAdmin: () -> Unit,
) {
    var editingName by rememberSaveable { mutableStateOf(false) }
    var choosingAvatar by rememberSaveable { mutableStateOf(false) }

    fun openAvatarPicker() {
        onClearAvatarError()
        choosingAvatar = true
    }

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ProfileCover(image, avatarId, displayName, email, onChangeAvatar = ::openAvatarPicker)
        HomeGlassCard {
            Text("Cuenta", style = MaterialTheme.typography.titleLarge)
            ProfileRow("Cambiar avatar", onClick = ::openAvatarPicker)
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
            ProfileRow("Editar nombre", onClick = { editingName = true })
        }
        HomeGlassCard {
            Text("Preferencias", style = MaterialTheme.typography.titleLarge)
            ProfileRow("Modo oscuro", onClick = { onDarkThemeChange(!darkTheme) }) {
                Switch(checked = darkTheme, onCheckedChange = null)
            }
            if (showAdmin) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
                ProfileRow("Administración (abre el navegador)", onClick = onOpenAdmin)
            }
        }
        HomeGlassCard {
            ProfileRow(if (isLoggingOut) "Saliendo…" else "Cerrar sesión", enabled = !isLoggingOut, onClick = onLogout)
        }
    }
    if (choosingAvatar) {
        AvatarPickerDialog(
            currentId = avatarId,
            busy = avatarBusy,
            error = avatarError,
            onChoose = { id -> onChooseAvatar(id) { choosingAvatar = false } },
            onRemove = { onChooseAvatar(null) { choosingAvatar = false } },
            onDismiss = { choosingAvatar = false },
        )
    }
    if (editingName) {
        EditNameDialog(
            currentName = displayName,
            hasCustomName = hasCustomName,
            onSave = onSaveName,
            onReset = onResetName,
            onDismiss = { editingName = false },
        )
    }
}

/**
 * Ventana para cambiar el nombre que ven los demás en las salas. El nombre vive solo en este teléfono y no es único ni está protegido (otra
 * persona puede llamarse igual): la nota no promete más. Se aplica la próxima vez que se entra a una sala, no en vivo.
 */
@Composable
private fun EditNameDialog(
    currentName: String,
    hasCustomName: Boolean,
    onSave: (String) -> String?,
    onReset: () -> Unit,
    onDismiss: () -> Unit,
) {
    var text by rememberSaveable { mutableStateOf(currentName) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }

    fun save() {
        val result = onSave(text)
        if (result == null) onDismiss() else error = result
    }

    GlassDialog(
        onDismissRequest = onDismiss,
        title = "Editar nombre",
        confirmButton = { GlassButton("Guardar", busy = false, onClick = ::save, modifier = Modifier.width(150.dp)) },
        dismissButton = { GlassLinkButton("Cancelar", enabled = true, onClick = onDismiss) },
    ) {
        GlassFieldGroup {
            GlassTextField(
                value = text,
                onValueChange = {
                    text = limitDisplayNameInput(it)
                    error = null
                },
                label = "Nombre",
                error = error,
                imeAction = ImeAction.Done,
                onAction = ::save,
            )
        }
        Text(
            "Es el nombre que verán los demás en las salas. Se aplica la próxima vez que entres a una sala.",
            style = MaterialTheme.typography.bodyMedium,
        )
        if (hasCustomName) {
            GlassLinkButton(
                "Usar el nombre de mi correo",
                enabled = true,
                onClick = {
                    onReset()
                    onDismiss()
                },
            )
        }
    }
}

/** Pestaña Subidas (provisional): el estado de la subida en curso; sin ninguna, un aviso. Las subidas se inician desde Biblioteca. */
@Composable
private fun UploadsCard(
    upload: UploadState,
    onPick: () -> Unit,
    onCancel: () -> Unit,
    onRetry: () -> Unit,
    onDismiss: () -> Unit,
    onOpenRoom: (roomId: String) -> Unit,
) {
    HomeGlassCard {
        Text("Subidas", style = MaterialTheme.typography.titleLarge)
        UploadStatusBody(
            state = upload,
            idle = {
                Text(
                    "No hay subidas en curso. Para subir un video, ve a Biblioteca.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            onPick = onPick,
            onCancel = onCancel,
            onRetry = onRetry,
            onDismiss = onDismiss,
            onOpenRoom = onOpenRoom,
        )
    }
}

/**
 * Tarjeta de vidrio de Home: el [GlassPanel] de las pantallas de entrada, con el contenido alineado a la izquierda y más
 * compacto. [blurredCopy] en false deja solo tinte y borde (sin la copia borrosa trasladada); hoy ninguna tarjeta de Home lo
 * usa: todas llevan el vidrio completo (Fase 8, paso 4i). La barra de pestañas también lleva vidrio (paso 4j), pero con su propio panel.
 */
@Composable
private fun HomeGlassCard(
    modifier: Modifier = Modifier,
    blurredCopy: Boolean = true,
    padding: Dp = 16.dp,
    spacing: Dp = 8.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    GlassPanel(
        modifier = modifier,
        horizontalAlignment = Alignment.Start,
        contentPadding = padding,
        cornerRadius = HOME_CARD_CORNER,
        spacing = spacing,
        blurredCopy = blurredCopy,
        // Mismo color que el de la paleta (blanco en claro, oscuro en oscuro) pero más asentado: se ve menos de la foto detrás del texto.
        tint = LocalGlassColors.current.panelTint.copy(alpha = HOME_TINT_ALPHA),
        content = content,
    )
}

private val HOME_CARD_CORNER = 24.dp

/** Opacidad del tinte de las tarjetas de Home (antes 0,45 en claro y 0,55 en oscuro, los de la paleta). Provisional: se ajusta en el teléfono. */
private const val HOME_TINT_ALPHA = GLASS_CARD_TINT_ALPHA

@Composable
private fun JoinCard(vm: HomeViewModel, onOpenRoom: (String) -> Unit) {
    var code by rememberSaveable { mutableStateOf("") }
    val joinError = vm.joinError
    fun join() = vm.joinByCode(code, onOpenRoom)

    // La acción principal de la pantalla: el campo y el botón en una sola fila.
    HomeGlassCard {
        Text("Unirse a una sala", style = MaterialTheme.typography.titleLarge)
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Box(Modifier.weight(1f)) {
                GlassFieldGroup {
                    GlassTextField(
                        value = code,
                        onValueChange = {
                            code = it
                            vm.clearJoinError()
                        },
                        label = "Código o enlace",
                        error = joinError,
                        imeAction = ImeAction.Go,
                        onAction = { join() },
                    )
                }
            }
            GlassButton("Unirme", busy = false, onClick = ::join, modifier = Modifier.width(104.dp), enabled = code.isNotBlank())
        }
    }
}

/**
 * "Mis salas": las salas a las que la cuenta entró en este teléfono y que siguen existiendo (aunque estén vacías). La lista es
 * local (el servidor no tiene un endpoint de "mis salas") y cada sala se comprueba con `GET /api/room/<id>`; ver
 * [HomeViewModel.refreshRecentRooms]. Las filas salen de inmediato y una sala que ya no existe desaparece al terminar la comprobación.
 */
@Composable
private fun MyRoomsCard(vm: HomeViewModel, onOpenRoom: (String) -> Unit) {
    val rooms = vm.recentRooms
    // La hora se toma al cambiar la lista (o al volver a la pantalla): los "hace N min" se ponen al día con cada actualización.
    val now = remember(rooms) { System.currentTimeMillis() }
    HomeGlassCard {
        HomeListHeader("Mis salas", vm.isCheckingRecentRooms, onRefresh = { vm.refreshRecentRooms(force = true) })
        if (rooms.isEmpty()) {
            Text(
                "Aún no has entrado a ninguna sala. Usa un código o enlace para unirte.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            if (vm.recentRoomsOffline) {
                Text(
                    "Sin conexión: no se pudo comprobar si siguen activas.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Column(Modifier.fillMaxWidth()) {
                rooms.forEach { room ->
                    key(room.roomId) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
                        RecentRoomRow(
                            item = room,
                            nowMillis = now,
                            onOpen = { onOpenRoom(room.roomId) },
                            onForget = { vm.forgetRecentRoom(room.roomId) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeListHeader(
    title: String,
    refreshing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    trailingAction: @Composable () -> Unit = {},
) {
    Row(
        modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
        TextButton(onClick = onRefresh, enabled = !refreshing) {
            Icon(painterResource(R.drawable.ic_refresh), contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Actualizar")
        }
        trailingAction()
    }
}

/** Una sala de "Mis salas": toda la fila abre la sala (que pide la contraseña si hace falta); el menú ⋮ la quita de la lista. */
@Composable
private fun RecentRoomRow(item: RecentRoomItem, nowMillis: Long, onOpen: () -> Unit, onForget: () -> Unit) {
    var menuOpen by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(
            Modifier.weight(1f).heightIn(min = 56.dp).clickable(role = Role.Button, onClick = onOpen).padding(vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
        ) {
            Text(recentRoomTitle(item), style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                recentRoomSubtitle(item, nowMillis),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        // Área de toque de 48 dp; el glifo ⋮ es texto (la app no tiene un icono de menú en recursos).
        Box(
            Modifier
                .size(48.dp)
                .clip(CircleShape)
                .clickable(role = Role.Button, onClick = { menuOpen = true })
                .semantics { contentDescription = "Más opciones" },
            contentAlignment = Alignment.Center,
        ) {
            Text("⋮", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                DropdownMenuItem(
                    text = { Text("Quitar de la lista") },
                    onClick = {
                        menuOpen = false
                        onForget()
                    },
                )
            }
        }
    }
}

@Composable
private fun HomeDriveSettings(
    status: String?,
    account: DriveAccount?,
    available: Boolean,
    busy: Boolean,
    onConnect: () -> Unit,
    onChange: () -> Unit,
    onOpenBrowser: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        account?.email?.let { email ->
            Text(if (account.connected) "Cuenta conectada · $email" else "Cuenta anterior · $email")
        }
        when {
            status == "error" -> Text("Mi Drive no responde por ahora.")
            status == "reconnect" -> Text("Vuelve a conectar Google Drive para usar tus cintas.")
            account?.connected != true && account?.email == null -> Text("Conecta Google Drive para importar tus MP4.")
        }
        if (available && account?.androidPicker == true) {
            if (!account.connected) {
                val label = if (account.email == null) "Conectar Google Drive" else "Volver a conectar Google Drive"
                GlassButton(label, busy = busy, enabled = !busy, onClick = onConnect)
            }
            if (account.email != null) {
                GlassLinkButton("Cambiar cuenta", enabled = !busy && account.roomCount == 0, onClick = onChange)
                if (account.roomCount > 0) Text(
                    "Para cambiar de cuenta, cambia la cinta o cierra las salas que usan Mi Drive.",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
        GlassLinkButton("Gestionar Mi Drive en el navegador", enabled = !busy, onClick = onOpenBrowser)
    }
}

/**
 * Diálogo de la contraseña (opcional) de una sala nueva. Sirve para "Crear sala" con un video de la biblioteca
 * y para "Subir y crear sala" (donde el botón de confirmar abre el selector de videos).
 */
@Composable
private fun CreateRoomDialog(
    title: String,
    subtitle: String,
    confirmLabel: String,
    busy: Boolean,
    error: String?,
    onDismiss: () -> Unit,
    onCreate: (password: String) -> Unit,
) {
    var password by rememberSaveable { mutableStateOf("") }
    var showPassword by rememberSaveable { mutableStateOf(false) }

    GlassDialog(
        onDismissRequest = onDismiss,
        title = title,
        confirmButton = {
            // Mismo botón de cristal de la pantalla; mientras trabaja muestra el progreso y no se puede tocar.
            GlassButton(confirmLabel, busy = busy, onClick = { onCreate(password) }, modifier = Modifier.width(150.dp))
        },
        dismissButton = { GlassLinkButton("Cancelar", enabled = !busy, onClick = onDismiss) },
    ) {
        Text(subtitle, style = MaterialTheme.typography.bodyLarge, maxLines = 4, overflow = TextOverflow.Ellipsis)
        GlassFieldGroup {
            GlassPasswordField(
                label = "Contraseña (opcional)",
                value = password,
                onValueChange = { password = it },
                error = null,
                enabled = !busy,
                showPassword = showPassword,
                onToggleShow = { showPassword = !showPassword },
                imeAction = ImeAction.Done,
                onDone = { onCreate(password) },
            )
        }
        ErrorText(error)
    }
}
