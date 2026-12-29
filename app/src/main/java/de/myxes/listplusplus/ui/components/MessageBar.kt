package de.myxes.listplusplus.ui.components

import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.myxes.listplusplus.ui.theme.ListColors

/** A short message at the bottom with one action. It disappears by itself after a few seconds. */
@Composable
fun MessageBar(messages: SnackbarHostState, modifier: Modifier = Modifier) {
    SnackbarHost(messages, modifier) { data ->
        Snackbar(
            modifier = Modifier.heightIn(min = 52.dp),
            action = data.visuals.actionLabel?.let { label ->
                {
                    TextButton(onClick = data::performAction, shape = ButtonShape) {
                        Text(label, color = ListColors.BrandContainer, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }
            },
            shape = ButtonShape,
            containerColor = ListColors.Ink,
            contentColor = ListColors.OnBlue
        ) {
            Text(data.visuals.message, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
