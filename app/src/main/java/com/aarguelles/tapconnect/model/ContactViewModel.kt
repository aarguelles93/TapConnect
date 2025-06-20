package com.aarguelles.tapconnect.model

import android.app.Application
import android.content.Context
import android.content.IntentFilter
import android.nfc.NfcAdapter
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.aarguelles.tapconnect.repository.ContactRepository
import com.aarguelles.tapconnect.NfcStatusReceiver
import com.aarguelles.tapconnect.utils.checkContactPermission
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class ContactViewModel(application: Application) : AndroidViewModel(application) {
    private val TAG = "ContactViewModel"

    private val _nfcAvailable = MutableStateFlow(false)
    val nfcAvailable: StateFlow<Boolean> = _nfcAvailable

    private val _nfcEnabled = MutableStateFlow(false)
    val nfcEnabled: StateFlow<Boolean> = _nfcEnabled

    private val _userContact = MutableStateFlow<Contact?>(null)
    val userContact: StateFlow<Contact?> = _userContact

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading

    private var nfcReceiver: NfcStatusReceiver? = null

    private val repository = ContactRepository(
        getApplication<Application>().applicationContext.contentResolver,
        getApplication<Application>().getSharedPreferences("tapconnect_prefs", Context.MODE_PRIVATE),
        getApplication<Application>().applicationContext
    )

    private val _isInShareMode = MutableStateFlow(false)
    val isInShareMode: StateFlow<Boolean> = _isInShareMode

    private val _shareStatus = MutableStateFlow("")
    val shareStatus: StateFlow<String> = _shareStatus

    init {
        checkNfcStatus()

        val hasPermission = checkContactPermission(getApplication())
        Log.d(TAG, "Contact permission check result: $hasPermission")

        if (hasPermission) {
            loadUserContact()
        } else {
            Log.d(TAG, "No contact permission, skipping contact load")
        }
        registerNfcReceiver()
    }

    fun loadUserContact() {
        viewModelScope.launch {
            _isLoading.value = true
            try {
                val contact = repository.getUserContact() // Now suspend function
                Log.d(TAG, "Repository returned contact: ${contact?.name ?: "null"}")
                _userContact.value = contact
            } catch (e: Exception) {
                Log.e(TAG, "Error loading user contact: ${e.message}", e)
                _userContact.value = null
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun updateUserContact(contact: Contact) {
        viewModelScope.launch {
            try {
                repository.saveUserContact(contact) // Suspend function
                _userContact.value = contact
                Log.d(TAG, "Current contact in ViewModel: ${_userContact.value}")
            } catch (e: Exception) {
                Log.e(TAG, "Error saving user contact: ${e.message}", e)
            }
        }
    }

    fun checkNfcStatus() {
        val adapter = NfcAdapter.getDefaultAdapter(
            getApplication<Application>().applicationContext
        )
        _nfcAvailable.value = adapter != null
        _nfcEnabled.value = adapter?.isEnabled == true
    }

    private fun registerNfcReceiver() {
        nfcReceiver = NfcStatusReceiver { isEnabled ->
            _nfcEnabled.value = isEnabled
        }

        val filter = IntentFilter(NfcAdapter.ACTION_ADAPTER_STATE_CHANGED)
        try {
            getApplication<Application>().registerReceiver(nfcReceiver, filter)
        } catch (e: Exception) {
            // Handle registration error
        }
    }

    override fun onCleared() {
        super.onCleared()
        nfcReceiver?.let {
            try {
                getApplication<Application>().unregisterReceiver(it)
            } catch (e: Exception) {
                // Handle unregistration error
            }
        }
    }

    fun enableShareMode() {
        _isInShareMode.value = true
        _shareStatus.value = "Ready to share - bring your phone near another device"
        Log.d(TAG, "Share mode enabled: ${_isInShareMode.value}")
    }

    fun disableShareMode() {
        _isInShareMode.value = false
        _shareStatus.value = ""
        Log.d(TAG, "Share mode disabled: ${_isInShareMode.value}")
    }

    fun setShareStatus(status: String) {
        _shareStatus.value = status
    }

    // Check if device should act as sender or receiver
    fun shouldActAsSender(): Boolean {
        val result = _isInShareMode.value
        Log.d(TAG, "shouldActAsSender() returning: $result")
        return result
    }
}