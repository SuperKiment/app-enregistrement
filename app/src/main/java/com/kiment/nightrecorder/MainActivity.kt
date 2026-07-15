package com.kiment.nightrecorder

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.kiment.nightrecorder.ui.home.HomeScreen
import com.kiment.nightrecorder.ui.report.ReportScreen
import com.kiment.nightrecorder.ui.settings.SettingsScreen
import com.kiment.nightrecorder.ui.theme.NightRecorderTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            NightRecorderTheme {
                val navController = rememberNavController()
                NavHost(navController = navController, startDestination = "home") {
                    composable("home") {
                        HomeScreen(
                            onOpenReport = { navController.navigate("report/$it") },
                            onOpenSettings = { navController.navigate("settings") },
                        )
                    }
                    composable("report/{sessionId}") { backStackEntry ->
                        val sessionId =
                            backStackEntry.arguments?.getString("sessionId")?.toLongOrNull()
                        if (sessionId != null) {
                            ReportScreen(
                                sessionId = sessionId,
                                onBack = { navController.popBackStack() },
                            )
                        }
                    }
                    composable("settings") {
                        SettingsScreen(onBack = { navController.popBackStack() })
                    }
                }
            }
        }
    }
}
