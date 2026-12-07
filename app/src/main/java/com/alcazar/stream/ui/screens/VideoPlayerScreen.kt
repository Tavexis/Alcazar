package com.alcazar.stream.ui.screens

import android.content.pm.ActivityInfo
import android.graphics.Color as AndroidColor
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.alcazar.stream.data.repository.ProviderStatus
import com.alcazar.stream.player.PlayerViewModel
import com.alcazar.stream.player.TrackOption
import com.alcazar.stream.ui.components.PauseIcon
import com.alcazar.stream.ui.components.ProviderSourceRow
import com.alcazar.stream.ui.theme.Blue400
import com.alcazar.stream.ui.theme.Blue500
import com.alcazar.stream.ui.theme.Blue600
import com.alcazar.stream.ui.theme.Navy900
import com.alcazar.stream.ui.theme.Navy950
import com.alcazar.stream.ui.theme.TextPrimary
import com.alcazar.stream.ui.theme.TextSecondary
import com.alcazar.stream.ui.util.findActivity
import com.alcazar.stream.ui.util.formatDuration
import com.alcazar.stream.ui.util.formatSpeed

private val speedOptions = listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f)

@Composable
fun VideoPlayerScreen(
    viewModel: PlayerViewModel,
    onBack: () -> Unit,
) {
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    val playback by viewModel.playback.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val activity = context.findActivity()
    val lifecycleOwner = LocalLifecycleOwner.current

    var controlsVisible by remember { mutableStateOf(true) }
    var scrubPosition by remember { mutableStateOf<Float?>(null) }
    var openMenu by remember { mutableStateOf<String?>(null) }
    var sourceDialogVisible by remember { mutableStateOf(false) }

    BackHandler(enabled = true) { onBack() }

    DisposableEffect(activity) {
        val originalOrientation = activity?.requestedOrientation
        val controller = activity?.let { WindowCompat.getInsetsController(it.window, it.window.decorView) }
        if (activity != null) {
            activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            activity.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            controller?.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller?.hide(WindowInsetsCompat.Type.systemBars())
        }
        onDispose {
            if (activity != null) {
                activity.requestedOrientation =
                    originalOrientation ?: ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                activity.window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                controller?.show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) viewModel.pause()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(controlsVisible, playback.isPlaying) {
        if (controlsVisible && playback.isPlaying) {
            kotlinx.coroutines.delay(4_000)
            controlsVisible = false
        }
    }

    val errorMessage = playback.error?.message ?: ui.error

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    useController = false
                    setShowBuffering(PlayerView.SHOW_BUFFERING_NEVER)
                    setShutterBackgroundColor(AndroidColor.BLACK)
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                    player = viewModel.player
                }
            },
            update = { view -> view.player = viewModel.player },
            modifier = Modifier.fillMaxSize(),
        )

        // Tap surface toggles the minimal controls.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) { controlsVisible = !controlsVisible },
        )

        if ((ui.loading || playback.isBuffering) && errorMessage == null) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(52.dp),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(
                    color = Blue400,
                    strokeWidth = 3.dp,
                    modifier = Modifier.size(44.dp),
                )
            }
        }

        AnimatedVisibility(
            visible = controlsVisible && errorMessage == null,
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .safeDrawingPadding(),
                ) {
                    PlayerTopBar(
                        title = ui.title,
                        providerName = ui.providerName,
                        sourceLabel = ui.sourceLabel,
                        onBack = onBack,
                        onSources = { sourceDialogVisible = true },
                    )
                    Spacer(Modifier.weight(1f))
                    PlayerCenterControls(
                        isPlaying = playback.isPlaying,
                        ended = playback.ended,
                        onTogglePlayPause = viewModel::togglePlayPause,
                        onRewind = { viewModel.seekBy(-10_000) },
                        onForward = { viewModel.seekBy(10_000) },
                    )
                    Spacer(Modifier.weight(1f))
                    PlayerBottomControls(
                        positionMs = playback.positionMs,
                        durationMs = playback.durationMs,
                        scrubPosition = scrubPosition,
                        subtitlesEnabled = playback.tracks.subtitlesEnabled,
                        qualityLabel = playback.tracks.selectedQuality,
                        speed = playback.speed,
                        providerName = ui.providerName,
                        openMenu = openMenu,
                        onOpenMenuChange = { openMenu = it },
                        onScrub = { scrubPosition = it },
                        onScrubFinished = {
                            val duration = playback.durationMs
                            scrubPosition?.let { fraction ->
                                if (duration > 0) viewModel.seekTo((fraction * duration).toLong())
                            }
                            scrubPosition = null
                        },
                        subtitleOptions = playback.tracks.subtitles,
                        audioOptions = playback.tracks.audio,
                        qualityOptions = playback.tracks.videoQualities,
                        onSelectSubtitle = viewModel::selectSubtitle,
                        onDisableSubtitles = viewModel::disableSubtitles,
                        onSelectAudio = viewModel::selectAudio,
                        onSelectQuality = viewModel::selectQuality,
                        onAutomaticQuality = viewModel::useAutomaticQuality,
                        onSelectSpeed = viewModel::setSpeed,
                        onOpenSources = { sourceDialogVisible = true },
                    )
                }
            }
        }

        if (errorMessage != null) {
            ErrorOverlay(
                message = errorMessage,
                canChangeSource = ui.statuses.isNotEmpty(),
                onRetry = viewModel::retry,
                onSources = {
                    viewModel.refreshStatuses()
                    sourceDialogVisible = true
                },
                onBack = onBack,
            )
        }
    }

    if (sourceDialogVisible) {
        SourceDialog(
            statuses = ui.statuses,
            currentProviderId = ui.providerId,
            onSelect = { providerId ->
                sourceDialogVisible = false
                controlsVisible = true
                viewModel.switchProvider(providerId)
            },
            onDismiss = { sourceDialogVisible = false },
        )
    }
}

