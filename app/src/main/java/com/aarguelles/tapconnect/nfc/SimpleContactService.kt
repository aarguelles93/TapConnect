package com.aarguelles.tapconnect.nfc

import android.nfc.cardemulation.HostApduService
import android.os.Bundle
import android.util.Log
import com.aarguelles.tapconnect.model.Contact
import com.aarguelles.tapconnect.utils.ContactDataConverter

class SimpleContactService : HostApduService() {
    private val TAG = "SimpleContactService"

    companion object {
        // Simple custom protocol
        private val SELECT_APP = byteArrayOf(
            0x00.toByte(), 0xA4.toByte(), 0x04.toByte(), 0x00.toByte(),
            0x08.toByte(), // Length
            0x54.toByte(), 0x41.toByte(), 0x50.toByte(), 0x43.toByte(), // "TAPC"
            0x4F.toByte(), 0x4E.toByte(), 0x4E.toByte(), 0x45.toByte()  // "ONNE"
        )
        private val SUCCESS_SW = byteArrayOf(0x90.toByte(), 0x00.toByte())
        private val ERROR_SW = byteArrayOf(0x6F.toByte(), 0x00.toByte())

        private val dataConverter = ContactDataConverter()

        // Callback for received contacts
        var onContactReceived: ((Contact) -> Unit)? = null
    }

    override fun processCommandApdu(commandApdu: ByteArray?, extras: Bundle?): ByteArray {
        Log.d(TAG, "📱 HCE: Received APDU: ${commandApdu?.joinToString { "%02x".format(it) } ?: "null"}")

        if (commandApdu == null) return ERROR_SW

        return when {
            // App selection
            commandApdu.contentEquals(SELECT_APP) -> {
                Log.d(TAG, "✅ HCE: TapConnect app selected")
                SUCCESS_SW
            }

            // Data transfer command (starts with 0x80)
            commandApdu.size > 5 && commandApdu[0] == 0x80.toByte() -> {
                Log.d(TAG, "📦 HCE: Data command received")
                try {
                    val dataLength = commandApdu[4].toInt() and 0xFF
                    val contactData = commandApdu.sliceArray(5 until 5 + dataLength)
                    val contactJson = String(contactData, Charsets.UTF_8)

                    Log.d(TAG, "📋 HCE: Contact JSON: $contactJson")

                    val contact = dataConverter.jsonToContact(contactJson)
                    Log.d(TAG, "👤 HCE: Parsed contact: ${contact.name}")

                    onContactReceived?.invoke(contact)

                    SUCCESS_SW
                } catch (e: Exception) {
                    Log.e(TAG, "❌ HCE: Error processing contact: ${e.message}")
                    ERROR_SW
                }
            }

            else -> {
                Log.d(TAG, "❓ HCE: Unknown command")
                ERROR_SW
            }
        }
    }

    override fun onDeactivated(reason: Int) {
        Log.d(TAG, "💤 HCE: Service deactivated, reason: $reason")
    }
}