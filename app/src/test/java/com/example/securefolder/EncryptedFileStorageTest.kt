package com.example.securefolder

import com.example.securefolder.crypto.CryptoUtils
import com.example.securefolder.data.repository.VaultIndexRepository
import com.example.securefolder.data.storage.EncryptedFileStorage
import com.example.securefolder.domain.model.VaultIndex
import com.example.securefolder.domain.model.VaultItem
import com.example.securefolder.domain.model.VaultItemType
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class EncryptedFileStorageTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private lateinit var rootDir: File
    private lateinit var storage: EncryptedFileStorage
    private lateinit var repository: VaultIndexRepository
    private val vaultKey = CryptoUtils.generateRandomBytes(32)
    private val slotId = "test_slot_0"

    @Before
    fun setup() {
        rootDir = tempFolder.newFolder()
        storage = EncryptedFileStorage(rootDir)
        repository = VaultIndexRepository(rootDir)
    }

    @Test
    fun testWriteAndReadEncryptedFileRoundTrip() {
        val originalData = "Top Secret Cyber Security File Content".toByteArray(Charsets.UTF_8)

        val result = storage.writeEncryptedFile(slotId, vaultKey, originalData)

        assertTrue(result.fileName.endsWith(".enc"))
        assertEquals(originalData.size.toLong(), result.originalSize)
        assertEquals(64 * 1024L, result.paddedSize) // Padded to 64 KB bucket

        val readData = storage.readDecryptedFile(slotId, vaultKey, result.fileName)
        assertNotNull(readData)
        assertArrayEquals(originalData, readData)
    }

    @Test
    fun testTamperedFileDetection() {
        val originalData = "Confidential Data".toByteArray(Charsets.UTF_8)

        val result = storage.writeEncryptedFile(slotId, vaultKey, originalData)

        // Corrupt a byte in the encrypted file payload
        val slotDir = File(rootDir, "vault_data_$slotId")
        val encryptedFile = File(slotDir, result.fileName)
        val corruptedBytes = encryptedFile.readBytes()
        corruptedBytes[corruptedBytes.size - 1] = (corruptedBytes[corruptedBytes.size - 1].toInt() xor 0xFF).toByte()
        encryptedFile.writeBytes(corruptedBytes)

        // Attempting to read tampered file must fail and return null (AES-GCM auth tag verification failure)
        val readData = storage.readDecryptedFile(slotId, vaultKey, result.fileName)
        assertNull(readData)
    }

    @Test
    fun testVaultIndexRepositoryRoundTrip() {
        val item1 = VaultItem(
            id = "item-1",
            type = VaultItemType.NOTE,
            title = "Secret Note",
            contentOrMime = "My secret password note",
            encryptedFileName = "",
            originalSizeBytes = 22,
            paddedSizeBytes = 22,
            createdAtTimestamp = System.currentTimeMillis()
        )

        val index = VaultIndex(items = listOf(item1))

        repository.saveIndex(slotId, vaultKey, index)

        val loadedIndex = repository.loadIndex(slotId, vaultKey)
        assertEquals(1, loadedIndex.items.size)
        assertEquals("Secret Note", loadedIndex.items[0].title)
        assertEquals("My secret password note", loadedIndex.items[0].contentOrMime)
    }
}
