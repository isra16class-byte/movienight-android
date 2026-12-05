package com.isra16.movienight.home

import android.app.Application
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.isra16.movienight.MovieNightApp
import com.isra16.movienight.auth.SessionState
import com.isra16.movienight.auth.displayNameError
import com.isra16.movienight.auth.effectiveUsername
import com.isra16.movienight.net.ADMIN_PROBE_PATH
import com.isra16.movienight.net.AdminAccess
import com.isra16.movienight.net.CREATE_ROOM_FROM_UPLOAD_PATH
import com.isra16.movienight.net.CreateRoomResult
import com.isra16.movienight.net.DriveAccount
import com.isra16.movienight.net.LibraryItem
import com.isra16.movienight.net.LibrarySource
import com.isra16.movienight.net.parseLibraryCatalog
import com.isra16.movienight.net.MovieNightApi
import com.isra16.movienight.net.UploadFlow
import com.isra16.movienight.net.UploadGoal
import com.isra16.movienight.net.UploadState
import com.isra16.movienight.net.adminAccessFrom
import com.isra16.movienight.net.adminPanelUrl
import com.isra16.movienight.net.applyRoomCheck
import com.isra16.movienight.net.MSG_WRONG_SERVER_ADDRESS
import com.isra16.movienight.net.RECENT_ROOMS_CHECK_INTERVAL_MS
import com.isra16.movienight.net.RECENT_ROOMS_PARALLEL_CHECKS
import com.isra16.movienight.net.RecentRoomItem
import com.isra16.movienight.net.RoomCheckStatus
import com.isra16.movienight.net.apiErrorMessage
import com.isra16.movienight.net.avatarChangeMessage
import com.isra16.movienight.net.avatarIdFromMe
import com.isra16.movienight.net.createRoomBody
import com.isra16.movienight.net.driveRemovalIds
import com.isra16.movienight.net.extractRoomId
import com.isra16.movienight.net.interpretCreateRoom
import com.isra16.movienight.net.isBusy
import com.isra16.movienight.net.isSessionExpired
import com.isra16.movienight.net.mergeAdminAccess
import com.isra16.movienight.net.parseJsonObject
import com.isra16.movienight.net.parseLibrary
import com.isra16.movienight.net.roomCheckFailedByNetwork
import com.isra16.movienight.net.roomCheckStatus
import com.isra16.movienight.net.removeDriveSelection
import com.isra16.movienight.net.serverErrorMessage
import com.isra16.movienight.net.toFollowUp
import com.isra16.movienight.net.toItem
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject

private const val MSG_NAME_NOT_SAVED = "No se pudo guardar. Inténtalo de nuevo."

internal sealed interface DrivePrompt {
    class Connect(val serverClientId: String) : DrivePrompt
    class Pick(val email: String) : DrivePrompt
}

private const val DRIVE_TAB_OPERATION = "driveTabOperation"
private val driveTabKey = Regex("[A-Za-z0-9_-]{43}")
private val driveTabTicketPattern = Regex("[a-f0-9]{64}")

private const val DRIVE_ANDROID_UNAVAILABLE = "Google Drive no pudo abrirse en la app. Puedes gestionarlo en el navegador."

/** Estado de la lista de la biblioteca. */
sealed interface LibraryState {
    data object Loading : LibraryState
    data class Error(val message: String) : LibraryState
    data class Loaded(
        val items: List<LibraryItem>,
        val driveStatus: String? = null,
        val driveAccount: DriveAccount? = null,
    ) : LibraryState
}

/**
 * Lee la biblioteca combinada. En servidores anteriores consulta `GET /api/uploads`. La usan Inicio y Cambiar video.
 * Si el servidor contesta 401 llama a [onSessionExpired].
 */
