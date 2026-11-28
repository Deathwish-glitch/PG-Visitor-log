package com.example.domain

import com.example.data.model.PgSettings
import com.example.data.model.VisitorEntry

data class DailySummaryReport(
    val subject: String,
    val body: String,
    val totalRegistrations: Int,
    val totalVisitors: Int
)

object DailyReportFormatter {
    fun buildTodayReport(
        settings: PgSettings,
        allEntries: List<VisitorEntry>
    ): DailySummaryReport {
        val tzId = settings.timeZone.ifBlank { IstTimeFormatter.DEFAULT_TIMEZONE_ID }
        val dateLabel = IstTimeFormatter.formatDateHeaderIst(tzId = tzId)
        val todayEntries = allEntries
            .filter { IstTimeFormatter.isTodayIst(it.submittedAt, tzId) }
            .sortedBy { it.submittedAt?.toDate()?.time ?: 0L }

        val totalRegistrations = todayEntries.size
        val totalVisitors = todayEntries.sumOf { it.visitorCount.toInt() }
        val checkedOutCount = todayEntries.count { it.visitStatus == VisitorEntry.STATUS_CHECKED_OUT }
        val pgName = settings.pgName.ifBlank { "PG Visitor Register" }

        val subject = "PG Visitor Register — Daily Report — $dateLabel"

        val body = buildString {
            appendLine("$pgName — Daily Visitor Summary")
            appendLine("Date: $dateLabel ($tzId)")
            appendLine()
            appendLine("Total registrations: $totalRegistrations")
            appendLine("Total individuals recorded: $totalVisitors")
            appendLine("Checked out: $checkedOutCount / $totalRegistrations")
            appendLine()
            if (todayEntries.isEmpty()) {
                appendLine("No visitor registrations were recorded today.")
            } else {
                appendLine("Visitor Check-In / Check-Out Log:")
                appendLine("----------------------------------------")
                todayEntries.forEachIndexed { idx, entry ->
                    val inStr = IstTimeFormatter.formatTimeOnlyIst(entry.submittedAt, tzId)
                    val outStr = if (entry.visitStatus == VisitorEntry.STATUS_CHECKED_OUT && entry.checkedOutAt != null) {
                        " -> Out ${IstTimeFormatter.formatTimeOnlyIst(entry.checkedOutAt, tzId)}"
                    } else {
                        " (Checked In)"
                    }
                    val vehiclePart = if (!entry.vehicleNumber.isNullOrBlank()) {
                        " | Vehicle: ${entry.vehicleNumber}"
                    } else {
                        ""
                    }
                    // Mobile numbers and additional remarks excluded by default per privacy spec
                    appendLine(
                        "${idx + 1}. [In $inStr$outStr] ${entry.visitorName} — ${entry.purpose} " +
                            "(Visiting: ${entry.residentRoom}, Visitors: ${entry.visitorCount}$vehiclePart)"
                    )
                }
            }
        }.trim()

        return DailySummaryReport(
            subject = subject,
            body = body,
            totalRegistrations = totalRegistrations,
            totalVisitors = totalVisitors
        )
    }
}
