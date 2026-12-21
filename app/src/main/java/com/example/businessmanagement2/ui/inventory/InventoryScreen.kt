package com.example.businessmanagement2.ui.inventory

import androidx.compose.runtime.Composable
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController

@Composable
fun InventoryScreen(
    viewModel: ProductViewModel = hiltViewModel()
) {
    val navController = rememberNavController()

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
                viewModel = viewModel,
                onNavigateBack = { navController.popBackStack() }
            )
        }
        composable("edit_product/{productId}") { backStackEntry ->
            val productId = backStackEntry.arguments?.getString("productId")
            AddEditProductScreen(
                productId = productId,
                viewModel = viewModel,
                onNavigateBack = { navController.popBackStack() }
            )
        }
    }
}
