package com.karuhundeveloper.androidvps.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.karuhundeveloper.androidvps.core.ServerController
import com.karuhundeveloper.androidvps.ui.screens.HomeScreen
import com.karuhundeveloper.androidvps.ui.screens.ProjectsScreen
import com.karuhundeveloper.androidvps.ui.screens.ServicesScreen
import com.karuhundeveloper.androidvps.ui.screens.SettingsScreen
import com.karuhundeveloper.androidvps.ui.screens.TerminalScreen
import com.karuhundeveloper.androidvps.ui.screens.TunnelScreen
import com.karuhundeveloper.androidvps.ui.theme.Accent
import com.karuhundeveloper.androidvps.ui.theme.AccentInk
import com.karuhundeveloper.androidvps.ui.theme.Ink
import com.karuhundeveloper.androidvps.ui.theme.Line
import com.karuhundeveloper.androidvps.ui.theme.SurfaceRaised
import com.karuhundeveloper.androidvps.ui.theme.TextPrimary
import com.karuhundeveloper.androidvps.ui.theme.TextSecondary
import kotlinx.coroutines.launch

internal enum class AppPage(val label: String, val icon: ImageVector, val subtitle: String) {
    HOME("Home", Icons.Outlined.Home, "Status dan pengaturan awal"),
    SERVICES("Services", Icons.Outlined.Dns, "Layanan, runtime, dan jadwal"),
    PROJECTS("Projects", Icons.Outlined.Folder, "Kelola situs dan aplikasi"),
    TERMINAL("Terminal", Icons.Outlined.Terminal, "Jalankan perintah Debian"),
    TUNNEL("Tunnel", Icons.Outlined.Cloud, "Kelola akses dari luar"),
    SETTINGS("Settings", Icons.Outlined.Settings, "Backup dan pengaturan perangkat"),
}

private val bottomNavPages = listOf(
    AppPage.HOME,
    AppPage.SERVICES,
    AppPage.PROJECTS,
    AppPage.TERMINAL,
)

