package com.kiment.nightrecorder

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.Surface
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.kiment.nightrecorder.data.SettingsRepository
import com.kiment.nightrecorder.ui.history.HistoryScreen
import com.kiment.nightrecorder.ui.home.HomeScreen
import com.kiment.nightrecorder.ui.onboarding.OnboardingScreen
import com.kiment.nightrecorder.ui.report.ReportScreen
import com.kiment.nightrecorder.ui.settings.SettingsScreen
import com.kiment.nightrecorder.ui.theme.NightRecorderTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            NightRecorderTheme {
                val settingsRepository = remember { SettingsRepository(applicationContext) }
                val onboardingDone by settingsRepository.onboardingDone
                    .collectAsState(initial = null)
                val scope = rememberCoroutineScope()

                when (onboardingDone) {
                    null -> Surface {} // flag DataStore pas encore lu
                    false -> OnboardingScreen(
                        onFinish = {
                            scope.launch { settingsRepository.setOnboardingDone() }
                        },
                    )
                    true -> {
                        val navController = rememberNavController()
                        NavHost(navController = navController, startDestination = "home") {
                            composable("home") {
                                HomeScreen(
                                    onOpenReport = { navController.navigate("report/$it") },
                                    onOpenHistory = { navController.navigate("history") },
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
                            composable("history") {
                                HistoryScreen(
                                    onOpenReport = { navController.navigate("report/$it") },
                                    onBack = { navController.popBackStack() },
                                )
                            }
                            composable("settings") {
                                SettingsScreen(onBack = { navController.popBackStack() })
                            }
                        }
                    }
                }
            }
        }
    }
}
