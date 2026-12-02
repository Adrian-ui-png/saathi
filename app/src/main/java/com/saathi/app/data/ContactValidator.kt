package com.saathi.app.data

import com.saathi.app.model.CloseContact

object ContactValidator {

    fun validateName(name: String): String? {
        val trimmed = name.trim()
        return when {
            trimmed.isEmpty() -> "Please enter the contact's full name."
            trimmed.length < 2 -> "Name must be at least 2 characters."
            trimmed.none { it.isLetter() } -> "Please enter a valid name with letters."
            else -> null
        }
    }

    fun validatePhone(phone: String): String? {
        val cleaned = sanitizeForSms(phone)
        val digitsOnly = cleaned.filter { it.isDigit() }
        return when {
            phone.isBlank() -> "Please enter a phone number."
            cleaned.isEmpty() -> "Phone number contains invalid characters."
            digitsOnly.length < 10 -> "Please enter a valid 10-digit phone number."
            digitsOnly.length > 15 -> "Phone number is too long."
            else -> null
        }
    }

    fun sanitizeForSms(phone: String): String {
        val trimmed = phone.trim()
        if (trimmed.isEmpty()) return ""
        val sb = StringBuilder()
        trimmed.forEachIndexed { index, ch ->
            when {
                ch == '+' && index == 0 -> sb.append(ch)
                ch.isDigit() -> sb.append(ch)
                ch in charArrayOf(' ', '-', '(', ')') -> Unit
                else -> return ""
            }
        }
        val result = sb.toString()
        val digitsCount = result.count { it.isDigit() }
        return if (digitsCount in 7..15) result else ""
    }

    fun normalizePhoneKey(phone: String): String {
        val digits = phone.filter { it.isDigit() }
        return when {
            digits.length >= 10 -> digits.takeLast(10)
            else -> digits
        }
    }

    fun isDuplicatePhone(
        phone: String,
        existingContacts: List<CloseContact>,
        editingContactId: String? = null
    ): Boolean {
        val candidateKey = normalizePhoneKey(phone)
        if (candidateKey.isEmpty()) return false
        return existingContacts.any { contact ->
            contact.id != editingContactId &&
                normalizePhoneKey(contact.phone) == candidateKey
        }
    }
}