@Composable
fun AppRoot(controller: ServerController) {
    val state by controller.state.collectAsStateWithLifecycle()
    var pageKey by rememberSaveable { mutableStateOf(AppPage.HOME.name) }
    var guideVisible by rememberSaveable { mutableStateOf(false) }
    val page = AppPage.entries.firstOrNull { it.name == pageKey } ?: AppPage.HOME
    val pageState = rememberSaveableStateHolder()
    val drawer = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val imeVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            permission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    val choosePage: (AppPage) -> Unit = { next ->
        pageKey = next.name
        guideVisible = false
        if (drawer.isOpen) scope.launch { drawer.close() }
    }
    val renderPage: @Composable () -> Unit = {
        pageState.SaveableStateProvider(page.name) {
            when (page) {
                AppPage.HOME -> HomeScreen(
                    state = state,
                    controller = controller,
                    onServices = { choosePage(AppPage.SERVICES) },
                    onTunnel = { choosePage(AppPage.TUNNEL) },
                )
                AppPage.SERVICES -> ServicesScreen(state, controller, allowBack = !drawer.isOpen)
                AppPage.PROJECTS -> ProjectsScreen(state, controller)
                AppPage.TERMINAL -> TerminalScreen(controller)
                AppPage.TUNNEL -> TunnelScreen(state, controller)
                AppPage.SETTINGS -> SettingsScreen(state, controller, allowBack = !drawer.isOpen)
            }
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = maxWidth >= 760.dp
        LaunchedEffect(wide) {
            if (wide && drawer.isOpen) drawer.close()
        }
        if (wide) {
            Row(Modifier.fillMaxSize()) {
                Surface(
                    modifier = Modifier.width(248.dp).fillMaxHeight(),
                    color = SurfaceRaised,
                ) {
                    PageSidebar(page, choosePage)
                }
                PageScaffold(
                    modifier = Modifier.weight(1f),
                    page = page,
                    onMenu = null,
                    onGuide = { guideVisible = true },
                    content = renderPage,
                )
            }
        } else {
            BackHandler(enabled = drawer.isOpen) {
                scope.launch { drawer.close() }
            }
            ModalNavigationDrawer(
                drawerState = drawer,
                // Keep swipe gestures in the active page (important for the terminal).
                gesturesEnabled = drawer.isOpen,
                drawerContent = {
                    ModalDrawerSheet(
                        modifier = Modifier.widthIn(max = 320.dp).fillMaxWidth(),
                        drawerContainerColor = SurfaceRaised,
                        windowInsets = WindowInsets(0, 0, 0, 0),
                    ) {
                        PageSidebar(page, choosePage)
                    }
                },
            ) {
                PageScaffold(
                    modifier = Modifier.fillMaxSize(),
                    page = page,
                    onMenu = { scope.launch { drawer.open() } },
                    showBottomNav = !imeVisible,
                    onSelectPage = choosePage,
                    onGuide = { guideVisible = true },
                    content = renderPage,
                )
            }
        }
    }
    if (guideVisible) PageGuideDialog(page) { guideVisible = false }
}

@Composable
private fun PageSidebar(active: AppPage, onSelect: (AppPage) -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize()
            .statusBarsPadding().navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .selectableGroup()
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text("AndroidVPS", modifier = Modifier.padding(start = 12.dp),
            style = MaterialTheme.typography.titleLarge, color = TextPrimary)
        Text("Navigasi", modifier = Modifier.padding(start = 12.dp, bottom = 8.dp),
            style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        AppPage.entries.forEach { page ->
            val selected = page == active
            Row(
                modifier = Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (selected) Accent.copy(alpha = 0.18f) else SurfaceRaised)
                    .selectable(selected = selected, role = Role.Tab, onClick = { onSelect(page) })
                    .heightIn(min = 56.dp)
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(page.icon, contentDescription = null, tint = if (selected) Accent else TextSecondary)
                Column(Modifier.weight(1f)) {
                    Text(page.label, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                    Text(page.subtitle, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                }
            }
        }
    }
}

@Composable
private fun PageScaffold(
    modifier: Modifier,
    page: AppPage,
    onMenu: (() -> Unit)?,
    onGuide: () -> Unit,
    showBottomNav: Boolean = false,
    onSelectPage: (AppPage) -> Unit = {},
    content: @Composable () -> Unit,
) {
    Scaffold(
        modifier = modifier.navigationBarsPadding(),
        containerColor = Ink,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = { if (showBottomNav) PageBottomNav(page, onSelectPage) },
        topBar = {
            Column(Modifier.statusBarsPadding()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (onMenu != null) {
                        IconButton(onClick = onMenu) {
                            Icon(Icons.Outlined.Menu, contentDescription = "Buka sidebar", tint = TextPrimary)
                        }
                    }
                    Text(
                        text = page.label,
                        modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                    )
                    IconButton(onClick = onGuide) {
                        Icon(Icons.Outlined.Info, contentDescription = "Cara pakai ${page.label}", tint = Accent)
                    }
                }
                HorizontalDivider(color = Line)
            }
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) { content() }
    }
}

@Composable
private fun PageBottomNav(active: AppPage, onSelect: (AppPage) -> Unit) {
    Column {
        HorizontalDivider(color = Line)
        NavigationBar(
            containerColor = Ink,
            tonalElevation = 0.dp,
            // PageScaffold already applies the Android navigation-bar insets.
            windowInsets = WindowInsets(0, 0, 0, 0),
        ) {
            bottomNavPages.forEach { page ->
                NavigationBarItem(
                    selected = active == page,
                    onClick = { onSelect(page) },
                    icon = { Icon(page.icon, contentDescription = null) },
                    label = {
                        Text(page.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = AccentInk,
                        selectedTextColor = Accent,
                        indicatorColor = Accent,
                        unselectedIconColor = TextSecondary,
                        unselectedTextColor = TextSecondary,
                    ),
                )
            }
        }
    }
}