suspend fun fetchLibrary(api: MovieNightApi, baseUrl: String, onSessionExpired: suspend () -> Unit): LibraryState {
    val combined = api.get(baseUrl, "/api/library")
    val legacy = combined.code == 404
    val result = if (legacy) api.get(baseUrl, "/api/uploads") else combined
    if (isSessionExpired(result.code)) onSessionExpired()
    return if (result.code == 200) {
        val library = if (legacy) {
            parseLibrary(result.body)?.let { LibraryState.Loaded(it) }
        } else {
            parseLibraryCatalog(result.body)?.let { LibraryState.Loaded(it.items, it.driveStatus, it.driveAccount) }
        }
        library ?: LibraryState.Error(MSG_WRONG_SERVER_ADDRESS)
    } else {
        LibraryState.Error(apiErrorMessage(result.code, serverErrorMessage(result.body)))
    }
}

/**
 * Pantalla principal: biblioteca compartida y Mi Drive, subir un video del teléfono a la
 * biblioteca (URL prefirmada de R2, Fase 4A), crear una sala con un video de la biblioteca
 * (`POST /create-room-from-upload`), subir un video y crear la sala en un solo paso (Fase 4B) y unirse a
 * una sala por código o link.
 *
 * **La subida y la app en segundo plano (Fases 4A y 6C):** la subida ([UploadFlow]) es una corrutina de
 * este ViewModel. Sobrevive a rotar la pantalla y a entrar a una sala (esta pantalla sigue en la pila), y se
 * cancela sola al cerrar sesión o al cerrar la app desde recientes (el ViewModel muere). Al pasar la app a
 * segundo plano NO se pausa ni se cancela. Sin más, Android corta la red de una app en segundo plano ("Se
 * cortó la conexión"), así que mientras hay una subida en marcha un servicio en primer plano
 * ([com.isra16.movienight.notify.UploadKeepAlive]) mantiene vivo el proceso y muestra una notificación de
 * avance; cuando termina o falla, un aviso local lo cuenta si la app no se está viendo. Si el sistema aun así
 * mata el proceso, la subida se pierde y se empieza de nuevo: un PUT simple cortado no deja ningún objeto en
 * el bucket, así que no queda basura. La pantalla se mantiene encendida mientras sube.
 *
 * Sin sesión válida el server contesta 401; en ese caso se le pide al `SessionManager` que vuelva a
 * consultar `/auth/me`, que pasa el estado a "sin sesión" y la raíz de la app muestra el login.
 */
class HomeViewModel(app: Application, private val savedState: SavedStateHandle) : AndroidViewModel(app) {

    private val container = (app as MovieNightApp).container
    private val api = container.api
    private val baseUrl = container.baseUrl

    var library by mutableStateOf<LibraryState>(LibraryState.Loading)
        private set

    var isCreatingRoom by mutableStateOf(false)
        private set
    var createRoomError by mutableStateOf<String?>(null)
        private set
    var joinError by mutableStateOf<String?>(null)
        private set

    // --- Acceso al panel de administración (Fase 6B) ------------------------------------------------

    /**
     * Si la cuenta es admin. El server no lo dice en `/auth/me`: se averigua con un GET de solo lectura
     * ([ADMIN_PROBE_PATH]). Empieza en [AdminAccess.UNKNOWN] (sin botón) y muere con este ViewModel al
     * cerrar sesión, así que una cuenta nueva nunca hereda el acceso de la anterior.
     */
    var adminAccess by mutableStateOf(AdminAccess.UNKNOWN)
        private set

    /** Link del panel web (`/admin.html`), que se abre en el navegador del teléfono. */
    val adminPanelLink: String
        get() = adminPanelUrl(baseUrl)

    val driveLibraryLink: String get() = "$baseUrl/library.html"

    private val driveApi = container.driveAndroid
    private var driveConnectionState: String? = null
    private var activeDrivePrompt: DrivePrompt? = null
    private var replacingDrive = false
    internal var drivePrompt by mutableStateOf<DrivePrompt?>(null)
        private set
    internal val drivePickerTabUrl: String get() = "$baseUrl/android/drive-picker"
    private var preferDriveTab = false
    private var nativeDriveAvailable = true
    private var connectForSelection = false
    internal var driveTabTicket by mutableStateOf<String?>(null)
        private set
    private var readingDriveTabResult = false
    var driveBusy by mutableStateOf(savedState.get<String>(DRIVE_TAB_OPERATION) != null)
        private set
    var driveMessage by mutableStateOf<String?>(null)
        private set
    var driveError by mutableStateOf<String?>(null)
        private set

