package com.example

import android.content.Context
import android.os.Bundle
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.ViewModelProvider
import com.example.data.PasswordEntry
import com.example.ui.VaultViewModel
import com.example.ui.VaultViewModelFactory
import com.example.ui.screens.AddEditScreen
import com.example.ui.screens.GeneratorScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LoginScreen
import com.example.ui.screens.PasswordDetailScreen
import com.example.ui.screens.SetupScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.MyApplicationTheme

sealed class Screen {
    object Setup : Screen()
    object Login : Screen()
    object Main : Screen()
    data class Detail(val entryId: Int) : Screen()
    data class AddEdit(val entryId: Int?) : Screen()
}

enum class MainTab {
    VAULT,
    GENERATOR,
    SETTINGS
}

class MainActivity : FragmentActivity() {

    private lateinit var viewModel: VaultViewModel

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Manual Dependency Injection using Lazy App Container
        val app = application as PasswordApp
        val factory = VaultViewModelFactory(app, app.repository)
        viewModel = ViewModelProvider(this, factory)[VaultViewModel::class.java]

        setContent {
            val themeSetting by viewModel.themeSetting.collectAsState()
            val isDarkTheme = when (themeSetting) {
                "dark" -> true
                "light" -> false
                else -> isSystemInDarkTheme()
            }

            MyApplicationTheme(darkTheme = isDarkTheme) {
                val isFirstLaunch by viewModel.isFirstLaunch.collectAsState()
                val isUnlocked by viewModel.isUnlocked.collectAsState()

                // State-driven secure backstack navigation machine
                val screenStack = remember { mutableStateListOf<Screen>() }

                // Manage baseline setup and login states automatically
                LaunchedEffect(isFirstLaunch, isUnlocked) {
                    screenStack.clear()
                    when {
                        isFirstLaunch -> screenStack.add(Screen.Setup)
                        !isUnlocked -> screenStack.add(Screen.Login)
                        else -> screenStack.add(Screen.Main)
                    }
                }

                if (screenStack.isNotEmpty()) {
                    val currentScreen = screenStack.last()

                    // Intercept hardware back gesture safely
                    BackHandler(enabled = screenStack.size > 1) {
                        screenStack.removeAt(screenStack.size - 1)
                    }

                    Scaffold(
                        modifier = Modifier.fillMaxSize()
                    ) { innerPadding ->
                        AnimatedContent(
                            targetState = currentScreen,
                            transitionSpec = {
                                fadeIn() togetherWith fadeOut()
                            },
                            modifier = Modifier.padding(innerPadding),
                            label = "screen_transitions"
                        ) { targetScreen ->
                            when (targetScreen) {
                                is Screen.Setup -> {
                                    SetupScreen(
                                        onSetupComplete = { password ->
                                            viewModel.setupMasterPassword(password)
                                        }
                                    )
                                }
                                is Screen.Login -> {
                                    val isBiometricEnabled by viewModel.isBiometricEnabled.collectAsState()
                                    LoginScreen(
                                        isBiometricEnabled = isBiometricEnabled,
                                        onUnlock = { password ->
                                            viewModel.unlockVault(password)
                                        },
                                        onBiometricUnlock = {
                                            triggerBiometricPrompt {
                                                val unlocked = viewModel.unlockWithBiometrics()
                                                if (!unlocked) {
                                                    Toast.makeText(this@MainActivity, "Biometric unlock failed. Enter password.", Toast.LENGTH_SHORT).show()
                                                }
                                            }
                                        }
                                    )
                                }
                                is Screen.Main -> {
                                    MainContainer(
                                        viewModel = viewModel,
                                        onAddClick = {
                                            screenStack.add(Screen.AddEdit(null))
                                        },
                                        onEntryClick = { id ->
                                            screenStack.add(Screen.Detail(id))
                                        }
                                    )
                                }
                                is Screen.Detail -> {
                                    val entries by viewModel.filteredEntries.collectAsState()
                                    val entry = entries.find { it.id == targetScreen.entryId }
                                    if (entry != null) {
                                        PasswordDetailScreen(
                                            entry = entry,
                                            onBack = { screenStack.removeLast() },
                                            onEdit = { id ->
                                                screenStack.add(Screen.AddEdit(id))
                                            },
                                            onDelete = { id ->
                                                viewModel.deleteEntry(id)
                                                screenStack.removeLast()
                                            },
                                            onCopy = { text, label ->
                                                viewModel.copyToClipboard(this@MainActivity, text, label)
                                            },
                                            onToggleFavorite = { updatedEntry ->
                                                viewModel.saveEntry(updatedEntry.copy(isFavorite = !updatedEntry.isFavorite))
                                            }
                                        )
                                    } else {
                                        screenStack.removeLast()
                                    }
                                }
                                is Screen.AddEdit -> {
                                    val entries by viewModel.filteredEntries.collectAsState()
                                    val entry = targetScreen.entryId?.let { id -> entries.find { it.id == id } }
                                    val categories by viewModel.allCategories.collectAsState()

                                    AddEditScreen(
                                        entry = entry,
                                        categories = categories,
                                        onBack = { screenStack.removeLast() },
                                        onSave = { updatedEntry ->
                                            viewModel.saveEntry(updatedEntry)
                                            screenStack.removeLast()
                                        },
                                        onAddNewCategory = { name ->
                                            viewModel.addCategory(name)
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Intercept hardware and screen interactions globally for auto-locking
    override fun onUserInteraction() {
        super.onUserInteraction()
        if (::viewModel.isInitialized) {
            viewModel.recordActivity()
        }
    }

    // Trigger standard native biometric prompt
    private fun triggerBiometricPrompt(onSuccess: () -> Unit) {
        val biometricManager = BiometricManager.from(this)
        val canAuthenticate = biometricManager.canAuthenticate(
            BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.DEVICE_CREDENTIAL
        )

        if (canAuthenticate == BiometricManager.BIOMETRIC_SUCCESS) {
            val executor = ContextCompat.getMainExecutor(this)
            val biometricPrompt = BiometricPrompt(this, executor,
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                        super.onAuthenticationSucceeded(result)
                        onSuccess()
                    }
                })

            val promptInfo = BiometricPrompt.PromptInfo.Builder()
                .setTitle("Unlock Vault")
                .setSubtitle("Confirm biometrics to unlock")
                .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.DEVICE_CREDENTIAL)
                .build()

            biometricPrompt.authenticate(promptInfo)
        }
    }
}

@Composable
fun MainContainer(
    viewModel: VaultViewModel,
    onAddClick: () -> Unit,
    onEntryClick: (Int) -> Unit
) {
    var selectedTab by remember { mutableStateOf(MainTab.VAULT) }

    Scaffold(
        bottomBar = {
            NavigationBar(
                modifier = Modifier.navigationBarsPadding()
            ) {
                NavigationBarItem(
                    selected = selectedTab == MainTab.VAULT,
                    onClick = { selectedTab = MainTab.VAULT },
                    icon = { Icon(Icons.Default.LockOpen, contentDescription = "Vault") },
                    label = { Text("Vault") }
                )
                NavigationBarItem(
                    selected = selectedTab == MainTab.GENERATOR,
                    onClick = { selectedTab = MainTab.GENERATOR },
                    icon = { Icon(Icons.Default.Autorenew, contentDescription = "Generator") },
                    label = { Text("Generator") }
                )
                NavigationBarItem(
                    selected = selectedTab == MainTab.SETTINGS,
                    onClick = { selectedTab = MainTab.SETTINGS },
                    icon = { Icon(Icons.Default.Settings, contentDescription = "Settings") },
                    label = { Text("Settings") }
                )
            }
        }
    ) { innerPadding ->
        Box(modifier = Modifier.padding(innerPadding)) {
            when (selectedTab) {
                MainTab.VAULT -> {
                    val entries by viewModel.filteredEntries.collectAsState()
                    val categories by viewModel.allCategories.collectAsState()
                    val selectedCategory by viewModel.selectedCategory.collectAsState()
                    val searchQuery by viewModel.searchQuery.collectAsState()

                    HomeScreen(
                        entries = entries,
                        categories = categories,
                        selectedCategory = selectedCategory,
                        searchQuery = searchQuery,
                        onSearchChange = { viewModel.setSearchQuery(it) },
                        onCategorySelect = { viewModel.setSelectedCategory(it) },
                        onAddClick = onAddClick,
                        onEntryClick = onEntryClick,
                        onSettingsClick = { selectedTab = MainTab.SETTINGS },
                        onLockClick = { viewModel.lockVault() },
                        onToggleFavorite = { entry ->
                            viewModel.saveEntry(entry.copy(isFavorite = !entry.isFavorite))
                        }
                    )
                }
                MainTab.GENERATOR -> {
                    val context = androidx.compose.ui.platform.LocalContext.current
                    GeneratorScreen(
                        onBack = { selectedTab = MainTab.VAULT },
                        onCopy = { text ->
                            viewModel.copyToClipboard(context, text, "Generated Password")
                        }
                    )
                }
                MainTab.SETTINGS -> {
                    val themeSetting by viewModel.themeSetting.collectAsState()
                    val isBiometricEnabled by viewModel.isBiometricEnabled.collectAsState()
                    val autoLockMin by viewModel.autoLockDurationMin.collectAsState()

                    val changeMasterPasswordHandler: suspend (String, String) -> Boolean = { old, new ->
                        viewModel.changeMasterPassword(old, new)
                    }
                    val exportBackupHandler: suspend (String) -> String? = { pwd ->
                        viewModel.exportBackup(pwd)
                    }
                    val importBackupHandler: suspend (String, String) -> Boolean = { pwd, payload ->
                        viewModel.importBackup(pwd, payload)
                    }

                    SettingsScreen(
                        currentTheme = themeSetting,
                        isBiometricEnabled = isBiometricEnabled,
                        currentAutoLockMin = autoLockMin,
                        onThemeChange = { viewModel.setThemeSetting(it) },
                        onBiometricToggle = { viewModel.setBiometricEnabled(it) },
                        onAutoLockChange = { viewModel.setAutoLockDuration(it) },
                        onBack = { selectedTab = MainTab.VAULT },
                        onChangeMasterPassword = changeMasterPasswordHandler,
                        onExportBackup = exportBackupHandler,
                        onImportBackup = importBackupHandler
                    )
                }
            }
        }
    }
}
