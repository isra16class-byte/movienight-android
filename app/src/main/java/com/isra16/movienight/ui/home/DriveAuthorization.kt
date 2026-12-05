package com.isra16.movienight.ui.home

import android.accounts.Account
import android.app.Activity
import android.content.Intent
import android.content.IntentSender
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.AuthorizationRequest.Prompt
import com.google.android.gms.auth.api.identity.AuthorizationRequest.ResourceParameter
import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.Scope
import com.isra16.movienight.home.DrivePrompt
import com.isra16.movienight.home.HomeViewModel

private val driveFileScope = Scope("https://www.googleapis.com/auth/drive.file")

@Composable
internal fun DriveAuthorization(vm: HomeViewModel): Boolean {
    val context = LocalContext.current
    val available = remember(context) {
        GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(context) == ConnectionResult.SUCCESS
    }
    val client = remember(context) { Identity.getAuthorizationClient(context) }

    fun deliver(result: AuthorizationResult) {
        val ids = result.tokenResponseParams?.getString("picked_file_ids")
            ?.split(',').orEmpty().map(String::trim).filter(String::isNotEmpty).distinct()
        vm.finishDrivePrompt(result.serverAuthCode, result.accessToken, ids)
    }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        if (result.resultCode != Activity.RESULT_OK) {
            val launchFailed = result.data?.action == ActivityResultContracts.StartIntentSenderForResult.ACTION_INTENT_SENDER_REQUEST
            vm.stopDrivePrompt(unavailable = launchFailed)
        } else {
            try {
                deliver(client.getAuthorizationResultFromIntent(result.data ?: Intent()))
            } catch (_: ApiException) {
                vm.stopDrivePrompt(unavailable = true)
            }
        }
    }

    val prompt = vm.drivePrompt
    LaunchedEffect(prompt) {
        if (prompt == null || !vm.takeDrivePrompt(prompt)) return@LaunchedEffect
        if (!available) {
            vm.stopDrivePrompt(unavailable = true)
            return@LaunchedEffect
        }
        val request = when (prompt) {
            is DrivePrompt.Connect -> AuthorizationRequest.builder()
                .setRequestedScopes(listOf(driveFileScope, Scope("openid"), Scope("https://www.googleapis.com/auth/userinfo.email")))
                .setOptOutIncludingGrantedScopes(true)
                .requestOfflineAccess(prompt.serverClientId)
                .setPrompt(Prompt.CONSENT or Prompt.SELECT_ACCOUNT)
                .build()
            is DrivePrompt.Pick -> AuthorizationRequest.builder()
                .setAccount(Account(prompt.email, "com.google"))
                .setRequestedScopes(listOf(driveFileScope))
                .setOptOutIncludingGrantedScopes(true)
                .setPrompt(Prompt.CONSENT)
                .addResourceParameter(ResourceParameter.PICKER_OAUTH_TRIGGER, "true")
                .addResourceParameter(ResourceParameter.PICKER_MIMETYPES, "video/mp4")
                .addResourceParameter(ResourceParameter.PICKER_ALLOW_MULTIPLE, "true")
                .build()
        }

        client.authorize(request)
            .addOnSuccessListener { result ->
                val pending = result.pendingIntent
                if (pending == null) {
                    deliver(result)
                } else {
                    try {
                        launcher.launch(IntentSenderRequest.Builder(pending.intentSender).build())
                    } catch (_: IllegalStateException) {
                        vm.stopDrivePrompt(unavailable = true)
                    } catch (_: IntentSender.SendIntentException) {
                        vm.stopDrivePrompt(unavailable = true)
                    }
                }
            }
            .addOnFailureListener { vm.stopDrivePrompt(unavailable = true) }
    }

    return available
}