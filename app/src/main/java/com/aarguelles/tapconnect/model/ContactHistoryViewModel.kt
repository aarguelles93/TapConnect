package com.aarguelles.tapconnect.model

import android.app.Application
import android.content.Context
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.aarguelles.tapconnect.repository.ContactRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class ContactHistoryViewModel(application: Application) : AndroidViewModel(application) {
    private val TAG = "ContactHistoryViewModel"

    private val repository = ContactRepository(
        application.applicationContext.contentResolver,
        application.getSharedPreferences("tapconnect_prefs", Context.MODE_PRIVATE),
        application.applicationContext
    )

    private val _contactHistory = MutableStateFlow<List<Contact>>(emptyList())
    val contactHistory: StateFlow<List<Contact>> = _contactHistory

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading

    fun loadHistory() {
        viewModelScope.launch {
            _isLoading.value = true
            try {
                val history = repository.getContactHistory() // Now suspend function
                _contactHistory.value = history
                Log.d(TAG, "Loaded ${history.size} contacts from history")
            } catch (e: Exception) {
                Log.e(TAG, "Error loading history: ${e.message}", e)
                _contactHistory.value = emptyList()
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun addToHistory(contact: Contact) {
        viewModelScope.launch {
            try {
                repository.addToHistory(contact) // Suspend function
                loadHistory() // Refresh the list
                Log.d(TAG, "Contact added to history and list refreshed")
            } catch (e: Exception) {
                Log.e(TAG, "Error adding to history: ${e.message}", e)
            }
        }
    }

    fun removeFromHistory(contact: Contact) {
        viewModelScope.launch {
            try {
                // Remove from UI
                val currentHistory = _contactHistory.value.toMutableList()
                currentHistory.remove(contact)
                _contactHistory.value = currentHistory

                // Save updated history to database
                repository.saveHistory(currentHistory) // suspend function
                Log.d(TAG, "Contact removed from history")
            } catch (e: Exception) {
                Log.e(TAG, "Error removing from history: ${e.message}", e)
                // Reload to ensure consistency
                loadHistory()
            }
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            try {
                _contactHistory.value = emptyList()
                repository.clearHistory() // suspend function
                Log.d(TAG, "All contact history cleared")
            } catch (e: Exception) {
                Log.e(TAG, "Error clearing history: ${e.message}", e)
            }
        }
    }
}