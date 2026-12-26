package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.firebase.MilkRepository
import com.example.data.firebase.signOutUser
import com.example.data.model.AppLanguage
import com.example.data.model.ThemePreference
import com.example.data.model.UiState
import com.example.data.model.WorkspaceRole
import com.example.domain.AppStringsProvider
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.EntryScreen
import com.example.ui.screens.FarmersScreen
import com.example.ui.screens.RecordsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.MilkPulseTheme
import com.example.ui.viewmodel.MilkPulseUiData
import com.example.ui.viewmodel.MilkPulseViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

const val ROUTE_DASHBOARD = "dashboard"
const val ROUTE_ENTRY = "entry"
const val ROUTE_RECORDS = "records"
const val ROUTE_FARMERS = "farmers"
const val ROUTE_SETTINGS = "settings"

private data class NavDestinationItem(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val badgeCount: Int = 0
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MilkPulseRoot()
        }
    }
}

@Composable
fun MilkPulseRoot() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        MilkPulseTheme {
            AuthScreen(
                onAuthSuccess = { currentUser = Firebase.auth.currentUser }
            )
        }
    } else {
        // Key composition and ViewModel by uid so signing out or switching accounts disposes cleanly
        key(user.uid) {
            AuthenticatedMilkPulseShell(user = user)
        }
    }
}

