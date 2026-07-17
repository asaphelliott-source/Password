package com.example.ui.screens

import androidx.compose.ui.graphics.Color
import com.example.ui.theme.GreenSuccess
import com.example.ui.theme.RedDanger
import com.example.ui.theme.YellowWarning
import java.security.SecureRandom

object PasswordHelper {

    enum class Strength(val label: String, val color: Color, val progress: Float) {
        VERY_WEAK("Very Weak", RedDanger, 0.2f),
        WEAK("Weak", RedDanger, 0.4f),
        MEDIUM("Medium", YellowWarning, 0.6f),
        STRONG("Strong", GreenSuccess, 0.8f),
        VERY_STRONG("Very Strong", GreenSuccess, 1.0f)
    }

    // Estimate password strength based on length and entropy
    fun estimateStrength(password: String): Strength {
        if (password.isEmpty()) return Strength.VERY_WEAK
        
        var score = 0
        val length = password.length

        if (length >= 16) score += 3
        else if (length >= 12) score += 2
        else if (length >= 8) score += 1

        val hasLower = password.any { it.isLowerCase() }
        val hasUpper = password.any { it.isUpperCase() }
        val hasDigit = password.any { it.isDigit() }
        val hasSpecial = password.any { !it.isLetterOrDigit() }

        if (hasLower) score += 1
        if (hasUpper) score += 1
        if (hasDigit) score += 1
        if (hasSpecial) score += 1

        return when {
            score <= 2 -> Strength.VERY_WEAK
            score == 3 -> Strength.WEAK
            score <= 5 -> Strength.MEDIUM
            score == 6 -> Strength.STRONG
            else -> Strength.VERY_STRONG
        }
    }

    // Generate secure randomized password
    fun generatePassword(
        length: Int,
        includeUpper: Boolean,
        includeLower: Boolean,
        includeDigits: Boolean,
        includeSymbols: Boolean
    ): String {
        // Exclude ambiguous characters: I, l, 1, o, O, 0
        val upperPool = "ABCDEFGHJKLMNPQRSTUVWXYZ"
        val lowerPool = "abcdefghijkmnopqrstuvwxyz"
        val digitPool = "23456789"
        val symbolPool = "!@#$%^&*()_+-=[]{}|;:,.<>?"

        val poolBuilder = StringBuilder()
        val guaranteedChars = mutableListOf<Char>()
        val random = SecureRandom()

        if (includeUpper) {
            poolBuilder.append(upperPool)
            guaranteedChars.add(upperPool[random.nextInt(upperPool.length)])
        }
        if (includeLower) {
            poolBuilder.append(lowerPool)
            guaranteedChars.add(lowerPool[random.nextInt(lowerPool.length)])
        }
        if (includeDigits) {
            poolBuilder.append(digitPool)
            guaranteedChars.add(digitPool[random.nextInt(digitPool.length)])
        }
        if (includeSymbols) {
            poolBuilder.append(symbolPool)
            guaranteedChars.add(symbolPool[random.nextInt(symbolPool.length)])
        }

        val pool = poolBuilder.toString()
        if (pool.isEmpty()) return ""

        val result = StringBuilder()
        // Add the guaranteed characters to satisfy constraints
        result.append(guaranteedChars.joinToString(""))

        // Fill the rest of the password
        val remainingLength = length - guaranteedChars.size
        for (i in 0 until remainingLength) {
            result.append(pool[random.nextInt(pool.length)])
        }

        // Shuffle characters for extra randomness
        val shuffledList = result.toList().shuffled(random)
        return shuffledList.joinToString("")
    }
}
