package com.example.securefolder

import com.example.securefolder.crypto.PaddingUtils
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test

class PaddingUtilsTest {

    @Test
    fun testBucketSizeCalculations() {
        // <= 64 KB -> 64 KB (65536)
        assertEquals(64 * 1024, PaddingUtils.calculateBucketSize(100))
        assertEquals(64 * 1024, PaddingUtils.calculateBucketSize(64 * 1024))

        // <= 512 KB -> 512 KB (524288)
        assertEquals(512 * 1024, PaddingUtils.calculateBucketSize(64 * 1024 + 1))
        assertEquals(512 * 1024, PaddingUtils.calculateBucketSize(512 * 1024))

        // <= 4 MB -> 4 MB (4194304)
        assertEquals(4 * 1024 * 1024, PaddingUtils.calculateBucketSize(512 * 1024 + 1))
        assertEquals(4 * 1024 * 1024, PaddingUtils.calculateBucketSize(4 * 1024 * 1024))

        // > 4 MB -> Round up to next 4 MB
        assertEquals(8 * 1024 * 1024, PaddingUtils.calculateBucketSize(4 * 1024 * 1024 + 1))
    }

    @Test
    fun testPaddingAndUnpaddingRoundTrip() {
        val originalData = "Hello SafeSpace Vault Storage Encryption!".toByteArray(Charsets.UTF_8)

        val padded = PaddingUtils.padPayload(originalData)
        assertEquals(64 * 1024, padded.size) // 64 KB bucket

        val unpadded = PaddingUtils.unpadPayload(padded)
        assertArrayEquals(originalData, unpadded)
    }

    @Test
    fun testPaddingEmptyData() {
        val emptyData = ByteArray(0)

        val padded = PaddingUtils.padPayload(emptyData)
        assertEquals(64 * 1024, padded.size)

        val unpadded = PaddingUtils.unpadPayload(padded)
        assertEquals(0, unpadded.size)
    }
}
