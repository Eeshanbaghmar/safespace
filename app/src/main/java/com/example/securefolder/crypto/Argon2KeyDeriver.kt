package com.example.securefolder.crypto

import org.bouncycastle.crypto.generators.Argon2BytesGenerator
import org.bouncycastle.crypto.params.Argon2Parameters

object Argon2KeyDeriver {
    const val DEFAULT_ITERATIONS = 3
    const val DEFAULT_MEMORY_KB = 65536 // 64 MB
    const val DEFAULT_PARALLELISM = 4
    const val DEFAULT_SALT_LENGTH = 16
    const val OUTPUT_KEY_LENGTH = 32 // 256 bits

    fun deriveKey(
        pin: String,
        salt: ByteArray,
        iterations: Int = DEFAULT_ITERATIONS,
        memoryKb: Int = DEFAULT_MEMORY_KB,
        parallelism: Int = DEFAULT_PARALLELISM
    ): ByteArray {
        val builder = Argon2Parameters.Builder(Argon2Parameters.ARGON2_id)
            .withVersion(Argon2Parameters.ARGON2_VERSION_13)
            .withIterations(iterations)
            .withMemoryAsKB(memoryKb)
            .withParallelism(parallelism)
            .withSalt(salt)

        val generator = Argon2BytesGenerator()
        generator.init(builder.build())

        val derivedKey = ByteArray(OUTPUT_KEY_LENGTH)
        val pinBytes = pin.toByteArray(Charsets.UTF_8)
        generator.generateBytes(pinBytes, derivedKey, 0, derivedKey.size)
        return derivedKey
    }
}
