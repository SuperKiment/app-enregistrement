package com.kiment.nightrecorder.ui.common

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.kiment.nightrecorder.R
import com.kiment.nightrecorder.data.db.ClipCategory

val ClipCategory.labelRes: Int
    get() = when (this) {
        ClipCategory.SNORING -> R.string.category_snoring
        ClipCategory.SPEECH -> R.string.category_speech
        ClipCategory.COUGH -> R.string.category_cough
        ClipCategory.LAUGH -> R.string.category_laugh
        ClipCategory.BREATH -> R.string.category_breath
        ClipCategory.MOVEMENT -> R.string.category_movement
        ClipCategory.OTHER -> R.string.category_other
    }

/** Couleur d'identité par catégorie — constante, jamais réattribuée par filtre. */
@Composable
fun ClipCategory.color(): Color = when (this) {
    ClipCategory.SNORING -> MaterialTheme.colorScheme.primary
    ClipCategory.SPEECH -> MaterialTheme.colorScheme.tertiary
    ClipCategory.COUGH -> MaterialTheme.colorScheme.error
    ClipCategory.LAUGH -> MaterialTheme.colorScheme.secondary
    ClipCategory.BREATH -> MaterialTheme.colorScheme.outlineVariant
    ClipCategory.MOVEMENT -> MaterialTheme.colorScheme.onSurfaceVariant
    ClipCategory.OTHER -> MaterialTheme.colorScheme.outline
}

/**
 * Badge compact : pastille couleur + libellé. [pending] affiche l'état
 * « analyse en cours » quand la catégorie n'est pas encore connue.
 */
@Composable
fun CategoryBadge(
    category: ClipCategory?,
    pending: Boolean,
    modifier: Modifier = Modifier,
) {
    val label = when {
        category != null -> stringResource(category.labelRes)
        pending -> stringResource(R.string.category_pending)
        else -> stringResource(R.string.category_unclassified)
    }
    val dotColor = category?.color() ?: MaterialTheme.colorScheme.outlineVariant
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                modifier = Modifier.size(8.dp),
                shape = CircleShape,
                color = dotColor,
            ) {}
            Text(
                "  $label",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
