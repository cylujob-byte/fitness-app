package com.fitnessapp.ui.photos

import android.Manifest
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.core.ZoomState
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.lifecycle.awaitInstance
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Observer
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.fitnessapp.core.domain.calc.PhotoAlignment
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.milliseconds

/** Photos are 3:4 portrait in both the preview and the saved image, so the overlay lines up. */
private val resolutionSelector = ResolutionSelector.Builder()
    .setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY)
    .build()

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PhotoCaptureScreen(
    /** Called after saving, or when skipped. */
    onDone: () -> Unit,
    viewModel: PhotoCaptureViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    var hasPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        hasPermission = it
    }
    LaunchedEffect(Unit) { if (!hasPermission) permissionLauncher.launch(Manifest.permission.CAMERA) }

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val ghost = uiState.ghost
    var ghostAlpha by rememberSaveable { mutableFloatStateOf(0.4f) }

    var tilt = rememberPhoneTilt()
    val currentTilt = tilt.value
    val targetTilt = ghost?.tilt
    val tiltHint = if (currentTilt != null && targetTilt != null) PhotoAlignment.tiltHint(currentTilt, targetTilt) else null
    val aligned = currentTilt != null && targetTilt != null && tiltHint == null
    val haptic = LocalHapticFeedback.current
    LaunchedEffect(aligned) {
        if (aligned) {
            delay(300L.milliseconds)
            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
        }
    }

    var camera by remember { mutableStateOf<Camera?>(null) }
    var zoomRange by remember { mutableStateOf<ClosedFloatingPointRange<Float>?>(null) }
    /** The chosen zoom; NaN until it is taken from the last photo. */
    var zoom by rememberSaveable { mutableFloatStateOf(Float.NaN) }
    LaunchedEffect(uiState.loaded) {
        if (uiState.loaded && zoom.isNaN()) zoom = uiState.ghost?.zoomRatio ?: 1f
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(camera) {
        val zoomState = camera?.cameraInfo?.zoomState
        val observer = Observer<ZoomState> { zoomRange = it.minZoomRatio..it.maxZoomRatio }
        zoomState?.observe(lifecycleOwner, observer)
        onDispose { zoomState?.removeObserver(observer) }
    }
    LaunchedEffect(camera, zoomRange, zoom) {
        val range = zoomRange ?: return@LaunchedEffect
        if (zoom.isNaN()) return@LaunchedEffect
        // Last time's zoom may be out of range, e.g. if the ultra-wide stopped being available.
        val clamped = zoom.coerceIn(range)
        if (clamped != zoom) zoom = clamped else camera?.cameraControl?.setZoomRatio(clamped)
    }
    var saving by remember { mutableStateOf(false) }
    val imageCapture = remember {
        ImageCapture.Builder()
            .setResolutionSelector(resolutionSelector)
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
            .build()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("拍今天的照片") },
                navigationIcon = {
                    IconButton(onClick = onDone) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回") }
                },
                actions = { TextButton(onClick = onDone) { Text("略過") } },
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.fillMaxWidth().aspectRatio(3f / 4f).background(Color.Black)) {
                if (hasPermission) {
                    CameraPreview(imageCapture, onCamera = { camera = it }, modifier = Modifier.fillMaxSize())
                } else {
                    Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("需要相機權限才能拍照", color = Color.White)
                        Button(
                            onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                            modifier = Modifier.padding(top = 8.dp),
                        ) { Text("允許相機") }
                    }
                }
                ghost?.let {
                    AsyncImage(
                        model = it.uri,
                        contentDescription = "上次的照片",
                        contentScale = ContentScale.Crop,
                        alpha = ghostAlpha,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                // Center line to keep the body in the same place each time.
                Box(
                    Modifier.align(Alignment.Center).fillMaxHeight().width(1.dp)
                        .background(Color.White.copy(alpha = 0.6f))
                )
                // Pinch to zoom anywhere on the preview.
                Box(
                    Modifier.fillMaxSize().pointerInput(Unit) {
                        detectTransformGestures { _, _, gestureZoom, _ ->
                            val range = zoomRange
                            if (range != null && !zoom.isNaN()) zoom = (zoom * gestureZoom).coerceIn(range)
                        }
                    }
                )

                if (currentTilt != null && targetTilt != null) {
                    if (aligned) Box(Modifier.matchParentSize().border(3.dp, AlignedColor))
                    Text(
                        text = tiltHint?.text() ?: "角度和上次相同",
                        color = if (aligned) AlignedColor else Color.White,
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.align(Alignment.TopCenter).padding(top = 12.dp)
                            .background(Color.Black.copy(alpha = 0.55f), CircleShape)
                            .padding(horizontal = 14.dp, vertical = 6.dp),
                    )

                    TiltLevel(
                        current = currentTilt,
                        target = targetTilt,
                        aligned = aligned,
                        modifier = Modifier.align(Alignment.BottomEnd).padding(12.dp),   // 放在右下角
                    )
                }

                zoomRange?.takeIf { hasPermission && !zoom.isNaN() }?.let { range ->
                    ZoomButtons(
                        zoom = zoom,
                        range = range,
                        onZoom = { zoom = it.coerceIn(range) },
                        onUnsupported = { preset ->
                            val message = if (preset < 1f) "這支手機沒有開放超廣角鏡頭給 App 使用"
                            else "這支手機的相機最多只能放大到 ${formatZoom(range.endInclusive)}"
                            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 12.dp),
                    )
                }
            }

            if (ghost != null) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text("上次照片", style = MaterialTheme.typography.labelLarge)
                    Slider(
                        value = ghostAlpha,
                        onValueChange = { ghostAlpha = it },
                        valueRange = 0f..0.8f,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                if (saving) {
                    CircularProgressIndicator()
                } else {
                    FilledIconButton(
                        onClick = {
                            saving = true
                            val shotTilt = tilt.value
                            capture(
                                imageCapture = imageCapture,
                                context = context,
                                onSaved = { uri -> viewModel.save(uri, zoom.takeUnless { it.isNaN() } ?: 1f, tilt = shotTilt, onDone) },
                                onError = {
                                    saving = false
                                    Toast.makeText(context, "拍照失敗，請再試一次", Toast.LENGTH_SHORT).show()
                                },
                            )
                        },
                        enabled = hasPermission,
                        shape = CircleShape,
                        colors = IconButtonDefaults.filledIconButtonColors(containerColor = MaterialTheme.colorScheme.primary),
                        modifier = Modifier.size(72.dp).border(4.dp, MaterialTheme.colorScheme.primaryContainer, CircleShape),
                    ) {}
                }
            }
        }
    }
}

