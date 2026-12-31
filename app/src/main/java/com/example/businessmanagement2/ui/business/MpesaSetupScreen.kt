package com.example.businessmanagement2.ui.business

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MpesaSetupScreen(
    viewModel: BusinessViewModel,
    onNavigateBack: () -> Unit
) {
    val activeBusiness by viewModel.activeBusiness.collectAsState()
    val updateState by viewModel.updateState.collectAsState()

    LaunchedEffect(Unit) {
        viewModel.resetUpdateState()
    }

    var storeNumberInput by remember(activeBusiness?.id) { mutableStateOf(activeBusiness?.mpesaStoreNumber ?: "") }
    var tillNumberInput by remember(activeBusiness?.id) { mutableStateOf(activeBusiness?.mpesaTillNumber ?: activeBusiness?.tillNumber ?: "") }

    val graphiteBg = Color(0xFF0F1115)
    val charcoalCard = Color(0xFF1A1D24)
    val emeraldAccent = Color(0xFF10B981)

    val isOwner = activeBusiness?.role == "OWNER"

    val status = activeBusiness?.mpesaC2bStatus ?: "NOT_CONFIGURED"
    val (statusLabel, statusColor) = when (status) {
        "ACTIVE" -> "Active" to emeraldAccent
        "PENDING_APPROVAL" -> "Pending Safaricom Approval" to Color.Yellow
        "FAILED_REGISTRATION" -> "Registration Failed" to MaterialTheme.colorScheme.error
        else -> "Not Configured" to Color.Gray
    }

    Surface(modifier = Modifier.fillMaxSize(), color = graphiteBg) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(onClick = onNavigateBack) {
                    Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = Color.White)
                }
                Text("M-Pesa Setup", style = MaterialTheme.typography.titleMedium, color = Color.White)
                Spacer(modifier = Modifier.width(48.dp))
            }

            // Pochi la Biashara Note
            Surface(
                color = Color(0xFF252932),
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Use Pochi la Biashara? You don't need this page.",
                    modifier = Modifier.padding(12.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.LightGray
                )
            }

            // Status Card
            Card(
                colors = CardDefaults.cardColors(containerColor = charcoalCard),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("M-Pesa Status", style = MaterialTheme.typography.titleSmall, color = Color.Gray)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(
                            color = statusColor.copy(alpha = 0.2f),
                            shape = MaterialTheme.shapes.small
                        ) {
                            Text(
                                text = statusLabel,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                style = MaterialTheme.typography.labelMedium,
                                color = statusColor
                            )
                        }
                    }
                }
            }

            // Form Card
            Card(
                colors = CardDefaults.cardColors(containerColor = charcoalCard),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text("Buy Goods Till Setup", style = MaterialTheme.typography.titleMedium, color = emeraldAccent)

                    OutlinedTextField(
                        value = storeNumberInput,
                        onValueChange = { storeNumberInput = it },
                        label = { Text("Store Number (Head Office Shortcode)") },
                        supportingText = { Text("Used by Safaricom to link your Till; found on your Till certificate.", color = Color.Gray) },
                        singleLine = true,
                        maxLines = 1,
                        enabled = isOwner,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = tillNumberInput,
                        onValueChange = { tillNumberInput = it },
                        label = { Text("Till Number (Customer Display)") },
                        supportingText = { Text("The number customers dial to pay; shown on checkout & receipts.", color = Color.Gray) },
                        singleLine = true,
                        maxLines = 1,
                        enabled = isOwner,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )

                    val errorMsg = (updateState as? BusinessUpdateState.Error)?.message
                    if (errorMsg != null) {
                        Text(
                            text = errorMsg,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }

                    if (updateState is BusinessUpdateState.Success) {
                        Surface(
                            color = emeraldAccent.copy(alpha = 0.15f),
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "✓ Settings saved! M-Pesa status updated.",
                                modifier = Modifier.padding(10.dp),
                                color = emeraldAccent,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }

                    if (!isOwner) {
                        Text(
                            text = "Only the shop owner can update M-Pesa settings.",
                            color = Color.Yellow,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }

                    if (isOwner) {
                        Button(
                            onClick = {
                                activeBusiness?.id?.let { bId ->
                                    viewModel.updateMpesaSettings(bId, storeNumberInput.trim(), tillNumberInput.trim())
                                }
                            },
                            enabled = storeNumberInput.isNotBlank() && tillNumberInput.isNotBlank() && updateState !is BusinessUpdateState.Loading,
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = emeraldAccent)
                        ) {
                            if (updateState is BusinessUpdateState.Loading) {
                                CircularProgressIndicator(color = Color.White, modifier = Modifier.size(24.dp))
                            } else {
                                Text("Save & Request Approval", style = MaterialTheme.typography.titleSmall)
                            }
                        }
                    }
                }
            }
        }
    }
}