    suspend fun driveThumbnail(id: String) = driveApi.thumbnail(id)

    fun connectDrive(replace: Boolean) {
        if (driveBusy) return
        beginDriveAction()
        requestDriveConnection(replace)
    }

    private fun requestDriveConnection(replace: Boolean = false) {
        replacingDrive = replace
        viewModelScope.launch {
            val result = driveApi.start(replace)
            val body = parseJsonObject(result.body)
            val state = body?.optString("state")?.takeIf(String::isNotBlank)
            val clientId = body?.optString("serverClientId")?.takeIf(String::isNotBlank)
            if (result.code != 200 || state == null || clientId == null) {
                endDriveAction(error = driveResultError(result))
                if (replace) refresh()
            } else {
                driveConnectionState = state
                drivePrompt = DrivePrompt.Connect(clientId)
            }
        }
    }

    internal fun pickDriveVideos(browserAvailable: Boolean, nativeAvailable: Boolean) {
        if (driveBusy) return
        beginDriveAction()
        preferDriveTab = browserAvailable
        nativeDriveAvailable = nativeAvailable
        if (preferDriveTab) openDriveTab() else openNativeDrivePicker()
    }

    private fun openDriveTab(afterConnect: Boolean = false) {
        viewModelScope.launch {
            val result = driveApi.startPickerTab()
            val body = parseJsonObject(result.body)
            val operation = body?.optString("operation")?.takeIf(driveTabKey::matches)
            val ticket = body?.optString("ticket")?.takeIf(driveTabTicketPattern::matches)
            when {
                result.code == 200 && operation != null && ticket != null -> {
                    savedState[DRIVE_TAB_OPERATION] = operation
                    driveTabTicket = ticket
                }
                isSessionExpired(result.code) -> endDriveAction(error = driveResultError(result))
                body?.optString("code") == "DRIVE_RECONNECT" && !afterConnect -> connectToSelectVideos()
                body?.optString("code") == "DRIVE_RECONNECT" -> endDriveAction(error = driveResultError(result))
                else -> openNativeDrivePicker()
            }
        }
    }

    private fun openNativeDrivePicker() {
        preferDriveTab = false
        if (!nativeDriveAvailable) {
            endDriveAction(error = DRIVE_ANDROID_UNAVAILABLE)
            return
        }
        viewModelScope.launch {
            val latest = fetchLibrary(api, baseUrl) { container.session.refresh() }
            library = latest
            val account = (latest as? LibraryState.Loaded)?.driveAccount
            val email = account?.email
            when {
                account?.androidPicker != true -> endDriveAction(error = DRIVE_ANDROID_UNAVAILABLE)
                account.connected && !email.isNullOrBlank() -> drivePrompt = DrivePrompt.Pick(email)
                else -> connectToSelectVideos()
            }
        }
    }

    private fun connectToSelectVideos() {
        if (!nativeDriveAvailable || connectForSelection) {
            endDriveAction(error = "Vuelve a conectar Google Drive desde Gestionar Mi Drive.")
            refresh()
            return
        }
        connectForSelection = true
        requestDriveConnection()
    }

    internal fun takeDriveTabTicket(ticket: String): Boolean {
        if (driveTabTicket != ticket) return false
        driveTabTicket = null
        return true
    }

    internal fun driveTabReturned(closed: Boolean) {
        val operation = savedState.get<String>(DRIVE_TAB_OPERATION) ?: return
        if (readingDriveTabResult) return
        readingDriveTabResult = true
        viewModelScope.launch {
            val result = withTimeoutOrNull(120_000) {
                var result = driveApi.pickerTabResult(operation, closed)
                while (parseJsonObject(result.body)?.optString("status") == "importing") {
                    delay(1_000)
                    result = driveApi.pickerTabResult(operation, closed)
                }
                result
            }
            savedState.remove<String>(DRIVE_TAB_OPERATION)
            readingDriveTabResult = false
            val body = result?.let { parseJsonObject(it.body) }
            when (body?.optString("status")) {
                "completed" -> showTabImportResult(body)
                "cancelled", "picking", "loading", "open" -> endDriveAction(message = "Selección cancelada.")
                "starting", "failed" -> openNativeDrivePicker()
                "reconnect" -> connectToSelectVideos()
                else -> {
                    val error = if (result != null && isSessionExpired(result.code)) driveResultError(result)
                    else "No se pudo confirmar el resultado del selector. Actualiza Mis videos."
                    endDriveAction(error = error)
                    refresh()
                }
            }
        }
    }

