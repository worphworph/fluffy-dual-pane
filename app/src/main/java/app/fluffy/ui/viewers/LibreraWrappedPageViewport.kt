package app.fluffy.ui.viewers

import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import app.fluffy.ui.util.PdfColorMatrix
import app.fluffy.ui.util.PdfColorMode
import kotlinx.coroutines.CancellationException

/**
 * A temporary logical source page reflows into native vertical slices. The baseline
 * pager owns original numbering/TOC/bookmarks; this list never changes source page.
 * Only the current slice(s) are rendered, through the same native engine.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LibreraWrappedPageViewport(
    doc:LibreraDoc,info:LibreraPageWrapInfo,viewportW:Int,viewportH:Int,
    darkMode:Boolean,colorMode:PdfColorMode,readerResumed:Boolean,scrollSpeedPercent:Int,
    onBoundary:(Int)->Unit,onRenderFailed:()->Unit,
    onHandlers:(((Int,Boolean)->Unit)?,((Int)->Unit)?,(()->Unit)?)->Unit
){
    val density=LocalDensity.current
    val ctx=LocalContext.current
    val scope=rememberCoroutineScope()
    val currentSpeed by rememberUpdatedState(scrollSpeedPercent)
    val boundary by rememberUpdatedState(onBoundary)
    val renderFailed by rememberUpdatedState(onRenderFailed)
    val handlers by rememberUpdatedState(onHandlers)
    val state=key(info.token){rememberLazyListState()}
    val motion=remember(info.token){LibreraPanMotion(ctx,scope)}
    val maxScroll=((info.subpageCount-1).toLong()*viewportH).coerceIn(0,Int.MAX_VALUE.toLong()).toInt()
    val midpoint=(maxScroll+1)/2
    fun absolute()=(state.firstVisibleItemIndex.toLong()*viewportH+state.firstVisibleItemScrollOffset).coerceIn(0,maxScroll.toLong()).toFloat()
    DisposableEffect(info.token,viewportW,viewportH,readerResumed){
        if(readerResumed){
            handlers(move@{direction,repeated->
                val from=absolute()
                if(direction<0&&from<=0f||direction>0&&from>=maxScroll.toFloat()){
                    if(!repeated)boundary(direction)
                    return@move
                }
                val step=LibreraPanBounds.step(viewportW,viewportH)
                motion.move(Offset(0f,midpoint-from),0,-direction*step,LibreraPanBounds(0,midpoint),repeated,currentSpeed){offset->
                    val target=(midpoint-offset.y).coerceIn(0f,maxScroll.toFloat())
                    state.scrollBy(target-absolute())
                }
            },{direction->motion.release(0,-direction)},{motion.stop()})
        }else motion.stop()
        onDispose{motion.stop();handlers(null,null,null)}
    }
    val itemHeight=with(density){viewportH.toDp()}
    val filter=remember(darkMode,colorMode){if(darkMode)PdfColorMatrix.forMode(colorMode)?.let{ColorFilter.colorMatrix(it)} else null}
    LazyColumn(Modifier.fillMaxSize(),state=state){
        items(info.subpageCount,key={it}){index->
            val image by produceState<android.graphics.Bitmap?>(null,doc,info.token,index,viewportW,viewportH){
                try{value=doc.renderWrapped(info,index,viewportW,viewportH);if(value==null)renderFailed()}
                catch(e:CancellationException){throw e}
                catch(e:Exception){renderFailed()}
                catch(e:OutOfMemoryError){renderFailed()}
            }
            Box(Modifier.fillMaxWidth().height(itemHeight),contentAlignment=Alignment.Center){
                val bitmap=image
                if(bitmap==null)CircularWavyProgressIndicator()
                else Image(bitmap.asImageBitmap(),contentDescription=null,contentScale=ContentScale.Fit,
                    colorFilter=filter,modifier=Modifier.fillMaxSize())
            }
        }
    }
}
