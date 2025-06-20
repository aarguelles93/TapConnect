package com.aarguelles.tapconnect.nfc

import android.app.Activity
import android.app.PendingIntent
import android.content.Intent
import android.content.IntentFilter
import android.nfc.NdefMessage
import android.nfc.NdefRecord
import android.nfc.NfcAdapter
import android.nfc.Tag
import android.nfc.tech.Ndef
import android.nfc.tech.NdefFormatable
import android.util.Log
import com.aarguelles.tapconnect.model.Contact
import com.aarguelles.tapconnect.utils.ContactDataConverter
import java.nio.charset.StandardCharsets

class NfcManager(private val activity: Activity) {
    private var nfcAdapter: NfcAdapter? = null
    private var pendingIntent: PendingIntent? = null
    private var intentFilters: Array<IntentFilter>? = null
    private var techLists: Array<Array<String>>? = null
    private val dataConverter = ContactDataConverter()
    private val TAG = "NfcManager"

    // Callbacks
    var onContactReceived: ((Contact) -> Unit)? = null
    var onNfcError: ((String) -> Unit)? = null
    var onContactSent: (() -> Unit)? = null

    // Role-based state
    private var isInShareMode = false
    private var contactToShare: Contact? = null

    init {
        initializeNfc()
    }

    private fun initializeNfc() {
        Log.d(TAG, "Initializing NFC")
        nfcAdapter = NfcAdapter.getDefaultAdapter(activity)

        if (nfcAdapter == null) {
            Log.e(TAG, "NFC is not available on this device")
            onNfcError?.invoke("NFC is not available on this device")
            return
        }

        val intent = Intent(activity, activity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        pendingIntent = PendingIntent.getActivity(
            activity, 0, intent,
            PendingIntent.FLAG_MUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        // Intent filters for receiving
        val ndefDetected = IntentFilter(NfcAdapter.ACTION_NDEF_DISCOVERED).apply {
            addDataType("application/vnd.tapconnect.contact")
        }
        val tagDetected = IntentFilter(NfcAdapter.ACTION_TAG_DISCOVERED)
        val techDetected = IntentFilter(NfcAdapter.ACTION_TECH_DISCOVERED)

        intentFilters = arrayOf(ndefDetected, tagDetected, techDetected)
        techLists = arrayOf(
            arrayOf(Ndef::class.java.name),
            arrayOf(NdefFormatable::class.java.name)
        )

        Log.d(TAG, "NFC initialization complete")
    }

    fun enableForegroundDispatch() {
        Log.d(TAG, "Enabling NFC - Mode: ${if (isInShareMode) "SHARE" else "RECEIVE"}")

        if (isInShareMode) {
            // Share mode: Use reader mode to actively scan for other phones
            enableReaderMode()
        } else {
            // Receive mode: Use foreground dispatch to receive data
            nfcAdapter?.enableForegroundDispatch(
                activity,
                pendingIntent,
                intentFilters,
                techLists
            )
            Log.d(TAG, "Foreground dispatch enabled for receiving")
        }
    }

    fun disableForegroundDispatch() {
        Log.d(TAG, "📴 Disabling NFC")
        try {
            nfcAdapter?.disableForegroundDispatch(activity)
            nfcAdapter?.disableReaderMode(activity)
            Log.d(TAG, "NFC disabled")
        } catch (e: Exception) {
            Log.e(TAG, "Error disabling NFC: ${e.message}")
        }
    }

    private fun enableReaderMode() {
        Log.d(TAG, "Enabling reader mode for phone-to-phone sharing")

        val flags = NfcAdapter.FLAG_READER_NFC_A or
                NfcAdapter.FLAG_READER_NFC_B or
                NfcAdapter.FLAG_READER_SKIP_NDEF_CHECK

        val callback = NfcAdapter.ReaderCallback { tag ->
            Log.d(TAG, "🏷Reader mode detected tag")
            handleTagInReaderMode(tag)
        }

        nfcAdapter?.enableReaderMode(activity, callback, flags, null)
        Log.d(TAG, "Reader mode enabled")
    }

    private fun handleTagInReaderMode(tag: Tag) {
        contactToShare?.let { contact ->
            Log.d(TAG, "Attempting to send contact: ${contact.name}")
            if (sendContactToDevice(tag, contact)) {
                Log.d(TAG, "Contact sent successfully in reader mode")
                activity.runOnUiThread {
                    onContactSent?.invoke()
                }
            } else {
                Log.e(TAG, "Failed to send contact in reader mode")
                activity.runOnUiThread {
                    onNfcError?.invoke("Failed to send contact")
                }
            }
        } ?: run {
            Log.e(TAG, "No contact to share")
        }
    }

    private fun sendContactToDevice(tag: Tag, contact: Contact): Boolean {
        Log.d(TAG, "sendContactToDevice called for: ${contact.name}")

        // Try raw ISO-DEP communication first (for phones)
        val isoDep = android.nfc.tech.IsoDep.get(tag)
        if (isoDep != null) {
            Log.d(TAG, "Detected phone - trying raw communication")
            return sendContactViaIsoDep(isoDep, contact)
        }

        // Fallback to NDEF for actual NFC tags
        return try {
            Log.d(TAG, "Trying NDEF communication for tag")
            val contactJson = dataConverter.contactToJson(contact)
            val ndefRecord = createContactNdefRecord(contactJson)
            val ndefMessage = NdefMessage(arrayOf(ndefRecord))

            val ndef = Ndef.get(tag)
            if (ndef != null) {
                Log.d(TAG, "Found NDEF tag, writing contact")
                ndef.connect()
                if (ndef.isWritable && ndef.maxSize >= ndefMessage.byteArrayLength) {
                    ndef.writeNdefMessage(ndefMessage)
                    ndef.close()
                    Log.d(TAG, "Successfully wrote contact via NDEF")
                    true
                } else {
                    ndef.close()
                    Log.e(TAG, "NDEF tag not writable or too small")
                    false
                }
            } else {
                val ndefFormatable = NdefFormatable.get(tag)
                if (ndefFormatable != null) {
                    Log.d(TAG, "Found formatable tag, formatting and writing")
                    ndefFormatable.connect()
                    ndefFormatable.format(ndefMessage)
                    ndefFormatable.close()
                    Log.d(TAG, "Successfully formatted and wrote contact")
                    true
                } else {
                    Log.e(TAG, "Tag is not NDEF compatible")
                    false
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error writing to tag: ${e.message}")
            false
        }
    }

    private fun sendContactViaIsoDep(isoDep: android.nfc.tech.IsoDep, contact: Contact): Boolean {
        Log.d(TAG, "sendContactViaIsoDep called")
        Log.d(TAG, "Contact to send - Name: ${contact.name}, Phone: ${contact.phone}, Email: ${contact.email}, WhatsApp: ${contact.whatsapp}, Instagram: ${contact.instagram}")

        return try {
            isoDep.connect()
            Log.d(TAG, "IsoDep connected, max length: ${isoDep.maxTransceiveLength}")

            // Step 1: Select our app
            val selectApp = byteArrayOf(
                0x00.toByte(), 0xA4.toByte(), 0x04.toByte(), 0x00.toByte(),
                0x08.toByte(), // Length
                0x54.toByte(), 0x41.toByte(), 0x50.toByte(), 0x43.toByte(), // "TAPC"
                0x4F.toByte(), 0x4E.toByte(), 0x4E.toByte(), 0x45.toByte()  // "ONNE"
            )

            Log.d(TAG, "Selecting app...")
            val selectResponse = isoDep.transceive(selectApp)
            Log.d(TAG, "Select response: ${selectResponse.joinToString { "%02x".format(it) }}")

            // Check success (90 00)
            if (selectResponse.size < 2 ||
                selectResponse[selectResponse.size - 2] != 0x90.toByte() ||
                selectResponse[selectResponse.size - 1] != 0x00.toByte()) {
                Log.e(TAG, "App selection failed")
                isoDep.close()
                return false
            }

            // Step 2: Send contact data
            val contactJson = dataConverter.contactToJson(contact)
            Log.d(TAG, "Contact JSON being sent: $contactJson")
            val contactBytes = contactJson.toByteArray(Charsets.UTF_8)

            val dataCommand = ByteArray(5 + contactBytes.size)
            dataCommand[0] = 0x80.toByte() // CLA
            dataCommand[1] = 0x01.toByte() // INS
            dataCommand[2] = 0x00.toByte() // P1
            dataCommand[3] = 0x00.toByte() // P2
            dataCommand[4] = contactBytes.size.toByte() // Lc
            System.arraycopy(contactBytes, 0, dataCommand, 5, contactBytes.size)

            Log.d(TAG, "Sending contact data (${contactBytes.size} bytes)")
            val dataResponse = isoDep.transceive(dataCommand)
            Log.d(TAG, "Data response: ${dataResponse.joinToString { "%02x".format(it) }}")

            val success = dataResponse.size >= 2 &&
                    dataResponse[dataResponse.size - 2] == 0x90.toByte() &&
                    dataResponse[dataResponse.size - 1] == 0x00.toByte()

            isoDep.close()

            if (success) {
                Log.d(TAG, "Contact sent successfully!")
                true
            } else {
                Log.e(TAG, "Data transfer failed")
                false
            }

        } catch (e: Exception) {
            Log.e(TAG, "IsoDep communication failed: ${e.message}")
            try { isoDep.close() } catch (_: Exception) {}
            false
        }
    }

    fun setShareMode(enabled: Boolean, contact: Contact? = null) {
        Log.d(TAG, "Setting share mode: $enabled, contact: ${contact?.name}")

        val wasInShareMode = isInShareMode
        isInShareMode = enabled
        contactToShare = contact

        // If mode changed and NFC was already enabled, restart with new mode
        if (wasInShareMode != enabled) {
            Log.d(TAG, "Mode changed, restarting NFC...")
            try {
                disableForegroundDispatch()
                enableForegroundDispatch()
            } catch (e: Exception) {
                Log.e(TAG, "Error switching NFC mode: ${e.message}")
            }
        }
        Log.d(TAG, "Share mode set: $enabled")
    }

    fun handleIntent(intent: Intent?) {
        Log.d(TAG, "handleIntent called with action: ${intent?.action}")

        // Only handle intents in receive mode
        if (isInShareMode) {
            Log.d(TAG, "In share mode, ignoring intent")
            return
        }

        when (intent?.action) {
            NfcAdapter.ACTION_NDEF_DISCOVERED -> {
                Log.d(TAG, "NDEF discovered")
                handleNdefIntent(intent)
            }
            NfcAdapter.ACTION_TAG_DISCOVERED,
            NfcAdapter.ACTION_TECH_DISCOVERED -> {
                intent.getParcelableExtra<Tag>(NfcAdapter.EXTRA_TAG)?.let { tag ->
                    Log.d(TAG, "Tag discovered, reading contact")
                    readContactFromTag(tag)
                }
            }
        }
    }

    private fun handleNdefIntent(intent: Intent) {
        Log.d(TAG, "handleNdefIntent called")
        try {
            val rawMessages = intent.getParcelableArrayExtra(NfcAdapter.EXTRA_NDEF_MESSAGES)
            rawMessages?.forEach { rawMessage ->
                val ndefMessage = rawMessage as NdefMessage
                ndefMessage.records.forEach { record ->
                    val recordType = String(record.type)
                    Log.d(TAG, "Found NDEF record type: $recordType")

                    if (record.type.contentEquals("application/vnd.tapconnect.contact".toByteArray())) {
                        val contactJson = String(record.payload, StandardCharsets.UTF_8)
                        Log.d(TAG, "Found TapConnect contact: $contactJson")
                        val contact = dataConverter.jsonToContact(contactJson)
                        Log.d(TAG, "Parsed contact: ${contact.name}")
                        onContactReceived?.invoke(contact)
                        return
                    }
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error processing NDEF intent: ${e.message}")
        }
    }

    private fun readContactFromTag(tag: Tag) {
        Log.d(TAG, "readContactFromTag called")
        try {
            val ndef = Ndef.get(tag)
            ndef?.let {
                Log.d(TAG, "NDEF tag found, connecting...")
                it.connect()
                val ndefMessage = it.ndefMessage
                if (ndefMessage != null && ndefMessage.records.isNotEmpty()) {
                    Log.d(TAG, "NDEF message found with ${ndefMessage.records.size} records")
                    for (record in ndefMessage.records) {
                        val recordType = String(record.type)
                        Log.d(TAG, "Processing record type: $recordType")
                        if (record.type.contentEquals("application/vnd.tapconnect.contact".toByteArray())) {
                            val contactJson = String(record.payload, StandardCharsets.UTF_8)
                            Log.d(TAG, "Found TapConnect contact: $contactJson")
                            val contact = dataConverter.jsonToContact(contactJson)
                            Log.d(TAG, "Parsed contact: ${contact.name}")
                            onContactReceived?.invoke(contact)
                            break
                        }
                    }
                } else {
                    Log.d(TAG, "No NDEF message found or empty")
                }
                it.close()
            } ?: run {
                Log.d(TAG, "No NDEF support on this tag")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error reading contact: ${e.message}")
        }
    }

    private fun createContactNdefRecord(contactJson: String): NdefRecord {
        val mimeType = "application/vnd.tapconnect.contact"
        val mimeBytes = mimeType.toByteArray(StandardCharsets.US_ASCII)
        val dataBytes = contactJson.toByteArray(StandardCharsets.UTF_8)

        return NdefRecord(
            NdefRecord.TNF_MIME_MEDIA,
            mimeBytes,
            ByteArray(0),
            dataBytes
        )
    }

    // Legacy methods for compatibility
    fun enableBeam(contact: Contact) {
        Log.d(TAG, "enableBeam called - setting up for sharing")
        setShareMode(false, contact)
    }

    fun disableBeam() {
        Log.d(TAG, "disableBeam called")
        setShareMode(false, null)
    }
}