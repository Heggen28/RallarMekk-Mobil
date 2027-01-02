package no.trm.mobil.player

/** Pure JVM rule: should playback pause because the headphones are gone and the phone loudspeaker is next? */
object HeadphoneRemovalPolicy {
    // AudioDeviceInfo types, as plain numbers because some are newer than minSdk
    private val PERSONAL_OUTPUTS = setOf(
        3, // TYPE_WIRED_HEADSET
        4, // TYPE_WIRED_HEADPHONES
        8, // TYPE_BLUETOOTH_A2DP
        11, // TYPE_USB_DEVICE
        22, // TYPE_USB_HEADSET
        23, // TYPE_HEARING_AID
        26, // TYPE_BLE_HEADSET
        27 // TYPE_BLE_SPEAKER
    )

    fun isPersonalOutput(type: Int): Boolean = type in PERSONAL_OUTPUTS

    fun shouldPause(removed: List<Int>, remaining: List<Int>): Boolean =
        removed.any(::isPersonalOutput) && remaining.none(::isPersonalOutput)
}