private val zoomPresets = listOf(0.5f, 1f, 2f)

/**
 * Quick zoom buttons like the system camera: the one in use shows the actual zoom. A preset the
 * camera can't reach is greyed out; the ultra-wide is only offered when the phone exposes it.
 */
@Composable
private fun ZoomButtons(
    zoom: Float,
    range: ClosedFloatingPointRange<Float>,
    onZoom: (Float) -> Unit,
    onUnsupported: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    // Some ultra-wides bottom out at 0.6x; the 0.5x button still means "widest".
    fun supported(preset: Float) = if (preset < 1f) range.start < 0.95f else range.endInclusive >= preset
    val active = zoomPresets.indexOfLast { supported(it) && zoom >= it.coerceIn(range) - 0.01f }

    Row(
        modifier.background(Color.Black.copy(alpha = 0.45f), CircleShape).padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        zoomPresets.forEachIndexed { index, preset ->
            val enabled = supported(preset)
            val selected = index == active
            Box(
                Modifier
                    .size(40.dp)
                    .background(if (selected) Color.White.copy(alpha = 0.25f) else Color.Transparent, CircleShape)
                    .clickable { if (enabled) onZoom(preset) else onUnsupported(preset) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    formatZoom(if (selected) zoom else preset),
                    style = MaterialTheme.typography.labelMedium,
                    color = when {
                        !enabled -> Color.White.copy(alpha = 0.35f)
                        selected -> Color(0xFFFFD54F)
                        else -> Color.White
                    },
                )
            }
        }
    }
}

/** "1x", "2x", "0.5x", "1.3x". */
private fun formatZoom(zoom: Float): String {
    val tenths = (zoom * 10).roundToInt()
    return if (tenths % 10 == 0) "${tenths / 10}x" else "${tenths / 10}.${tenths % 10}x"
}

@Composable
private fun CameraPreview(imageCapture: ImageCapture, onCamera: (Camera) -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val previewView = remember {
        PreviewView(context).apply { scaleType = PreviewView.ScaleType.FILL_CENTER }
    }
    AndroidView(factory = { previewView }, modifier = modifier)

    LaunchedEffect(lifecycleOwner) {
        val provider = ProcessCameraProvider.awaitInstance(context)
        val preview = Preview.Builder().setResolutionSelector(resolutionSelector).build()
        preview.surfaceProvider = previewView.surfaceProvider
        provider.unbindAll()
        // Rear camera: it faces the mirror while the screen faces you.
        onCamera(provider.bindToLifecycle(lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA, preview, imageCapture))
    }
    DisposableEffect(lifecycleOwner) {
        onDispose { ProcessCameraProvider.getInstance(context).get().unbindAll() }
    }
}

/** Saves to the gallery under Pictures/FitnessApp and reports the new content URI. */
private fun capture(
    imageCapture: ImageCapture,
    context: Context,
    onSaved: (String) -> Unit,
    onError: () -> Unit,
) {
    val name = "fitness_" + SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
    val values = ContentValues().apply {
        put(MediaStore.Images.Media.DISPLAY_NAME, name)
        put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
        put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/FitnessApp")
    }
    val options = ImageCapture.OutputFileOptions
        .Builder(context.contentResolver, MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
        .build()
    imageCapture.takePicture(
        options,
        ContextCompat.getMainExecutor(context),
        object : ImageCapture.OnImageSavedCallback {
            override fun onImageSaved(output: ImageCapture.OutputFileResults) {
                output.savedUri?.let { onSaved(it.toString()) } ?: onError()
            }

            override fun onError(exception: ImageCaptureException) = onError()
        },
    )
}
