package com.isra16.movienight.net

internal fun driveRemovalIds(catalog: List<LibraryItem>, selectedIds: Set<String>): List<String> =
    catalog.filter { it.source == LibrarySource.DRIVE && it.id in selectedIds }
        .map(LibraryItem::id)
        .distinct()

internal data class DriveRemovalResult(
    val removed: Int,
    val inUse: Int,
    val unconfirmed: Int,
    val sessionExpired: Boolean = false,
)

internal suspend fun removeDriveSelection(
    ids: List<String>,
    remove: suspend (String) -> MovieNightApi.Result,
): DriveRemovalResult {
    var removed = 0
    var inUse = 0
    var unconfirmed = 0
    for ((index, id) in ids.withIndex()) {
        val response = remove(id)
        val expired = isSessionExpired(response.code)
        if (expired || response.code == -1) {
            return DriveRemovalResult(removed, inUse, unconfirmed + ids.size - index, expired)
        }
        val body = parseJsonObject(response.body)
        when {
            response.code == 200 && body?.optBoolean("ok") == true -> removed++
            response.code == 409 && body?.optString("code") == "DRIVE_IN_USE" -> inUse++
            else -> unconfirmed++
        }
    }
    return DriveRemovalResult(removed, inUse, unconfirmed)
}
