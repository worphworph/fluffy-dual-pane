@file:OptIn(ExperimentalMaterial3Api::class)

package app.fluffy.ui.viewers

import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusable
import android.content.Context
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeDown
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.FastForward
import androidx.compose.material.icons.outlined.FastRewind
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import app.fluffy.R
import app.fluffy.data.repository.AppSettings
import app.fluffy.data.repository.SettingsRepository
import app.fluffy.io.SafIo
import app.fluffy.ui.dialogs.FluffyDialog
import app.fluffy.ui.theme.AppTheme
import androidx.media3.common.util.UnstableApi
import io.github.kdroidfilter.composemediaplayer.VideoPlayerSurface
import io.github.kdroidfilter.composemediaplayer.rememberVideoPlayerState
import kotlinx.coroutines.delay
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

class MediaPlayerActivity : ComponentActivity(), KoinComponent {
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(ContextCompat.getContextForLanguage(newBase))
    }

    private val io: SafIo by inject()
    private val settings: SettingsRepository by inject()

    companion object { const val EXTRA_TITLE = "title" }

    @UnstableApi
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val uri = intent?.data ?: run { finish(); return }
        val title = intent?.getStringExtra(EXTRA_TITLE) ?: io.queryDisplayName(uri)

        setContent {
            val s = settings.settingsFlow.collectAsState(initial = AppSettings()).value
            AppTheme(settings = s) {
                MediaPlayerScreen(
                    uri = uri, title = title,
                    onClose = { finish() }
                )
            }
        }
    }
}

private val PLAYBACK_SPEEDS = listOf(0.25f, 0.5f, 0.75f, 1f, 1.25f, 1.5f, 1.75f, 2f)

