package com.sputnik.maps.ui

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
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sputnik.maps.AppTab
import com.sputnik.maps.AppViewModel
import com.sputnik.maps.ui.components.BrandMark
import com.sputnik.maps.ui.screens.MapScreen
import com.sputnik.maps.ui.screens.MetroScreen
import com.sputnik.maps.ui.screens.NavigatorScreen
import com.sputnik.maps.ui.screens.SettingsSheet
import com.sputnik.maps.ui.screens.TransportScreen
import com.sputnik.maps.ui.theme.SputnikTheme
import com.sputnik.maps.ui.theme.ThemeMode

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SputnikApp(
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

    SputnikTheme(
        themeId = vm.themeId,
        darkTheme = darkTheme,
        contrast = vm.contrast,
        dynamicColor = vm.dynamicColor,
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.surface),
        ) {
            val wide = maxWidth >= 720.dp
            val scheme = MaterialTheme.colorScheme
            if (vm.navigationActive) {
                // Navigation is a focused, full-screen hero moment: navigation chrome steps aside.
                CurrentScreen(
                    vm = vm,
                    darkTheme = darkTheme,
                    previewMetroLineId = previewMetroLineId,
                    previewMetroStationId = previewMetroStationId,
                    modifier = Modifier.fillMaxSize(),
                )
            } else if (wide) {
                Row(modifier = Modifier.fillMaxSize()) {
                    NavigationRail(
                        containerColor = scheme.surfaceContainer,
                        header = { BrandMark(size = 44.dp, onClick = { vm.settingsOpen = true }) },
                    ) {
                        AppTab.entries.forEach { tab ->
                            val selected = vm.selectedTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { vm.selectedTab = tab },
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
                    ShortNavigationBar(containerColor = scheme.surfaceContainer) {
                        AppTab.entries.forEach { tab ->
                            val selected = vm.selectedTab == tab
                            ShortNavigationBarItem(
                                selected = selected,
                                onClick = { vm.selectedTab = tab },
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
            AppTab.TRANSIT -> TransportScreen(vm = vm, darkTheme = darkTheme, modifier = modifier)
            AppTab.METRO -> MetroScreen(
                vm = vm,
                modifier = modifier,
                initialLineId = previewMetroLineId,
                initialStationId = previewMetroStationId,
            )
        }
    }
}
