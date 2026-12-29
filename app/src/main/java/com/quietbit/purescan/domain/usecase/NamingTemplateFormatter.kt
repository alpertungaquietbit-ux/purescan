package com.quietbit.purescan.domain.usecase

import com.quietbit.purescan.domain.model.UserSettings
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import javax.inject.Inject

class NamingTemplateFormatter @Inject constructor() {

    fun formatTitle(
        template: String,
        sequenceNumber: Int,
        timestampMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): String {
        val rawTemplate = template.trim().ifBlank { UserSettings.DEFAULT_NAMING_TEMPLATE }
        val date = Date(timestampMillis)

        fun fmt(pattern: String): String =
            SimpleDateFormat(pattern, Locale.US).apply { this.timeZone = timeZone }.format(date)

        val yyyy = fmt("yyyy")
        val mm = fmt("MM")
        val dd = fmt("dd")
        val hh = fmt("HH")
        val min = fmt("mm")
        val seq = sequenceNumber.coerceAtLeast(1)

        val replaced = rawTemplate
            .replace("{YYYY-MM-DD}", "$yyyy-$mm-$dd")
            .replace("{YYYY}", yyyy)
            .replace("{MM}", mm)
            .replace("{DD}", dd)
            .replace("{HHmm}", "$hh$min")
            .replace("{HH}", hh)
            .replace("{mm}", min)
            .replace("{NNN}", String.format(Locale.US, "%03d", seq))
            .replace("{N}", seq.toString())

        val withoutPdfExt = if (replaced.endsWith(".pdf", ignoreCase = true)) {
            replaced.dropLast(4)
        } else {
            replaced
        }

        val sanitized = sanitizeFileName(withoutPdfExt)
        return sanitized.ifBlank { "Scan_${yyyy}-${mm}-${dd}_$seq" }
    }

    fun formatFileName(
        template: String,
        sequenceNumber: Int,
        timestampMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): String = "${formatTitle(template, sequenceNumber, timestampMillis, timeZone)}.pdf"

    fun sanitizeFileName(input: String): String {
        return input
            .replace(ILLEGAL_CHARS_REGEX, "_")
            .trim()
            .trimEnd('.')
    }

    companion object {
        private val ILLEGAL_CHARS_REGEX = Regex("""[\\/:*?"<>|\r\n\t]""")
    }
}
