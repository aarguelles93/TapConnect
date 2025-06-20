package com.aarguelles.tapconnect.model

import android.app.Application
import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class SettingsViewModel(application: Application) : AndroidViewModel(application) {
    private val TAG = "SettingsViewModel"
    private val sharedPreferences: SharedPreferences = application.getSharedPreferences(
        "tapconnect_settings", Context.MODE_PRIVATE
    )

    private val defaultPreferences = mapOf(
        "phone" to true,
        "email" to true,
        "whatsapp" to false,
        "instagram" to false
    )

    private val _sharePreferences = MutableStateFlow<Map<String, Boolean>>(defaultPreferences)
    val sharePreferences: StateFlow<Map<String, Boolean>> = _sharePreferences

    init {
        // Load actual preferences immediately
        loadPreferencesSync()
    }

    private fun loadPreferencesSync() {
        Log.d(TAG, "Loading sharing preferences synchronously...")
        val preferences = mutableMapOf<String, Boolean>()
        defaultPreferences.forEach { (key, defaultValue) ->
            val value = sharedPreferences.getBoolean(key, defaultValue)
            preferences[key] = value
            Log.d(TAG, "Loaded preference: $key = $value")
        }
        _sharePreferences.value = preferences
        Log.d(TAG, "All preferences loaded synchronously: $preferences")
    }

    fun loadPreferences() {
        Log.d(TAG, "Loading sharing preferences...")
        viewModelScope.launch {
            val preferences = mutableMapOf<String, Boolean>()
            defaultPreferences.forEach { (key, defaultValue) ->
                val value = sharedPreferences.getBoolean(key, defaultValue)
                preferences[key] = value
                Log.d(TAG, "Loaded preference: $key = $value")
            }
            _sharePreferences.value = preferences
            Log.d(TAG, "All preferences loaded: $preferences")
        }
    }

    fun updatePreference(key: String, value: Boolean) {
        Log.d(TAG, "⚡ Updating preference: $key = $value")

        // Update SharedPreferences immediately (synchronous)
        sharedPreferences.edit()
            .putBoolean(key, value)
            .commit()

        // Update StateFlow immediately
        val currentPreferences = _sharePreferences.value.toMutableMap()
        currentPreferences[key] = value
        _sharePreferences.value = currentPreferences

        // Verify the update worked
        val verifyValue = sharedPreferences.getBoolean(key, !value)
        Log.d(TAG, "Preference verified: $key = $verifyValue (expected: $value)")
        Log.d(TAG, "New StateFlow: ${_sharePreferences.value}")

        if (verifyValue != value) {
            Log.e(TAG, "PREFERENCE UPDATE FAILED! Stored: $verifyValue, Expected: $value")
        }
    }

    fun getFilteredContact(originalContact: Contact): Contact {
        val prefs = _sharePreferences.value

        val filtered = originalContact.copy(
            phone = if (prefs["phone"] == true) originalContact.phone else null,
            email = if (prefs["email"] == true) originalContact.email else null,
            whatsapp = if (prefs["whatsapp"] == true) originalContact.whatsapp else null,
            instagram = if (prefs["instagram"] == true) originalContact.instagram else null
        )

        return filtered
    }
}