    private fun showTabImportResult(result: JSONObject) {
        val added = result.optInt("added")
        val existing = result.optInt("existing")
        val failed = result.optInt("failed")
        if (added + existing == 0 && result.optBoolean("reconnect")) {
            connectToSelectVideos()
            return
        }
        val message = listOfNotNull(
            added.takeIf { it > 0 }?.let { if (it == 1) "Se agregó 1 video." else "Se agregaron $it videos." },
            existing.takeIf { it > 0 }?.let { "Ya estaban en Mi Drive: $it." },
        ).joinToString(" ").ifEmpty { null }
        val error = when {
            result.optBoolean("reconnect") -> "Vuelve a conectar Google Drive para agregar los videos pendientes."
            result.optBoolean("changed") -> "Una cinta cambió en Drive. Puedes confirmar su nueva versión en el navegador."
            failed > 0 -> "Videos que no se pudieron agregar: $failed."
            else -> null
        }
        endDriveAction(message, error)
        refresh()
    }

    internal fun takeDrivePrompt(prompt: DrivePrompt): Boolean {
        if (drivePrompt !== prompt) return false
        activeDrivePrompt = prompt
        drivePrompt = null
        return true
    }

    internal fun stopDrivePrompt(unavailable: Boolean) {
        if (activeDrivePrompt == null) return
        val refreshConnection = replacingDrive
        if (unavailable) endDriveAction(error = DRIVE_ANDROID_UNAVAILABLE)
        else endDriveAction(message = "Operación cancelada.")
        if (refreshConnection) refresh()
    }

    internal fun finishDrivePrompt(code: String?, token: String?, ids: List<String>) {
        val prompt = activeDrivePrompt ?: return
        val state = driveConnectionState
        activeDrivePrompt = null
        driveConnectionState = null
        when (prompt) {
            is DrivePrompt.Connect -> viewModelScope.launch {
                if (code.isNullOrBlank() || state == null) {
                    endDriveAction(error = DRIVE_ANDROID_UNAVAILABLE)
                } else {
                    val result = driveApi.complete(state, code)
                    if (result.code == 200 && connectForSelection) {
                        if (preferDriveTab) openDriveTab(afterConnect = true) else openNativeDrivePicker()
                        return@launch
                    }
                    if (result.code == 200) endDriveAction(message = "Google Drive conectado.")
                    else endDriveAction(error = driveResultError(result))
                }
                refresh()
            }
            is DrivePrompt.Pick -> when {
                ids.isEmpty() -> endDriveAction(message = "No se seleccionaron videos.")
                token.isNullOrBlank() -> endDriveAction(error = DRIVE_ANDROID_UNAVAILABLE)
                else -> viewModelScope.launch { importDriveVideos(token, ids) }
            }
        }
    }

    private suspend fun importDriveVideos(token: String, ids: List<String>) {
        var added = 0
        var existing = 0
        var error: String? = null
        for (batch in ids.chunked(5)) {
            val result = driveApi.import(token, batch)
            val body = parseJsonObject(result.body)
            val items = body?.optJSONArray("items")
            if (result.code != 200 || items == null) {
                error = driveResultError(result)
                break
            }
            for (index in 0 until items.length()) {
                if (items.optJSONObject(index)?.optBoolean("added") == true) added++ else existing++
            }
            val fileError = body.optJSONArray("errors")?.optJSONObject(0)
            if (error == null && fileError != null) {
                error = if (fileError.optString("code") == "DRIVE_CONFIRM_REVISION") {
                    "Una cinta cambió en Drive. Puedes confirmar su nueva versión en el navegador."
                } else fileError.optString("message")
            }
        }
        val message = when {
            added > 0 -> if (added == 1) "Se agregó 1 video." else "Se agregaron $added videos."
            existing > 0 -> if (existing == 1) "La cinta ya estaba en Mi Drive." else "Las cintas ya estaban en Mi Drive."
            else -> null
        }
        endDriveAction(message = message, error = error)
        refresh()
    }