@OptIn(ExperimentalMaterial3Api::class)
@UnstableApi
@Composable
internal fun MediaPlayerScreen(
    uri: Uri,
    title: String,
    onClose: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val playerState = rememberVideoPlayerState()

    var controlsVisible by remember { mutableStateOf(true) }
    var showSpeedDialog by remember { mutableStateOf(false) }
    var showVolumeDialog by remember { mutableStateOf(false) }
    var seekDirection by remember { mutableIntStateOf(0) }
    var lastSeekAt by remember { mutableLongStateOf(0L) }
    var toolbarFocused by remember { mutableStateOf(false) }
    var toolbarSession by remember { mutableStateOf(false) }
    var toolbarRequested by remember { mutableStateOf(false) }
    val toolbarFR = remember { FocusRequester() }
    val playbackFR = remember { FocusRequester() }
    val controlsFocused = toolbarFocused || toolbarSession
    LaunchedEffect(Unit) { playbackFR.requestFocus() }
    LaunchedEffect(controlsVisible, toolbarRequested) {
        if (controlsVisible && toolbarRequested) {
            androidx.compose.runtime.withFrameNanos { }
            runCatching { toolbarFR.requestFocus() }
            toolbarRequested = false
        }
    }
    var interactionTick by remember { mutableIntStateOf(0) }
    var savedPos by rememberSaveable { mutableFloatStateOf(0f) }

    LaunchedEffect(uri) {
        playerState.openUri(uri.toString())
        if (savedPos > 1f) runCatching { playerState.seekTo(savedPos) }
    }

    LaunchedEffect(playerState.sliderPos) {
        if (playerState.sliderPos > 0f) savedPos = playerState.sliderPos
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { playerState.pause() }
            runCatching { playerState.javaClass.getMethod("release").invoke(playerState) }
            runCatching { playerState.javaClass.getMethod("stop").invoke(playerState) }
            runCatching { playerState.javaClass.getMethod("close").invoke(playerState) }
        }
    }

    LaunchedEffect(controlsVisible, controlsFocused, interactionTick) {
        if (controlsVisible && !controlsFocused) {
            delay(4000)
            controlsVisible = false
        }
    }

    val showControls: () -> Unit = {
        if (!controlsVisible) {
            controlsVisible = true
        }
        interactionTick++
    }

    fun seekBy(direction: Int, event: KeyEvent) {
        val native = event.nativeKeyEvent
        val now = native.eventTime
        if (native.repeatCount > 0 && now - lastSeekAt < 350L) return
        val duration = playerState.duration
        if (!duration.isFinite() || duration <= 0.0) return
        lastSeekAt = now
        val held = (now - native.downTime).coerceAtLeast(0L)
        val seconds = when {
            held < 1000L -> 5.0
            held < 3000L -> 10.0
            else -> 20.0
        }.coerceAtMost(duration * 0.05)
        val target = (playerState.sliderPos + (direction * seconds / duration * 1000.0).toFloat()).coerceIn(0f, 1000f)
        // The library stops position updates when paused; each key must use the new target.
        playerState.sliderPos = target
        playerState.seekTo(target)
    }
    fun displayedPosition(): String {
        if (playerState.isPlaying || playerState.duration <= 0.0) return playerState.positionText
        val seconds = (playerState.duration * playerState.sliderPos / 1000.0).toLong().coerceAtLeast(0L)
        val h = seconds / 3600
        val m = (seconds / 60) % 60
        val s = seconds % 60
        return if (h > 0) "%02d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
    }

    val handleKeys: (KeyEvent) -> Boolean = { ev ->
        if (ev.type == KeyEventType.KeyUp && seekDirection != 0 &&
            (ev.key == Key.DirectionLeft || ev.key == Key.DirectionRight)) {
            if ((ev.key == Key.DirectionLeft && seekDirection == -1) ||
                (ev.key == Key.DirectionRight && seekDirection == 1)) seekDirection = 0
            true
        } else if (ev.type != KeyEventType.KeyDown) false else when (ev.key) {
            Key.DirectionUp -> if (!toolbarSession && !toolbarFocused) {
                seekDirection = 0
                showControls()
                toolbarSession = true
                toolbarRequested = true
                true
            } else false
            Key.DirectionDown -> if (toolbarFocused || toolbarSession) {
                toolbarRequested = false
                toolbarSession = false
                playbackFR.requestFocus()
                showControls()
                true
            } else true
            Key.DirectionLeft -> if (!controlsFocused) {
                seekDirection = -1
                showControls()
                seekBy(-1, ev)
                true
            } else false
            Key.DirectionRight -> if (!controlsFocused) {
                seekDirection = 1
                showControls()
                seekBy(1, ev)
                true
            } else false
            Key.Enter, Key.NumPadEnter, Key.DirectionCenter ->
                if (!controlsFocused) {
                    if (ev.nativeKeyEvent.repeatCount == 0) {
                        showControls()
                        if (playerState.isPlaying) playerState.pause() else playerState.play()
                    }
                    true
                } else false
            Key.Spacebar -> {
                showControls()
                if (playerState.isPlaying) playerState.pause() else playerState.play()
                true
            }
            Key.M -> {
                playerState.volume = if (playerState.volume > 0f) 0f else 1f
                true
            }
            Key.VolumeUp -> {
                showControls()
                playerState.volume = (playerState.volume + 0.1f).coerceAtMost(1f)
                true
            }
            Key.VolumeDown -> {
                showControls()
                playerState.volume = (playerState.volume - 0.1f).coerceAtLeast(0f)
                true
            }
            else -> false
        }
    }

    BackHandler(enabled = !showSpeedDialog && !showVolumeDialog) { onClose() }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .onPreviewKeyEvent(handleKeys)
    ) {
        VideoPlayerSurface(
            playerState = playerState,
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxSize()
                .focusProperties { canFocus = false }
                .clickable { showControls(); playbackFR.requestFocus() }
        )

        Box(Modifier.fillMaxSize().focusRequester(playbackFR).onFocusChanged { if (!it.isFocused) seekDirection = 0 }.focusable())

        if (playerState.isLoading) {
            CircularWavyProgressIndicator(
                modifier = Modifier.align(Alignment.Center),
                color = colors.primary
            )
        }

        AnimatedVisibility(
            visible = controlsVisible,
            enter = fadeIn(tween(200)),
            exit = fadeOut(tween(200)),
            modifier = Modifier.align(Alignment.TopCenter)
        ) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.7f), Color.Transparent)))
                    .statusBarsPadding()
                    .onFocusChanged { toolbarFocused = it.hasFocus }
                    .focusGroup()
            ) {
                TopAppBar(
                    title = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis, color = Color.White) },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                    navigationIcon = {
                        IconButton(onClick = onClose) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back), tint = Color.White)
                        }
                    },
                    actions = {
                        ViewerActionBar(
                            uri = uri, onDeleted = onClose, iconTint = Color.White, menuFocusRequester = toolbarFR,
                            extraMenuItems = { closeMenu ->
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.playback_speed)) },
                                    leadingIcon = { Text("${playerState.playbackSpeed}x", style = MaterialTheme.typography.labelMedium) },
                                    onClick = { closeMenu(); showSpeedDialog = true }
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.playback_loop)) },
                                    leadingIcon = {
                                        Icon(Icons.Filled.Loop, contentDescription = null,
                                            tint = if (playerState.loop) colors.primary else LocalContentColor.current)
                                    },
                                    onClick = { playerState.loop = !playerState.loop }
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.volume)) },
                                    leadingIcon = {
                                        Icon(when {
                                            playerState.volume == 0f -> Icons.AutoMirrored.Filled.VolumeOff
                                            playerState.volume < 0.5f -> Icons.AutoMirrored.Filled.VolumeDown
                                            else -> Icons.AutoMirrored.Filled.VolumeUp
                                        }, contentDescription = null)
                                    },
                                    onClick = { closeMenu(); showVolumeDialog = true }
                                )
                            }
                        )
                    }
                )
            }
        }

        AnimatedVisibility(
            visible = controlsVisible,
            enter = fadeIn(tween(200)),
            exit = fadeOut(tween(200)),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f))))
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp)

            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(displayedPosition(), style = MaterialTheme.typography.labelMedium, color = Color.White)
                    Slider(
                        value = playerState.sliderPos,
                        onValueChange = {
                            playerState.sliderPos = it
                            playerState.userDragging = true
                        },
                        onValueChangeFinished = {
                            playerState.userDragging = false
                            playerState.seekTo(playerState.sliderPos)
                        },
                        valueRange = 0f..1000f,
                        modifier = Modifier.weight(1f).padding(horizontal = 8.dp)
                            .focusProperties { canFocus = false },
                        colors = SliderDefaults.colors(
                            thumbColor = colors.primary,
                            activeTrackColor = colors.primary,
                            inactiveTrackColor = Color.White.copy(alpha = 0.3f)
                        )
                    )
                    Text(playerState.durationText, style = MaterialTheme.typography.labelMedium, color = Color.White)
                }

                Spacer(Modifier.height(8.dp))


                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(shape = androidx.compose.foundation.shape.CircleShape, color = if (seekDirection == -1) colors.primary else colors.secondaryContainer) {
                        Icon(Icons.Outlined.FastRewind, "Rewind", tint = if (seekDirection == -1) colors.onPrimary else Color.White, modifier = Modifier.padding(10.dp).size(24.dp))
                    }
                    Spacer(Modifier.width(8.dp))
                    Surface(shape = androidx.compose.foundation.shape.CircleShape, color = colors.primary) {
                        Icon(
                            if (playerState.isPlaying) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                            if (playerState.isPlaying) "Pause" else "Play",
                            tint = colors.onPrimary,
                            modifier = Modifier.padding(10.dp).size(24.dp)
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Surface(shape = androidx.compose.foundation.shape.CircleShape, color = if (seekDirection == 1) colors.primary else colors.secondaryContainer) {
                        Icon(Icons.Outlined.FastForward, "Forward", tint = if (seekDirection == 1) colors.onPrimary else Color.White, modifier = Modifier.padding(10.dp).size(24.dp))
                    }
                }
            }
        }
    }

    if (showSpeedDialog) {
        PlaybackSpeedDialog(
            currentSpeed = playerState.playbackSpeed,
            onDismiss = { showSpeedDialog = false },
            onSelect = { playerState.playbackSpeed = it }
        )
    }

    if (showVolumeDialog) {
        VolumeDialog(
            currentVolume = playerState.volume,
            onDismiss = { showVolumeDialog = false },
            onVolumeChange = { playerState.volume = it }
        )
    }
}

