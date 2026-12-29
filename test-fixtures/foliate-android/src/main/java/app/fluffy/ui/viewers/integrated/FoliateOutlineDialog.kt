package app.fluffy.ui.viewers.integrated

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.*
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

internal data class FoliateOutlineItem(val title: String, val depth: Int)
/** Focus is only navigation; a chapter is opened exclusively by clicking/OK. */
@Composable
internal fun FoliateOutlineDialog(
    title: String,
    closeLabel: String,
    entries: List<FoliateOutlineItem>,
    onChoose: (Int) -> Unit,
    onDismiss: () -> Unit,
    onRowFocused: ((Int) -> Unit)? = null
) {
    val listState = rememberLazyListState()
    val requests = remember(entries.size) { List(entries.size) { FocusRequester() } }
    val closeFocus = remember { FocusRequester() }
    val scope = rememberCoroutineScope()
    var focusJob by remember { mutableStateOf<Job?>(null) }
    var lastFocused by remember { mutableIntStateOf(0) }
    val scheme = MaterialTheme.colorScheme
    fun focusRow(index: Int) {
        if(index !in entries.indices) return
        focusJob?.cancel()
        focusJob = scope.launch {
            if(listState.layoutInfo.visibleItemsInfo.none { it.index == index }) {
                // Discrete D-pad navigation should not queue smooth-scroll animations.
                listState.scrollToItem(index)
                withFrameNanos {}
            }
            runCatching { requests[index].requestFocus() }
        }
    }
    LaunchedEffect(Unit) {
        withFrameNanos {}
        if(entries.isEmpty()) runCatching { closeFocus.requestFocus() } else focusRow(0)
    }
    AlertDialog(
        onDismissRequest=onDismiss,
        title={Text(title)},
        text={
            LazyColumn(Modifier.fillMaxWidth().heightIn(max=360.dp),state=listState) {
                itemsIndexed(entries,key={index,_->index}) { index,item ->
                    var focused by remember { mutableStateOf(false) }
                    Row(
                        Modifier.fillMaxWidth().heightIn(min=38.dp)
                            .focusRequester(requests[index])
                            .onFocusChanged { f ->
                                focused=f.isFocused
                                if(f.isFocused) {lastFocused=index;onRowFocused?.invoke(index)}
                            }
                            .onPreviewKeyEvent { event ->
                                if(event.key!=Key.DirectionUp && event.key!=Key.DirectionDown) return@onPreviewKeyEvent false
                                if(event.type==KeyEventType.KeyDown) {
                                    val next=index+if(event.key==Key.DirectionDown) 1 else -1
                                    if(next in entries.indices) focusRow(next)
                                    else if(event.key==Key.DirectionDown) runCatching { closeFocus.requestFocus() }
                                }
                                true
                            }
                            .background(if(focused) scheme.primary else Color.Transparent,RoundedCornerShape(6.dp))
                            .clickable { onChoose(index) }
                            .padding(start=(8+item.depth.coerceIn(0,5)*12).dp,end=8.dp,top=8.dp,bottom=8.dp)
                    ) {
                        Text(item.title,color=if(focused) scheme.onPrimary else scheme.onSurface,
                            style=MaterialTheme.typography.bodyMedium,maxLines=2,overflow=TextOverflow.Ellipsis)
                    }
                }
            }
        },
        confirmButton={
            TextButton(onClick=onDismiss,modifier=Modifier.focusRequester(closeFocus).onPreviewKeyEvent { event ->
                if(event.key==Key.DirectionUp) {
                    if(event.type==KeyEventType.KeyDown && entries.isNotEmpty()) focusRow(lastFocused.coerceIn(entries.indices))
                    true
                } else false
            }) { Text(closeLabel) }
        }
    )
}
