package com.example.securefolder.ui.home

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.securefolder.data.repository.IntruderLogRecord
import com.example.securefolder.data.repository.IntruderLogRepository
import com.example.securefolder.data.repository.VaultIndexRepository
import com.example.securefolder.data.storage.EncryptedFileStorage
import com.example.securefolder.domain.model.SlotType
import com.example.securefolder.domain.model.UnlockedVaultSession
import com.example.securefolder.domain.model.VaultIndex
import com.example.securefolder.domain.model.VaultItem
import com.example.securefolder.domain.model.VaultItemType
import com.example.securefolder.ui.intruder.IntruderLogScreen
import com.example.securefolder.ui.settings.SettingsScreen
import com.example.securefolder.ui.workprofile.WorkProfileScreen
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    session: UnlockedVaultSession,
    slotId: String = "active_slot",
    onChangePins: (currentPin: String, newRealPin: String, newDecoyPin: String?) -> Boolean,
    onResetVault: () -> Unit,
    onLockClick: () -> Unit
) {
    val context = LocalContext.current
    val encryptedFileStorage = remember { EncryptedFileStorage(context) }
    val vaultIndexRepository = remember { VaultIndexRepository(context) }
    val intruderLogRepository = remember { IntruderLogRepository(context) }

    var selectedTabIndex by remember { mutableIntStateOf(0) }
    var vaultIndex by remember { mutableStateOf(VaultIndex()) }
    var intruderLogs by remember { mutableStateOf<List<IntruderLogRecord>>(emptyList()) }
    var importedItemReminder by remember { mutableStateOf<String?>(null) }
    var itemToExport by remember { mutableStateOf<VaultItem?>(null) }

    fun refreshData() {
        vaultIndex = vaultIndexRepository.loadIndex(slotId, session.vaultDataKey)
        if (session.slotType == SlotType.REAL) {
            intruderLogs = intruderLogRepository.loadIntruderLogs(slotId, session.vaultDataKey)
        }
    }

    LaunchedEffect(session) {
        refreshData()
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            importFileFromUri(
                context = context,
                uri = uri,
                type = VaultItemType.PHOTO,
                slotId = slotId,
                session = session,
                storage = encryptedFileStorage,
                repository = vaultIndexRepository,
                onSuccess = { title ->
                    refreshData()
                    importedItemReminder = title
                }
            )
        }
    }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            importFileFromUri(
                context = context,
                uri = uri,
                type = VaultItemType.FILE,
                slotId = slotId,
                session = session,
                storage = encryptedFileStorage,
                repository = vaultIndexRepository,
                onSuccess = { title ->
                    refreshData()
                    importedItemReminder = title
                }
            )
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("*/*")
    ) { destinationUri: Uri? ->
        val currentExportItem = itemToExport
        if (destinationUri != null && currentExportItem != null) {
            val fileBytes = encryptedFileStorage.readDecryptedFile(
                slotId = slotId,
                vaultKey = session.vaultDataKey,
                fileName = currentExportItem.encryptedFileName
            )
            if (fileBytes != null) {
                try {
                    context.contentResolver.openOutputStream(destinationUri)?.use { outputStream ->
                        outputStream.write(fileBytes)
                    }
                } catch (_: Exception) {
                    // Export error silently handled
                }
            }
            itemToExport = null
        }
    }

    fun deleteVaultItem(item: VaultItem) {
        if (item.encryptedFileName.isNotBlank()) {
            encryptedFileStorage.deleteFile(slotId, item.encryptedFileName)
        }
        val updatedItems = vaultIndex.items.filterNot { it.id == item.id }
        val updatedIndex = VaultIndex(updatedItems)
        vaultIndexRepository.saveIndex(slotId, session.vaultDataKey, updatedIndex)
        refreshData()
    }

    fun createNote(title: String, content: String) {
        val newNote = VaultItem(
            id = UUID.randomUUID().toString(),
            type = VaultItemType.NOTE,
            title = title,
            contentOrMime = content,
            encryptedFileName = "",
            originalSizeBytes = content.toByteArray(Charsets.UTF_8).size.toLong(),
            paddedSizeBytes = content.toByteArray(Charsets.UTF_8).size.toLong(),
            createdAtTimestamp = System.currentTimeMillis()
        )
        val updatedIndex = VaultIndex(vaultIndex.items + newNote)
        vaultIndexRepository.saveIndex(slotId, session.vaultDataKey, updatedIndex)
        refreshData()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "SafeSpace",
                            fontWeight = FontWeight.ExtraBold,
                            style = MaterialTheme.typography.titleLarge,
                            letterSpacing = 0.5.sp
                        )
                        Spacer(modifier = Modifier.width(12.dp))

                        // Active Vault Badge
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = if (session.slotType == SlotType.REAL)
                                MaterialTheme.colorScheme.primaryContainer
                            else
                                MaterialTheme.colorScheme.tertiaryContainer,
                            border = BorderStroke(
                                1.dp,
                                if (session.slotType == SlotType.REAL)
                                    MaterialTheme.colorScheme.primary
                                else
                                    MaterialTheme.colorScheme.tertiary
                            )
                        ) {
                            Text(
                                text = if (session.slotType == SlotType.REAL) "🔒 REAL VAULT" else "🛡️ DECOY VAULT",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (session.slotType == SlotType.REAL)
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                else
                                    MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                },
                actions = {
                    Surface(
                        onClick = onLockClick,
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                            Text("🔒", fontSize = 18.sp)
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            val tabs = if (session.slotType == SlotType.REAL) {
                listOf("Photos 🖼️", "Files 📄", "Notes 📝", "Work Profile 💼", "Intruder ⚠️", "Settings ⚙️")
            } else {
                listOf("Photos 🖼️", "Files 📄", "Notes 📝", "Work Profile 💼", "Settings ⚙️")
            }

            ScrollableTabRow(
                selectedTabIndex = selectedTabIndex,
                edgePadding = 12.dp,
                containerColor = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth()
            ) {
                tabs.forEachIndexed { index, title ->
                    Tab(
                        selected = selectedTabIndex == index,
                        onClick = { selectedTabIndex = index },
                        text = {
                            Text(
                                title,
                                fontWeight = if (selectedTabIndex == index) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 14.sp
                            )
                        }
                    )
                }
            }

            Box(modifier = Modifier.weight(1f)) {
                if (session.slotType == SlotType.REAL) {
                    when (selectedTabIndex) {
                        0 -> {
                            val photos = vaultIndex.items.filter { it.type == VaultItemType.PHOTO }
                            PhotosTab(
                                photos = photos,
                                onImportPhotoClick = { photoPickerLauncher.launch("image/*") },
                                onLoadPhotoBytes = { item ->
                                    encryptedFileStorage.readDecryptedFile(slotId, session.vaultDataKey, item.encryptedFileName)
                                },
                                onExportPhotoClick = { item ->
                                    itemToExport = item
                                    exportLauncher.launch(item.title)
                                },
                                onDeletePhotoClick = { item -> deleteVaultItem(item) }
                            )
                        }
                        1 -> {
                            val files = vaultIndex.items.filter { it.type == VaultItemType.FILE }
                            FilesTab(
                                files = files,
                                onImportFileClick = { filePickerLauncher.launch(arrayOf("*/*")) },
                                onExportFileClick = { item ->
                                    itemToExport = item
                                    exportLauncher.launch(item.title)
                                },
                                onDeleteFileClick = { item -> deleteVaultItem(item) }
                            )
                        }
                        2 -> {
                            val notes = vaultIndex.items.filter { it.type == VaultItemType.NOTE }
                            NotesTab(
                                notes = notes,
                                onCreateNote = { title, content -> createNote(title, content) },
                                onDeleteNote = { item -> deleteVaultItem(item) }
                            )
                        }
                        3 -> {
                            WorkProfileScreen()
                        }
                        4 -> {
                            IntruderLogScreen(
                                records = intruderLogs,
                                onClearLogsClick = {
                                    intruderLogRepository.clearIntruderLogs(slotId, session.vaultDataKey)
                                    refreshData()
                                }
                            )
                        }
                        5 -> {
                            SettingsScreen(
                                onChangePins = onChangePins,
                                onResetVault = onResetVault
                            )
                        }
                    }
                } else {
                    // DECOY VAULT MODE
                    when (selectedTabIndex) {
                        0 -> {
                            val photos = vaultIndex.items.filter { it.type == VaultItemType.PHOTO }
                            PhotosTab(
                                photos = photos,
                                onImportPhotoClick = { photoPickerLauncher.launch("image/*") },
                                onLoadPhotoBytes = { item ->
                                    encryptedFileStorage.readDecryptedFile(slotId, session.vaultDataKey, item.encryptedFileName)
                                },
                                onExportPhotoClick = { item ->
                                    itemToExport = item
                                    exportLauncher.launch(item.title)
                                },
                                onDeletePhotoClick = { item -> deleteVaultItem(item) }
                            )
                        }
                        1 -> {
                            val files = vaultIndex.items.filter { it.type == VaultItemType.FILE }
                            FilesTab(
                                files = files,
                                onImportFileClick = { filePickerLauncher.launch(arrayOf("*/*")) },
                                onExportFileClick = { item ->
                                    itemToExport = item
                                    exportLauncher.launch(item.title)
                                },
                                onDeleteFileClick = { item -> deleteVaultItem(item) }
                            )
                        }
                        2 -> {
                            val notes = vaultIndex.items.filter { it.type == VaultItemType.NOTE }
                            NotesTab(
                                notes = notes,
                                onCreateNote = { title, content -> createNote(title, content) },
                                onDeleteNote = { item -> deleteVaultItem(item) }
                            )
                        }
                        3 -> {
                            WorkProfileScreen()
                        }
                        4 -> {
                            SettingsScreen(
                                onChangePins = onChangePins,
                                onResetVault = onResetVault
                            )
                        }
                    }
                }
            }
        }
    }

    if (importedItemReminder != null) {
        ImportReminderDialog(
            itemName = importedItemReminder!!,
            onDismiss = { importedItemReminder = null }
        )
    }
}

