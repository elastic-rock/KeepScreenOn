package com.elasticrock.keepscreenon.data.model

sealed class KeepScreenOnState {
    data class Enabled(val currentTimeout: Int, val previousTimeout: Int): KeepScreenOnState()
    data class Disabled(val currentTimeout: Int, val maximumTimeout: Int): KeepScreenOnState()
    data class PermissionNotGranted(val settingsAction: String): KeepScreenOnState()
}
