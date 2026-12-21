package com.example.businessmanagement2.ui.business

import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BusinessOnboardingScreen(
    viewModel: BusinessViewModel,
    onNavigateToAcceptInvitation: () -> Unit
) {
    var name by remember { mutableStateOf("") }
    var businessType by remember { mutableStateOf("Duka") }
    var location by remember { mutableStateOf("") }
    var contactPhone by remember { mutableStateOf("") }
    var currencyCode by remember { mutableStateOf("KES") }

    val businessTypes = listOf("Duka", "Mini-Mart", "Grocery", "Poultry & Eggs", "Other")
    var expanded by remember { mutableStateOf(false) }

    val createState by viewModel.createState.collectAsState()
    val emeraldAccent = Color(0xFF10B981)
    val context = LocalContext.current

    LaunchedEffect(createState) {
        if (createState is BusinessCreateState.Success) {
            Toast.makeText(context, "The new shop has been added", Toast.LENGTH_SHORT).show()
            viewModel.loadBusinesses()
            viewModel.resetCreateState()
        }
    }

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("Register Your Shop", style = MaterialTheme.typography.headlineLarge, color = MaterialTheme.colorScheme.primary)
            Spacer(modifier = Modifier.height(8.dp))
            Text("Set up your business to get started with Duka POS", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(modifier = Modifier.height(32.dp))

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Shop Name") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
            Spacer(modifier = Modifier.height(16.dp))

            ExposedDropdownMenuBox(
                expanded = expanded,
                onExpandedChange = { expanded = !expanded },
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedTextField(
                    value = businessType,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Business Type") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .menuAnchor(MenuAnchorType.PrimaryNotEditable, true)
                )
                ExposedDropdownMenu(
                    expanded = expanded,
                    onDismissRequest = { expanded = false }
                ) {
                    businessTypes.forEach { type ->
                        DropdownMenuItem(
                            text = { Text(type) },
                            onClick = {
                                businessType = type
                                expanded = false
                            }
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))

            OutlinedTextField(
                value = location,
                onValueChange = { location = it },
                label = { Text("Location") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
            Spacer(modifier = Modifier.height(16.dp))

            OutlinedTextField(
                value = contactPhone,
                onValueChange = { contactPhone = it },
                label = { Text("Contact Phone") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone)
            )
            Spacer(modifier = Modifier.height(24.dp))

            when (createState) {
                is BusinessCreateState.Error -> Text((createState as BusinessCreateState.Error).message, color = MaterialTheme.colorScheme.error)
                else -> {}
            }

            Button(
                onClick = {
                    if (name.isNotBlank() && location.isNotBlank() && contactPhone.isNotBlank() && createState !is BusinessCreateState.Loading) {
                        viewModel.createBusiness(name, businessType, location, contactPhone, currencyCode)
                    }
                },
                enabled = createState !is BusinessCreateState.Loading,
                modifier = Modifier.fillMaxWidth().height(50.dp),
                colors = ButtonDefaults.buttonColors(containerColor = emeraldAccent)
            ) {
                if (createState is BusinessCreateState.Loading) {
                    CircularProgressIndicator(color = Color.White, modifier = Modifier.size(24.dp))
                } else {
                    Text("Create Business & Start Trial")
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            TextButton(onClick = onNavigateToAcceptInvitation) {
                Text("Have an invite token? Join existing shop", color = emeraldAccent)
            }
        }
    }
}