    internal fun removeDriveVideos(selectedIds: Set<String>) {
        if (driveBusy) return
        val items = (library as? LibraryState.Loaded)?.items.orEmpty()
        val ids = driveRemovalIds(items, selectedIds)
        if (ids.isEmpty()) return
        beginDriveAction()
        driveMessage = "Quitando videos de Mi Drive…"
        viewModelScope.launch {
            val result = removeDriveSelection(ids, driveApi::remove)
            if (result.sessionExpired) container.session.refresh()
            val message = when (result.removed) {
                0 -> null
                1 -> "Se quitó 1 video de Mi Drive."
                else -> "Se quitaron ${result.removed} videos de Mi Drive."
            }
            val error = buildList {
                when (result.inUse) {
                    0 -> Unit
                    1 -> add("1 video está en uso en una sala. Cambia la cinta o cierra la sala antes de quitarlo.")
                    else -> add("${result.inUse} videos están en uso en salas. Cambia las cintas o cierra esas salas antes de quitarlos.")
                }
                if (result.sessionExpired) add("Tu sesión venció.")
                else if (result.unconfirmed > 0) {
                    add("Videos que no se pudieron confirmar como quitados: ${result.unconfirmed}.")
                }
            }.joinToString(" ").ifEmpty { null }
            endDriveAction(message = message, error = error)
            refresh()
        }
    }

    private fun beginDriveAction() {
        driveBusy = true
        driveError = null
        driveMessage = null
    }

    private fun endDriveAction(message: String? = null, error: String? = null) {
        drivePrompt = null
        activeDrivePrompt = null
        driveConnectionState = null
        replacingDrive = false
        connectForSelection = false
        driveTabTicket = null
        driveBusy = false
        driveMessage = message
        driveError = error
    }

    private suspend fun driveResultError(result: MovieNightApi.Result): String {
        if (isSessionExpired(result.code)) container.session.refresh()
        return if (result.code == 404) DRIVE_ANDROID_UNAVAILABLE
        else apiErrorMessage(result.code, serverErrorMessage(result.body))
    }

    /** Vuelve a preguntar si la cuenta es admin. Una respuesta dudosa (sin red, 5xx) no cambia lo ya sabido. */
    fun refreshAdminAccess() {
        viewModelScope.launch {
            val result = api.get(baseUrl, ADMIN_PROBE_PATH)
            adminAccess = mergeAdminAccess(adminAccess, adminAccessFrom(result.code, result.body))
        }
    }

    // --- Mis salas (Home > Salas) --------------------------------------------------------------------

    /** Las salas a las que la cuenta entró en este teléfono y que siguen existiendo (o no se pudo comprobar), de la más reciente a la más antigua. */
    var recentRooms by mutableStateOf<List<RecentRoomItem>>(emptyList())
        private set

    /** Alguna comprobación falló por falta de red: la lista se ve, pero no se sabe si las salas siguen activas. */
    var recentRoomsOffline by mutableStateOf(false)
        private set

    var isCheckingRecentRooms by mutableStateOf(false)
        private set

    private var recentCheckJob: Job? = null
    private var lastRecentCheckMillis = 0L

    private fun accountId(): String? = (container.session.state.value as? SessionState.LoggedIn)?.id

    // --- Nombre que se muestra en las salas (Home > Perfil) -------------------------------------------

    private fun loggedInEmail(): String = (container.session.state.value as? SessionState.LoggedIn)?.email.orEmpty()

    private fun savedCustomName(): String? = accountId()?.let { container.profilePrefs.getName(it) }

