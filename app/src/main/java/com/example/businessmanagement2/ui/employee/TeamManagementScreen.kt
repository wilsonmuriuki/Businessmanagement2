package com.example.businessmanagement2.ui.employee

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.businessmanagement2.data.remote.TeamMemberDto

@Composable
fun TeamManagementScreen(
    viewModel: EmployeeViewModel = hiltViewModel(),
    onNavigateBack: () -> Unit
) {
    val members by viewModel.members.collectAsState()
    val invitations by viewModel.invitations.collectAsState()
    val uiState by viewModel.uiState.collectAsState()
    val activeBusiness by viewModel.activeBusiness.collectAsState()

    var showInviteDialog by remember { mutableStateOf(false) }
    var inviteEmail by remember { mutableStateOf("") }
    var canReceiveStock by remember { mutableStateOf(true) }
    var canAdjustStock by remember { mutableStateOf(false) }
    var canManageProducts by remember { mutableStateOf(false) }
    var canInviteEmployees by remember { mutableStateOf(false) }

    var selectedMemberForEdit by remember { mutableStateOf<TeamMemberDto?>(null) }

    val graphiteBg = Color(0xFF0F1115)
    val charcoalCard = Color(0xFF1A1D24)
    val emeraldAccent = Color(0xFF10B981)

    Surface(modifier = Modifier.fillMaxSize(), color = graphiteBg) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Team Management", style = MaterialTheme.typography.headlineMedium, color = Color.White)
                if (activeBusiness?.role == "OWNER") {
                    Button(
                        onClick = { showInviteDialog = true },
                        colors = ButtonDefaults.buttonColors(containerColor = emeraldAccent)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Invite Employee")
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text("Active Team Members", style = MaterialTheme.typography.titleMedium, color = emeraldAccent)
            Spacer(modifier = Modifier.height(8.dp))

            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                items(members) { member ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = charcoalCard),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                if (activeBusiness?.role == "OWNER" && member.role != "OWNER") {
                                    selectedMemberForEdit = member
                                }
                            }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Person, contentDescription = null, tint = emeraldAccent)
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(member.fullName, style = MaterialTheme.typography.titleMedium, color = Color.White)
                                    Text(member.email, style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                                }
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Surface(
                                    color = if (member.role == "OWNER") emeraldAccent.copy(alpha = 0.2f) else Color.Gray.copy(alpha = 0.2f),
                                    shape = MaterialTheme.shapes.small
                                ) {
                                    Text(member.role, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp), style = MaterialTheme.typography.labelSmall, color = Color.White)
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(member.status, style = MaterialTheme.typography.bodySmall, color = if (member.status == "ACTIVE") emeraldAccent else Color.Red)
                            }
                        }
                    }
                }
            }

            if (invitations.isNotEmpty()) {
                Spacer(modifier = Modifier.height(16.dp))
                Text("Pending Invitations", style = MaterialTheme.typography.titleMedium, color = Color.Yellow)
                Spacer(modifier = Modifier.height(8.dp))
                LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.height(120.dp)) {
                    items(invitations) { inv ->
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
                                    Text(inv.invitedEmail, style = MaterialTheme.typography.bodyMedium, color = Color.White)
                                    Text("Expires: ${inv.expiresAt}", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                                }
                                TextButton(onClick = { viewModel.revokeInvitation(inv.id) }) {
                                    Text("Revoke", color = Color.Red)
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            TextButton(onClick = onNavigateBack, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                Text("Back", color = Color.Gray)
            }
        }

        // Invite Dialog
        if (showInviteDialog) {
            AlertDialog(
                onDismissRequest = { showInviteDialog = false },
                title = { Text("Invite Employee") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = inviteEmail,
                            onValueChange = { inviteEmail = it },
                            label = { Text("Employee Email") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text("Permissions:", style = MaterialTheme.typography.titleSmall)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = canReceiveStock, onCheckedChange = { canReceiveStock = it })
                            Text("Receive Stock")
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = canAdjustStock, onCheckedChange = { canAdjustStock = it })
                            Text("Adjust & Count Stock")
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = canManageProducts, onCheckedChange = { canManageProducts = it })
                            Text("Manage Products")
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = canInviteEmployees, onCheckedChange = { canInviteEmployees = it })
                            Text("Invite Employees")
                        }

                        if (uiState is EmployeeUiState.InvitationCreated) {
                            val token = (uiState as EmployeeUiState.InvitationCreated).devToken
                            if (token != null) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Text("Dev Invite Token (copyable):", style = MaterialTheme.typography.bodySmall, color = emeraldAccent)
                                Text(token, style = MaterialTheme.typography.bodyMedium, color = Color.White)
                            }
                        }
                    }
                },
                confirmButton = {
                    Button(onClick = {
                        if (inviteEmail.isNotBlank()) {
                            val perms = mapOf(
                                "canReceiveStock" to canReceiveStock,
                                "canAdjustStock" to canAdjustStock,
                                "canManageProducts" to canManageProducts,
                                "canInviteEmployees" to canInviteEmployees
                            )
                            viewModel.createInvitation(inviteEmail.trim(), perms)
                        }
                    }) {
                        Text("Send Invite")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showInviteDialog = false }) {
                        Text("Close")
                    }
                }
            )
        }

        // Edit Member Dialog / Sheet for Owner
        selectedMemberForEdit?.let { member ->
            var newStatus by remember { mutableStateOf(member.status) }
            AlertDialog(
                onDismissRequest = { selectedMemberForEdit = null },
                title = { Text("Manage Member: ${member.fullName}") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Status: $newStatus")
                        Button(onClick = {
                            newStatus = if (newStatus == "ACTIVE") "SUSPENDED" else "ACTIVE"
                        }) {
                            Text(if (newStatus == "ACTIVE") "Suspend Access" else "Reactivate Access")
                        }
                    }
                },
                confirmButton = {
                    Button(onClick = {
                        viewModel.updateMember(member.userId, newStatus, null)
                        selectedMemberForEdit = null
                    }) {
                        Text("Save")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { selectedMemberForEdit = null }) {
                        Text("Cancel")
                    }
                }
            )
        }
    }
}
