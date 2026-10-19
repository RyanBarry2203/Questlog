package com.ryanbarry.questlog.ui.camera

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.view.CameraController
import androidx.camera.view.LifecycleCameraController
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ryanbarry.questlog.R
import com.ryanbarry.questlog.sensors.LightLevel
import java.io.File

/**
 * Camera flow: check the device has a camera -> ask for permission -> show the live preview ->
 * capture to app storage -> hand the file path back to the editor, which displays it.
 */
@Composable
fun CameraRoute(
    viewModel: CameraViewModel,
    onPhotoCaptured: (String) -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val activity = LocalActivity.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    val hasCameraHardware = remember {
        context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY)
    }
    var hasPermission by remember { mutableStateOf(isCameraPermissionGranted(context)) }
    var permissionRequested by rememberSaveable { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasPermission = granted
        permissionRequested = true
    }

    // Ask once when the screen first opens.
    LaunchedEffect(Unit) {
        if (hasCameraHardware && !hasPermission && !permissionRequested) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }
    // The user may grant the permission in system settings and come back, so re-check on resume.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        hasPermission = isCameraPermissionGranted(context)
    }

    LaunchedEffect(uiState.capturedPhotoPath) {
        uiState.capturedPhotoPath?.let(onPhotoCaptured)
    }

    when {
        !hasCameraHardware -> CameraMessage(
            title = "No camera available",
            message = "This device doesn't have a camera. You can still add the game without a cover photo.",
            onBack = onBack,
        )
        !hasPermission -> {
            // After a denial Android stops showing the dialog once the user picks "Don't allow" again;
            // at that point the only way forward is the app's page in system settings.
            val canAskAgain = !permissionRequested ||
                activity?.shouldShowRequestPermissionRationale(Manifest.permission.CAMERA) == true
            CameraMessage(
                title = "Camera permission needed",
                message = "Questlog uses the camera only to take cover photos for your games. Photos stay on this device.",
                onBack = onBack,
                actionLabel = if (canAskAgain) "Allow camera" else "Open settings",
                onAction = {
                    if (canAskAgain) {
                        permissionLauncher.launch(Manifest.permission.CAMERA)
                    } else {
                        context.startActivity(
                            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)),
                        )
                    }
                },
            )
        }
        else -> {
            val lightLevel by viewModel.lightLevel.collectAsStateWithLifecycle()
            CameraPreviewScreen(
                uiState = uiState,
                flashMode = cameraXFlashMode(resolveFlash(uiState.flashSetting, lightLevel)),
                onCycleFlash = viewModel::cycleFlash,
                onStartCapture = viewModel::startCapture,
                onCaptureSaved = viewModel::onCaptureSaved,
                onCaptureFailed = viewModel::onCaptureFailed,
                onCameraUnavailable = viewModel::onCameraUnavailable,
                onErrorShown = viewModel::errorShown,
                onBack = onBack,
                overlay = { LightChip(viewModel.hasLightSensor, lightLevel, uiState.flashSetting) },
            )
        }
    }
}

