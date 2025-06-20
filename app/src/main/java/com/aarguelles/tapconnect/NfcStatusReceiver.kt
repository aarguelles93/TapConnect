package com.aarguelles.tapconnect

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.nfc.NfcAdapter

class NfcStatusReceiver(
    private val onNfcStateChanged: (Boolean) -> Unit
) : BroadcastReceiver() {
    override fun onReceive(context: Context?, intent: Intent?) {
        when (intent?.action) {
            NfcAdapter.ACTION_ADAPTER_STATE_CHANGED -> {
                val state = intent.getIntExtra(
                    NfcAdapter.EXTRA_ADAPTER_STATE,
                    NfcAdapter.STATE_OFF
                )
                onNfcStateChanged(state == NfcAdapter.STATE_ON)
            }
        }
    }
}