@Composable
private fun AuthenticatedMilkPulseShell(user: FirebaseUser) {
    val uid = user.uid
    val displayName = user.displayName ?: "Dairy User"
    val email = user.email

    val viewModel: MilkPulseViewModel = viewModel(
        key = uid,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                MilkPulseViewModel(
                    repository = MilkRepository(db),
                    currentUserId = uid,
                    initialDisplayName = displayName,
                    initialEmail = email
                )
            }
        }
    )

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val systemDark = isSystemInDarkTheme()
    val darkTheme = when (val st = uiState) {
        is UiState.Success -> when (st.data.profile.themeEnum) {
            ThemePreference.SYSTEM -> systemDark
            ThemePreference.LIGHT -> false
            ThemePreference.DARK -> true
        }
        else -> systemDark
    }

    MilkPulseTheme(darkTheme = darkTheme) {
        when (val st = uiState) {
            is UiState.Loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator()
                        Spacer(Modifier.height(12.dp))
                        Text("Syncing MilkPulse workspace...", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
            is UiState.Error -> {
                val context = LocalContext.current
                val scope = rememberCoroutineScope()
                val credentialManager = remember(context) { CredentialManager.create(context) }
                Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Unable to load workspace",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = st.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(onClick = { signOutUser(credentialManager, scope) }) {
                            Text("Sign Out & Retry")
                        }
                    }
                }
            }
            is UiState.Success -> {
                MilkPulseMainScaffold(
                    data = st.data,
                    viewModel = viewModel,
                    isDark = darkTheme
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MilkPulseMainScaffold(
    data: MilkPulseUiData,
    viewModel: MilkPulseViewModel,
    isDark: Boolean
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val strings = remember(data.profile.languageEnum) {
        AppStringsProvider.get(data.profile.languageEnum)
    }

    LaunchedEffect(viewModel) {
        viewModel.messages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    val role = data.effectiveRole
    val isFarmer = role == WorkspaceRole.FARMER
    val isHindi = data.profile.languageEnum == AppLanguage.HI

    val navItems = remember(isFarmer, strings, data.unacknowledgedAlertsCount) {
        buildList {
            add(NavDestinationItem(ROUTE_DASHBOARD, strings.navDashboard, Icons.Filled.Dashboard, Icons.Outlined.Dashboard))
            if (!isFarmer) {
                add(NavDestinationItem(ROUTE_ENTRY, strings.navEntry, Icons.Filled.AddCircle, Icons.Outlined.AddCircleOutline))
            }
            add(NavDestinationItem(ROUTE_RECORDS, strings.navRecords, Icons.AutoMirrored.Filled.ReceiptLong, Icons.AutoMirrored.Outlined.ReceiptLong))
            if (!isFarmer) {
                add(NavDestinationItem(ROUTE_FARMERS, strings.navFarmers, Icons.Filled.Groups, Icons.Outlined.Groups))
            }
            add(
                NavDestinationItem(
                    ROUTE_SETTINGS,
                    strings.navSettings,
                    Icons.Filled.Settings,
                    Icons.Outlined.Settings,
                    badgeCount = if (isFarmer) 0 else data.unacknowledgedAlertsCount
                )
            )
        }
    }

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: ROUTE_DASHBOARD

    // Enforce strict route guard if role restricts the active route
    LaunchedEffect(currentRoute, isFarmer) {
        if (isFarmer && (currentRoute == ROUTE_ENTRY || currentRoute == ROUTE_FARMERS)) {
            navController.navigate(ROUTE_DASHBOARD) {
                popUpTo(navController.graph.findStartDestination().id) { inclusive = false }
                launchSingleTop = true
            }
        }
    }

    fun navigateTo(route: String) {
        if (isFarmer && (route == ROUTE_ENTRY || route == ROUTE_FARMERS)) return
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                TopAppBar(
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "MilkPulse",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text(
                                    text = if (isHindi) role.labelHi else role.labelEn,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    )
                )
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(windowInsets = WindowInsets.navigationBars) {
                        navItems.forEach { item ->
                            val selected = currentRoute == item.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTo(item.route) },
                                icon = {
                                    BadgedBox(
                                        badge = {
                                            if (item.badgeCount > 0) {
                                                Badge { Text(item.badgeCount.toString()) }
                                            }
                                        }
                                    ) {
                                        Icon(
                                            imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                            contentDescription = item.label
                                        )
                                    }
                                },
                                label = { Text(item.label, maxLines = 1) },
                                modifier = Modifier.testTag("nav_${item.route}")
                            )
                        }
                    }
                }
            },
            floatingActionButton = {
                if (!isFarmer && currentRoute == ROUTE_DASHBOARD) {
                    FloatingActionButton(
                        onClick = { navigateTo(ROUTE_ENTRY) },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.testTag("fab_log_milk")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AddCircle,
                            contentDescription = strings.logMilkDelivery,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(modifier = Modifier.fillMaxHeight()) {
                        navItems.forEach { item ->
                            val selected = currentRoute == item.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTo(item.route) },
                                icon = {
                                    BadgedBox(
                                        badge = {
                                            if (item.badgeCount > 0) {
                                                Badge { Text(item.badgeCount.toString()) }
                                            }
                                        }
                                    ) {
                                        Icon(
                                            imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                            contentDescription = item.label
                                        )
                                    }
                                },
                                label = { Text(item.label) }
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    NavHost(
                        navController = navController,
                        startDestination = ROUTE_DASHBOARD,
                        modifier = Modifier
                            .widthIn(max = 840.dp)
                            .fillMaxSize()
                    ) {
                        composable(ROUTE_DASHBOARD) {
                            DashboardScreen(
                                data = data,
                                strings = strings,
                                isDark = isDark,
                                onRangeSelected = viewModel::setDashboardRange,
                                onQuickCollectClick = { navigateTo(ROUTE_ENTRY) },
                                onViewAllRecordsClick = { navigateTo(ROUTE_RECORDS) },
                                onOpenSettingsClick = { navigateTo(ROUTE_SETTINGS) }
                            )
                        }
                        composable(ROUTE_ENTRY) {
                            EntryScreen(
                                data = data,
                                strings = strings,
                                iotBridge = viewModel.iotSensorBridge,
                                isDark = isDark,
                                onSaveCollection = { record, onDone ->
                                    viewModel.addMilkCollection(record, role, onDone)
                                },
                                onImportCsvUri = { uri ->
                                    viewModel.importCsvFile(
                                        context = context,
                                        uri = uri,
                                        farmers = data.farmers,
                                        standards = data.standards,
                                        defaultCenter = data.centerName,
                                        actorRole = role
                                    )
                                }
                            )
                        }
                        composable(ROUTE_RECORDS) {
                            RecordsScreen(
                                data = data,
                                strings = strings,
                                isDark = isDark,
                                onUpdateFilters = viewModel::updateFilters,
                                onClearFilters = viewModel::clearFilters,
                                onDeleteRecord = { rec ->
                                    viewModel.deleteMilkCollection(rec, role)
                                },
                                onExportCsvUri = { uri ->
                                    viewModel.exportCsvReport(
                                        context = context,
                                        uri = uri,
                                        collections = data.filteredRecords,
                                        standards = data.standards,
                                        actorRole = role
                                    )
                                },
                                onExportPdfUri = { uri ->
                                    viewModel.exportPdfReport(
                                        context = context,
                                        uri = uri,
                                        collections = data.filteredRecords,
                                        summary = data.dashboardSummary,
                                        standards = data.standards,
                                        centerName = data.centerName,
                                        actorRole = role
                                    )
                                }
                            )
                        }
                        composable(ROUTE_FARMERS) {
                            FarmersScreen(
                                data = data,
                                strings = strings,
                                onSaveFarmer = { farmer ->
                                    viewModel.saveFarmer(farmer, role)
                                },
                                onDeleteFarmer = { farmer ->
                                    viewModel.deleteFarmer(farmer, role)
                                }
                            )
                        }
                        composable(ROUTE_SETTINGS) {
                            SettingsScreen(
                                data = data,
                                strings = strings,
                                onLanguageSelected = viewModel::updateLanguage,
                                onThemeSelected = viewModel::updateTheme,
                                onSaveStandards = { standards ->
                                    viewModel.saveQualityStandards(standards, role)
                                },
                                onAssignAccountRole = { targetEmail, name, targetRole, center, linkedFarmerId ->
                                    viewModel.assignAccountRole(
                                        targetEmail = targetEmail,
                                        displayName = name,
                                        role = targetRole,
                                        centerName = center,
                                        linkedFarmerId = linkedFarmerId,
                                        actorRole = role
                                    )
                                },
                                onRemoveAccountRole = { targetEmail ->
                                    viewModel.removeAccountRole(targetEmail, role)
                                },
                                onAcknowledgeLog = { logId ->
                                    viewModel.acknowledgeLog(logId, role)
                                },
                                onLoadSampleData = { viewModel.loadSampleDairyData(data.standards, role) },
                                onSignOut = { signOutUser(credentialManager, scope) }
                            )
                        }
                    }
                }
            }
        }
    }
}
