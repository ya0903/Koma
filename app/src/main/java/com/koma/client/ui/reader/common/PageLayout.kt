package com.koma.client.ui.reader.common

enum class PageLayout(val label: String) {
    SINGLE("Single"),
    DOUBLE("Double"),
    /** Single in portrait, two-page spreads in landscape. */
    AUTO("Auto"),
}