    /** El nombre efectivo: el elegido si existe y, si no, el del correo. Solo se aplica al entrar a una sala; lo guardado vive en este teléfono. */
    var displayName by mutableStateOf(effectiveUsername(savedCustomName(), loggedInEmail()))
        private set

    /** Si hay un nombre elegido (para ofrecer volver al del correo). */
    var hasCustomName by mutableStateOf(savedCustomName() != null)
        private set

    private fun refreshDisplayName() {
        val custom = savedCustomName()
        displayName = effectiveUsername(custom, loggedInEmail())
        hasCustomName = custom != null
    }

    /** Guarda el nombre. Devuelve el mensaje de error para mostrar bajo el campo, o null si se guardó. */
    fun saveDisplayName(input: String): String? {
        displayNameError(input)?.let { return it }
        val account = accountId() ?: return MSG_NAME_NOT_SAVED
        container.profilePrefs.setName(account, input)
        refreshDisplayName()
        return null
    }

    /** Vuelve al nombre del correo. */
    fun resetDisplayName() {
        accountId()?.let { container.profilePrefs.clearName(it) }
        refreshDisplayName()
    }

    // --- Avatar de la cuenta (Home > Perfil) ----------------------------------------------------------

    /** El id del avatar de la cuenta (`GET /auth/me`), o `null` si no tiene o aún no se supo. Los iconos los resuelve `container.avatars`. */
    var myAvatarId by mutableStateOf<String?>(null)
        private set

    /** `true` mientras se guarda un cambio de avatar (no se aceptan dos a la vez). */
    var isChangingAvatar by mutableStateOf(false)
        private set

    /** Mensaje del último cambio de avatar que falló; se borra al empezar otro o con [clearAvatarError]. */
    var avatarError by mutableStateOf<String?>(null)
        private set

    private var avatarRefreshJob: Job? = null

    /** Sube cada vez que se elige un avatar: una lectura de `/auth/me` que salió antes no debe pisar lo que se acaba de elegir. */
    private var avatarEpoch = 0

    /**
     * Lee el avatar de la cuenta con `GET /auth/me`. Se llama al abrir Home (`init`) y cada vez que Home vuelve al frente (el ON_RESUME de la
     * actividad, en `HomeScreen`, igual que «Mis salas»). Un fallo (sin red, 5xx, sesión no iniciada) no cambia lo que ya se sabía; con otra
     * lectura en curso o con un cambio guardándose no hace nada.
     */
    fun refreshMyAvatar() {
        // El avatar de Perfil se dibuja con la lista del servidor: se pide aquí (un solo pedido por vez, y tras un fallo no antes de 30 s).
        container.avatars.ensureLoaded()
        if (avatarRefreshJob?.isActive == true || isChangingAvatar) return
        val epoch = avatarEpoch
        avatarRefreshJob = viewModelScope.launch {
            val result = api.get(baseUrl, "/auth/me")
            if (result.code != 200 || epoch != avatarEpoch) return@launch
            val json = parseJsonObject(result.body) ?: return@launch
            if (!json.optBoolean("loggedIn", false)) return@launch
            myAvatarId = avatarIdFromMe(json)
        }
    }

    fun clearAvatarError() {
        avatarError = null
    }

    /**
     * Elige el avatar [id] (`PUT /auth/avatar`) o lo quita con `null`. Un solo pedido a la vez. Éxito: actualiza [myAvatarId] y llama a
     * [onSuccess]. 401: pide al `SessionManager` que vuelva a consultar la sesión (la app vuelve sola al login) y deja el mensaje. Otro
     * error: deja el mensaje de [avatarChangeMessage] en [avatarError]. El cambio lo ven los demás al volver a entrar a una sala.
     */
    fun chooseAvatar(id: String?, onSuccess: () -> Unit = {}) {
        if (isChangingAvatar) return
        isChangingAvatar = true
        avatarError = null
        avatarEpoch++
        viewModelScope.launch {
            try {
                val body = JSONObject().put("avatarId", id ?: JSONObject.NULL)
                val result = api.putJson(baseUrl, "/auth/avatar", body)
                if (result.code == 200) {
                    // El servidor devuelve el avatar guardado (o null); si la respuesta no se entiende se confía en lo pedido.
                    val saved = parseJsonObject(result.body)
                    myAvatarId = if (saved != null) avatarIdFromMe(saved) else id
                    onSuccess()
                } else {
                    avatarError = avatarChangeMessage(result.code)
                    if (isSessionExpired(result.code)) container.session.refresh()
                }
            } finally {
                isChangingAvatar = false
            }
        }
    }

