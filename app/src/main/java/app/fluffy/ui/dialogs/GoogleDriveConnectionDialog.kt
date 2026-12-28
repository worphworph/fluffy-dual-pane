package app.fluffy.ui.dialogs

import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.fluffy.R
import app.fluffy.drive.PrivateDrive
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun GoogleDriveConnectionDialog(onDismiss: () -> Unit) {
    val context=LocalContext.current
    val scope=rememberCoroutineScope()
    var connected by remember { mutableStateOf(PrivateDrive.connected(context)) }
    var pairing by remember { mutableStateOf<PrivateDrive.Pairing?>(null) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    val authError=stringResource(R.string.drive_authorization_failed)
    val notGranted=stringResource(R.string.drive_authorization_not_granted)
    val disconnected=stringResource(R.string.drive_disconnected)
    val revokeError=stringResource(R.string.drive_disconnect_failed)
    val success=stringResource(R.string.drive_private_connected)
    fun connect(){
        busy=true;message=null
        scope.launch {
            try {
                val pair=withContext(Dispatchers.IO){PrivateDrive.start()}
                pairing=pair
                val until=System.currentTimeMillis()+pair.seconds*1000L
                var finished=false
                while(!finished && System.currentTimeMillis()<until) {
                    delay(2000)
                    val response=withContext(Dispatchers.IO){PrivateDrive.poll(pair)}
                    when(response.optString("status")){
                        "ready" -> {
                            withContext(Dispatchers.IO){
                                PrivateDrive.accept(context,response)
                                PrivateDrive.clearPair(pair)
                            }
                            connected=true;message=success;finished=true
                        }
                        "pending","exchanging" -> Unit
                        else -> {message=notGranted;finished=true}
                    }
                }
                if(!finished)message=notGranted
            }catch(e:CancellationException){throw e}
            catch(_:Exception){message=authError}
            finally {pairing=null;busy=false}
        }
    }
    fun disconnect(){
        busy=true
        scope.launch {
            try{withContext(Dispatchers.IO){PrivateDrive.disconnect(context)};connected=false;message=disconnected}
            catch(e:CancellationException){throw e}
            catch(_:Exception){message=revokeError}
            finally {busy=false}
        }
    }
    val qr=remember(pairing?.url){
        pairing?.url?.let { url ->
            runCatching{
                val m=QRCodeWriter().encode(url,BarcodeFormat.QR_CODE,384,384)
                val pixels=IntArray(m.width*m.height){i->if(m[i%m.width,i/m.width]) android.graphics.Color.BLACK else android.graphics.Color.WHITE}
                Bitmap.createBitmap(pixels,m.width,m.height,Bitmap.Config.ARGB_8888).asImageBitmap()
            }.getOrNull()
        }
    }
    AlertDialog(
        onDismissRequest=onDismiss,
        title={Text(stringResource(R.string.drive_connection_title))},
        text={
            Column(verticalArrangement=Arrangement.spacedBy(8.dp)){
                message?.let{Text(it)}
                if(connected)Text(stringResource(R.string.drive_private_connected))
                else if(pairing==null)Text(stringResource(R.string.drive_private_description))
                if(busy)LinearProgressIndicator(modifier=Modifier.fillMaxWidth())
                pairing?.let { p ->
                    Text(stringResource(R.string.drive_private_scan))
                    qr?.let{Image(bitmap=it,contentDescription=stringResource(R.string.drive_private_scan),modifier=Modifier.size(190.dp))}
                    DriveFocusButton(stringResource(R.string.drive_private_browser),true){
                        runCatching{context.startActivity(Intent(Intent.ACTION_VIEW,Uri.parse(p.url)).addCategory(Intent.CATEGORY_BROWSABLE))}
                            .onFailure{message=authError}
                    }
                }
                if(!connected && pairing==null)DriveFocusButton(stringResource(R.string.drive_private_connect),!busy,::connect)
                if(connected)DriveFocusButton(stringResource(R.string.drive_disconnect),!busy,::disconnect)
            }
        },
        confirmButton={DriveFocusButton(stringResource(R.string.drive_close),true,onDismiss)}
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
