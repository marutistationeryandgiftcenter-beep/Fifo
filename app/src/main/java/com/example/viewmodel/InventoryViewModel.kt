package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.InventoryRepository
import com.example.model.Product
import com.example.model.StockAlert
import com.example.model.StockBatch
import com.example.model.StockTransaction
import com.example.model.UserRole
import com.example.model.Workspace
import com.example.model.WorkspaceInvite
import com.example.model.WorkspaceMember
import com.example.ui.i18n.AppLanguage
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class CategoryValuation(
    val category: String,
    val totalValue: Double,
    val totalQty: Long,
    val productCount: Int
)

data class DashboardMetrics(
    val totalFifoValue: Double = 0.0,
    val totalUnits: Long = 0L,
    val totalSkus: Int = 0,
    val totalStockInCost: Double = 0.0,
    val totalFifoCogs: Double = 0.0,
    val activeAlertCount: Int = 0,
    val criticalAlertCount: Int = 0,
    val categoryBreakdown: List<CategoryValuation> = emptyList()
)

class InventoryViewModel(
    private val repository: InventoryRepository,
    val currentUserId: String,
    val currentUserName: String,
    val currentUserEmail: String
) : ViewModel() {

    private val _language = MutableStateFlow(AppLanguage.HI)
    val language: StateFlow<AppLanguage> = _language.asStateFlow()

    private val _selectedWorkspaceId = MutableStateFlow(currentUserId)
    val selectedWorkspaceId: StateFlow<String> = _selectedWorkspaceId.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _events = MutableSharedFlow<String>()
    val events = _events.asSharedFlow()

    init {
        viewModelScope.launch {
            repository.ensurePersonalWorkspace(currentUserName, currentUserEmail)
                .onFailure { err ->
                    _events.emit(err.localizedMessage ?: "Failed to initialize workspace")
                }
        }
    }

    private fun <T> Flow<T>.toUiStateFlow(tagName: String): StateFlow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(tagName, "Stream error", rootError)
                emit(UiState.Error(rootError.localizedMessage ?: "Firestore stream error"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    val workspacesState: StateFlow<UiState<List<Workspace>>> =
        repository.observeWorkspaces().toUiStateFlow("WorkspacesVM")

    val pendingInvitesState: StateFlow<UiState<List<WorkspaceInvite>>> =
        repository.observePendingInvites(currentUserEmail).toUiStateFlow("InvitesVM")

    val activeWorkspace: StateFlow<Workspace?> =
        combine(workspacesState, _selectedWorkspaceId) { wsState, selId ->
            val list = (wsState as? UiState.Success)?.data ?: emptyList()
            list.firstOrNull { it.id == selId } ?: list.firstOrNull()
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val currentRole: StateFlow<UserRole> =
        activeWorkspace.map { ws ->
            ws?.roleFor(currentUserId) ?: if (ws == null) UserRole.ADMIN else UserRole.VIEWER
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UserRole.ADMIN)

    @OptIn(ExperimentalCoroutinesApi::class)
    val productsState: StateFlow<UiState<List<Product>>> =
        activeWorkspace.flatMapLatest { ws ->
            if (ws == null) flowOf(emptyList()) else repository.observeProducts(ws.id)
        }.toUiStateFlow("ProductsVM")

    @OptIn(ExperimentalCoroutinesApi::class)
    val batchesState: StateFlow<UiState<List<StockBatch>>> =
        activeWorkspace.flatMapLatest { ws ->
            if (ws == null) flowOf(emptyList()) else repository.observeBatches(ws.id)
        }.toUiStateFlow("BatchesVM")

    @OptIn(ExperimentalCoroutinesApi::class)
    val transactionsState: StateFlow<UiState<List<StockTransaction>>> =
        activeWorkspace.flatMapLatest { ws ->
            if (ws == null) flowOf(emptyList()) else repository.observeTransactions(ws.id)
        }.toUiStateFlow("TransactionsVM")

    @OptIn(ExperimentalCoroutinesApi::class)
    val alertsState: StateFlow<UiState<List<StockAlert>>> =
        activeWorkspace.flatMapLatest { ws ->
            if (ws == null) flowOf(emptyList()) else repository.observeAlerts(ws.id)
        }.toUiStateFlow("AlertsVM")

    @OptIn(ExperimentalCoroutinesApi::class)
    val membersState: StateFlow<UiState<List<WorkspaceMember>>> =
        activeWorkspace.flatMapLatest { ws ->
            if (ws == null) flowOf(emptyList()) else repository.observeMembers(ws.id)
        }.toUiStateFlow("MembersVM")

    val dashboardMetrics: StateFlow<DashboardMetrics> = combine(
        productsState,
        transactionsState,
        alertsState
    ) { prodState, txState, alertState ->
        val products = (prodState as? UiState.Success)?.data ?: emptyList()
        val transactions = (txState as? UiState.Success)?.data ?: emptyList()
        val alerts = (alertState as? UiState.Success)?.data ?: emptyList()

        val activeAlerts = alerts.filter { it.status == "ACTIVE" }
        val categories = products.groupBy { it.category.ifBlank { "General" } }
            .map { (cat, list) ->
                CategoryValuation(
                    category = cat,
                    totalValue = list.sumOf { it.totalValue },
                    totalQty = list.sumOf { it.totalQuantity },
                    productCount = list.size
                )
            }
            .sortedByDescending { it.totalValue }

        DashboardMetrics(
            totalFifoValue = products.sumOf { it.totalValue },
            totalUnits = products.sumOf { it.totalQuantity },
            totalSkus = products.size,
            totalStockInCost = transactions.filter { it.type == "STOCK_IN" }.sumOf { it.totalCost },
            totalFifoCogs = transactions.filter { it.type == "STOCK_OUT" }.sumOf { it.totalCost },
            activeAlertCount = activeAlerts.size,
            criticalAlertCount = activeAlerts.count { it.severity == "CRITICAL" },
            categoryBreakdown = categories
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), DashboardMetrics())

    fun toggleLanguage() {
        _language.value = if (_language.value == AppLanguage.HI) AppLanguage.EN else AppLanguage.HI
    }

    fun selectWorkspace(workspaceId: String) {
        _selectedWorkspaceId.value = workspaceId
    }

    fun createProduct(
        sku: String,
        name: String,
        category: String,
        unit: String,
        reorderLevel: Long,
        onDone: () -> Unit = {}
    ) {
        val ws = activeWorkspace.value ?: return
        runAction {
            repository.createProduct(ws.id, ws.memberUids, sku, name, category, unit, reorderLevel)
                .onSuccess {
                    _events.emit(if (_language.value == AppLanguage.HI) "प्रोडक्ट जोड़ा गया" else "Product created")
                    onDone()
                }
                .onFailure { _events.emit(it.localizedMessage ?: "Failed to create product") }
        }
    }

    fun updateProduct(
        productId: String,
        sku: String,
        name: String,
        category: String,
        unit: String,
        reorderLevel: Long,
        onDone: () -> Unit = {}
    ) {
        val ws = activeWorkspace.value ?: return
        runAction {
            repository.updateProduct(ws.id, productId, sku, name, category, unit, reorderLevel)
                .onSuccess {
                    _events.emit(if (_language.value == AppLanguage.HI) "प्रोडक्ट अपडेट हुआ" else "Product updated")
                    onDone()
                }
                .onFailure { _events.emit(it.localizedMessage ?: "Failed to update product") }
        }
    }

    fun deleteProduct(productId: String, onDone: () -> Unit = {}) {
        val ws = activeWorkspace.value ?: return
        runAction {
            repository.deleteProduct(ws.id, productId)
                .onSuccess {
                    _events.emit(if (_language.value == AppLanguage.HI) "प्रोडक्ट हटाया गया" else "Product deleted")
                    onDone()
                }
                .onFailure { _events.emit(it.localizedMessage ?: "Failed to delete product") }
        }
    }

    fun recordStockIn(
        productId: String,
        quantity: Long,
        purchaseRate: Double,
        supplierName: String,
        batchCode: String,
        referenceNote: String,
        onDone: () -> Unit = {}
    ) {
        val ws = activeWorkspace.value ?: return
        runAction {
            repository.recordStockIn(
                workspaceId = ws.id,
                productId = productId,
                quantity = quantity,
                purchaseRate = purchaseRate,
                supplierName = supplierName,
                batchCode = batchCode,
                referenceNote = referenceNote,
                performedByName = currentUserName
            ).onSuccess {
                _events.emit(
                    if (_language.value == AppLanguage.HI) "परचेस बैच सफलतापूर्वक जोड़ा गया"
                    else "Purchase batch recorded"
                )
                onDone()
            }.onFailure {
                _events.emit(it.localizedMessage ?: "Stock In failed")
            }
        }
    }

    fun recordFifoStockOut(
        productId: String,
        quantity: Long,
        sellingUnitRate: Double,
        referenceNote: String,
        onDone: () -> Unit = {}
    ) {
        val ws = activeWorkspace.value ?: return
        runAction {
            repository.recordFifoStockOut(
                workspaceId = ws.id,
                productId = productId,
                quantity = quantity,
                sellingUnitRate = sellingUnitRate,
                referenceNote = referenceNote,
                performedByName = currentUserName
            ).onSuccess {
                _events.emit(
                    if (_language.value == AppLanguage.HI) "FIFO स्टॉक निकासी दर्ज हुई"
                    else "FIFO stock issue recorded"
                )
                onDone()
            }.onFailure {
                _events.emit(it.localizedMessage ?: "FIFO Stock Out failed")
            }
        }
    }

    fun resolveAlert(alertId: String) {
        val ws = activeWorkspace.value ?: return
        runAction {
            repository.resolveAlert(ws.id, alertId)
                .onFailure { _events.emit(it.localizedMessage ?: "Failed to resolve alert") }
        }
    }

    fun inviteMember(email: String, role: UserRole, onDone: () -> Unit = {}) {
        val ws = activeWorkspace.value ?: return
        runAction {
            repository.inviteMemberByEmail(ws, email, role)
                .onSuccess {
                    _events.emit(
                        if (_language.value == AppLanguage.HI) "आमंत्रण भेजा गया"
                        else "Invitation sent"
                    )
                    onDone()
                }
                .onFailure { _events.emit(it.localizedMessage ?: "Invite failed") }
        }
    }

    fun acceptInvite(invite: WorkspaceInvite) {
        runAction {
            repository.acceptWorkspaceInvite(invite, currentUserName, currentUserEmail)
                .onSuccess {
                    _selectedWorkspaceId.value = invite.workspaceId
                    _events.emit(
                        if (_language.value == AppLanguage.HI) "वर्कस्पेस जॉइन हो गया"
                        else "Joined workspace"
                    )
                }
                .onFailure { _events.emit(it.localizedMessage ?: "Failed to accept invite") }
        }
    }

    fun syncMemberDataAccess() {
        val ws = activeWorkspace.value ?: return
        runAction {
            repository.syncWorkspaceMemberAccess(ws)
                .onSuccess {
                    _events.emit(
                        if (_language.value == AppLanguage.HI) "टीम डेटा सिंक पूरा हुआ"
                        else "Team data access synced"
                    )
                }
                .onFailure { _events.emit(it.localizedMessage ?: "Sync failed") }
        }
    }

    fun updateMemberRole(memberUid: String, newRole: UserRole) {
        val ws = activeWorkspace.value ?: return
        runAction {
            repository.updateMemberRole(ws, memberUid, newRole)
                .onSuccess {
                    _events.emit(
                        if (_language.value == AppLanguage.HI) "सदस्य की भूमिका अपडेट हुई"
                        else "Member role updated"
                    )
                }
                .onFailure { _events.emit(it.localizedMessage ?: "Role update failed") }
        }
    }

    fun removeMember(memberUid: String) {
        val ws = activeWorkspace.value ?: return
        runAction {
            repository.removeMember(ws, memberUid)
                .onSuccess {
                    _events.emit(
                        if (_language.value == AppLanguage.HI) "सदस्य हटाया गया"
                        else "Member removed"
                    )
                }
                .onFailure { _events.emit(it.localizedMessage ?: "Remove member failed") }
        }
    }

    private fun runAction(block: suspend () -> Unit) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                block()
            } finally {
                _isBusy.value = false
            }
        }
    }
}