private fun importFileFromUri(
    context: Context,
    uri: Uri,
    type: VaultItemType,
    slotId: String,
    session: UnlockedVaultSession,
    storage: EncryptedFileStorage,
    repository: VaultIndexRepository,
    onSuccess: (String) -> Unit
) {
    try {
        val contentResolver = context.contentResolver
        val inputStream = contentResolver.openInputStream(uri) ?: return
        val rawBytes = inputStream.use { it.readBytes() }

        var fileName = "imported_file_${System.currentTimeMillis()}"
        val mimeType = contentResolver.getType(uri) ?: "application/octet-stream"

        contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (nameIndex != -1) {
                    fileName = cursor.getString(nameIndex)
                }
            }
        }

        val fileResult = storage.writeEncryptedFile(slotId, session.vaultDataKey, rawBytes)

        val newItem = VaultItem(
            id = UUID.randomUUID().toString(),
            type = type,
            title = fileName,
            contentOrMime = mimeType,
            encryptedFileName = fileResult.fileName,
            originalSizeBytes = fileResult.originalSize,
            paddedSizeBytes = fileResult.paddedSize,
            createdAtTimestamp = System.currentTimeMillis()
        )

        val currentIndex = repository.loadIndex(slotId, session.vaultDataKey)
        val updatedIndex = VaultIndex(currentIndex.items + newItem)
        repository.saveIndex(slotId, session.vaultDataKey, updatedIndex)

        onSuccess(fileName)
    } catch (_: Exception) {
        // Handle import failure gracefully
    }
}
