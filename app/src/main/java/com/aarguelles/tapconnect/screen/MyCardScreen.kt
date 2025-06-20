package com.aarguelles.tapconnect.screen

import android.Manifest
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.aarguelles.tapconnect.model.ContactViewModel
import com.aarguelles.tapconnect.R
import com.aarguelles.tapconnect.utils.checkContactPermission
import com.aarguelles.tapconnect.model.Contact
import com.aarguelles.tapconnect.nfc.NfcManager
import java.util.UUID

@Composable
fun MyCardScreen(
    navController: NavController,
    nfcManager: NfcManager? = null,
    contactViewModel: ContactViewModel? = null
) {
    val context = LocalContext.current
    val viewModel = contactViewModel ?: viewModel()

    val nfcAvailable by viewModel.nfcAvailable.collectAsState()
    val nfcEnabled by viewModel.nfcEnabled.collectAsState()
    val contact by viewModel.userContact.collectAsState()

    val isInShareMode by viewModel.isInShareMode.collectAsState()
    val shareStatus by viewModel.shareStatus.collectAsState()

    var showPermissionDialog by remember { mutableStateOf(false) }
    var showSetupDialog by remember { mutableStateOf(false) }
    var showWriteMode by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        if (permissions[Manifest.permission.READ_CONTACTS] == true) {
            viewModel.loadUserContact()
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.checkNfcStatus()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    Log.d("MyCardScreen", "Using viewModel instance: ${viewModel.hashCode()}")
    Log.d("MyCardScreen", "MyCardScreen recomposed with contactViewModel: ${contactViewModel?.hashCode()}")


    LaunchedEffect(Unit) {
        if (checkContactPermission(context)) {
            viewModel.loadUserContact()
        } else {
            showPermissionDialog = true
        }
    }

    LaunchedEffect(contact) {
        contact?.let { userContact ->
            nfcManager?.enableBeam(userContact)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            //.padding(WindowInsets.systemBars.asPaddingValues())
    ) {
        Column(
            modifier = Modifier
                //.fillMaxSize()
                //.padding(WindowInsets.systemBars.asPaddingValues())
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            ContactCard(
                contact = contact,
                onSetupClick = { showSetupDialog = true }
            )

            NfcStatusRow(
                nfcAvailable = nfcAvailable,
                nfcEnabled = nfcEnabled,
                onEnableNfc = { openNfcSettings(context) },
            )

            // Enhanced NFC interaction section
            if (nfcEnabled && contact != null) {
                Spacer(Modifier.height(16.dp))

                // Share Mode Toggle Card
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = if (isInShareMode)
                            MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.surfaceVariant
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    if (isInShareMode) "Share Mode" else "Receive Mode",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (isInShareMode)
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    if (isInShareMode) "Ready to share your contact" else "Ready to receive contacts",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (isInShareMode)
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            /*Switch(
                                checked = isInShareMode,
                                onCheckedChange = { enabled ->
                                    if (enabled) {
                                        viewModel.enableShareMode()
                                    } else {
                                        viewModel.disableShareMode()
                                    }
                                }
                            )*/
                            // Replace the Switch section in MyCardScreen.kt with this debug version:

                            Switch(
                                checked = isInShareMode,
                                onCheckedChange = { enabled ->
                                    Log.d("MyCardScreen", "Switch toggled to: $enabled")
                                    if (enabled) {
                                        Log.d("MyCardScreen", "Calling viewModel.enableShareMode()")
                                        viewModel.enableShareMode()
                                    } else {
                                        Log.d("MyCardScreen", "Calling viewModel.disableShareMode()")
                                        viewModel.disableShareMode()
                                    }
                                }
                            )
                        }

                        if (shareStatus.isNotEmpty()) {
                            Spacer(Modifier.height(12.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_nfc_on),
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                    tint = if (isInShareMode)
                                        MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    shareStatus,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (isInShareMode)
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // Instructions Card
                Spacer(Modifier.height(12.dp))
                Card(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_nfc_on),
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                "How to Share",
                                style = MaterialTheme.typography.titleSmall
                            )
                        }

                        Spacer(Modifier.height(8.dp))

                        Text(
                            if (isInShareMode) {
                                "• Your device will share your contact when touched to another NFC device\n" +
                                        "• Make sure the other device has TapConnect open and in receive mode\n" +
                                        "• Hold phones back-to-back for 2-3 seconds"
                            } else {
                                "• Your device will receive contacts from other NFC devices\n" +
                                        "• When someone shares their contact, you'll see a preview screen\n" +
                                        "• You can choose to save the contact to your device"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (showWriteMode) {
                    Spacer(Modifier.height(12.dp))
                    NFCWriteInstructions(onCancel = { showWriteMode = false })
                }
            }
        }

        if (showSetupDialog) {
            ContactSetupDialog(
                existingContact = contact,
                onDismiss = { showSetupDialog = false },
                onSave = { contact ->
                    viewModel.updateUserContact(contact)
                    showSetupDialog = false
                }
            )
        }

        if (showPermissionDialog) {
            AlertDialog(
                onDismissRequest = { showPermissionDialog = false },
                confirmButton = {
                    TextButton(onClick = {
                        showPermissionDialog = false
                        permissionLauncher.launch(
                            arrayOf(
                                Manifest.permission.READ_CONTACTS,
                                Manifest.permission.READ_PHONE_STATE,
                                Manifest.permission.READ_PHONE_NUMBERS,
                                Manifest.permission.GET_ACCOUNTS
                            )
                        )
                    }) {
                        Text("Allow")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showPermissionDialog = false }) {
                        Text("Cancel")
                    }
                },
                title = { Text("Permissions Required") },
                text = {
                    Text("This app needs access to your contacts to display your contact information. Optional permissions for phone number and accounts help create a more complete profile.")
                },
                icon = {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_contacts),
                        contentDescription = null
                    )
                }
            )
        }
    }
}

