package com.example.businessmanagement2.ui.inventory

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController

@Composable
fun InventoryScreen(
    scannedBarcode: String? = null,
    initialAction: String? = null,
    initialProductId: String? = null,
    viewModel: ProductViewModel = hiltViewModel(),
    onNavigateToScanner: (String) -> Unit = {},
    onClearScannedBarcode: () -> Unit = {}
) {
    val navController = rememberNavController()

    LaunchedEffect(scannedBarcode) {
        if (!scannedBarcode.isNullOrBlank()) {
            onClearScannedBarcode()
        }
    }

    LaunchedEffect(initialAction, initialProductId) {
        when {
            initialAction == "add_product" -> {
                navController.navigate("add_product")
            }
            initialAction == "receive_stock" && !initialProductId.isNullOrBlank() -> {
                navController.navigate("receive_stock/$initialProductId")
            }
            initialAction == "receive_stock" || initialAction == "stock_in" -> {
                navController.navigate("receive_stock")
            }
            !initialProductId.isNullOrBlank() -> {
                navController.navigate("receive_stock/$initialProductId")
            }
        }
    }

    // NavHost ALWAYS starts at "catalog" so Back returns to catalog, never a blank screen
    NavHost(navController = navController, startDestination = "catalog") {
        composable("catalog") {
            ProductCatalogScreen(
                viewModel = viewModel,
                onNavigateToAddProduct = { navController.navigate("add_product") },
                onNavigateToEditProduct = { productId -> navController.navigate("edit_product/$productId") },
                onNavigateToReceiveStock = { productId -> navController.navigate("receive_stock/$productId") }
            )
        }
        composable("receive_stock") {
            ReceiveStockScreen(
                productId = null,
                viewModel = viewModel,
                onNavigateBack = { navController.popBackStack() }
            )
        }
        composable("receive_stock/{productId}") { backStackEntry ->
            val pId = backStackEntry.arguments?.getString("productId")
            ReceiveStockScreen(
                productId = pId,
                viewModel = viewModel,
                onNavigateBack = { navController.popBackStack() }
            )
        }
        composable("add_product") {
            AddEditProductScreen(
                productId = null,
                scannedBarcode = scannedBarcode,
                viewModel = viewModel,
                onNavigateToScanner = { onNavigateToScanner("PICK_BARCODE") },
                onNavigateBack = { navController.popBackStack() }
            )
        }
        composable("edit_product/{productId}") { backStackEntry ->
            val productId = backStackEntry.arguments?.getString("productId")
            AddEditProductScreen(
                productId = productId,
                scannedBarcode = scannedBarcode,
                viewModel = viewModel,
                onNavigateToScanner = { onNavigateToScanner("PICK_BARCODE") },
                onNavigateBack = { navController.popBackStack() }
            )
        }
    }
}
