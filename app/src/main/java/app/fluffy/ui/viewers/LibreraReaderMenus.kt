package app.fluffy.ui.viewers

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import app.fluffy.R
import app.fluffy.ui.dialogs.FluffyDialog
import app.fluffy.ui.dialogs.SliderSettingContent
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest

internal enum class LibreraMenu { BOOKMARKS,OUTLINE,SEARCH,OLED_SETTINGS,REFLOW }
@Composable internal fun LibreraMenuItem(icon:ImageVector,label:Int,close:()->Unit,enabled:Boolean=true,action:()->Unit){
    DropdownMenuItem(text={Text(stringResource(label))},leadingIcon={Icon(icon,null)},enabled=enabled,onClick={close();action()})
}
@Composable internal fun LibreraPasswordDialog(onConfirm:(String)->Unit,onDismiss:()->Unit){
    var text by remember{mutableStateOf("")}
    AlertDialog(onDismissRequest=onDismiss,title={Text(stringResource(R.string.librera_password))},text={OutlinedTextField(text,{text=it},singleLine=true,visualTransformation=PasswordVisualTransformation())},confirmButton={Button(onClick={onConfirm(text)}){Text(stringResource(R.string.ok))}},dismissButton={TextButton(onClick=onDismiss){Text(stringResource(R.string.cancel))}})
}
internal data class LibreraBookmark(val page:Int,val hint:String)
private class LibreraBookmarkStore(context:Context,id:String){
    private val prefs=context.getSharedPreferences("librera_reading_bookmarks",Context.MODE_PRIVATE)
    private val key=MessageDigest.getInstance("SHA-256").digest(id.toByteArray(Charsets.UTF_8)).joinToString(""){"%02x".format(it.toInt() and 255)}
    fun list():List<LibreraBookmark> = runCatching{
        val a=JSONArray(prefs.getString(key,"[]")?:"[]")
        (0 until a.length()).mapNotNull{ i->a.optJSONObject(i)?.let{LibreraBookmark(it.optInt("page",-1),it.optString("hint"))}?.takeIf{it.page>=0} }
    }.getOrDefault(emptyList())
    fun save(list:List<LibreraBookmark>){val a=JSONArray();list.forEach{a.put(JSONObject().put("page",it.page).put("hint",it.hint))};prefs.edit().putString(key,a.toString()).apply()}
}
@Composable internal fun LibreraBookmarkDialog(documentId:String,doc:LibreraDoc,page:Int,onPage:(Int)->Unit,onDismiss:()->Unit){
    val context=LocalContext.current;val scope=rememberCoroutineScope()
    val store=remember(documentId){LibreraBookmarkStore(context,documentId)}
    var entries by remember(store){mutableStateOf(store.list())}
    val first=remember{FocusRequester()};var busy by remember{mutableStateOf(false)}
    LaunchedEffect(Unit){runCatching{first.requestFocus()}}
    AlertDialog(onDismissRequest=onDismiss,title={Text(stringResource(R.string.reader_bookmarks))},text={
        Column(verticalArrangement=Arrangement.spacedBy(6.dp)){
            Button(modifier=Modifier.fillMaxWidth().focusRequester(first),enabled=!busy&&entries.none{it.page==page},onClick={
                scope.launch{busy=true;try{val hint=runCatching{doc.bookmarkHint(page)}.getOrDefault("");entries=(entries+LibreraBookmark(page,hint)).sortedBy{it.page};store.save(entries)}finally{busy=false}}
            }){Text(stringResource(R.string.reader_bookmark_add))}
            if(entries.isEmpty())Text(stringResource(R.string.reader_bookmarks_empty))
            LazyColumn(Modifier.heightIn(max=280.dp)){items(entries,key={it.page}){entry->
                Row(verticalAlignment=Alignment.CenterVertically){
                    TextButton(modifier=Modifier.weight(1f),onClick={scope.launch{val p=doc.resolveBookmark(entry.page,entry.hint);onDismiss();onPage(p)}}){Text(stringResource(R.string.reader_bookmark_page,entry.page+1))}
                    IconButton(onClick={entries=entries.filterNot{it.page==entry.page};store.save(entries)}){Icon(Icons.Filled.Delete,stringResource(R.string.reader_bookmark_remove))}
                }
            }}
        }
    },confirmButton={TextButton(onClick=onDismiss){Text(stringResource(R.string.close))}})
}
@Composable internal fun LibreraOutlineDialog(doc:LibreraDoc,onPage:(Int)->Unit,onDismiss:()->Unit){
    var rows by remember(doc){mutableStateOf<List<LibreraOutlineRow>?>(null)}
    LaunchedEffect(doc){
        try { rows=doc.outline() }
        catch(e:kotlinx.coroutines.CancellationException){throw e}
        catch(e:Exception){rows=emptyList()}
    }
    val first=remember{FocusRequester()}
    LaunchedEffect(rows){
        if(!rows.isNullOrEmpty()){
            withFrameNanos { }
            runCatching{first.requestFocus()}
        }
    }
    // Same Aurora dialog/surface and typography as the reader OLED settings.
    FluffyDialog(
        onDismissRequest=onDismiss,
        title=stringResource(R.string.pdf_outline),
        confirmButton={
            TextButton(onClick=onDismiss,colors=ButtonDefaults.textButtonColors(contentColor=MaterialTheme.colorScheme.primary)){
                Text(stringResource(R.string.close))
            }
        }
    ){
        when{
            rows==null->CircularProgressIndicator()
            rows!!.isEmpty()->Text(stringResource(R.string.pdf_outline_empty))
            else->LazyColumn(
                Modifier.fillMaxWidth().heightIn(max=340.dp),
                verticalArrangement=Arrangement.spacedBy(4.dp)
            ){
                itemsIndexed(rows!!,key={index,_->index}){i,row->
                    var focused by remember{mutableStateOf(false)}
                    val colors=MaterialTheme.colorScheme
                    val indent=(row.depth.coerceIn(0,8)*12).dp
                    val chapter=row.depth==0
                    Surface(
                        onClick={onDismiss();onPage(row.page)},
                        shape=RoundedCornerShape(8.dp),
                        color=if(focused)colors.primaryContainer.copy(alpha=0.82f) else colors.primaryContainer.copy(alpha=0.30f),
                        border=BorderStroke(if(focused)2.dp else 1.dp,if(focused)colors.primary else colors.outlineVariant.copy(alpha=0.55f)),
                        modifier=(if(i==0)Modifier.focusRequester(first) else Modifier).fillMaxWidth().onFocusChanged{focused=it.isFocused}
                    ){
                        Text(
                            text=row.title.trim(),
                            modifier=Modifier.padding(start=12.dp+indent,top=8.dp,bottom=8.dp,end=12.dp),
                            style=if(chapter)MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium,
                            color=if(chapter&&!focused)colors.primary else colors.onSurface,
                            softWrap=true
                        )
                    }
                }
            }
        }
    }
}
@Composable internal fun LibreraSearchDialog(doc:LibreraDoc,onPage:(Int)->Unit,onDismiss:()->Unit){
    var query by remember{mutableStateOf("")};var rows by remember{mutableStateOf<List<Int>?>(null)};var searching by remember{mutableStateOf(false)}
    val scope=rememberCoroutineScope()
    AlertDialog(onDismissRequest=onDismiss,title={Text(stringResource(R.string.pdf_find))},text={
        Column(verticalArrangement=Arrangement.spacedBy(8.dp)){
            OutlinedTextField(query,{query=it},singleLine=true,modifier=Modifier.fillMaxWidth())
            Button(enabled=query.isNotBlank()&&!searching,onClick={scope.launch{searching=true;rows=null;try{rows=runCatching{doc.search(query)}.getOrDefault(emptyList())}finally{searching=false}}}){Text(stringResource(R.string.pdf_find))}
            if(searching)CircularProgressIndicator()
            rows?.let{r->if(r.isEmpty())Text(stringResource(R.string.pdf_find_empty))else LazyColumn(Modifier.heightIn(max=320.dp)){items(r){page->TextButton(onClick={onDismiss();onPage(page)},modifier=Modifier.fillMaxWidth()){Text(stringResource(R.string.reader_bookmark_page,page+1))}}}}
        }
    },confirmButton={TextButton(onClick=onDismiss){Text(stringResource(R.string.close))}})
}

