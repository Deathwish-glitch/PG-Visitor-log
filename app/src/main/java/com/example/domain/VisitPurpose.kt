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
