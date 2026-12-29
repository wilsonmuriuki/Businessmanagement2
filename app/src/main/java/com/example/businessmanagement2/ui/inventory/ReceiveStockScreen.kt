package com.example.businessmanagement2.ui.inventory

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.businessmanagement2.util.BigDecimalFormatting
import com.example.businessmanagement2.util.QuantityUnit
import java.math.BigDecimal
import java.math.RoundingMode

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReceiveStockScreen(
    productId: String? = null,
    viewModel: ProductViewModel,
    onNavigateBack: () -> Unit
) {
    val allProducts by viewModel.allProducts.collectAsState()

    var selectedProductId by rememberSaveable { mutableStateOf(productId) }
    val selectedProduct = allProducts.find { it.id == selectedProductId }

    var quantityInput by remember { mutableStateOf("") }
    var costInput by remember(selectedProduct) {
        mutableStateOf(selectedProduct?.purchaseCost?.toPlainString() ?: "")
    }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isSubmitting by remember { mutableStateOf(false) }

    val graphiteBg = Color(0xFF0F1115)
    val charcoalCard = Color(0xFF1A1D24)
    val emeraldAccent = Color(0xFF10B981)

    val currentStock = selectedProduct?.currentStock ?: BigDecimal.ZERO
    val baseUnit = selectedProduct?.baseUnit ?: "UNIT"
    val unitObj = QuantityUnit.fromString(baseUnit)
    val formattedCurrent = BigDecimalFormatting.formatQuantity(currentStock, unitObj)

    val enteredQty = try {
        BigDecimal(quantityInput).setScale(3, RoundingMode.HALF_UP)
    } catch (e: Exception) {
        BigDecimal.ZERO
    }
    val newTotalStock = currentStock.add(enteredQty).setScale(3, RoundingMode.HALF_UP)
    val formattedEntered = BigDecimalFormatting.formatQuantity(enteredQty, unitObj)
    val formattedNewTotal = BigDecimalFormatting.formatQuantity(newTotalStock, unitObj)

    Surface(modifier = Modifier.fillMaxSize(), color = graphiteBg) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(onClick = onNavigateBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                }
                Text("Receive Stock", style = MaterialTheme.typography.titleMedium, color = Color.White)
                Spacer(modifier = Modifier.width(48.dp))
            }

            Card(
                colors = CardDefaults.cardColors(containerColor = charcoalCard),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text("Stock In (Receive Goods)", style = MaterialTheme.typography.titleMedium, color = emeraldAccent)

                    if (productId == null) {
                        var expanded by remember { mutableStateOf(false) }
                        ExposedDropdownMenuBox(
                            expanded = expanded,
                            onExpandedChange = { expanded = !it }
                        ) {
                            OutlinedTextField(
                                value = selectedProduct?.name ?: "Select a product...",
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Product") },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                                modifier = Modifier.fillMaxWidth().menuAnchor(MenuAnchorType.PrimaryNotEditable, true)
                            )
                            ExposedDropdownMenu(
                                expanded = expanded,
                                onDismissRequest = { expanded = false }
                            ) {
                                allProducts.forEach { p ->
                                    DropdownMenuItem(
                                        text = { Text(p.name) },
                                        onClick = {
                                            selectedProductId = p.id
                                            expanded = false
                                        }
                                    )
                                }
                            }
                        }
                    } else {
                        Text("Product: ${selectedProduct?.name ?: "Loading..."}", style = MaterialTheme.typography.bodyLarge, color = Color.White)
                    }

                    OutlinedTextField(
                        value = quantityInput,
                        onValueChange = { quantityInput = it; errorMessage = null },
                        label = { Text("Quantity Received ($baseUnit)") },
                        singleLine = true,
                        maxLines = 1,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = costInput,
                        onValueChange = { costInput = it; errorMessage = null },
                        label = { Text("Unit Purchase Cost (Optional KES)") },
                        singleLine = true,
                        maxLines = 1,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth()
                    )

                    // Preview: "Current 20 L + 20 L = 40 L"
                    Surface(
                        color = Color(0xFF252932),
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Current $formattedCurrent + $formattedEntered = $formattedNewTotal",
                            modifier = Modifier.padding(12.dp),
                            style = MaterialTheme.typography.bodyMedium,
                            color = emeraldAccent
                        )
                    }

                    if (errorMessage != null) {
                        Text(text = errorMessage!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }

                    Button(
                        onClick = {
                            val p = selectedProduct
                            if (p == null) {
                                errorMessage = "Please select a product"
                                return@Button
                            }
                            if (enteredQty <= BigDecimal.ZERO) {
                                errorMessage = "Quantity must be greater than 0"
                                return@Button
                            }
                            val cost = if (costInput.isNotBlank()) {
                                try {
                                    BigDecimal(costInput).setScale(2, RoundingMode.HALF_UP)
                                } catch (e: Exception) {
                                    null
                                }
                            } else null

                            isSubmitting = true
                            viewModel.recordReceiveStock(p.id, enteredQty, baseUnit, cost) { success, err ->
                                isSubmitting = false
                                if (success) {
                                    onNavigateBack()
                                } else {
                                    errorMessage = err ?: "Failed to receive stock"
                                }
                            }
                        },
                        enabled = !isSubmitting && quantityInput.isNotBlank() && selectedProduct != null,
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = emeraldAccent)
                    ) {
                        if (isSubmitting) {
                            CircularProgressIndicator(color = Color.White, modifier = Modifier.size(24.dp))
                        } else {
                            Text("Save Received Stock", style = MaterialTheme.typography.titleSmall)
                        }
                    }
                }
            }
        }
    }
}
