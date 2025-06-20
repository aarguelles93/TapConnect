package com.aarguelles.tapconnect.database.entities

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.aarguelles.tapconnect.model.Contact

@Entity(tableName = "contacts")
data class ContactEntity(
    @PrimaryKey
    val id: String,
    val name: String,
    val phone: String? = null,
    val email: String? = null,
    val whatsapp: String? = null,
    val instagram: String? = null,
    val timestamp: Long = System.currentTimeMillis(),
    val isFromFallback: Boolean = false,
    val isUserContact: Boolean = false  // To distinguish user's own contact
) {
    // Convert to Contact model
    fun toContact(): Contact {
        return Contact(
            id = id,
            name = name,
            phone = phone,
            email = email,
            whatsapp = whatsapp,
            instagram = instagram,
            timestamp = timestamp,
            isFromFallback = isFromFallback
        )
    }

    companion object {
        // Convert from Contact model
        fun fromContact(contact: Contact, isUserContact: Boolean = false): ContactEntity {
            return ContactEntity(
                id = contact.id,
                name = contact.name,
                phone = contact.phone,
                email = contact.email,
                whatsapp = contact.whatsapp,
                instagram = contact.instagram,
                timestamp = contact.timestamp,
                isFromFallback = contact.isFromFallback,
                isUserContact = isUserContact
            )
        }
    }
}