@Composable internal fun LibreraReflowDialog(enabled:Boolean,fontSize:Int,onDismiss:()->Unit,onApply:(Boolean,Int)->Unit){
    var active by remember{mutableStateOf(enabled)}
    var size by remember{mutableIntStateOf(fontSize)}
    val first=remember{FocusRequester()}
    LaunchedEffect(Unit){runCatching{first.requestFocus()}}
    AlertDialog(onDismissRequest=onDismiss,title={Text(stringResource(R.string.librera_text_reflow))},text={
        Column(verticalArrangement=Arrangement.spacedBy(12.dp)){
            Button(modifier=Modifier.fillMaxWidth().focusRequester(first),onClick={active=!active}){
                Text(stringResource(if(active)R.string.librera_reflow_on else R.string.librera_reflow_off))
            }
            if(active){
                Text(stringResource(R.string.librera_reflow_font_size,size))
                Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){
                    Button(enabled=size>12,onClick={size=(size-2).coerceAtLeast(12)}){Text("−")}
                    Text(size.toString())
                    Button(enabled=size<48,onClick={size=(size+2).coerceAtMost(48)}){Text("+")}
                }
                Text(stringResource(R.string.librera_reflow_description),style=MaterialTheme.typography.bodySmall)
            }
        }
    },confirmButton={Button(onClick={onApply(active,size)}){Text(stringResource(R.string.apply))}},
    dismissButton={TextButton(onClick=onDismiss){Text(stringResource(R.string.cancel))}})
}

