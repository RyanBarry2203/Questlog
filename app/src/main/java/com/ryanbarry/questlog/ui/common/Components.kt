package com.ryanbarry.questlog.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.ryanbarry.questlog.data.local.GameStatus
import com.ryanbarry.questlog.domain.GameValidator
import java.io.File

/**
 * Shows the game's cover photo, or a coloured tile with the game's initials when there is none.
 * Coil decodes the file off the main thread and applies the photo's EXIF rotation.
 */
@Composable
fun CoverImage(
    photoPath: String?,
    title: String,
    modifier: Modifier = Modifier,
) {
    if (photoPath != null) {
        AsyncImage(
            model = File(photoPath),
            contentDescription = "Cover photo for $title",
            contentScale = ContentScale.Crop,
            modifier = modifier.background(MaterialTheme.colorScheme.surfaceContainerHighest),
        )
    } else {
        Box(
            modifier = modifier
                .background(MaterialTheme.colorScheme.primaryContainer)
                .semantics { contentDescription = "No cover photo for $title" },
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = initialsOf(title),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }
    }
}

private fun initialsOf(title: String): String =
    title.split(" ").filter { it.isNotBlank() }.take(2).joinToString("") { it.first().uppercase() }.ifEmpty { "?" }

/** Read-only star rating. Announced to screen readers as a single phrase rather than five icons. */
@Composable
fun RatingStars(rating: Int?, modifier: Modifier = Modifier, starSize: Dp = 16.dp) {
    val description = if (rating == null) "Not rated" else "Rated $rating out of ${GameValidator.MAX_RATING}"
    Row(modifier.semantics(mergeDescendants = true) { contentDescription = description }) {
        repeat(GameValidator.MAX_RATING) { index ->
            Icon(
                imageVector = Icons.Filled.Star,
                contentDescription = null,
                tint = starTint(filled = rating != null && index < rating),
                modifier = Modifier.size(starSize),
            )
        }
    }
}

/** Tappable star rating for the editor. Tapping the current rating again clears it. */
@Composable
fun RatingPicker(rating: Int?, onRatingChange: (Int?) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier) {
        for (star in 1..GameValidator.MAX_RATING) {
            IconButton(onClick = { onRatingChange(if (rating == star) null else star) }) {
                Icon(
                    imageVector = Icons.Filled.Star,
                    contentDescription = "Rate $star out of ${GameValidator.MAX_RATING}",
                    tint = starTint(filled = rating != null && star <= rating),
                    modifier = Modifier.size(32.dp),
                )
            }
        }
    }
}

@Composable
private fun starTint(filled: Boolean): Color =
    if (filled) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.outlineVariant

/** Small pill showing a game's status, coloured from the theme so it works in light and dark mode. */
@Composable
fun StatusBadge(status: GameStatus, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val (container, content) = when (status) {
        GameStatus.PLAYING -> colors.primaryContainer to colors.onPrimaryContainer
        GameStatus.COMPLETED -> colors.tertiaryContainer to colors.onTertiaryContainer
        GameStatus.BACKLOG -> colors.secondaryContainer to colors.onSecondaryContainer
        GameStatus.WISHLIST -> colors.surfaceContainerHighest to colors.onSurfaceVariant
        GameStatus.DROPPED -> colors.errorContainer to colors.onErrorContainer
    }
    Surface(color = container, contentColor = content, shape = MaterialTheme.shapes.small, modifier = modifier) {
        Text(
            text = status.label,
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
        )
    }
}

@Composable
fun EmptyState(
    icon: Painter,
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: () -> Unit = {},
) {
    Column(
        modifier = modifier.padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(56.dp), tint = MaterialTheme.colorScheme.primary)
        Text(title, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        Text(
            message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        if (actionLabel != null) {
            Button(onClick = onAction) { Text(actionLabel) }
        }
    }
}

@Composable
fun ConfirmDeleteDialog(
    title: String,
    message: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(message) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text("Delete", color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

/** Label + value pair used on the detail and stats screens. */
@Composable
fun StatItem(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier.semantics(mergeDescendants = true) {}) {
        Text(value, style = MaterialTheme.typography.titleLarge)
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Widest a form gets. Stops text fields stretching across a landscape screen. */
val MaxFormWidth = 640.dp
