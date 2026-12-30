package app.fluffy.ui.viewers

import android.widget.Toast
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import app.fluffy.R
import app.fluffy.ui.util.PdfColorMode
import kotlin.math.roundToInt

/** Optional current-source-page reflow. The existing PAGE choice is its only user control.
 * Flip ENABLED to false to disable this experiment without changing OFF or BOOK. */
internal object LibreraPageWrapFeature {
    const val ENABLED=true
    fun effective(mode:LibreraReflowMode, enabled:Boolean=ENABLED)=if(!enabled&&mode==LibreraReflowMode.PAGE)LibreraReflowMode.OFF else mode
    fun isSelected(mode:LibreraReflowMode)=ENABLED&&mode==LibreraReflowMode.PAGE

    class State {
        var statusPage by mutableStateOf(-1)
        var available by mutableStateOf(false)
        var move:((Int,Boolean)->Unit)? by mutableStateOf(null)
        var release:((Int)->Unit)? by mutableStateOf(null)
        var cancel:(()->Unit)? by mutableStateOf(null)
        fun isActive(mode:LibreraReflowMode,page:Int)=isSelected(mode)&&statusPage==page&&available
        fun isPending(mode:LibreraReflowMode,page:Int)=isSelected(mode)&&statusPage!=page
        fun isReflowView(mode:LibreraReflowMode,page:Int)=isActive(mode,page)||isPending(mode,page)
    }

    /** Returns true only when the PAGE component supplies this viewport. Otherwise
     * the unchanged original-layout viewport is responsible for drawing it. */
    @Composable fun Content(
        state:State,doc:LibreraDoc,page:Int,selectedMode:LibreraReflowMode,textSize:Int,
        isCurrent:Boolean,isStillCurrent:()->Boolean,viewportW:Int,viewportH:Int,
        darkMode:Boolean,colorMode:PdfColorMode,readerResumed:Boolean,scrollSpeedPercent:Int,
        onStart:()->Unit,onBoundary:(Int)->Unit,onCloseFailed:(LibreraPageWrapInfo)->Unit
    ):Boolean {
        if(!ENABLED||selectedMode!=LibreraReflowMode.PAGE||!isCurrent)return false
        val context=LocalContext.current
        val density=LocalDensity.current
        var info by remember(doc,page,selectedMode,textSize,viewportW,viewportH,isCurrent){mutableStateOf<LibreraPageWrapInfo?>(null)}
        var done by remember(doc,page,selectedMode,textSize,viewportW,viewportH,isCurrent){mutableStateOf(false)}
        LaunchedEffect(doc,page,selectedMode,textSize,viewportW,viewportH,isCurrent){
            done=false;info=null
            onStart()
            state.statusPage=-1;state.available=false
            val dw=with(density){viewportW.toDp().value.roundToInt()}
            val dh=with(density){viewportH.toDp().value.roundToInt()}
            info=doc.preparePageWrap(page,textSize,dw,dh)
            done=true
            state.statusPage=page;state.available=info!=null
            if(info==null&&isStillCurrent())Toast.makeText(context,R.string.librera_page_wrap_fallback,Toast.LENGTH_SHORT).show()
        }
        if(!done){CircularWavyProgressIndicator();return true}
        val active=info?:return false
        LibreraWrappedPageViewport(
            doc=doc,info=active,viewportW=viewportW,viewportH=viewportH,
            darkMode=darkMode,colorMode=colorMode,readerResumed=readerResumed,scrollSpeedPercent=scrollSpeedPercent,
            onBoundary=onBoundary,
            onRenderFailed={
                val failed=info
                if(isStillCurrent()&&failed!=null){
                    info=null;state.available=false;done=true
                    Toast.makeText(context,R.string.librera_page_wrap_fallback,Toast.LENGTH_SHORT).show()
                    onCloseFailed(failed)
                }
            },
            onHandlers={move,release,cancel->state.move=move;state.release=release;state.cancel=cancel}
        )
        return true
    }
}
