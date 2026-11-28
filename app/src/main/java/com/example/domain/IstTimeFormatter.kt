package com.example.domain

import com.google.firebase.Timestamp
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

object IstTimeFormatter {
    const val DEFAULT_TIMEZONE_ID = "Asia/Kolkata"

    private fun timeZone(tzId: String = DEFAULT_TIMEZONE_ID): TimeZone =
        TimeZone.getTimeZone(tzId.ifBlank { DEFAULT_TIMEZONE_ID })

    fun formatFullIst(timestamp: Timestamp?, tzId: String = DEFAULT_TIMEZONE_ID): String {
        val date = timestamp?.toDate() ?: return "Pending sync"
        val sdf = SimpleDateFormat("dd-MMM-yyyy hh:mm:ss a", Locale.ENGLISH)
        sdf.timeZone = timeZone(tzId)
        return sdf.format(date)
    }

    fun formatEpochIst(epochMillis: Long, tzId: String = DEFAULT_TIMEZONE_ID): String {
        val sdf = SimpleDateFormat("dd-MMM-yyyy hh:mm:ss a", Locale.ENGLISH)
        sdf.timeZone = timeZone(tzId)
        return sdf.format(Date(epochMillis))
    }

    fun formatInputDateTimeIst(
        epochMillis: Long = System.currentTimeMillis(),
        tzId: String = DEFAULT_TIMEZONE_ID
    ): String {
        val sdf = SimpleDateFormat("dd-MMM-yyyy, hh:mm a", Locale.ENGLISH)
        sdf.timeZone = timeZone(tzId)
        return sdf.format(Date(epochMillis))
    }

    fun formatTimeOnlyIst(timestamp: Timestamp?, tzId: String = DEFAULT_TIMEZONE_ID): String {
        val date = timestamp?.toDate() ?: return "Just now"
        val sdf = SimpleDateFormat("hh:mm a", Locale.ENGLISH)
        sdf.timeZone = timeZone(tzId)
        return sdf.format(date)
    }

    fun formatDateHeaderIst(date: Date = Date(), tzId: String = DEFAULT_TIMEZONE_ID): String {
        val sdf = SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH)
        sdf.timeZone = timeZone(tzId)
        return sdf.format(date)
    }

    fun isTodayIst(timestamp: Timestamp?, tzId: String = DEFAULT_TIMEZONE_ID): Boolean {
        val date = timestamp?.toDate() ?: return false
        val tz = timeZone(tzId)
        val nowCal = Calendar.getInstance(tz)
        val targetCal = Calendar.getInstance(tz).apply { time = date }
        return nowCal.get(Calendar.YEAR) == targetCal.get(Calendar.YEAR) &&
            nowCal.get(Calendar.DAY_OF_YEAR) == targetCal.get(Calendar.DAY_OF_YEAR)
    }

    fun isThisMonthIst(timestamp: Timestamp?, tzId: String = DEFAULT_TIMEZONE_ID): Boolean {
        val date = timestamp?.toDate() ?: return false
        val tz = timeZone(tzId)
        val nowCal = Calendar.getInstance(tz)
        val targetCal = Calendar.getInstance(tz).apply { time = date }
        return nowCal.get(Calendar.YEAR) == targetCal.get(Calendar.YEAR) &&
            nowCal.get(Calendar.MONTH) == targetCal.get(Calendar.MONTH)
    }
}
