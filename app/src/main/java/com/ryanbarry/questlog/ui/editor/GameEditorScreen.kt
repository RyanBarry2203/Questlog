package com.ryanbarry.questlog.ui.editor

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ryanbarry.questlog.data.local.GameStatus
import com.ryanbarry.questlog.data.local.Platform
import com.ryanbarry.questlog.domain.GameValidator
import com.ryanbarry.questlog.ui.common.CoverImage
import com.ryanbarry.questlog.ui.common.MaxFormWidth
import com.ryanbarry.questlog.ui.common.RatingPicker

@Composable
fun GameEditorRoute(
    viewModel: GameEditorViewModel,
    onClose: () -> Unit,
    onTakePhoto: () -> Unit,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(uiState.isSaved) {
        if (uiState.isSaved) onClose()
    }

    GameEditorScreen(
        uiState = uiState,
        onTitleChange = viewModel::onTitleChange,
        onPlatformChange = viewModel::onPlatformChange,
        onStatusChange = viewModel::onStatusChange,
        onRatingChange = viewModel::onRatingChange,
        onTakePhoto = onTakePhoto,
        onRemovePhoto = viewModel::onRemovePhoto,
        onSave = viewModel::save,
        onCancel = onClose,
        onErrorShown = viewModel::errorShown,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GameEditorScreen(
    uiState: GameEditorUiState,
    onTitleChange: (String) -> Unit,
    onPlatformChange: (Platform) -> Unit,
    onStatusChange: (GameStatus) -> Unit,
    onRatingChange: (Int?) -> Unit,
    onTakePhoto: () -> Unit,
    onRemovePhoto: () -> Unit,
    onSave: () -> Unit,
    onCancel: () -> Unit,
    onErrorShown: () -> Unit,
) {
    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(uiState.errorMessage) {
        uiState.errorMessage?.let {
            snackbarHostState.showSnackbar(it)
            onErrorShown()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (uiState.isEditing) "Edit game" else "Add game") },
                navigationIcon = {
                    IconButton(onClick = onCancel) { Icon(Icons.Filled.Close, contentDescription = "Cancel") }
                },
                actions = {
                    TextButton(onClick = onSave, enabled = !uiState.isSaving && !uiState.isLoading) { Text("Save") }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { innerPadding ->
        if (uiState.isLoading) {
            Box(Modifier.padding(innerPadding).fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            return@Scaffold
        }
        // Landscape / wide: photo on the left, form on the right. Portrait: one scrolling column.
        BoxWithConstraints(Modifier.padding(innerPadding).fillMaxSize()) {
            if (maxWidth >= 600.dp) {
                Row(
                    Modifier.fillMaxSize().padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(24.dp),
                ) {
                    Column(Modifier.weight(0.4f).verticalScroll(rememberScrollState())) {
                        CoverSection(uiState, onTakePhoto, onRemovePhoto)
                    }
                    Column(Modifier.weight(0.6f).verticalScroll(rememberScrollState())) {
                        FormFields(uiState, onTitleChange, onPlatformChange, onStatusChange, onRatingChange, onSave)
                    }
                }
            } else {
                Column(
                    Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Column(Modifier.widthIn(max = MaxFormWidth)) {
                        CoverSection(uiState, onTakePhoto, onRemovePhoto)
                        FormFields(uiState, onTitleChange, onPlatformChange, onStatusChange, onRatingChange, onSave)
                    }
                }
            }
        }
    }
}

@Composable
private fun CoverSection(uiState: GameEditorUiState, onTakePhoto: () -> Unit, onRemovePhoto: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 8.dp)) {
        ElevatedCard {
            CoverImage(
                photoPath = uiState.coverPhotoPath,
                title = uiState.title.ifBlank { "New game" },
                modifier = Modifier.fillMaxWidth().aspectRatio(16f / 10f),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onTakePhoto) {
                Text(if (uiState.coverPhotoPath == null) "Take cover photo" else "Retake photo")
            }
            if (uiState.coverPhotoPath != null) {
                TextButton(onClick = onRemovePhoto) { Text("Remove photo") }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun FormFields(
    uiState: GameEditorUiState,
    onTitleChange: (String) -> Unit,
    onPlatformChange: (Platform) -> Unit,
    onStatusChange: (GameStatus) -> Unit,
    onRatingChange: (Int?) -> Unit,
    onSave: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(vertical = 8.dp)) {
        OutlinedTextField(
            value = uiState.title,
            onValueChange = onTitleChange,
            label = { Text("Title") },
            isError = uiState.titleError != null,
            supportingText = {
                Text(uiState.titleError ?: "${uiState.title.trim().length} / ${GameValidator.MAX_TITLE_LENGTH}")
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next),
            modifier = Modifier.fillMaxWidth().testTag("titleField"),
        )

        PlatformDropdown(uiState.platform, uiState.platformError, onPlatformChange)

        Text("Status", style = MaterialTheme.typography.titleSmall)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GameStatus.entries.forEach { status ->
                FilterChip(
                    selected = uiState.status == status,
                    onClick = { onStatusChange(status) },
                    label = { Text(status.label) },
                )
            }
        }

        if (uiState.status.canBeRated) {
            Text("Rating", style = MaterialTheme.typography.titleSmall)
            RatingPicker(uiState.rating, onRatingChange)
            if (uiState.ratingError != null) {
                Text(uiState.ratingError, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
        } else {
            Text(
                "You can rate a game once you're playing it.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Button(
            onClick = onSave,
            enabled = !uiState.isSaving,
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        ) {
            Text(if (uiState.isEditing) "Save changes" else "Add to library")
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PlatformDropdown(selected: Platform?, error: String?, onSelect: (Platform) -> Unit) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
        OutlinedTextField(
            value = selected?.label ?: "",
            onValueChange = {},
            readOnly = true,
            label = { Text("Platform") },
            isError = error != null,
            supportingText = error?.let { { Text(it) } },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                .testTag("platformField"),
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            Platform.entries.forEach { platform ->
                DropdownMenuItem(
                    text = { Text(platform.label) },
                    onClick = {
                        onSelect(platform)
                        expanded = false
                    },
                )
            }
        }
    }
}