@Composable
private fun PlaybackSpeedDialog(
    currentSpeed: Float,
    onDismiss: () -> Unit,
    onSelect: (Float) -> Unit
) {
    val selectedFocus = remember { FocusRequester() }
    val focusSpeed = PLAYBACK_SPEEDS.minByOrNull { kotlin.math.abs(it - currentSpeed) } ?: 1f
    FluffyDialog(
        onDismissRequest = onDismiss,
        title = stringResource(R.string.playback_speed),
        confirmButton = {}
    ) {
        Column {
            PLAYBACK_SPEEDS.forEach { speed ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (speed == focusSpeed) Modifier.focusRequester(selectedFocus) else Modifier)
                        .selectable(
                            selected = currentSpeed == speed,
                            onClick = { onSelect(speed); onDismiss() }
                        )
                        .padding(vertical = 12.dp, horizontal = 8.dp)
                ) {
                    RadioButton(
                        selected = currentSpeed == speed,
                        onClick = null,
                        colors = RadioButtonDefaults.colors(
                            selectedColor = MaterialTheme.colorScheme.primary
                        )
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = if (speed == 1f) stringResource(R.string.speed_normal) else "${speed}x",
                        style = MaterialTheme.typography.bodyLarge
                    )
                }
            }
        }
        LaunchedEffect(Unit) { selectedFocus.requestFocus() }
    }
}

