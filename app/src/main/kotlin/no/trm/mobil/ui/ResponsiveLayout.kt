package no.trm.mobil.ui

/**
 * Responsive layout classification for phone and tablet screens across portrait and landscape.
 */
enum class TrmDeviceLayout {
    PHONE_PORTRAIT,
    PHONE_LANDSCAPE,
    TABLET_PORTRAIT,
    TABLET_LANDSCAPE;

    val isTablet: Boolean
        get() = this == TABLET_PORTRAIT || this == TABLET_LANDSCAPE

    val isLandscape: Boolean
        get() = this == PHONE_LANDSCAPE || this == TABLET_LANDSCAPE

    val useNavigationRail: Boolean
        get() = this != PHONE_PORTRAIT

    val showWideRailLabels: Boolean
        get() = this == TABLET_LANDSCAPE

    val useDockedTabletTransportBar: Boolean
        get() = this == TABLET_PORTRAIT || this == TABLET_LANDSCAPE

    val useTwoColumnNowPlaying: Boolean
        get() = this == PHONE_LANDSCAPE || this == TABLET_LANDSCAPE

    val usePermanentNowPlayingSidePanel: Boolean
        get() = this == TABLET_LANDSCAPE

    val useMasterDetailLists: Boolean
        get() = this == TABLET_LANDSCAPE

    val overviewColumns: Int
        get() = when (this) {
            PHONE_PORTRAIT -> 2
            PHONE_LANDSCAPE -> 3
            TABLET_PORTRAIT -> 2
            TABLET_LANDSCAPE -> 3
        }

    val maxSheetWidthDp: Int
        get() = when (this) {
            PHONE_PORTRAIT -> 600
            PHONE_LANDSCAPE -> 520
            TABLET_PORTRAIT, TABLET_LANDSCAPE -> 540
        }
}

object ResponsiveLayout {
    private const val TABLET_SMALLEST_WIDTH_DP = 600

    fun resolveDeviceLayout(widthDp: Int, heightDp: Int): TrmDeviceLayout {
        val safeW = widthDp.coerceAtLeast(1)
        val safeH = heightDp.coerceAtLeast(1)
        val smallest = minOf(safeW, safeH)
        return if (smallest >= TABLET_SMALLEST_WIDTH_DP) {
            if (safeW >= safeH) TrmDeviceLayout.TABLET_LANDSCAPE else TrmDeviceLayout.TABLET_PORTRAIT
        } else {
            if (safeW > safeH) TrmDeviceLayout.PHONE_LANDSCAPE else TrmDeviceLayout.PHONE_PORTRAIT
        }
    }
}

/**
 * What the side menu has room for. [showEmblem] tells if the decorative emblem is drawn above the
 * items, and [itemPaddingDp] is the extra air above and below each item.
 */
internal data class SideMenuFit(val showEmblem: Boolean, val itemPaddingDp: Float)

internal object SideMenuLayout {
    const val ITEM_GAP_DP = 4f
    const val TOP_SPACE_DP = 4f
    const val EMBLEM_SPACE_DP = 8f
    private const val EMBLEM_DP = 46f
    private const val EXTRA_ITEM_PADDING_DP = 4f
    private const val MIN_ITEM_DP = 56f

    /** Icon 21 dp, 4 + 4 dp above the label, the label itself and 4 + 4 dp around it all. */
    fun itemHeightDp(labelHeightDp: Float?): Float =
        if (labelHeightDp == null) MIN_ITEM_DP else maxOf(MIN_ITEM_DP, 21f + 16f + labelHeightDp)

    /**
     * All menu items come first, then the air between them, then the emblem. Large text on a wide
     * tablet leaves too little height for all three.
     */
    fun resolve(availableDp: Float, labelHeightDp: Float?, itemCount: Int, wantsEmblem: Boolean): SideMenuFit {
        val count = itemCount.coerceAtLeast(1)
        val items = TOP_SPACE_DP + count * (ITEM_GAP_DP + itemHeightDp(labelHeightDp))
        // Phone landscape has no labels and little height, so it keeps the default spacing.
        val wantedPadding = if (labelHeightDp == null) 0f else EXTRA_ITEM_PADDING_DP
        val withAir = items + count * 2 * wantedPadding
        val emblem = EMBLEM_DP + ITEM_GAP_DP + EMBLEM_SPACE_DP + ITEM_GAP_DP
        return when {
            wantsEmblem && withAir + emblem <= availableDp -> SideMenuFit(true, wantedPadding)
            else -> SideMenuFit(false, ((availableDp - items) / (2 * count)).coerceIn(0f, wantedPadding))
        }
    }
}

/** Buttons per row at the top of the library. Large text gets fewer and wider buttons. */
internal fun libraryButtonColumns(deviceLayout: TrmDeviceLayout, fontScale: Float): Int = when (deviceLayout) {
    TrmDeviceLayout.PHONE_PORTRAIT -> 3
    TrmDeviceLayout.PHONE_LANDSCAPE -> 4
    TrmDeviceLayout.TABLET_PORTRAIT,
    TrmDeviceLayout.TABLET_LANDSCAPE -> if (fontScale > 1.3f) 3 else 4
}
