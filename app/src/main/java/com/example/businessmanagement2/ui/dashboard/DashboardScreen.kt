package com.example.businessmanagement2.ui.dashboard

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.businessmanagement2.util.BigDecimalFormatting

@Composable
fun DashboardScreen(
    viewModel: DashboardViewModel = hiltViewModel(),
    onNavigateToPos: (Boolean) -> Unit,
    onNavigateToInventory: (String) -> Unit,
    onNavigateToAnalytics: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()
    val activeBusiness by viewModel.activeBusiness.collectAsState()

    LaunchedEffect(Unit) {
        viewModel.loadDashboard()
    }

    val graphiteBg = Color(0xFF0F1115)
    val charcoalCard = Color(0xFF1A1D24)
    val emeraldAccent = Color(0xFF10B981)

    Surface(modifier = Modifier.fillMaxSize(), color = graphiteBg) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = activeBusiness?.name ?: "Duka Shop",
                        style = MaterialTheme.typography.headlineMedium,
                        color = Color.White
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Surface(
                        color = if (activeBusiness?.role == "OWNER") emeraldAccent.copy(alpha = 0.2f) else Color.Gray.copy(alpha = 0.2f),
                        shape = MaterialTheme.shapes.small
                    ) {
                        Text(
                            text = activeBusiness?.role ?: "EMPLOYEE",
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (activeBusiness?.role == "OWNER") emeraldAccent else Color.LightGray
                        )
                    }
                }

                IconButton(onClick = { viewModel.loadDashboard() }) {
                    Icon(Icons.Default.Refresh, contentDescription = "Refresh", tint = emeraldAccent)
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            when (val state = uiState) {
                is DashboardUiState.Loading -> {
                    Box(modifier = Modifier.fillMaxWidth().height(200.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = emeraldAccent)
                    }
                }
                is DashboardUiState.Error -> {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = charcoalCard),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text("Failed to load dashboard: ${state.message}", color = MaterialTheme.colorScheme.error)
                            Spacer(modifier = Modifier.height(8.dp))
                            Button(onClick = { viewModel.loadDashboard() }) {
                                Text("Retry")
                            }
                        }
                    }
                }
                is DashboardUiState.Content -> {
                    val dash = state.dashboard
                    val isOwner = activeBusiness?.role == "OWNER"

                    // Primary Hero Card (Weekly Overview)
                    Card(
                        colors = CardDefaults.cardColors(containerColor = charcoalCard),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text("Weekly Overview", style = MaterialTheme.typography.titleMedium, color = emeraldAccent)
                            Spacer(modifier = Modifier.height(12.dp))
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Column {
                                    Text("Weekly Revenue", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                                    Text(BigDecimalFormatting.formatKes(dash.weeklyRevenue), style = MaterialTheme.typography.headlineSmall, color = Color.White)
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text("Sales Count", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                                    Text("${dash.weeklySalesCount}", style = MaterialTheme.typography.headlineSmall, color = Color.White)
                                }
                            }

                            if (isOwner) {
                                Spacer(modifier = Modifier.height(16.dp))
                                HorizontalDivider(color = Color.DarkGray)
                                Spacer(modifier = Modifier.height(16.dp))
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Column {
                                        Text("Weekly Gross Profit", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                                        Text(BigDecimalFormatting.formatKes(dash.weeklyGrossProfit), style = MaterialTheme.typography.titleLarge, color = emeraldAccent)
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text("Inventory Valuation", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                                        Text(BigDecimalFormatting.formatKes(dash.inventoryValuation), style = MaterialTheme.typography.titleLarge, color = Color.White)
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    // Quick Actions Grid
                    Text("Quick Actions", style = MaterialTheme.typography.titleMedium, color = Color.White)
                    Spacer(modifier = Modifier.height(12.dp))

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            QuickActionButton(
                                title = "Scan",
                                icon = Icons.Default.QrCodeScanner,
                                modifier = Modifier.weight(1f),
                                onClick = { onNavigateToPos(true) }
                            )
                            QuickActionButton(
                                title = "Record Sale",
                                icon = Icons.Default.PointOfSale,
                                modifier = Modifier.weight(1f),
                                onClick = { onNavigateToPos(false) }
                            )
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            QuickActionButton(
                                title = "Add Product",
                                icon = Icons.Default.AddBox,
                                modifier = Modifier.weight(1f),
                                onClick = { onNavigateToInventory("add_product") }
                            )
                            QuickActionButton(
                                title = "Add Stock",
                                icon = Icons.Default.AddCircle,
                                modifier = Modifier.weight(1f),
                                onClick = { onNavigateToInventory("stock_in") }
                            )
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            QuickActionButton(
                                title = "View Inventory",
                                icon = Icons.Default.Inventory,
                                modifier = Modifier.weight(1f),
                                onClick = { onNavigateToInventory("list") }
                            )
                            QuickActionButton(
                                title = "View Analytics",
                                icon = Icons.Default.Analytics,
                                modifier = Modifier.weight(1f),
                                onClick = { onNavigateToAnalytics() }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    // Alerts & Stock Watch
                    if (dash.alerts.isNotEmpty()) {
                        Text("System Alerts", style = MaterialTheme.typography.titleMedium, color = Color.White)
                        Spacer(modifier = Modifier.height(8.dp))
                        dash.alerts.forEach { alert ->
                            Card(
                                colors = CardDefaults.cardColors(containerColor = charcoalCard),
                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                            ) {
                                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Info, contentDescription = null, tint = emeraldAccent)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(alert, style = MaterialTheme.typography.bodyMedium, color = Color.White)
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(20.dp))
                    }

                    // Recent Transactions
                    Text("Recent Transactions", style = MaterialTheme.typography.titleMedium, color = Color.White)
                    Spacer(modifier = Modifier.height(8.dp))
                    if (dash.recentTransactions.isEmpty()) {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = charcoalCard),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                                Text("No sales recorded yet. Start selling using POS!", style = MaterialTheme.typography.bodyMedium, color = Color.Gray)
                            }
                        }
                    } else {
                        dash.recentTransactions.forEach { tx ->
                            Card(
                                colors = CardDefaults.cardColors(containerColor = charcoalCard),
                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text("Receipt #${tx.receiptNumber}", style = MaterialTheme.typography.bodyMedium, color = Color.White)
                                        Text(tx.createdAt, style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                                    }
                                    Text(BigDecimalFormatting.formatKes(tx.totalAmount), style = MaterialTheme.typography.titleMedium, color = emeraldAccent)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun QuickActionButton(
    title: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val charcoalCard = Color(0xFF1A1D24)
    val emeraldAccent = Color(0xFF10B981)

    Card(
        colors = CardDefaults.cardColors(containerColor = charcoalCard),
        modifier = modifier
            .height(80.dp)
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(8.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(icon, contentDescription = title, tint = emeraldAccent)
            Spacer(modifier = Modifier.height(4.dp))
            Text(title, style = MaterialTheme.typography.bodySmall, color = Color.White)
        }
    }
}
