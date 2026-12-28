package app.fluffy.ui.dialogs

import android.app.Activity
import android.net.Uri
import android.content.Context
import android.content.Intent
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

private const val DRIVE_SCOPE = "https://www.googleapis.com/auth/drive.file"
private const val FOLDER_MIME = "application/vnd.google-apps.folder"
private data class DriveProbeEntry(val id: String, val name: String, val mime: String) {
    val downloadable: Boolean get() = !mime.startsWith("application/vnd.google-apps.")
    val folder: Boolean get() = mime == FOLDER_MIME
}
private data class DriveProbePage(val entries: List<DriveProbeEntry>, val nextPageToken: String? = null) {
    val more: Boolean get() = nextPageToken != null
}

// Only explicitly granted files are visible through Google Picker.
// No client secret, user credentials, or access tokens are persisted by Fluffy.
private suspend fun readGrantedDriveFiles(token: String, folderId: String? = null, nextPageToken: String? = null): DriveProbePage = withContext(Dispatchers.IO) {
    require(folderId == null || folderId.matches(Regex("[A-Za-z0-9_-]+")))
    val url = Uri.parse("https://www.googleapis.com/drive/v3/files").buildUpon()
        .appendQueryParameter("q", if (folderId == null) "trashed = false" else "'$folderId' in parents and trashed = false")
        .appendQueryParameter("fields", "nextPageToken,files(id,name,mimeType)")
        .appendQueryParameter("orderBy", "folder,name")
        .appendQueryParameter("pageSize", "100")
        .apply { nextPageToken?.let { appendQueryParameter("pageToken", it) } }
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
                    add(DriveProbeEntry(item.getString("id"), item.getString("name"), item.getString("mimeType")))
                }
            }
            DriveProbePage(entries, obj.optString("nextPageToken").takeIf { it.isNotBlank() })
        }
}

private suspend fun readPickedDriveFiles(token: String, ids: List<String>): DriveProbePage = withContext(Dispatchers.IO) {
    val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS).readTimeout(20, TimeUnit.SECONDS)
        .followRedirects(false).followSslRedirects(false).build()
    val entries = ids.distinct().map { id ->
        val url = Uri.parse("https://www.googleapis.com/drive/v3/files").buildUpon()
            .appendPath(id).appendQueryParameter("fields", "id,name,mimeType").build().toString()
        client.newCall(Request.Builder().url(url).header("Authorization", "Bearer $token").build())
            .execute().use { response ->
                if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
                val item = JSONObject(response.body?.string() ?: throw IOException())
                DriveProbeEntry(item.getString("id"), item.getString("name"), item.getString("mimeType"))
            }
    }
    DriveProbePage(entries)
}

