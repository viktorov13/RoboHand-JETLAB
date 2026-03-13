package com.example.robotarm.ui.theme.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.PanTool
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.*
import androidx.compose.runtime.getValue
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.navigation.NavController
import androidx.navigation.compose.currentBackStackEntryAsState

@Composable
fun MyBottomBar(navController: NavController) {
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    val profileRoutes = listOf("profile_main", "history", "support", "settings")
    val isProfileTab = currentRoute in profileRoutes

    NavigationBar(containerColor = Color.White) {

        // Кнопка 1: Рука (Control)
        NavigationBarItem(
            icon = { Icon(Icons.Default.PanTool, null) },
            selected = currentRoute == "control",
            onClick = {
                if (currentRoute != "control") {
                    val restoredExisting = navController.popBackStack("control", inclusive = false)
                    if (!restoredExisting) {
                        navController.navigate("control") {
                            launchSingleTop = true
                        }
                    }
                }
            },
            colors = NavigationBarItemDefaults.colors(indicatorColor = Color(0xFFDDE6F8))
        )

        // Кнопка 2: Папка (Presets)
        NavigationBarItem(
            icon = { Icon(Icons.Default.Folder, null) },
            selected = currentRoute == "presets",
            onClick = {
                if (currentRoute != "presets") {
                    val restoredExisting = navController.popBackStack("presets", inclusive = false)
                    if (!restoredExisting) {
                        navController.navigate("presets") {
                            popUpTo("control") { inclusive = true }
                            launchSingleTop = true
                        }
                    }
                }
            }
        )

        // Кнопка 3: Профиль
        NavigationBarItem(
            icon = { Icon(Icons.Default.Person, null) },
            selected = isProfileTab,
            onClick = {
                if (isProfileTab && currentRoute != "profile_main") {
                    navController.popBackStack("profile_main", inclusive = false)
                } else if (!isProfileTab) {
                    val restoredExisting = navController.popBackStack("profile_main", inclusive = false)
                    if (!restoredExisting) {
                        navController.navigate("profile") {
                            popUpTo("control") { inclusive = true }
                            launchSingleTop = true
                        }
                    }
                }
            }
        )
    }
}