@Composable
private fun PlayerTopBar(
    title: String,
    providerName: String,
    sourceLabel: String?,
    onBack: () -> Unit,
    onSources: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    listOf(Color.Black.copy(alpha = 0.75f), Color.Transparent),
                ),
            )
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack) {
            Icon(
                imageVector = Icons.Filled.ArrowBack,
                contentDescription = "Back",
                tint = TextPrimary,
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = listOfNotNull(
                    providerName.takeIf { it.isNotBlank() },
                    sourceLabel,
                ).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary.copy(alpha = 0.9f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        ControlChip(label = "Sources", onClick = onSources)
        Spacer(Modifier.width(8.dp))
    }
}

@Composable
private fun PlayerCenterControls(
    isPlaying: Boolean,
    ended: Boolean,
    onTogglePlayPause: () -> Unit,
    onRewind: () -> Unit,
    onForward: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.45f))
                .clickable(onClick = onRewind)
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            Text("−10s", style = MaterialTheme.typography.labelLarge, color = TextPrimary)
        }
        Spacer(Modifier.width(26.dp))
        Box(
            modifier = Modifier
                .size(74.dp)
                .clip(CircleShape)
                .background(Blue600)
                .clickable(onClick = onTogglePlayPause),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = if (isPlaying) PauseIcon else Icons.Filled.PlayArrow,
                contentDescription = if (isPlaying) "Pause" else "Play",
                tint = Color.White,
                modifier = Modifier.size(38.dp),
            )
        }
        Spacer(Modifier.width(26.dp))
        Box(
            modifier = Modifier
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.45f))
                .clickable(onClick = onForward)
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            Text(
                text = if (ended) "Replay" else "+10s",
                style = MaterialTheme.typography.labelLarge,
                color = TextPrimary,
            )
        }
    }
}

