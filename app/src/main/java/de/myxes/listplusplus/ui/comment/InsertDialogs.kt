package de.myxes.listplusplus.ui.comment

import android.content.res.Configuration
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DatePicker
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import de.myxes.listplusplus.R
import de.myxes.listplusplus.domain.logic.numericTime
import de.myxes.listplusplus.domain.model.Appointment
import de.myxes.listplusplus.domain.model.Repeat
import de.myxes.listplusplus.ui.components.DialogButton
import de.myxes.listplusplus.ui.components.ListSheet
import de.myxes.listplusplus.ui.theme.ListColors
import de.myxes.listplusplus.ui.theme.LocalClock
import java.io.Serializable
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.Locale

/** Where in the draft the appointment goes, and the text written there. Kept when the screen is rotated. */
data class AppointmentRequest(val cursor: Int, val excerpt: String) : Serializable

@Composable
fun PhoneSheet(onInsert: (String) -> Unit, onDismiss: () -> Unit) {
    var number by rememberSaveable { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    ListSheet(onDismiss) { close ->
        val valid = number.any(Char::isDigit)
        fun insert() {
            val value = number.trim()
            close { onInsert(value) }
        }
        Column(Modifier.imePadding().padding(start = 20.dp, end = 20.dp, bottom = 8.dp)) {
            Text(
                stringResource(R.string.insert_phone),
                Modifier.padding(vertical = 8.dp).semantics { heading() },
                style = MaterialTheme.typography.titleMedium
            )
            OutlinedTextField(
                value = number,
                onValueChange = { number = it },
                modifier = Modifier.fillMaxWidth().focusRequester(focus).testTag("phoneField"),
                label = { Text(stringResource(R.string.number)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { if (valid) insert() })
            )
            Row(
                Modifier.fillMaxWidth().padding(top = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)
            ) {
                DialogButton(stringResource(R.string.cancel), { close {} })
                DialogButton(stringResource(R.string.insert), ::insert, primary = true, enabled = valid)
            }
        }
        LaunchedEffect(Unit) { focus.requestFocus() }
    }
}

/** Date from a calendar that starts on Monday, time from two number fields. */
@Composable
fun AppointmentDialog(initial: Appointment?, onInsert: (Appointment, Repeat) -> Unit, onDismiss: () -> Unit) {
    val german = Configuration(LocalConfiguration.current).apply { setLocale(Locale.GERMANY) }
    var hours by rememberSaveable { mutableStateOf(initial?.time?.hour?.twoDigits().orEmpty()) }
    var minutes by rememberSaveable { mutableStateOf(initial?.time?.minute?.twoDigits().orEmpty()) }
    var yearly by rememberSaveable { mutableStateOf(false) }
    val minuteFocus = remember { FocusRequester() }
    val time = numericTime(hours, minutes)

    CompositionLocalProvider(LocalConfiguration provides german) {
        val start = initial?.date ?: LocalDate.now(LocalClock.current)
        val date = rememberDatePickerState(start.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())

        fun insert() {
            val millis = date.selectedDateMillis ?: return
            val day = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
            val selected = time ?: return
            onDismiss()
            onInsert(Appointment(day, selected), if (yearly) Repeat.YEARLY else Repeat.NONE)
        }

        Dialog(onDismiss, DialogProperties(usePlatformDefaultWidth = false)) {
            Surface(
                Modifier.padding(12.dp).imePadding(),
                shape = MaterialTheme.shapes.extraLarge,
                color = ListColors.Surface
            ) {
                Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 8.dp)) {
                    DatePicker(date, showModeToggle = false)
                    Text(
                        stringResource(R.string.time),
                        Modifier.padding(horizontal = 24.dp),
                        style = MaterialTheme.typography.labelMedium
                    )
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        TimeField(
                            hours, stringResource(R.string.hours), 23, ImeAction.Next,
                            Modifier.weight(1f).testTag("hours"), onDone = { minuteFocus.requestFocus() }
                        ) { value ->
                            hours = value
                            if (value.length == 2 && value.toInt() <= 23) minuteFocus.requestFocus()
                        }
                        TimeField(
                            minutes, stringResource(R.string.minutes), 59, ImeAction.Done,
                            Modifier.weight(1f).focusRequester(minuteFocus).testTag("minutes"), onDone = ::insert
                        ) { minutes = it }
                    }
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 24.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(stringResource(R.string.repeat_yearly), Modifier.weight(1f))
                        Switch(yearly, { yearly = it })
                    }
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)
                    ) {
                        DialogButton(stringResource(R.string.cancel), onDismiss)
                        DialogButton(stringResource(R.string.insert), ::insert, primary = true, enabled = time != null)
                    }
                }
            }
        }
    }
}

private fun Int.twoDigits() = toString().padStart(2, '0')

@Composable
private fun TimeField(
    value: String,
    label: String,
    maximum: Int,
    action: ImeAction,
    modifier: Modifier,
    onDone: () -> Unit,
    onChange: (String) -> Unit
) {
    OutlinedTextField(
        value = value,
        onValueChange = { text -> if (text.length <= 2 && text.all(Char::isDigit)) onChange(text) },
        modifier = modifier,
        label = { Text(label) },
        textStyle = MaterialTheme.typography.headlineMedium.copy(textAlign = TextAlign.Center),
        singleLine = true,
        isError = (value.toIntOrNull() ?: 0) > maximum,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = action),
        keyboardActions = KeyboardActions(onNext = { onDone() }, onDone = { onDone() })
    )
}
