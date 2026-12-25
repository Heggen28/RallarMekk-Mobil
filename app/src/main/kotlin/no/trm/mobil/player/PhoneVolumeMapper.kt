package no.trm.mobil.player

/**
 * Regner om mellom Androids volumtrinn og Lyrions prosent. Trinn -> prosent -> trinn gir alltid samme trinn,
 * så et ekko fra Lyrion aldri kan skru telefonen ett trinn opp.
 */
object PhoneVolumeMapper {
    fun stepToPercent(step: Int, maxStep: Int): Int {
        val max = maxStep.coerceAtLeast(1)
        return ((step.coerceIn(0, max) * 100 + max - 1) / max).coerceIn(0, 100)
    }

    fun percentToStep(percent: Int, maxStep: Int): Int {
        val max = maxStep.coerceAtLeast(1)
        val pct = percent.coerceIn(0, 100)
        if (pct == 0) return 0
        return (pct * max / 100).coerceIn(1, max)
    }
}
