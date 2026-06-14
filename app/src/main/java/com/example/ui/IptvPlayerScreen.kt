package com.example.ui

import android.app.Activity
import android.content.Context
import android.content.pm.ActivityInfo
import android.media.AudioManager
import android.view.ViewGroup
import androidx.annotation.OptIn
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.data.LiveChannel
import com.example.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// Quality representation for ExoPlayer stream override
sealed class VideoQuality {
    object Auto : VideoQuality() {
        override fun toString(): String = "خودکار (Auto)"
    }
    data class Manual(
        val group: Tracks.Group,
        val trackIndex: Int,
        val label: String
    ) : VideoQuality()
}

@OptIn(UnstableApi::class)
@Composable
fun IptvPlayerScreen(
    channel: LiveChannel,
    onBack: () -> Unit,
    onNextChannel: () -> Unit,
    onPrevChannel: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    // Screen rotation management (rotate and restore)
    DisposableEffect(Unit) {
        val activity = context as? Activity
        val originalOrientation = activity?.requestedOrientation ?: ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        
        // Hide standard system navigation ui during playback
        val decorView = activity?.window?.decorView
        decorView?.systemUiVisibility = (
                ViewGroup.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                or ViewGroup.SYSTEM_UI_FLAG_FULLSCREEN
                or ViewGroup.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                or ViewGroup.SYSTEM_UI_FLAG_LAYOUT_STABLE
                or ViewGroup.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                or ViewGroup.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
        )

        onDispose {
            activity?.requestedOrientation = originalOrientation
            decorView?.systemUiVisibility = ViewGroup.SYSTEM_UI_FLAG_VISIBLE
        }
    }

    // Audio & Brightness utils
    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val maxVolume = remember { audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC) }
    
    var currentVolume by remember { mutableStateOf(audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)) }
    var currentBrightness by remember {
        val activity = context as? Activity
        val lp = activity?.window?.attributes
        mutableStateOf(if (lp != null && lp.screenBrightness >= 0f) lp.screenBrightness else 0.5f)
    }

    // ExoPlayer instances
    val exoPlayer = remember {
        ExoPlayer.Builder(context).build().apply {
            playWhenReady = true
        }
    }

    // React to channel change
    LaunchedEffect(channel.streamUrl) {
        exoPlayer.stop()
        exoPlayer.clearMediaItems()
        exoPlayer.setMediaItem(MediaItem.fromUri(channel.streamUrl))
        exoPlayer.prepare()
        exoPlayer.play()
    }

    DisposableEffect(exoPlayer) {
        onDispose {
            exoPlayer.release()
        }
    }

    // Player controls, aspect ratio and lock states
    var isPlayingState by remember { mutableStateOf(true) }
    var isPlayerLoading by remember { mutableStateOf(true) }
    var resizeMode by remember { mutableIntStateOf(AspectRatioFrameLayout.RESIZE_MODE_FIT) }
    var isLocked by remember { mutableStateOf(false) }
    var showControls by remember { mutableStateOf(true) }

    // Auto-hide controls timer
    LaunchedEffect(showControls, isPlayingState, isLocked) {
        if (showControls && !isLocked) {
            delay(5000)
            showControls = false
        }
    }

    // Register active ExoPlayer playback listener
    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                isPlayingState = isPlaying
            }
            override fun onPlaybackStateChanged(state: Int) {
                isPlayerLoading = state == Player.STATE_BUFFERING
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            exoPlayer.removeListener(listener)
        }
    }

    // Dynamic Video Qualities list state
    var availableQualities by remember { mutableStateOf(listOf<VideoQuality>(VideoQuality.Auto)) }
    var selectedQuality by remember { mutableStateOf<VideoQuality>(VideoQuality.Auto) }
    var isQualityDropdownOpen by remember { mutableStateOf(false) }

    // Read track selections from Player
    DisposableEffect(exoPlayer) {
        val qualityListener = object : Player.Listener {
            override fun onTracksChanged(tracks: Tracks) {
                val list = mutableListOf<VideoQuality>(VideoQuality.Auto)
                tracks.groups.forEach { group ->
                    if (group.type == C.TRACK_TYPE_VIDEO) {
                        for (i in 0 until group.length) {
                            if (group.isTrackSupported(i)) {
                                val format = group.getTrackFormat(i)
                                val label = if (format.height > 0) "${format.height}p" else "کیفیت ${i + 1}"
                                list.add(VideoQuality.Manual(group, i, label))
                            }
                        }
                    }
                }
                availableQualities = list
            }
        }
        exoPlayer.addListener(qualityListener)
        onDispose {
            exoPlayer.removeListener(qualityListener)
        }
    }

    // Gesture indication HUD states
    var activeGestureBrightnessIndication by remember { mutableStateOf(false) }
    var activeGestureVolumeIndication by remember { mutableStateOf(false) }

    // Apply brightness to screen Window
    fun applyBrightness(value: Float) {
        currentBrightness = value
        val activity = context as? Activity
        val lp = activity?.window?.attributes
        if (lp != null) {
            lp.screenBrightness = value
            activity.window.attributes = lp
        }
    }

    // Apply volume to audio device manager
    fun applyVolume(value: Int) {
        currentVolume = value.coerceIn(0, maxVolume)
        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, currentVolume, 0)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            // Gesture triggers (Horizontal Swipe or Tap)
            .pointerInput(isLocked) {
                if (isLocked) {
                    detectDragGestures(
                        onDrag = { _, _ -> },
                        onDragEnd = { showControls = !showControls }
                    )
                } else {
                    detectDragGestures(
                        onDragStart = { },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            // Left 50% for Brightness, Right 50% for Volume
                            val isLeft = change.position.x < size.width / 2f
                            val deltaInPercent = -dragAmount.y / size.height.toFloat()

                            if (isLeft) {
                                activeGestureBrightnessIndication = true
                                activeGestureVolumeIndication = false
                                val nextBrightness = (currentBrightness + deltaInPercent).coerceIn(0.01f, 1f)
                                applyBrightness(nextBrightness)
                            } else {
                                activeGestureVolumeIndication = true
                                activeGestureBrightnessIndication = false
                                // Map volume granularity
                                val deltaVol = (deltaInPercent * maxVolume).toInt()
                                val nextVolumeIndex = (currentVolume + (if (deltaVol == 0 && deltaInPercent != 0f) {
                                    if (deltaInPercent > 0) 1 else -1
                                } else deltaVol))
                                applyVolume(nextVolumeIndex)
                            }
                        },
                        onDragEnd = {
                            coroutineScope.launch {
                                delay(1200)
                                activeGestureBrightnessIndication = false
                                activeGestureVolumeIndication = false
                            }
                        }
                    )
                }
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                showControls = !showControls
            }
    ) {
        // 1. Android Native ExoPlayer Stream Render View
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    useController = false
                    player = exoPlayer
                    this.resizeMode = resizeMode
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                }
            },
            update = { view ->
                view.resizeMode = resizeMode
            },
            modifier = Modifier.fillMaxSize()
        )

        // 2. GestureHUD Displays (Centered overlay bars styled like high-end TVs)
        AnimatedVisibility(
            visible = activeGestureBrightnessIndication,
            enter = fadeIn() + scaleIn(),
            exit = fadeOut() + scaleOut(),
            modifier = Modifier.align(Alignment.CenterStart).padding(start = 48.dp)
        ) {
            GestureSliderIndicator(
                value = currentBrightness,
                maxValue = 1f,
                iconType = Icons.Default.Brightness5,
                title = "روشنایی", // Brightness in Persian
                accentColor = Color(0xFFFFD54F)
            )
        }

        AnimatedVisibility(
            visible = activeGestureVolumeIndication,
            enter = fadeIn() + scaleIn(),
            exit = fadeOut() + scaleOut(),
            modifier = Modifier.align(Alignment.CenterEnd).padding(end = 48.dp)
        ) {
            GestureSliderIndicator(
                value = currentVolume.toFloat(),
                maxValue = maxVolume.toFloat(),
                iconType = if (currentVolume == 0) Icons.Default.VolumeOff else Icons.Default.VolumeUp,
                title = "صدا", // Sound/Volume in Persian
                accentColor = SophisticatedPrimary
            )
        }

        // 3. Loading state Overlay (Buffer spinner)
        if (isPlayerLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.4f)),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(color = SophisticatedPrimary, strokeWidth = 5.dp)
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "در حال دریافت پخش زنده...",
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }

        // 4. Custom Cinematic Overlay Controller (Displays with linear top/bottom gradients)
        AnimatedVisibility(
            visible = showControls,
            enter = fadeIn(animationSpec = tween(250)),
            exit = fadeOut(animationSpec = tween(250))
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                // Background screen gradients
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(110.dp)
                        .align(Alignment.TopCenter)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Black.copy(alpha = 0.8f), Color.Transparent)
                            )
                        )
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp)
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.9f))
                            )
                        )
                )

                // A. Top Action Bar Controls
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .padding(horizontal = 24.dp, vertical = 20.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Back
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.4f))
                            .testTag("player_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "بازگشت",
                            tint = Color.White
                        )
                    }

                    Spacer(modifier = Modifier.width(16.dp))

                    // Channel titles and info
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = channel.name,
                            color = Color.White,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(SophisticatedPrimary.copy(alpha = 0.2f))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = "پخش زنده",
                                    color = SophisticatedPrimary,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = channel.groupTitle ?: "سایر",
                                color = Color.White.copy(alpha = 0.6f),
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    // Main locks
                    IconButton(
                        onClick = { isLocked = !isLocked },
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (isLocked) Color(0xFFFF5252).copy(alpha = 0.6f) else Color.Black.copy(alpha = 0.4f))
                    ) {
                        Icon(
                            imageVector = if (isLocked) Icons.Default.Lock else Icons.Default.LockOpen,
                            contentDescription = "قفل کردن",
                            tint = if (isLocked) Color.White else Color.White.copy(alpha = 0.8f)
                        )
                    }
                }

                // B. Bottom Audio/Playback controller actions (Shown only if controller triggers aren't locked)
                if (!isLocked) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.BottomCenter)
                            .padding(horizontal = 24.dp, vertical = 24.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        // Left-side selectors: Quality & Aspect-Ratio adjustments
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            // Quality select
                            Box {
                                Button(
                                    onClick = { isQualityDropdownOpen = true },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color.White.copy(alpha = 0.15f),
                                        contentColor = Color.White
                                    ),
                                    shape = RoundedCornerShape(8.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    modifier = Modifier.height(38.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Settings,
                                        contentDescription = "کیفیت پخش",
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = when (val q = selectedQuality) {
                                            is VideoQuality.Auto -> "کیفیت: خودکار"
                                            is VideoQuality.Manual -> "کیفیت: ${q.label}"
                                        },
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }

                                DropdownMenu(
                                    expanded = isQualityDropdownOpen,
                                    onDismissRequest = { isQualityDropdownOpen = false },
                                    modifier = Modifier.background(DarkSurface)
                                ) {
                                    availableQualities.forEach { quality ->
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = when (quality) {
                                                        is VideoQuality.Auto -> "تنظیم خودکار (Auto)"
                                                        is VideoQuality.Manual -> quality.label
                                                    },
                                                    color = if (selectedQuality == quality) SophisticatedPrimary else Color.White,
                                                    fontSize = 13.sp
                                                )
                                            },
                                            onClick = {
                                                selectedQuality = quality
                                                isQualityDropdownOpen = false
                                                when (quality) {
                                                    is VideoQuality.Auto -> {
                                                        exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
                                                            .buildUpon()
                                                            .clearOverrides()
                                                            .build()
                                                    }
                                                    is VideoQuality.Manual -> {
                                                        exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
                                                            .buildUpon()
                                                            .setOverrideForType(
                                                                TrackSelectionOverride(
                                                                    quality.group.mediaTrackGroup,
                                                                    quality.trackIndex
                                                                )
                                                            )
                                                            .build()
                                                    }
                                                }
                                            }
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.width(12.dp))

                            // Resize mode selector
                            IconButton(
                                onClick = {
                                    resizeMode = when (resizeMode) {
                                        AspectRatioFrameLayout.RESIZE_MODE_FIT -> AspectRatioFrameLayout.RESIZE_MODE_FILL
                                        AspectRatioFrameLayout.RESIZE_MODE_FILL -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                                        else -> AspectRatioFrameLayout.RESIZE_MODE_FIT
                                    }
                                },
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color.White.copy(alpha = 0.15f))
                                    .size(38.dp)
                            ) {
                                Icon(
                                    imageVector = when (resizeMode) {
                                        AspectRatioFrameLayout.RESIZE_MODE_FIT -> Icons.Default.FullscreenExit
                                        AspectRatioFrameLayout.RESIZE_MODE_FILL -> Icons.Default.AspectRatio
                                        else -> Icons.Default.Fullscreen
                                    },
                                    contentDescription = "تغییر مقیاس تصویر",
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        // Center controllers: Playback toggles, next channel, prev channel
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            // Prev channel
                            IconButton(
                                onClick = onPrevChannel,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.15f))
                                    .size(44.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.SkipPrevious,
                                    contentDescription = "کانال قبلی",
                                    tint = Color.White
                                )
                            }

                            Spacer(modifier = Modifier.width(16.dp))

                            // Big play/pause
                            IconButton(
                                onClick = {
                                    if (isPlayingState) exoPlayer.pause() else exoPlayer.play()
                                },
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(SophisticatedPrimary)
                                    .size(54.dp)
                            ) {
                                Icon(
                                    imageVector = if (isPlayingState) Icons.Default.Pause else Icons.Default.PlayArrow,
                                    contentDescription = "پخش/توقف",
                                    tint = SophisticatedOnPrimary,
                                    modifier = Modifier.size(28.dp)
                                )
                            }

                            Spacer(modifier = Modifier.width(16.dp))

                            // Next channel
                            IconButton(
                                onClick = onNextChannel,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.15f))
                                    .size(44.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.SkipNext,
                                    contentDescription = "کانال بعدی",
                                    tint = Color.White
                                )
                            }
                        }

                        // Right side display modes (Indicates current resize mode label)
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color.Black.copy(alpha = 0.4f))
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = when (resizeMode) {
                                    AspectRatioFrameLayout.RESIZE_MODE_FIT -> "اندازه: متناسب"
                                    AspectRatioFrameLayout.RESIZE_MODE_FILL -> "اندازه: تمام صفحه"
                                    else -> "اندازه: کشیده"
                                },
                                color = Color.White.copy(alpha = 0.7f),
                                fontSize = 10.sp
                            )
                        }
                    }
                } else {
                    // Small warning overlay showing locked mode
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 32.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color.Black.copy(alpha = 0.6f))
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = "صفحه نمایش قفل شده است. برای لغو از بالا قفل را لمس کنید",
                            color = Color(0xFFFF5252),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

