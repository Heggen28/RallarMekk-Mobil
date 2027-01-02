package no.trm.mobil.player

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HeadphoneRemovalPolicyTest {
    private val earpiece = 1
    private val speaker = 2

    @Test
    fun `pauses when the last headphones disappear`() {
        for (type in listOf(3, 4, 8, 11, 22, 23, 26, 27)) {
            assertTrue("type $type", HeadphoneRemovalPolicy.shouldPause(listOf(type), listOf(earpiece, speaker)))
        }
    }

    @Test
    fun `plays on when other headphones are still there`() {
        assertFalse(HeadphoneRemovalPolicy.shouldPause(listOf(8), listOf(speaker, 26)))
        assertFalse(HeadphoneRemovalPolicy.shouldPause(listOf(8), listOf(speaker, 4)))
    }

    @Test
    fun `ignores outputs that are not headphones`() {
        assertFalse(HeadphoneRemovalPolicy.shouldPause(listOf(9), listOf(speaker)))
        assertFalse(HeadphoneRemovalPolicy.shouldPause(emptyList(), listOf(speaker)))
    }
}
