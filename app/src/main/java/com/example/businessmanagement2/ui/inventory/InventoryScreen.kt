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

    NavHost(navController = navController, startDestination = "catalog") {
        composable("catalog") {
            ProductCatalogScreen(
                viewModel = viewModel,
                onNavigateToAddProduct = { navController.navigate("add_product") },
                onNavigateToEditProduct = { productId -> navController.navigate("edit_product/$productId") }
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
