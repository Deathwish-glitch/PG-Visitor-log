package com.example

import com.example.data.model.PgSettings
import com.example.data.model.VisitorEntry
import com.example.domain.DailyReportFormatter
import com.example.domain.ValidationResult
import com.example.domain.VisitorValidator
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Date

class VisitorValidatorTest {

    @Test
    fun validCompleteSubmission_passesAndNormalizes() {
        val result = VisitorValidator.validate(
            visitorName = "  Rahul Sharma  ",
            purpose = "Visiting a resident",
            residentRoom = "Arjun / B-204",
            mobileNumber = "98765 43210",
            visitorCount = 2,
            vehicleNumber = "mh12 ab 1234",
            remarks = "Bringing luggage",
            privacyAcknowledged = true
        )
        assertTrue(result is ValidationResult.Valid)
        val valid = (result as ValidationResult.Valid).value
        assertEquals("Rahul Sharma", valid.visitorName)
        assertEquals("9876543210", valid.mobileNumber)
        assertEquals("MH12 AB 1234", valid.vehicleNumber)
        assertEquals(2, valid.visitorCount)
    }

    @Test
    fun validMinimalSubmission_omitsOptionalFields() {
        val result = VisitorValidator.validate(
            visitorName = "Amit",
            purpose = "Food delivery",
            residentRoom = "101",
            mobileNumber = "",
            visitorCount = 1,
            vehicleNumber = "",
            remarks = "",
            privacyAcknowledged = true
        )
        assertTrue(result is ValidationResult.Valid)
        val valid = (result as ValidationResult.Valid).value
        assertNull(valid.mobileNumber)
        assertNull(valid.vehicleNumber)
        assertNull(valid.remarks)
    }

    @Test
    fun invalidFields_areRejectedWithClearFieldErrors() {
        val result = VisitorValidator.validate(
            visitorName = "A",
            purpose = "",
            residentRoom = "",
            mobileNumber = "12345",
            visitorCount = 25,
            vehicleNumber = "BAD",
            remarks = "x".repeat(305),
            privacyAcknowledged = false
        )
        assertTrue(result is ValidationResult.Invalid)
        val errors = (result as ValidationResult.Invalid).fieldErrors
        assertTrue(errors.containsKey(VisitorValidator.FIELD_NAME))
        assertTrue(errors.containsKey(VisitorValidator.FIELD_PURPOSE))
        assertTrue(errors.containsKey(VisitorValidator.FIELD_RESIDENT))
        assertTrue(errors.containsKey(VisitorValidator.FIELD_MOBILE))
        assertTrue(errors.containsKey(VisitorValidator.FIELD_COUNT))
        assertTrue(errors.containsKey(VisitorValidator.FIELD_VEHICLE))
        assertTrue(errors.containsKey(VisitorValidator.FIELD_REMARKS))
        assertTrue(errors.containsKey(VisitorValidator.FIELD_PRIVACY))
    }

    @Test
    fun otherPurpose_requiresRemarksExplanation() {
        val missing = VisitorValidator.validate(
            visitorName = "Karan Verma",
            purpose = "Other",
            residentRoom = "Office",
            mobileNumber = "+919876543210",
            visitorCount = 1,
            vehicleNumber = "",
            remarks = "",
            privacyAcknowledged = true
        )
        assertTrue(missing is ValidationResult.Invalid)
        assertTrue((missing as ValidationResult.Invalid).fieldErrors.containsKey(VisitorValidator.FIELD_REMARKS))

        val valid = VisitorValidator.validate(
            visitorName = "Karan Verma",
            purpose = "Other",
            residentRoom = "Office",
            mobileNumber = "+91 9876543210",
            visitorCount = 1,
            vehicleNumber = "",
            remarks = "Wi-Fi router inspection",
            privacyAcknowledged = true
        )
        assertTrue(valid is ValidationResult.Valid)
        assertEquals("+919876543210", (valid as ValidationResult.Valid).value.mobileNumber)
    }

    @Test
    fun formulaInjectionAndHoneypot_areHandledSafely() {
        assertEquals("'=CMD()", VisitorValidator.sanitizeText("=CMD()"))
        assertEquals("'+1+1", VisitorValidator.sanitizeText("+1+1"))
        assertEquals("'@SUM(A1)", VisitorValidator.sanitizeText("@SUM(A1)"))

        val botAttempt = VisitorValidator.validate(
            visitorName = "Bot User",
            purpose = "Friend",
            residentRoom = "102",
            mobileNumber = "",
            visitorCount = 1,
            vehicleNumber = "",
            remarks = "",
            privacyAcknowledged = true,
            honeypot = "spam-value"
        )
        assertTrue(botAttempt is ValidationResult.Invalid)
    }

    @Test
    fun dailyReportFormatter_excludesMobileAndRemarks() {
        val settings = PgSettings(
            pgName = "Shri Ganesh Boys PG",
            timeZone = "Asia/Kolkata"
        )
        val entry = VisitorEntry(
            entryId = "PGV-1234ABCD",
            visitorName = "Rahul",
            purpose = "Visiting a resident",
            residentRoom = "B-204",
            mobileNumber = "+919876543210",
            visitorCount = 2,
            vehicleNumber = "MH12AB1234",
            remarks = "Private remark here",
            submittedAt = Timestamp(Date())
        )
        val report = DailyReportFormatter.buildTodayReport(settings, listOf(entry))
        assertEquals(1, report.totalRegistrations)
        assertEquals(2, report.totalVisitors)
        assertTrue(report.body.contains("Rahul"))
        assertTrue(report.body.contains("MH12AB1234"))
        assertFalse(report.body.contains("9876543210"))
        assertFalse(report.body.contains("Private remark here"))

        val emptyReport = DailyReportFormatter.buildTodayReport(settings, emptyList())
        assertTrue(emptyReport.body.contains("No visitor registrations were recorded today."))
    }

    @Test
    fun checkOutStatus_and_svgQrGeneration_areVerified() {
        val settings = PgSettings(
            pgName = "Shri Ganesh Boys PG",
            timeZone = "Asia/Kolkata"
        )
        val checkedOut = VisitorEntry(
            entryId = "PGV-9999AAAA",
            visitorName = "Neha Kapoor",
            purpose = "Friend",
            residentRoom = "C-102",
            visitorCount = 1,
            visitStatus = VisitorEntry.STATUS_CHECKED_OUT,
            submittedAt = Timestamp(Date()),
            checkedOutAt = Timestamp(Date())
        )
        val report = DailyReportFormatter.buildTodayReport(settings, listOf(checkedOut))
        assertTrue(report.body.contains("Neha Kapoor"))
        assertTrue(report.body.contains("Checked out: 1 / 1"))
        assertTrue(report.body.contains("-> Out "))

        val svg = com.example.util.QrCodeGenerator.generateQrSvg(
            "https://gen-lang-client-0828007517.web.app/register"
        )
        assertTrue(svg.startsWith("<svg"))
        assertTrue(svg.contains("fill=\"#FFFFFF\""))
        assertTrue(svg.contains("fill=\"#000000\""))
    }
}
