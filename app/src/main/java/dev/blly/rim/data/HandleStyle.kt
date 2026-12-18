package dev.blly.rim.data

/** Visual template drawn by the always-on edge handle. */
enum class HandleStyle {
    PILL,
    THIN_LINE,
    EDGE_TAB,
    GHOST;

    companion object {
        /** Restores a persisted name, defaulting to [PILL] for null or unknown values. */
        fun fromName(value: String?): HandleStyle =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: PILL
    }
}
