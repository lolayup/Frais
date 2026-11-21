package com.khaled.frais.ui.dialer

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.khaled.frais.services.CallManager

@Composable
fun DialerScreen(
    viewModel: DialerViewModel = viewModel()
) {
    val context = LocalContext.current
    val recentCalls by viewModel.recentCalls.collectAsState()
    val hasPermission by viewModel.hasPermission.collectAsState()

    var selectedContactForDetail by remember { mutableStateOf<DialerContact?>(null) }

    val roleLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { _ -> }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val granted = permissions[Manifest.permission.READ_CONTACTS] == true
        viewModel.setHasPermission(granted)
        if (granted && !CallManager.isDefaultDialer(context)) {
            CallManager.requestDefaultDialer(context, roleLauncher)
        }
    }

    LaunchedEffect(Unit) {
        val hasRead = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED
        val hasCall = ContextCompat.checkSelfPermission(context, Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED
        viewModel.setHasPermission(hasRead)
        if (!hasRead || !hasCall) {
            permissionLauncher.launch(arrayOf(Manifest.permission.READ_CONTACTS, Manifest.permission.CALL_PHONE))
        } else if (!CallManager.isDefaultDialer(context)) {
            CallManager.requestDefaultDialer(context, roleLauncher)
        }
    }

    Box(modifier = Modifier.fillMaxSize().padding(vertical = 8.dp)) {
        if (hasPermission) {
            RecentCallsList(
                recentCalls = recentCalls,
                onCallClick = { selectedContactForDetail = it },
                onDeleteRecent = { viewModel.deleteRecentCall(it) },
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Box(
                modifier = Modifier.fillMaxSize().padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Call Log permissions are required for the dialer.", style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(16.dp))
                    Button(onClick = { permissionLauncher.launch(arrayOf(Manifest.permission.READ_CONTACTS, Manifest.permission.CALL_PHONE)) }) {
                        Text("Grant Permission")
                    }
                }
            }
        }
    }

    if (selectedContactForDetail != null) {
        ContactDetailDialog(
            contact = selectedContactForDetail!!,
            onDismiss = { selectedContactForDetail = null },
            onCallClick = { contact, phoneAccountHandle ->
                CallManager.startCall(contact, context, phoneAccountHandle)
            }
        )
    }
}
