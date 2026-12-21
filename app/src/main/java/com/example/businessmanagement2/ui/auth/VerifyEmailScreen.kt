package com.example.businessmanagement2.ui.auth

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun VerifyEmailScreen(
    viewModel: AuthViewModel,
    onNavigateBack: () -> Unit
) {
    var token by remember { mutableStateOf("") }
    val uiState by viewModel.uiState.collectAsState()

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("Verify Email", style = MaterialTheme.typography.headlineLarge, color = MaterialTheme.colorScheme.primary)
            Spacer(modifier = Modifier.height(8.dp))
            Text("Enter the verification token from your dev logs or email", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(modifier = Modifier.height(32.dp))

            OutlinedTextField(
                value = token,
                onValueChange = { token = it },
                label = { Text("Verification Token") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
            Spacer(modifier = Modifier.height(24.dp))

            when (uiState) {
                is AuthUiState.Loading -> CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                is AuthUiState.Error -> Text((uiState as AuthUiState.Error).message, color = MaterialTheme.colorScheme.error)
                is AuthUiState.Success -> Text((uiState as AuthUiState.Success).message, color = MaterialTheme.colorScheme.primary)
                else -> {}
            }

            Button(
                onClick = { viewModel.verifyEmail(token) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Verify")
            }

            Spacer(modifier = Modifier.height(16.dp))
            TextButton(onClick = onNavigateBack) {
                Text("Back to Login")
            }
        }
    }
}
