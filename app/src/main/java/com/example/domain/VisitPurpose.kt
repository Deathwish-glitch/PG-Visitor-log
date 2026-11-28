package com.example.domain

enum class VisitPurpose(val label: String) {
    VISITING_RESIDENT("Visiting a resident"),
    FAMILY_RELATIVE("Family / Relative"),
    FRIEND("Friend"),
    FOOD_DELIVERY("Food delivery"),
    PARCEL_COURIER("Parcel / Courier"),
    MAINTENANCE_REPAIR("Maintenance / Repair"),
    SERVICE_BUSINESS("Service / Business"),
    OTHER("Other");

    companion object {
        val allLabels: List<String> = entries.map { it.label }

        fun fromLabel(raw: String): VisitPurpose? =
            entries.firstOrNull { it.label.equals(raw.trim(), ignoreCase = true) }
    }
}

enum class ResidentLeavePurpose(val label: String) {
    COLLEGE_CLASS("College / Class"),
    OFFICE_WORK("Office / Work"),
    LIBRARY_STUDY("Library / Study"),
    MARKET_ERRANDS("Market / Errands"),
    HOSPITAL_MEDICAL("Hospital / Medical"),
    HOME_WEEKEND("Home / Weekend Visit"),
    COACHING_TUITION("Coaching / Tuition"),
    OTHER("Other");

    companion object {
        val allLabels: List<String> = entries.map { it.label }

        fun fromLabel(raw: String): ResidentLeavePurpose? =
            entries.firstOrNull { it.label.equals(raw.trim(), ignoreCase = true) }
    }
}
