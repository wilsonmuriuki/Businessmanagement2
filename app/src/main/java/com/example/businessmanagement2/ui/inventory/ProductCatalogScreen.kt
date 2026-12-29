package com.example.businessmanagement2.ui.inventory

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.businessmanagement2.util.BigDecimalFormatting
import com.example.businessmanagement2.util.QuantityUnit

@Composable
fun ProductCatalogScreen(
    viewModel: ProductViewModel = hiltViewModel(),
    onNavigateToAddProduct: () -> Unit,
    onNavigateToEditProduct: (String) -> Unit,
    onNavigateToReceiveStock: (String) -> Unit = {}
) {
    val products by viewModel.products.collectAsState()
    val activeBusiness by viewModel.activeBusiness.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val selectedCategory by viewModel.selectedCategory.collectAsState()
    val lowStockOnly by viewModel.lowStockOnly.collectAsState()

    val categories = listOf("Grains & Flour", "Dairy", "Cooking Oil", "Eggs & Poultry", "Beverages", "Household")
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
                Text("Inventory Catalog", style = MaterialTheme.typography.headlineMedium, color = Color.White)
                if (activeBusiness?.role == "OWNER") {
                    Button(
                        onClick = onNavigateToAddProduct,
                        colors = ButtonDefaults.buttonColors(containerColor = emeraldAccent)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Add Product")
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { viewModel.searchQuery.value = it },
                label = { Text("Search by name or barcode") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            Spacer(modifier = Modifier.height(12.dp))

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = selectedCategory == null,
                        onClick = { viewModel.selectedCategory.value = null },
                        label = { Text("All") }
                    )
                }
                items(categories) { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { viewModel.selectedCategory.value = if (selectedCategory == cat) null else cat },
                        label = { Text(cat) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                FilterChip(
                    selected = lowStockOnly,
                    onClick = { viewModel.lowStockOnly.value = !lowStockOnly },
                    label = { Text("Low / Negative Stock Alerts") }
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(products) { product ->
                    val unit = QuantityUnit.fromString(product.baseUnit)
                    val formattedStock = BigDecimalFormatting.formatQuantity(product.currentStock, unit)
                    val isLowStock = product.currentStock <= product.minStockThreshold

                    Card(
                        colors = CardDefaults.cardColors(containerColor = charcoalCard),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onNavigateToEditProduct(product.id) }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(product.name, style = MaterialTheme.typography.titleMedium, color = Color.White)
                                Spacer(modifier = Modifier.height(2.dp))
                                Text("${product.category} • Barcode: ${product.barcode ?: "N/A"}", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                                Spacer(modifier = Modifier.height(4.dp))
                                Text("Stock: $formattedStock", style = MaterialTheme.typography.bodyMedium, color = if (isLowStock) MaterialTheme.colorScheme.error else emeraldAccent)
                            }
                            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(BigDecimalFormatting.formatKes(product.sellingPrice), style = MaterialTheme.typography.titleMedium, color = Color.White)
                                if (activeBusiness?.role == "OWNER" && product.purchaseCost != null) {
                                    Text("Cost: ${BigDecimalFormatting.formatKes(product.purchaseCost)}", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                                }
                                OutlinedButton(
                                    onClick = { onNavigateToReceiveStock(product.id) },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                    modifier = Modifier.height(28.dp)
                                ) {
                                    Text("Receive Stock", style = MaterialTheme.typography.labelSmall, color = emeraldAccent)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
