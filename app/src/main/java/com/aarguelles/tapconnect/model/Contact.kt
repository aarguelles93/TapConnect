package com.aarguelles.tapconnect.model

data class Contact(
    val id: String = "",
    val name: String,
    val phone: String? = null,
    val email: String? = null,
    val whatsapp: String? = null,
    val instagram: String? = null,
    val timestamp: Long = System.currentTimeMillis(),
    val isFromFallback: Boolean = false
)