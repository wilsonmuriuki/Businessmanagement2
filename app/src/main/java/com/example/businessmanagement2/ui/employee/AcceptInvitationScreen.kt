package com.example.businessmanagement2.ui.employee

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel

@Composable
fun AcceptInvitationScreen(
    viewModel: EmployeeViewModel = hiltViewModel(),
    onAccepted: () -> Unit,
    onNavigateBack: () -> Unit
) {
    var tokenInput by remember { mutableStateOf("") }
    val uiState by viewModel.uiState.collectAsState()
    val emeraldAccent = Color(0xFF10B981)

    Surface(modifier = Modifier.fillMaxSize(), color = Color(0xFF0F1115)) {
        Column(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("Accept Shop Invitation", style = MaterialTheme.typography.headlineLarge, color = Color.White)
            Spacer(modifier = Modifier.height(8.dp))
            Text("Enter your invitation token to join an existing shop team", style = MaterialTheme.typography.bodyMedium, color = Color.Gray)
            Spacer(modifier = Modifier.height(32.dp))

            OutlinedTextField(
                value = tokenInput,
                onValueChange = { tokenInput = it },
                label = { Text("Invitation Token") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
            Spacer(modifier = Modifier.height(24.dp))

            when (uiState) {
                is EmployeeUiState.Loading -> CircularProgressIndicator(color = emeraldAccent)
                is EmployeeUiState.Error -> Text((uiState as EmployeeUiState.Error).message, color = MaterialTheme.colorScheme.error)
                else -> {}
            }

            Button(
                onClick = {
                    if (tokenInput.isNotBlank()) {
                        viewModel.acceptInvitation(tokenInput.trim(), onAccepted)
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = emeraldAccent)
            ) {
                Text("Join Shop")
            }

            Spacer(modifier = Modifier.height(16.dp))
            TextButton(onClick = onNavigateBack) {
                Text("Back", color = Color.Gray)
            }
        }
    }
}
