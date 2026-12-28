package app.fluffy.ui.dialogs

import android.app.Activity
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.foundation.BorderStroke
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.fluffy.R
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.auth.api.identity.RevokeAccessRequest
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.Scope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

private const val DRIVE_SCOPE = "https://www.googleapis.com/auth/drive.readonly"
private const val FOLDER_MIME = "application/vnd.google-apps.folder"
private data class DriveProbeEntry(val name: String, val folder: Boolean)
private data class DriveProbePage(val entries: List<DriveProbeEntry>, val more: Boolean)

// The initial read-only probe uses Google Play services' authorization cache.
// No client secret, user credentials, or access tokens are persisted by Fluffy.
private suspend fun readDriveRoot(token: String): DriveProbePage = withContext(Dispatchers.IO) {
    val url = Uri.parse("https://www.googleapis.com/drive/v3/files").buildUpon()
        .appendQueryParameter("q", "'root' in parents and trashed = false")
        .appendQueryParameter("fields", "nextPageToken,files(id,name,mimeType)")
        .appendQueryParameter("orderBy", "folder,name")
        .appendQueryParameter("pageSize", "100")
        .build().toString()
    val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS).readTimeout(20, TimeUnit.SECONDS)
        .followRedirects(false).followSslRedirects(false).build()
    client.newCall(Request.Builder().url(url).header("Authorization", "Bearer $token").build())
        .execute().use { response ->
            if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
            val obj = JSONObject(response.body?.string() ?: throw IOException())
            val files = obj.optJSONArray("files")
            val entries = buildList {
                if (files != null) for (i in 0 until files.length()) {
                    val item = files.getJSONObject(i)
                    add(DriveProbeEntry(item.getString("name"), item.optString("mimeType") == FOLDER_MIME))
                }
            }
            DriveProbePage(entries, obj.optString("nextPageToken").isNotBlank())
        }
}

@Composable
fun GoogleDriveConnectionDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val client = remember(context) { Identity.getAuthorizationClient(context) }
    val scopes = remember { listOf(Scope(DRIVE_SCOPE)) }
    val available = remember(context) {
        GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(context) == ConnectionResult.SUCCESS
    }
    var active by remember { mutableStateOf(true) }
    DisposableEffect(Unit) { onDispose { active = false } }
    var busy by remember { mutableStateOf(false) }
    val prefs = remember(context) { context.getSharedPreferences("drive_connection", android.content.Context.MODE_PRIVATE) }
    var authorized by remember { mutableStateOf(prefs.getBoolean("granted", false)) }
    var page by remember { mutableStateOf<DriveProbePage?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    val authError = stringResource(R.string.drive_authorization_failed)
    val readError = stringResource(R.string.drive_read_failed)
    val notGranted = stringResource(R.string.drive_authorization_not_granted)
    val disconnected = stringResource(R.string.drive_disconnected)
    val revokeError = stringResource(R.string.drive_disconnect_failed)
    fun accept(result: AuthorizationResult) {
        val token = result.accessToken
        if (token.isNullOrBlank() || DRIVE_SCOPE !in result.grantedScopes.orEmpty()) {
            busy = false
            message = authError
            return
        }
        authorized = true
        prefs.edit().putBoolean("granted", true).apply()
        scope.launch {
            try {
                page = readDriveRoot(token)
                message = null
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                page = null
                message = readError
            } finally {
                busy = false
            }
        }
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        if (!active) return@rememberLauncherForActivityResult
        val data = result.data
        if (data == null) {
            busy = false
            message = notGranted
        } else {
            try {
                val authorization = client.getAuthorizationResultFromIntent(data)
                if (result.resultCode == Activity.RESULT_OK) accept(authorization)
                else { busy = false; message = notGranted }
            } catch (e: ApiException) {
                busy = false
                message = "$authError (${e.statusCode})"
            } catch (_: Exception) {
                busy = false
                message = notGranted
            }
        }
    }
    fun connect() {
        busy = true
        page = null
        message = null
        val request = AuthorizationRequest.builder().setRequestedScopes(scopes).build()
        client.authorize(request)
            .addOnSuccessListener { result ->
                if (active) {
                    if (result.hasResolution()) {
                        val pending = result.pendingIntent
                        if (pending == null) { busy = false; message = authError }
                        else {
                            try { launcher.launch(IntentSenderRequest.Builder(pending.intentSender).build()) }
                            catch (_: Exception) { busy = false; message = authError }
                        }
                    } else accept(result)
                }
            }
            .addOnFailureListener { error ->
                if (active) {
                    busy = false
                    message = if (error is ApiException) "$authError (${error.statusCode})" else authError
                }
            }
    }
    fun disconnect() {
        busy = true
        client.revokeAccess(RevokeAccessRequest.builder().setScopes(scopes).build())
            .addOnSuccessListener { if (active) {
                authorized = false
                prefs.edit().remove("granted").apply()
                busy = false; page = null; message = disconnected
            } }
            .addOnFailureListener { if (active) { busy = false; message = revokeError } }
    }
    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text(stringResource(R.string.drive_connection_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.drive_probe_description))
                if (!available) Text(stringResource(R.string.drive_services_unavailable))
                if (busy) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                message?.let { Text(it) }
                page?.let { visible ->
                    Text(stringResource(R.string.drive_root_loaded, visible.entries.size))
                    if (visible.more) Text(stringResource(R.string.drive_more_results))
                    LazyColumn(modifier = Modifier.heightIn(max = 200.dp)) {
                        items(visible.entries) { entry ->
                            Text((if (entry.folder) "📁 " else "• ") + entry.name)
                        }
                    }
                }
                DriveFocusButton(stringResource(R.string.drive_connect), available && !busy, ::connect)
                DriveFocusButton(stringResource(R.string.drive_disconnect), available && !busy && authorized, ::disconnect)
            }
        },
        confirmButton = { DriveFocusButton(stringResource(R.string.drive_close), !busy, onDismiss) }
    )
}

@Composable
private fun DriveFocusButton(label: String, enabled: Boolean, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.onFocusChanged { focused = it.isFocused },
        border = BorderStroke(if (focused && enabled) 2.dp else 1.dp,
            if (focused && enabled) colors.primary else colors.outline),
        colors = ButtonDefaults.outlinedButtonColors(containerColor = if (focused && enabled) colors.surfaceVariant else Color.Transparent)
    ) { Text(label) }
}
