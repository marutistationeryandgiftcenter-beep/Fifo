package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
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
import com.example.data.InventoryRepository
import com.example.data.attemptAutoSignIn
import com.example.data.signOutUser
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.stringsFor
import com.example.ui.screens.AccessControlScreen
import com.example.ui.screens.AlertsAndReportsScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.InventoryScreen
import com.example.ui.theme.StockFlowTheme
import com.example.viewmodel.InventoryViewModel
import com.example.viewmodel.UiState
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private enum class AppTab(val route: String) {
    DASHBOARD("dashboard"),
    INVENTORY("inventory"),
    REPORTS("reports"),
    ACCESS("access")
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            StockFlowTheme {
                AppContent()
            }
        }
    }
}

@Composable
fun AppContent() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var authLanguage by rememberSaveable { mutableStateOf(AppLanguage.HI) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    LaunchedEffect(Unit) {
        if (currentUser == null) {
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = { currentUser = Firebase.auth.currentUser },
                onUnauthenticated = {},
                scope = scope
            )
        }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(
            language = authLanguage,
            onToggleLanguage = {
                authLanguage = if (authLanguage == AppLanguage.HI) AppLanguage.EN else AppLanguage.HI
            },
            onAuthSuccess = { currentUser = Firebase.auth.currentUser }
        )
    } else {
        val uid = user.uid
        val displayName = user.displayName ?: "Owner"
        val email = user.email ?: ""
        key(uid) {
            val viewModel: InventoryViewModel = viewModel(
                key = uid,
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY]) {
                            "APPLICATION_KEY missing from CreationExtras"
                        }
                        val dbId = app.getString(R.string.firestore_database_id)
                        val db = FirebaseFirestore.getInstance(dbId)
                        InventoryViewModel(
                            repository = InventoryRepository(db),
                            currentUserId = uid,
                            currentUserName = displayName,
                            currentUserEmail = email
                        )
                    }
                }
            )
            MainWorkspaceScaffold(
                viewModel = viewModel,
                onSignOut = {
                    signOutUser(credentialManager, scope) {
                        currentUser = null
                    }
                }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainWorkspaceScaffold(
    viewModel: InventoryViewModel,
    onSignOut: () -> Unit
) {
    val language by viewModel.language.collectAsStateWithLifecycle()
    val strings = stringsFor(language)
    var currentTab by rememberSaveable { mutableStateOf(AppTab.DASHBOARD) }
    val snackbarHostState = remember { SnackbarHostState() }

    val workspacesState by viewModel.workspacesState.collectAsStateWithLifecycle()
    val pendingInvitesState by viewModel.pendingInvitesState.collectAsStateWithLifecycle()
    val activeWorkspace by viewModel.activeWorkspace.collectAsStateWithLifecycle()
    val currentRole by viewModel.currentRole.collectAsStateWithLifecycle()
    val productsState by viewModel.productsState.collectAsStateWithLifecycle()
    val batchesState by viewModel.batchesState.collectAsStateWithLifecycle()
    val transactionsState by viewModel.transactionsState.collectAsStateWithLifecycle()
    val alertsState by viewModel.alertsState.collectAsStateWithLifecycle()
    val membersState by viewModel.membersState.collectAsStateWithLifecycle()
    val metrics by viewModel.dashboardMetrics.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.events.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    if (currentTab != AppTab.DASHBOARD) {
        BackHandler { currentTab = AppTab.DASHBOARD }
    }

    val workspaces = (workspacesState as? UiState.Success)?.data ?: emptyList()
    val pendingInvites = (pendingInvitesState as? UiState.Success)?.data ?: emptyList()
    val products = (productsState as? UiState.Success)?.data ?: emptyList()
    val batches = (batchesState as? UiState.Success)?.data ?: emptyList()
    val transactions = (transactionsState as? UiState.Success)?.data ?: emptyList()
    val alerts = (alertsState as? UiState.Success)?.data ?: emptyList()
    val members = (membersState as? UiState.Success)?.data ?: emptyList()

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            text = when (currentTab) {
                                AppTab.DASHBOARD -> strings.appTitle
                                AppTab.INVENTORY -> strings.navInventory
                                AppTab.REPORTS -> strings.navReports
                                AppTab.ACCESS -> strings.navAccess
                            },
                            fontWeight = FontWeight.Bold
                        )
                    },
                    actions = {
                        IconButton(
                            onClick = viewModel::toggleLanguage,
                            modifier = Modifier.testTag("topbar_language_button")
                        ) {
                            Icon(Icons.Default.Translate, contentDescription = strings.languageLabel)
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    )
                )
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar {
                        AppTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    TabIcon(
                                        tab = tab,
                                        selected = selected,
                                        alertCount = metrics.activeAlertCount,
                                        inviteCount = pendingInvites.size
                                    )
                                },
                                label = { Text(tabLabel(tab, strings), maxLines = 1) },
                                modifier = Modifier.testTag("nav_${tab.route}")
                            )
                        }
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
                        Spacer(Modifier.size(8.dp))
                        AppTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    TabIcon(
                                        tab = tab,
                                        selected = selected,
                                        alertCount = metrics.activeAlertCount,
                                        inviteCount = pendingInvites.size
                                    )
                                },
                                label = { Text(tabLabel(tab, strings), maxLines = 1) },
                                modifier = Modifier.testTag("rail_${tab.route}")
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    when (currentTab) {
                        AppTab.DASHBOARD -> DashboardScreen(
                            workspace = activeWorkspace,
                            role = currentRole,
                            language = language,
                            metrics = metrics,
                            transactions = transactions,
                            alerts = alerts,
                            onOpenAlerts = { currentTab = AppTab.REPORTS },
                            onOpenInventory = { currentTab = AppTab.INVENTORY }
                        )

                        AppTab.INVENTORY -> InventoryScreen(
                            products = products,
                            batches = batches,
                            role = currentRole,
                            language = language,
                            isBusy = isBusy,
                            onCreateProduct = viewModel::createProduct,
                            onUpdateProduct = viewModel::updateProduct,
                            onDeleteProduct = viewModel::deleteProduct,
                            onStockIn = viewModel::recordStockIn,
                            onFifoStockOut = viewModel::recordFifoStockOut
                        )

                        AppTab.REPORTS -> AlertsAndReportsScreen(
                            workspace = activeWorkspace,
                            products = products,
                            batches = batches,
                            transactions = transactions,
                            alerts = alerts,
                            metrics = metrics,
                            role = currentRole,
                            language = language,
                            isBusy = isBusy,
                            onResolveAlert = viewModel::resolveAlert,
                            onStockIn = viewModel::recordStockIn
                        )

                        AppTab.ACCESS -> AccessControlScreen(
                            currentUserId = viewModel.currentUserId,
                            currentUserEmail = viewModel.currentUserEmail,
                            workspaces = workspaces,
                            activeWorkspace = activeWorkspace,
                            currentRole = currentRole,
                            members = members,
                            pendingInvites = pendingInvites,
                            language = language,
                            isBusy = isBusy,
                            onSelectWorkspace = viewModel::selectWorkspace,
                            onAcceptInvite = viewModel::acceptInvite,
                            onInviteMember = viewModel::inviteMember,
                            onUpdateMemberRole = viewModel::updateMemberRole,
                            onRemoveMember = viewModel::removeMember,
                            onSyncTeamData = viewModel::syncMemberDataAccess,
                            onToggleLanguage = viewModel::toggleLanguage,
                            onSignOut = onSignOut
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TabIcon(
    tab: AppTab,
    selected: Boolean,
    alertCount: Int,
    inviteCount: Int
) {
    val icon = when (tab) {
        AppTab.DASHBOARD -> if (selected) Icons.Filled.Dashboard else Icons.Outlined.Dashboard
        AppTab.INVENTORY -> if (selected) Icons.Filled.Inventory2 else Icons.Outlined.Inventory2
        AppTab.REPORTS -> if (selected) Icons.Filled.Assessment else Icons.Outlined.Assessment
        AppTab.ACCESS -> if (selected) Icons.Filled.AdminPanelSettings else Icons.Outlined.AdminPanelSettings
    }
    val badgeNum = when (tab) {
        AppTab.REPORTS -> alertCount
        AppTab.ACCESS -> inviteCount
        else -> 0
    }
    if (badgeNum > 0) {
        BadgedBox(badge = { Badge { Text("$badgeNum") } }) {
            Icon(icon, contentDescription = null)
        }
    } else {
        Icon(icon, contentDescription = null)
    }
}

private fun tabLabel(tab: AppTab, strings: com.example.ui.i18n.AppStrings): String =
    when (tab) {
        AppTab.DASHBOARD -> strings.navDashboard
        AppTab.INVENTORY -> strings.navInventory
        AppTab.REPORTS -> strings.navReports
        AppTab.ACCESS -> strings.navAccess
    }