    /**
     * 1) Muestra al instante lo guardado (conservando lo último que se supo de cada sala). 2) Comprueba cada sala con
     * `GET /api/room/<id>`, de a [RECENT_ROOMS_PARALLEL_CHECKS]: 404 la quita de la lista y del teléfono, 200 actualiza si
     * pide contraseña, cualquier otro resultado (sin red, 429, 5xx...) la conserva. No repite la comprobación si se hizo
     * hace menos de [RECENT_ROOMS_CHECK_INTERVAL_MS], salvo con [force] ("Actualizar"); tampoco si ya hay una en curso.
     */
    fun refreshRecentRooms(force: Boolean = false) {
        val account = accountId()
        if (account == null) {
            recentRooms = emptyList()
            return
        }
        val known = recentRooms.associateBy { it.roomId }
        recentRooms = container.recentRooms.load(account).map { it.toItem(known[it.roomId]) }
        if (recentRooms.isEmpty()) {
            recentRoomsOffline = false
            return
        }
        // Con una comprobación en curso no se lanza otra (ni siquiera con "Actualizar", que además se desactiva mientras tanto).
        if (recentCheckJob?.isActive == true) return
        if (!force && System.currentTimeMillis() - lastRecentCheckMillis < RECENT_ROOMS_CHECK_INTERVAL_MS) return
        val ids = recentRooms.map { it.roomId }
        recentCheckJob = viewModelScope.launch {
            isCheckingRecentRooms = true
            try {
                val gate = Semaphore(RECENT_ROOMS_PARALLEL_CHECKS)
                var failedByNetwork = false
                coroutineScope {
                    for (id in ids) {
                        launch {
                            val result = gate.withPermit { api.get(baseUrl, "/api/room/$id") }
                            val status = roomCheckStatus(result.code)
                            if (roomCheckFailedByNetwork(result.code)) failedByNetwork = true
                            val passwordProtected = parseJsonObject(result.body)?.takeIf { it.has("passwordProtected") }?.optBoolean("passwordProtected")
                            if (status == RoomCheckStatus.GONE) container.recentRooms.remove(account, id)
                            recentRooms = applyRoomCheck(recentRooms, id, status, passwordProtected)
                        }
                    }
                }
                recentRoomsOffline = failedByNetwork
                lastRecentCheckMillis = System.currentTimeMillis()
            } finally {
                isCheckingRecentRooms = false
            }
        }
    }

    /** "Quitar de la lista": solo la quita de este teléfono; si se vuelve a entrar a la sala, reaparece. */
    fun forgetRecentRoom(roomId: String) {
        val account = accountId() ?: return
        container.recentRooms.remove(account, roomId)
        recentRooms = recentRooms.filter { it.roomId != roomId }
    }

    // --- Subir un video del teléfono (Fase 4A) y crear la sala con él (Fase 4B) --------------------

    /** Identifica a esta subida ante el servicio en primer plano (puede haber otra en una sala). */
    private val uploadKey = Any()

    private val flow = UploadFlow(
        scope = viewModelScope,
        uploader = container.uploader,
        api = api,
        baseUrl = baseUrl,
        onSessionExpired = { container.session.refresh() },
        onLibraryChanged = { refresh() },
        onFinished = container.uploadNotifier::onUploadFinished,
        onStateChanged = { container.uploadKeepAlive.onState(uploadKey, it) },
    )

    val upload: UploadState
        get() = flow.state

    /** `true` mientras se pide la URL, se sube o se termina el paso siguiente (no se puede empezar otra). */
    val isUploadBusy: Boolean
        get() = flow.state.isBusy()

