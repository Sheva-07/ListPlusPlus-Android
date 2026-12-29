package de.myxes.listplusplus.ui.agenda

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.myxes.listplusplus.R
import de.myxes.listplusplus.domain.logic.AppointmentRow
import de.myxes.listplusplus.domain.logic.Period
import de.myxes.listplusplus.ui.components.ButtonShape
import de.myxes.listplusplus.ui.components.ListIconButton
import de.myxes.listplusplus.ui.preview.PreviewAgendaViewModel
import de.myxes.listplusplus.ui.preview.ScreenPreview
import de.myxes.listplusplus.ui.theme.ListColors
import de.myxes.listplusplus.ui.theme.LocalClock
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale

@Composable
fun AgendaScreen(
    onBack: () -> Unit,
    onOpenItem: (String) -> Unit,
    model: AgendaViewModelApi = koinViewModel()
) {
    val state by model.uiState.collectAsStateWithLifecycle()
    val today = LocalDate.now(LocalClock.current)
    Column(Modifier.fillMaxSize()) {
        // The header sits where it does on the other screens, only the content is inset further.
        Row(Modifier.heightIn(min = 64.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            ListIconButton(R.drawable.ic_back, stringResource(R.string.back), onBack)
            Text(
                stringResource(R.string.appointments),
                Modifier.padding(start = 8.dp).semantics { heading() },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 4.dp)) {
            Period.entries.forEachIndexed { index, period ->
                SegmentedButton(
                    selected = state.period == period,
                    onClick = { model.show(period) },
                    shape = SegmentedButtonDefaults.itemShape(index, Period.entries.size, ButtonShape),
                    icon = {}
                ) {
                    Text(
                        stringResource(
                            when (period) {
                                Period.UPCOMING -> R.string.period_upcoming
                                Period.PAST -> R.string.period_past
                                Period.ALL -> R.string.period_all
                            }
                        )
                    )
                }
            }
        }
        if (state.rows.isEmpty()) {
            Empty(state.period)
        } else {
            LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                // "Heute", "Morgen", "Diese Woche", then one group per month.
                var last: String? = null
                for ((index, row) in state.rows.withIndex()) {
                    val day = row.slot.date
                    val key = heading(day, today)
                    if (key != last) item("heading$index") { Heading(day, today) }
                    last = key
                    item("row$index") { Card(row) { onOpenItem(row.itemId) } }
                }
            }
        }
    }
}

/** Identifies the group a day belongs to. */
private fun heading(day: LocalDate, today: LocalDate): String {
    val weekEnd = today.with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY))
    return when {
        day == today -> "today"
        day == today.plusDays(1) -> "tomorrow"
        day == today.minusDays(1) -> "yesterday"
        day.isAfter(today) && !day.isAfter(weekEnd) -> "week"
        else -> day.year.toString() + "-" + day.monthValue
    }
}

private val month = DateTimeFormatter.ofPattern("LLLL", Locale.GERMANY)
private val monthYear = DateTimeFormatter.ofPattern("LLLL yyyy", Locale.GERMANY)
private val weekday = DateTimeFormatter.ofPattern("EE", Locale.GERMANY)
private val clock = DateTimeFormatter.ofPattern("HH:mm")

@Composable
private fun Heading(day: LocalDate, today: LocalDate) {
    val label = when (heading(day, today)) {
        "today" -> stringResource(R.string.today_heading)
        "tomorrow" -> stringResource(R.string.tomorrow_heading)
        "yesterday" -> stringResource(R.string.yesterday)
        "week" -> stringResource(R.string.this_week)
        else -> day.format(if (day.year == today.year) month else monthYear)
    }
    Text(
        label,
        Modifier.padding(start = 4.dp, top = 6.dp).semantics { heading() },
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.Bold
    )
}

@Composable
private fun Empty(period: Period) {
    Column(
        Modifier.fillMaxWidth().padding(top = 32.dp, start = 16.dp, end = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        Icon(painterResource(R.drawable.ic_list_calendar), null, tint = ListColors.Ink)
        val message = stringResource(
            when (period) {
                Period.UPCOMING -> R.string.no_upcoming
                Period.PAST -> R.string.no_past
                Period.ALL -> R.string.no_appointments
            }
        )
        val help = if (period == Period.PAST) "" else "\n\n" + stringResource(R.string.appointment_help)
        Text(message + help, textAlign = TextAlign.Center)
    }
}

/** The day in a tile on the left, next to it only the entry's name, the date and the time. */
@Composable
private fun Card(row: AppointmentRow, onClick: () -> Unit) {
    val day = row.slot.date
    Row(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(ListColors.Note)
            .clickable(onClick = onClick)
            .padding(start = 12.dp, end = 16.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            Modifier.widthIn(min = 52.dp).heightIn(min = 52.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(ListColors.BrandContainer),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(day.dayOfMonth.toString(), style = MaterialTheme.typography.titleMedium)
            Text(day.format(weekday), style = MaterialTheme.typography.labelMedium)
        }
        Column(Modifier.padding(start = 14.dp)) {
            Text(row.itemName, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            val yearly = if (row.repeats) stringResource(R.string.yearly) else null
            val time = row.slot.time?.let { stringResource(R.string.clock_time, it.format(clock)) }
            val done = if (row.entry.done) stringResource(R.string.completed) else null
            val detail = listOfNotNull(yearly, time, done).joinToString(" · ")
            if (detail.isNotEmpty()) Text(detail, style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Preview
@Composable
internal fun AgendaPreview() = ScreenPreview {
    AgendaScreen(onBack = {}, onOpenItem = {})
}

@Preview
@Composable
internal fun PastAgendaPreview() = ScreenPreview(
    module { viewModel<AgendaViewModelApi> { PreviewAgendaViewModel(get(), Period.PAST) } }
) {
    AgendaScreen(onBack = {}, onOpenItem = {})
}
