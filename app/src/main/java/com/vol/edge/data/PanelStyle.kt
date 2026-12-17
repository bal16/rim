package com.vol.edge.data

/** Visual style applied to the floating volume panel surface. */
enum class PanelStyle {
    SOLID,
    LIQUID_GLASS,
    TRANSPARENT,
    AMOLED_DARK,
    TINTED;

    companion object {
        /** Restores a persisted name, defaulting to [SOLID] for null or unknown values. */
        fun fromName(value: String?): PanelStyle =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: SOLID
    }
}
