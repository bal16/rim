package dev.blly.rim.data

/** Screen edge that hosts the volume handle. */
enum class EdgeSide {
    RIGHT,
    LEFT,
    BOTH;

    companion object {
        /** Restores a persisted name, defaulting to [RIGHT] for null or unknown values. */
        fun fromName(value: String?): EdgeSide =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: RIGHT
    }
}
