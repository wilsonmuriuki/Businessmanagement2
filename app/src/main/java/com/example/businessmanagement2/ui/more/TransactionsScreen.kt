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
import com.example.businessmanagement2.data.mapper.ReceiptMapper
import com.example.businessmanagement2.data.model.ReceiptItemUiModel
import com.example.businessmanagement2.data.model.ReceiptTenderUiModel
import com.example.businessmanagement2.data.model.ReceiptUiModel
import com.example.businessmanagement2.data.model.SyncStatus
import com.example.businessmanagement2.ui.pos.PosViewModel
import com.example.businessmanagement2.util.BigDecimalFormatting
import com.example.businessmanagement2.util.TimeFormatting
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
    var selectedReceiptDetails by remember { mutableStateOf<ReceiptUiModel?>(null) }
    var visibleLimit by remember { mutableStateOf(20) }

    val graphiteBg = Color(0xFF0F1115)
    val charcoalCard = Color(0xFF1A1D24)
    val emeraldAccent = Color(0xFF10B981)

    val receipts = remember(allSales) {
        // Map local sales to unified ReceiptUiModel and deduplicate by receiptNumber / id
        val mapped = allSales.map { sale ->
            ReceiptMapper.fromLocal(sale, emptyList(), emptyList(), isSynced = true)
        }
        mapped.distinctBy { it.id }
    }

    val filteredReceipts = remember(receipts, selectedFilterDate) {
        if (selectedFilterDate.isNullOrBlank()) {
            receipts
        } else {
            receipts.filter { receipt ->
                val dateKey = TimeFormatting.formatDateKeyInNairobi(receipt.soldAt)
                dateKey == selectedFilterDate
            }
        }
    }

    val pagedReceipts = remember(filteredReceipts, visibleLimit) {
        filteredReceipts.take(visibleLimit)
    }

    val groupedReceipts = remember(pagedReceipts) {
        pagedReceipts.groupBy { receipt ->
            TimeFormatting.formatDateHeaderInNairobi(receipt.soldAt)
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
                        val cal = Calendar.getInstance(TimeZone.getTimeZone("Africa/Nairobi"))
                        DatePickerDialog(
                            context,
                            { _, year, month, dayOfMonth ->
                                val selCal = Calendar.getInstance(TimeZone.getTimeZone("Africa/Nairobi")).apply {
                                    set(year, month, dayOfMonth)
                                }
                                val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                                    timeZone = TimeZone.getTimeZone("Africa/Nairobi")
                                }
                                selectedFilterDate = fmt.format(selCal.time)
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
                        text = if (selectedFilterDate != null) "Date: $selectedFilterDate" else "Filter by Date (EAT)",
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

            if (filteredReceipts.isEmpty()) {
                Box(modifier = Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                    Text("No transactions found.", style = MaterialTheme.typography.bodyMedium, color = Color.Gray)
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize().weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    groupedReceipts.forEach { entry ->
                        val dateHeader = entry.key
                        val receiptsInGroup = entry.value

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

                        items(receiptsInGroup) { receipt ->
                            val timeStr = TimeFormatting.formatLocalTransactionTime(receipt.soldAt)

                            Card(
                                colors = CardDefaults.cardColors(containerColor = charcoalCard),
                                modifier = Modifier.fillMaxWidth().clickable {
                                    coroutineScope.launch {
                                        val (items, tenders) = viewModel.getSaleDetails(receipt.id)
                                        selectedReceiptDetails = receipt.copy(
                                            items = items.map {
                                                ReceiptItemUiModel(
                                                    productName = it.productNameSnapshot,
                                                    quantity = it.inputQuantity,
                                                    unit = it.inputUnit,
                                                    lineTotal = it.lineTotal
                                                )
                                            },
                                            tenders = tenders.map {
                                                ReceiptTenderUiModel(
                                                    tenderType = it.tenderType,
                                                    amount = it.amount,
                                                    mpesaReceiptCode = it.mpesaReceiptCode
                                                )
                                            }
                                        )
                                    }
                                }
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Text(receipt.receiptNumber, style = MaterialTheme.typography.titleSmall, color = Color.White)
                                            val (badgeText, badgeColor) = when (receipt.syncStatus) {
                                                SyncStatus.SYNCED -> "Synced" to emeraldAccent
                                                SyncStatus.PENDING -> "Pending" to Color.Yellow
                                                SyncStatus.FAILED -> "Failed" to Color.Red
                                            }
                                            Surface(
                                                color = badgeColor.copy(alpha = 0.2f),
                                                shape = MaterialTheme.shapes.extraSmall
                                            ) {
                                                Text(
                                                    text = badgeText,
                                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = badgeColor
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = "Time: $timeStr • Status: ${receipt.status}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Color.Gray
                                        )
                                    }
                                    Text(
                                        text = BigDecimalFormatting.formatKes(receipt.totalAmount),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = emeraldAccent
                                    )
                                }
                            }
                        }
                    }

                    if (filteredReceipts.size > visibleLimit) {
                        item {
                            Button(
                                onClick = { visibleLimit += 20 },
                                modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = charcoalCard)
                            ) {
                                Text("Load More (${filteredReceipts.size - visibleLimit} remaining)", color = emeraldAccent)
                            }
                        }
                    }
                }
            }
        }

        // Sale Details Modal
        selectedReceiptDetails?.let { receipt ->
            AlertDialog(
                onDismissRequest = { selectedReceiptDetails = null },
                title = { Text("Receipt #${receipt.receiptNumber}") },
                text = {
                    Column(
                        modifier = Modifier.fillMaxWidth().heightIn(max = 400.dp).verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("Total Amount: ${BigDecimalFormatting.formatKes(receipt.totalAmount)}", style = MaterialTheme.typography.titleSmall, color = emeraldAccent)
                        Text("Status: ${receipt.status}", style = MaterialTheme.typography.bodySmall, color = Color.White)
                        Text("Payment Method: ${receipt.paymentMethod}", style = MaterialTheme.typography.bodySmall, color = Color.Gray)

                        Spacer(modifier = Modifier.height(6.dp))
                        HorizontalDivider(color = Color.DarkGray)
                        Spacer(modifier = Modifier.height(6.dp))

                        Text("Items Purchased:", style = MaterialTheme.typography.labelMedium, color = Color.White)
                        receipt.items.forEach { item ->
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("${item.productName} (${item.quantity} ${item.unit})", style = MaterialTheme.typography.bodySmall, color = Color.LightGray)
                                Text(BigDecimalFormatting.formatKes(item.lineTotal), style = MaterialTheme.typography.bodySmall, color = Color.White)
                            }
                        }

                        if (receipt.tenders.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(6.dp))
                            HorizontalDivider(color = Color.DarkGray)
                            Spacer(modifier = Modifier.height(6.dp))

                            Text("Payments Added:", style = MaterialTheme.typography.labelMedium, color = Color.White)
                            receipt.tenders.forEach { t ->
                                val label = if (t.tenderType == "MPESA_TILL") "M-Pesa" else if (t.tenderType == "CASH") "Cash" else t.tenderType
                                Text("• $label${if (t.mpesaReceiptCode != null) " (${t.mpesaReceiptCode})" else ""}: ${BigDecimalFormatting.formatKes(t.amount)}", style = MaterialTheme.typography.bodySmall, color = Color.LightGray)
                            }
                        }
                    }
                },
                confirmButton = {
                    Button(onClick = { selectedReceiptDetails = null }) {
                        Text("Close")
                    }
                }
            )
        }
    }
}
