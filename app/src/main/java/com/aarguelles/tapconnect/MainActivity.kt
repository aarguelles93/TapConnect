package com.aarguelles.tapconnect

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.core.view.WindowCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.aarguelles.tapconnect.model.Contact
import com.aarguelles.tapconnect.model.ContactHistoryViewModel
import com.aarguelles.tapconnect.model.ContactViewModel
import com.aarguelles.tapconnect.nfc.NfcManager
import com.aarguelles.tapconnect.screen.HistoryScreen
import com.aarguelles.tapconnect.screen.IncomingSharePreviewScreen
import com.aarguelles.tapconnect.screen.MyCardScreen
import com.aarguelles.tapconnect.screen.SettingsScreen

class MainActivity : ComponentActivity() {
    private lateinit var nfcManager: NfcManager
    private var receivedContact by mutableStateOf<Contact?>(null)
    private var showIncomingShare by mutableStateOf(false)
    private val TAG = "MainActivity"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Log.d(TAG, "onCreate called")
        enableEdgeToEdge()

        WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightStatusBars = true

        setupNfc()
        handleIntent(intent)

        setContent {
            MaterialTheme {
                val navController = rememberNavController()
                val contactViewModel: ContactViewModel = viewModel()
                val historyViewModel: ContactHistoryViewModel = viewModel()
                val settingsViewModel: com.aarguelles.tapconnect.model.SettingsViewModel = viewModel()

                // Monitor share mode changes
                val isInShareMode by contactViewModel.isInShareMode.collectAsState()
                val userContact by contactViewModel.userContact.collectAsState()
                val sharePreferences by settingsViewModel.sharePreferences.collectAsState()

                // Load settings preferences on startup FIRST
                LaunchedEffect(Unit) {
                    Log.d(TAG, "🚀 Loading settings preferences...")
                    settingsViewModel.loadPreferences()
                }

                // Update NFC manager when share mode or contact changes (settings load automatically)
                LaunchedEffect(isInShareMode, userContact, sharePreferences) {
                    if (::nfcManager.isInitialized) {

                        // Apply privacy settings to contact before sharing
                        val contactToShare = if (userContact != null && isInShareMode) {
                            Log.d(TAG, "Applying privacy filter...")
                            settingsViewModel.getFilteredContact(userContact!!)
                        } else {
                            Log.d(TAG, "Using original contact (not in share mode)")
                            userContact
                        }

                        nfcManager.setShareMode(isInShareMode, contactToShare)
                    } else {
                        Log.w(TAG, "NfcManager not initialized in LaunchedEffect")
                    }
                }

                // Debug: Log share mode changes
                LaunchedEffect(isInShareMode) {
                    Log.d(TAG, "Share mode changed to: $isInShareMode")
                }

                // Handle incoming contact share
                LaunchedEffect(showIncomingShare) {
                    if (showIncomingShare) {
                        Log.d(TAG, "Navigating to incoming share screen")
                        navController.navigate("incomingShare")
                        showIncomingShare = false
                    }
                }

                // Get current route for bottom navigation
                val navBackStackEntry by navController.currentBackStackEntryAsState()
                val currentRoute = navBackStackEntry?.destination?.route

                Scaffold(
                    bottomBar = {
                        // Only show bottom bar for main screens, not for incomingShare
                        if (currentRoute != "incomingShare") {
                            BottomNavigationBar(
                                currentRoute = currentRoute ?: "myCard",
                                onNavigate = { route ->
                                    navController.navigate(route) {
                                        // Pop up to start destination to avoid building up a large stack
                                        popUpTo("myCard") {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                }
                            )
                        }
                    }
                ) { paddingValues ->
                    NavHost(
                        navController = navController,
                        startDestination = "myCard",
                        modifier = Modifier.padding(paddingValues)
                    ) {
                        composable("myCard") {
                            MyCardScreen(
                                navController = navController,
                                nfcManager = nfcManager,
                                contactViewModel = contactViewModel
                            )
                        }
                        composable("history") {
                            HistoryScreen(navController)
                        }
                        composable("incomingShare") {
                            IncomingSharePreviewScreen(
                                navController = navController,
                                receivedContact = receivedContact,
                                onSaveContact = { contact ->
                                    saveReceivedContact(contact, historyViewModel)
                                }
                            )
                        }
                        composable("settings") {
                            SettingsScreen(
                                navController = navController,
                                settingsViewModel = settingsViewModel  // Pass the shared instance
                            )
                        }
                    }
                }
            }
        }
    }

    private fun setupNfc() {
        Log.d(TAG, "Setting up NFC")
        nfcManager = NfcManager(this)

        nfcManager.onContactReceived = { contact ->
            Log.d(TAG, "Contact received callback triggered: ${contact.name}")
            runOnUiThread {
                Toast.makeText(this, "Contact received: ${contact.name}", Toast.LENGTH_LONG).show()
            }
            receivedContact = contact
            showIncomingShare = true
        }

        nfcManager.onContactSent = {
            Log.d(TAG, "Contact sent callback triggered")
        }

        nfcManager.onNfcError = { error ->
            Log.e(TAG, "NFC error: $error")
            runOnUiThread {
                Toast.makeText(this, "NFC Error: $error", Toast.LENGTH_LONG).show()
            }
        }

        // Set up simple contact service callback for receiving contacts
        com.aarguelles.tapconnect.nfc.SimpleContactService.onContactReceived = { contact ->
            Log.d(TAG, "Contact received via SimpleContactService: ${contact.name}")
            runOnUiThread {
                receivedContact = contact
                showIncomingShare = true
            }
        }

        Log.d(TAG, "NFC setup complete")
    }

    private fun saveReceivedContact(contact: Contact, historyViewModel: ContactHistoryViewModel) {
        // Already added in IncomingSharePreviewScreen
        Toast.makeText(this, "Contact saved successfully ${contact.name}", Toast.LENGTH_SHORT).show()
    }

    override fun onResume() {
        super.onResume()
        if (::nfcManager.isInitialized) {
            nfcManager.enableForegroundDispatch()
        }
    }

    override fun onPause() {
        super.onPause()
        if (::nfcManager.isInitialized) {
            nfcManager.disableForegroundDispatch()
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        Log.d(TAG, "onNewIntent called with action: ${intent.action}")
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        Log.d(TAG, "handleIntent called")
        if (::nfcManager.isInitialized) {
            nfcManager.handleIntent(intent)
        } else {
            Log.w(TAG, "NfcManager not initialized yet")
        }
    }
}

@Composable
private fun BottomNavigationBar(
    currentRoute: String,
    onNavigate: (String) -> Unit
) {
    NavigationBar {
        NavigationBarItem(
            icon = {
                Icon(
                    painter = painterResource(R.drawable.ic_person),
                    contentDescription = "My Card"
                )
            },
            label = { Text("My Card") },
            selected = currentRoute == "myCard",
            onClick = { onNavigate("myCard") }
        )

        NavigationBarItem(
            icon = {
                Icon(
                    painter = painterResource(R.drawable.ic_history),
                    contentDescription = "History"
                )
            },
            label = { Text("History") },
            selected = currentRoute == "history",
            onClick = { onNavigate("history") }
        )

        NavigationBarItem(
            icon = {
                Icon(
                    painter = painterResource(R.drawable.ic_settings),
                    contentDescription = "Settings"
                )
            },
            label = { Text("Settings") },
            selected = currentRoute == "settings",
            onClick = { onNavigate("settings") }
        )
    }
}