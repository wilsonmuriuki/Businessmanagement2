package com.example.businessmanagement2.ui.pos

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.businessmanagement2.data.remote.TenderRequest
import com.example.businessmanagement2.util.BigDecimalFormatting
import com.example.businessmanagement2.util.QuantityUnit
import java.math.BigDecimal
import java.math.RoundingMode

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PosScreen(
    autoLaunchScanner: Boolean = false,
    viewModel: PosViewModel = hiltViewModel(),
    onNavigateToScanner: () -> Unit = {}
) {
    val products by viewModel.products.collectAsState()
    val cartItems by viewModel.cartItems.collectAsState()
    val orderDiscount by viewModel.orderDiscount.collectAsState()
    val paymentMethod by viewModel.paymentMethod.collectAsState()
    val tenders by viewModel.tenders.collectAsState()
    val unmatchedTransactions by viewModel.unmatchedTransactions.collectAsState()
    val showAllTransactions by viewModel.showAllTransactions.collectAsState()
    val parkedSales by viewModel.parkedSales.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val lastCompletedSale by viewModel.lastCompletedSale.collectAsState()
    val notFoundBarcode by viewModel.notFoundBarcode.collectAsState()
    val uiState by viewModel.uiState.collectAsState()
    val activeBusiness by viewModel.activeBusiness.collectAsState()
    val tillNum = activeBusiness?.mpesaTillNumber?.takeIf { it.isNotBlank() } ?: activeBusiness?.tillNumber?.takeIf { it.isNotBlank() }

    var showReceiptDialog by remember { mutableStateOf(false) }
    var showConfirmDialog by remember { mutableStateOf(false) }
    var showTenderModal by remember { mutableStateOf(false) }
    var showQueueDialog by remember { mutableStateOf(false) }
    var showCartBottomSheet by remember { mutableStateOf(false) }
    var selectedItemForEdit by remember { mutableStateOf<CartItem?>(null) }
    var tenderIndexToRemove by remember { mutableStateOf<Int?>(null) }
    var showRemoveTenderDialog by remember { mutableStateOf(false) }

    val graphiteBg = Color(0xFF0F1115)
    val charcoalCard = Color(0xFF1A1D24)
    val emeraldAccent = Color(0xFF10B981)

    val subtotal = cartItems.fold(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)) { acc, item ->
        val lineTot = item.product.sellingPrice.multiply(item.quantity).setScale(2, RoundingMode.HALF_UP)
        acc.add(lineTot).setScale(2, RoundingMode.HALF_UP)
    }
    val grandTotal = subtotal.subtract(orderDiscount).max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP)
    val paidTenderTotal = tenders.fold(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)) { acc, t ->
        acc.add(t.amount).setScale(2, RoundingMode.HALF_UP)
    }
    val remainingBalance = grandTotal.subtract(paidTenderTotal).max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP)

    val matchReadyCount = parkedSales.count { sale ->
        unmatchedTransactions.any { tx -> tx.amount.compareTo(sale.totalAmount) == 0 }
    }

    LaunchedEffect(paymentMethod, remainingBalance, showTenderModal, parkedSales) {
        if (paymentMethod == "MPESA" || showTenderModal || parkedSales.isNotEmpty()) {
            viewModel.startPollingUnmatched(remainingBalance)
        } else {
            viewModel.stopPolling()
        }
    }

    LaunchedEffect(lastCompletedSale) {
        if (lastCompletedSale != null) {
            showReceiptDialog = true
        }
    }

    Surface(modifier = Modifier.fillMaxSize(), color = graphiteBg) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isNarrow = this.maxWidth < 600.dp

            Column(modifier = Modifier.fillMaxSize().padding(12.dp)) {
                // Banner alerts
                if (parkedSales.isNotEmpty()) {
                    Surface(
                        color = if (matchReadyCount > 0) Color(0xFF2E2A14) else Color(0xFF1E222B),
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp).clickable { showQueueDialog = true }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Default.HourglassEmpty, contentDescription = null, tint = if (matchReadyCount > 0) Color.Yellow else emeraldAccent, modifier = Modifier.size(18.dp))
                                Text("Queue (${parkedSales.size})${if (matchReadyCount > 0) " • Match Ready ($matchReadyCount)" else ""} - Tap to Resume", style = MaterialTheme.typography.bodyMedium, color = if (matchReadyCount > 0) Color.Yellow else emeraldAccent)
                            }
                            Icon(Icons.Default.ChevronRight, contentDescription = null, tint = Color.Gray)
                        }
                    }
                }

                if (notFoundBarcode != null) {
                    Surface(
                        color = Color.Yellow.copy(alpha = 0.2f),
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "No product found for barcode: $notFoundBarcode",
                                color = Color.Yellow,
                                style = MaterialTheme.typography.bodyMedium
                            )
                            IconButton(onClick = { viewModel.clearNotFoundBarcode() }) {
                                Icon(Icons.Default.Close, contentDescription = "Dismiss", tint = Color.Yellow)
                            }
                        }
                    }
                }

                if (uiState is PosUiState.Error && (uiState as PosUiState.Error).message.isNotBlank()) {
                    Surface(
                        color = Color.Red.copy(alpha = 0.2f),
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = (uiState as PosUiState.Error).message,
                                color = Color.Red,
                                style = MaterialTheme.typography.bodyMedium
                            )
                            IconButton(onClick = { viewModel.clearLastSale() }) {
                                Icon(Icons.Default.Close, contentDescription = "Dismiss", tint = Color.Red)
                            }
                        }
                    }
                }

                if (isNarrow) {
                    // Phone Layout (< 600dp): Full width product search & catalog, sticky bottom cart summary
                    Column(modifier = Modifier.weight(1f)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = { viewModel.searchQuery.value = it },
                                label = { Text("Search products...") },
                                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                                modifier = Modifier.weight(1f),
                                singleLine = true,
                                maxLines = 1
                            )
                            IconButton(
                                onClick = onNavigateToScanner,
                                modifier = Modifier.align(Alignment.CenterVertically)
                            ) {
                                Icon(Icons.Default.QrCodeScanner, contentDescription = "Scan Barcode", tint = emeraldAccent)
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        LazyVerticalGrid(
                            columns = GridCells.Fixed(2),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(products) { product ->
                                val unit = QuantityUnit.fromString(product.baseUnit)
                                val formattedStock = BigDecimalFormatting.formatQuantity(product.currentStock, unit)

                                Card(
                                    colors = CardDefaults.cardColors(containerColor = charcoalCard),
                                    modifier = Modifier
                                        .height(110.dp)
                                        .clickable { viewModel.addToCart(product) }
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(10.dp),
                                        verticalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column {
                                            Text(product.name, style = MaterialTheme.typography.titleSmall, color = Color.White, maxLines = 1)
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(BigDecimalFormatting.formatKes(product.sellingPrice), style = MaterialTheme.typography.bodyMedium, color = emeraldAccent)
                                        }
                                        Text("Stock: $formattedStock", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                                    }
                                }
                            }
                        }
                    }

                    // Sticky Bottom Bar for Phone
                    Surface(
                        color = charcoalCard,
                        shape = MaterialTheme.shapes.medium,
                        shadowElevation = 8.dp,
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                val totalQty = cartItems.fold(BigDecimal.ZERO) { acc, item -> acc.add(item.quantity) }
                                val qtyText = if (totalQty.scale() <= 0 || totalQty.remainder(BigDecimal.ONE).compareTo(BigDecimal.ZERO) == 0) {
                                    "${totalQty.toInt()} items"
                                } else {
                                    "${totalQty.toPlainString()} items"
                                }
                                Text(qtyText, style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                                Text(BigDecimalFormatting.formatKes(grandTotal), style = MaterialTheme.typography.titleMedium, color = emeraldAccent)
                            }

                            Button(
                                onClick = { showCartBottomSheet = true },
                                colors = ButtonDefaults.buttonColors(containerColor = emeraldAccent)
                            ) {
                                Text("View Cart (${cartItems.size})", style = MaterialTheme.typography.titleSmall)
                            }
                        }
                    }
                } else {
                    // Tablet/Desktop Layout (>= 600dp): Current side-by-side two-column row
                    Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        // Left: Catalog
                        Column(
                            modifier = Modifier
                                .weight(1.1f)
                                .fillMaxHeight()
                        ) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = searchQuery,
                                    onValueChange = { viewModel.searchQuery.value = it },
                                    label = { Text("Search products...") },
                                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                                    modifier = Modifier.weight(1f),
                                    singleLine = true,
                                    maxLines = 1
                                )
                                IconButton(
                                    onClick = onNavigateToScanner,
                                    modifier = Modifier.align(Alignment.CenterVertically)
                                ) {
                                    Icon(Icons.Default.QrCodeScanner, contentDescription = "Scan Barcode", tint = emeraldAccent)
                                }
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            LazyVerticalGrid(
                                columns = GridCells.Fixed(2),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                items(products) { product ->
                                    val unit = QuantityUnit.fromString(product.baseUnit)
                                    val formattedStock = BigDecimalFormatting.formatQuantity(product.currentStock, unit)

                                    Card(
                                        colors = CardDefaults.cardColors(containerColor = charcoalCard),
                                        modifier = Modifier
                                            .height(110.dp)
                                            .clickable { viewModel.addToCart(product) }
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .padding(10.dp),
                                            verticalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column {
                                                Text(product.name, style = MaterialTheme.typography.titleSmall, color = Color.White, maxLines = 1)
                                                Spacer(modifier = Modifier.height(2.dp))
                                                Text(BigDecimalFormatting.formatKes(product.sellingPrice), style = MaterialTheme.typography.bodyMedium, color = emeraldAccent)
                                            }
                                            Text("Stock: $formattedStock", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                                        }
                                    }
                                }
                            }
                        }

                        // Right: Cart Panel
                        Card(
                            colors = CardDefaults.cardColors(containerColor = charcoalCard),
                            modifier = Modifier
                                .weight(1.3f)
                                .fillMaxHeight()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                CartPanelContent(
                                    cartItems = cartItems,
                                    subtotal = subtotal,
                                    orderDiscount = orderDiscount,
                                    grandTotal = grandTotal,
                                    paidTenderTotal = paidTenderTotal,
                                    tillNum = tillNum,
                                    paymentMethod = paymentMethod,
                                    tenders = tenders,
                                    remainingBalance = remainingBalance,
                                    uiState = uiState,
                                    showAllTransactions = showAllTransactions,
                                    emeraldAccent = emeraldAccent,
                                    viewModel = viewModel,
                                    onOpenTenderModal = { showTenderModal = true },
                                    onOpenConfirmDialog = { showConfirmDialog = true },
                                    onItemEdit = { selectedItemForEdit = it },
                                    onRemoveTenderRequest = { idx -> tenderIndexToRemove = idx; showRemoveTenderDialog = true }
                                )
                            }
                        }
                    }
                }
            }

            // Phone Cart Bottom Sheet Modal
            if (isNarrow && showCartBottomSheet) {
                ModalBottomSheet(
                    onDismissRequest = { showCartBottomSheet = false },
                    containerColor = charcoalCard,
                    contentColor = Color.White
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp)
                    ) {
                        CartPanelContent(
                            cartItems = cartItems,
                            subtotal = subtotal,
                            orderDiscount = orderDiscount,
                            grandTotal = grandTotal,
                            paidTenderTotal = paidTenderTotal,
                            tillNum = tillNum,
                            paymentMethod = paymentMethod,
                            tenders = tenders,
                            remainingBalance = remainingBalance,
                            uiState = uiState,
                            showAllTransactions = showAllTransactions,
                            emeraldAccent = emeraldAccent,
                            viewModel = viewModel,
                            onOpenTenderModal = { showTenderModal = true },
                            onOpenConfirmDialog = { showCartBottomSheet = false; showConfirmDialog = true },
                            onItemEdit = { selectedItemForEdit = it },
                            onRemoveTenderRequest = { idx -> tenderIndexToRemove = idx; showRemoveTenderDialog = true }
                        )
                    }
                }
            }
        }

        // Queue Dialog
        if (showQueueDialog) {
            AlertDialog(
                onDismissRequest = { showQueueDialog = false },
                title = { Text("Parked Sales Queue (${parkedSales.size})") },
                text = {
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(parkedSales) { sale ->
                            val matchingTx = unmatchedTransactions.firstOrNull { it.amount.compareTo(sale.totalAmount) == 0 }
                            Card(
                                colors = CardDefaults.cardColors(containerColor = if (matchingTx != null) Color(0xFF2E2A14) else Color(0xFF252932)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(sale.receiptNumber, style = MaterialTheme.typography.titleSmall, color = if (matchingTx != null) Color.Yellow else emeraldAccent)
                                        Text("${BigDecimalFormatting.formatKes(sale.totalAmount)}", style = MaterialTheme.typography.bodySmall, color = Color.White)
                                        if (matchingTx != null) {
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text("⚡ Match Ready: ${matchingTx.mpesaReceiptNumber} (${matchingTx.senderName ?: "Customer"})", style = MaterialTheme.typography.bodySmall, color = Color.Yellow)
                                        }
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Button(
                                            onClick = {
                                                viewModel.restoreParkedSale(sale.id)
                                                showQueueDialog = false
                                                if (matchingTx != null) {
                                                    viewModel.setPaymentMethod("MPESA")
                                                    viewModel.addTender(
                                                        TenderRequest(
                                                            tenderType = "MPESA_TILL",
                                                            amount = matchingTx.amount,
                                                            mpesaReceiptCode = matchingTx.mpesaReceiptNumber,
                                                            senderName = matchingTx.senderName,
                                                            mpesaTimestamp = matchingTx.mpesaTimestamp
                                                        )
                                                    )
                                                }
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = if (matchingTx != null) Color.Yellow else emeraldAccent),
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                        ) {
                                            Text("Resume", style = MaterialTheme.typography.labelSmall, color = if (matchingTx != null) Color.Black else Color.White)
                                        }
                                        IconButton(onClick = { viewModel.deleteParkedSale(sale.id) }, modifier = Modifier.size(32.dp)) {
                                            Icon(Icons.Default.Delete, contentDescription = "Delete", tint = Color.Red, modifier = Modifier.size(16.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showQueueDialog = false }) {
                        Text("Close")
                    }
                }
            )
        }

        // Remove Payment Confirmation Dialog
        if (showRemoveTenderDialog && tenderIndexToRemove != null) {
            val t = tenders.getOrNull(tenderIndexToRemove!!)
            val tenderName = when (t?.tenderType) {
                "MPESA_TILL", "MPESA" -> "M-Pesa"
                "CASH" -> "Cash"
                else -> t?.tenderType ?: "Payment"
            }
            AlertDialog(
                onDismissRequest = { showRemoveTenderDialog = false; tenderIndexToRemove = null },
                title = { Text("Remove payment?") },
                text = {
                    Text("Are you sure you want to remove this $tenderName payment of ${BigDecimalFormatting.formatKes(t?.amount ?: BigDecimal.ZERO)}?")
                },
                confirmButton = {
                    Button(
                        onClick = {
                            tenderIndexToRemove?.let { viewModel.removeTender(it) }
                            showRemoveTenderDialog = false
                            tenderIndexToRemove = null
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color.Red)
                    ) {
                        Text("Remove")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showRemoveTenderDialog = false; tenderIndexToRemove = null }) {
                        Text("Cancel")
                    }
                }
            )
        }

        // M-Pesa Payment & Split Payment Modal
        if (showTenderModal) {
            val c2bStatus = activeBusiness?.mpesaC2bStatus ?: "NOT_CONFIGURED"
            val isC2bActive = "ACTIVE".equals(c2bStatus, ignoreCase = true)

            var splitStep by remember { mutableStateOf(1) }
            var cashAmountInput by remember(remainingBalance) {
                mutableStateOf((remainingBalance.divide(BigDecimal("2"), 2, RoundingMode.HALF_UP)).toPlainString())
            }
            var manualCodeInput by remember { mutableStateOf("") }
            var manualSenderInput by remember { mutableStateOf("") }
            var showManualCodeInput by remember { mutableStateOf(false) }
            var tenderErrorMessage by remember { mutableStateOf<String?>(null) }

            val isSplitMode = paymentMethod == "SPLIT"

            val parsedCashAmt = remember(cashAmountInput) {
                try {
                    BigDecimal(cashAmountInput).setScale(2, RoundingMode.HALF_UP)
                } catch (e: Exception) {
                    null
                }
            }

            AlertDialog(
                onDismissRequest = { showTenderModal = false },
                title = {
                    Text(
                        if (isSplitMode && splitStep == 1) "Split Payment: Cash"
                        else "M-Pesa: ${BigDecimalFormatting.formatKes(remainingBalance)}"
                    )
                },
                text = {
                    Column(
                        modifier = Modifier.fillMaxWidth().heightIn(max = 480.dp).verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (!tillNum.isNullOrBlank()) {
                            Text("Till Number: $tillNum", style = MaterialTheme.typography.bodySmall, color = emeraldAccent)
                        }

                        if (isSplitMode && splitStep == 1) {
                            Text("Step 1 of 2: Cash Payment", style = MaterialTheme.typography.titleMedium, color = emeraldAccent)
                            Text("Total Order: ${BigDecimalFormatting.formatKes(remainingBalance)}", style = MaterialTheme.typography.bodyMedium, color = Color.White)

                            OutlinedTextField(
                                value = cashAmountInput,
                                onValueChange = { cashAmountInput = it; tenderErrorMessage = null },
                                label = { Text("How much cash? (KES)") },
                                singleLine = true,
                                maxLines = 1,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.fillMaxWidth()
                            )

                            if (parsedCashAmt != null) {
                                val remMpesa = remainingBalance.subtract(parsedCashAmt).max(BigDecimal.ZERO)
                                Text("Cash: ${BigDecimalFormatting.formatKes(parsedCashAmt)} • M-Pesa Remainder: ${BigDecimalFormatting.formatKes(remMpesa)}", style = MaterialTheme.typography.bodySmall, color = Color.Yellow)
                            }

                            if (tenderErrorMessage != null) {
                                Text(tenderErrorMessage!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                            }
                        } else {
                            // M-Pesa Payment Step (Rule 2 if isC2bActive, Rule 3 otherwise, Rule 7 if offline)
                            if (isSplitMode) {
                                Text("Step 2 of 2: M-Pesa Payment", style = MaterialTheme.typography.titleMedium, color = emeraldAccent)
                            }

                            if (isC2bActive) {
                                if (uiState is PosUiState.Error && (uiState as PosUiState.Error).message.contains("network", ignoreCase = true)) {
                                    // Rule 7: ACTIVE shop offline
                                    Text("Matching requires an internet connection. Enter payment code manually.", style = MaterialTheme.typography.bodySmall, color = Color.Yellow)
                                    OutlinedTextField(
                                        value = manualCodeInput,
                                        onValueChange = { manualCodeInput = it.uppercase(); tenderErrorMessage = null },
                                        label = { Text("Payment Code (e.g. RAB1234567)") },
                                        singleLine = true,
                                        maxLines = 1,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                } else {
                                    // Rule 2: ACTIVE shop online
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            CircularProgressIndicator(color = emeraldAccent, modifier = Modifier.size(14.dp))
                                            Text("Waiting for payment...", style = MaterialTheme.typography.bodySmall, color = emeraldAccent)
                                        }
                                    }

                                    if (unmatchedTransactions.isEmpty()) {
                                        Text("Check customer M-Pesa payment on Till ${tillNum ?: ""}...", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                                    } else {
                                        Text("Select incoming payment:", style = MaterialTheme.typography.labelMedium, color = Color.White)
                                        unmatchedTransactions.forEach { tx ->
                                            Card(
                                                colors = CardDefaults.cardColors(containerColor = Color(0xFF252932)),
                                                modifier = Modifier.fillMaxWidth().clickable {
                                                    viewModel.addTender(
                                                        TenderRequest(
                                                            tenderType = "MPESA_TILL",
                                                            amount = tx.amount,
                                                            mpesaReceiptCode = tx.mpesaReceiptNumber,
                                                            senderName = tx.senderName,
                                                            mpesaTimestamp = tx.mpesaTimestamp
                                                        )
                                                    )
                                                    showTenderModal = false
                                                }
                                            ) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(BigDecimalFormatting.formatKes(tx.amount), style = MaterialTheme.typography.titleMedium, color = emeraldAccent)
                                                        Text("${tx.senderName ?: "Customer"} (${tx.msisdnMasked ?: ""})", style = MaterialTheme.typography.bodyMedium, color = Color.White)
                                                        Text("Code: ${tx.mpesaReceiptNumber}", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                                                    }
                                                    Icon(Icons.Default.ChevronRight, contentDescription = "Select", tint = emeraldAccent)
                                                }
                                            }
                                        }
                                    }

                                    TextButton(onClick = { showManualCodeInput = !showManualCodeInput }) {
                                        Text(if (showManualCodeInput) "Hide manual entry" else "Not showing? Enter code", color = emeraldAccent, style = MaterialTheme.typography.labelMedium)
                                    }

                                    if (showManualCodeInput) {
                                        OutlinedTextField(
                                            value = manualCodeInput,
                                            onValueChange = { manualCodeInput = it.uppercase(); tenderErrorMessage = null },
                                            label = { Text("Payment Code (e.g. RAB1234567)") },
                                            singleLine = true,
                                            maxLines = 1,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        OutlinedTextField(
                                            value = manualSenderInput,
                                            onValueChange = { manualSenderInput = it },
                                            label = { Text("Sender Name (Optional)") },
                                            singleLine = true,
                                            maxLines = 1,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                }
                            } else {
                                // Rule 3: M-Pesa otherwise (not active C2B)
                                Text("Check your M-Pesa SMS first", style = MaterialTheme.typography.bodyMedium, color = Color.LightGray)

                                TextButton(onClick = { showManualCodeInput = !showManualCodeInput }) {
                                    Text(if (showManualCodeInput) "Hide code field" else "Add M-Pesa code", color = emeraldAccent, style = MaterialTheme.typography.labelMedium)
                                }

                                if (showManualCodeInput) {
                                    OutlinedTextField(
                                        value = manualCodeInput,
                                        onValueChange = { manualCodeInput = it.uppercase(); tenderErrorMessage = null },
                                        label = { Text("Payment Code (e.g. RAB1234567)") },
                                        singleLine = true,
                                        maxLines = 1,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }

                            if (tenderErrorMessage != null) {
                                Text(tenderErrorMessage!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                },
                confirmButton = {
                    if (isSplitMode && splitStep == 1) {
                        Button(
                            onClick = {
                                if (parsedCashAmt == null || parsedCashAmt <= BigDecimal.ZERO) {
                                    tenderErrorMessage = "Amount must be greater than 0"
                                } else if (parsedCashAmt >= remainingBalance) {
                                    viewModel.addTender(TenderRequest(tenderType = "CASH", amount = remainingBalance))
                                    showTenderModal = false
                                } else {
                                    viewModel.addTender(TenderRequest(tenderType = "CASH", amount = parsedCashAmt))
                                    splitStep = 2
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = emeraldAccent)
                        ) {
                            Text("Next: Pay remainder by M-Pesa")
                        }
                    } else {
                        Button(
                            onClick = {
                                viewModel.addTender(
                                    TenderRequest(
                                        tenderType = "MPESA_TILL",
                                        amount = remainingBalance,
                                        mpesaReceiptCode = if (manualCodeInput.isNotBlank()) manualCodeInput.trim().uppercase() else null,
                                        senderName = if (manualSenderInput.isNotBlank()) manualSenderInput.trim() else null
                                    )
                                )
                                showTenderModal = false
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = emeraldAccent)
                        ) {
                            Text(if (isC2bActive && manualCodeInput.isNotBlank()) "Add Payment" else "Payment received")
                        }
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showTenderModal = false }) {
                        Text("Cancel")
                    }
                }
            )
        }

        // Edit Quantity Dialog
        selectedItemForEdit?.let { item ->
            var qtyInput by remember { mutableStateOf(item.quantity.toPlainString()) }
            var errorMessage by remember { mutableStateOf<String?>(null) }
            val isWeighed = item.unit.uppercase() in listOf("KG", "G", "L", "ML")

            AlertDialog(
                onDismissRequest = { selectedItemForEdit = null },
                title = { Text("Edit Quantity: ${item.product.name}") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = qtyInput,
                            onValueChange = { qtyInput = it; errorMessage = null },
                            label = { Text("Quantity (${item.unit})") },
                            singleLine = true,
                            maxLines = 1,
                            isError = errorMessage != null,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                        )
                        if (errorMessage != null) {
                            Text(errorMessage!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                        }

                        if (isWeighed) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text("Quick Fractions:", style = MaterialTheme.typography.labelMedium, color = Color.Gray)
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                listOf("¼" to BigDecimal("0.25"), "½" to BigDecimal("0.50"), "¾" to BigDecimal("0.75"), "1" to BigDecimal("1.00")).forEach { (label, value) ->
                                    OutlinedButton(
                                        onClick = { qtyInput = value.toPlainString(); errorMessage = null },
                                        modifier = Modifier.weight(1f),
                                        contentPadding = PaddingValues(2.dp)
                                    ) {
                                        Text(label, style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    Button(onClick = {
                        try {
                            val parsed = BigDecimal(qtyInput)
                            if (parsed.compareTo(BigDecimal.ZERO) <= 0) {
                                errorMessage = "Quantity must be greater than 0"
                            } else if (parsed.scale() > 3) {
                                errorMessage = "Maximum 3 decimal places allowed"
                            } else {
                                viewModel.updateCartQuantity(item.product.id, item.unit, parsed)
                                selectedItemForEdit = null
                            }
                        } catch (e: NumberFormatException) {
                            errorMessage = "Invalid decimal number"
                        }
                    }) {
                        Text("Apply")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { selectedItemForEdit = null }) {
                        Text("Cancel")
                    }
                }
            )
        }

        // Confirmation Dialog
        if (showConfirmDialog) {
            AlertDialog(
                onDismissRequest = { showConfirmDialog = false },
                title = { Text("Confirm Sale") },
                text = { Text("Complete sale for ${BigDecimalFormatting.formatKes(grandTotal)} (${cartItems.size} items)?") },
                confirmButton = {
                    Button(onClick = {
                        showConfirmDialog = false
                        if (paymentMethod == "SPLIT" && tenders.isEmpty()) {
                            return@Button
                        }
                        viewModel.completeSale()
                    }, colors = ButtonDefaults.buttonColors(containerColor = emeraldAccent)) {
                        Text("Confirm & Complete")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showConfirmDialog = false }) {
                        Text("Cancel")
                    }
                }
            )
        }

        // Receipt Dialog
        if (showReceiptDialog && lastCompletedSale != null) {
            AlertDialog(
                onDismissRequest = { showReceiptDialog = false; viewModel.clearLastSale() },
                title = { Text("Sale Completed! Receipt #${lastCompletedSale?.receiptNumber}") },
                text = {
                    Column {
                        Text("Total Amount: ${BigDecimalFormatting.formatKes(lastCompletedSale?.totalAmount)}")
                        Text("Paid Amount: ${BigDecimalFormatting.formatKes(lastCompletedSale?.paidTotal ?: lastCompletedSale?.totalAmount)}")
                        Text("Status: ${lastCompletedSale?.status ?: "COMPLETED"}")
                        Text("Payment Method: ${lastCompletedSale?.paymentMethod}")
                        if (!tillNum.isNullOrBlank()) {
                            Text("Till Number: $tillNum", style = MaterialTheme.typography.bodySmall)
                        }

                        if (!lastCompletedSale?.tenders.isNullOrEmpty()) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text("Tenders:", style = MaterialTheme.typography.labelMedium)
                            lastCompletedSale?.tenders?.forEach { t ->
                                Text("• ${t.tenderType} ${if (t.mpesaReceiptCode != null) "(${t.mpesaReceiptCode})" else ""}: ${BigDecimalFormatting.formatKes(t.amount)}", style = MaterialTheme.typography.bodySmall)
                            }
                        }

                        if (!lastCompletedSale?.lowOrNegativeStockWarnings.isNullOrEmpty()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text("Stock Warnings:", color = MaterialTheme.colorScheme.error)
                            lastCompletedSale?.lowOrNegativeStockWarnings?.forEach { warning ->
                                Text("• $warning", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                },
                confirmButton = {
                    Button(onClick = { showReceiptDialog = false; viewModel.clearLastSale() }) {
                        Text("New Sale")
                    }
                }
            )
        }
    }
}

@Composable
private fun CartPanelContent(
    cartItems: List<CartItem>,
    subtotal: BigDecimal,
    orderDiscount: BigDecimal,
    grandTotal: BigDecimal,
    paidTenderTotal: BigDecimal,
    tillNum: String?,
    paymentMethod: String,
    tenders: List<TenderRequest>,
    remainingBalance: BigDecimal,
    uiState: PosUiState,
    showAllTransactions: Boolean,
    emeraldAccent: Color,
    viewModel: PosViewModel,
    onOpenTenderModal: () -> Unit,
    onOpenConfirmDialog: () -> Unit,
    onItemEdit: (CartItem) -> Unit,
    onRemoveTenderRequest: (Int) -> Unit
) {
    val changeToGive = (paidTenderTotal.subtract(grandTotal)).max(BigDecimal.ZERO)

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Current Cart", style = MaterialTheme.typography.titleMedium, color = Color.White)
            if (cartItems.isNotEmpty()) {
                OutlinedButton(
                    onClick = { viewModel.parkSale() },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Icon(Icons.Default.Pause, contentDescription = null, modifier = Modifier.size(14.dp), tint = Color.Yellow)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Hold / Park", style = MaterialTheme.typography.labelSmall, color = Color.Yellow)
                }
            }
        }
        Spacer(modifier = Modifier.height(8.dp))

        if (cartItems.isEmpty()) {
            Box(modifier = Modifier.fillMaxWidth().height(120.dp), contentAlignment = Alignment.Center) {
                Text("Cart is empty.\nTap products to add.", style = MaterialTheme.typography.bodyMedium, color = Color.Gray, textAlign = TextAlign.Center)
            }
        } else {
            Column(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth().heightIn(max = 240.dp).verticalScroll(rememberScrollState())
            ) {
                cartItems.forEach { item ->
                    val lineTot = item.product.sellingPrice.multiply(item.quantity).setScale(2, RoundingMode.HALF_UP)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.product.name, style = MaterialTheme.typography.bodyMedium, color = Color.White, maxLines = 1)
                            Text("${BigDecimalFormatting.formatKes(item.product.sellingPrice)}×${item.quantity} = ${BigDecimalFormatting.formatKes(lineTot)}", style = MaterialTheme.typography.bodySmall, color = Color.Gray, maxLines = 1)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            IconButton(onClick = { viewModel.decrementQuantity(item.product.id, item.unit) }, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.Default.Remove, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                            }
                            Surface(
                                color = emeraldAccent.copy(alpha = 0.15f),
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier.clickable { onItemEdit(item) }
                            ) {
                                Text(
                                    text = "${item.quantity}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = emeraldAccent,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                            IconButton(onClick = { viewModel.incrementQuantity(item.product.id, item.unit) }, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.Default.Add, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
        }

        // Totals & Tenders Section
        Spacer(modifier = Modifier.height(8.dp))
        HorizontalDivider(color = Color.DarkGray)
        Spacer(modifier = Modifier.height(8.dp))

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Subtotal", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
            Text(BigDecimalFormatting.formatKes(subtotal), style = MaterialTheme.typography.bodyMedium, color = Color.White)
        }
        Spacer(modifier = Modifier.height(2.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Discount", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
            Text(BigDecimalFormatting.formatKes(orderDiscount), style = MaterialTheme.typography.bodyMedium, color = Color.Red)
        }
        Spacer(modifier = Modifier.height(4.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Grand Total", style = MaterialTheme.typography.titleSmall, color = emeraldAccent)
            Text(BigDecimalFormatting.formatKes(grandTotal), style = MaterialTheme.typography.titleMedium, color = emeraldAccent)
        }

        if ((paymentMethod == "MPESA" || paymentMethod == "SPLIT") && !tillNum.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text("Till Number: $tillNum", style = MaterialTheme.typography.bodySmall, color = emeraldAccent)
        }

        if (paymentMethod == "MPESA" && remainingBalance > BigDecimal.ZERO) {
            Spacer(modifier = Modifier.height(4.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(color = emeraldAccent, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Waiting for Till payment (${BigDecimalFormatting.formatKes(remainingBalance)})...", style = MaterialTheme.typography.bodySmall, color = emeraldAccent, maxLines = 1)
            }
        }

        if (tenders.isNotEmpty()) {
            Spacer(modifier = Modifier.height(6.dp))
            HorizontalDivider(color = Color.DarkGray)
            Spacer(modifier = Modifier.height(6.dp))
            Text("Payments Added:", style = MaterialTheme.typography.labelMedium, color = Color.Gray)
            tenders.forEachIndexed { idx, t ->
                val tenderLabel = when (t.tenderType) {
                    "MPESA_TILL", "MPESA" -> "M-Pesa"
                    "CASH" -> "Cash"
                    else -> t.tenderType
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = emeraldAccent, modifier = Modifier.size(16.dp))
                        Text(
                            text = "$tenderLabel${if (t.mpesaReceiptCode != null) " (${t.mpesaReceiptCode})" else ""}: ${BigDecimalFormatting.formatKes(t.amount)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White,
                            maxLines = 1
                        )
                    }
                    IconButton(
                        onClick = { onRemoveTenderRequest(idx) },
                        modifier = Modifier.size(24.dp)
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = "Remove payment", tint = Color.Red, modifier = Modifier.size(14.dp))
                    }
                }
            }

            if (remainingBalance > BigDecimal.ZERO) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Remaining Balance", style = MaterialTheme.typography.bodySmall, color = Color.Yellow)
                    Text(BigDecimalFormatting.formatKes(remainingBalance), style = MaterialTheme.typography.titleSmall, color = Color.Yellow)
                }
            } else if (changeToGive > BigDecimal.ZERO) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Change to give", style = MaterialTheme.typography.bodySmall, color = emeraldAccent)
                    Text(BigDecimalFormatting.formatKes(changeToGive), style = MaterialTheme.typography.titleSmall, color = emeraldAccent)
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("CASH" to "Cash", "MPESA" to "M-Pesa", "SPLIT" to "Split").forEach { (method, label) ->
                FilterChip(
                    selected = paymentMethod == method || (method == "SPLIT" && tenders.isNotEmpty()),
                    onClick = {
                        viewModel.setPaymentMethod(method)
                        if (method == "MPESA" || method == "SPLIT") {
                            viewModel.fetchUnmatchedMpesaTransactions(remainingBalance, showAllTransactions)
                            onOpenTenderModal()
                        }
                    },
                    label = {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1,
                            softWrap = false
                        )
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        val isUnderpaid = tenders.isNotEmpty() && remainingBalance > BigDecimal.ZERO
        if (isUnderpaid) {
            Button(
                onClick = onOpenTenderModal,
                enabled = cartItems.isNotEmpty() && uiState !is PosUiState.Loading,
                modifier = Modifier.fillMaxWidth().height(48.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color.Yellow)
            ) {
                Text(
                    text = "Collect ${BigDecimalFormatting.formatKes(remainingBalance)} more",
                    style = MaterialTheme.typography.titleSmall,
                    color = Color.Black
                )
            }
        } else {
            Button(
                onClick = onOpenConfirmDialog,
                enabled = cartItems.isNotEmpty() && uiState !is PosUiState.Loading,
                modifier = Modifier.fillMaxWidth().height(48.dp),
                colors = ButtonDefaults.buttonColors(containerColor = emeraldAccent)
            ) {
                if (uiState is PosUiState.Loading) {
                    CircularProgressIndicator(color = Color.White, modifier = Modifier.size(24.dp))
                } else {
                    Text("Complete Sale", style = MaterialTheme.typography.titleSmall)
                }
            }
        }
    }
}