@Composable
private fun PlayerBottomControls(
    positionMs: Long,
    durationMs: Long,
    scrubPosition: Float?,
    subtitlesEnabled: Boolean,
    qualityLabel: String,
    speed: Float,
    providerName: String,
    openMenu: String?,
    onOpenMenuChange: (String?) -> Unit,
    onScrub: (Float) -> Unit,
    onScrubFinished: () -> Unit,
    subtitleOptions: List<TrackOption>,
    audioOptions: List<TrackOption>,
    qualityOptions: List<TrackOption>,
    onSelectSubtitle: (TrackOption) -> Unit,
    onDisableSubtitles: () -> Unit,
    onSelectAudio: (TrackOption) -> Unit,
    onSelectQuality: (TrackOption) -> Unit,
    onAutomaticQuality: () -> Unit,
    onSelectSpeed: (Float) -> Unit,
    onOpenSources: () -> Unit,
) {
    val displayedPosition = scrubPosition?.let { (it * durationMs).toLong() } ?: positionMs
    val sliderValue = scrubPosition
        ?: if (durationMs > 0) (positionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    listOf(Color.Transparent, Color.Black.copy(alpha = 0.82f)),
                ),
            )
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        Slider(
            value = sliderValue,
            onValueChange = onScrub,
            onValueChangeFinished = onScrubFinished,
            enabled = durationMs > 0,
            modifier = Modifier.fillMaxWidth(),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = formatDuration(displayedPosition),
                style = MaterialTheme.typography.bodySmall,
                color = TextPrimary,
            )
            Text(
                text = " / ${formatDuration(durationMs)}",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
            )
            Spacer(Modifier.weight(1f))
            Text(
                text = providerName,
                style = MaterialTheme.typography.labelMedium,
                color = Blue400,
            )
        }
        Spacer(Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box {
                ControlChip(
                    label = formatSpeed(speed),
                    onClick = { onOpenMenuChange(if (openMenu == "speed") null else "speed") },
                )
                DropdownMenu(
                    expanded = openMenu == "speed",
                    onDismissRequest = { onOpenMenuChange(null) },
                ) {
                    speedOptions.forEach { option ->
                        DropdownMenuItem(
                            text = { Text(formatSpeed(option)) },
                            onClick = {
                                onSelectSpeed(option)
                                onOpenMenuChange(null)
                            },
                            trailingIcon = {
                                if (speed == option) {
                                    Icon(Icons.Filled.Check, contentDescription = null, tint = Blue400)
                                }
                            },
                        )
                    }
                }
            }

            Box {
                ControlChip(
                    label = if (subtitlesEnabled) "CC On" else "CC",
                    onClick = { onOpenMenuChange(if (openMenu == "cc") null else "cc") },
                )
                DropdownMenu(
                    expanded = openMenu == "cc",
                    onDismissRequest = { onOpenMenuChange(null) },
                ) {
                    DropdownMenuItem(
                        text = { Text("Subtitles off") },
                        onClick = {
                            onDisableSubtitles()
                            onOpenMenuChange(null)
                        },
                    )
                    if (subtitleOptions.isEmpty()) {
                        DropdownMenuItem(
                            text = { Text("No subtitle tracks in this stream") },
                            enabled = false,
                            onClick = {},
                        )
                    }
                    subtitleOptions.forEach { option ->
                        DropdownMenuItem(
                            text = { Text(option.label) },
                            onClick = {
                                onSelectSubtitle(option)
                                onOpenMenuChange(null)
                            },
                            trailingIcon = {
                                if (option.selected) {
                                    Icon(Icons.Filled.Check, contentDescription = null, tint = Blue400)
                                }
                            },
                        )
                    }
                }
            }

            Box {
                ControlChip(
                    label = "Audio",
                    onClick = { onOpenMenuChange(if (openMenu == "audio") null else "audio") },
                )
                DropdownMenu(
                    expanded = openMenu == "audio",
                    onDismissRequest = { onOpenMenuChange(null) },
                ) {
                    if (audioOptions.isEmpty()) {
                        DropdownMenuItem(
                            text = { Text("Single audio track") },
                            enabled = false,
                            onClick = {},
                        )
                    }
                    audioOptions.forEach { option ->
                        DropdownMenuItem(
                            text = { Text(option.label) },
                            onClick = {
                                onSelectAudio(option)
                                onOpenMenuChange(null)
                            },
                            trailingIcon = {
                                if (option.selected) {
                                    Icon(Icons.Filled.Check, contentDescription = null, tint = Blue400)
                                }
                            },
                        )
                    }
                }
            }

            Box {
                ControlChip(
                    label = qualityLabel,
                    onClick = { onOpenMenuChange(if (openMenu == "quality") null else "quality") },
                )
                DropdownMenu(
                    expanded = openMenu == "quality",
                    onDismissRequest = { onOpenMenuChange(null) },
                ) {
                    DropdownMenuItem(
                        text = { Text("Auto") },
                        onClick = {
                            onAutomaticQuality()
                            onOpenMenuChange(null)
                        },
                        trailingIcon = {
                            if (qualityLabel == "Auto") {
                                Icon(Icons.Filled.Check, contentDescription = null, tint = Blue400)
                            }
                        },
                    )
                    qualityOptions.forEach { option ->
                        DropdownMenuItem(
                            text = { Text(option.label) },
                            onClick = {
                                onSelectQuality(option)
                                onOpenMenuChange(null)
                            },
                            trailingIcon = {
                                if (option.selected) {
                                    Icon(Icons.Filled.Check, contentDescription = null, tint = Blue400)
                                }
                            },
                        )
                    }
                }
            }

            Spacer(Modifier.weight(1f))
            ControlChip(label = "Sources", onClick = onOpenSources)
        }
        Spacer(Modifier.height(6.dp))
    }
}