/** Tells the user what the light sensor sees and what that means for the flash. */
@Composable
private fun LightChip(hasLightSensor: Boolean, lightLevel: LightLevel?, flashSetting: FlashSetting) {
    val text = when {
        flashSetting != FlashSetting.AUTO -> "Flash ${flashSetting.label.lowercase()} (manual)"
        !hasLightSensor -> "No light sensor: using camera auto flash"
        lightLevel == null -> "Measuring light..."
        else -> lightLevel.description
    }
    Surface(color = Color.Black.copy(alpha = 0.55f), contentColor = Color.White, shape = MaterialTheme.shapes.small) {
        Text(text, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
    }
}

private fun isCameraPermissionGranted(context: android.content.Context) =
    ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED

private fun cameraXFlashMode(flash: EffectiveFlash): Int = when (flash) {
    EffectiveFlash.CAMERA_AUTO -> ImageCapture.FLASH_MODE_AUTO
    EffectiveFlash.ON -> ImageCapture.FLASH_MODE_ON
    EffectiveFlash.OFF -> ImageCapture.FLASH_MODE_OFF
}

@Composable
private fun CameraPreviewScreen(
    uiState: CameraUiState,
    flashMode: Int,
    onCycleFlash: () -> Unit,
    onStartCapture: () -> File?,
    onCaptureSaved: (File) -> Unit,
    onCaptureFailed: (File) -> Unit,
    onCameraUnavailable: () -> Unit,
    onErrorShown: () -> Unit,
    onBack: () -> Unit,
    overlay: @Composable () -> Unit = {},
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val snackbarHostState = remember { SnackbarHostState() }

    // LifecycleCameraController opens the camera when the screen is started and releases it when
    // stopped (for example when the app goes to the background), so no manual open/close is needed.
    val controller = remember {
        LifecycleCameraController(context).apply { setEnabledUseCases(CameraController.IMAGE_CAPTURE) }
    }
    DisposableEffect(lifecycleOwner) {
        controller.bindToLifecycle(lifecycleOwner)
        onDispose { controller.unbind() }
    }
    LaunchedEffect(controller) {
        controller.initializationFuture.addListener({
            try {
                controller.initializationFuture.get()
                // Fall back to the front camera on devices without a back camera.
                if (!controller.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA)) {
                    if (controller.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA)) {
                        controller.cameraSelector = CameraSelector.DEFAULT_FRONT_CAMERA
                    } else {
                        onCameraUnavailable()
                    }
                }
            } catch (e: Exception) {
                onCameraUnavailable()
            }
        }, ContextCompat.getMainExecutor(context))
    }
    LaunchedEffect(flashMode) {
        controller.imageCaptureFlashMode = flashMode
    }
    LaunchedEffect(uiState.errorMessage) {
        uiState.errorMessage?.let {
            snackbarHostState.showSnackbar(it)
            onErrorShown()
        }
    }

    val takePhoto = {
        onStartCapture()?.let { file ->
            controller.takePicture(
                ImageCapture.OutputFileOptions.Builder(file).build(),
                ContextCompat.getMainExecutor(context),
                object : ImageCapture.OnImageSavedCallback {
                    override fun onImageSaved(output: ImageCapture.OutputFileResults) = onCaptureSaved(file)
                    override fun onError(exception: androidx.camera.core.ImageCaptureException) = onCaptureFailed(file)
                },
            )
        }
        Unit
    }

    Scaffold(snackbarHost = { SnackbarHost(snackbarHostState) }, containerColor = Color.Black) { _ ->
        BoxWithConstraints(Modifier.fillMaxSize().background(Color.Black)) {
            val landscape = maxWidth > maxHeight
            AndroidView(
                factory = { viewContext ->
                    PreviewView(viewContext).apply {
                        scaleType = PreviewView.ScaleType.FILL_CENTER
                        this.controller = controller
                    }
                },
                modifier = Modifier.fillMaxSize(),
            )
            Box(Modifier.fillMaxSize().safeDrawingPadding()) {
                IconButton(
                    onClick = onBack,
                    colors = IconButtonDefaults.iconButtonColors(containerColor = Color.Black.copy(alpha = 0.4f), contentColor = Color.White),
                    modifier = Modifier.align(Alignment.TopStart).padding(8.dp),
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
                Box(Modifier.align(Alignment.TopCenter).padding(8.dp)) { overlay() }

                // Controls sit along the bottom in portrait and down the right-hand side in landscape,
                // so the shutter is always within thumb reach and never covers the middle of the shot.
                val controls: @Composable () -> Unit = {
                    FlashButton(uiState.flashSetting, onCycleFlash)
                    ShutterButton(isCapturing = uiState.isCapturing, onClick = takePhoto)
                    Box(Modifier.size(48.dp))
                }
                if (landscape) {
                    Column(
                        Modifier.align(Alignment.CenterEnd).fillMaxHeight().padding(16.dp),
                        verticalArrangement = Arrangement.SpaceEvenly,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) { controls() }
                } else {
                    Row(
                        Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(24.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically,
                    ) { controls() }
                }
            }
        }
    }
}

@Composable
private fun FlashButton(setting: FlashSetting, onClick: () -> Unit) {
    IconButton(
        onClick = onClick,
        colors = IconButtonDefaults.iconButtonColors(containerColor = Color.Black.copy(alpha = 0.4f), contentColor = Color.White),
        modifier = Modifier.size(48.dp),
    ) {
        Icon(
            painterResource(if (setting == FlashSetting.OFF) R.drawable.ic_flash_off else R.drawable.ic_flash_on),
            contentDescription = "Flash: ${setting.label}. Tap to change",
        )
    }
}

@Composable
private fun ShutterButton(isCapturing: Boolean, onClick: () -> Unit) {
    FilledIconButton(onClick = onClick, enabled = !isCapturing, modifier = Modifier.size(76.dp)) {
        if (isCapturing) {
            CircularProgressIndicator(Modifier.size(32.dp), color = MaterialTheme.colorScheme.onPrimary)
        } else {
            Icon(painterResource(R.drawable.ic_camera), contentDescription = "Take photo", modifier = Modifier.size(36.dp))
        }
    }
}

@Composable
private fun CameraMessage(
    title: String,
    message: String,
    onBack: () -> Unit,
    actionLabel: String? = null,
    onAction: () -> Unit = {},
) {
    Surface(Modifier.fillMaxSize()) {
        Column(
            Modifier.safeDrawingPadding().padding(32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(painterResource(R.drawable.ic_camera), contentDescription = null, modifier = Modifier.size(56.dp), tint = MaterialTheme.colorScheme.primary)
            Text(title, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
            Text(message, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
            if (actionLabel != null) Button(onClick = onAction) { Text(actionLabel) }
            TextButton(onClick = onBack) { Text("Go back") }
        }
    }
}