// Slideline visual overlay display for Gestures
@Composable
fun GestureSliderIndicator(
    value: Float,
    maxValue: Float,
    iconType: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    accentColor: Color
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = DarkSurface.copy(alpha = 0.85f)),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.width(72.dp)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(vertical = 14.dp, horizontal = 8.dp)
        ) {
            Icon(
                imageVector = iconType,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(24.dp)
            )
            Spacer(modifier = Modifier.height(10.dp))
            
            // Thin vertical seek progress bar
            Box(
                modifier = Modifier
                    .width(6.dp)
                    .height(120.dp)
                    .clip(CapsuleShape)
                    .background(Color.White.copy(alpha = 0.15f))
            ) {
                val percentage = (value / maxValue).coerceIn(0f, 1f)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(percentage)
                        .align(Alignment.BottomCenter)
                        .background(accentColor)
                )
            }
            
            Spacer(modifier = Modifier.height(10.dp))
            val percentLabel = "${((value / maxValue) * 100).toInt()}%"
            Text(
                text = percentLabel,
                color = Color.White,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = title,
                color = Color.White.copy(alpha = 0.5f),
                fontSize = 9.sp,
                fontWeight = FontWeight.Normal
            )
        }
    }
}

private val CapsuleShape = RoundedCornerShape(3.dp)
