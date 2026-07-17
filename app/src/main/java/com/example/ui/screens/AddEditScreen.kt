package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Notes
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Title
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.PasswordEntry
import com.example.ui.theme.GoldAccent

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddEditScreen(
    entry: PasswordEntry?, // Null means we are adding a brand new entry
    categories: List<String>,
    onBack: () -> Unit,
    onSave: (PasswordEntry) -> Unit,
    onAddNewCategory: (String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var website by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Social") }
    var isFavorite by remember { mutableStateOf(false) }

    var passwordVisible by remember { mutableStateOf(false) }
    var categoryExpanded by remember { mutableStateOf(false) }
    var newCategoryName by remember { mutableStateOf("") }
    var showAddCategoryField by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    // Estimate Password Strength Live
    val strength = remember(password) { PasswordHelper.estimateStrength(password) }

    LaunchedEffect(entry) {
        if (entry != null) {
            title = entry.title
            website = entry.website
            username = entry.username
            password = entry.password
            email = entry.email
            notes = entry.notes
            category = entry.category
            isFavorite = entry.isFavorite
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (entry == null) "Add Password" else "Edit Password") },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("add_edit_back_button")) {
                        Icon(imageVector = Icons.AutoMirrored.Default.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            if (title.isBlank()) {
                                errorMessage = "Title cannot be empty."
                            } else if (password.isBlank()) {
                                errorMessage = "Password cannot be empty."
                            } else {
                                val savedEntry = PasswordEntry(
                                    id = entry?.id ?: 0,
                                    title = title.trim(),
                                    website = website.trim(),
                                    username = username.trim(),
                                    password = password,
                                    email = email.trim(),
                                    notes = notes.trim(),
                                    category = category,
                                    isFavorite = isFavorite,
                                    dateCreated = entry?.dateCreated ?: System.currentTimeMillis(),
                                    dateModified = System.currentTimeMillis()
                                )
                                onSave(savedEntry)
                            }
                        },
                        modifier = Modifier.testTag("add_edit_save_button")
                    ) {
                        Icon(imageVector = Icons.Default.Check, contentDescription = "Save Entry", tint = MaterialTheme.colorScheme.primary)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (errorMessage != null) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = errorMessage!!,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(12.dp),
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // Title Field
            OutlinedTextField(
                value = title,
                onValueChange = { title = it; errorMessage = null },
                label = { Text("Title (e.g. Google, Work, Bank)") },
                leadingIcon = { Icon(Icons.Default.Title, contentDescription = null) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("entry_title_input")
            )

            // Category Dropdown Selection
            Box(modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = category,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Category") },
                    leadingIcon = { Icon(Icons.Default.Folder, contentDescription = null) },
                    trailingIcon = {
                        IconButton(onClick = { categoryExpanded = true }) {
                            Icon(Icons.Default.ArrowDropDown, contentDescription = "Dropdown")
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { categoryExpanded = true }
                        .testTag("entry_category_spinner")
                )

                DropdownMenu(
                    expanded = categoryExpanded,
                    onDismissRequest = { categoryExpanded = false },
                    modifier = Modifier.fillMaxWidth(0.9f)
                ) {
                    categories.forEach { cat ->
                        DropdownMenuItem(
                            text = { Text(cat) },
                            onClick = {
                                category = cat
                                categoryExpanded = false
                                showAddCategoryField = false
                            }
                        )
                    }
                    DropdownMenuItem(
                        text = { Text("+ Add Custom Category") },
                        onClick = {
                            categoryExpanded = false
                            showAddCategoryField = true
                        }
                    )
                }
            }

            // Custom Category Entry Field
            if (showAddCategoryField) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = newCategoryName,
                            onValueChange = { newCategoryName = it },
                            label = { Text("New Category") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("custom_category_input")
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        IconButton(
                            onClick = {
                                if (newCategoryName.isNotBlank()) {
                                    val trimmed = newCategoryName.trim()
                                    onAddNewCategory(trimmed)
                                    category = trimmed
                                    newCategoryName = ""
                                    showAddCategoryField = false
                                }
                            },
                            modifier = Modifier.testTag("save_custom_category_button")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = "Add Custom Category", tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }

            // Website Field
            OutlinedTextField(
                value = website,
                onValueChange = { website = it },
                label = { Text("Website (URL)") },
                leadingIcon = { Icon(Icons.Default.Language, contentDescription = null) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("entry_website_input")
            )

            // Username Field
            OutlinedTextField(
                value = username,
                onValueChange = { username = it },
                label = { Text("Username") },
                leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("entry_username_input")
            )

            // Email Field
            OutlinedTextField(
                value = email,
                onValueChange = { email = it },
                label = { Text("Email Address") },
                leadingIcon = { Icon(Icons.Default.Email, contentDescription = null) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("entry_email_input")
            )

            // Password Field with Embedded Quick Generator!
            Column(modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it; errorMessage = null },
                    label = { Text("Password") },
                    leadingIcon = {
                        IconButton(
                            onClick = {
                                // One-click secure quick generator: 16 chars with uppercase, lowercase, numbers, and symbols
                                password = PasswordHelper.generatePassword(16, true, true, true, true)
                                errorMessage = null
                            },
                            modifier = Modifier.testTag("quick_generate_button")
                        ) {
                            Icon(Icons.Default.Autorenew, contentDescription = "Quick Generate Password", tint = MaterialTheme.colorScheme.primary)
                        }
                    },
                    trailingIcon = {
                        IconButton(onClick = { passwordVisible = !passwordVisible }) {
                            Icon(
                                imageVector = if (passwordVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                contentDescription = if (passwordVisible) "Hide password" else "Show password"
                            )
                        }
                    },
                    visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("entry_password_input")
                )

                // Live Strength Meter
                if (password.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Password Strength", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                                Text(strength.label, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = strength.color)
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            LinearProgressIndicator(
                                progress = { strength.progress },
                                color = strength.color,
                                trackColor = Color.Gray.copy(alpha = 0.3f),
                                modifier = Modifier.fillMaxWidth().height(6.dp).background(Color.Transparent, RoundedCornerShape(3.dp))
                            )
                        }
                    }
                }
            }

            // Favorite Toggle
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (isFavorite) Icons.Filled.Star else Icons.Outlined.StarBorder,
                        contentDescription = "Favorite Icon",
                        tint = if (isFavorite) GoldAccent else Color.Gray,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text("Add to Favorites", fontWeight = FontWeight.SemiBold)
                }
                Switch(
                    checked = isFavorite,
                    onCheckedChange = { isFavorite = it },
                    modifier = Modifier.testTag("entry_favorite_switch")
                )
            }

            // Notes Field
            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Notes & Security Questions") },
                leadingIcon = { Icon(Icons.Default.Notes, contentDescription = null) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(120.dp)
                    .testTag("entry_notes_input")
            )

            // Submit Button
            Button(
                onClick = {
                    if (title.isBlank()) {
                        errorMessage = "Title cannot be empty."
                    } else if (password.isBlank()) {
                        errorMessage = "Password cannot be empty."
                    } else {
                        val savedEntry = PasswordEntry(
                            id = entry?.id ?: 0,
                            title = title.trim(),
                            website = website.trim(),
                            username = username.trim(),
                            password = password,
                            email = email.trim(),
                            notes = notes.trim(),
                            category = category,
                            isFavorite = isFavorite,
                            dateCreated = entry?.dateCreated ?: System.currentTimeMillis(),
                            dateModified = System.currentTimeMillis()
                        )
                        onSave(savedEntry)
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("save_entry_button")
            ) {
                Text(
                    text = if (entry == null) "Create Password Entry" else "Update Password Entry",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.height(30.dp))
        }
    }
}
