package com.example.domain

data class ValidatedResidentMovementForm(
    val studentName: String,
    val roomNumber: String,
    val mobileNumber: String,
    val residentId: String,
    val purpose: String,
    val timeOutIst: String,
    val timeInIst: String,
    val expectedReturnTime: String
)

object ResidentMovementValidator {
    private val indianMobileRegex = Regex("^(\\+91)?[6-9][0-9]{9}$")

    const val FIELD_STUDENT_NAME = "studentName"
    const val FIELD_ROOM_NUMBER = "roomNumber"
    const val FIELD_MOBILE = "residentMobileNumber"
    const val FIELD_RESIDENT_ID = "residentId"
    const val FIELD_PURPOSE = "residentPurpose"
    const val FIELD_TIME_OUT = "timeOutIst"
    const val FIELD_TIME_IN = "timeInIst"
    const val FIELD_EXPECTED_RETURN = "expectedReturnTime"
    const val FIELD_PRIVACY = "residentPrivacyAcknowledged"
    const val FIELD_HONEYPOT = "honeypot"

    fun validate(
        studentName: String,
        roomNumber: String,
        mobileNumber: String,
        residentId: String,
        purpose: String,
        timeOutIst: String,
        timeInIst: String,
        expectedReturnTime: String,
        privacyAcknowledged: Boolean,
        honeypot: String = ""
    ): ValidationResult<ValidatedResidentMovementForm> {
        val errors = mutableMapOf<String, String>()

        if (honeypot.isNotBlank()) {
            errors[FIELD_HONEYPOT] = "Submission rejected by bot filter."
            return ValidationResult.Invalid(errors, "Unable to submit resident movement log.")
        }

        val cleanName = VisitorValidator.sanitizeText(studentName)
        if (cleanName.length < 2) {
            errors[FIELD_STUDENT_NAME] = "Full name is mandatory (at least 2 characters)."
        } else if (cleanName.length > 80) {
            errors[FIELD_STUDENT_NAME] = "Full name must be 80 characters or fewer."
        }

        val cleanRoom = VisitorValidator.sanitizeText(roomNumber)
        if (cleanRoom.isEmpty()) {
            errors[FIELD_ROOM_NUMBER] = "Room number is mandatory (e.g. B-204)."
        } else if (cleanRoom.length > 30) {
            errors[FIELD_ROOM_NUMBER] = "Room number must be 30 characters or fewer."
        }

        val normalizedMobile = VisitorValidator.normalizeMobile(mobileNumber)
        if (normalizedMobile == null || !indianMobileRegex.matches(normalizedMobile)) {
            errors[FIELD_MOBILE] = "Valid 10-digit Indian mobile number is mandatory."
        }

        val cleanResidentId = VisitorValidator.sanitizeText(residentId)
        if (cleanResidentId.length < 2) {
            errors[FIELD_RESIDENT_ID] = "Student / PG ID is mandatory (min 2 characters)."
        } else if (cleanResidentId.length > 40) {
            errors[FIELD_RESIDENT_ID] = "Student / PG ID must be 40 characters or fewer."
        }

        val matchedPurpose = ResidentLeavePurpose.fromLabel(purpose)
        if (matchedPurpose == null) {
            errors[FIELD_PURPOSE] = "Purpose for leaving PG is mandatory."
        }

        val cleanTimeOut = VisitorValidator.sanitizeText(timeOutIst)
        if (cleanTimeOut.length < 5 || cleanTimeOut.length > 40) {
            errors[FIELD_TIME_OUT] = "Time Out (scan date-time) is mandatory."
        }

        val cleanTimeIn = VisitorValidator.sanitizeText(timeInIst)
        if (cleanTimeIn.length < 5 || cleanTimeIn.length > 40) {
            errors[FIELD_TIME_IN] = "Time In (scan date-time) is mandatory."
        }

        val cleanExpectedReturn = VisitorValidator.sanitizeText(expectedReturnTime)
        if (cleanExpectedReturn.length < 2) {
            errors[FIELD_EXPECTED_RETURN] = "Expected return time is mandatory."
        } else if (cleanExpectedReturn.length > 60) {
            errors[FIELD_EXPECTED_RETURN] = "Expected return time must be 60 characters or fewer."
        }

        if (!privacyAcknowledged) {
            errors[FIELD_PRIVACY] = "Mandatory confirmation required before submission."
        }

        return if (errors.isEmpty() && matchedPurpose != null && normalizedMobile != null) {
            ValidationResult.Valid(
                ValidatedResidentMovementForm(
                    studentName = cleanName,
                    roomNumber = cleanRoom,
                    mobileNumber = normalizedMobile,
                    residentId = cleanResidentId,
                    purpose = matchedPurpose.label,
                    timeOutIst = cleanTimeOut,
                    timeInIst = cleanTimeIn,
                    expectedReturnTime = cleanExpectedReturn
                )
            )
        } else {
            ValidationResult.Invalid(
                fieldErrors = errors,
                summary = errors.values.firstOrNull() ?: "All fields are mandatory. Please complete every field."
            )
        }
    }
}
