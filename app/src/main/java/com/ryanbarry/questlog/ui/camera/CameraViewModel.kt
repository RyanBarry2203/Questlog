package com.ryanbarry.questlog.ui.camera

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.ryanbarry.questlog.AppContainer
import com.ryanbarry.questlog.data.photo.PhotoStorage
import com.ryanbarry.questlog.sensors.DeviceSensors
import com.ryanbarry.questlog.sensors.LightLevel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import java.io.File

/** What the user has chosen for the flash. AUTO lets the light sensor decide. */
enum class FlashSetting(val label: String) { AUTO("Auto"), ON("On"), OFF("Off") }

/** The flash behaviour actually sent to CameraX after combining the user's choice with the light sensor. */
enum class EffectiveFlash { ON, OFF, CAMERA_AUTO }

/**
 * In AUTO, a light-sensor reading decides: dark -> flash on, otherwise off. With no reading
 * (no light sensor, or no value yet) CameraX's own auto flash is used instead.
 */
fun resolveFlash(setting: FlashSetting, lightLevel: LightLevel?): EffectiveFlash = when (setting) {
    FlashSetting.ON -> EffectiveFlash.ON
    FlashSetting.OFF -> EffectiveFlash.OFF
    FlashSetting.AUTO -> when (lightLevel) {
        null -> EffectiveFlash.CAMERA_AUTO
        LightLevel.DARK -> EffectiveFlash.ON
        LightLevel.DIM, LightLevel.BRIGHT -> EffectiveFlash.OFF
    }
}

data class CameraUiState(
    val flashSetting: FlashSetting = FlashSetting.AUTO,
    val isCapturing: Boolean = false,
    /** Set once a photo has been saved; the screen hands it back to the editor and closes. */
    val capturedPhotoPath: String? = null,
    val errorMessage: String? = null,
)

class CameraViewModel(
    private val photoStorage: PhotoStorage,
    sensors: DeviceSensors,
) : ViewModel() {

    private val _uiState = MutableStateFlow(CameraUiState())
    val uiState: StateFlow<CameraUiState> = _uiState.asStateFlow()

    val hasLightSensor: Boolean = sensors.hasLightSensor

    /**
     * Live light level. WhileSubscribed means the sensor listener is registered only while the
     * camera screen is collecting this (collectAsStateWithLifecycle stops when the app is in the
     * background), with a short grace period so a rotation doesn't re-register it.
     */
    val lightLevel: StateFlow<LightLevel?> = sensors.lightLux()
        .map(LightLevel::fromLux)
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun cycleFlash() = _uiState.update {
        val next = FlashSetting.entries[(it.flashSetting.ordinal + 1) % FlashSetting.entries.size]
        it.copy(flashSetting = next)
    }

    /** Returns the file to write to, or null if a capture is already running (stops double taps). */
    fun startCapture(): File? {
        if (_uiState.value.isCapturing) return null
        _uiState.update { it.copy(isCapturing = true, errorMessage = null) }
        return photoStorage.newPhotoFile()
    }

    fun onCaptureSaved(file: File) = _uiState.update { it.copy(isCapturing = false, capturedPhotoPath = file.absolutePath) }

    fun onCaptureFailed(file: File) {
        photoStorage.delete(file.absolutePath)
        _uiState.update { it.copy(isCapturing = false, errorMessage = "Couldn't take the photo. Please try again.") }
    }

    fun onCameraUnavailable() = _uiState.update {
        it.copy(errorMessage = "The camera couldn't be started. It may be in use by another app.")
    }

    fun errorShown() = _uiState.update { it.copy(errorMessage = null) }

    companion object {
        fun factory(container: AppContainer) = viewModelFactory {
            initializer { CameraViewModel(container.photoStorage, container.deviceSensors) }
        }
    }
}
