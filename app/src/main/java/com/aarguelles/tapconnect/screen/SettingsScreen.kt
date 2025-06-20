package com.aarguelles.tapconnect.screen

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
import com.aarguelles.tapconnect.model.SettingsViewModel
import android.util.Log


@Composable
fun SettingsScreen(
    navController: NavController,
    settingsViewModel: SettingsViewModel? = null
) {
    val context = LocalContext.current
    val viewModel: SettingsViewModel = settingsViewModel ?: viewModel()  // Use shared or create new

    val sharePreferences by viewModel.sharePreferences.collectAsState()

    // Force reload preferences when screen opens
    LaunchedEffect(Unit) {
        Log.d("SettingsScreen", "🔄 Screen opened, reloading preferences...")
        Log.d("SettingsScreen", "🔄 Using SettingsViewModel instance: ${viewModel.hashCode()}")
        viewModel.loadPreferences()
    }

    // Debug what the UI sees
    LaunchedEffect(sharePreferences) {
        Log.d("SettingsScreen", "🎛️ SettingsScreen UI updated with preferences: $sharePreferences")
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp)
            .verticalScroll(rememberScrollState())
    ) {
        // Header
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_settings),
                contentDescription = null,
                modifier = Modifier.size(32.dp),
                tint = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.width(12.dp))
            Text(
                "App Settings",
                style = MaterialTheme.typography.headlineMedium
            )
        }

        Spacer(Modifier.height(24.dp))

        // Sharing Preferences Section
        Card(
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(20.dp)
            ) {
                Text(
                    "Sharing Preferences",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.primary
                )

                Spacer(Modifier.height(16.dp))

                Text(
                    "Choose which information to include when sharing your contact",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(Modifier.height(20.dp))

                // Phone Switch
                ValidatedSwitchItem(
                    icon = painterResource(R.drawable.ic_phone),
                    label = "Include Phone Number",
                    description = "Share your phone number",
                    prefKey = "phone",
                    currentValue = sharePreferences["phone"] ?: true,
                    viewModel = viewModel
                )

                // Email Switch
                ValidatedSwitchItem(
                    icon = painterResource(R.drawable.ic_email),
                    label = "Include Email Address",
                    description = "Share your email address",
                    prefKey = "email",
                    currentValue = sharePreferences["email"] ?: true,
                    viewModel = viewModel
                )

                // WhatsApp Switch
                ValidatedSwitchItem(
                    icon = painterResource(R.drawable.ic_whatsapp),
                    label = "Include WhatsApp",
                    description = "Share your WhatsApp contact",
                    prefKey = "whatsapp",
                    currentValue = sharePreferences["whatsapp"] ?: false,
                    viewModel = viewModel
                )

                // Instagram Switch
                ValidatedSwitchItem(
                    icon = painterResource(R.drawable.ic_camera_enhanced),
                    label = "Include Instagram",
                    description = "Share your Instagram handle",
                    prefKey = "instagram",
                    currentValue = sharePreferences["instagram"] ?: false,
                    viewModel = viewModel
                )
            }
        }

        Spacer(Modifier.height(20.dp))

        // App Info Section
        Card(
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(20.dp)
            ) {
                Text(
                    "About",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.primary
                )

                Spacer(Modifier.height(16.dp))

                InfoRow(
                    label = "App Version",
                    value = "1.0.1"
                )

                InfoRow(
                    label = "NFC Required",
                    value = "Yes"
                )

                InfoRow(
                    label = "Developed By",
                    value = "Andrés Arguelles Co"
                )

                Spacer(Modifier.height(16.dp))

                Text(
                    "TapConnect allows you to share contact information instantly via NFC (Near Field Communication). Simply tap your phone to another NFC-enabled device to exchange contacts.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun ValidatedSwitchItem(
    icon: androidx.compose.ui.graphics.painter.Painter,
    label: String,
    description: String,
    prefKey: String,
    currentValue: Boolean,
    viewModel: SettingsViewModel
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
    ) {
        Icon(
            painter = icon,
            contentDescription = null,
            modifier = Modifier.size(24.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(Modifier.width(16.dp))

        Column(
            modifier = Modifier.weight(1f)
        ) {
            Text(
                label,
                style = MaterialTheme.typography.bodyLarge
            )
            Text(
                description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Switch(
            checked = currentValue,
            onCheckedChange = { newValue ->
                Log.d("SettingsScreen", "$label switch: $currentValue -> $newValue")

                // Update immediately and verify
                viewModel.updatePreference(prefKey, newValue)
            }
        )
    }
}

@Composable
private fun InfoRow(
    label: String,
    value: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            value,
            style = MaterialTheme.typography.bodyMedium
        )
    }
}