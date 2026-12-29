package com.example.businessmanagement2.ui.more

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.businessmanagement2.ui.auth.AuthViewModel
import com.example.businessmanagement2.ui.business.BusinessViewModel
import kotlinx.coroutines.launch

@Composable
fun MoreScreen(
    authViewModel: AuthViewModel,
    businessViewModel: BusinessViewModel,
    onNavigateToProfileSwitcher: () -> Unit,
    onNavigateToOnboarding: () -> Unit,
    onNavigateToTeamManagement: () -> Unit,
    onNavigateToAcceptInvitation: () -> Unit,
    onNavigateToSubscription: () -> Unit,
    onNavigateToMpesaSetup: () -> Unit,
    onNavigateToTransactions: () -> Unit
) {
    var unsyncedCount by remember { mutableStateOf(0) }
    var showLogoutWarningDialog by remember { mutableStateOf(false) }
    val coroutineScope = rememberCoroutineScope()

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("Settings & More", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onBackground)
            Spacer(modifier = Modifier.height(24.dp))

            Button(
                onClick = onNavigateToTransactions,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Transactions & Receipts History")
            }
            Spacer(modifier = Modifier.height(12.dp))

            Button(
                onClick = onNavigateToProfileSwitcher,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Shop Profile & Switcher")
            }
            Spacer(modifier = Modifier.height(12.dp))

            Button(
                onClick = onNavigateToMpesaSetup,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("M-Pesa Setup")
            }
            Spacer(modifier = Modifier.height(12.dp))

            Button(
                onClick = onNavigateToSubscription,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Subscription & Billing")
            }
            Spacer(modifier = Modifier.height(12.dp))

            Button(
                onClick = onNavigateToTeamManagement,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Team Management (Coming soon)")
            }
            Spacer(modifier = Modifier.height(12.dp))

            Button(
                onClick = onNavigateToAcceptInvitation,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Accept Shop Invitation (Coming soon)")
            }
            Spacer(modifier = Modifier.height(12.dp))

            Button(
                onClick = onNavigateToOnboarding,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Register New Shop")
            }
            Spacer(modifier = Modifier.height(12.dp))

            Button(
                onClick = {
                    coroutineScope.launch {
                        val result = runCatching { authViewModel.getUnsyncedCount() }
                        val count = result.getOrDefault(-1)
                        if (count > 0 || count == -1) {
                            unsyncedCount = count
                            showLogoutWarningDialog = true
                        } else {
                            authViewModel.logout()
                        }
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Logout", color = MaterialTheme.colorScheme.onError)
            }
        }

        if (showLogoutWarningDialog) {
            AlertDialog(
                onDismissRequest = { showLogoutWarningDialog = false },
                title = { Text("Unsynced Sales Warning") },
                text = {
                    Text(
                        if (unsyncedCount > 0)
                            "You have $unsyncedCount sale(s) not synced. Logging out now will defer syncing until your next log in. Are you sure you want to log out?"
                        else
                            "You have unsynced data. Logging out now will defer syncing until your next log in. Are you sure you want to log out?"
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            showLogoutWarningDialog = false
                            authViewModel.logout()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                    ) {
                        Text("Log Out Anyway")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showLogoutWarningDialog = false }) {
                        Text("Cancel")
                    }
                }
            )
        }
    }
}
