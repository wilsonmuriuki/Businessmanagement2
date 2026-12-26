package com.example.businessmanagement2.ui.inventory

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.businessmanagement2.util.BigDecimalFormatting
import java.math.BigDecimal

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddEditProductScreen(
    productId: String? = null,
    scannedBarcode: String? = null,
    viewModel: ProductViewModel = hiltViewModel(),
    onNavigateToScanner: () -> Unit = {},
    onNavigateBack: () -> Unit
) {
    val products by viewModel.products.collectAsState()
    val activeBusiness by viewModel.activeBusiness.collectAsState()
    val existingProduct = remember(productId, products) { products.find { it.id == productId } }

    var name by rememberSaveable(existingProduct) { mutableStateOf(existingProduct?.name ?: "") }
    var category by rememberSaveable(existingProduct) { mutableStateOf(existingProduct?.category ?: "Grains & Flour") }
    var barcode by rememberSaveable(existingProduct) { mutableStateOf(existingProduct?.barcode ?: "") }
    var baseUnit by rememberSaveable(existingProduct) { mutableStateOf(existingProduct?.baseUnit ?: "UNIT") }
    var sellingPriceStr by rememberSaveable(existingProduct) { mutableStateOf(existingProduct?.sellingPrice?.toPlainString() ?: "") }
    var purchaseCostStr by rememberSaveable(existingProduct) { mutableStateOf(existingProduct?.purchaseCost?.toPlainString() ?: "") }
    var initialStockStr by rememberSaveable(existingProduct) { mutableStateOf(existingProduct?.currentStock?.toPlainString() ?: "0") }
    var minStockStr by rememberSaveable(existingProduct) { mutableStateOf(existingProduct?.minStockThreshold?.toPlainString() ?: "0") }

    LaunchedEffect(scannedBarcode) {
        if (!scannedBarcode.isNullOrBlank()) {
            barcode = scannedBarcode
        }
    }

    val categories = listOf("Grains & Flour", "Dairy", "Cooking Oil", "Eggs & Poultry", "Beverages", "Household")
    val units = listOf("UNIT", "KG", "G", "L", "ML")

    var catExpanded by remember { mutableStateOf(false) }
    var unitExpanded by remember { mutableStateOf(false) }

    val graphiteBg = Color(0xFF0F1115)
    val emeraldAccent = Color(0xFF10B981)

    val unitHint = when (baseUnit.uppercase()) {
        "KG", "G" -> "1 kg = 1,000 g"
        "L", "ML" -> "1 L = 1,000 mL"
        else -> "Standard unit"
    }

    Surface(modifier = Modifier.fillMaxSize(), color = graphiteBg) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = if (productId == null) "Add New Product" else "Edit Product",
                style = MaterialTheme.typography.headlineLarge,
                color = Color.White
            )

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Product Name") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            ExposedDropdownMenuBox(
                expanded = catExpanded,
                onExpandedChange = { catExpanded = !catExpanded },
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedTextField(
                    value = category,
                    onValueChange = { category = it },
                    label = { Text("Category") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = catExpanded) },
                    modifier = Modifier.fillMaxWidth().menuAnchor(MenuAnchorType.PrimaryNotEditable, true)
                )
                ExposedDropdownMenu(expanded = catExpanded, onDismissRequest = { catExpanded = false }) {
                    categories.forEach { cat ->
                        DropdownMenuItem(
                            text = { Text(cat) },
                            onClick = { category = cat; catExpanded = false }
                        )
                    }
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = barcode,
                    onValueChange = { barcode = it },
                    label = { Text("Barcode") },
                    modifier = Modifier.weight(1f),
                    singleLine = true
                )
                Button(
                    onClick = onNavigateToScanner,
                    modifier = Modifier.align(Alignment.CenterVertically)
                ) {
                    Text("Scan Barcode")
                }
            }

            ExposedDropdownMenuBox(
                expanded = unitExpanded,
                onExpandedChange = { unitExpanded = !unitExpanded },
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedTextField(
                    value = baseUnit,
                    onValueChange = { baseUnit = it },
                    label = { Text("Base Unit") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = unitExpanded) },
                    modifier = Modifier.fillMaxWidth().menuAnchor(MenuAnchorType.PrimaryNotEditable, true),
                    supportingText = { Text(unitHint, color = emeraldAccent) }
                )
                ExposedDropdownMenu(expanded = unitExpanded, onDismissRequest = { unitExpanded = false }) {
                    units.forEach { u ->
                        DropdownMenuItem(
                            text = { Text(u) },
                            onClick = { baseUnit = u; unitExpanded = false }
                        )
                    }
                }
            }

            OutlinedTextField(
                value = sellingPriceStr,
                onValueChange = { sellingPriceStr = it },
                label = { Text("Selling Price (KES)") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
            )

            if (activeBusiness?.role == "OWNER") {
                OutlinedTextField(
                    value = purchaseCostStr,
                    onValueChange = { purchaseCostStr = it },
                    label = { Text("Purchase Cost (KES, Owner Only)") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )
            }

            if (productId == null) {
                OutlinedTextField(
                    value = initialStockStr,
                    onValueChange = { initialStockStr = it },
                    label = { Text("Initial Stock (supports decimals like 1.5)") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )
            }

            OutlinedTextField(
                value = minStockStr,
                onValueChange = { minStockStr = it },
                label = { Text("Minimum Stock Threshold") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
            )

            Spacer(modifier = Modifier.height(16.dp))

            Button(
                onClick = {
                    val sPrice = BigDecimalFormatting.parseBigDecimal(sellingPriceStr)
                    val pCost = BigDecimalFormatting.parseBigDecimal(purchaseCostStr).let { if (it > BigDecimal.ZERO) it else null }
                    val initStock = BigDecimalFormatting.parseBigDecimal(initialStockStr)
                    val minStock = BigDecimalFormatting.parseBigDecimal(minStockStr)

                    if (name.isNotBlank()) {
                        if (productId == null) {
                            viewModel.createProduct(name, category, barcode.ifBlank { null }, baseUnit, sPrice, pCost, initStock, minStock)
                        } else {
                            viewModel.updateProduct(productId, name, category, barcode.ifBlank { null }, baseUnit, sPrice, pCost, minStock)
                        }
                        onNavigateBack()
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = emeraldAccent)
            ) {
                Text(if (productId == null) "Save Product" else "Update Product")
            }

            TextButton(onClick = onNavigateBack, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                Text("Cancel", color = Color.Gray)
            }
        }
    }
}