@Composable internal fun LibreraOledSettingsDialog(brightness:Float,shift:Float,onDismiss:()->Unit,onApply:(Float,Float)->Unit){
    var selectedBrightness by remember(brightness){mutableFloatStateOf(brightness)}
    var selectedShift by remember(shift){mutableFloatStateOf(shift)}
    val first=remember{FocusRequester()}
    val second=remember{FocusRequester()}
    LaunchedEffect(Unit){runCatching{first.requestFocus()}}
    FluffyDialog(
        onDismissRequest=onDismiss,title=stringResource(R.string.librera_oled_settings),
        confirmButton={TextButton(onClick={onApply(selectedBrightness,selectedShift)},colors=ButtonDefaults.textButtonColors(contentColor=MaterialTheme.colorScheme.primary)){Text(stringResource(R.string.apply))}},
        dismissButton={TextButton(onClick=onDismiss,colors=ButtonDefaults.textButtonColors(contentColor=MaterialTheme.colorScheme.onSurfaceVariant)){Text(stringResource(R.string.cancel))}}
    ){
        Text(stringResource(R.string.setting_librera_oled_brightness),style=MaterialTheme.typography.titleSmall)
        Spacer(Modifier.height(8.dp))
        SliderSettingContent(selectedBrightness,30f,100f,5f,sliderModifier=Modifier.focusRequester(first).focusProperties{down=second}){selectedBrightness=it}
        Spacer(Modifier.height(16.dp))
        Text(stringResource(R.string.setting_librera_oled_shift),style=MaterialTheme.typography.titleSmall)
        Spacer(Modifier.height(8.dp))
        SliderSettingContent(selectedShift,1f,8f,1f,sliderModifier=Modifier.focusRequester(second).focusProperties{up=first}){selectedShift=it}
    }
}
