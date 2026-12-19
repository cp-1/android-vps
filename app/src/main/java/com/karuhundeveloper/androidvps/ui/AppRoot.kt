package com.karuhundeveloper.androidvps.ui

import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.border
import androidx.compose.ui.text.style.TextAlign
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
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
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.FolderOpen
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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.karuhundeveloper.androidvps.R
import com.karuhundeveloper.androidvps.core.ServerController
import com.karuhundeveloper.androidvps.ui.screens.DatabasePage
import com.karuhundeveloper.androidvps.ui.screens.DatabaseRoute
import com.karuhundeveloper.androidvps.ui.screens.FilesScreen
import com.karuhundeveloper.androidvps.ui.screens.HomeScreen
import com.karuhundeveloper.androidvps.ui.screens.ProjectsScreen
import com.karuhundeveloper.androidvps.ui.screens.ProjectImportScreen
import com.karuhundeveloper.androidvps.ui.screens.ProjectImportSource
import com.karuhundeveloper.androidvps.ui.screens.ServicesPage
import com.karuhundeveloper.androidvps.ui.screens.ServicesScreen
import com.karuhundeveloper.androidvps.ui.screens.SettingsPage
import com.karuhundeveloper.androidvps.ui.screens.SettingsScreen
import com.karuhundeveloper.androidvps.ui.screens.TerminalScreen
import com.karuhundeveloper.androidvps.ui.screens.TunnelScreen
import com.karuhundeveloper.androidvps.ui.theme.Accent
import com.karuhundeveloper.androidvps.ui.theme.AppTheme
import com.karuhundeveloper.androidvps.ui.theme.Ink
import com.karuhundeveloper.androidvps.ui.theme.Line
import com.karuhundeveloper.androidvps.ui.theme.SurfaceRaised
import com.karuhundeveloper.androidvps.ui.theme.TextPrimary
import com.karuhundeveloper.androidvps.ui.theme.TextSecondary
import kotlinx.coroutines.launch

internal enum class AppPage(val label: Int, val icon: ImageVector, val subtitle: Int) {
    HOME(R.string.page_home, Icons.Outlined.Home, R.string.page_home_subtitle),
    SERVICES(R.string.page_services, Icons.Outlined.Dns, R.string.page_services_subtitle),
    PROJECTS(R.string.page_projects, Icons.Outlined.Folder, R.string.page_projects_subtitle),
    TERMINAL(R.string.page_terminal, Icons.Outlined.Terminal, R.string.page_terminal_subtitle),
    TUNNEL(R.string.page_tunnel, Icons.Outlined.Cloud, R.string.page_tunnel_subtitle),
    FILES(R.string.page_files, Icons.Outlined.FolderOpen, R.string.page_files_subtitle),
    SETTINGS(R.string.page_settings, Icons.Outlined.Settings, R.string.page_settings_subtitle),
}

private val bottomNavPages = listOf(
    AppPage.HOME,
    AppPage.SERVICES,
    AppPage.PROJECTS,
    AppPage.TERMINAL,
)

