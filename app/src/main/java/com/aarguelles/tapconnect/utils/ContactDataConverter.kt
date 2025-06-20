package com.aarguelles.tapconnect.utils

import com.aarguelles.tapconnect.model.Contact
import com.google.gson.Gson

class ContactDataConverter {
    private val gson = Gson()

    fun contactToJson(contact: Contact): String {
        return gson.toJson(contact)
    }

    fun jsonToContact(json: String): Contact {
        return gson.fromJson(json, Contact::class.java)
    }
}