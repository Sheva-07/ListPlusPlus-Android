package de.myxes.listplusplus.domain.logic

private val phoneLabel = Regex("""(?i)\b(?:tel(?:efon(?:nummer)?)?|mobil|handy)\b\.?\s*:?\s*""")
private val date = Regex("""^\d{2}[-./]\d{2}[-./]\d{4}$""")
private val number = Regex("""[+(*#\d][\d ()/.,;*#-]*""")

internal fun String.phoneNumbers(): List<String> = lineSequence().mapNotNull { line ->
    val label = phoneLabel.find(line)
    val raw = line.substring(label?.range?.last?.plus(1) ?: 0).trim()
    val value = number.matchAt(raw, 0)?.value?.trimEnd(' ', '.', '-') ?: return@mapNotNull null
    if (value.none(Char::isDigit) || date.matches(value)) return@mapNotNull null
    // Unlabelled numbers must occupy a whole line. Never treat appointment dates as phone numbers.
    if (label == null && (value != raw || value.count(Char::isDigit) < 6 ||
            !(value.startsWith("0") || value.startsWith("+") || value.startsWith("(")))) return@mapNotNull null
    value
}.distinct().toList()
