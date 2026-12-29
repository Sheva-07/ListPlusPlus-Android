package de.myxes.listplusplus.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import de.myxes.listplusplus.ui.theme.ListColors

/** The one rounding of all buttons, like the search field and the columns. */
val ButtonShape = RoundedCornerShape(13.dp)

@Composable
fun ListIconButton(
    @DrawableRes icon: Int,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = ListColors.Ink,
    iconSize: Dp = 24.dp
) {
    IconButton(onClick = onClick, modifier = modifier) {
        Icon(painterResource(icon), contentDescription = description, Modifier.size(iconSize), tint = tint)
    }
}

/** A white pill with the gradient outline. */
@Composable
fun OutlinedPill(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    @DrawableRes icon: Int? = null,
    textColor: Color = ListColors.Ink,
    bold: Boolean = true,
    arrangement: Arrangement.Horizontal = Arrangement.Center,
    elevated: Boolean = true
) {
    val shape = ButtonShape
    Row(
        modifier
            .shadow(if (elevated) 3.dp else 0.dp, shape)
            .clip(shape)
            .background(ListColors.Surface)
            .border(1.5.dp, ListColors.Frame, shape)
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 48.dp)
            .padding(horizontal = 16.dp),
        horizontalArrangement = arrangement,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(painterResource(icon), null, Modifier.size(20.dp), tint = ListColors.Blue)
            Spacer(Modifier.width(10.dp))
        }
        Text(
            text,
            color = textColor,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
            maxLines = 1
        )
    }
}

/**
 * The only text button of the app. [primary] is filled blue, [danger] filled red,
 * everything else is outlined.
 */
@Composable
fun DialogButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    primary: Boolean = false,
    danger: Boolean = false,
    enabled: Boolean = true
) {
    val size = modifier.heightIn(min = 48.dp)
    if (primary || danger) {
        Button(
            onClick = onClick,
            modifier = size,
            enabled = enabled,
            shape = ButtonShape,
            colors = ButtonDefaults.buttonColors(containerColor = if (danger) ListColors.Danger else ListColors.Blue)
        ) { Text(text) }
    } else {
        OutlinedButton(
            onClick = onClick,
            modifier = size,
            enabled = enabled,
            shape = ButtonShape,
            border = BorderStroke(1.dp, ListColors.RowOutline)
        ) { Text(text, color = ListColors.Ink) }
    }
}
