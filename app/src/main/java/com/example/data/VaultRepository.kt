package com.example.data

import android.content.Context
import android.util.Base64
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.nio.charset.StandardCharsets
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

class VaultRepository(private val passwordDao: PasswordDao) {

    // Active cryptographic key held in memory while vault is unlocked
    private val activeKey = MutableStateFlow<SecretKeySpec?>(null)

    fun setSecretKey(key: SecretKeySpec?) {
        activeKey.value = key
    }

    fun getSecretKey(): SecretKeySpec? {
        return activeKey.value
    }

    // Reactive flow of decrypted password entries, instantly cleared to empty when locked
    val allEntries: Flow<List<PasswordEntry>> = passwordDao.getAllEntries()
        .combine(activeKey) { entities, key ->
            if (key == null) {
                emptyList()
            } else {
                entities.map { entity ->
                    decryptEntity(entity, key)
                }
            }
        }

    // Flow of categories, combining built-in categories with custom ones from database
    val allCategories: Flow<List<String>> = passwordDao.getAllCategories()
        .map { entityList ->
            val list = entityList.map { it.name }.toMutableList()
            // Ensure standard categories are present if they aren't already
            val defaults = listOf("Social", "Banking", "Shopping", "Email", "Work", "School", "Games")
            defaults.forEach { d ->
                if (!list.contains(d)) {
                    list.add(d)
                }
            }
            list.sorted()
        }

    suspend fun getEntryById(id: Int): PasswordEntry? {
        val key = activeKey.value ?: return null
        val entity = passwordDao.getEntryById(id) ?: return null
        return decryptEntity(entity, key)
    }

    suspend fun insertEntry(entry: PasswordEntry): Long {
        val key = activeKey.value ?: throw IllegalStateException("Vault is locked")
        val entity = encryptEntry(entry, key)
        return passwordDao.insertEntry(entity)
    }

    suspend fun deleteEntry(id: Int) {
        passwordDao.deleteEntry(id)
    }

    suspend fun insertCategory(name: String) {
        if (name.isNotBlank()) {
            passwordDao.insertCategory(CategoryEntity(name = name.trim()))
        }
    }

    suspend fun deleteCategory(name: String) {
        passwordDao.deleteCategoryByName(name)
    }

    // Cryptographic helper to encrypt a Domain model into a Database Entity
    private fun encryptEntry(entry: PasswordEntry, key: SecretKeySpec): PasswordEntryEntity {
        return PasswordEntryEntity(
            id = entry.id,
            titleEncrypted = CryptoHelper.encrypt(entry.title, key),
            websiteEncrypted = CryptoHelper.encrypt(entry.website, key),
            usernameEncrypted = CryptoHelper.encrypt(entry.username, key),
            passwordEncrypted = CryptoHelper.encrypt(entry.password, key),
            emailEncrypted = CryptoHelper.encrypt(entry.email, key),
            notesEncrypted = CryptoHelper.encrypt(entry.notes, key),
            categoryEncrypted = CryptoHelper.encrypt(entry.category, key),
            isFavorite = entry.isFavorite,
            dateCreated = entry.dateCreated,
            dateModified = entry.dateModified
        )
    }

    // Cryptographic helper to decrypt a Database Entity into a Domain model
    private fun decryptEntity(entity: PasswordEntryEntity, key: SecretKeySpec): PasswordEntry {
        return PasswordEntry(
            id = entity.id,
            title = CryptoHelper.decrypt(entity.titleEncrypted, key),
            website = CryptoHelper.decrypt(entity.websiteEncrypted, key),
            username = CryptoHelper.decrypt(entity.usernameEncrypted, key),
            password = CryptoHelper.decrypt(entity.passwordEncrypted, key),
            email = CryptoHelper.decrypt(entity.emailEncrypted, key),
            notes = CryptoHelper.decrypt(entity.notesEncrypted, key),
            category = CryptoHelper.decrypt(entity.categoryEncrypted, key).ifEmpty { "Social" },
            isFavorite = entity.isFavorite,
            dateCreated = entity.dateCreated,
            dateModified = entity.dateModified
        )
    }

    // Export vault database entries to a single encrypted backup string
    suspend fun exportBackup(password: String, entries: List<PasswordEntry>): String {
        // 1. Serialize entries to a JSON array string
        val jsonArray = JSONArray()
        entries.forEach { entry ->
            val obj = JSONObject().apply {
                put("title", entry.title)
                put("website", entry.website)
                put("username", entry.username)
                put("password", entry.password)
                put("email", entry.email)
                put("notes", entry.notes)
                put("category", entry.category)
                put("isFavorite", entry.isFavorite)
                put("dateCreated", entry.dateCreated)
                put("dateModified", entry.dateModified)
            }
            jsonArray.put(obj)
        }
        val plainJson = jsonArray.toString()

        // 2. Derive key from password using a fresh salt
        val salt = CryptoHelper.generateSalt()
        val derivedKey = CryptoHelper.deriveKey(password, salt)

        // 3. Encrypt JSON string with AES-GCM
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        val iv = ByteArray(12)
        SecureRandom().nextBytes(iv)
        cipher.init(Cipher.ENCRYPT_MODE, derivedKey, GCMParameterSpec(128, iv))
        val encryptedBytes = cipher.doFinal(plainJson.toByteArray(StandardCharsets.UTF_8))

        // 4. Create encrypted backup JSON structure
        val backupObj = JSONObject().apply {
            put("salt", Base64.encodeToString(salt, Base64.NO_WRAP))
            put("iv", Base64.encodeToString(iv, Base64.NO_WRAP))
            put("payload", Base64.encodeToString(encryptedBytes, Base64.NO_WRAP))
        }
        return backupObj.toString()
    }

    // Import vault entries from an encrypted backup string, returning imported entries list
    suspend fun importBackup(password: String, backupString: String): List<PasswordEntry> {
        val backupObj = JSONObject(backupString)
        val salt = Base64.decode(backupObj.getString("salt"), Base64.NO_WRAP)
        val iv = Base64.decode(backupObj.getString("iv"), Base64.NO_WRAP)
        val encryptedPayload = Base64.decode(backupObj.getString("payload"), Base64.NO_WRAP)

        // Derive key using the provided password
        val derivedKey = CryptoHelper.deriveKey(password, salt)

        // Decrypt AES-GCM payload
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, derivedKey, GCMParameterSpec(128, iv))
        val decryptedBytes = cipher.doFinal(encryptedPayload)
        val plainJson = String(decryptedBytes, StandardCharsets.UTF_8)

        // Parse JSON array and map back to Domain entries
        val jsonArray = JSONArray(plainJson)
        val importedEntries = mutableListOf<PasswordEntry>()
        for (i in 0 until jsonArray.length()) {
            val obj = jsonArray.getJSONObject(i)
            importedEntries.add(
                PasswordEntry(
                    title = obj.optString("title", "Imported Entry"),
                    website = obj.optString("website", ""),
                    username = obj.optString("username", ""),
                    password = obj.optString("password", ""),
                    email = obj.optString("email", ""),
                    notes = obj.optString("notes", ""),
                    category = obj.optString("category", "Social"),
                    isFavorite = obj.optBoolean("isFavorite", false),
                    dateCreated = obj.optLong("dateCreated", System.currentTimeMillis()),
                    dateModified = obj.optLong("dateModified", System.currentTimeMillis())
                )
            )
        }
        return importedEntries
    }
}
