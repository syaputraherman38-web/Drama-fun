package com.example.ui.screens

import android.app.PictureInPictureParams
import android.content.pm.ActivityInfo
import android.os.Build
import android.util.Rational
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.annotation.OptIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.example.auth.findActivity
import com.example.data.model.Drama
import com.example.data.model.Episode
import com.example.ui.components.VipGoldBadge
import com.example.ui.state.PlayerStreamState
import com.example.ui.theme.*
import kotlinx.coroutines.delay

@OptIn(UnstableApi::class)
@Composable
fun VideoPlayerScreen(
    streamState: PlayerStreamState,
    episodes: List<Episode>,
    initialResumePositionMs: Long,
    autoNextEnabled: Boolean,
    preferredQuality: String,
    preferredSubtitle: String,
    initialSpeed: Float,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onSelectEpisode: (Episode) -> Unit,
    onSaveProgress: (Drama, Episode, Long, Long) -> Unit,
    onUpgradeVip: () -> Unit,
    onQualityChanged: (String) -> Unit,
    onSubtitleChanged: (String) -> Unit,
    onSpeedChanged: (Float) -> Unit
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    var isFullscreen by remember { mutableStateOf(false) }

    DisposableEffect(isFullscreen) {
        activity?.requestedOrientation = if (isFullscreen) {
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        } else {
            ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
        onDispose {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack)
            .let { if (!isFullscreen) it.safeDrawingPadding() else it }
    ) {
        when (streamState) {
            is PlayerStreamState.Idle,
            is PlayerStreamState.Loading -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .background(Color.Black),
                    contentAlignment = Alignment.Center
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.align(Alignment.TopStart).padding(8.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali", tint = TextPrimary)
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color = CrimsonRed)
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("Memuat sumber video resmi...", color = TextSecondary, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }

            is PlayerStreamState.VipLocked -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .background(SurfaceObsidian)
                        .padding(20.dp),
                    contentAlignment = Alignment.Center
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.align(Alignment.TopStart)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali", tint = TextPrimary)
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Filled.Lock, contentDescription = null, tint = ChampagneGold, modifier = Modifier.size(40.dp))
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Episode ${streamState.episode.episodeNumber} Khusus Pelanggan VIP",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Aktifkan paket VIP FUN DRAMA untuk menonton seluruh episode premium hingga 1080P.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Button(
                            onClick = onUpgradeVip,
                            colors = ButtonDefaults.buttonColors(containerColor = ImperialGold, contentColor = ObsidianBlack),
                            modifier = Modifier.testTag("player_upgrade_vip_button")
                        ) {
                            Text("Upgrade ke VIP Sekarang", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            is PlayerStreamState.SourceUnavailable -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .background(SurfaceObsidian)
                        .padding(20.dp),
                    contentAlignment = Alignment.Center
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.align(Alignment.TopStart)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali", tint = TextPrimary)
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Filled.VideoLibrary, contentDescription = null, tint = AmberWarning, modifier = Modifier.size(40.dp))
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("Sumber Video Belum Tersedia", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = streamState.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    }
                }
            }

            is PlayerStreamState.Error -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .background(SurfaceObsidian)
                        .padding(20.dp),
                    contentAlignment = Alignment.Center
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.align(Alignment.TopStart)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali", tint = TextPrimary)
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Filled.ErrorOutline, contentDescription = null, tint = CoralError, modifier = Modifier.size(38.dp))
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(streamState.message, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                        Spacer(modifier = Modifier.height(10.dp))
                        Button(onClick = onRetry, colors = ButtonDefaults.buttonColors(containerColor = CrimsonRed)) {
                            Text("Coba Lagi")
                        }
                    }
                }
            }

            is PlayerStreamState.Ready -> {
                RealExoPlayerSurface(
                    ready = streamState,
                    episodes = episodes,
                    initialResumePositionMs = initialResumePositionMs,
                    autoNextEnabled = autoNextEnabled,
                    preferredQuality = preferredQuality,
                    preferredSubtitle = preferredSubtitle,
                    initialSpeed = initialSpeed,
                    isFullscreen = isFullscreen,
                    onToggleFullscreen = { isFullscreen = !isFullscreen },
                    onEnterPip = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && activity != null) {
                            val params = PictureInPictureParams.Builder()
                                .setAspectRatio(Rational(16, 9))
                                .build()
                            activity.enterPictureInPictureMode(params)
                        }
                    },
                    onBack = onBack,
                    onSelectEpisode = onSelectEpisode,
                    onSaveProgress = onSaveProgress,
                    onQualityChanged = onQualityChanged,
                    onSubtitleChanged = onSubtitleChanged,
                    onSpeedChanged = onSpeedChanged
                )
            }
        }

        // Episode Queue below player when not fullscreen
        if (!isFullscreen) {
            val currentEpId = (streamState as? PlayerStreamState.Ready)?.episode?.id
                ?: (streamState as? PlayerStreamState.VipLocked)?.episode?.id
                ?: (streamState as? PlayerStreamState.SourceUnavailable)?.episode?.id
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    Text("Episode Lainnya", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                }
                items(episodes, key = { it.id }) { ep ->
                    val active = ep.id == currentEpId
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectEpisode(ep) },
                        shape = RoundedCornerShape(10.dp),
                        color = if (active) CrimsonSoft else SurfaceObsidian,
                        border = BorderStroke(1.dp, if (active) CrimsonRed else SurfaceCardBorder)
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Episode ${ep.episodeNumber}: ${ep.title}",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (ep.hasVideoSource) "Siap diputar" else "Belum ada sumber video",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (ep.hasVideoSource) TextSecondary else AmberWarning
                                )
                            }
                            if (ep.vipOnly) VipGoldBadge()
                        }
                    }
                }
            }
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun RealExoPlayerSurface(
    ready: PlayerStreamState.Ready,
    episodes: List<Episode>,
    initialResumePositionMs: Long,
    autoNextEnabled: Boolean,
    preferredQuality: String,
    preferredSubtitle: String,
    initialSpeed: Float,
    isFullscreen: Boolean,
    onToggleFullscreen: () -> Unit,
    onEnterPip: () -> Unit,
    onBack: () -> Unit,
    onSelectEpisode: (Episode) -> Unit,
    onSaveProgress: (Drama, Episode, Long, Long) -> Unit,
    onQualityChanged: (String) -> Unit,
    onSubtitleChanged: (String) -> Unit,
    onSpeedChanged: (Float) -> Unit
) {
    val context = LocalContext.current
    val streamUrl = ready.stream.primaryStreamUrl ?: ""

    var isPlaying by remember { mutableStateOf(true) }
    var isBuffering by remember { mutableStateOf(true) }
    var playbackError by remember { mutableStateOf<String?>(null) }
    var isMuted by remember { mutableStateOf(false) }
    var currentPositionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var currentSpeed by remember { mutableFloatStateOf(initialSpeed) }
    var selectedQuality by remember { mutableStateOf(preferredQuality) }
    var selectedSubtitle by remember { mutableStateOf(preferredSubtitle) }
    var showControls by remember { mutableStateOf(true) }
    var showQualitySheet by remember { mutableStateOf(false) }
    var showSpeedSheet by remember { mutableStateOf(false) }
    var showSubtitleSheet by remember { mutableStateOf(false) }
    var retryNonce by remember { mutableIntStateOf(0) }

    val currentIdx = remember(episodes, ready.episode.id) {
        episodes.indexOfFirst { it.id == ready.episode.id }
    }
    val prevEp = if (currentIdx > 0) episodes[currentIdx - 1] else null
    val nextEp = if (currentIdx in 0 until episodes.lastIndex) episodes[currentIdx + 1] else null

    val exoPlayer = remember(ready.episode.id, streamUrl, retryNonce) {
        ExoPlayer.Builder(context).build().apply {
            val mimeType = when {
                streamUrl.contains(".m3u8", ignoreCase = true) -> MimeTypes.APPLICATION_M3U8
                streamUrl.contains(".mpd", ignoreCase = true) -> MimeTypes.APPLICATION_MPD
                else -> MimeTypes.VIDEO_MP4
            }
            val itemBuilder = MediaItem.Builder()
                .setUri(streamUrl)
                .setMimeType(mimeType)

            val subs = buildList {
                ready.stream.subtitleIdUrl?.takeIf { it.isNotBlank() }?.let { subUrl ->
                    add(
                        MediaItem.SubtitleConfiguration.Builder(android.net.Uri.parse(subUrl))
                            .setMimeType(MimeTypes.TEXT_VTT)
                            .setLanguage("id")
                            .setLabel("Indonesia")
                            .build()
                    )
                }
                ready.stream.subtitleEnUrl?.takeIf { it.isNotBlank() }?.let { subUrl ->
                    add(
                        MediaItem.SubtitleConfiguration.Builder(android.net.Uri.parse(subUrl))
                            .setMimeType(MimeTypes.TEXT_VTT)
                            .setLanguage("en")
                            .setLabel("English")
                            .build()
                    )
                }
            }
            if (subs.isNotEmpty()) itemBuilder.setSubtitleConfigurations(subs)

            setMediaItem(itemBuilder.build())
            if (initialResumePositionMs > 2000L) {
                seekTo(initialResumePositionMs)
            }
            playbackParameters = PlaybackParameters(currentSpeed)
            prepare()
            playWhenReady = true
        }
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                isBuffering = playbackState == Player.STATE_BUFFERING
                if (playbackState == Player.STATE_READY) {
                    playbackError = null
                    durationMs = exoPlayer.duration.coerceAtLeast(0L)
                } else if (playbackState == Player.STATE_ENDED && autoNextEnabled && nextEp != null) {
                    onSelectEpisode(nextEp)
                }
            }

            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onPlayerError(error: PlaybackException) {
                isBuffering = false
                playbackError = error.localizedMessage ?: "Gagal memutar aliran video."
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            onSaveProgress(
                ready.drama,
                ready.episode,
                exoPlayer.currentPosition.coerceAtLeast(0L),
                exoPlayer.duration.coerceAtLeast(0L)
            )
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    // Periodic position update + auto-save every 5 seconds
    LaunchedEffect(exoPlayer) {
        var tick = 0
        while (true) {
            currentPositionMs = exoPlayer.currentPosition.coerceAtLeast(0L)
            durationMs = exoPlayer.duration.coerceAtLeast(0L)
            tick++
            if (tick % 5 == 0 && durationMs > 0L) {
                onSaveProgress(ready.drama, ready.episode, currentPositionMs, durationMs)
            }
            delay(1000L)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (isFullscreen) Modifier.fillMaxSize() else Modifier.aspectRatio(16f / 9f))
            .background(Color.Black)
            .clickable { showControls = !showControls }
            .testTag("video_player_surface")
    ) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    player = exoPlayer
                    useController = false
                    layoutParams = FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                }
            },
            update = { view -> view.player = exoPlayer },
            modifier = Modifier.fillMaxSize()
        )

        if (isBuffering && playbackError == null) {
            CircularProgressIndicator(
                color = CrimsonRed,
                modifier = Modifier.align(Alignment.Center)
            )
        }

        if (playbackError != null) {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .background(ObsidianBlack.copy(alpha = 0.85f), RoundedCornerShape(14.dp))
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(playbackError ?: "Terjadi kesalahan pemutaran", color = TextPrimary, style = MaterialTheme.typography.bodyMedium)
                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = {
                        playbackError = null
                        retryNonce++
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonRed)
                ) {
                    Text("Coba Lagi")
                }
            }
        }

        if (showControls) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(ObsidianBlack.copy(alpha = 0.45f))
                    .padding(10.dp)
            ) {
                // Top Bar
                Row(
                    modifier = Modifier.fillMaxWidth().align(Alignment.TopCenter),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        IconButton(onClick = { if (isFullscreen) onToggleFullscreen() else onBack() }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali", tint = TextPrimary)
                        }
                        Column {
                            Text(
                                text = ready.drama.titleId,
                                style = MaterialTheme.typography.labelLarge,
                                color = TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Eps ${ready.episode.episodeNumber} • ${ready.episode.title}",
                                style = MaterialTheme.typography.labelSmall,
                                color = ChampagneGold,
                                maxLines = 1
                            )
                        }
                    }

                    Row {
                        IconButton(onClick = {
                            isMuted = !isMuted
                            exoPlayer.volume = if (isMuted) 0f else 1f
                        }) {
                            Icon(
                                if (isMuted) Icons.Filled.VolumeOff else Icons.Filled.VolumeUp,
                                contentDescription = "Volume",
                                tint = TextPrimary
                            )
                        }
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                            IconButton(onClick = onEnterPip) {
                                Icon(Icons.Filled.PictureInPictureAlt, contentDescription = "Picture in Picture", tint = TextPrimary)
                            }
                        }
                    }
                }

                // Center Play / Prev / Next
                Row(
                    modifier = Modifier.align(Alignment.Center),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    IconButton(
                        onClick = { prevEp?.let(onSelectEpisode) },
                        enabled = prevEp != null
                    ) {
                        Icon(
                            Icons.Filled.SkipPrevious,
                            contentDescription = "Episode Sebelumnya",
                            tint = if (prevEp != null) TextPrimary else TextMuted,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                    IconButton(
                        onClick = {
                            if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                        },
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(CrimsonRed.copy(alpha = 0.9f))
                            .testTag("player_play_pause_button")
                    ) {
                        Icon(
                            if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = if (isPlaying) "Jeda" else "Putar",
                            tint = TextPrimary,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                    IconButton(
                        onClick = { nextEp?.let(onSelectEpisode) },
                        enabled = nextEp != null
                    ) {
                        Icon(
                            Icons.Filled.SkipNext,
                            contentDescription = "Episode Berikutnya",
                            tint = if (nextEp != null) TextPrimary else TextMuted,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                }

                // Bottom Progress + Quality / Speed / Subtitle / Fullscreen
                Column(modifier = Modifier.fillMaxWidth().align(Alignment.BottomCenter)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(formatTimeMs(currentPositionMs), style = MaterialTheme.typography.labelSmall, color = TextPrimary)
                        Slider(
                            value = if (durationMs > 0L) (currentPositionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f,
                            onValueChange = { frac ->
                                if (durationMs > 0L) {
                                    exoPlayer.seekTo((frac * durationMs).toLong())
                                }
                            },
                            modifier = Modifier.weight(1f),
                            colors = SliderDefaults.colors(
                                thumbColor = CrimsonRed,
                                activeTrackColor = CrimsonRed,
                                inactiveTrackColor = TextMuted
                            )
                        )
                        Text(formatTimeMs(durationMs), style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            PlayerControlPill(label = selectedQuality) { showQualitySheet = true }
                            PlayerControlPill(label = "${currentSpeed}x") { showSpeedSheet = true }
                            PlayerControlPill(label = "Sub: $selectedSubtitle") { showSubtitleSheet = true }
                        }
                        IconButton(onClick = onToggleFullscreen) {
                            Icon(
                                if (isFullscreen) Icons.Filled.FullscreenExit else Icons.Filled.Fullscreen,
                                contentDescription = "Layar Penuh",
                                tint = TextPrimary
                            )
                        }
                    }
                }
            }
        }
    }

    if (showQualitySheet) {
        AlertDialog(
            onDismissRequest = { showQualitySheet = false },
            containerColor = SurfaceObsidian,
            title = { Text("Pilih Resolusi", color = TextPrimary) },
            text = {
                Column {
                    (listOf("Auto") + ready.stream.qualities).distinct().forEach { quality ->
                        TextButton(
                            onClick = {
                                selectedQuality = quality
                                onQualityChanged(quality)
                                val maxHeight = when (quality) {
                                    "360P" -> 360
                                    "480P" -> 480
                                    "540P" -> 540
                                    "720P" -> 720
                                    "1080P" -> 1080
                                    else -> Int.MAX_VALUE
                                }
                                exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
                                    .buildUpon()
                                    .setMaxVideoSize(Int.MAX_VALUE, maxHeight)
                                    .build()
                                showQualitySheet = false
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = quality,
                                color = if (selectedQuality == quality) ChampagneGold else TextPrimary
                            )
                        }
                    }
                }
            },
            confirmButton = {}
        )
    }

    if (showSpeedSheet) {
        AlertDialog(
            onDismissRequest = { showSpeedSheet = false },
            containerColor = SurfaceObsidian,
            title = { Text("Kecepatan Putar", color = TextPrimary) },
            text = {
                Column {
                    listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f).forEach { spd ->
                        TextButton(
                            onClick = {
                                currentSpeed = spd
                                exoPlayer.playbackParameters = PlaybackParameters(spd)
                                onSpeedChanged(spd)
                                showSpeedSheet = false
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("${spd}x", color = if (currentSpeed == spd) ChampagneGold else TextPrimary)
                        }
                    }
                }
            },
            confirmButton = {}
        )
    }

    if (showSubtitleSheet) {
        AlertDialog(
            onDismissRequest = { showSubtitleSheet = false },
            containerColor = SurfaceObsidian,
            title = { Text("Pilih Subtitle", color = TextPrimary) },
            text = {
                Column {
                    listOf("Nonaktif", "Indonesia", "English").forEach { sub ->
                        TextButton(
                            onClick = {
                                selectedSubtitle = sub
                                onSubtitleChanged(sub)
                                val builder = exoPlayer.trackSelectionParameters.buildUpon()
                                if (sub == "Nonaktif") {
                                    builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                                } else {
                                    builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                                    builder.setPreferredTextLanguage(if (sub == "Indonesia") "id" else "en")
                                    // Also select explicit track group if present
                                    exoPlayer.currentTracks.groups
                                        .firstOrNull { it.type == C.TRACK_TYPE_TEXT }
                                        ?.let { grp ->
                                            builder.setOverrideForType(TrackSelectionOverride(grp.mediaTrackGroup, 0))
                                        }
                                }
                                exoPlayer.trackSelectionParameters = builder.build()
                                showSubtitleSheet = false
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(sub, color = if (selectedSubtitle == sub) ChampagneGold else TextPrimary)
                        }
                    }
                }
            },
            confirmButton = {}
        )
    }
}

@Composable
private fun PlayerControlPill(label: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(8.dp),
        color = SurfaceObsidian.copy(alpha = 0.8f),
        border = BorderStroke(1.dp, SurfaceCardBorder)
    ) {
        Text(
            text = label,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelSmall,
            color = TextPrimary
        )
    }
}

private fun formatTimeMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val hrs = totalSec / 3600L
    val mins = (totalSec % 3600L) / 60L
    val secs = totalSec % 60L
    return if (hrs > 0) String.format("%d:%02d:%02d", hrs, mins, secs)
    else String.format("%02d:%02d", mins, secs)
}
