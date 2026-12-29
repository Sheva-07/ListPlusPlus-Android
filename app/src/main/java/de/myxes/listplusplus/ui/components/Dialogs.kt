package de.myxes.listplusplus.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import de.myxes.listplusplus.R
import de.myxes.listplusplus.ui.theme.ListColors
import kotlinx.coroutines.launch

/** The question before something is deleted: cancel on the left, the destructive action in red on the right. */
@Composable
fun ConfirmDeletion(
    question: String,
    detail: String? = null,
    confirm: String = stringResource(R.string.delete),
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    ListSheet(onDismiss) { close ->
        Column(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, bottom = 8.dp)) {
            Text(question, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
            if (detail != null) {
                Text(detail, Modifier.padding(top = 4.dp), style = MaterialTheme.typography.labelMedium)
            }
            Row(Modifier.padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                DialogButton(stringResource(R.string.cancel), { close {} }, Modifier.weight(1f))
                DialogButton(confirm, { close(onConfirm) }, Modifier.weight(1f), danger = true)
            }
        }
    }
}

/** A bottom sheet that is always fully open. [content] gets a function that slides it away first. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ListSheet(onDismiss: () -> Unit, content: @Composable (close: (then: () -> Unit) -> Unit) -> Unit) {
    val state = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded)
    )
    val scope = rememberCoroutineScope()
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = state, containerColor = ListColors.Surface) {
        content { then ->
            scope.launch { state.hide() }.invokeOnCompletion {
                onDismiss()
                then()
            }
        }
    }
}

data class SheetOption(
    val label: String,
    @param:DrawableRes val icon: Int,
    val danger: Boolean = false,
    val onClick: () -> Unit
)

@Composable
fun OptionsSheet(title: String, subtitle: String?, options: List<SheetOption>, onDismiss: () -> Unit) {
    ListSheet(onDismiss) { close ->
        Column(Modifier.verticalScroll(rememberScrollState())) {
            Text(
                title,
                Modifier.padding(horizontal = 24.dp).semantics { heading() },
                style = MaterialTheme.typography.titleMedium
            )
            if (subtitle != null) {
                Text(subtitle, Modifier.padding(horizontal = 24.dp, vertical = 4.dp), style = MaterialTheme.typography.labelMedium)
            }
            for (option in options) OptionRow(option) { close(option.onClick) }
        }
    }
}

@Composable
fun OptionRow(option: SheetOption, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).heightIn(min = 56.dp).padding(horizontal = 24.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        Icon(painterResource(option.icon), null, tint = if (option.danger) ListColors.Danger else ListColors.Ink)
        Text(option.label, style = MaterialTheme.typography.bodyLarge)
    }
}
