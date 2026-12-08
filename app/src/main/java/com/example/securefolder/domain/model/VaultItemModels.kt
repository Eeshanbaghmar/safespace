package com.example.securefolder.domain.model

enum class VaultItemType {
    PHOTO,
    FILE,
    NOTE
}

data class VaultItem(
    val id: String,
    val type: VaultItemType,
    val title: String,
    val contentOrMime: String,
    val encryptedFileName: String,
    val originalSizeBytes: Long,
    val paddedSizeBytes: Long,
    val createdAtTimestamp: Long
)

data class VaultIndex(
    val items: List<VaultItem> = emptyList()
)
