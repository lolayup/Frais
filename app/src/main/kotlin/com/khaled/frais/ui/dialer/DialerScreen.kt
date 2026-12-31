package com.khaled.frais.ui.dialer

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.khaled.frais.services.CallManager

@Composable
fun DialerScreen(
    viewModel: DialerViewModel = viewModel(),
    onScrollDirectionChange: (Boolean) -> Unit = {}
) {
    val context = LocalContext.current

    val dockScrollConnection = remember(onScrollDirectionChange) {
        object : NestedScrollConnection {
            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset {
                when {
                    consumed.y < 0f -> onScrollDirectionChange(true)
                    consumed.y > 0f -> onScrollDirectionChange(false)
                }
                return Offset.Zero
            }
        }
    }
    val recentCalls by viewModel.recentCalls.collectAsState()
    val contacts by viewModel.contacts.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val dismissedMissedCallIds by viewModel.dismissedMissedCallIds.collectAsState()
    val hasPermission by viewModel.hasPermission.collectAsState()

    var selectedTab by remember { mutableIntStateOf(0) }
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
        val hasRead =
            ContextCompat.checkSelfPermission(
                context, Manifest.permission.READ_CONTACTS
            ) == PackageManager.PERMISSION_GRANTED

        val hasCall =
            ContextCompat.checkSelfPermission(
                context, Manifest.permission.CALL_PHONE
            ) == PackageManager.PERMISSION_GRANTED

        val hasPhoneState =
            ContextCompat.checkSelfPermission(
                context, Manifest.permission.READ_PHONE_STATE
            ) == PackageManager.PERMISSION_GRANTED

        val hasPhoneNumber =
            Build.VERSION.SDK_INT < Build.VERSION_CODES.O ||
                ContextCompat.checkSelfPermission(
                    context, Manifest.permission.READ_PHONE_NUMBERS
                ) == PackageManager.PERMISSION_GRANTED

        viewModel.setHasPermission(hasRead)

        if (!hasRead || !hasCall || !hasPhoneState || !hasPhoneNumber) {
            val permissionsToRequest = mutableListOf(
                Manifest.permission.READ_CONTACTS,
                Manifest.permission.CALL_PHONE,
                Manifest.permission.READ_PHONE_STATE
            )

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                permissionsToRequest.add(Manifest.permission.READ_PHONE_NUMBERS)
            }

            permissionLauncher.launch(permissionsToRequest.toTypedArray())
        } else if (!CallManager.isDefaultDialer(context)) {
            CallManager.requestDefaultDialer(context, roleLauncher)
        }
    }

    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED) {
                    viewModel.loadRecentCalls()
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(vertical = 8.dp)
            .nestedScroll(dockScrollConnection)
    ) {
        if (hasPermission) {

            Surface(
                shape = RoundedCornerShape(24.dp),
                color = Color(0xFF141416),
                border = BorderStroke(0.5.dp, Color.White.copy(alpha = 0.08f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 6.dp)
                    .height(48.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val lavenderGradient = Brush.horizontalGradient(
                        colors = listOf(Color(0xFF7C7CFF), Color(0xFF9E8BFF))
                    )


                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(20.dp))
                            .then(
                                if (selectedTab == 0) Modifier.background(lavenderGradient)
                                else Modifier
                            )
                            .clickable { selectedTab = 0 },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "RECENTS",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (selectedTab == 0) Color.White else Color(0xFF8A8A9E)
                        )
                    }


                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(20.dp))
                            .then(
                                if (selectedTab == 1) Modifier.background(lavenderGradient)
                                else Modifier
                            )
                            .clickable { selectedTab = 1 },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "CONTACTS",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (selectedTab == 1) Color.White else Color(0xFF8A8A9E)
                        )
                    }
                }
            }

            Spacer(Modifier.height(8.dp))

            if (selectedTab == 0) {
                RecentCallsList(
                    recentCalls = recentCalls,
                    dismissedMissedCallIds = dismissedMissedCallIds,
                    onDismissMissed = { viewModel.dismissMissedCall(it) },
                    onCallClick = { selectedContactForDetail = it },
                    onDeleteRecent = { viewModel.deleteRecentCall(it) },
                    modifier = Modifier.fillMaxWidth().weight(1f)
                )
            } else {
                DialerContactsList(
                    contacts = contacts,
                    query = searchQuery,
                    onContactClick = { selectedContactForDetail = it },
                    modifier = Modifier.fillMaxWidth().weight(1f)
                )
            }
        } else {
            Box(
                modifier = Modifier.fillMaxWidth().weight(1f).padding(32.dp),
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