    /**
     * Contraseña con la que crear la sala cuando termine la subida que está por empezar ("Subir y crear
     * sala"); `null` = solo subir a la biblioteca. Se guarda acá porque el selector del sistema devuelve
     * el video a la pantalla, no a este ViewModel.
     */
    private var pendingCreatePassword: String? = null

    init {
        refresh()
        refreshMyAvatar()
    }

    /**
     * Antes de abrir el selector para "Subir y crear sala": recuerda la contraseña ([password] vacía = sala
     * sin contraseña). El video elegido llega a [onVideoPicked].
     */
    fun prepareUploadAndCreateRoom(password: String) {
        if (isUploadBusy) return
        pendingCreatePassword = password
    }

    /** Resultado del selector del sistema; [uri] es `null` si la persona lo cerró sin elegir. */
    fun onVideoPicked(uri: Uri?) {
        val password = pendingCreatePassword
        pendingCreatePassword = null
        if (uri == null || isUploadBusy) return
        if (password == null) {
            flow.start(uri)
        } else {
            flow.start(uri, UploadGoal.CREATE_ROOM) { key -> createRoomFromKey(key, password).toFollowUp() }
        }
    }

    /** Vuelve a intentar tras un fallo recuperable: si la subida salió bien y falló crear la sala, repite solo eso. */
    fun retryUpload() = flow.retry()

    /** Corta la subida en curso (cancela la llamada de red) y vuelve al estado inicial. */
    fun cancelUpload() = flow.cancel()

    /** Cierra el mensaje de "listo" o de error. */
    fun dismissUpload() = flow.dismiss()

    override fun onCleared() {
        flow.release()
        super.onCleared()
    }

    fun refresh() {
        library = LibraryState.Loading
        viewModelScope.launch {
            library = fetchLibrary(api, baseUrl) { container.session.refresh() }
        }
    }

    /**
     * `POST /create-room-from-upload` con la key de un video de la biblioteca. Si sale bien y la sala lleva
     * contraseña, la deja en memoria para que la pantalla de la sala no la vuelva a pedir.
     */
    private suspend fun createRoomFromKey(key: String, password: String, source: LibrarySource? = null): CreateRoomResult {
        val result = api.postJson(baseUrl, CREATE_ROOM_FROM_UPLOAD_PATH, createRoomBody(key, password, source))
        if (isSessionExpired(result.code)) container.session.refresh()
        val parsed = interpretCreateRoom(result.code, result.body)
        val trimmed = password.trim()
        if (parsed is CreateRoomResult.Ok && trimmed.isNotEmpty()) container.roomPasswords.put(parsed.roomId, trimmed)
        return parsed
    }

    /**
     * Crea una sala con [item] y, si sale bien, llama a [onCreated] con el id (en el hilo principal).
     * [password] vacía = sala sin contraseña.
     */
    fun createRoom(item: LibraryItem, password: String, onCreated: (roomId: String) -> Unit) {
        if (isCreatingRoom) return
        isCreatingRoom = true
        createRoomError = null
        viewModelScope.launch {
            try {
                when (val result = createRoomFromKey(item.id, password, item.source)) {
                    is CreateRoomResult.Ok -> onCreated(result.roomId)
                    is CreateRoomResult.Failed -> {
                        createRoomError = result.failure.message
                        // El server borra de la biblioteca un video que no pasó la validación de contenido.
                        if (result.failure.libraryChanged) refresh()
                    }
                }
            } finally {
                isCreatingRoom = false
            }
        }
    }

    fun clearCreateRoomError() {
        createRoomError = null
    }

    /** Valida lo que se pegó (código o link) y llama a [onJoin] con el id de sala. Si la sala existe lo comprueba la pantalla de la sala. */
    fun joinByCode(input: String, onJoin: (roomId: String) -> Unit) {
        val roomId = extractRoomId(input)
        if (roomId == null) {
            joinError = "Eso no parece un código ni un enlace de sala."
            return
        }
        joinError = null
        onJoin(roomId)
    }

    fun clearJoinError() {
        joinError = null
    }
}
