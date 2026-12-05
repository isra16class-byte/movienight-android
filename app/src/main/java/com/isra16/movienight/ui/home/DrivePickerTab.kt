package com.isra16.movienight.ui.home

import android.content.ActivityNotFoundException
import android.net.Uri
import android.os.Bundle
import android.provider.Browser
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.browser.auth.AuthTabIntent
import androidx.browser.customtabs.CustomTabsClient
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.isra16.movienight.home.HomeViewModel

private const val REDIRECT_SCHEME = "com.isra16.movienight.drive-picker"

@Composable
internal fun DrivePickerTab(vm: HomeViewModel): Boolean {
    val context = LocalContext.current
    val provider = remember(context) {
        CustomTabsClient.getPackageName(context, listOf("com.android.chrome"))
            ?.takeIf { CustomTabsClient.isAuthTabSupported(context, it) }
            ?: "com.android.chrome".takeIf { CustomTabsClient.isAuthTabSupported(context, it) }
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        // El resultado del navegador solo indica que se cerró la pestaña. El servidor confirma la operación.
        vm.driveTabReturned(closed = result.resultCode == AuthTabIntent.RESULT_CANCELED)
    }
    val ticket = vm.driveTabTicket
    LaunchedEffect(ticket) {
        if (ticket == null || !vm.takeDriveTabTicket(ticket)) return@LaunchedEffect
        if (provider == null) {
            vm.driveTabReturned(closed = false)
            return@LaunchedEffect
        }
        val tab = AuthTabIntent.Builder().build()
        tab.intent.setPackage(provider)
        tab.intent.putExtra(Browser.EXTRA_HEADERS, Bundle().apply {
            putString("Content-Language", "x-mn-picker-${ticket.chunked(8).joinToString("-")}")
        })
        try {
            tab.launch(launcher, Uri.parse(vm.drivePickerTabUrl), REDIRECT_SCHEME)
        } catch (_: ActivityNotFoundException) {
            vm.driveTabReturned(closed = false)
        } catch (_: SecurityException) {
            vm.driveTabReturned(closed = false)
        }
    }
    return provider != null
}
