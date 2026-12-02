package com.elasticrock.keepscreenon.ui.glance

import android.content.Context
import android.content.Intent
import android.content.Intent.FLAG_ACTIVITY_NEW_TASK
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.size
import com.elasticrock.keepscreenon.R
import com.elasticrock.keepscreenon.data.model.KeepScreenOnState
import com.elasticrock.keepscreenon.data.repository.KeepScreenOnRepository
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.launch

class Widget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val hiltEntryPoint = EntryPointAccessors.fromApplication(context, WidgetEntryPoint::class.java)
        val keepScreenOnRepository = hiltEntryPoint.keepScreenOnRepository()
        provideContent {
            GlanceTheme {
                WidgetContent(keepScreenOnRepository)
            }
        }
    }
}

@Composable
fun WidgetContent(keepScreenOnRepository: KeepScreenOnRepository) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val keepScreenOnState = keepScreenOnRepository.keepScreenOnState.collectAsState(KeepScreenOnState.Disabled(0,0))
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .clickable {
                when (val state = keepScreenOnState.value) {
                    is KeepScreenOnState.PermissionNotGranted -> {
                        context.startActivity(
                            Intent(state.settingsAction, "package:${context.packageName}".toUri())
                                .addFlags(FLAG_ACTIVITY_NEW_TASK)
                        )
                    }
                    is KeepScreenOnState.Disabled -> {
                        coroutineScope.launch {
                            keepScreenOnRepository.enableKeepScreenOn()
                        }
                    }
                    is KeepScreenOnState.Enabled -> {
                        coroutineScope.launch {
                            keepScreenOnRepository.disableKeepScreenOn()
                        }
                    }
                }
            }
            .background(
                when (keepScreenOnState.value) {
                    is KeepScreenOnState.Disabled -> GlanceTheme.colors.background
                    is KeepScreenOnState.Enabled -> GlanceTheme.colors.primary
                is KeepScreenOnState.PermissionNotGranted -> GlanceTheme.colors.errorContainer
                }
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Image(
            provider = when (keepScreenOnState.value) {
                is KeepScreenOnState.Disabled -> ImageProvider(R.drawable.outline_lock_clock_qs)
                is KeepScreenOnState.Enabled -> ImageProvider(R.drawable.outline_lock_clock_crossed)
                is KeepScreenOnState.PermissionNotGranted -> ImageProvider(R.drawable.outline_error_outline_24)
            },
            contentDescription = null,
            modifier = GlanceModifier.size(40.dp),
            colorFilter = ColorFilter.tint(
                when (keepScreenOnState.value) {
                    is KeepScreenOnState.Disabled -> GlanceTheme.colors.onBackground
                    is KeepScreenOnState.Enabled -> GlanceTheme.colors.onPrimary
                    is KeepScreenOnState.PermissionNotGranted -> GlanceTheme.colors.onErrorContainer
                }
            )
        )
    }
}
