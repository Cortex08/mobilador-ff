package com.mobilador.ff.presentation.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.mobilador.ff.presentation.screens.dashboard.DashboardScreen
import com.mobilador.ff.presentation.screens.devices.DevicesScreen
import com.mobilador.ff.presentation.screens.diagnostics.DiagnosticsScreen
import com.mobilador.ff.presentation.screens.editor.ControlEditorScreen
import com.mobilador.ff.presentation.screens.profiles.ProfilesScreen
import com.mobilador.ff.presentation.screens.sensitivity.SensitivityScreen
import com.mobilador.ff.presentation.screens.settings.SettingsScreen
import com.mobilador.ff.presentation.screens.settings.PrivacyPolicyScreen
import com.mobilador.ff.presentation.screens.settings.TermsOfUseScreen
import com.mobilador.ff.presentation.screens.splash.SplashScreen
import com.mobilador.ff.presentation.screens.testmapping.TestMappingScreen
import com.mobilador.ff.presentation.screens.wizard.WizardScreen

@Composable
fun MobiladorNavGraph(
    navController: NavHostController,
    startDestination: String = Screen.Splash.route,
) {
    NavHost(navController = navController, startDestination = startDestination) {

        composable(Screen.Splash.route) {
            SplashScreen(onFinished = { firstRun ->
                val dest = if (firstRun) Screen.Wizard.route else Screen.Dashboard.route
                navController.navigate(dest) {
                    popUpTo(Screen.Splash.route) { inclusive = true }
                }
            })
        }

        composable(Screen.Wizard.route) {
            WizardScreen(onComplete = {
                navController.navigate(Screen.Dashboard.route) {
                    popUpTo(Screen.Wizard.route) { inclusive = true }
                }
            })
        }

        composable(Screen.Dashboard.route) {
            DashboardScreen(
                onNavigateDevices = { navController.navigate(Screen.Devices.route) },
                onNavigateProfiles = { navController.navigate(Screen.Profiles.route) },
                onNavigateSettings = { navController.navigate(Screen.Settings.route) },
                onNavigateEditor = { profileId ->
                    navController.navigate(Screen.ControlEditor.createRoute(profileId))
                },
                onNavigateTestMapping = { navController.navigate(Screen.TestMapping.route) },
            )
        }

        composable(Screen.TestMapping.route) {
            TestMappingScreen(onBack = { navController.popBackStack() })
        }

        composable(Screen.Devices.route) {
            DevicesScreen(onBack = { navController.popBackStack() })
        }

        composable(Screen.Profiles.route) {
            ProfilesScreen(
                onBack = { navController.popBackStack() },
                onEditProfile = { profileId ->
                    navController.navigate(Screen.ControlEditor.createRoute(profileId))
                },
                onEditSensitivity = { profileId ->
                    navController.navigate(Screen.Sensitivity.createRoute(profileId))
                },
            )
        }

        composable(
            route = Screen.ControlEditor.route,
            arguments = listOf(navArgument("profileId") { type = NavType.StringType }),
        ) { entry ->
            val profileId = entry.arguments?.getString("profileId") ?: return@composable
            ControlEditorScreen(
                profileId = profileId,
                onBack = { navController.popBackStack() },
            )
        }

        composable(
            route = Screen.Sensitivity.route,
            arguments = listOf(navArgument("profileId") { type = NavType.StringType }),
        ) { entry ->
            val profileId = entry.arguments?.getString("profileId") ?: return@composable
            SensitivityScreen(
                profileId = profileId,
                onBack = { navController.popBackStack() },
            )
        }

        composable(Screen.Settings.route) {
            SettingsScreen(
                onBack = { navController.popBackStack() },
                onNavigateDiagnostics = { navController.navigate(Screen.Diagnostics.route) },
                onNavigatePrivacy = { navController.navigate(Screen.PrivacyPolicy.route) },
                onNavigateTerms = { navController.navigate(Screen.TermsOfUse.route) },
            )
        }

        composable(Screen.Diagnostics.route) {
            DiagnosticsScreen(onBack = { navController.popBackStack() })
        }

        composable(Screen.PrivacyPolicy.route) {
            PrivacyPolicyScreen(onBack = { navController.popBackStack() })
        }

        composable(Screen.TermsOfUse.route) {
            TermsOfUseScreen(onBack = { navController.popBackStack() })
        }
    }
}
