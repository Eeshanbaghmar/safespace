package com.example.securefolder.ui.home

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.font.FontWeight

@Composable
fun ImportReminderDialog(
    itemName: String,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Import Complete",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
            )
        },
        text = {
            Text(
                text = "\"$itemName\" has been securely encrypted and stored inside your SafeSpace vault.\n\nIMPORTANT: SafeSpace does not automatically delete your original unencrypted file from your device storage or gallery. Please remember to delete the original file now to ensure zero unencrypted copies remain.",
                style = MaterialTheme.typography.bodyMedium
            )
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("I Understand", fontWeight = FontWeight.Bold)
            }
        }
    )
}