@Composable
private fun VolumeDialog(
    currentVolume: Float,
    onDismiss: () -> Unit,
    onVolumeChange: (Float) -> Unit
) {
    var volume by remember { mutableFloatStateOf(currentVolume) }
    val sliderFocus = remember { FocusRequester() }

    FluffyDialog(
        onDismissRequest = onDismiss,
        title = stringResource(R.string.volume),
        confirmButton = {}
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                "${(volume * 100).toInt()}%",
                style = MaterialTheme.typography.headlineMedium
            )
            Spacer(Modifier.height(16.dp))
            Slider(
                value = volume,
                onValueChange = { volume = it },
                valueRange = 0f..1f,
                modifier = Modifier.fillMaxWidth()
                    .focusRequester(sliderFocus)
                    .onPreviewKeyEvent { ev ->
                        when (ev.key) {
                            Key.DirectionCenter, Key.Enter, Key.NumPadEnter -> {
                                if (ev.type == KeyEventType.KeyUp) {
                                    onVolumeChange(volume)
                                    onDismiss()
                                }
                                true
                            }
                            Key.DirectionLeft, Key.DirectionRight -> {
                                if (ev.type == KeyEventType.KeyDown) {
                                    val step = if (ev.key == Key.DirectionLeft) -0.05f else 0.05f
                                    volume = (volume + step).coerceIn(0f, 1f)
                                }
                                true
                            }
                            else -> false
                        }
                    },
                colors = SliderDefaults.colors(
                    thumbColor = MaterialTheme.colorScheme.primary,
                    activeTrackColor = MaterialTheme.colorScheme.primary
                )
            )
        }
        LaunchedEffect(Unit) { sliderFocus.requestFocus() }
    }
}
