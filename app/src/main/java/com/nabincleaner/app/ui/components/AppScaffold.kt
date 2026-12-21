package com.nabincleaner.app.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.nabincleaner.app.ui.navigation.Routes
import com.nabincleaner.app.ui.theme.*

data class NavItem(val route: String, val label: String, val icon: ImageVector)

@Composable
fun AppScaffold(
    currentRoute: String,
    navController: NavController,
    content: @Composable () -> Unit
) {
    val items = listOf(
        NavItem(Routes.DASHBOARD, "Home", Icons.Rounded.Home),
        NavItem(Routes.CLEANER, "Clean", Icons.Rounded.CleaningServices),
        NavItem(Routes.SECURITY, "Secure", Icons.Rounded.Security),
        NavItem(Routes.OPTIMIZER, "Optimize", Icons.Rounded.Speed),
        NavItem(Routes.MAINTENANCE, "Auto", Icons.Rounded.Schedule)
    )

    Scaffold(
        containerColor = SurfaceLight,
        bottomBar = {
            NavigationBar(
                containerColor = CardWhite,
                tonalElevation = 0.dp
            ) {
                items.forEach { item ->
                    val selected = currentRoute == item.route
                    NavigationBarItem(
                        selected = selected,
                        onClick = {
                            if (!selected) {
                                navController.navigate(item.route) {
                                    popUpTo(Routes.DASHBOARD) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            }
                        },
                        icon = {
                            Icon(
                                item.icon,
                                contentDescription = item.label,
                                modifier = Modifier.size(22.dp)
                            )
                        },
                        label = {
                            Text(
                                item.label,
                                fontSize = 11.sp,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                            )
                        },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = BluePrimary,
                            selectedTextColor = BluePrimary,
                            unselectedIconColor = TextTertiary,
                            unselectedTextColor = TextTertiary,
                            indicatorColor = BlueSoft
                        )
                    )
                }
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = padding.calculateBottomPadding())
        ) {
            content()
        }
    }
}
