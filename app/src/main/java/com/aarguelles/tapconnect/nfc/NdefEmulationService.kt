package com.aarguelles.tapconnect.nfc

import android.nfc.cardemulation.HostApduService
import android.os.Bundle
import android.util.Log
import com.aarguelles.tapconnect.model.Contact
import com.aarguelles.tapconnect.utils.ContactDataConverter

class NdefEmulationService : HostApduService() {
    private val TAG = "NdefEmulationService"

    companion object {
        // NDEF Tag emulation - simplified protocol
        private val SELECT_NDEF = byteArrayOf(0x00.toByte(), 0xA4.toByte(), 0x04.toByte(), 0x00.toByte(), 0x07.toByte(), 0xD2.toByte(), 0x76.toByte(), 0x00.toByte(), 0x00.toByte(), 0x85.toByte(), 0x01.toByte(), 0x01.toByte())
        private val READ_CAPABILITY = byteArrayOf(0x00.toByte(), 0xB0.toByte(), 0x00.toByte(), 0x00.toByte(), 0x0F.toByte())
        private val SUCCESS_SW = byteArrayOf(0x90.toByte(), 0x00.toByte())
        private val ERROR_SW = byteArrayOf(0x6A.toByte(), 0x82.toByte())

        // Storage for received data
        private var receivedData = mutableListOf<Byte>()
        private val dataConverter = ContactDataConverter()

        // Callback for received contacts
        var onContactReceived: ((Contact) -> Unit)? = null
    }

    override fun processCommandApdu(commandApdu: ByteArray?, extras: Bundle?): ByteArray {
        Log.d(TAG, "Received APDU: ${commandApdu?.joinToString { "%02x".format(it) } ?: "null"}")

        if (commandApdu == null) {
            return ERROR_SW
        }

        return when {
            // NDEF app selection
            commandApdu.contentEquals(SELECT_NDEF) -> {
                Log.d(TAG, "NDEF app selected")
                SUCCESS_SW
            }

            // Capability container read
            commandApdu.contentEquals(READ_CAPABILITY) -> {
                Log.d(TAG, "Capability container requested")
                // Return a simple capability container indicating NDEF support
                byteArrayOf(
                    0x00.toByte(), 0x0F.toByte(), // CCLEN
                    0x20.toByte(), // Mapping version
                    0x00.toByte(), 0x3B.toByte(), // MLe (max read length)
                    0x00.toByte(), 0x34.toByte(), // MLc (max write length)
                    0x04.toByte(), 0x06.toByte(), // NDEF file control TLV
                    0xE1.toByte(), 0x04.toByte(), // NDEF file ID
                    0x00.toByte(), 0x32.toByte(), // NDEF file size
                    0x00.toByte(), 0x00.toByte(), // Access conditions
                    0x90.toByte(), 0x00.toByte()  // Success
                )
            }

            // NDEF file selection
            commandApdu.size >= 7 &&
                    commandApdu[0] == 0x00.toByte() && commandApdu[1] == 0xA4.toByte() &&
                    commandApdu[5] == 0xE1.toByte() && commandApdu[6] == 0x04.toByte() -> {
                Log.d(TAG, "NDEF file selected")
                SUCCESS_SW
            }

            // Write command (UPDATE BINARY)
            commandApdu.size > 5 && commandApdu[0] == 0x00.toByte() && commandApdu[1] == 0xD6.toByte() -> {
                Log.d(TAG, "Write command received")
                val dataLength = commandApdu[4].toInt() and 0xFF
                val writeData = commandApdu.sliceArray(5 until 5 + dataLength)

                // Accumulate data
                receivedData.addAll(writeData.toList())
                Log.d(TAG, "Accumulated ${receivedData.size} bytes")

                // Try to parse if we have enough data
                tryParseReceivedData()

                SUCCESS_SW
            }

            // Read command (READ BINARY)
            commandApdu.size >= 5 && commandApdu[0] == 0x00.toByte() && commandApdu[1] == 0xB0.toByte() -> {
                Log.d(TAG, "Read command received")
                // Return empty NDEF for now
                byteArrayOf(0x00.toByte(), 0x00.toByte(), 0x90.toByte(), 0x00.toByte())
            }

            else -> {
                Log.d(TAG, "Unknown command: ${commandApdu.joinToString { "%02x".format(it) }}")
                ERROR_SW
            }
        }
    }

    private fun tryParseReceivedData() {
        try {
            if (receivedData.size < 4) return

            // Skip NDEF length header (first 2 bytes) and look for our MIME type
            val dataArray = receivedData.toByteArray()
            val dataString = String(dataArray, Charsets.UTF_8)

            Log.d(TAG, "Trying to parse: $dataString")

            // Look for JSON data (simple approach)
            val jsonStart = dataString.indexOf("{")
            val jsonEnd = dataString.lastIndexOf("}")

            if (jsonStart >= 0 && jsonEnd > jsonStart) {
                val jsonData = dataString.substring(jsonStart, jsonEnd + 1)
                Log.d(TAG, "Extracted JSON: $jsonData")

                val contact = dataConverter.jsonToContact(jsonData)
                Log.d(TAG, "Successfully parsed contact: ${contact.name}")

                onContactReceived?.invoke(contact)
                receivedData.clear()
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error parsing received data: ${e.message}")
        }
    }

    override fun onDeactivated(reason: Int) {
        Log.d(TAG, "Service deactivated, reason: $reason")
        receivedData.clear()
    }
}