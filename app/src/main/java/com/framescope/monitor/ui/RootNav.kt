package com.framescope.monitor.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.framescope.monitor.AppContainer
import com.framescope.monitor.core.SessionRecord
import com.framescope.monitor.ui.screens.FpsScreen
import com.framescope.monitor.ui.screens.HomeScreen
import com.framescope.monitor.ui.screens.OverlayScreen
import com.framescope.monitor.ui.screens.SessionDetailScreen
import com.framescope.monitor.ui.screens.SessionsScreen
import com.framescope.monitor.ui.screens.SettingsScreen
import com.framescope.monitor.ui.screens.ToolsScreen
import com.framescope.monitor.ui.theme.AppBackdrop
import com.framescope.monitor.ui.theme.Space

enum class AppTab(val label: String, val icon: ImageVector) {
    HOME("Home", Icons.Rounded.Home),
    FPS("FPS", Icons.Rounded.Speed),
    TOOLS("Tools", Icons.Rounded.Terminal),
    SETTINGS("Settings", Icons.Rounded.Tune)
}

/** The four primary destinations; sessions and overlay settings remain focused subpages. */
@Composable
fun FrameScopeRoot(
    container: AppContainer,
    widthSizeClass: WindowWidthSizeClass,
    onRequestOverlayPermission: () -> Unit,
    onRequestScreenRecord: () -> Unit = {}
) {
    var tab by rememberSaveable { mutableStateOf(AppTab.HOME) }
    var openSession by remember { mutableStateOf<SessionRecord?>(null) }
    var sessionsOpen by rememberSaveable { mutableStateOf(false) }
    var overlayOpen by rememberSaveable { mutableStateOf(false) }

    BackHandler(enabled = openSession != null || sessionsOpen || overlayOpen) {
        when {
            openSession != null -> openSession = null
            sessionsOpen -> sessionsOpen = false
            overlayOpen -> overlayOpen = false
        }
    }

    val contentModifier = if (widthSizeClass == WindowWidthSizeClass.Compact) {
        Modifier.fillMaxHeight()
    } else {
        Modifier.fillMaxHeight().widthIn(max = 720.dp)
    }

    AppBackdrop(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentAlignment = Alignment.TopCenter
            ) {
                Box(modifier = contentModifier) {
                    val session = openSession
                    when {
                        session != null -> SessionDetailScreen(
                            session = session,
                            threshold = container.settings.fpsThreshold.flow.collectAsStateValue(),
                            onBack = { openSession = null },
                            onUpdateNote = { note -> container.store.updateNote(session.id, note) },
                            bottomPadding = Space.xl
                        )
                        sessionsOpen -> SessionsScreen(
                            container = container,
                            onOpenSession = { openSession = it },
                            onBack = { sessionsOpen = false },
                            bottomPadding = Space.xl
                        )
                        overlayOpen -> OverlayScreen(
                            container = container,
                            onRequestOverlayPermission = onRequestOverlayPermission,
                            onBack = { overlayOpen = false },
                            bottomPadding = Space.xl
                        )
                        else -> AnimatedContent(
                            targetState = tab,
                            transitionSpec = {
                                fadeIn(animationSpec = tween(220)) togetherWith
                                    fadeOut(animationSpec = tween(160))
                            },
                            label = "tab"
                        ) { current ->
                            TabContent(
                                tab = current,
                                container = container,
                                onRequestScreenRecord = onRequestScreenRecord,
                                bottomPadding = Space.xl,
                                onOpenSettings = { tab = AppTab.SETTINGS },
                                onOpenFps = { tab = AppTab.FPS },
                                onOpenOverlay = { overlayOpen = true },
                                onOpenSessions = { sessionsOpen = true },
                                onOpenSession = { openSession = it }
                            )
                        }
                    }
                }
            }
            if (openSession == null && !sessionsOpen && !overlayOpen) {
                FrameScopeNavigationBar(tab = tab, onSelect = { tab = it })
            }
        }
    }
}

@Composable
private fun FrameScopeNavigationBar(
    tab: AppTab,
    onSelect: (AppTab) -> Unit,
    modifier: Modifier = Modifier
) {
    NavigationBar(
        modifier = modifier
            .padding(horizontal = Space.md, vertical = Space.sm)
            .clip(RoundedCornerShape(28.dp)),
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        tonalElevation = 2.dp
    ) {
        AppTab.entries.forEach { entry ->
            NavigationBarItem(
                selected = tab == entry,
                onClick = { onSelect(entry) },
                icon = { Icon(entry.icon, contentDescription = null) },
                label = { Text(entry.label) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    selectedTextColor = MaterialTheme.colorScheme.onSurface,
                    indicatorColor = MaterialTheme.colorScheme.secondaryContainer,
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                )
            )
        }
    }
}

@Composable
private fun TabContent(
    tab: AppTab,
    container: AppContainer,
    onRequestScreenRecord: () -> Unit,
    bottomPadding: androidx.compose.ui.unit.Dp,
    onOpenSettings: () -> Unit,
    onOpenFps: () -> Unit,
    onOpenOverlay: () -> Unit,
    onOpenSessions: () -> Unit,
    onOpenSession: (SessionRecord) -> Unit
) {
    when (tab) {
        AppTab.HOME -> HomeScreen(
            container = container,
            onOpenSettings = onOpenSettings,
            onOpenFps = onOpenFps,
            bottomPadding = bottomPadding
        )
        AppTab.FPS -> FpsScreen(
            container = container,
            onOpenSettings = onOpenSettings,
            onOpenOverlay = onOpenOverlay,
            onOpenSessions = onOpenSessions,
            onRequestScreenRecord = onRequestScreenRecord,
            bottomPadding = bottomPadding
        )
        AppTab.TOOLS -> ToolsScreen(container = container, bottomPadding = bottomPadding)
        AppTab.SETTINGS -> SettingsScreen(container = container, bottomPadding = bottomPadding)
    }
}
