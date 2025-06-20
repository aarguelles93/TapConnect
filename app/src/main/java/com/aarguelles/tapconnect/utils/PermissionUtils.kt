package com.aarguelles.tapconnect.utils

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.util.Log
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.aarguelles.tapconnect.Constants

fun checkContactPermission(context: Context): Boolean {
    val result = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.READ_CONTACTS
    ) == PackageManager.PERMISSION_GRANTED

    Log.d("PermissionUtils", "READ_CONTACTS permission check: $result")
    return result
}

fun checkPhoneStatePermission(context: Context): Boolean {
    val result = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.READ_PHONE_STATE
    ) == PackageManager.PERMISSION_GRANTED

    Log.d("PermissionUtils", "READ_PHONE_STATE permission check: $result")
    return result
}

fun checkWriteContactsPermission(context: Context): Boolean {
    return ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.WRITE_CONTACTS
    ) == PackageManager.PERMISSION_GRANTED
}

fun requestContactPermission(context: Context) {
    if (context is Activity) {
        ActivityCompat.requestPermissions(
            context,
            arrayOf(Manifest.permission.READ_CONTACTS),
            Constants.CONTACT_PERMISSION_REQUEST_CODE
        )
    }
}

fun requestWriteContactsPermission(context: Context) {
    if (context is Activity) {
        ActivityCompat.requestPermissions(
            context,
            arrayOf(Manifest.permission.WRITE_CONTACTS),
            Constants.WRITE_CONTACTS_PERMISSION_REQUEST_CODE
        )
    }
}