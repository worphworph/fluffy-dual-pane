package app.fluffy.ui.screens

import androidx.compose.foundation.focusable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed as rowItemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.key.*
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.fluffy.R
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** Pure navigation logic: no wrap into an unintended row or out of the dialog. */
internal enum class ShortcutDirection { LEFT, RIGHT, UP, DOWN }
internal object ShortcutGridNavigation {
    fun reachesTopColor(index: Int, count: Int, columns: Int, direction: ShortcutDirection): Boolean =
        direction == ShortcutDirection.RIGHT && index in 0 until count && columns > 0 && target(index,count,columns,direction) == null

    fun target(index: Int, count: Int, columns: Int, direction: ShortcutDirection): Int? {
        if(index !in 0 until count || columns <= 0) return null
        val column=index%columns
        return when(direction) {
            ShortcutDirection.LEFT -> if(column>0)index-1 else null
            ShortcutDirection.RIGHT -> if(column<columns-1 && index<count-1)index+1 else null
            ShortcutDirection.UP -> if(index>=columns)index-columns else null
            ShortcutDirection.DOWN -> if((index/columns+1)*columns<count)minOf(index+columns,count-1) else null
        }
    }
}
private fun direction(key: Key): ShortcutDirection? = when(key) {
    Key.DirectionLeft -> ShortcutDirection.LEFT
    Key.DirectionRight -> ShortcutDirection.RIGHT
    Key.DirectionUp -> ShortcutDirection.UP
    Key.DirectionDown -> ShortcutDirection.DOWN
    else -> null
}

@Composable
private fun pickerPolish() = LocalConfiguration.current.locales[0].language == "pl"

