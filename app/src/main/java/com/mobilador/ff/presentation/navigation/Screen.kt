package com.mobilador.ff.presentation.navigation

/**
 * Destinos de navegação do app.
 */
sealed class Screen(val route: String) {
    data object Splash : Screen("splash")
    data object Wizard : Screen("wizard")
    data object Dashboard : Screen("dashboard")
    data object Devices : Screen("devices")
    data object Profiles : Screen("profiles")
    data object ControlEditor : Screen("control_editor/{profileId}") {
        fun createRoute(profileId: String) = "control_editor/$profileId"
    }
    data object Sensitivity : Screen("sensitivity/{profileId}") {
        fun createRoute(profileId: String) = "sensitivity/$profileId"
    }
    data object Settings : Screen("settings")
    data object Diagnostics : Screen("diagnostics")
    data object TestMapping : Screen("test_mapping")
    data object PrivacyPolicy : Screen("privacy_policy")
    data object TermsOfUse : Screen("terms_of_use")
}
