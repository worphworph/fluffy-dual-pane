package app.fluffy.ui.viewers

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import app.fluffy.R
import app.fluffy.ui.dialogs.FluffyDialog
import app.fluffy.ui.dialogs.SliderSettingContent
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest

/** Match ItemPropertiesDialog's exact label/value typography and Aurora palette. */
@Composable private fun LibreraInfoLabel(text:String, modifier:Modifier=Modifier){
    Text(text,modifier=modifier,style=MaterialTheme.typography.labelMedium,
        color=MaterialTheme.colorScheme.primary,fontWeight=FontWeight.SemiBold)
}
@Composable private fun LibreraInfoValue(text:String, modifier:Modifier=Modifier){
    Text(text,modifier=modifier,style=MaterialTheme.typography.bodyMedium,color=MaterialTheme.colorScheme.onSurface,softWrap=true)
}
/** Unlike passive Info rows these are selectable: use a visible green focus outline. */
@Composable private fun LibreraInfoChoice(label:String,value:String?=null,depth:Int=0,modifier:Modifier=Modifier,onClick:()->Unit){
    var focused by remember{mutableStateOf(false)}
    val colors=MaterialTheme.colorScheme
    Surface(
        onClick=onClick,
        shape=RoundedCornerShape(8.dp),
        color=if(focused)colors.primaryContainer.copy(alpha=.55f) else Color.Transparent,
        border=BorderStroke(if(focused)2.dp else 1.dp,if(focused)colors.primary else colors.outlineVariant.copy(alpha=.5f)),
        modifier=modifier.fillMaxWidth().onFocusChanged{focused=it.isFocused}
    ){
        Row(Modifier.padding(start=8.dp+(depth.coerceIn(0,8)*12).dp,top=6.dp,bottom=6.dp,end=8.dp),
            verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
            if(value!=null){
                LibreraInfoLabel(label,Modifier.weight(1f))
                LibreraInfoValue(value)
            }else LibreraInfoValue(label,Modifier.weight(1f))
        }
    }
}

