package com.aarguelles.tapconnect.repository

import android.accounts.AccountManager
import android.content.ContentResolver
import android.content.Context
import android.content.SharedPreferences
import android.database.Cursor
import android.net.Uri
import android.provider.ContactsContract
import android.telephony.TelephonyManager
import android.util.Log
import com.aarguelles.tapconnect.database.DatabaseModule
import com.aarguelles.tapconnect.database.dao.ContactDao
import com.aarguelles.tapconnect.database.dao.ContactHistoryDao
import com.aarguelles.tapconnect.database.dao.SettingsDao
import com.aarguelles.tapconnect.database.entities.ContactEntity
import com.aarguelles.tapconnect.database.entities.ContactHistoryEntity
import com.aarguelles.tapconnect.database.entities.SettingsEntity
import com.aarguelles.tapconnect.model.Contact
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class ContactRepository(
    private val contentResolver: ContentResolver,
    private val sharedPreferences: SharedPreferences? = null,
    private val context: Context? = null
) {
    private val TAG = "ContactRepository"

    // Room DAOs
    private val contactDao: ContactDao by lazy { DatabaseModule.provideContactDao(context!!) }
    private val historyDao: ContactHistoryDao by lazy { DatabaseModule.provideContactHistoryDao(context!!) }
    private val settingsDao: SettingsDao by lazy { DatabaseModule.provideSettingsDao(context!!) }

    suspend fun getUserContact(): Contact? {
        Log.d(TAG, "getUserContact() called")

        return withContext(Dispatchers.IO) {
            try {
                // Try Room database first
                val userContactEntity = contactDao.getUserContact()
                if (userContactEntity != null) {
                    Log.d(TAG, "Found user contact in Room database: ${userContactEntity.name}")
                    return@withContext userContactEntity.toContact()
                }

                // Migrate from SharedPreferences if exists
                migrateUserContactFromPrefs()?.let { contact ->
                    Log.d(TAG, "Migrated user contact from SharedPreferences to Room")
                    return@withContext contact
                }

                // Try device owner profile
                getDeviceOwnerContact()?.let { contact ->
                    Log.d(TAG, "Found device owner profile, saving to Room")
                    saveUserContact(contact)
                    return@withContext contact
                }

                // Try device info fallback
                getDeviceFallbackContact()?.let { contact ->
                    Log.d(TAG, "Built contact from device info, saving to Room")
                    saveUserContact(contact)
                    return@withContext contact
                }

                Log.d(TAG, "No contact found")
                null
            } catch (e: Exception) {
                Log.e(TAG, "Error getting user contact: ${e.message}", e)
                null
            }
        }
    }

    suspend fun saveUserContact(contact: Contact) {
        Log.d(TAG, "Saving user contact: ${contact.name}")
        withContext(Dispatchers.IO) {
            try {
                val contactEntity = ContactEntity.fromContact(contact, isUserContact = true)
                contactDao.insertContact(contactEntity)
                Log.d(TAG, "User contact saved to Room database")
            } catch (e: Exception) {
                Log.e(TAG, "Error saving user contact: ${e.message}", e)
            }
        }
    }

    suspend fun getContactHistory(): List<Contact> {
        Log.d(TAG, "Getting contact history from Room")
        return withContext(Dispatchers.IO) {
            try {
                val historyEntities = historyDao.getAllHistory()
                val contacts = historyEntities.map { it.toContact() }
                Log.d(TAG, "Retrieved ${contacts.size} contacts from history")
                contacts
            } catch (e: Exception) {
                Log.e(TAG, "Error getting contact history: ${e.message}", e)
                emptyList()
            }
        }
    }

    suspend fun addToHistory(contact: Contact) {
        Log.d(TAG, "Adding contact to history: ${contact.name}")
        withContext(Dispatchers.IO) {
            try {
                val historyEntity = ContactHistoryEntity.fromContact(contact)
                historyDao.insertHistory(historyEntity)

                // Keep only latest 50 entries
                historyDao.keepOnlyLatest(50)

                Log.d(TAG, "Contact added to history")
            } catch (e: Exception) {
                Log.e(TAG, "Error adding to history: ${e.message}", e)
            }
        }
    }

    suspend fun saveHistory(history: List<Contact>) {
        Log.d(TAG, "Saving complete history (${history.size} contacts)")
        withContext(Dispatchers.IO) {
            try {
                // Clear existing history
                historyDao.clearAllHistory()

                // Add all contacts
                history.forEach { contact ->
                    val historyEntity = ContactHistoryEntity.fromContact(contact)
                    historyDao.insertHistory(historyEntity)
                }

                Log.d(TAG, "Complete history saved")
            } catch (e: Exception) {
                Log.e(TAG, "Error saving history: ${e.message}", e)
            }
        }
    }

    suspend fun clearHistory() {
        Log.d(TAG, "🗑Clearing contact history")
        withContext(Dispatchers.IO) {
            try {
                historyDao.clearAllHistory()
                Log.d(TAG, "Contact history cleared")
            } catch (e: Exception) {
                Log.e(TAG, "Error clearing history: ${e.message}", e)
            }
        }
    }

    // Migration helper
    private suspend fun migrateUserContactFromPrefs(): Contact? {
        return try {
            val contactJson = sharedPreferences?.getString("user_contact", null)
            if (contactJson != null) {
                val gson = com.google.gson.Gson()
                val contact = gson.fromJson(contactJson, Contact::class.java)

                // Save to Room
                saveUserContact(contact)

                // Remove from SharedPreferences
                sharedPreferences?.edit()?.remove("user_contact")?.apply()

                Log.d(TAG, "Successfully migrated user contact from SharedPreferences")
                contact
            } else {
                null
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error migrating user contact: ${e.message}", e)
            null
        }
    }

    // Keep existing helper methods unchanged
    private fun getDeviceFallbackContact(): Contact? {
        Log.d(TAG, "getDeviceFallbackContact() called")
        if (context == null) return null

        var devicePhone: String? = null
        var deviceEmail: String? = null
        var userName: String? = null

        // Try to get phone number
        try {
            if (context.checkSelfPermission(android.Manifest.permission.READ_PHONE_STATE) ==
                android.content.pm.PackageManager.PERMISSION_GRANTED) {

                val telephonyManager = context.getSystemService(Context.TELEPHONY_SERVICE) as TelephonyManager

                try {
                    devicePhone = telephonyManager.line1Number
                } catch (_: Exception) {
                    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                        try {
                            devicePhone = telephonyManager.getLine1Number()
                        } catch (_: Exception) {}
                    }
                }

                if (!devicePhone.isNullOrBlank()) {
                    userName = findContactNameByPhone(devicePhone)
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error getting device phone: ${e.message}", e)
        }

        // Try to get email
        try {
            if (context.checkSelfPermission(android.Manifest.permission.GET_ACCOUNTS) ==
                android.content.pm.PackageManager.PERMISSION_GRANTED) {

                val accountManager = AccountManager.get(context)
                var accounts = accountManager.getAccountsByType("com.google")
                if (accounts.isEmpty()) accounts = accountManager.accounts

                if (accounts.isNotEmpty()) {
                    deviceEmail = accounts[0].name
                    if (userName.isNullOrBlank() && deviceEmail.contains("@")) {
                        userName = parseNameFromEmail(deviceEmail)
                    }
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error getting account email: ${e.message}", e)
        }

        return if (!userName.isNullOrBlank() || !deviceEmail.isNullOrBlank()) {
            val finalName = userName ?: parseNameFromEmail(deviceEmail ?: "User")
            Contact(
                id = "device_fallback",
                name = finalName,
                phone = devicePhone,
                email = deviceEmail,
                isFromFallback = true
            )
        } else null
    }

    private fun findContactNameByPhone(devicePhone: String): String? {
        try {
            val cleanDevicePhone = devicePhone.replace(Regex("[^\\d]"), "")
            if (cleanDevicePhone.length < 7) return null

            val projection = arrayOf(
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                ContactsContract.CommonDataKinds.Phone.NUMBER
            )

            val cursor = contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                projection,
                "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} IS NOT NULL",
                null,
                null
            )

            cursor?.use {
                while (it.moveToNext()) {
                    val contactPhone = it.getString(it.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.NUMBER))
                    val contactName = it.getString(it.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME))
                    val cleanContactPhone = contactPhone.replace(Regex("[^\\d]"), "")
                    if (cleanContactPhone == cleanDevicePhone ||
                        cleanContactPhone.endsWith(cleanDevicePhone.takeLast(10)) ||
                        cleanDevicePhone.endsWith(cleanContactPhone.takeLast(10))) {
                        return contactName
                    }
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error finding contact by phone: ${e.message}", e)
        }
        return null
    }

    private fun getContactEmail(contactId: String): String? {
        val cursor = contentResolver.query(
            ContactsContract.CommonDataKinds.Email.CONTENT_URI,
            arrayOf(ContactsContract.CommonDataKinds.Email.ADDRESS),
            "${ContactsContract.CommonDataKinds.Email.CONTACT_ID} = ?",
            arrayOf(contactId),
            null
        )
        cursor?.use {
            if (it.moveToFirst()) {
                return it.getString(it.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Email.ADDRESS))
            }
        }
        return null
    }

    private fun getDeviceOwnerContact(): Contact? {
        try {
            val dataUri = Uri.withAppendedPath(ContactsContract.Profile.CONTENT_URI, ContactsContract.Contacts.Data.CONTENT_DIRECTORY)
            val cursor = contentResolver.query(dataUri, null, null, null, null)

            cursor?.use {
                var name: String? = null
                var phone: String? = null
                var email: String? = null

                while (it.moveToNext()) {
                    when (it.getString(it.getColumnIndexOrThrow(ContactsContract.Data.MIMETYPE))) {
                        ContactsContract.CommonDataKinds.StructuredName.CONTENT_ITEM_TYPE ->
                            name = it.getString(it.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.StructuredName.DISPLAY_NAME))

                        ContactsContract.CommonDataKinds.Phone.CONTENT_ITEM_TYPE ->
                            phone = it.getString(it.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.NUMBER))

                        ContactsContract.CommonDataKinds.Email.CONTENT_ITEM_TYPE ->
                            email = it.getString(it.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Email.ADDRESS))
                    }
                }

                if (!name.isNullOrBlank()) {
                    return Contact(
                        id = "profile_user",
                        name = name,
                        phone = phone,
                        email = email,
                        isFromFallback = false
                    )
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error accessing device owner profile: ${e.message}", e)
        }
        return null
    }

    fun saveContactToDevice(contact: Contact): Boolean {
        return try {
            val operations = arrayListOf<android.content.ContentProviderOperation>()

            operations.add(
                android.content.ContentProviderOperation.newInsert(ContactsContract.RawContacts.CONTENT_URI)
                    .withValue(ContactsContract.RawContacts.ACCOUNT_TYPE, null)
                    .withValue(ContactsContract.RawContacts.ACCOUNT_NAME, null)
                    .build()
            )

            operations.add(
                android.content.ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                    .withValueBackReference(ContactsContract.Data.RAW_CONTACT_ID, 0)
                    .withValue(ContactsContract.Data.MIMETYPE, ContactsContract.CommonDataKinds.StructuredName.CONTENT_ITEM_TYPE)
                    .withValue(ContactsContract.CommonDataKinds.StructuredName.DISPLAY_NAME, contact.name)
                    .build()
            )

            contact.phone?.let {
                operations.add(
                    android.content.ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                        .withValueBackReference(ContactsContract.Data.RAW_CONTACT_ID, 0)
                        .withValue(ContactsContract.Data.MIMETYPE, ContactsContract.CommonDataKinds.Phone.CONTENT_ITEM_TYPE)
                        .withValue(ContactsContract.CommonDataKinds.Phone.NUMBER, it)
                        .withValue(ContactsContract.CommonDataKinds.Phone.TYPE, ContactsContract.CommonDataKinds.Phone.TYPE_MOBILE)
                        .build()
                )
            }

            contact.email?.let {
                operations.add(
                    android.content.ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                        .withValueBackReference(ContactsContract.Data.RAW_CONTACT_ID, 0)
                        .withValue(ContactsContract.Data.MIMETYPE, ContactsContract.CommonDataKinds.Email.CONTENT_ITEM_TYPE)
                        .withValue(ContactsContract.CommonDataKinds.Email.ADDRESS, it)
                        .withValue(ContactsContract.CommonDataKinds.Email.TYPE, ContactsContract.CommonDataKinds.Email.TYPE_HOME)
                        .build()
                )
            }

            contentResolver.applyBatch(ContactsContract.AUTHORITY, operations)
            true
        } catch (e: Exception) {
            Log.e(TAG, "Error saving contact to device: ${e.message}", e)
            false
        }
    }

    private fun parseNameFromEmail(email: String): String {
        return email.substringBefore("@")
            .replace(".", " ")
            .replace("_", " ")
            .split(" ")
            .filter { it.isNotBlank() }
            .joinToString(" ") { word -> word.lowercase().replaceFirstChar { it.uppercaseChar() } }
    }
}