@Composable
internal fun ShortcutIconDialog(
    selectedId: String?,
    selectedColorId: String?,
    recentColors: List<String>,
    onSelect: (icon: String, color: String?, recentCustom: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val polish=pickerPolish()
    val catalog=ShortcutIconCatalog.groups
    var category by remember { mutableStateOf(ShortcutIconCatalog.ALL) }
    val searchState = rememberTextFieldState()
    val query = searchState.text.toString().take(100)
    var draftColor by remember(selectedColorId) { mutableStateOf(ShortcutIconColorIds.normalize(selectedColorId)) }
    var recentCustom by remember { mutableStateOf(false) }
    var colorPicker by remember { mutableStateOf(false) }
    val filtered=remember(category,query) { ShortcutIconCatalog.filter(category,query) }
    val columns=6
    val gridState=rememberLazyGridState()
    val categoryState=rememberLazyListState()
    val requesters=remember(filtered) { List(filtered.size) { FocusRequester() } }
    val categoryRequesters=remember { List(catalog.size) { FocusRequester() } }
    val searchRequester=remember { FocusRequester() }
    val colorRequester=remember { FocusRequester() }
    val scope=rememberCoroutineScope()
    val keyboard=LocalSoftwareKeyboardController.current
    var task by remember { mutableStateOf<Job?>(null) }
    var initialized by remember { mutableStateOf(false) }
    var lastGridIndex by remember { mutableIntStateOf(0) }
    val scheme=MaterialTheme.colorScheme
    val chosenTint=shortcutIconTint(draftColor,scheme)

    fun focusGrid(index: Int) {
        if(index !in filtered.indices) return
        task?.cancel()
        task=scope.launch {
            if(gridState.layoutInfo.visibleItemsInfo.none { it.index==index })
                gridState.scrollToItem(index-index%columns)
            withFrameNanos { }
            runCatching { requesters[index].requestFocus() }
        }
    }
    fun focusCategory(index: Int) {
        if(index !in catalog.indices) return
        task?.cancel()
        task=scope.launch {
            if(categoryState.layoutInfo.visibleItemsInfo.none { it.index==index }) categoryState.scrollToItem(index)
            withFrameNanos { }
            runCatching { categoryRequesters[index].requestFocus() }
        }
    }
    fun selectedCategoryIndex() = catalog.indexOfFirst { it.id==category }.coerceAtLeast(0)
    fun selectedIconIndex() = filtered.indexOfFirst { it.id==ShortcutIconIds.normalize(selectedId) }.coerceAtLeast(0)
    Dialog(onDismissRequest=onDismiss, properties=DialogProperties(usePlatformDefaultWidth=false)) {
        LaunchedEffect(filtered) {
            task?.cancel()
            if(!initialized) {
                initialized=true
                if(filtered.isNotEmpty()) {
                    val initial=selectedIconIndex()
                    lastGridIndex=initial
                    gridState.scrollToItem(initial-initial%columns)
                    withFrameNanos { }
                    runCatching { requesters[initial].requestFocus() }
                }
            } else if(filtered.isNotEmpty()) { lastGridIndex=0; gridState.scrollToItem(0) }
        }
        Surface(
            modifier=Modifier.widthIn(max=650.dp).fillMaxWidth(0.94f),
            shape=RoundedCornerShape(12.dp),
            color=AlertDialogDefaults.containerColor,
            contentColor=AlertDialogDefaults.textContentColor,
            tonalElevation=AlertDialogDefaults.TonalElevation
        ) {
            Column(Modifier.padding(12.dp), verticalArrangement=Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.quick_change_icon), style=MaterialTheme.typography.titleMedium,
                    color=AlertDialogDefaults.titleContentColor)
                Row(Modifier.fillMaxWidth(), horizontalArrangement=Arrangement.spacedBy(8.dp), verticalAlignment=Alignment.CenterVertically) {
                    OutlinedTextField(
                        state=searchState, lineLimits=TextFieldLineLimits.SingleLine,
                        leadingIcon={ Icon(Icons.Default.Search,null) },
                        label={ Text(if(polish)"Szukaj ikony (np. EPUB, dysk, Drive)" else "Search icons (e.g. EPUB, disk, Drive)") },
                        keyboardOptions=KeyboardOptions(imeAction=ImeAction.Search, showKeyboardOnFocus=false),
                        onKeyboardAction={ keyboard?.hide(); focusGrid(0) },
                        modifier=Modifier.weight(1f).focusRequester(searchRequester)
                            .onPreviewKeyEvent { event ->
                                when(event.key) {
                                    Key.DirectionCenter -> { if(event.type==KeyEventType.KeyDown)keyboard?.show(); true }
                                    Key.DirectionUp -> { if(event.type==KeyEventType.KeyDown) { keyboard?.hide(); runCatching { colorRequester.requestFocus() } }; true }
                                    Key.DirectionRight -> {
                                        if(searchState.selection.end==searchState.text.length) {
                                            if(event.type==KeyEventType.KeyDown) { keyboard?.hide();runCatching{colorRequester.requestFocus()} }
                                            true
                                        } else false
                                    }
                                    Key.DirectionDown -> { if(event.type==KeyEventType.KeyDown) { keyboard?.hide(); focusCategory(selectedCategoryIndex()) }; true }
                                    else -> false
                                }
                            }
                    )
                    var colorFocused by remember { mutableStateOf(false) }
                    Card(onClick={ keyboard?.hide(); colorPicker=true },
                        modifier=Modifier.focusRequester(colorRequester).onFocusChanged { colorFocused=it.isFocused }
                            .onPreviewKeyEvent { event ->
                                when(event.key) {
                                    Key.DirectionLeft -> { if(event.type==KeyEventType.KeyDown)runCatching{searchRequester.requestFocus()};true }
                                    Key.DirectionDown -> { if(event.type==KeyEventType.KeyDown) {
                                        if(filtered.isEmpty())focusCategory(selectedCategoryIndex()) else focusGrid(lastGridIndex.coerceIn(filtered.indices))
                                    };true }
                                    else -> false
                                }
                            },
                        colors=CardDefaults.cardColors(containerColor=if(colorFocused) scheme.primaryContainer else scheme.surfaceContainerHighest)) {
                        Row(Modifier.padding(horizontal=10.dp,vertical=6.dp), verticalAlignment=Alignment.CenterVertically,
                            horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Default.Palette,null,tint=chosenTint)
                            Text(if(polish)"Kolor ikony" else "Icon color",style=MaterialTheme.typography.labelMedium)
                            Text(draftColor ?: if(polish)"Auto" else "Auto",style=MaterialTheme.typography.labelSmall)
                        }
                    }
                }
                LazyRow(state=categoryState,horizontalArrangement=Arrangement.spacedBy(6.dp),modifier=Modifier.fillMaxWidth()) {
                    rowItemsIndexed(catalog,key={_,item->item.id}) { index, group ->
                        var focused by remember { mutableStateOf(false) }
                        Card(onClick={ category=group.id; keyboard?.hide() },
                            modifier=Modifier.height(36.dp).focusRequester(categoryRequesters[index]).onFocusChanged {focused=it.isFocused}
                                .onPreviewKeyEvent { event ->
                                    val dir=direction(event.key) ?: return@onPreviewKeyEvent false
                                    if(event.type==KeyEventType.KeyDown) when(dir) {
                                        ShortcutDirection.LEFT -> focusCategory(index-1)
                                        ShortcutDirection.RIGHT -> focusCategory(index+1)
                                        ShortcutDirection.UP -> runCatching { colorRequester.requestFocus() }
                                        ShortcutDirection.DOWN -> focusGrid(0)
                                    }
                                    true
                                },
                            colors=CardDefaults.cardColors(containerColor=if(focused) scheme.primaryContainer else scheme.surfaceContainerHighest)) {
                            Box(Modifier.fillMaxHeight().padding(horizontal=10.dp), contentAlignment=Alignment.Center) {
                                Text(group.display(polish), style=MaterialTheme.typography.labelMedium,
                                    fontWeight=if(category==group.id)FontWeight.Bold else FontWeight.Normal,
                                    color=if(category==group.id)scheme.primary else scheme.onSurface)
                            }
                        }
                    }
                }
                Text(if(polish)"Ikony: ${filtered.size} / ${ShortcutIconCatalog.entries.size}" else "Icons: ${filtered.size} / ${ShortcutIconCatalog.entries.size}",
                    style=MaterialTheme.typography.labelSmall,color=scheme.onSurfaceVariant)
                if(filtered.isEmpty()) {
                    Box(Modifier.fillMaxWidth().height(280.dp), contentAlignment=Alignment.Center) {
                        Text(if(polish)"Nie znaleziono ikon" else "No matching icons")
                    }
                } else LazyVerticalGrid(
                    columns=GridCells.Fixed(columns), state=gridState, modifier=Modifier.fillMaxWidth().height(280.dp),
                    horizontalArrangement=Arrangement.spacedBy(8.dp), verticalArrangement=Arrangement.spacedBy(8.dp)
                ) {
                    itemsIndexed(filtered,key={_,item->item.id}) { index,entry ->
                        var focused by remember { mutableStateOf(false) }
                        val legacyLabel=entry.legacyLabel
                        val label=if(legacyLabel!=null)stringResource(legacyLabel) else entry.display(polish)
                        Card(onClick={ keyboard?.hide(); onSelect(entry.id,draftColor,recentCustom) },
                            modifier=Modifier.height(70.dp).focusRequester(requesters[index]).onFocusChanged { focused=it.isFocused; if(focused)lastGridIndex=index }
                                .onPreviewKeyEvent { event ->
                                    val dir=direction(event.key) ?: return@onPreviewKeyEvent false
                                    if(event.type==KeyEventType.KeyDown) {
                                        val next=ShortcutGridNavigation.target(index,filtered.size,columns,dir)
                                        if(next!=null)focusGrid(next)
                                        else if(dir==ShortcutDirection.UP)focusCategory(selectedCategoryIndex())
                                        else if(ShortcutGridNavigation.reachesTopColor(index,filtered.size,columns,dir)) runCatching { colorRequester.requestFocus() }
                                    }
                                    true
                                },
                            colors=CardDefaults.cardColors(containerColor=if(focused)scheme.primaryContainer else scheme.surfaceContainerHighest)) {
                            Column(Modifier.fillMaxSize().padding(6.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center) {
                                Icon(shortcutIconVector(entry.id),contentDescription=label,modifier=Modifier.size(27.dp),tint=chosenTint)
                                Text(label,style=MaterialTheme.typography.labelSmall,color=scheme.onSurface,maxLines=1,overflow=TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        }
        if(colorPicker) ShortcutIconColorDialog(
            iconId=ShortcutIconIds.normalize(selectedId), selectedColorId=draftColor, recent=recentColors,
            onChoose={ color, custom -> draftColor=color; recentCustom=custom; colorPicker=false; scope.launch {withFrameNanos{};runCatching{colorRequester.requestFocus()}} },
            onDismiss={ colorPicker=false; scope.launch {withFrameNanos{};runCatching{colorRequester.requestFocus()}} }
        )
    }
}

@Composable
internal fun ShortcutIconColorDialog(
    iconId: String, selectedColorId: String?, recent: List<String>,
    backgroundMode: Boolean = false, automaticColor: Color? = null,
    onChoose: (String?, Boolean) -> Unit, onDismiss: () -> Unit
) {
    val polish=pickerPolish()
    val scheme=MaterialTheme.colorScheme
    val palette=remember(scheme,polish,recent) { shortcutThemePalette(scheme,polish,recent) }
    var custom by remember { mutableStateOf(false) }
    Dialog(onDismissRequest={ if(custom)custom=false else onDismiss() },properties=DialogProperties(usePlatformDefaultWidth=false)) {
        Surface(modifier=Modifier.widthIn(max=630.dp).fillMaxWidth(0.94f),shape=RoundedCornerShape(12.dp),
            color=AlertDialogDefaults.containerColor,contentColor=AlertDialogDefaults.textContentColor,
            tonalElevation=AlertDialogDefaults.TonalElevation) {
            if(custom) ShortcutCustomColorEditor(iconId,selectedColorId,backgroundMode,automaticColor,onApply={ onChoose(it,true) },onBack={custom=false})
            else {
                val columns=5
                val state=rememberLazyGridState()
                val requests=remember(palette){List(palette.size){FocusRequester()}}
                val customRequest=remember { FocusRequester() }
                val scope=rememberCoroutineScope()
                var task by remember { mutableStateOf<Job?>(null) }
                fun focusItem(index:Int) {
                    if(index !in palette.indices)return
                    task?.cancel();task=scope.launch {
                        if(state.layoutInfo.visibleItemsInfo.none{it.index==index})state.scrollToItem(index-index%columns)
                        withFrameNanos{}
                        runCatching{requests[index].requestFocus()}
                    }
                }
                LaunchedEffect(Unit){
                    val selected=palette.indexOfFirst { it.id==selectedColorId }
                    if(selected>=0) {state.scrollToItem(selected-selected%columns);withFrameNanos{};runCatching{requests[selected].requestFocus()}}
                    else {withFrameNanos{};runCatching{customRequest.requestFocus()}}
                }
                Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                    Text(if(backgroundMode) {if(polish)"Kolor tła" else "Background color"} else if(polish)"Kolory motywu" else "Theme colors",style=MaterialTheme.typography.titleMedium)
                    Text(if(polish)"Podgląd na tle kafelka szybkiego dostępu" else "Preview on the Quick Access tile background",
                        style=MaterialTheme.typography.labelSmall,color=scheme.onSurfaceVariant)
                    LazyVerticalGrid(columns=GridCells.Fixed(columns),state=state,modifier=Modifier.fillMaxWidth().height(280.dp),
                        horizontalArrangement=Arrangement.spacedBy(6.dp),verticalArrangement=Arrangement.spacedBy(6.dp)) {
                        itemsIndexed(palette,key={_,item->item.id ?: "auto"}) { index,item ->
                            var focused by remember { mutableStateOf(false) }
                            val previewBg=if(backgroundMode) shortcutBackgroundColor(item.id) ?: automaticColor ?: scheme.surfaceContainerHighest else scheme.surfaceContainerHighest
                            val tint=if(backgroundMode) quickContrastText(previewBg) else shortcutIconTint(item.id,scheme)
                            Card(onClick={onChoose(item.id,item.recent)},modifier=Modifier.height(82.dp).focusRequester(requests[index])
                                .onFocusChanged{focused=it.isFocused}.onPreviewKeyEvent{event->
                                    val dir=direction(event.key) ?: return@onPreviewKeyEvent false
                                    if(event.type==KeyEventType.KeyDown){
                                        val next=ShortcutGridNavigation.target(index,palette.size,columns,dir)
                                        if(next!=null)focusItem(next)
                                        else if(dir==ShortcutDirection.DOWN)runCatching{customRequest.requestFocus()}
                                    }
                                    true
                                },colors=CardDefaults.cardColors(containerColor=if(focused)scheme.primaryContainer else scheme.surfaceContainerHighest)){
                                Column(Modifier.fillMaxSize().padding(4.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center){
                                    Surface(color=previewBg,shape=RoundedCornerShape(6.dp)){
                                        Box(Modifier.size(32.dp),contentAlignment=Alignment.Center){Icon(shortcutIconVector(iconId),null,tint=tint,modifier=Modifier.size(24.dp))}
                                    }
                                    Text(item.label,style=MaterialTheme.typography.labelSmall,maxLines=2,overflow=TextOverflow.Ellipsis)
                                    Text(item.id ?: if(polish)"Auto" else "Auto",style=MaterialTheme.typography.labelSmall,color=scheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                    Button(onClick={custom=true},modifier=Modifier.fillMaxWidth().focusRequester(customRequest)
                        .onPreviewKeyEvent{event->if(event.key==Key.DirectionUp){if(event.type==KeyEventType.KeyDown)focusItem(palette.lastIndex);true}else false}){
                        Text(if(polish)"Własny kolor (RGB / HEX)" else "Custom color (RGB / HEX)")
                    }
                }
            }
        }
    }
}

@Composable
private fun ShortcutCustomColorEditor(iconId:String, selectedColorId:String?, backgroundMode:Boolean, automaticColor:Color?, onApply:(String)->Unit, onBack:()->Unit){
    val polish=pickerPolish()
    val scheme=MaterialTheme.colorScheme
    val keyboard=LocalSoftwareKeyboardController.current
    val initial=selectedColorId ?: shortcutColorHex(if(backgroundMode) automaticColor ?: scheme.surfaceContainerHighest else scheme.primary)
    var hex by remember { mutableStateOf(initial) }
    var lastValid by remember { mutableStateOf(initial) }
    val parsed=ShortcutIconColorIds.input(hex)
    val rgb=ShortcutIconColorIds.rgb(parsed ?: lastValid) ?: listOf(0,0,0)
    val bg=if(backgroundMode) shortcutBackgroundColor(parsed ?: lastValid) ?: scheme.surfaceContainerHighest else scheme.surfaceContainerHighest
    val tint=if(backgroundMode) quickContrastText(bg) else shortcutIconTint(parsed ?: lastValid,scheme)
    val contrast=(maxOf(tint.luminance(),bg.luminance())+.05f)/(minOf(tint.luminance(),bg.luminance())+.05f)
    val hueFocus=remember{FocusRequester()}
    val channelFocus=remember{List(3){FocusRequester()}}
    val hexFocus=remember{FocusRequester()}
    val applyFocus=remember{FocusRequester()}
    LaunchedEffect(Unit){withFrameNanos{};runCatching{hueFocus.requestFocus()}}
    fun adjust(index:Int,delta:Int){
        val next=rgb.toMutableList();next[index]=(next[index]+delta).coerceIn(0,255)
        val v=ShortcutIconColorIds.hex(next[0],next[1],next[2]);hex=v;lastValid=v
    }
    Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
        Text(if(polish)"Własny kolor" else "Custom color",style=MaterialTheme.typography.titleMedium)
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)){
            Surface(color=bg,shape=RoundedCornerShape(8.dp)){Box(Modifier.size(64.dp),contentAlignment=Alignment.Center){Icon(shortcutIconVector(iconId),null,tint=tint,modifier=Modifier.size(36.dp))}}
            Column{Text(parsed ?: lastValid);Text(if(contrast<3f) {if(polish)"Niski kontrast na tle kafelka" else "Low contrast on tile background"} else {if(polish)"Podgląd koloru" else "Color preview"},style=MaterialTheme.typography.labelSmall)}
        }
        Text(if(polish)"Strzałki lewo/prawo zmieniają barwę lub składową. Przytrzymaj, aby przyspieszyć." else "Left/right adjusts hue or a channel. Hold to accelerate.",style=MaterialTheme.typography.labelSmall)
        val hue=ShortcutIconColorIds.hsv(parsed ?: lastValid).hue
        var hueFocused by remember { mutableStateOf(false) }
        Surface(color=if(hueFocused)scheme.primaryContainer else scheme.surfaceContainerHighest,shape=RoundedCornerShape(8.dp),
            modifier=Modifier.fillMaxWidth().focusRequester(hueFocus).onFocusChanged { hueFocused=it.isFocused }
                .onPreviewKeyEvent { event ->
                    val dir=direction(event.key) ?: return@onPreviewKeyEvent false
                    if(event.type==KeyEventType.KeyDown)when(dir){
                        ShortcutDirection.LEFT,ShortcutDirection.RIGHT -> {
                            val step=if(event.nativeKeyEvent.repeatCount>5)30f else 12f
                            val v=ShortcutIconColorIds.withHue(parsed ?: lastValid,hue+if(dir==ShortcutDirection.RIGHT)step else -step)
                            hex=v;lastValid=v
                        }
                        ShortcutDirection.DOWN -> runCatching { channelFocus[0].requestFocus() }
                        ShortcutDirection.UP -> Unit
                    }
                    true
                }.focusable()){
            Column(Modifier.padding(horizontal=10.dp,vertical=6.dp),verticalArrangement=Arrangement.spacedBy(4.dp)){
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){
                    Text(if(polish)"Barwa" else "Hue");Text("${hue.toInt()}°",style=MaterialTheme.typography.labelMedium)
                }
                BoxWithConstraints(Modifier.fillMaxWidth().height(18.dp).background(
                    Brush.horizontalGradient(listOf(Color.Red,Color.Yellow,Color.Green,Color.Cyan,Color.Blue,Color.Magenta,Color.Red)),
                    RoundedCornerShape(4.dp))){
                    Box(Modifier.offset(x=(maxWidth-6.dp)*(hue/360f)).width(6.dp).fillMaxHeight()
                        .background(Color.White,RoundedCornerShape(2.dp)).border(1.dp,Color.Black,RoundedCornerShape(2.dp)))
                }
            }
        }
        val labels=if(polish)listOf("Czerwony","Zielony","Niebieski") else listOf("Red","Green","Blue")
        labels.forEachIndexed{index,label->
            var focused by remember{mutableStateOf(false)}
            Surface(color=if(focused)scheme.primaryContainer else scheme.surfaceContainerHighest,shape=RoundedCornerShape(8.dp),
                modifier=Modifier.fillMaxWidth().height(40.dp).focusRequester(channelFocus[index]).onFocusChanged{focused=it.isFocused}
                    .onPreviewKeyEvent{event->
                        val dir=direction(event.key) ?: return@onPreviewKeyEvent false
                        if(event.type==KeyEventType.KeyDown)when(dir){
                            ShortcutDirection.LEFT -> adjust(index,if(event.nativeKeyEvent.repeatCount>7)-8 else -1)
                            ShortcutDirection.RIGHT -> adjust(index,if(event.nativeKeyEvent.repeatCount>7)8 else 1)
                            ShortcutDirection.UP -> if(index>0)runCatching{channelFocus[index-1].requestFocus()} else runCatching{hueFocus.requestFocus()}
                            ShortcutDirection.DOWN -> if(index<2)runCatching{channelFocus[index+1].requestFocus()} else runCatching{hexFocus.requestFocus()}
                        }
                        true
                    }.focusable()){
                Row(Modifier.fillMaxSize().padding(horizontal=12.dp),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically){
                    Text(label);Text("◀  ${rgb[index]}  ▶",fontWeight=FontWeight.SemiBold)
                }
            }
        }
        OutlinedTextField(value=hex,onValueChange={ value ->
            if(value.length<=7 && value.all{it=='#'||it in '0'..'9'||it in 'a'..'f'||it in 'A'..'F'}){
                hex=value;ShortcutIconColorIds.input(value)?.let{lastValid=it}
            }
        },singleLine=true,label={Text("HEX #RRGGBB")},isError=parsed==null,
            keyboardOptions=KeyboardOptions(imeAction=ImeAction.Done),
            keyboardActions=KeyboardActions(onDone={keyboard?.hide();parsed?.let(onApply)}),
            modifier=Modifier.fillMaxWidth().focusRequester(hexFocus).onPreviewKeyEvent{event->
                when(event.key){
                    Key.DirectionUp->{if(event.type==KeyEventType.KeyDown){keyboard?.hide();runCatching{channelFocus[2].requestFocus()}};true}
                    Key.DirectionDown->{if(event.type==KeyEventType.KeyDown){keyboard?.hide();runCatching{applyFocus.requestFocus()}};true}
                    else->false
                }
            })
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
            OutlinedButton(onClick={keyboard?.hide();onBack()},modifier=Modifier.weight(1f)){Text(if(polish)"Wstecz" else "Back")}
            Button(onClick={keyboard?.hide();parsed?.let(onApply)},enabled=parsed!=null,modifier=Modifier.weight(1f).focusRequester(applyFocus)
                .onPreviewKeyEvent{event->if(event.key==Key.DirectionUp){if(event.type==KeyEventType.KeyDown)runCatching{hexFocus.requestFocus()};true}else false}){
                Text(if(polish)"Użyj koloru" else "Use color")
            }
        }
    }
}