@Composable
private fun ControlChip(label: String, onClick: () -> Unit) {
    Surface(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onClick),
        color = Color.Black.copy(alpha = 0.55f),
        shape = RoundedCornerShape(50),
        border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = TextPrimary,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
        )
    }
}

@Composable
private fun ErrorOverlay(
    message: String,
    canChangeSource: Boolean,
    onRetry: () -> Unit,
    onSources: () -> Unit,
    onBack: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.82f)),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            color = Navy900,
            shape = RoundedCornerShape(20.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 32.dp),
        ) {
            Column(modifier = Modifier.padding(24.dp)) {
                Text(
                    text = "Playback unavailable",
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                )
                Spacer(Modifier.height(20.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = onRetry,
                        colors = ButtonDefaults.buttonColors(containerColor = Blue600),
                    ) {
                        Text("Retry")
                    }
                    if (canChangeSource) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = Color.Transparent,
                            border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.3f)),
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .clickable(onClick = onSources),
                        ) {
                            Text(
                                text = "Change source",
                                style = MaterialTheme.typography.labelLarge,
                                color = TextPrimary,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                            )
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    Text(
                        text = "Back",
                        style = MaterialTheme.typography.labelLarge,
                        color = Blue400,
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable(onClick = onBack)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun SourceDialog(
    statuses: List<ProviderStatus>,
    currentProviderId: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        Surface(
            color = Navy900,
            shape = RoundedCornerShape(22.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(
                    text = "Switch source",
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Availability is checked and the stream is validated before switching.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                )
                Spacer(Modifier.height(16.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (statuses.isEmpty()) {
                        Text(
                            text = "No provider slots configured.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                        )
                    }
                    statuses.forEach { status ->
                        ProviderSourceRow(
                            name = status.displayName,
                            detail = when (val availability = status.availability) {
                                is com.alcazar.stream.data.provider.ProviderAvailability.Available ->
                                    if (status.isDemo) "Demo mode · public test streams" else "Connected · authorised API"
                                is com.alcazar.stream.data.provider.ProviderAvailability.Unavailable ->
                                    "Unavailable · ${availability.reason}"
                            },
                            selected = status.providerId == currentProviderId,
                            busy = false,
                            enabled = status.isAvailable,
                            onClick = { onSelect(status.providerId) },
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
                Text(
                    text = "Close",
                    style = MaterialTheme.typography.labelLarge,
                    color = Blue400,
                    modifier = Modifier
                        .align(Alignment.End)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onDismiss)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                )
            }
        }
    }
}