@Composable
fun NFCWriteInstructions(onCancel: () -> Unit) {
    Icon(
        painter = painterResource(R.drawable.ic_nfc_on),
        contentDescription = null,
        modifier = Modifier.size(48.dp),
        tint = MaterialTheme.colorScheme.primary
    )
    Spacer(Modifier.height(8.dp))
    Text(
        "Tap an NFC tag to write your contact",
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onPrimaryContainer
    )
    Spacer(Modifier.height(8.dp))
    Text(
        "Hold your phone near an NFC tag",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onPrimaryContainer
    )
    Spacer(Modifier.height(16.dp))
    Row {
        OutlinedButton(onClick = onCancel) {
            Text("Cancel")
        }
    }
}

@Composable
fun ContactSetupDialog(
    existingContact: Contact? = null,
    onDismiss: () -> Unit,
    onSave: (Contact) -> Unit
) {
    var name by remember { mutableStateOf(existingContact?.name ?: "") }
    var phone by remember { mutableStateOf(existingContact?.phone ?: "") }
    var email by remember { mutableStateOf(existingContact?.email ?: "") }
    var whatsapp by remember { mutableStateOf(existingContact?.whatsapp ?: "") }
    var instagram by remember { mutableStateOf(existingContact?.instagram ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existingContact != null) "Edit Your Contact" else "Set Up Your Contact") },
        text = {
            Column {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Your Name *") }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Phone Number") }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Email Address") }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(value = whatsapp, onValueChange = { whatsapp = it }, label = { Text("WhatsApp") }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(value = instagram, onValueChange = { instagram = it }, label = { Text("Instagram") }, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (name.isNotBlank()) {
                        val contact = Contact(
                            id = existingContact?.id ?: UUID.randomUUID().toString(),
                            name = name.trim(),
                            phone = phone.takeIf { it.isNotBlank() }?.trim(),
                            email = email.takeIf { it.isNotBlank() }?.trim(),
                            whatsapp = whatsapp.takeIf { it.isNotBlank() }?.trim(),
                            instagram = instagram.takeIf { it.isNotBlank() }?.trim(),
                            isFromFallback = false
                        )
                        onSave(contact)
                    }
                },
                enabled = name.isNotBlank()
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun ContactCard(contact: Contact?, onSetupClick: () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
        Column(Modifier.padding(16.dp)) {
            if (contact != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        painter = painterResource(R.drawable.ic_person),
                        contentDescription = "Profile",
                        modifier = Modifier.size(48.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.width(16.dp))
                    Text(contact.name, style = MaterialTheme.typography.headlineMedium)
                }

                Spacer(Modifier.height(16.dp))

                contact.phone?.let {
                    ContactInfoRow(icon = painterResource(R.drawable.ic_phone), value = it)
                }
                contact.email?.let {
                    ContactInfoRow(icon = painterResource(R.drawable.ic_email), value = it)
                }
                contact.whatsapp?.let {
                    ContactInfoRow(icon = painterResource(R.drawable.ic_whatsapp), value = it)
                }
                contact.instagram?.let {
                    ContactInfoRow(icon = painterResource(R.drawable.ic_camera_enhanced), value = it)
                }

                Spacer(Modifier.height(12.dp))
                OutlinedButton(onClick = onSetupClick, modifier = Modifier.fillMaxWidth()) {
                    Icon(painter = painterResource(R.drawable.ic_edit), contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Edit Contact Info")
                }

                if (contact.isFromFallback) {
                    Spacer(Modifier.height(8.dp))
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(modifier = Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(painter = painterResource(R.drawable.ic_settings), contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                "Contact info gathered from device settings",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    Icon(painter = painterResource(R.drawable.ic_person), contentDescription = "No Contact", modifier = Modifier.size(48.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(8.dp))
                    Text("Set up your contact card", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(4.dp))
                    Text("Add your info to share with others", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(16.dp))
                    Button(onClick = onSetupClick) {
                        Text("Set Up Contact")
                    }
                }
            }
        }
    }
}

@Composable
fun ContactInfoRow(icon: Painter, value: String) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 4.dp)) {
        Icon(painter = icon, contentDescription = null)
        Spacer(Modifier.width(8.dp))
        Text(value, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
fun NfcStatusRow(
    nfcAvailable: Boolean,
    nfcEnabled: Boolean,
    onEnableNfc: () -> Unit
) {
    val (iconRes, text, color) = when {
        !nfcAvailable -> Triple(R.drawable.ic_error, "NFC Unavailable", MaterialTheme.colorScheme.error)
        !nfcEnabled -> Triple(R.drawable.ic_nfc_off, "NFC Disabled - Tap to Enable", MaterialTheme.colorScheme.error)
        else -> Triple(R.drawable.ic_nfc_on, "Ready to Share", MaterialTheme.colorScheme.primary)
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clickable(enabled = !nfcEnabled) { onEnableNfc() }
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(16.dp)) {
            Icon(painter = painterResource(id = iconRes), contentDescription = "NFC Status", tint = color)
            Spacer(Modifier.width(12.dp))
            Text(text, style = MaterialTheme.typography.bodyLarge, color = color)
        }
    }
}

fun openNfcSettings(context: Context) {
    context.startActivity(Intent(Settings.ACTION_NFC_SETTINGS).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK
    })
}

