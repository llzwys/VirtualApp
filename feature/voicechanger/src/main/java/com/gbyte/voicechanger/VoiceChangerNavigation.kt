package com.gbyte.voicechanger


import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavOptions
import androidx.navigation.compose.composable

const val VOICE_CHANGER_ROUTE = "voice_changer"

fun NavController.navigateToVoiceChanger(navOptions: NavOptions? = null) {
    navigate(VOICE_CHANGER_ROUTE, navOptions)
}

fun NavGraphBuilder.voiceChangerScreen(
    onNavigateToSettings: () -> Unit = {}
) {
    composable(route = VOICE_CHANGER_ROUTE) {
        VoiceChangerScreen(
            onNavigateToSettings = onNavigateToSettings
        )
    }
}
