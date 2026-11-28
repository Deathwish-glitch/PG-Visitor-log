package com.example.domain

data class ValidatedVisitorForm(
    val visitorName: String,
    val purpose: String,
    val residentRoom: String,
    val mobileNumber: String?,
    val visitorCount: Int,
    val vehicleNumber: String?,
    val remarks: String?
)

sealed interface ValidationResult<out T> {
    data class Valid<T>(val value: T) : ValidationResult<T>
    data class Invalid(val fieldErrors: Map<String, String>, val summary: String) : ValidationResult<Nothing>
}

object VisitorValidator {
    private val indianMobileRegex = Regex("^(\\+91)?[6-9][0-9]{9}$")
    private val vehicleNormalizedRegex = Regex("^[A-Z]{2}[0-9]{1,2}[A-Z]{0,3}[0-9]{1,4}$|^[0-9]{2}BH[0-9]{4}[A-Z]{1,2}$")
    private val formulaTriggerChars = setOf('=', '+', '-', '@', '\t', '\r')

    const val FIELD_NAME = "visitorName"
    const val FIELD_PURPOSE = "purpose"
    const val FIELD_RESIDENT = "residentRoom"
    const val FIELD_MOBILE = "mobileNumber"
    const val FIELD_COUNT = "visitorCount"
    const val FIELD_VEHICLE = "vehicleNumber"
    const val FIELD_REMARKS = "remarks"
    const val FIELD_PRIVACY = "privacyAcknowledged"
    const val FIELD_HONEYPOT = "honeypot"

    /**
     * Prevents spreadsheet formula injection when visitor-supplied text is later exported to CSV/Sheets.
     */
    fun sanitizeText(raw: String): String {
        val trimmed = raw.trim().replace(Regex("\\s+"), " ")
        if (trimmed.isEmpty()) return ""
        return if (trimmed.first() in formulaTriggerChars) {
            "'$trimmed"
        } else {
            trimmed
        }
    }

    fun normalizeMobile(raw: String): String? {
        val stripped = raw.trim().replace(Regex("[\\s\\-()]"), "")
        if (stripped.isEmpty()) return null
        return if (stripped.length == 12 && stripped.startsWith("91") && stripped[2] in '6'..'9') {
            "+$stripped"
        } else {
            stripped
        }
    }

    fun normalizeVehicle(raw: String): String? {
        val cleaned = raw.trim().uppercase().replace(Regex("\\s+"), " ")
        return cleaned.ifEmpty { null }
    }

    fun validate(
        visitorName: String,
        purpose: String,
        residentRoom: String,
        mobileNumber: String,
        visitorCount: Int,
        vehicleNumber: String,
        remarks: String,
        privacyAcknowledged: Boolean,
        honeypot: String = ""
    ): ValidationResult<ValidatedVisitorForm> {
        val errors = mutableMapOf<String, String>()

        if (honeypot.isNotBlank()) {
            errors[FIELD_HONEYPOT] = "Submission rejected by bot filter."
            return ValidationResult.Invalid(errors, "Unable to submit registration.")
        }

        val cleanName = sanitizeText(visitorName)
        if (cleanName.length < 2) {
            errors[FIELD_NAME] = "Enter at least 2 characters for visitor name."
        } else if (cleanName.length > 80) {
            errors[FIELD_NAME] = "Visitor name must be 80 characters or fewer."
        }

        val matchedPurpose = VisitPurpose.fromLabel(purpose)
        if (matchedPurpose == null) {
            errors[FIELD_PURPOSE] = "Please select a purpose of visit."
        }

        val cleanResident = sanitizeText(residentRoom)
        if (cleanResident.isEmpty()) {
            errors[FIELD_RESIDENT] = "Enter resident name or room number."
        } else if (cleanResident.length > 100) {
            errors[FIELD_RESIDENT] = "Resident / room must be 100 characters or fewer."
        }

        val normalizedMobile = normalizeMobile(mobileNumber)
        if (normalizedMobile != null && !indianMobileRegex.matches(normalizedMobile)) {
            errors[FIELD_MOBILE] = "Enter a valid 10-digit Indian mobile number (optional)."
        }

        if (visitorCount !in 1..20) {
            errors[FIELD_COUNT] = "Number of visitors must be between 1 and 20."
        }

        val normalizedVehicle = normalizeVehicle(vehicleNumber)
        if (normalizedVehicle != null) {
            val compact = normalizedVehicle.replace(Regex("[\\s\\-]"), "")
            if (normalizedVehicle.length < 4 || normalizedVehicle.length > 20 || !vehicleNormalizedRegex.matches(compact)) {
                errors[FIELD_VEHICLE] = "Enter a valid vehicle number (e.g. MH12AB1234)."
            }
        }

        val cleanRemarks = sanitizeText(remarks)
        if (cleanRemarks.length > 300) {
            errors[FIELD_REMARKS] = "Additional remarks must be 300 characters or fewer."
        } else if (matchedPurpose == VisitPurpose.OTHER && cleanRemarks.isEmpty()) {
            errors[FIELD_REMARKS] = "Please explain the purpose in Additional Remarks."
        }

        if (!privacyAcknowledged) {
            errors[FIELD_PRIVACY] = "Please confirm the accuracy and privacy acknowledgement."
        }

        return if (errors.isEmpty() && matchedPurpose != null) {
            ValidationResult.Valid(
                ValidatedVisitorForm(
                    visitorName = cleanName,
                    purpose = matchedPurpose.label,
                    residentRoom = cleanResident,
                    mobileNumber = normalizedMobile,
                    visitorCount = visitorCount,
                    vehicleNumber = normalizedVehicle?.let {
                        if (it.first() in formulaTriggerChars) "'$it" else it
                    },
                    remarks = cleanRemarks.ifEmpty { null }
                )
            )
        } else {
            ValidationResult.Invalid(
                fieldErrors = errors,
                summary = errors.values.firstOrNull() ?: "Please check the highlighted fields."
            )
        }
    }
}
