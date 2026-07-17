package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

// Plaintext domain model used in Compose UI and ViewModel
data class PasswordEntry(
    val id: Int = 0,
    val title: String = "",
    val website: String = "",
    val username: String = "",
    val password: String = "",
    val email: String = "",
    val notes: String = "",
    val category: String = "Social",
    val isFavorite: Boolean = false,
    val dateCreated: Long = System.currentTimeMillis(),
    val dateModified: Long = System.currentTimeMillis()
)

// Encrypted database entity stored in Room
@Entity(tableName = "password_entries")
data class PasswordEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val titleEncrypted: String = "",
    val websiteEncrypted: String = "",
    val usernameEncrypted: String = "",
    val passwordEncrypted: String = "",
    val emailEncrypted: String = "",
    val notesEncrypted: String = "",
    val categoryEncrypted: String = "",
    val isFavorite: Boolean = false,
    val dateCreated: Long = System.currentTimeMillis(),
    val dateModified: Long = System.currentTimeMillis()
)

// Database category entity for custom and built-in categories
@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val name: String = ""
)