private suspend fun saveDriveFile(context: Context, token: String, entry: DriveProbeEntry, target: Uri) =
    withContext(Dispatchers.IO) {
        val url = Uri.parse("https://www.googleapis.com/drive/v3/files").buildUpon()
            .appendPath(entry.id).appendQueryParameter("alt", "media").build().toString()
        val client = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS).readTimeout(30, TimeUnit.SECONDS)
            .followRedirects(false).followSslRedirects(false).build()
        client.newCall(Request.Builder().url(url).header("Authorization", "Bearer $token").build())
            .execute().use { response ->
                if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
                val body = response.body ?: throw IOException()
                context.contentResolver.openOutputStream(target, "w")?.use { output ->
                    body.byteStream().use { input -> input.copyTo(output) }
                } ?: throw IOException()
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
    var authorized by remember { mutableStateOf(prefs.getBoolean("picker_granted", false)) }
    var page by remember { mutableStateOf<DriveProbePage?>(null) }
    var folderId by remember { mutableStateOf<String?>(null) }
    var folderHistory by remember { mutableStateOf<List<Pair<String?, DriveProbePage>>>(emptyList()) }
    var accessToken by remember { mutableStateOf<String?>(null) }
    var pendingDownload by remember { mutableStateOf<DriveProbeEntry?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    val authError = stringResource(R.string.drive_authorization_failed)
    val readError = stringResource(R.string.drive_read_failed)
    val notGranted = stringResource(R.string.drive_authorization_not_granted)
    val disconnected = stringResource(R.string.drive_disconnected)
    val revokeError = stringResource(R.string.drive_disconnect_failed)
    fun accept(result: AuthorizationResult) {
        val token = result.accessToken
        if (token.isNullOrBlank() || result.grantedScopes.orEmpty().toSet() != setOf(DRIVE_SCOPE)) {
            busy = false
            message = authError
            return
        }
        authorized = true
        accessToken = token
        prefs.edit().putBoolean("picker_granted", true).apply()
        scope.launch {
            try {
                val pickedIds = result.tokenResponseParams?.getString("picked_file_ids").orEmpty()
                    .split(',').map { it.trim() }.filter { it.isNotEmpty() }
                page = if (pickedIds.isNotEmpty()) readPickedDriveFiles(token, pickedIds) else readGrantedDriveFiles(token)
                folderId = null
                folderHistory = emptyList()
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
    val savedMessage = stringResource(R.string.drive_file_saved)
    val downloadError = stringResource(R.string.drive_download_failed)
    val saveLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val entry = pendingDownload
        val token = accessToken
        pendingDownload = null
        val target = result.data?.data
        if (!active || result.resultCode != Activity.RESULT_OK || target == null || entry == null || token == null) {
            busy = false
            return@rememberLauncherForActivityResult
        }
        scope.launch {
            try {
                saveDriveFile(context, token, entry, target)
                message = savedMessage
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                message = downloadError
            } finally {
                busy = false
            }
        }
    }
    fun save(entry: DriveProbeEntry) {
        pendingDownload = entry
        busy = true
        message = null
        try {
            saveLauncher.launch(Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = entry.mime.ifBlank { "application/octet-stream" }
                putExtra(Intent.EXTRA_TITLE, entry.name)
            })
        } catch (_: Exception) {
            pendingDownload = null
            busy = false
            message = downloadError
        }
    }
    fun browse(id: String? = null, append: Boolean = false) {
        val token = accessToken ?: return
        val previous = page
        val previousId = folderId
        busy = true
        message = null
        scope.launch {
            try {
                val loaded = readGrantedDriveFiles(token, id, if (append) previous?.nextPageToken else null)
                if (append && previous != null) {
                    page = loaded.copy(entries = (previous.entries + loaded.entries).distinctBy { it.id })
                } else {
                    if (id != null && previous != null) folderHistory = folderHistory + (previousId to previous)
                    else folderHistory = emptyList()
                    folderId = id
                    page = loaded
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                message = readError
            } finally {
                busy = false
            }
        }
    }
    fun backFolder() {
        val previous = folderHistory.lastOrNull() ?: return
        folderId = previous.first
        page = previous.second
        folderHistory = folderHistory.dropLast(1)
        message = null
    }
    fun connect() {
        busy = true
        page = null
        accessToken = null
        folderHistory = emptyList()
        folderId = null
        message = null
        val request = AuthorizationRequest.builder()
            .setRequestedScopes(scopes)
            .setOptOutIncludingGrantedScopes(true)
            .setPrompt(AuthorizationRequest.Prompt.CONSENT or AuthorizationRequest.Prompt.SELECT_ACCOUNT)
            .addResourceParameter(AuthorizationRequest.ResourceParameter.PICKER_OAUTH_TRIGGER, "true")
            .addResourceParameter(AuthorizationRequest.ResourceParameter.PICKER_ALLOW_MULTIPLE, "true")
            .addResourceParameter(AuthorizationRequest.ResourceParameter.PICKER_ALLOW_FOLDER_SELECTION, "true")
            .build()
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
                accessToken = null
                prefs.edit().remove("picker_granted").remove("granted").apply()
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
                    if (folderHistory.isNotEmpty()) DriveFocusButton(stringResource(R.string.drive_back), !busy, ::backFolder)
                    if (folderId != null && visible.entries.isEmpty()) Text(stringResource(R.string.drive_empty_folder))
                    LazyColumn(modifier = Modifier.heightIn(max = 200.dp)) {
                        items(visible.entries, key = { it.id }) { entry ->
                            if (entry.folder) DriveFocusButton("📁 " + entry.name, !busy && accessToken != null) { browse(entry.id) }
                            else if (entry.downloadable) DriveFocusButton(entry.name, !busy && accessToken != null) { save(entry) }
                            else Text("• " + entry.name)
                        }
                    }
                    if (visible.more) DriveFocusButton(stringResource(R.string.drive_more_results), !busy) { browse(folderId, append = true) }
                    if (folderId == null) DriveFocusButton(stringResource(R.string.drive_all_granted), !busy) { browse() }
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
