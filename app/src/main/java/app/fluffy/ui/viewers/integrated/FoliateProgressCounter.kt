package app.fluffy.ui.viewers.integrated

import android.view.KeyEvent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

internal data class FoliateCounterActions(
    val step: (Int) -> Unit,
    val pan: (Double, Double) -> Unit,
    val scale: (Double) -> Unit,
    val toggleScale: () -> Unit,
    val jump: () -> Unit
)

/** Same counter focus model and 450ms short/long OK split as native PDF. */
@Composable
internal fun FoliateProgressCounter(
    progress: Double,
    focusRequester: FocusRequester,
    panMode: Boolean,
    actions: FoliateCounterActions,
    onFocused: (Boolean) -> Unit = {}
) {
    var focused by remember { mutableStateOf(false) }
    val scope=rememberCoroutineScope()
    var holdJob by remember { mutableStateOf<Job?>(null) }
    var longTriggered by remember { mutableStateOf(false) }
    val currentActions by rememberUpdatedState(actions)
    DisposableEffect(Unit){onDispose{holdJob?.cancel()}}
    val shape=RoundedCornerShape(8.dp)
    Text("${(progress*100).roundToInt()}%",
        modifier=Modifier.focusRequester(focusRequester)
            .onFocusChanged {
                focused=it.isFocused;onFocused(focused)
                if(!focused){holdJob?.cancel();holdJob=null;longTriggered=false}
            }
            .focusProperties { up=FocusRequester.Cancel;down=FocusRequester.Cancel }
            .onPreviewKeyEvent { ev ->
                val key=ev.nativeKeyEvent
                val center=key.keyCode==KeyEvent.KEYCODE_DPAD_CENTER || key.keyCode==KeyEvent.KEYCODE_ENTER || key.keyCode==KeyEvent.KEYCODE_NUMPAD_ENTER
                if(center) {
                    if(ev.type==KeyEventType.KeyDown && key.repeatCount==0) {
                        holdJob?.cancel();longTriggered=false
                        holdJob=scope.launch {
                            delay(450);longTriggered=true
                            currentActions.jump()
                        }
                    } else if(ev.type==KeyEventType.KeyUp) {
                        val held=holdJob!=null
                        holdJob?.cancel();holdJob=null
                        if(held && !longTriggered && !key.isCanceled)currentActions.toggleScale()
                        longTriggered=false
                    }
                    return@onPreviewKeyEvent true
                }
                if(ev.type!=KeyEventType.KeyDown)return@onPreviewKeyEvent false
                when(ev.key) {
                    Key.Plus,Key.NumPadAdd,Key.Equals->{currentActions.scale(.1);true}
                    Key.Minus,Key.NumPadSubtract->{currentActions.scale(-.1);true}
                    Key.DirectionUp->{if(panMode)currentActions.pan(0.0,-.3) else currentActions.step(-1);true}
                    Key.DirectionDown->{if(panMode)currentActions.pan(0.0,.3) else currentActions.step(1);true}
                    Key.DirectionLeft->if(panMode){currentActions.pan(-.3,0.0);true}else false
                    Key.DirectionRight->if(panMode){currentActions.pan(.3,0.0);true}else false
                    else->false
                }
            }.focusable()
            .background(if(focused)MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.surfaceVariant.copy(alpha=.35f),shape)
            .border(if(focused)2.dp else 1.dp,if(focused)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,shape)
            .padding(horizontal=8.dp,vertical=4.dp),
        style=MaterialTheme.typography.labelLarge,color=MaterialTheme.colorScheme.onSurface)
}
