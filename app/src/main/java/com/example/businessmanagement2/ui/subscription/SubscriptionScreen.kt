package com.example.businessmanagement2.ui.subscription

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.businessmanagement2.util.BigDecimalFormatting

@Composable
fun SubscriptionScreen(
    viewModel: SubscriptionViewModel = hiltViewModel(),
    onNavigateBack: () -> Unit
) {
    val activeBusiness by viewModel.activeBusiness.collectAsState()
    val subStatus by viewModel.subscriptionStatus.collectAsState()
    val uiState by viewModel.uiState.collectAsState()

    var phoneNumber by remember { mutableStateOf("") }
    var phoneError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(activeBusiness) {
        if (activeBusiness != null) {
            viewModel.loadSubscription()
        }
    }

    val graphiteBg = Color(0xFF0F1115)
    val charcoalCard = Color(0xFF1A1D24)
    val emeraldAccent = Color(0xFF10B981)
    val isOwner = activeBusiness?.role == "OWNER" || activeBusiness?.role == null

    Surface(modifier = Modifier.fillMaxSize(), color = graphiteBg) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp)
        ) {
            Text("Subscription & Billing", style = MaterialTheme.typography.headlineMedium, color = Color.White)
            Spacer(modifier = Modifier.height(16.dp))

            when (uiState) {
                is SubscriptionUiState.Loading -> {
                    Box(modifier = Modifier.fillMaxWidth().height(150.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = emeraldAccent)
                    }
                }
                is SubscriptionUiState.Expired -> {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color.Red.copy(alpha = 0.2f)),
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text("Subscription Expired", style = MaterialTheme.typography.titleMedium, color = Color.Red)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text("Your subscription has expired. Historical data remains viewable, but write operations are paused until renewal.", style = MaterialTheme.typography.bodyMedium, color = Color.White)
                        }
                    }
                }
                is SubscriptionUiState.Success -> {
                    Text((uiState as SubscriptionUiState.Success).message, color = emeraldAccent, style = MaterialTheme.typography.bodyMedium)
                    Spacer(modifier = Modifier.height(8.dp))
                }
                is SubscriptionUiState.Error -> {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text((uiState as SubscriptionUiState.Error).message, color = MaterialTheme.colorScheme.onErrorContainer, style = MaterialTheme.typography.bodyMedium)
                            Spacer(modifier = Modifier.height(8.dp))
                            Button(onClick = { viewModel.loadSubscription() }) {
                                Text("Retry")
                            }
                        }
                    }
                }
                else -> {}
            }

            subStatus?.let { sub ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = charcoalCard),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Current Plan", style = MaterialTheme.typography.titleSmall, color = Color.Gray)
                            Surface(
                                color = when (sub.status) {
                                    "ACTIVE" -> emeraldAccent.copy(alpha = 0.2f)
                                    "TRIALING" -> Color.Blue.copy(alpha = 0.2f)
                                    "PENDING_PAYMENT" -> Color.Yellow.copy(alpha = 0.2f)
                                    else -> Color.Red.copy(alpha = 0.2f)
                                },
                                shape = MaterialTheme.shapes.small
                            ) {
                                Text(
                                    text = if (sub.status == "PENDING_PAYMENT") "PAYMENT REQUIRED" else sub.status,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("KSh ${sub.monthlyAmount} / month per shop", style = MaterialTheme.typography.headlineSmall, color = Color.White)
                        Text("Days remaining: ${sub.daysRemaining} days", style = MaterialTheme.typography.bodyMedium, color = emeraldAccent)
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                if (isOwner) {
                    Text("Pay or Renew Subscription (M-Pesa STK Push)", style = MaterialTheme.typography.titleMedium, color = Color.White)
                    Spacer(modifier = Modifier.height(8.dp))

                    OutlinedTextField(
                        value = phoneNumber,
                        onValueChange = { phoneNumber = it; phoneError = null },
                        label = { Text("M-Pesa Phone Number (e.g. 2547XXXXXXXX)") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        isError = phoneError != null,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone)
                    )
                    if (phoneError != null) {
                        Text(phoneError!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                    Spacer(modifier = Modifier.height(12.dp))

                    Button(
                        onClick = {
                            val trimmed = phoneNumber.trim()
                            if (!trimmed.matches(Regex("^254[17]\\d{8}$"))) {
                                phoneError = "Enter phone in 2547XXXXXXXX or 2541XXXXXXXX format"
                            } else {
                                phoneError = null
                                viewModel.renew(trimmed)
                            }
                        },
                        enabled = uiState !is SubscriptionUiState.Loading,
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = emeraldAccent)
                    ) {
                        Text("Pay KSh 300 via M-Pesa")
                    }

                    Spacer(modifier = Modifier.height(20.dp))
                }

                Text("Invoice & Receipt History", style = MaterialTheme.typography.titleMedium, color = Color.White)
                Spacer(modifier = Modifier.height(8.dp))

                if (sub.recentInvoices.isEmpty()) {
                    Text("No invoices yet.", style = MaterialTheme.typography.bodyMedium, color = Color.Gray)
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                        items(sub.recentInvoices) { inv ->
                            Card(
                                colors = CardDefaults.cardColors(containerColor = charcoalCard),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text("Amount: ${BigDecimalFormatting.formatKes(inv.amount)}", style = MaterialTheme.typography.bodyMedium, color = Color.White)
                                        Text("Status: ${inv.status} • ${inv.createdAt}", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                                    }
                                    if (inv.providerReceiptNumber != null) {
                                        Text("Receipt: ${inv.providerReceiptNumber}", style = MaterialTheme.typography.bodySmall, color = emeraldAccent)
                                    }
                                }
                            }
                        }
                    }
                }
            } ?: run {
                // Fallback UI when subStatus is null
                if (isOwner) {
                    Spacer(modifier = Modifier.height(16.dp))
                    Card(
                        colors = CardDefaults.cardColors(containerColor = charcoalCard),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text("Shop Payment Required", style = MaterialTheme.typography.titleMedium, color = Color.Yellow)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text("This shop is in PENDING_PAYMENT status. Pay KSh 300 to activate your shop and start selling.", style = MaterialTheme.typography.bodyMedium, color = Color.White)
                            Spacer(modifier = Modifier.height(16.dp))

                            OutlinedTextField(
                                value = phoneNumber,
                                onValueChange = { phoneNumber = it; phoneError = null },
                                label = { Text("M-Pesa Phone Number (e.g. 2547XXXXXXXX)") },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true,
                                isError = phoneError != null,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone)
                            )
                            if (phoneError != null) {
                                Text(phoneError!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                            }
                            Spacer(modifier = Modifier.height(12.dp))

                            Button(
                                onClick = {
                                    val trimmed = phoneNumber.trim()
                                    if (!trimmed.matches(Regex("^254[17]\\d{8}$"))) {
                                        phoneError = "Enter phone in 2547XXXXXXXX or 2541XXXXXXXX format"
                                    } else {
                                        phoneError = null
                                        viewModel.renew(trimmed)
                                    }
                                },
                                enabled = uiState !is SubscriptionUiState.Loading,
                                modifier = Modifier.fillMaxWidth().height(48.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = emeraldAccent)
                            ) {
                                Text("Pay KSh 300 via M-Pesa")
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                TextButton(onClick = onNavigateBack) {
                    Text("Back", color = Color.Gray)
                }
            }
        }
    }
}
