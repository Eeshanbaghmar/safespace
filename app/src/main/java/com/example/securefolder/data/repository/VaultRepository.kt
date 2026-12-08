package com.example.securefolder.data.repository

import android.content.Context
import com.example.securefolder.domain.model.DualVaultConfig
import com.google.gson.Gson
import java.io.File

class VaultRepository(private val context: Context) {

    private val gson = Gson()
    private val vaultDirectory: File
        get() = File(context.filesDir, "vault").apply { if (!exists()) mkdirs() }

    private val configFile: File
        get() = File(vaultDirectory, "slots.json")

    fun isVaultSetup(): Boolean {
        return configFile.exists() && configFile.length() > 0
    }

    fun saveDualVaultConfig(config: DualVaultConfig) {
        val json = gson.toJson(config)
        configFile.writeText(json, Charsets.UTF_8)
    }

    fun getDualVaultConfig(): DualVaultConfig? {
        if (!isVaultSetup()) return null
        return try {
            val json = configFile.readText(Charsets.UTF_8)
            gson.fromJson(json, DualVaultConfig::class.java)
        } catch (e: Exception) {
            null
        }
    }

    fun resetVault() {
        if (configFile.exists()) {
            configFile.delete()
        }
    }
}
