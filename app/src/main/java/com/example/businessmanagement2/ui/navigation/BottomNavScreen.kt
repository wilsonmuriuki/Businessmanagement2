package com.example.businessmanagement2.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Inventory
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.ui.graphics.vector.ImageVector

sealed class BottomNavScreen(
    val route: String,
    val title: String,
    val icon: ImageVector
) {
    object Dashboard : BottomNavScreen("dashboard", "Dashboard", Icons.Default.Dashboard)
    object Inventory : BottomNavScreen("inventory", "Inventory", Icons.Default.Inventory)
    object Pos : BottomNavScreen("pos", "POS", Icons.Default.PointOfSale)
    object Analytics : BottomNavScreen("analytics", "Analytics", Icons.Default.Analytics)
    object More : BottomNavScreen("more", "More", Icons.Default.MoreHoriz)

    companion object {
        val items = listOf(Dashboard, Inventory, Pos, Analytics, More)
    }
}
