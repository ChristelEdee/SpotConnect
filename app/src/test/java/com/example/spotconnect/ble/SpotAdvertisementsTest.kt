package com.example.spotconnect.ble

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SpotAdvertisementsTest {
    @Test
    fun encodesSixteenBytesAsTwentyTwoUnpaddedUrlSafeCharacters() {
        val bytes = ByteArray(SpotAdvertisements.TOKEN_BYTES) { index -> (index * 11).toByte() }

        val token = SpotAdvertisements.encode(bytes)

        assertEquals(22, token.length)
        assertFalse(token.contains('='))
        assertFalse(token.contains('+'))
        assertFalse(token.contains('/'))
        assertArrayEquals(bytes, SpotAdvertisements.decode(token))
    }

    @Test
    fun aSixteenByteTokenFitsTheScanResponse() {
        assertTrue(SpotAdvertisements.fitsScanResponse(SpotAdvertisements.TOKEN_BYTES))
        assertTrue(SpotAdvertisements.fitsScanResponse(SpotAdvertisements.SCAN_RESPONSE_TOKEN_BYTES))
        assertFalse(SpotAdvertisements.fitsScanResponse(SpotAdvertisements.SCAN_RESPONSE_TOKEN_BYTES + 1))
    }

    @Test
    fun rejectsAValueThatIsNotBase64url() {
        assertNull(SpotAdvertisements.decode("not base64!"))
    }
}
