package com.example.businessmanagement2.ui.more

import android.app.DatePickerDialog
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.businessmanagement2.data.local.entity.ReceiptTenderEntity
import com.example.businessmanagement2.data.local.entity.SaleEntity
import com.example.businessmanagement2.data.local.entity.SaleItemEntity
import com.example.businessmanagement2.ui.pos.PosViewModel
import com.example.businessmanagement2.util.BigDecimalFormatting
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun TransactionsScreen(
    viewModel: PosViewModel = hiltViewModel(),
    onNavigateBack: () -> Unit
) {
    val allSales by viewModel.allLocalSales.collectAsState()
    val coroutineScope = rememberCoroutineScope()
    val context = LocalContext.current

    var selectedFilterDate by remember { mutableStateOf<String?>(null) }
    var selectedSaleDetails by remember { mutableStateOf<Pair<SaleEntity, Pair<List<SaleItemEntity>, List<ReceiptTenderEntity>>>?>(null) }
    var visibleLimit by remember { mutableStateOf(20) }

    val graphiteBg = Color(0xFF0F1115)
    val charcoalCard = Color(0xFF1A1D24)
    val emeraldAccent = Color(0xFF10B981)

    val dateFormatIso = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US).apply {
        timeZone = TimeZone.getTimeZone("UTC")
    }
    val dateHeaderFormat = SimpleDateFormat("EEE, dd MMM yyyy", Locale.ENGLISH).apply {
        timeZone = TimeZone.getDefault()
    }
    val dateKeyFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
        timeZone = TimeZone.getDefault()
    }
    val timeOnlyFormat = SimpleDateFormat("HH:mm", Locale.ENGLISH).apply {
        timeZone = TimeZone.getDefault()
    }

    val filteredSales = remember(allSales, selectedFilterDate) {
        if (selectedFilterDate.isNullOrBlank()) {
            allSales
        } else {
            allSales.filter { sale ->
                try {
                    val d = dateFormatIso.parse(sale.soldAt)
                    if (d != null) dateKeyFormat.format(d) == selectedFilterDate else false
                } catch (e: Exception) {
                    false
                }
            }
        }
    }

    val pagedSales = remember(filteredSales, visibleLimit) {
        filteredSales.take(visibleLimit)
    }

    val groupedSales = remember(pagedSales) {
        pagedSales.groupBy { sale ->
            try {
                val d = dateFormatIso.parse(sale.soldAt)
                if (d != null) dateHeaderFormat.format(d) else "Other"
            } catch (e: Exception) {
                "Other"
            }
        }
    }

    Surface(modifier = Modifier.fillMaxSize(), color = graphiteBg) {
        Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(onClick = onNavigateBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                }
                Text("Transactions & Receipts", style = MaterialTheme.typography.titleMedium, color = Color.White)
                Spacer(modifier = Modifier.width(48.dp))
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = {
                        val cal = Calendar.getInstance()
                        DatePickerDialog(
                            context,
                            { _, year, month, dayOfMonth ->
                                val selCal = Calendar.getInstance().apply {
                                    set(year, month, dayOfMonth)
                                }
                                selectedFilterDate = dateKeyFormat.format(selCal.time)
                            },
                            cal.get(Calendar.YEAR),
                            cal.get(Calendar.MONTH),
                            cal.get(Calendar.DAY_OF_MONTH)
                        ).show()
                    }
                ) {
                    Icon(Icons.Default.CalendarToday, contentDescription = "Pick Date", modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (selectedFilterDate != null) "Date: $selectedFilterDate" else "Filter by Date",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }

                if (selectedFilterDate != null) {
                    TextButton(onClick = { selectedFilterDate = null }) {
                        Icon(Icons.Default.Close, contentDescription = "Clear Filter", modifier = Modifier.size(16.dp), tint = Color.Red)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Clear", color = Color.Red, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (filteredSales.isEmpty()) {
                Box(modifier = Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                    Text("No transactions found.", style = MaterialTheme.typography.bodyMedium, color = Color.Gray)
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize().weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    groupedSales.forEach { entry ->
                        val dateHeader = entry.key
                        val salesInGroup = entry.value

                        stickyHeader {
                            Surface(
                                color = Color(0xFF1E222B),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = dateHeader,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = emeraldAccent
                                )
                            }
                        }

                        items(salesInGroup) { sale ->
                            val timeStr = try {
                                val d = dateFormatIso.parse(sale.soldAt)
                                if (d != null) timeOnlyFormat.format(d) else ""
                            } catch (e: Exception) {
                                ""
                            }

                            Card(
                                colors = CardDefaults.cardColors(containerColor = charcoalCard),
                                modifier = Modifier.fillMaxWidth().clickable {
                                    coroutineScope.launch {
                                        val details = viewModel.getSaleDetails(sale.id)
                                        selectedSaleDetails = sale to details
                                    }
                                }
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(sale.receiptNumber, style = MaterialTheme.typography.titleSmall, color = Color.White)
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = "Time: $timeStr • Status: ${sale.status}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Color.Gray
                                        )
                                    }
                                    Text(
                                        text = BigDecimalFormatting.formatKes(sale.totalAmount),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = emeraldAccent
                                    )
                                }
                            }
                        }
                    }

                    if (filteredSales.size > visibleLimit) {
                        item {
                            Button(
                                onClick = { visibleLimit += 20 },
                                modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = charcoalCard)
                            ) {
                                Text("Load More (${filteredSales.size - visibleLimit} remaining)", color = emeraldAccent)
                            }
                        }
                    }
                }
            }
        }

        // Sale Details Modal
        selectedSaleDetails?.let { (sale, details) ->
            val (items, tenders) = details
            AlertDialog(
                onDismissRequest = { selectedSaleDetails = null },
                title = { Text("Receipt #${sale.receiptNumber}") },
                text = {
                    Column(
                        modifier = Modifier.fillMaxWidth().heightIn(max = 400.dp).verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("Total Amount: ${BigDecimalFormatting.formatKes(sale.totalAmount)}", style = MaterialTheme.typography.titleSmall, color = emeraldAccent)
                        Text("Status: ${sale.status}", style = MaterialTheme.typography.bodySmall, color = Color.White)
                        Text("Payment Method: ${sale.paymentMethod}", style = MaterialTheme.typography.bodySmall, color = Color.Gray)

                        Spacer(modifier = Modifier.height(6.dp))
                        HorizontalDivider(color = Color.DarkGray)
                        Spacer(modifier = Modifier.height(6.dp))

                        Text("Items Purchased:", style = MaterialTheme.typography.labelMedium, color = Color.White)
                        items.forEach { item ->
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("${item.productNameSnapshot} (${item.inputQuantity} ${item.inputUnit})", style = MaterialTheme.typography.bodySmall, color = Color.LightGray)
                                Text(BigDecimalFormatting.formatKes(item.lineTotal), style = MaterialTheme.typography.bodySmall, color = Color.White)
                            }
                        }

                        if (tenders.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(6.dp))
                            HorizontalDivider(color = Color.DarkGray)
                            Spacer(modifier = Modifier.height(6.dp))

                            Text("Payments Added:", style = MaterialTheme.typography.labelMedium, color = Color.White)
                            tenders.forEach { t ->
                                val label = if (t.tenderType == "MPESA_TILL") "M-Pesa" else if (t.tenderType == "CASH") "Cash" else t.tenderType
                                Text("• $label${if (t.mpesaReceiptCode != null) " (${t.mpesaReceiptCode})" else ""}: ${BigDecimalFormatting.formatKes(t.amount)}", style = MaterialTheme.typography.bodySmall, color = Color.LightGray)
                            }
                        }
                    }
                },
                confirmButton = {
                    Button(onClick = { selectedSaleDetails = null }) {
                        Text("Close")
                    }
                }
            )
        }
    }
}