/** Compact contents row: source title and plain page number on one horizontal row.
 * Titles keep their actual hierarchy, not a new artificial grouping. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable private fun LibreraContentsRow(title:String,page:Int,depth:Int,modifier:Modifier=Modifier,onClick:()->Unit){
    var focused by remember{mutableStateOf(false)}
    val colors=MaterialTheme.colorScheme
    CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 0.dp){Surface(
        onClick=onClick,shape=RoundedCornerShape(6.dp),
        color=if(focused)colors.primaryContainer.copy(alpha=.55f) else Color.Transparent,
        border=BorderStroke(if(focused)2.dp else 1.dp,if(focused)colors.primary else colors.outlineVariant.copy(alpha=.35f)),
        modifier=modifier.fillMaxWidth().heightIn(min=30.dp).onFocusChanged{focused=it.isFocused}
    ){
        Row(Modifier.padding(start=6.dp+(depth.coerceIn(0,8)*12).dp,top=3.dp,bottom=3.dp,end=6.dp),
            verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)){
            Text(title,modifier=Modifier.weight(1f),style=MaterialTheme.typography.bodyMedium,
                color=colors.onSurface,softWrap=true)
            Text(page.toString(),style=MaterialTheme.typography.labelSmall,color=colors.onSurfaceVariant)
        }
    }}
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable private fun LibreraModeChoice(text:String,active:Boolean,modifier:Modifier=Modifier,enabled:Boolean=true,onClick:()->Unit){
    var focused by remember{mutableStateOf(false)}
    val colors=MaterialTheme.colorScheme
    CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 0.dp){Surface(
        onClick=onClick,enabled=enabled,shape=RoundedCornerShape(6.dp),
        color=if(active||focused)colors.primaryContainer.copy(alpha=if(active).85f else .45f) else Color.Transparent,
        border=BorderStroke(if(focused)2.dp else 1.dp,if(focused||active)colors.primary else colors.outlineVariant.copy(alpha=if(enabled).35f else .15f)),
        modifier=modifier.fillMaxWidth().heightIn(min=34.dp).semantics{selected=active}.onFocusChanged{focused=it.isFocused}
    ){
        Text(text,modifier=Modifier.padding(horizontal=8.dp,vertical=5.dp),
            style=MaterialTheme.typography.bodyMedium,color=if(enabled)colors.onSurface else colors.onSurface.copy(alpha=.38f))
    }}
}

internal enum class LibreraMenu { BOOKMARKS,OUTLINE,SEARCH,OLED_SETTINGS,REFLOW }
@Composable internal fun LibreraMenuItem(icon:ImageVector,label:Int,close:()->Unit,enabled:Boolean=true,action:()->Unit){
    DropdownMenuItem(text={Text(stringResource(label))},leadingIcon={Icon(icon,null)},enabled=enabled,onClick={close();action()})
}
@Composable internal fun LibreraPasswordDialog(onConfirm:(String)->Unit,onDismiss:()->Unit){
    var text by remember{mutableStateOf("")}
    AlertDialog(onDismissRequest=onDismiss,title={Text(stringResource(R.string.librera_password))},text={OutlinedTextField(text,{text=it},singleLine=true,visualTransformation=PasswordVisualTransformation())},confirmButton={Button(onClick={onConfirm(text)}){Text(stringResource(R.string.ok))}},dismissButton={TextButton(onClick=onDismiss){Text(stringResource(R.string.cancel))}})
}
internal data class LibreraBookmark(val page:Int,val hint:String)
internal fun prependReadingBookmark(entries:List<LibreraBookmark>, bookmark:LibreraBookmark):List<LibreraBookmark> =
    if (entries.any { it.page==bookmark.page }) entries else listOf(bookmark)+entries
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
    val first=remember{FocusRequester()};val close=remember{FocusRequester()}
    var busy by remember{mutableStateOf(false)}
    val initiallyEmpty = remember(store) { entries.isEmpty() }
    AlertDialog(onDismissRequest=onDismiss,title={Text(stringResource(R.string.reader_bookmarks))},text={
        LaunchedEffect(Unit) {
            androidx.compose.runtime.withFrameNanos { }
            runCatching { (if (initiallyEmpty) close else first).requestFocus() }
        }
        Column(verticalArrangement=Arrangement.spacedBy(6.dp)){
            OutlinedButton(modifier=Modifier.fillMaxWidth(),enabled=!busy&&entries.none{it.page==page},onClick={
                scope.launch{busy=true;try{val hint=runCatching{doc.bookmarkHint(page)}.getOrDefault("");entries=prependReadingBookmark(entries,LibreraBookmark(page,hint));store.save(entries)}finally{busy=false}}
            }){Text(stringResource(R.string.reader_bookmark_add))}
            if(entries.isEmpty())LibreraInfoValue(stringResource(R.string.reader_bookmarks_empty))
            LazyColumn(Modifier.heightIn(max=280.dp)){items(entries,key={it.page}){entry->
                Row(verticalAlignment=Alignment.CenterVertically){
                    LibreraInfoChoice(stringResource(R.string.reader_bookmark_page,entry.page+1),modifier=Modifier.weight(1f).then(if(entry==entries.firstOrNull())Modifier.focusRequester(first) else Modifier)){
                        scope.launch{val p=doc.resolveBookmark(entry.page,entry.hint);onDismiss();onPage(p)}
                    }
                    IconButton(onClick={entries=entries.filterNot{it.page==entry.page};store.save(entries)}){Icon(Icons.Filled.Delete,stringResource(R.string.reader_bookmark_remove))}
                }
            }}
        }
    },confirmButton={TextButton(onClick=onDismiss,modifier=Modifier.focusRequester(close)){Text(stringResource(R.string.close))}})
}
@Composable internal fun LibreraOutlineDialog(doc:LibreraDoc,onPage:(Int)->Unit,onDismiss:()->Unit){
    var rows by remember(doc){mutableStateOf<List<LibreraOutlineRow>?>(null)}
    LaunchedEffect(doc){
        try { rows=doc.outline() }
        catch(e:kotlinx.coroutines.CancellationException){throw e}
        catch(e:Exception){rows=emptyList()}
    }
    val first=remember{FocusRequester()}
    val close=remember{FocusRequester()}
    val listState=rememberLazyListState()
    LaunchedEffect(rows){
        if(!rows.isNullOrEmpty()){
            withTimeoutOrNull(1500L){snapshotFlow{listState.layoutInfo.visibleItemsInfo.any{it.index==0}}.first{it}}
            withFrameNanos { }
            runCatching{first.requestFocus()}
        }
    }
    // Standard Info AlertDialog surface, title and close style. Actual source titles/targets
    // retained; only visual whitespace is trimmed and depth is indented.
    AlertDialog(
        onDismissRequest=onDismiss,
        modifier=Modifier.widthIn(max=360.dp),
        title={Text(stringResource(R.string.pdf_outline))},
        confirmButton={TextButton(onClick=onDismiss,modifier=Modifier.focusRequester(close)){Text(stringResource(R.string.close))}},
        text={
            when{
                rows==null->CircularProgressIndicator()
                rows!!.isEmpty()->Text(stringResource(R.string.pdf_outline_empty),style=MaterialTheme.typography.bodyMedium)
                else->LazyColumn(
                    Modifier.fillMaxWidth().heightIn(max=360.dp),state=listState,
                    verticalArrangement=Arrangement.spacedBy(2.dp)
                ){
                    itemsIndexed(rows!!,key={index,_->index}){i,row->
                        val modifier=(if(i==0)Modifier.focusRequester(first) else Modifier)
                            .then(if(i==rows!!.lastIndex)Modifier.focusProperties{down=close} else Modifier)
                        LibreraContentsRow(
                            title=row.title.trim(),page=row.page+1,
                            depth=row.depth,modifier=modifier
                        ){onDismiss();onPage(row.page)}
                    }
                }
            }
        }
    )
}
@Composable internal fun LibreraSearchDialog(doc:LibreraDoc,onPage:(Int)->Unit,onDismiss:()->Unit){
    var query by remember{mutableStateOf("")};var rows by remember{mutableStateOf<List<Int>?>(null)};var searching by remember{mutableStateOf(false)}
    val scope=rememberCoroutineScope()
    AlertDialog(onDismissRequest=onDismiss,title={Text(stringResource(R.string.pdf_find))},text={
        Column(verticalArrangement=Arrangement.spacedBy(8.dp)){
            OutlinedTextField(query,{query=it},singleLine=true,modifier=Modifier.fillMaxWidth(),textStyle=MaterialTheme.typography.bodyMedium.copy(color=MaterialTheme.colorScheme.onSurface))
            OutlinedButton(enabled=query.isNotBlank()&&!searching,onClick={scope.launch{searching=true;rows=null;try{rows=runCatching{doc.search(query)}.getOrDefault(emptyList())}finally{searching=false}}}){Text(stringResource(R.string.pdf_find))}
            if(searching)CircularProgressIndicator()
            rows?.let{r->if(r.isEmpty())LibreraInfoValue(stringResource(R.string.pdf_find_empty))else LazyColumn(Modifier.heightIn(max=320.dp),verticalArrangement=Arrangement.spacedBy(4.dp)){items(r){page->LibreraInfoChoice(stringResource(R.string.reader_bookmark_page,page+1)){onDismiss();onPage(page)}}}}
        }
    },confirmButton={TextButton(onClick=onDismiss){Text(stringResource(R.string.close))}})
}

@Composable internal fun LibreraReflowDialog(mode:LibreraReflowMode,fontSize:Int,allowReflow:Boolean=true,scrollSpeedPercent:Int,onScrollSpeedChange:(Int)->Unit,onDismiss:()->Unit,onApply:(LibreraReflowMode,Int)->Unit){
    var size by remember{mutableIntStateOf(fontSize)}
    val current=remember{FocusRequester()}
    val speedFocus=remember{FocusRequester()}
    LaunchedEffect(Unit){runCatching{current.requestFocus()}}
    AlertDialog(
        modifier=Modifier.widthIn(max=320.dp),onDismissRequest=onDismiss,
        title={Text(stringResource(R.string.librera_text_reflow))},
        text={
            Column(verticalArrangement=Arrangement.spacedBy(2.dp)){
                val options=listOf(LibreraReflowMode.OFF to R.string.librera_reflow_mode_off,
                    LibreraReflowMode.BOOK to R.string.librera_reflow_mode_book,LibreraReflowMode.PAGE to R.string.librera_reflow_mode_page)
                options.forEach{(choice,label)->
                    val selected=if(allowReflow)mode==choice else choice==LibreraReflowMode.OFF
                    LibreraModeChoice(stringResource(label),active=selected,
                        modifier=if(selected)Modifier.focusRequester(current).focusProperties{if(!allowReflow)down=speedFocus} else Modifier,
                        enabled=choice==LibreraReflowMode.OFF||(allowReflow&&LibreraPageWrapFeature.effective(choice)==choice)){onApply(choice,size)}
                }
                Spacer(Modifier.height(4.dp))
                if(allowReflow)LibreraInfoLabel(stringResource(R.string.librera_reflow_font_size,size))
                else Text(stringResource(R.string.librera_reflow_font_size,size),style=MaterialTheme.typography.labelMedium,color=MaterialTheme.colorScheme.onSurface.copy(alpha=.38f),fontWeight=FontWeight.SemiBold)
                Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
                    OutlinedButton(modifier=Modifier.focusProperties{down=speedFocus},enabled=allowReflow&&size>12,onClick={size=(size-2).coerceAtLeast(12)}){Text("−")}
                    OutlinedButton(modifier=Modifier.focusProperties{down=speedFocus},enabled=allowReflow&&size<48,onClick={size=(size+2).coerceAtMost(48)}){Text("+")}
                }
                LibreraInfoLabel(stringResource(R.string.librera_scroll_speed))
                SliderSettingContent(scrollSpeedPercent.toFloat(),LibreraScrollSpeed.MIN.toFloat(),LibreraScrollSpeed.MAX.toFloat(),LibreraScrollSpeed.STEP.toFloat(),
                    sliderModifier=Modifier.focusRequester(speedFocus),compact=true,valueFormatter={"${it.toInt()}%"}){onScrollSpeedChange(it.toInt())}
            }
        },
        confirmButton={TextButton(onClick=onDismiss){Text(stringResource(R.string.close))}}
    )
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
        LibreraInfoLabel(stringResource(R.string.setting_librera_oled_brightness))
        Spacer(Modifier.height(8.dp))
        SliderSettingContent(selectedBrightness,30f,100f,5f,sliderModifier=Modifier.focusRequester(first).focusProperties{down=second}){selectedBrightness=it}
        Spacer(Modifier.height(16.dp))
        LibreraInfoLabel(stringResource(R.string.setting_librera_oled_shift))
        Spacer(Modifier.height(8.dp))
        SliderSettingContent(selectedShift,1f,8f,1f,sliderModifier=Modifier.focusRequester(second).focusProperties{up=first}){selectedShift=it}
    }
}
