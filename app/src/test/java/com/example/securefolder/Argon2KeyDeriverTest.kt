package com.example.securefolder.Argon2KeyDeriverTest

import com.example.securefolder.crypto.Argon2KeyDeriver
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class Argon2KeyDeriverTest {

    @Test
    fun testKeyDerivationConsistency() {
        val pin = "123456"
        val salt = ByteArray(16) { 0x01 }

        val key1 = Argon2KeyDeriver.deriveKey(pin, salt)
        val key2 = Argon2KeyDeriver.deriveKey(pin, salt)

        assertEquals(32, key1.size)
        assertArrayEquals(key1, key2)
    }

    @Test
    fun testDifferentPinsProduceDifferentKeys() {
        val salt = ByteArray(16) { 0x02 }

        val key1 = Argon2KeyDeriver.deriveKey("123456", salt)
        val key2 = Argon2KeyDeriver.deriveKey("654321", salt)

        assertFalse(key1.contentEquals(key2))
    }

    @Test
    fun testDifferentSaltsProduceDifferentKeys() {
        val pin = "123456"
        val salt1 = ByteArray(16) { 0x01 }
        val salt2 = ByteArray(16) { 0x02 }

        val key1 = Argon2KeyDeriver.deriveKey(pin, salt1)
        val key2 = Argon2KeyDeriver.deriveKey(pin, salt2)

        assertFalse(key1.contentEquals(key2))
    }
}
