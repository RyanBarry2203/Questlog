package com.ryanbarry.questlog.ui.camera

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.ryanbarry.questlog.AppContainer
import com.ryanbarry.questlog.data.photo.PhotoStorage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.io.File

/** What the user has chosen for the flash. AUTO lets the light sensor decide (see the sensors package). */
enum class FlashSetting(val label: String) { AUTO("Auto"), ON("On"), OFF("Off") }

data class CameraUiState(
    val flashSetting: FlashSetting = FlashSetting.AUTO,
    val isCapturing: Boolean = false,
    /** Set once a photo has been saved; the screen hands it back to the editor and closes. */
    val capturedPhotoPath: String? = null,
    val errorMessage: String? = null,
)

class CameraViewModel(private val photoStorage: PhotoStorage) : ViewModel() {

    private val _uiState = MutableStateFlow(CameraUiState())
    val uiState: StateFlow<CameraUiState> = _uiState.asStateFlow()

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
            initializer { CameraViewModel(container.photoStorage) }
        }
    }
}
