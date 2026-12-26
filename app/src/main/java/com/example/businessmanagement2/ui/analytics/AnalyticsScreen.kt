package com.example.businessmanagement2.ui.analytics

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.businessmanagement2.util.BigDecimalFormatting
import com.example.businessmanagement2.util.QuantityUnit
import java.math.BigDecimal

@Composable
fun AnalyticsScreen(
    viewModel: AnalyticsViewModel = hiltViewModel(),
    onNavigateToReceiveStock: (String) -> Unit
) {
    val activeBusiness by viewModel.activeBusiness.collectAsState()
    val selectedDays by viewModel.selectedDays.collectAsState()
    val selectedGranularity by viewModel.selectedGranularity.collectAsState()
    val salesAnalytics by viewModel.salesAnalytics.collectAsState()
    val productAnalytics by viewModel.productAnalytics.collectAsState()
    val recommendations by viewModel.recommendations.collectAsState()
    val uiState by viewModel.uiState.collectAsState()
    val isOffline by viewModel.isOffline.collectAsState()

    LaunchedEffect(activeBusiness) {
        if (activeBusiness != null) {
            viewModel.loadAllAnalytics()
        }
    }

    val graphiteBg = Color(0xFF0F1115)
    val charcoalCard = Color(0xFF1A1D24)
    val emeraldAccent = Color(0xFF10B981)
    val isOwner = activeBusiness?.role == "OWNER"

    Surface(modifier = Modifier.fillMaxSize(), color = graphiteBg) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            Text("Business Analytics & Insights", style = MaterialTheme.typography.headlineMedium, color = Color.White)
            Spacer(modifier = Modifier.height(16.dp))

            if (isOffline) {
                Surface(
                    color = Color.Yellow.copy(alpha = 0.2f),
                    modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                    shape = MaterialTheme.shapes.small
                ) {
                    Text(
                        "Offline • showing saved data",
                        modifier = Modifier.padding(12.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.Yellow
                    )
                }
            }

            // Period & Granularity Controls
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(7 to "7D", 14 to "14D", 30 to "30D").forEach { (days, label) ->
                    FilterChip(
                        selected = selectedDays == days,
                        onClick = { viewModel.setPeriod(days) },
                        label = { Text(label) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("DAILY" to "Daily", "WEEKLY" to "Weekly", "MONTHLY" to "Monthly").forEach { (valStr, label) ->
                    FilterChip(
                        selected = selectedGranularity == valStr,
                        onClick = { viewModel.setGranularity(valStr) },
                        label = { Text(label) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            when (uiState) {
                is AnalyticsUiState.Loading -> {
                    Box(modifier = Modifier.fillMaxWidth().height(200.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = emeraldAccent)
                    }
                }
                is AnalyticsUiState.Error -> {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text((uiState as AnalyticsUiState.Error).message, color = MaterialTheme.colorScheme.error)
                        Spacer(modifier = Modifier.height(8.dp))
                        Button(onClick = { viewModel.loadAllAnalytics() }) {
                            Text("Retry")
                        }
                    }
                }
                is AnalyticsUiState.Content -> {
                    // Sales & Profit Section
                    Card(
                        colors = CardDefaults.cardColors(containerColor = charcoalCard),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text("Sales & Profit Overview", style = MaterialTheme.typography.titleMedium, color = emeraldAccent)
                            Spacer(modifier = Modifier.height(12.dp))
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Column {
                                    Text("Total Revenue", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                                    Text(BigDecimalFormatting.formatKes(salesAnalytics?.totalRevenue), style = MaterialTheme.typography.headlineSmall, color = Color.White)
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text("Sales Count", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                                    Text("${salesAnalytics?.totalSalesCount ?: 0}", style = MaterialTheme.typography.headlineSmall, color = Color.White)
                                }
                            }

                            if (isOwner) {
                                Spacer(modifier = Modifier.height(16.dp))
                                HorizontalDivider(color = Color.DarkGray)
                                Spacer(modifier = Modifier.height(16.dp))
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Column {
                                        Text("Gross Profit", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                                        Text(BigDecimalFormatting.formatKes(salesAnalytics?.totalGrossProfit), style = MaterialTheme.typography.titleLarge, color = emeraldAccent)
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text("Gross Margin", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                                        Text("${salesAnalytics?.overallGrossMarginPercent ?: BigDecimal.ZERO}%", style = MaterialTheme.typography.titleLarge, color = Color.White)
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // Closing Summary: Cash Drawer vs M-Pesa Till Total
                    val salesEntities by viewModel.salesFlow.collectAsState()
                    val cashSalesTotal = salesEntities.filter { it.paymentMethod.contains("CASH", ignoreCase = true) }.fold(BigDecimal.ZERO) { acc, s -> acc.add(s.totalAmount) }
                    val mpesaSalesTotal = salesEntities.filter { it.paymentMethod.contains("MPESA", ignoreCase = true) || it.paymentMethod.contains("TILL", ignoreCase = true) }.fold(BigDecimal.ZERO) { acc, s -> acc.add(s.totalAmount) }

                    Card(
                        colors = CardDefaults.cardColors(containerColor = charcoalCard),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text("Payment Summary (Closing / Reconciliation)", style = MaterialTheme.typography.titleMedium, color = Color.White)
                            Spacer(modifier = Modifier.height(12.dp))
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Column {
                                    Text("Cash Drawer Total", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                                    Text(BigDecimalFormatting.formatKes(cashSalesTotal), style = MaterialTheme.typography.titleLarge, color = Color.White)
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text("M-Pesa Till Total", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                                    Text(BigDecimalFormatting.formatKes(mpesaSalesTotal), style = MaterialTheme.typography.titleLarge, color = emeraldAccent)
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    // Product Performance Section
                    Text("Product Performance", style = MaterialTheme.typography.titleMedium, color = Color.White)
                    Spacer(modifier = Modifier.height(8.dp))

                    productAnalytics?.bestSelling?.firstOrNull()?.let { top ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = charcoalCard),
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text("Best-Selling: ${top.productName}", style = MaterialTheme.typography.titleSmall, color = emeraldAccent)
                                Text("Quantity Sold: ${top.quantitySold} • Revenue: ${BigDecimalFormatting.formatKes(top.revenue)}", style = MaterialTheme.typography.bodyMedium, color = Color.White)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    // Restocking Recommendations Section
                    Text("Restock Recommendations", style = MaterialTheme.typography.titleMedium, color = Color.White)
                    Spacer(modifier = Modifier.height(8.dp))

                    val recList = recommendations?.recommendations?.filter { it.urgencyLevel != "HEALTHY" } ?: emptyList()

                    if (recList.isEmpty()) {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = charcoalCard),
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                        ) {
                            Text(
                                "All stock levels are healthy. No items need restocking.",
                                modifier = Modifier.padding(16.dp),
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.Gray
                            )
                        }
                    } else {
                        recList.forEach { rec ->
                            val unit = QuantityUnit.fromString(rec.baseUnit)
                            val formattedStock = BigDecimalFormatting.formatQuantity(rec.currentStock, unit)
                            val formattedRestock = BigDecimalFormatting.formatQuantity(rec.recommendedRestockQuantity, unit)

                            Card(
                                colors = CardDefaults.cardColors(containerColor = charcoalCard),
                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                            ) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text(rec.productName, style = MaterialTheme.typography.titleSmall, color = Color.White)
                                        Surface(
                                            color = when (rec.urgencyLevel) {
                                                "CRITICAL_NEGATIVE" -> Color.Red.copy(alpha = 0.2f)
                                                "LOW_OR_SOON" -> Color.Yellow.copy(alpha = 0.2f)
                                                else -> emeraldAccent.copy(alpha = 0.2f)
                                            },
                                            shape = MaterialTheme.shapes.small
                                        ) {
                                            Text(rec.urgencyLevel, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp), style = MaterialTheme.typography.labelSmall, color = Color.White)
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text("Current Stock: $formattedStock", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                                    Text("Recommended Restock: $formattedRestock", style = MaterialTheme.typography.bodyMedium, color = emeraldAccent)
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(rec.reason, style = MaterialTheme.typography.bodySmall, color = Color.LightGray)
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Button(
                                        onClick = { onNavigateToReceiveStock(rec.productId) },
                                        colors = ButtonDefaults.buttonColors(containerColor = emeraldAccent)
                                    ) {
                                        Text("Receive Stock")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
