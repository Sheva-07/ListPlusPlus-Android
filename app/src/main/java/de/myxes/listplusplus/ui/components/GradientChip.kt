package de.myxes.listplusplus.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import de.myxes.listplusplus.R
import de.myxes.listplusplus.ui.theme.ListColors

/** A tag as a chip with the gradient outline. [active] marks the tag that is currently filtered. */
@Composable
fun GradientChip(
    text: String,
    modifier: Modifier = Modifier,
    active: Boolean = false,
    description: String? = null,
    removeDescription: String? = null,
    onRemove: (() -> Unit)? = null,
    corner: Dp = 13.dp,
    onClick: () -> Unit = {}
) {
    val shape = RoundedCornerShape(corner)
    val content = if (active) ListColors.OnBlue else ListColors.Ink
    Row(
        modifier
            .minimumInteractiveComponentSize()
            .clip(shape)
            .background(if (active) ListColors.Blue else ListColors.TagSurface)
            .border(1.5.dp, ListColors.Frame, shape)
            .clickable(onClick = onClick)
            .semantics { if (description != null) contentDescription = description }
            .heightIn(min = 36.dp)
            .padding(start = 12.dp, end = if (onRemove == null) 12.dp else 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text, color = content, style = MaterialTheme.typography.bodyLarge)
        if (onRemove != null) {
            Icon(
                painterResource(R.drawable.ic_close),
                removeDescription,
                Modifier.clip(shape).clickable(onClick = onRemove).padding(6.dp).size(16.dp),
                tint = content
            )
        }
    }
}

/** An active filter. A tap removes it, a long press opens the options of its tag. */
@Composable
fun FilterTagChip(text: String, description: String, onRemove: () -> Unit, onOptions: () -> Unit) {
    Row(
        Modifier
            .clip(ButtonShape)
            .background(ListColors.Blue)
            .combinedClickable(onClickLabel = description, onLongClick = onOptions, onClick = onRemove)
            .heightIn(min = 36.dp)
            .padding(start = 12.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text, color = ListColors.OnBlue, style = MaterialTheme.typography.bodyLarge)
        Icon(painterResource(R.drawable.ic_close), description, Modifier.padding(start = 6.dp).size(16.dp), ListColors.OnBlue)
    }
}
