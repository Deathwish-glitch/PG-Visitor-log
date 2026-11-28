package com.example

import com.example.domain.IstTimeFormatter
import com.example.domain.ResidentMovementValidator
import com.example.domain.ValidationResult
import com.example.domain.VisitorValidator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ResidentMovementValidatorTest {

    @Test
    fun allMandatoryFieldsValid_passesAndNormalizes() {
        val scanTime = IstTimeFormatter.formatInputDateTimeIst()
        val result = ResidentMovementValidator.validate(
            studentName = "  Rohan Kulkarni ",
            roomNumber = " B-204 ",
            mobileNumber = "+91 9876543210",
            residentId = "STU-2026-104",
            purpose = "College / Class",
            timeOutIst = scanTime,
            timeInIst = scanTime,
            expectedReturnTime = "08:30 PM Today",
            privacyAcknowledged = true
        )
        assertTrue(result is ValidationResult.Valid)
        val valid = (result as ValidationResult.Valid).value
        assertEquals("Rohan Kulkarni", valid.studentName)
        assertEquals("B-204", valid.roomNumber)
        assertEquals("+919876543210", valid.mobileNumber)
        assertEquals("STU-2026-104", valid.residentId)
        assertEquals("College / Class", valid.purpose)
        assertEquals(scanTime, valid.timeOutIst)
        assertEquals(scanTime, valid.timeInIst)
        assertEquals("08:30 PM Today", valid.expectedReturnTime)
    }

    @Test
    fun missingAnyMandatoryField_failsValidationWithSpecificFieldErrors() {
        val result = ResidentMovementValidator.validate(
            studentName = "A",
            roomNumber = "",
            mobileNumber = "12345",
            residentId = "",
            purpose = "",
            timeOutIst = "",
            timeInIst = "",
            expectedReturnTime = "",
            privacyAcknowledged = false
        )
        assertTrue(result is ValidationResult.Invalid)
        val errors = (result as ValidationResult.Invalid).fieldErrors
        assertTrue(errors.containsKey(ResidentMovementValidator.FIELD_STUDENT_NAME))
        assertTrue(errors.containsKey(ResidentMovementValidator.FIELD_ROOM_NUMBER))
        assertTrue(errors.containsKey(ResidentMovementValidator.FIELD_MOBILE))
        assertTrue(errors.containsKey(ResidentMovementValidator.FIELD_RESIDENT_ID))
        assertTrue(errors.containsKey(ResidentMovementValidator.FIELD_PURPOSE))
        assertTrue(errors.containsKey(ResidentMovementValidator.FIELD_TIME_OUT))
        assertTrue(errors.containsKey(ResidentMovementValidator.FIELD_TIME_IN))
        assertTrue(errors.containsKey(ResidentMovementValidator.FIELD_EXPECTED_RETURN))
        assertTrue(errors.containsKey(ResidentMovementValidator.FIELD_PRIVACY))
    }

    @Test
    fun autoFilledIstTimestamp_hasExpectedReadableFormatAndNonEmptyValue() {
        val formatted = IstTimeFormatter.formatInputDateTimeIst(epochMillis = 1_760_000_000_000L)
        assertFalse(formatted.isBlank())
        assertTrue(formatted.length >= 10)
    }

    @Test
    fun spreadsheetFormulaPrefixAndHoneypot_areSanitizedOrRejected() {
        assertEquals("'=CMD()", VisitorValidator.sanitizeText("=CMD()"))

        val honeypotRejected = ResidentMovementValidator.validate(
            studentName = "Rohan Kulkarni",
            roomNumber = "B-204",
            mobileNumber = "9876543210",
            residentId = "STU-104",
            purpose = "Library / Study",
            timeOutIst = "28-Nov-2026, 09:00 AM",
            timeInIst = "28-Nov-2026, 09:00 AM",
            expectedReturnTime = "06:00 PM Today",
            privacyAcknowledged = true,
            honeypot = "bot-filled"
        )
        assertTrue(honeypotRejected is ValidationResult.Invalid)
    }
}
