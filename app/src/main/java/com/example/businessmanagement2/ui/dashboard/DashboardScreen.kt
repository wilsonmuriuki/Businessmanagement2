package com.example.businessmanagement2.ui.dashboard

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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@Composable
fun DashboardScreen(
    viewModel: DashboardViewModel = hiltViewModel(),
    onNavigateToPos: (Boolean) -> Unit,
    onNavigateToInventory: (String) -> Unit,
    onNavigateToAnalytics: () -> Unit,
    onNavigateToScanner: () -> Unit = { onNavigateToPos(true) }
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
                        text = activeBusiness?.name ?: "Ruvo Store",
                        style = MaterialTheme.typography.headlineMedium,
                        color = Color.White
                    )
                    Text(
                        text = "Role: ${activeBusiness?.role ?: "OWNER"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.Gray
                    )
                }
                IconButton(onClick = { viewModel.loadDashboard() }) {
                    Icon(Icons.Default.Refresh, contentDescription = "Refresh", tint = emeraldAccent)
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            when (uiState) {
                is DashboardUiState.Loading -> {
                    Box(modifier = Modifier.fillMaxWidth().height(200.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = emeraldAccent)
                    }
                }
                is DashboardUiState.Error -> {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text((uiState as DashboardUiState.Error).message, color = MaterialTheme.colorScheme.error)
                        Spacer(modifier = Modifier.height(8.dp))
                        Button(onClick = { viewModel.loadDashboard() }) {
                            Text("Retry")
                        }
                    }
                }
                is DashboardUiState.Content -> {
                    val dash = (uiState as DashboardUiState.Content).dashboard

                    // Filter out "System operating normally..." banner, keeping real errors & warnings
                    val realAlerts = dash.alerts.filterNot {
                        it.contains("operating normally", ignoreCase = true) || it.contains("normal", ignoreCase = true)
                    }

                    if (realAlerts.isNotEmpty()) {
                        realAlerts.forEach { alertMsg ->
                            val isErrorOrWarning = alertMsg.contains("Error", ignoreCase = true) ||
                                    alertMsg.contains("Failed", ignoreCase = true) ||
                                    alertMsg.contains("Warning", ignoreCase = true)
                            val isOffline = alertMsg.contains("Offline", ignoreCase = true)

                            val cardBg = when {
                                isErrorOrWarning -> Color.Red.copy(alpha = 0.15f)
                                isOffline -> Color.Yellow.copy(alpha = 0.15f)
                                else -> Color(0xFF252932)
                            }
                            val textColor = when {
                                isErrorOrWarning -> Color.Red
                                isOffline -> Color.Yellow
                                else -> Color.LightGray
                            }

                            Surface(
                                color = cardBg,
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
                            ) {
                                Text(
                                    text = alertMsg,
                                    modifier = Modifier.padding(12.dp),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = textColor
                                )
                            }
                        }
                    }

                    // Key Metrics Cards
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
                                    Text("Weekly Sales", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                                    Text("${dash.weeklySalesCount}", style = MaterialTheme.typography.headlineSmall, color = Color.White)
                                }
                            }

                            if (dash.weeklyGrossProfit != null || dash.inventoryValuation != null) {
                                Spacer(modifier = Modifier.height(12.dp))
                                HorizontalDivider(color = Color.DarkGray)
                                Spacer(modifier = Modifier.height(12.dp))

                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    dash.weeklyGrossProfit?.let { profit ->
                                        Column {
                                            Text("Weekly Gross Profit", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                                            Text(BigDecimalFormatting.formatKes(profit), style = MaterialTheme.typography.titleLarge, color = emeraldAccent)
                                        }
                                    }
                                    dash.inventoryValuation?.let { valAmt ->
                                        Column(horizontalAlignment = Alignment.End) {
                                            Text("Inventory Valuation", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                                            Text(BigDecimalFormatting.formatKes(valAmt), style = MaterialTheme.typography.titleLarge, color = Color.White)
                                        }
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
                                onClick = onNavigateToScanner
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
                                onClick = { onNavigateToInventory("catalog") }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    // Recent Transactions List
                    if (dash.recentTransactions.isNotEmpty()) {
                        Text("Recent Transactions", style = MaterialTheme.typography.titleMedium, color = Color.White)
                        Spacer(modifier = Modifier.height(8.dp))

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
                                        Text(tx.receiptNumber, style = MaterialTheme.typography.titleSmall, color = Color.White)
                                        Text(
                                            formatLocalTransactionTime(tx.createdAt),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Color.Gray
                                        )
                                        if (!tx.mpesaCodes.isNullOrEmpty()) {
                                            Text(
                                                text = "M-Pesa: ${tx.mpesaCodes.joinToString(", ")}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = emeraldAccent
                                            )
                                        }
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

private fun formatLocalTransactionTime(isoStr: String): String {
    val date = parseIsoTimestamp(isoStr) ?: return isoStr.take(16).replace("T", " ")
    val outputFmt = SimpleDateFormat("dd MMM, HH:mm", Locale.ENGLISH)
    outputFmt.timeZone = TimeZone.getDefault()
    return outputFmt.format(date)
}

private fun parseIsoTimestamp(isoStr: String): Date? {
    if (isoStr.isBlank()) return null
    return try {
        val normalized = if (isoStr.contains(".")) {
            val parts = isoStr.split(".")
            val datePart = parts[0]
            val rest = parts[1]
            val tzChar = rest.find { it == 'Z' || it == '+' || it == '-' } ?: 'Z'
            val fracNumStr = rest.takeWhile { it.isDigit() }
            val millisStr = if (fracNumStr.length >= 3) fracNumStr.substring(0, 3) else fracNumStr.padEnd(3, '0')
            "$datePart.$millisStr$tzChar"
        } else {
            isoStr
        }
        val fmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        fmt.parse(normalized)
    } catch (e: Exception) {
        try {
            val fmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }
            fmt.parse(isoStr.replace(Regex("\\.\\d+"), ""))
        } catch (ex: Exception) {
            null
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
    Card(
        colors = CardDefaults.cardColors(containerColor = Color(0xFF1A1D24)),
        onClick = onClick,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(16.dp).fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(icon, contentDescription = title, tint = Color(0xFF10B981), modifier = Modifier.size(32.dp))
            Spacer(modifier = Modifier.height(8.dp))
            Text(title, style = MaterialTheme.typography.labelLarge, color = Color.White)
        }
    }
}
