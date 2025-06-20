package com.aarguelles.tapconnect.database.entities

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.aarguelles.tapconnect.model.Contact

@Entity(tableName = "contact_history")
data class ContactHistoryEntity(
    @PrimaryKey(autoGenerate = true)
    val historyId: Long = 0,
    val contactId: String,
    val name: String,
    val phone: String? = null,
    val email: String? = null,
    val whatsapp: String? = null,
    val instagram: String? = null,
    val receivedTimestamp: Long = System.currentTimeMillis(),
    val shareMethod: String = "NFC"  // Could be "NFC", "QR", etc.
) {
    // Convert to Contact model
    fun toContact(): Contact {
        return Contact(
            id = contactId,
            name = name,
            phone = phone,
            email = email,
            whatsapp = whatsapp,
            instagram = instagram,
            timestamp = receivedTimestamp,
            isFromFallback = false
        )
    }

    companion object {
        // Convert from Contact model
        fun fromContact(contact: Contact, shareMethod: String = "NFC"): ContactHistoryEntity {
            return ContactHistoryEntity(
                contactId = contact.id,
                name = contact.name,
                phone = contact.phone,
                email = contact.email,
                whatsapp = contact.whatsapp,
                instagram = contact.instagram,
                receivedTimestamp = contact.timestamp,
                shareMethod = shareMethod
            )
        }
    }
}