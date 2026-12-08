package com.example.securefolder.crypto

import java.nio.ByteBuffer

object PaddingUtils {

    private const val HEADER_SIZE = 4 // 4 bytes Int for original length

    fun calculateBucketSize(totalSizeWithHeader: Int): Int {
        val kb64 = 64 * 1024
        val kb512 = 512 * 1024
        val mb4 = 4 * 1024 * 1024

        return when {
            totalSizeWithHeader <= kb64 -> kb64
            totalSizeWithHeader <= kb512 -> kb512
            totalSizeWithHeader <= mb4 -> mb4
            else -> {
                val remainder = totalSizeWithHeader % mb4
                if (remainder == 0) totalSizeWithHeader else totalSizeWithHeader + (mb4 - remainder)
            }
        }
    }

    fun padPayload(originalData: ByteArray): ByteArray {
        val originalSize = originalData.size
        val totalNeeded = originalSize + HEADER_SIZE
        val bucketSize = calculateBucketSize(totalNeeded)

        val paddedArray = ByteArray(bucketSize)

        // Write 4-byte original size header
        val headerBytes = ByteBuffer.allocate(HEADER_SIZE).putInt(originalSize).array()
        System.arraycopy(headerBytes, 0, paddedArray, 0, HEADER_SIZE)

        // Write original payload bytes
        if (originalSize > 0) {
            System.arraycopy(originalData, 0, paddedArray, HEADER_SIZE, originalSize)
        }

        // Fill remaining space with random padding bytes
        val paddingLength = bucketSize - HEADER_SIZE - originalSize
        if (paddingLength > 0) {
            val randomPadding = CryptoUtils.generateRandomBytes(paddingLength)
            System.arraycopy(randomPadding, 0, paddedArray, HEADER_SIZE + originalSize, paddingLength)
        }

        return paddedArray
    }

    fun unpadPayload(paddedData: ByteArray): ByteArray {
        require(paddedData.size >= HEADER_SIZE) { "Padded payload too small to contain size header" }

        val originalSize = ByteBuffer.wrap(paddedData, 0, HEADER_SIZE).int
        require(originalSize >= 0 && originalSize <= (paddedData.size - HEADER_SIZE)) {
            "Invalid original size header in padded payload"
        }

        val originalData = ByteArray(originalSize)
        if (originalSize > 0) {
            System.arraycopy(paddedData, HEADER_SIZE, originalData, 0, originalSize)
        }
        return originalData
    }
}