@Composable
internal fun AppRoot(
    controller: ServerController,
    language: AppLanguage,
    onLanguageChange: (AppLanguage) -> Unit,
    appTheme: AppTheme,
    onThemeChange: (AppTheme) -> Unit,
) {
    val state by controller.state.collectAsStateWithLifecycle()
    var pageKey by rememberSaveable { mutableStateOf(AppPage.HOME.name) }
    var guideVisible by rememberSaveable { mutableStateOf(false) }
    val page = AppPage.entries.firstOrNull { it.name == pageKey } ?: AppPage.HOME
    var settingsKey by rememberSaveable { mutableStateOf<String?>(null) }
    val settingsPage = if (page == AppPage.SETTINGS) {
        SettingsPage.entries.firstOrNull { it.name == settingsKey }
    } else null
    var servicesKey by rememberSaveable { mutableStateOf<String?>(null) }
    val servicesPage = if (page == AppPage.SERVICES) {
        ServicesPage.entries.firstOrNull { it.name == servicesKey }
    } else null
    var databaseRoute by rememberSaveable(stateSaver = DatabaseRoute.Saver) { mutableStateOf(DatabaseRoute()) }
    var projectId by rememberSaveable { mutableStateOf<String?>(null) }
    var projectFiles by rememberSaveable { mutableStateOf(false) }
    var projectFolderBack by remember { mutableStateOf<(() -> Unit)?>(null) }
    val setProjectFolderBack: ((() -> Unit)?) -> Unit = remember {
        { callback: (() -> Unit)? -> projectFolderBack = callback }
    }
    var projectImportKey by rememberSaveable { mutableStateOf<String?>(null) }
    val projectImport = if (page == AppPage.PROJECTS) {
        ProjectImportSource.entries.firstOrNull { it.name == projectImportKey }
    } else null
    val projects by controller.projects.state.collectAsStateWithLifecycle()
    val activeProject = if (page == AppPage.PROJECTS) projects.firstOrNull { it.id == projectId } else null
    val databaseParent = if (servicesPage == ServicesPage.DATABASES) databaseRoute.parent else null
    val goUp: (() -> Unit)? = when {
        projectImport != null -> { { projectImportKey = null; guideVisible = false } }
        page == AppPage.PROJECTS && projectFiles -> {
            {
                guideVisible = false
                val nestedBack = projectFolderBack
                if (nestedBack != null) nestedBack() else projectFiles = false
            }
        }
        page == AppPage.PROJECTS && projectId != null -> { { projectId = null; guideVisible = false } }
        databaseParent != null -> { { databaseRoute = databaseParent; guideVisible = false } }
        settingsPage != null -> { { settingsKey = null; guideVisible = false } }
        servicesPage != null -> { { servicesKey = servicesPage.parent?.name; guideVisible = false } }
        else -> null
    }
    val backLabel = when {
        page == AppPage.PROJECTS && projectFiles && projectFolderBack != null -> R.string.project_back_inside_folder
        page == AppPage.PROJECTS && projectFiles -> R.string.project_back_to_detail
        page == AppPage.PROJECTS -> R.string.project_back_to_list
        databaseParent != null && databaseRoute.page == DatabasePage.TABLE -> R.string.ui_back_to_tables
        databaseParent != null -> R.string.db_back_to_list
        servicesPage == ServicesPage.PHP_EXTENSIONS -> R.string.ui_back_to_runtimes
        servicesPage == null -> R.string.settings_back
        else -> R.string.services_back
    }
    val toolbarTitle = if (projectImport != null) stringResource(projectImport.title)
    else if (page == AppPage.PROJECTS && projectFiles) stringResource(R.string.project_files_title)
    else if (activeProject != null) activeProject.name
    else if (servicesPage == ServicesPage.DATABASES) {
        when (databaseRoute.page) {
            DatabasePage.LIST -> stringResource(ServicesPage.DATABASES.title)
            DatabasePage.DETAIL -> databaseRoute.database
            DatabasePage.TABLE -> databaseRoute.table
            DatabasePage.CREATE -> stringResource(R.string.ui_create_database)
            DatabasePage.RECOVERY -> stringResource(R.string.ui_recovery)
        }
    } else stringResource(settingsPage?.title ?: servicesPage?.title ?: page.label)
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
        if (next == AppPage.SETTINGS) settingsKey = null
        if (next == AppPage.PROJECTS) {
            projectFiles = false
            projectFolderBack = null
            projectId = null
            projectImportKey = null
        }
        if (next == AppPage.SERVICES) {
            servicesKey = null
            databaseRoute = DatabaseRoute()
        }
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
                    onFiles = { choosePage(AppPage.FILES) },
                    onTunnel = { choosePage(AppPage.TUNNEL) },
                )
                AppPage.SERVICES -> ServicesScreen(
                    state, controller, servicesPage, databaseRoute,
                    onDatabaseRoute = { databaseRoute = it; guideVisible = false },
                ) {
                    databaseRoute = DatabaseRoute()
                    servicesKey = it.name
                    guideVisible = false
                }
                AppPage.PROJECTS -> when {
                    projectImport != null -> pageState.SaveableStateProvider("project-import:${projectImport.name}") {
                        ProjectImportScreen(controller, projectImport) { id ->
                            projectImportKey = null
                            projectId = id
                            guideVisible = false
                        }
                    }
                    projectFiles && activeProject != null -> pageState.SaveableStateProvider("project-files:${activeProject.id}") {
                        FilesScreen(
                            state, controller, allowBack = !drawer.isOpen, project = activeProject,
                            onNavigateUpChanged = setProjectFolderBack,
                        )
                    }
                    else -> pageState.SaveableStateProvider("project-detail:${projectId.orEmpty()}") {
                        ProjectsScreen(
                            state, controller, projectId,
                            onOpen = { projectId = it; guideVisible = false },
                            onOpenFolder = { projectFiles = true; guideVisible = false },
                            onImport = { projectImportKey = it.name; guideVisible = false },
                        )
                    }
                }
                AppPage.TERMINAL -> TerminalScreen(controller)
                AppPage.TUNNEL -> TunnelScreen(state, controller)
                AppPage.FILES -> FilesScreen(state, controller, allowBack = !drawer.isOpen)
                AppPage.SETTINGS -> SettingsScreen(
                    state, controller, settingsPage, { settingsKey = it.name },
                    language, onLanguageChange, appTheme, onThemeChange,
                )
            }
        }
    }

    BackHandler(enabled = goUp != null && !drawer.isOpen) { goUp?.invoke() }
    BoxWithConstraints(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))) {
        val fontScale = LocalDensity.current.fontScale.coerceAtLeast(1f)
        val wide = maxWidth >= 760.dp * fontScale.coerceAtMost(1.6f)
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
                    title = toolbarTitle,
                    onBack = goUp,
                    backLabel = backLabel,
                    onMenu = null,
                    flatTools = page == AppPage.FILES || (page == AppPage.PROJECTS && projectFiles),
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
                    title = toolbarTitle,
                    onBack = goUp,
                    backLabel = backLabel,
                    onMenu = { scope.launch { drawer.open() } },
                    showBottomNav = !imeVisible && maxHeight >= 420.dp,
                    onSelectPage = choosePage,
                    flatTools = page == AppPage.FILES || (page == AppPage.PROJECTS && projectFiles),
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
        Text(stringResource(R.string.ui_navigation), modifier = Modifier.padding(start = 12.dp, bottom = 8.dp),
            style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        AppPage.entries.forEach { page ->
            val selected = page == active
            Row(
                modifier = Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (selected) Accent.copy(alpha = 0.16f) else SurfaceRaised)
                    .border(1.dp, if (selected) Accent else Line, RoundedCornerShape(14.dp))
                    .selectable(selected = selected, role = Role.Tab, onClick = { onSelect(page) })
                    .heightIn(min = 56.dp)
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(page.icon, contentDescription = null, tint = if (selected) Accent else TextSecondary)
                Column(Modifier.weight(1f)) {
                    Text(stringResource(page.label), style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                    Text(stringResource(page.subtitle), style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                }
            }
        }
    }
}

@Composable
private fun PageScaffold(
    modifier: Modifier,
    page: AppPage,
    title: String,
    onBack: (() -> Unit)?,
    backLabel: Int,
    onMenu: (() -> Unit)?,
    onGuide: () -> Unit,
    flatTools: Boolean = false,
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
            Column(Modifier.fillMaxWidth().background(Ink).statusBarsPadding()) {
                Row(
                    modifier = Modifier.fillMaxWidth().heightIn(min = PageSpacing.ToolbarHeight).padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (onBack != null) {
                        ScaffoldTool(onClick = onBack, flat = flatTools) {
                            Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = stringResource(backLabel), tint = TextPrimary)
                        }
                    } else if (onMenu != null) {
                        ScaffoldTool(onClick = onMenu, flat = flatTools) {
                            Icon(Icons.Outlined.Menu, contentDescription = stringResource(R.string.ui_open_sidebar), tint = TextPrimary)
                        }
                    }
                    Text(
                        text = title,
                        modifier = Modifier.weight(1f).padding(horizontal = 8.dp).semantics { heading() },
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary,
                    )
                    ScaffoldTool(onClick = onGuide, flat = flatTools) {
                        Icon(Icons.Outlined.Info, contentDescription = stringResource(R.string.page_guide_title, stringResource(page.label)), tint = Accent)
                    }
                }
                HorizontalDivider(color = Line.copy(alpha = 0.42f))
            }
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
            val contentWidth = if (page == AppPage.TERMINAL) Modifier else Modifier.widthIn(max = 1080.dp)
            Box(contentWidth.fillMaxSize()) {
                CompositionLocalProvider(LocalToolbarTitle provides title) { content() }
            }
        }
    }
}

@Composable
private fun ScaffoldTool(onClick: () -> Unit, flat: Boolean, icon: @Composable () -> Unit) {
    if (flat) IconButton(onClick = onClick, content = icon)
    else BorderedIconButton(onClick = onClick, quiet = true, content = icon)
}

@Composable
private fun PageBottomNav(active: AppPage, onSelect: (AppPage) -> Unit) {
    Column {
        HorizontalDivider(color = Line.copy(alpha = 0.42f))
        NavigationBar(
            modifier = Modifier.heightIn(min = 80.dp * LocalDensity.current.fontScale.coerceIn(1f, 1.6f)),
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
                        Text(stringResource(page.label), maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                    },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = Accent,
                        selectedTextColor = Accent,
                        indicatorColor = Accent.copy(alpha = 0.12f),
                        unselectedIconColor = TextSecondary,
                        unselectedTextColor = TextSecondary,
                    ),
                )
            }
        }
    }
}
