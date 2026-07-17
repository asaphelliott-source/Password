package com.example.ui

import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.PasswordApp
import com.example.data.CryptoHelper
import com.example.data.PasswordEntry
import com.example.data.VaultRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

class VaultViewModel(
    application: Application,
    private val repository: VaultRepository
) : AndroidViewModel(application) {

    private val sharedPrefs: SharedPreferences = application.getSharedPreferences(
        "password_vault_prefs", Context.MODE_PRIVATE
    )

    private val KEY_ALIAS = "BiometricMasterKey"

    // Authentication States
    private val _isFirstLaunch = MutableStateFlow(true)
    val isFirstLaunch: StateFlow<Boolean> = _isFirstLaunch.asStateFlow()

    private val _isUnlocked = MutableStateFlow(false)
    val isUnlocked: StateFlow<Boolean> = _isUnlocked.asStateFlow()

    // Clipboard tracking job to auto-clear
    private var clipboardClearJob: Job? = null

    // Search and Category UI States
    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedCategory = MutableStateFlow<String?>(null)
    val selectedCategory: StateFlow<String?> = _selectedCategory.asStateFlow()

    // Preferences & Settings
    private val _isBiometricEnabled = MutableStateFlow(false)
    val isBiometricEnabled: StateFlow<Boolean> = _isBiometricEnabled.asStateFlow()

    private val _autoLockDurationMin = MutableStateFlow(1)
    val autoLockDurationMin: StateFlow<Int> = _autoLockDurationMin.asStateFlow()

    private val _themeSetting = MutableStateFlow("dark") // default to gorgeous dark mode
    val themeSetting: StateFlow<String> = _themeSetting.asStateFlow()

    // Last user interaction tracking for inactivity lock
    private val _lastActivityTime = MutableStateFlow(System.currentTimeMillis())

    // Memory cache of master password when unlocked, used to update biometric storage
    private var tempMasterPassword = ""

    // Expose all categories reactively
    val allCategories: StateFlow<List<String>> = repository.allCategories
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), listOf("Social", "Banking", "Shopping", "Email", "Work", "School", "Games"))

    // Reactive filtering of passwords by search query and category
    val filteredEntries: StateFlow<List<PasswordEntry>> = combine(
        repository.allEntries,
        _searchQuery,
        _selectedCategory
    ) { entries, query, category ->
        val filtered = if (query.isBlank()) {
            entries
        } else {
            entries.filter { entry ->
                entry.title.contains(query, ignoreCase = true) ||
                entry.website.contains(query, ignoreCase = true) ||
                entry.username.contains(query, ignoreCase = true) ||
                entry.category.contains(query, ignoreCase = true) ||
                entry.notes.contains(query, ignoreCase = true) ||
                entry.email.contains(query, ignoreCase = true)
            }
        }
        if (category == null) filtered else filtered.filter { it.category == category }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        // Load initial states from SharedPreferences
        val salt = sharedPrefs.getString("salt_base64", null)
        val verification = sharedPrefs.getString("verification_payload_base64", null)
        _isFirstLaunch.value = salt == null || verification == null

        _isBiometricEnabled.value = sharedPrefs.getBoolean("is_biometric_enabled", false)
        _autoLockDurationMin.value = sharedPrefs.getInt("auto_lock_duration_min", 1)
        _themeSetting.value = sharedPrefs.getString("theme_setting", "dark") ?: "dark"

        // Inactivity lock monitor loop
        viewModelScope.launch {
            while (true) {
                delay(10000) // check every 10 seconds
                if (_isUnlocked.value && _autoLockDurationMin.value > 0) {
                    val inactiveDurationMs = System.currentTimeMillis() - _lastActivityTime.value
                    val limitMs = _autoLockDurationMin.value * 60 * 1000L
                    if (inactiveDurationMs >= limitMs) {
                        lockVault()
                        Log.d("VaultViewModel", "Vault auto-locked due to inactivity.")
                    }
                }
            }
        }
    }

    // Record user activity to postpone auto-lock
    fun recordActivity() {
        _lastActivityTime.value = System.currentTimeMillis()
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
        recordActivity()
    }

    fun setSelectedCategory(category: String?) {
        _selectedCategory.value = category
        recordActivity()
    }

    // Create master password on first launch
    fun setupMasterPassword(password: String): Boolean {
        if (password.length < 4) return false
        try {
            val salt = CryptoHelper.generateSalt()
            val derivedKey = CryptoHelper.deriveKey(password, salt)
            
            // Encrypt constant string to act as verification token
            val verification = CryptoHelper.encrypt("vault_unlocked", derivedKey)

            sharedPrefs.edit()
                .putString("salt_base64", Base64.encodeToString(salt, Base64.NO_WRAP))
                .putString("verification_payload_base64", verification)
                .apply()

            repository.setSecretKey(derivedKey)
            tempMasterPassword = password
            _isUnlocked.value = true
            _isFirstLaunch.value = false
            recordActivity()
            return true
        } catch (e: Exception) {
            e.printStackTrace()
            return false
        }
    }

    // Unlock vault with master password
    fun unlockVault(password: String): Boolean {
        val saltBase64 = sharedPrefs.getString("salt_base64", null) ?: return false
        val verificationBase64 = sharedPrefs.getString("verification_payload_base64", null) ?: return false

        try {
            val salt = Base64.decode(saltBase64, Base64.NO_WRAP)
            val derivedKey = CryptoHelper.deriveKey(password, salt)

            val decrypted = CryptoHelper.decrypt(verificationBase64, derivedKey)
            if (decrypted == "vault_unlocked") {
                repository.setSecretKey(derivedKey)
                tempMasterPassword = password
                _isUnlocked.value = true
                recordActivity()
                
                // If biometric is enabled, ensure we update biometric master password storage
                if (_isBiometricEnabled.value) {
                    saveMasterPasswordForBiometrics(password)
                }
                return true
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return false
    }

    // Lock the vault, clearing keys and cached password from memory
    fun lockVault() {
        repository.setSecretKey(null)
        tempMasterPassword = ""
        _isUnlocked.value = false
    }

    // Change master password
    suspend fun changeMasterPassword(oldPassword: String, newPassword: String): Boolean {
        val saltBase64 = sharedPrefs.getString("salt_base64", null) ?: return false
        val verificationBase64 = sharedPrefs.getString("verification_payload_base64", null) ?: return false

        try {
            val oldSalt = Base64.decode(saltBase64, Base64.NO_WRAP)
            val oldKey = CryptoHelper.deriveKey(oldPassword, oldSalt)

            val decrypted = CryptoHelper.decrypt(verificationBase64, oldKey)
            if (decrypted != "vault_unlocked") return false

            // 1. Temporarily load and decrypt all database entries using old key
            val currentEntries = filteredEntries.value // already decrypted because we are unlocked

            // 2. Generate new salt and key
            val newSalt = CryptoHelper.generateSalt()
            val newKey = CryptoHelper.deriveKey(newPassword, newSalt)
            val newVerification = CryptoHelper.encrypt("vault_unlocked", newKey)

            // 3. Update database entries with new encryption
            // Note: repository.setSecretKey must temporarily hold the newKey to re-encrypt
            repository.setSecretKey(newKey)
            currentEntries.forEach { entry ->
                repository.insertEntry(entry)
            }

            // 4. Save new verification and salt
            sharedPrefs.edit()
                .putString("salt_base64", Base64.encodeToString(newSalt, Base64.NO_WRAP))
                .putString("verification_payload_base64", newVerification)
                .apply()

            tempMasterPassword = newPassword
            if (_isBiometricEnabled.value) {
                saveMasterPasswordForBiometrics(newPassword)
            }
            recordActivity()
            return true
        } catch (e: Exception) {
            e.printStackTrace()
            // Restore old key in repository just in case
            val oldSalt = Base64.decode(saltBase64, Base64.NO_WRAP)
            val oldKey = CryptoHelper.deriveKey(oldPassword, oldSalt)
            repository.setSecretKey(oldKey)
            return false
        }
    }

    // Toggle biometrics
    fun setBiometricEnabled(enabled: Boolean) {
        _isBiometricEnabled.value = enabled
        sharedPrefs.edit().putBoolean("is_biometric_enabled", enabled).apply()
        if (enabled && tempMasterPassword.isNotEmpty()) {
            saveMasterPasswordForBiometrics(tempMasterPassword)
        } else if (!enabled) {
            sharedPrefs.edit().remove("biometric_encrypted_key").apply()
        }
        recordActivity()
    }

    // Set auto lock timer
    fun setAutoLockDuration(minutes: Int) {
        _autoLockDurationMin.value = minutes
        sharedPrefs.edit().putInt("auto_lock_duration_min", minutes).apply()
        recordActivity()
    }

    // Set UI Theme
    fun setThemeSetting(theme: String) {
        _themeSetting.value = theme
        sharedPrefs.edit().putString("theme_setting", theme).apply()
        recordActivity()
    }

    // Clipboard helper with 30s auto-clear
    fun copyToClipboard(context: Context, text: String, label: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clip = ClipData.newPlainText(label, text)
        clipboard.setPrimaryClip(clip)
        recordActivity()

        // Cancel previous clear job
        clipboardClearJob?.cancel()

        // Schedule new clear job after 30 seconds
        clipboardClearJob = viewModelScope.launch {
            delay(30000)
            val primary = clipboard.primaryClip
            if (primary != null && primary.itemCount > 0 && primary.getItemAt(0).text == text) {
                clipboard.setPrimaryClip(ClipData.newPlainText("", ""))
            }
        }
    }

    // CRUD operations for entries
    fun saveEntry(entry: PasswordEntry) {
        viewModelScope.launch {
            repository.insertEntry(entry)
            recordActivity()
        }
    }

    fun deleteEntry(id: Int) {
        viewModelScope.launch {
            repository.deleteEntry(id)
            recordActivity()
        }
    }

    // Custom Categories management
    fun addCategory(name: String) {
        viewModelScope.launch {
            repository.insertCategory(name)
            recordActivity()
        }
    }

    fun deleteCategory(name: String) {
        viewModelScope.launch {
            repository.deleteCategory(name)
            recordActivity()
        }
    }

    // Biometric Security implementation using Keystore
    private fun saveMasterPasswordForBiometrics(password: String) {
        try {
            val encrypted = encryptWithKeystore(password)
            sharedPrefs.edit().putString("biometric_encrypted_key", encrypted).apply()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun unlockWithBiometrics(): Boolean {
        val encrypted = sharedPrefs.getString("biometric_encrypted_key", null) ?: return false
        try {
            val decryptedPassword = decryptWithKeystore(encrypted)
            if (decryptedPassword.isNotEmpty()) {
                return unlockVault(decryptedPassword)
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return false
    }

    // Export Backup helper
    suspend fun exportBackup(password: String): String? {
        recordActivity()
        return try {
            val entries = repository.allEntries.stateIn(viewModelScope).value
            repository.exportBackup(password, entries)
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    // Import Backup helper
    suspend fun importBackup(password: String, backupString: String): Boolean {
        recordActivity()
        return try {
            val imported = repository.importBackup(password, backupString)
            imported.forEach { entry ->
                repository.insertEntry(entry)
            }
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    // Standard Android Keystore integration for Biometrics encryption/decryption
    private fun encryptWithKeystore(plainText: String): String {
        val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        if (!keyStore.containsAlias(KEY_ALIAS)) {
            val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
            keyGenerator.init(
                KeyGenParameterSpec.Builder(KEY_ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .build()
            )
            keyGenerator.generateKey()
        }
        val key = keyStore.getKey(KEY_ALIAS, null)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key)
        val iv = cipher.iv
        val cipherText = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
        
        val combined = ByteArray(iv.size + cipherText.size)
        System.arraycopy(iv, 0, combined, 0, iv.size)
        System.arraycopy(cipherText, 0, combined, iv.size, cipherText.size)
        return Base64.encodeToString(combined, Base64.NO_WRAP)
    }

    private fun decryptWithKeystore(encryptedText: String): String {
        val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val key = keyStore.getKey(KEY_ALIAS, null) ?: return ""
        val combined = Base64.decode(encryptedText, Base64.NO_WRAP)
        if (combined.size < 12) return ""
        
        val iv = ByteArray(12)
        System.arraycopy(combined, 0, iv, 0, iv.size)
        
        val cipherText = ByteArray(combined.size - 12)
        System.arraycopy(combined, 12, cipherText, 0, cipherText.size)
        
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
        return String(cipher.doFinal(cipherText), Charsets.UTF_8)
    }
}

// Factory for ViewModel constructor injection
class VaultViewModelFactory(
    private val application: Application,
    private val repository: VaultRepository
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(VaultViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return VaultViewModel(application, repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
