package de.myxes.listplusplus.ui.components

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.core.net.toUri
import de.myxes.listplusplus.domain.logic.phoneNumbers
import de.myxes.listplusplus.domain.model.Appointment

/** The positions of the dates that create an appointment, over the whole comment. */
fun appointmentRanges(text: String): List<IntRange> = buildList {
    var start = 0
    for (line in text.split('\n')) {
        for ((range, _) in Appointment.inCommentLine(line)) add(start + range.first..start + range.last)
        start += line.length + 1
    }
}

/** Marks lines that create an appointment and makes phone numbers dialable. */
fun styledComment(text: String, context: Context): AnnotatedString = buildAnnotatedString {
    append(text)
    for (range in appointmentRanges(text)) addStyle(SpanStyle(fontWeight = FontWeight.Bold), range.first, range.last + 1)
    var start = 0
    for (line in text.split('\n')) {
        for (number in line.phoneNumbers()) {
            val at = line.indexOf(number)
            if (at < 0) continue
            val link = LinkAnnotation.Clickable("phone") {
                val dial = Intent(Intent.ACTION_DIAL, ("tel:" + number.filter { it.isDigit() || it == '+' }).toUri())
                try {
                    context.startActivity(dial)
                } catch (_: ActivityNotFoundException) {
                    // A device without a dialer, the number simply stays text.
                }
            }
            addLink(link, start + at, start + at + number.length)
            addStyle(SpanStyle(textDecoration = TextDecoration.Underline), start + at, start + at + number.length)
        }
        start += line.length + 1
    }
}
