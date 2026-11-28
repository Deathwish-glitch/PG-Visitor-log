package com.example.util

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.data.model.ResidentMovement
import com.example.data.model.VisitorEntry
import com.example.domain.IstTimeFormatter
import java.io.File

object CsvExporter {

    private fun csvCell(value: String?): String {
        val raw = value ?: ""
        val escaped = raw.replace("\"", "\"\"")
        return "\"$escaped\""
    }

    fun exportVisitorsCsv(
        context: Context,
        pgName: String,
        entries: List<VisitorEntry>,
        timeZone: String = IstTimeFormatter.DEFAULT_TIMEZONE_ID
    ): Result<Uri> {
        return try {
            val exportDir = File(context.cacheDir, "exports")
            if (!exportDir.exists()) exportDir.mkdirs()
            val file = File(exportDir, "pg_visitor_log.csv")

            val csv = buildString {
                appendLine(
                    "Entry ID,Submitted At (IST),Visit Status,Checked Out At (IST),Visitor Name,Purpose of Visit," +
                        "Resident / Room,Mobile Number,Number of Visitors,Vehicle Number," +
                        "Additional Remarks,Submission Channel,Privacy Acknowledgement,Request ID"
                )
                for (entry in entries) {
                    val timeIst = IstTimeFormatter.formatFullIst(entry.submittedAt, timeZone)
                    val outTimeIst = if (entry.checkedOutAt != null) {
                        IstTimeFormatter.formatFullIst(entry.checkedOutAt, timeZone)
                    } else {
                        ""
                    }
                    val row = listOf(
                        csvCell(entry.entryId),
                        csvCell(timeIst),
                        csvCell(entry.visitStatus),
                        csvCell(outTimeIst),
                        csvCell(entry.visitorName),
                        csvCell(entry.purpose),
                        csvCell(entry.residentRoom),
                        csvCell(entry.mobileNumber ?: ""),
                        entry.visitorCount.toString(),
                        csvCell(entry.vehicleNumber ?: ""),
                        csvCell(entry.remarks ?: ""),
                        csvCell(entry.submissionChannel),
                        csvCell(if (entry.privacyAcknowledged) "Yes" else "No"),
                        csvCell(entry.requestId)
                    ).joinToString(",")
                    appendLine(row)
                }
            }

            file.writeText(csv, Charsets.UTF_8)
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            Result.success(uri)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun exportResidentMovementsCsv(
        context: Context,
        movements: List<ResidentMovement>,
        timeZone: String = IstTimeFormatter.DEFAULT_TIMEZONE_ID
    ): Result<Uri> {
        return try {
            val exportDir = File(context.cacheDir, "exports")
            if (!exportDir.exists()) exportDir.mkdirs()
            val file = File(exportDir, "pg_resident_movements_log.csv")

            val csv = buildString {
                appendLine(
                    "Entry ID,Student / Resident Name,Room Number,Personal ID,Mobile Number," +
                        "Purpose for Leaving,Time Out (IST),Expected Return Time,Time In (IST)," +
                        "Status,Recorded At (IST),Returned At (IST),Channel,Request ID"
                )
                for (m in movements) {
                    val recordedIst = IstTimeFormatter.formatFullIst(m.submittedAt, timeZone)
                    val returnedIst = if (m.returnedAt != null) {
                        IstTimeFormatter.formatFullIst(m.returnedAt, timeZone)
                    } else {
                        ""
                    }
                    val row = listOf(
                        csvCell(m.entryId),
                        csvCell(m.studentName),
                        csvCell(m.roomNumber),
                        csvCell(m.residentId),
                        csvCell(m.mobileNumber),
                        csvCell(m.purpose),
                        csvCell(m.timeOutIst),
                        csvCell(m.expectedReturnTime),
                        csvCell(m.timeInIst),
                        csvCell(m.movementStatus),
                        csvCell(recordedIst),
                        csvCell(returnedIst),
                        csvCell(m.submissionChannel),
                        csvCell(m.requestId)
                    ).joinToString(",")
                    appendLine(row)
                }
            }

            file.writeText(csv, Charsets.UTF_8)
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            Result.success(uri)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
