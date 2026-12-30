package com.mapsd3.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.ShortNavigationBar
import androidx.compose.material3.ShortNavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mapsd3.AppTab
import com.mapsd3.AppViewModel
import com.mapsd3.ui.components.BrandMark
import com.mapsd3.ui.screens.MapScreen
import com.mapsd3.ui.screens.MetroScreen
import com.mapsd3.ui.screens.NavigatorScreen
import com.mapsd3.ui.screens.SettingsSheet
import com.mapsd3.ui.theme.MapsD3Theme
import com.mapsd3.ui.theme.ThemeMode
import com.mapsd3.widget.MiniMapWidgetProvider

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MapsD3App(
    vm: AppViewModel,
    previewMetroLineId: String? = null,
    previewMetroStationId: String? = null,
) {
    val systemDark = isSystemInDarkTheme()
    val darkTheme = when (vm.themeMode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    // Keep home-screen mini-map widgets in sync with the selected map skin / dark mode.
    val widgetContext = LocalContext.current
    val inspection = LocalInspectionMode.current
    LaunchedEffect(vm.mapStyle, darkTheme) {
        if (!inspection) {
            runCatching { MiniMapWidgetProvider.updateAll(widgetContext) }
        }
    }

    MapsD3Theme(
        themeId = vm.themeId,
        darkTheme = darkTheme,
        contrast = vm.contrast,
        dynamicColor = vm.dynamicColor,
    ) {
        // System back walks our tab history before the activity is allowed to finish.
        BackHandler(enabled = !vm.navigationActive && vm.canGoBack) {
            vm.goBack()
        }
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.surface),
        ) {
            val wide = maxWidth >= 720.dp
            val scheme = MaterialTheme.colorScheme
            // Navigation is a focused, full-screen hero moment: only the navigation chrome steps aside
            // while the current screen stays composed, so its active-route state is never lost.
            if (wide) {
                Row(modifier = Modifier.fillMaxSize()) {
                    if (!vm.navigationActive) {
                        NavigationRail(
                            containerColor = scheme.surfaceContainer,
                            header = { BrandMark(size = 44.dp, onClick = { vm.settingsOpen = true }) },
                        ) {
                            AppTab.entries.forEach { tab ->
                                val selected = vm.selectedTab == tab
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { vm.selectTab(tab) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.label,
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = tab.label,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        )
                                    },
                                )
                            }
                        }
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                    ) {
                        CurrentScreen(
                            vm = vm,
                            darkTheme = darkTheme,
                            previewMetroLineId = previewMetroLineId,
                            previewMetroStationId = previewMetroStationId,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            } else {
                Column(modifier = Modifier.fillMaxSize()) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                    ) {
                        CurrentScreen(
                            vm = vm,
                            darkTheme = darkTheme,
                            previewMetroLineId = previewMetroLineId,
                            previewMetroStationId = previewMetroStationId,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    if (!vm.navigationActive) {
                        ShortNavigationBar(containerColor = scheme.surfaceContainer) {
                            AppTab.entries.forEach { tab ->
                                val selected = vm.selectedTab == tab
                                ShortNavigationBarItem(
                                    selected = selected,
                                    onClick = { vm.selectTab(tab) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.label,
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = tab.label,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            maxLines = 1,
                                        )
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }

        if (vm.settingsOpen) {
            SettingsSheet(
                vm = vm,
                darkTheme = darkTheme,
                onDismiss = { vm.settingsOpen = false },
            )
        }
    }
}

@Composable
private fun CurrentScreen(
    vm: AppViewModel,
    darkTheme: Boolean,
    previewMetroLineId: String? = null,
    previewMetroStationId: String? = null,
    modifier: Modifier = Modifier,
) {
    Crossfade(
        targetState = vm.selectedTab,
        animationSpec = spring(dampingRatio = 1f, stiffness = 380f),
        label = "tabContent",
    ) { tab ->
        when (tab) {
            AppTab.MAP -> MapScreen(vm = vm, darkTheme = darkTheme, modifier = modifier)
            AppTab.ROUTE -> NavigatorScreen(vm = vm, darkTheme = darkTheme, modifier = modifier)
            AppTab.METRO -> MetroScreen(
                vm = vm,
                modifier = modifier,
                initialLineId = previewMetroLineId,
                initialStationId = previewMetroStationId,
            )
        }
    }
}
