package com.aarguelles.tapconnect.screen

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.aarguelles.tapconnect.R
import com.aarguelles.tapconnect.model.Contact
import com.aarguelles.tapconnect.model.ContactHistoryViewModel
import com.aarguelles.tapconnect.repository.ContactRepository
import com.aarguelles.tapconnect.utils.checkWriteContactsPermission

@Composable
fun IncomingSharePreviewScreen(
    navController: NavController,
    receivedContact: Contact?,
    onSaveContact: (Contact) -> Unit = {}
) {
    val context = LocalContext.current
    val historyViewModel: ContactHistoryViewModel = viewModel()

    var showSaveDialog by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }
    var saveError by remember { mutableStateOf<String?>(null) }

    val writeContactsPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted && receivedContact != null) {
            saveContactToDevice(receivedContact, context) { success, error ->
                isSaving = false
                if (success) {
                    historyViewModel.addToHistory(receivedContact)
                    onSaveContact(receivedContact)
                    navController.popBackStack()
                } else {
                    saveError = error
                }
            }
        } else {
            isSaving = false
            saveError = "Permission required to save contacts"
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(WindowInsets.systemBars.asPaddingValues())
            .padding(24.dp)
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_nfc_on),
            contentDescription = null,
            modifier = Modifier.size(64.dp),
            tint = MaterialTheme.colorScheme.primary
        )

        Spacer(Modifier.height(16.dp))

        Text(
            "New Contact Received",
            style = MaterialTheme.typography.headlineMedium
        )

        Spacer(Modifier.height(24.dp))

        if (receivedContact != null) {
            ContactPreviewCard(contact = receivedContact)
        } else {
            Card(
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_error),
                        contentDescription = null,
                        modifier = Modifier.size(48.dp),
                        tint = MaterialTheme.colorScheme.error
                    )

                    Spacer(Modifier.height(16.dp))

                    Text(
                        "No contact data received",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }

        Spacer(Modifier.height(32.dp))

        if (receivedContact != null) {
            Button(
                onClick = { showSaveDialog = true },
                modifier = Modifier.fillMaxWidth(),
                enabled = !isSaving
            ) {
                if (isSaving) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp
                    )
                    Spacer(Modifier.width(8.dp))
                }
                Text(if (isSaving) "Saving..." else "Save to Device Contacts")
            }

            Spacer(Modifier.height(8.dp))
        }

        OutlinedButton(
            onClick = { navController.popBackStack() },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Dismiss")
        }

        // Show error if save failed
        saveError?.let { error ->
            Spacer(Modifier.height(16.dp))
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer
                )
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_error),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onErrorContainer
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        error,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                }
            }
        }
    }

    if (showSaveDialog) {
        AlertDialog(
            onDismissRequest = { showSaveDialog = false },
            title = { Text("Save Contact") },
            text = {
                Text("Save ${receivedContact?.name} to your device contacts?")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showSaveDialog = false
                        isSaving = true
                        saveError = null

                        if (checkWriteContactsPermission(context)) {
                            receivedContact?.let { contact ->
                                saveContactToDevice(contact, context) { success, error ->
                                    isSaving = false
                                    if (success) {
                                        historyViewModel.addToHistory(contact)
                                        onSaveContact(contact)
                                        navController.popBackStack()
                                    } else {
                                        saveError = error
                                    }
                                }
                            }
                        } else {
                            writeContactsPermissionLauncher.launch(Manifest.permission.WRITE_CONTACTS)
                        }
                    }
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSaveDialog = false }) {
                    Text("Cancel")
                }
            },
            icon = {
                Icon(
                    painter = painterResource(R.drawable.ic_contacts),
                    contentDescription = null
                )
            }
        )
    }
}

@Composable
private fun ContactPreviewCard(contact: Contact) {
    Card(
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(20.dp)
        ) {
            // Header
            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_person),
                    contentDescription = null,
                    modifier = Modifier.size(40.dp),
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.width(12.dp))
                Text(
                    contact.name,
                    style = MaterialTheme.typography.headlineSmall
                )
            }

            Spacer(Modifier.height(20.dp))

            // Contact details
            contact.phone?.let { phone ->
                ContactDetailRow(
                    icon = painterResource(R.drawable.ic_phone),
                    label = "Phone",
                    value = phone
                )
            }

            contact.email?.let { email ->
                ContactDetailRow(
                    icon = painterResource(R.drawable.ic_email),
                    label = "Email",
                    value = email
                )
            }

            contact.whatsapp?.let { whatsapp ->
                ContactDetailRow(
                    icon = painterResource(R.drawable.ic_whatsapp),
                    label = "WhatsApp",
                    value = whatsapp
                )
            }

            contact.instagram?.let { instagram ->
                ContactDetailRow(
                    icon = painterResource(R.drawable.ic_camera_enhanced),
                    label = "Instagram",
                    value = instagram
                )
            }
        }
    }
}

@Composable
private fun ContactDetailRow(
    icon: androidx.compose.ui.graphics.painter.Painter,
    label: String,
    value: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
    ) {
        Icon(
            painter = icon,
            contentDescription = label,
            modifier = Modifier.size(20.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.width(12.dp))
        Column {
            Text(
                label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                value,
                style = MaterialTheme.typography.bodyLarge
            )
        }
    }
}

private fun saveContactToDevice(
    contact: Contact,
    context: android.content.Context,
    onResult: (success: Boolean, error: String?) -> Unit
) {
    try {
        val repository = ContactRepository(
            context.contentResolver,
            context.getSharedPreferences("tapconnect_prefs", android.content.Context.MODE_PRIVATE),
            context
        )

        val success = repository.saveContactToDevice(contact)
        onResult(success, if (success) null else "Failed to save contact")
    } catch (e: Exception) {
        onResult(false, "Error: ${e.message}")
    }
}