package no.trm.mobil.player

import org.junit.Assert.assertEquals
import org.junit.Test
import org.lyrion.squeezelite.SqueezeliteVolumeMapper

class SqueezeliteVolumeMapperTest {

    @Test
    fun `maps zero and full gain accurately`() {
        assertEquals(0, SqueezeliteVolumeMapper.lmsRawToPercent(0, 0))
        assertEquals(100, SqueezeliteVolumeMapper.lmsRawToPercent(65536, 65536))
    }

    @Test
    fun `maps unity gain and intermediate left-right average`() {
        assertEquals(40, SqueezeliteVolumeMapper.lmsRawToPercent(2048, 2048))
        assertEquals(50, SqueezeliteVolumeMapper.lmsRawToPercent(3840, 3840))
        assertEquals(75, SqueezeliteVolumeMapper.lmsRawToPercent(15872, 15872))
    }

    @Test
    fun `clamps out-of-range raw gains cleanly`() {
        assertEquals(0, SqueezeliteVolumeMapper.lmsRawToPercent(-500, -100))
        assertEquals(100, SqueezeliteVolumeMapper.lmsRawToPercent(90000, 90000))
    }
}
