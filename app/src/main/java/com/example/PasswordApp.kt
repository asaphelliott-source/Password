package com.example

import android.app.Application
import com.example.data.VaultDatabase
import com.example.data.VaultRepository

class PasswordApp : Application() {
    val database by lazy { VaultDatabase.getDatabase(this) }
    val repository by lazy { VaultRepository(database.passwordDao()) }
}
