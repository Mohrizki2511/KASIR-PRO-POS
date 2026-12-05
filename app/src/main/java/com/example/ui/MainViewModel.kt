package com.example.ui

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.config.FirebaseProjectConfig
import com.example.data.local.LocalStore
import com.example.data.model.BluetoothPrinterDevice
import com.example.data.model.Branch
import com.example.data.model.BranchDayMonitorItem
import com.example.data.model.BranchReturn
import com.example.data.model.BranchReturnInputItem
import com.example.data.model.BranchSkuActivationItem
import com.example.data.model.CartItem
import com.example.data.model.Customer
import com.example.data.model.DashboardSummary
import com.example.data.model.DateRangeFilter
import com.example.data.model.DcBadStockEntry
import com.example.data.model.DcMasterPo
import com.example.data.model.DcReceiptItemInput
import com.example.data.model.EodPreviewSummary
import com.example.data.model.Expense
import com.example.data.model.ExportFileFormat
import com.example.data.model.ExportReportType
import com.example.data.model.HoldBill
import com.example.data.model.MainTab
import com.example.data.model.PaymentMethod
import com.example.data.model.PkmCalculationItem
import com.example.data.model.PriceCluster
import com.example.data.model.Product
import com.example.data.model.ProductUnitOption
import com.example.data.model.PurchaseOrder
import com.example.data.model.PurchaseOrderItemInput
import com.example.data.model.SafeDrop
import com.example.data.model.Shift
import com.example.data.model.ShiftDateFilter
import com.example.data.model.SodPrecheckSummary
import com.example.data.model.StockDateFilter
import com.example.data.model.StockLog
import com.example.data.model.StockTransfer
import com.example.data.model.StockTransferItemInput
import com.example.data.model.StoreDay
import com.example.data.model.StoreSettings
import com.example.data.model.Supplier
import com.example.data.model.SupplierDebtPayment
import com.example.data.model.SupplierInvoice
import com.example.data.model.SupplierInvoiceItemInput
import com.example.data.model.SupplierReturn
import com.example.data.model.SupplierReturnItemInput
import com.example.data.model.ToastMessage
import com.example.data.model.ToastType
import com.example.data.model.Transaction
import com.example.data.model.User
import com.example.data.model.WholesaleTier
import com.example.data.remote.ApiException
import com.example.data.repository.ImportDuplicateMode
import com.example.data.repository.PosRepository
import com.example.ui.screens.buildDailyStockMutations
import com.example.ui.screens.buildOpnameLossSummary
import com.example.util.BluetoothPrinterManager
import com.example.util.ConnectivityObserver
import com.example.util.ExcelWorksheetData
import com.example.util.ExportCell
import com.example.util.ExportReportDocument
import com.example.util.ExportTableSection
import com.example.util.FormatUtils
import com.example.util.ProductSupplierImporter
import com.example.util.ReportExporter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val localStore = LocalStore(application)
    private val connectivityObserver = ConnectivityObserver(application)
    private val repository = PosRepository(application, localStore)

    private val _uiState = MutableStateFlow(PosUiState())
    val uiState: StateFlow<PosUiState> = _uiState.asStateFlow()

    private var posSearchJob: Job? = null
    private var tapAnimJob: Job? = null
    private var wasOffline = false

    init {
        hydrateInitialState()
        observeConnectivity()
    }

    private fun hydrateInitialState() {
        val user = localStore.getUser()
        val hasSession = repository.hasActiveFirebaseSession() && user != null
        val rawSettings = localStore.getStoreSettings()
        val savedRedeemVal = localStore.getRedeemPointValue()
        val settings = if (rawSettings.redeemPointValue <= 0.0) {
            rawSettings.copy(redeemPointValue = savedRedeemVal)
        } else {
            rawSettings
        }
        val products = localStore.getCachedProducts()
        val categories = localStore.getCachedCategories()
        val customers = localStore.getCachedCustomers()
        val transactions = localStore.getCachedTransactions()
        val activeShift = localStore.getActiveShift()
        val shifts = localStore.getCachedShifts()
        val activeStoreDay = localStore.getActiveStoreDay()
        val storeDays = localStore.getCachedStoreDays()
        val safeDrops = localStore.getCachedSafeDrops()
        val expenses = localStore.getCachedExpenses()
        val holdBills = localStore.getHoldBills()
        val online = connectivityObserver.checkCurrentConnectivity()
        wasOffline = !online

        val branches = localStore.getCachedBranches()
        val priceClusters = localStore.getCachedPriceClusters()
        val activeBranchId = localStore.getActiveBranchId().ifBlank {
            user?.branchId?.takeIf { it.isNotBlank() }
                ?: branches.firstOrNull { it.isHeadOffice && it.isActive }?.id
                ?: branches.firstOrNull { it.isActive }?.id
                ?: ""
        }
        val initialReportBranch = activeBranchId.ifBlank {
            if (user?.isOwner == true) "ALL" else ""
        }

        val activeFirebase = repository.getActiveFirebaseConfig()

        _uiState.update {
            it.copy(
                isOnline = online,
                isLoggedIn = hasSession,
                currentUser = if (hasSession) user else null,
                activeTab = when {
                    !hasSession -> MainTab.POS
                    user?.isOwner == true -> MainTab.REPORTS
                    user?.isAdminDc == true -> MainTab.PRODUCTS
                    else -> MainTab.POS
                },
                branches = branches,
                activeBranchId = activeBranchId,
                selectedReportBranchId = initialReportBranch,
                priceClusters = priceClusters,
                firebaseConfig = activeFirebase,
                storeSettings = settings,
                activeStoreDay = activeStoreDay,
                storeDays = storeDays,
                safeDrops = safeDrops,
                posProducts = products,
                catalogProducts = products,
                posCategories = categories,
                customers = customers,
                transactions = transactions,
                activeShift = activeShift,
                shifts = shifts,
                expenses = expenses,
                holdBills = holdBills,
                cartRedeemPointValue = settings.redeemPointValue.coerceAtLeast(1.0),
                bluetoothPrinterConfig = localStore.getBluetoothPrinterConfig()
            )
        }

        if (hasSession) {
            refreshAllInitialData()
        }
    }

    private fun observeConnectivity() {
        viewModelScope.launch {
            connectivityObserver.isOnline.collect { online ->
                _uiState.update { it.copy(isOnline = online) }
                if (online && wasOffline && _uiState.value.isLoggedIn) {
                    syncWithFirebase(showResultToast = false)
                }
                wasOffline = !online
            }
        }
    }

    fun showToast(message: String, type: ToastType = ToastType.INFO) {
        val id = FormatUtils.generateClientId()
        _uiState.update { state ->
            state.copy(toasts = (state.toasts + ToastMessage(id, message, type)).takeLast(3))
        }
        viewModelScope.launch {
            delay(3400L)
            dismissToast(id)
        }
    }

    fun dismissToast(id: String) {
        _uiState.update { state ->
            state.copy(toasts = state.toasts.filterNot { it.id == id })
        }
    }

    fun selectTab(tab: MainTab) {
        if (tab == MainTab.POS && _uiState.value.isCashierBlocked) {
            val roleName = _uiState.value.currentUser?.roleLabel ?: "Manajemen"
            showToast("Akun $roleName tidak memiliki akses mesin kasir.", ToastType.WARNING)
            return
        }
        _uiState.update { it.copy(activeTab = tab) }
        if (!_uiState.value.isLoggedIn) return
        when (tab) {
            MainTab.POS -> {
                if (_uiState.value.posProducts.isEmpty()) loadPosProducts(reset = true)
            }
            MainTab.TRANSACTIONS -> {
                if (_uiState.value.transactions.isEmpty()) loadTransactions(reset = true)
            }
            MainTab.PRODUCTS -> {
                if (_uiState.value.catalogProducts.isEmpty()) loadCatalogProducts(reset = true)
            }
            MainTab.REPORTS -> {
                loadDashboardSummary()
                loadReportOpnameLogs()
                if (_uiState.value.expenses.isEmpty()) loadExpenses(reset = true)
            }
            MainTab.MORE -> {
                loadActiveShift()
                loadShifts(reset = true)
                if (_uiState.value.customers.isEmpty()) loadCustomers(reset = true)
            }
        }
    }

    fun pushOverlay(overlay: PosOverlay) {
        if (_uiState.value.isCashierBlocked && (
                overlay is PosOverlay.OpenShiftModal ||
                    overlay is PosOverlay.CartSheet ||
                    overlay is PosOverlay.HoldBillsSheet ||
                    overlay is PosOverlay.BarcodeScannerModal
                )
        ) {
            val roleName = _uiState.value.currentUser?.roleLabel ?: "Manajemen"
            showToast("Akun $roleName tidak memiliki akses mesin kasir.", ToastType.WARNING)
            return
        }
        _uiState.update { it.copy(overlayStack = it.overlayStack + overlay) }
    }

    fun popOverlay() {
        _uiState.update {
            if (it.overlayStack.isEmpty()) it
            else it.copy(overlayStack = it.overlayStack.dropLast(1))
        }
    }

    fun replaceTopOverlay(overlay: PosOverlay) {
        _uiState.update {
            val base = if (it.overlayStack.isEmpty()) emptyList() else it.overlayStack.dropLast(1)
            it.copy(overlayStack = base + overlay)
        }
    }

    // ==================== AUTH ====================

    fun login(username: String, pin: String) {
        if (username.isBlank() || pin.length != 6) {
            _uiState.update { it.copy(loginError = "Masukkan username dan PIN 6 digit.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoggingIn = true, loginError = null) }
            try {
                val res = repository.login(username, pin, isOnline = _uiState.value.isOnline)
                _uiState.update {
                    it.copy(
                        isLoggingIn = false,
                        isLoggedIn = true,
                        currentUser = res.user,
                        branches = res.branches,
                        activeBranchId = res.activeBranchId,
                        selectedReportBranchId = res.activeBranchId.ifBlank {
                            if (res.user.isOwner) "ALL" else ""
                        },
                        storeSettings = res.storeSettings,
                        cartRedeemPointValue = res.storeSettings.redeemPointValue.coerceAtLeast(1.0),
                        holdBills = localStore.getHoldBills(),
                        activeTab = when {
                            res.user.isOwner -> MainTab.REPORTS
                            res.user.isAdminDc -> MainTab.PRODUCTS
                            else -> MainTab.POS
                        }
                    )
                }
                showToast("Selamat datang, ${res.user.fullName.ifBlank { res.user.username }}!", ToastType.SUCCESS)
                refreshAllInitialData()
            } catch (e: ApiException) {
                _uiState.update { it.copy(isLoggingIn = false, loginError = e.message) }
            } catch (e: Throwable) {
                _uiState.update {
                    it.copy(isLoggingIn = false, loginError = e.message ?: "Gagal masuk.")
                }
            }
        }
    }

    fun logout() {
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmittingAction = true) }
            repository.logout()
            val activeFirebase = repository.getActiveFirebaseConfig()
            _uiState.update {
                PosUiState(
                    isOnline = it.isOnline,
                    firebaseConfig = activeFirebase,
                    bluetoothPrinterConfig = localStore.getBluetoothPrinterConfig(),
                    holdBills = localStore.getHoldBills()
                )
            }
            showToast("Anda telah keluar.", ToastType.INFO)
        }
    }

    fun applyCustomFirebaseConfig(config: FirebaseProjectConfig) {
        if (!config.isValid()) {
            showToast("Project ID, Application ID, dan API Key wajib diisi.", ToastType.WARNING)
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmittingAction = true) }
            try {
                val activeFirebase = repository.switchFirebaseConfig(config)
                _uiState.update {
                    PosUiState(
                        isOnline = connectivityObserver.checkCurrentConnectivity(),
                        firebaseConfig = activeFirebase,
                        bluetoothPrinterConfig = localStore.getBluetoothPrinterConfig(),
                        holdBills = localStore.getHoldBills()
                    )
                }
                showToast(
                    "Terhubung ke Firebase: ${activeFirebase.projectId}. Silakan login.",
                    ToastType.SUCCESS
                )
            } catch (t: Throwable) {
                _uiState.update { it.copy(isSubmittingAction = false) }
                showToast(t.message ?: "Gagal menghubungkan project Firebase.", ToastType.ERROR)
            }
        }
    }

    fun resetFirebaseConfigToDefault() {
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmittingAction = true) }
            try {
                val activeFirebase = repository.switchFirebaseConfig(null)
                _uiState.update {
                    PosUiState(
                        isOnline = connectivityObserver.checkCurrentConnectivity(),
                        firebaseConfig = activeFirebase,
                        bluetoothPrinterConfig = localStore.getBluetoothPrinterConfig(),
                        holdBills = localStore.getHoldBills()
                    )
                }
                showToast(
                    "Koneksi dikembalikan ke Firebase default (${activeFirebase.projectId}).",
                    ToastType.INFO
                )
            } catch (t: Throwable) {
                _uiState.update { it.copy(isSubmittingAction = false) }
                showToast(t.message ?: "Gagal mereset koneksi Firebase.", ToastType.ERROR)
            }
        }
    }

    private fun refreshAllInitialData() {
        loadBranches()
        loadPriceClusters()
        loadStoreDayState()
        loadActiveShift()
        if (_uiState.value.isDcManager) {
            loadCatalogProducts(reset = true)
            loadDashboardSummary()
            loadReportOpnameLogs()
            loadExpenses(reset = true)
            loadDcMasterPos()
            loadDcBadStocks()
        } else {
            loadPosProducts(reset = true)
        }
        loadCustomers(reset = true)
        loadTransactions(reset = true)
        if (_uiState.value.currentUser?.isAdmin == true) {
            loadStockTransfers()
            loadPurchaseOrders()
            loadBranchReturns()
        }
    }

    // ==================== MULTI-BRANCH ====================

    fun loadBranches() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingBranches = true) }
            try {
                val items = repository.getBranches(isOnline = _uiState.value.isOnline)
                _uiState.update { curr ->
                    val currentActive = curr.activeBranchId.ifBlank {
                        localStore.getActiveBranchId().ifBlank {
                            items.firstOrNull { it.isHeadOffice && it.isActive }?.id
                                ?: items.firstOrNull { it.isActive }?.id
                                ?: ""
                        }
                    }
                    curr.copy(
                        branches = items,
                        activeBranchId = currentActive,
                        selectedReportBranchId = curr.selectedReportBranchId.ifBlank {
                            currentActive.ifBlank { if (curr.isOwner) "ALL" else "" }
                        },
                        isLoadingBranches = false
                    )
                }
            } catch (_: Throwable) {
                _uiState.update { it.copy(isLoadingBranches = false) }
            }
        }
    }

    fun loadPriceClusters() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingPriceClusters = true) }
            try {
                val items = repository.getPriceClusters(isOnline = _uiState.value.isOnline)
                _uiState.update { it.copy(priceClusters = items, isLoadingPriceClusters = false) }
            } catch (_: Throwable) {
                _uiState.update { it.copy(isLoadingPriceClusters = false) }
            }
        }
    }

    fun savePriceCluster(
        id: String,
        name: String,
        grossMarginPercent: Double,
        roundingStep: Int,
        description: String,
        isActive: Boolean
    ) {
        if (name.isBlank()) {
            showToast("Nama cluster harga wajib diisi.", ToastType.WARNING)
            return
        }
        if (grossMarginPercent <= 0.0 || grossMarginPercent >= 99.5) {
            showToast("Gross margin wajib di antara 0.1% - 99%.", ToastType.WARNING)
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmittingAction = true) }
            try {
                val saved = repository.savePriceCluster(
                    id = id,
                    name = name,
                    grossMarginPercent = grossMarginPercent,
                    roundingStep = roundingStep,
                    description = description,
                    isActive = isActive,
                    isOnline = _uiState.value.isOnline
                )
                val updatedList = repository.getPriceClusters(isOnline = _uiState.value.isOnline)
                _uiState.update { curr ->
                    curr.copy(
                        isSubmittingAction = false,
                        priceClusters = updatedList
                    )
                }
                popOverlay()
                showToast("Cluster harga \"${saved.name}\" disimpan.", ToastType.SUCCESS)
                loadPosProducts(reset = true)
                loadCatalogProducts(reset = true)
            } catch (e: ApiException) {
                _uiState.update { it.copy(isSubmittingAction = false) }
                showToast(e.message, ToastType.ERROR)
            }
        }
    }

    fun deletePriceCluster(cluster: PriceCluster) {
        val snapshot = _uiState.value.priceClusters
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isSubmittingAction = true,
                    priceClusters = it.priceClusters.filterNot { c -> c.id == cluster.id }
                )
            }
            try {
                repository.deletePriceCluster(cluster.id, isOnline = _uiState.value.isOnline)
                _uiState.update { it.copy(isSubmittingAction = false) }
                popOverlay()
                showToast("Cluster harga \"${cluster.name}\" dihapus.", ToastType.SUCCESS)
            } catch (e: ApiException) {
                _uiState.update { it.copy(isSubmittingAction = false, priceClusters = snapshot) }
                showToast(e.message, ToastType.ERROR)
            }
        }
    }

    fun saveBranch(
        id: String,
        code: String,
        name: String,
        address: String,
        phone: String,
        receiptFooter: String,
        taxPercent: Double,
        clusterId: String = "",
        isHeadOffice: Boolean,
        cashToleranceAmount: Double,
        isActive: Boolean
    ) {
        if (code.trim().length < 2 || name.isBlank()) {
            showToast("Kode (min 2 karakter) dan nama cabang wajib diisi.", ToastType.WARNING)
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmittingAction = true) }
            try {
                val saved = repository.saveBranch(
                    id = id,
                    code = code,
                    name = name,
                    address = address,
                    phone = phone,
                    receiptFooter = receiptFooter,
                    taxPercent = taxPercent,
                    clusterId = clusterId,
                    isHeadOffice = isHeadOffice,
                    cashToleranceAmount = cashToleranceAmount,
                    isActive = isActive,
                    isOnline = _uiState.value.isOnline
                )
                val updatedBranches = repository.getBranches(isOnline = _uiState.value.isOnline)
                val isCurrentActive = _uiState.value.activeBranchId == saved.id
                val nextSettings = if (isCurrentActive) {
                    runCatching { repository.getStoreSettings(_uiState.value.isOnline) }
                        .getOrElse { _uiState.value.storeSettings }
                } else {
                    _uiState.value.storeSettings
                }
                _uiState.update { curr ->
                    curr.copy(
                        isSubmittingAction = false,
                        branches = updatedBranches,
                        activeBranchId = curr.activeBranchId.ifBlank {
                            if (saved.isActive) saved.id else ""
                        },
                        storeSettings = nextSettings
                    )
                }
                popOverlay()
                showToast("Cabang \"${saved.name}\" disimpan.", ToastType.SUCCESS)
                if (isCurrentActive) {
                    loadPosProducts(reset = true)
                    loadCatalogProducts(reset = true)
                }
            } catch (e: ApiException) {
                _uiState.update { it.copy(isSubmittingAction = false) }
                showToast(e.message, ToastType.ERROR)
            }
        }
    }

    fun deleteBranch(branch: Branch) {
        val snapshot = _uiState.value.branches
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isSubmittingAction = true,
                    branches = it.branches.filterNot { b -> b.id == branch.id }
                )
            }
            try {
                repository.deleteBranch(branch.id, isOnline = _uiState.value.isOnline)
                _uiState.update { curr ->
                    val nextFilter = if (curr.selectedReportBranchId == branch.id) {
                        curr.activeBranchId.ifBlank { "ALL" }
                    } else curr.selectedReportBranchId
                    curr.copy(
                        isSubmittingAction = false,
                        selectedReportBranchId = nextFilter
                    )
                }
                popOverlay()
                showToast("Cabang \"${branch.name}\" dihapus.", ToastType.SUCCESS)
            } catch (e: ApiException) {
                _uiState.update { it.copy(isSubmittingAction = false, branches = snapshot) }
                showToast(e.message, ToastType.ERROR)
            }
        }
    }

    fun switchActiveBranch(branch: Branch) {
        if (branch.id == _uiState.value.activeBranchId) {
            popOverlay()
            return
        }
        val online = _uiState.value.isOnline
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmittingAction = true) }
            try {
                val (target, settings) = repository.switchActiveBranch(branch.id, isOnline = online)
                val cachedProducts = localStore.getCachedProducts()
                val cachedCategories = localStore.getCachedCategories()
                val cachedTxs = localStore.getCachedTransactions()
                val cachedShift = localStore.getActiveShift()
                val cachedShifts = localStore.getCachedShifts()
                val cachedActiveStoreDay = localStore.getActiveStoreDay()
                val cachedStoreDays = localStore.getCachedStoreDays()
                val cachedSafeDrops = localStore.getCachedSafeDrops()
                val cachedExpenses = localStore.getCachedExpenses()
                val cachedHoldBills = localStore.getHoldBills()
                _uiState.update { curr ->
                    curr.copy(
                        isSubmittingAction = false,
                        activeBranchId = target.id,
                        selectedReportBranchId = target.id,
                        storeSettings = settings,
                        cartRedeemPointValue = settings.redeemPointValue.coerceAtLeast(1.0),
                        cartItems = emptyList(),
                        selectedCustomer = null,
                        cartDiscountText = "",
                        cartRedeemPoints = 0,
                        amountPaidText = "",
                        cartNotes = "",
                        posProducts = cachedProducts,
                        catalogProducts = cachedProducts,
                        posCategories = cachedCategories,
                        transactions = cachedTxs,
                        activeShift = cachedShift,
                        shifts = cachedShifts,
                        activeStoreDay = cachedActiveStoreDay,
                        storeDays = cachedStoreDays,
                        safeDrops = cachedSafeDrops,
                        sodPrecheck = null,
                        eodPreview = null,
                        expenses = cachedExpenses,
                        holdBills = cachedHoldBills,
                        dashboardSummary = null,
                        reportOpnameLogs = emptyList(),
                        stockLogs = emptyList(),
                        stockTransfers = localStore.getCachedStockTransfers(if (curr.isDcManager) "ALL" else target.id),
                        purchaseOrders = localStore.getCachedPurchaseOrders(if (curr.isDcManager) "ALL" else target.id),
                        branchReturns = localStore.getCachedBranchReturns(if (curr.isDcManager) "ALL" else target.id),
                        pkmCalculations = emptyList(),
                        pkmSelectedBranchId = target.id,
                        overlayStack = emptyList()
                    )
                }
                showToast("Beralih ke cabang ${target.name}.", ToastType.SUCCESS)
                refreshAllInitialData()
                loadShifts(reset = true)
                loadDashboardSummary()
                loadReportOpnameLogs()
                loadExpenses(reset = true)
            } catch (e: ApiException) {
                _uiState.update { it.copy(isSubmittingAction = false) }
                showToast(e.message, ToastType.ERROR)
            }
        }
    }

    fun selectReportBranchFilter(branchId: String) {
        if (!_uiState.value.isOwner) return
        val normalized = branchId.ifBlank { "ALL" }
        if (_uiState.value.selectedReportBranchId == normalized) return
        _uiState.update {
            it.copy(
                selectedReportBranchId = normalized,
                transactions = emptyList(),
                dashboardSummary = null,
                reportOpnameLogs = emptyList(),
                expenses = emptyList(),
                shifts = emptyList()
            )
        }
        loadTransactions(reset = true)
        loadDashboardSummary()
        loadReportOpnameLogs()
        loadExpenses(reset = true)
        loadShifts(reset = true)
    }

    // ==================== POS & CART ====================

    fun loadActiveShift() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingShift = true) }
            try {
                val shift = repository.getActiveShift(isOnline = _uiState.value.isOnline)
                _uiState.update { it.copy(activeShift = shift, isLoadingShift = false) }
            } catch (_: Throwable) {
                _uiState.update { it.copy(isLoadingShift = false) }
            }
        }
    }

    fun onPosSearchChanged(query: String) {
        _uiState.update { it.copy(posSearchQuery = query) }
        posSearchJob?.cancel()
        posSearchJob = viewModelScope.launch {
            delay(300L)
            loadPosProducts(reset = true)
        }
    }

    fun onPosCategorySelected(category: String) {
        _uiState.update { it.copy(posSelectedCategory = category) }
        loadPosProducts(reset = true)
    }

    fun loadPosProducts(reset: Boolean, isRefresh: Boolean = false) {
        val state = _uiState.value
        val offset = if (reset) 0 else state.posProducts.size
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoadingPosProducts = reset && !isRefresh && it.posProducts.isEmpty(),
                    isRefreshingPos = isRefresh
                )
            }
            try {
                val res = repository.getProducts(
                    limit = 40,
                    offset = offset,
                    keyword = state.posSearchQuery,
                    category = state.posSelectedCategory,
                    isOnline = state.isOnline
                )
                _uiState.update { curr ->
                    val merged = if (reset) res.items else (curr.posProducts + res.items).distinctBy { it.id }
                    val cats = if (res.categories.isNotEmpty()) res.categories else curr.posCategories
                    curr.copy(
                        posProducts = merged,
                        catalogProducts = if (state.posSearchQuery.isBlank() && state.posSelectedCategory.isBlank()) merged else curr.catalogProducts,
                        posCategories = cats,
                        posHasMore = res.hasMore,
                        isLoadingPosProducts = false,
                        isRefreshingPos = false
                    )
                }
            } catch (e: ApiException) {
                val fallback = filterLocalProducts(state.posSearchQuery, state.posSelectedCategory, false)
                _uiState.update {
                    it.copy(
                        posProducts = if (reset && fallback.isNotEmpty()) fallback else it.posProducts,
                        isLoadingPosProducts = false,
                        isRefreshingPos = false
                    )
                }
                if (!e.isNetworkError && e.code != "AUTH") showToast(e.message, ToastType.ERROR)
            }
        }
    }

    private fun filterLocalProducts(keyword: String, category: String, lowStockOnly: Boolean): List<Product> {
        return localStore.getCachedProducts().filter { p ->
            val matchKw = keyword.isBlank() ||
                p.name.contains(keyword, ignoreCase = true) ||
                p.sku.contains(keyword, ignoreCase = true)
            val matchCat = category.isBlank() || p.category.equals(category, ignoreCase = true)
            val matchLow = !lowStockOnly || p.isLowStock
            p.isActive && matchKw && matchCat && matchLow
        }
    }

    fun onBarcodeScanned(code: String) {
        val clean = code.trim()
        if (clean.isBlank()) return
        popOverlay()
        val candidates = (_uiState.value.posProducts + localStore.getCachedProducts()).distinctBy { it.id }
        val unitMatchProduct = candidates.firstOrNull { it.findUnitByBarcode(clean) != null }
        val unitOpt = unitMatchProduct?.findUnitByBarcode(clean)
        if (unitMatchProduct != null && unitOpt != null) {
            addToCartWithUnit(unitMatchProduct, unitOpt)
            showToast("Ditambahkan: ${unitMatchProduct.name} (${unitOpt.unitName})", ToastType.SUCCESS)
            return
        }
        val match = candidates.firstOrNull { it.sku.equals(clean, ignoreCase = true) }
        if (match != null) {
            addToCart(match)
            showToast("Ditambahkan: ${match.name}", ToastType.SUCCESS)
        } else {
            onPosSearchChanged(clean)
            showToast("SKU \"$clean\" dicari di katalog", ToastType.INFO)
        }
    }

    private fun totalCartBaseQtyForProduct(cartItems: List<CartItem>, productId: String): Int {
        return cartItems.filter { it.product.id == productId }.sumOf { it.baseQty }
    }

    fun addToCart(product: Product) {
        addToCartWithUnit(product, null)
    }

    fun addToCartWithUnit(product: Product, unitOption: ProductUnitOption? = null) {
        if (_uiState.value.isCashierBlocked) {
            val roleName = _uiState.value.currentUser?.roleLabel ?: "Manajemen"
            showToast("Akun $roleName tidak diizinkan melakukan transaksi kasir.", ToastType.WARNING)
            return
        }
        if (!product.isActive) {
            showToast("Produk tidak aktif.", ToastType.WARNING)
            return
        }
        val targetUnit = unitOption?.unitName?.trim()?.ifBlank { product.unit } ?: product.unit.ifBlank { "pcs" }
        val factor = unitOption?.conversionFactor?.coerceAtLeast(1) ?: 1
        val customPrice = if (factor > 1) unitOption?.sellPrice?.takeIf { it > 0.0 } else null

        val state = _uiState.value
        val existing = state.cartItems.firstOrNull {
            it.product.id == product.id && it.resolvedUnitName.equals(targetUnit, ignoreCase = true)
        }
        val usedBaseQty = totalCartBaseQtyForProduct(state.cartItems, product.id)
        if (product.stock <= 0 || usedBaseQty + factor > product.stock) {
            showToast(
                "Stok ${product.name} tidak mencukupi (tersedia ${product.stock} ${product.unit}).",
                ToastType.WARNING
            )
            return
        }

        val nextQty = (existing?.qty ?: 0) + 1
        _uiState.update { curr ->
            val updated = if (existing == null) {
                curr.cartItems + CartItem(
                    product = product,
                    qty = 1,
                    selectedUnit = targetUnit,
                    conversionFactor = factor,
                    customUnitSellPrice = customPrice
                )
            } else {
                curr.cartItems.map {
                    if (it.product.id == product.id && it.resolvedUnitName.equals(targetUnit, ignoreCase = true)) {
                        it.copy(qty = nextQty)
                    } else it
                }
            }
            val nextState = curr.copy(cartItems = updated, lastTappedProductId = product.id)
            if (nextState.selectedPaymentMethod != PaymentMethod.TUNAI && nextState.amountPaidText.isNotBlank()) {
                nextState.copy(amountPaidText = nextState.cartGrandTotal.toLong().toString())
            } else nextState
        }

        tapAnimJob?.cancel()
        tapAnimJob = viewModelScope.launch {
            delay(220L)
            _uiState.update { it.copy(lastTappedProductId = null) }
        }
    }

    fun updateCartItemQty(productId: String, delta: Int, unitName: String = "") {
        _uiState.update { curr ->
            val target = curr.cartItems.firstOrNull {
                it.product.id == productId &&
                    (unitName.isBlank() || it.resolvedUnitName.equals(unitName, ignoreCase = true))
            } ?: return@update curr
            val newQty = target.qty + delta
            if (newQty <= 0) {
                val nextItems = curr.cartItems.filterNot {
                    it.product.id == productId && it.resolvedUnitName.equals(target.resolvedUnitName, ignoreCase = true)
                }
                val nextState = curr.copy(cartItems = nextItems)
                if (nextState.selectedPaymentMethod != PaymentMethod.TUNAI && nextItems.isNotEmpty()) {
                    nextState.copy(amountPaidText = nextState.cartGrandTotal.toLong().toString())
                } else nextState
            } else {
                val otherBaseQty = curr.cartItems
                    .filterNot {
                        it.product.id == productId && it.resolvedUnitName.equals(target.resolvedUnitName, ignoreCase = true)
                    }
                    .filter { it.product.id == productId }
                    .sumOf { it.baseQty }
                val proposedTotalBase = otherBaseQty + (newQty * target.resolvedConversionFactor)
                if (proposedTotalBase > target.product.stock) {
                    showToast("Stok maksimal ${target.product.stock} ${target.product.unit}.", ToastType.WARNING)
                    curr
                } else {
                    val nextItems = curr.cartItems.map {
                        if (it.product.id == productId && it.resolvedUnitName.equals(target.resolvedUnitName, ignoreCase = true)) {
                            it.copy(qty = newQty)
                        } else it
                    }
                    val nextState = curr.copy(cartItems = nextItems)
                    if (nextState.selectedPaymentMethod != PaymentMethod.TUNAI) {
                        nextState.copy(amountPaidText = nextState.cartGrandTotal.toLong().toString())
                    } else nextState
                }
            }
        }
    }

    fun setCartItemQty(productId: String, requestedQty: Int, unitName: String = "") {
        var warningMsg: String? = null
        _uiState.update { curr ->
            warningMsg = null
            val target = curr.cartItems.firstOrNull {
                it.product.id == productId &&
                    (unitName.isBlank() || it.resolvedUnitName.equals(unitName, ignoreCase = true))
            } ?: return@update curr
            if (requestedQty <= 0) {
                val nextItems = curr.cartItems.filterNot {
                    it.product.id == productId && it.resolvedUnitName.equals(target.resolvedUnitName, ignoreCase = true)
                }
                val nextState = curr.copy(cartItems = nextItems)
                if (nextState.selectedPaymentMethod != PaymentMethod.TUNAI && nextItems.isNotEmpty()) {
                    nextState.copy(amountPaidText = nextState.cartGrandTotal.toLong().toString())
                } else nextState
            } else {
                val otherBaseQty = curr.cartItems
                    .filterNot {
                        it.product.id == productId && it.resolvedUnitName.equals(target.resolvedUnitName, ignoreCase = true)
                    }
                    .filter { it.product.id == productId }
                    .sumOf { it.baseQty }
                val factor = target.resolvedConversionFactor.coerceAtLeast(1)
                val maxAllowedUnitQty = ((target.product.stock - otherBaseQty).coerceAtLeast(0)) / factor
                if (requestedQty > maxAllowedUnitQty) {
                    warningMsg = "Stok maksimal $maxAllowedUnitQty ${target.resolvedUnitName} (stok dasar ${target.product.stock} ${target.product.unit})."
                    if (maxAllowedUnitQty <= 0) return@update curr
                    val clampedItems = curr.cartItems.map {
                        if (it.product.id == productId && it.resolvedUnitName.equals(target.resolvedUnitName, ignoreCase = true)) {
                            it.copy(qty = maxAllowedUnitQty)
                        } else it
                    }
                    val nextState = curr.copy(cartItems = clampedItems)
                    if (nextState.selectedPaymentMethod != PaymentMethod.TUNAI) {
                        nextState.copy(amountPaidText = nextState.cartGrandTotal.toLong().toString())
                    } else nextState
                } else {
                    val nextItems = curr.cartItems.map {
                        if (it.product.id == productId && it.resolvedUnitName.equals(target.resolvedUnitName, ignoreCase = true)) {
                            it.copy(qty = requestedQty)
                        } else it
                    }
                    val nextState = curr.copy(cartItems = nextItems)
                    if (nextState.selectedPaymentMethod != PaymentMethod.TUNAI) {
                        nextState.copy(amountPaidText = nextState.cartGrandTotal.toLong().toString())
                    } else nextState
                }
            }
        }
        warningMsg?.let { showToast(it, ToastType.WARNING) }
    }

    fun changeCartItemUnit(productId: String, oldUnitName: String, newUnitOption: ProductUnitOption) {
        val targetUnit = newUnitOption.unitName.trim().ifBlank { "pcs" }
        val newFactor = newUnitOption.conversionFactor.coerceAtLeast(1)
        val newCustomPrice = if (newFactor > 1) newUnitOption.sellPrice.takeIf { it > 0.0 } else null

        _uiState.update { curr ->
            val currentItem = curr.cartItems.firstOrNull {
                it.product.id == productId && it.resolvedUnitName.equals(oldUnitName, ignoreCase = true)
            } ?: return@update curr
            if (currentItem.resolvedUnitName.equals(targetUnit, ignoreCase = true)) return@update curr

            val remainingItems = curr.cartItems.filterNot {
                it.product.id == productId && it.resolvedUnitName.equals(oldUnitName, ignoreCase = true)
            }
            val existingSameTarget = remainingItems.firstOrNull {
                it.product.id == productId && it.resolvedUnitName.equals(targetUnit, ignoreCase = true)
            }
            val otherBase = remainingItems.filter { it.product.id == productId }.sumOf { it.baseQty }
            val proposedBase = otherBase + (currentItem.qty * newFactor)
            if (proposedBase > currentItem.product.stock) {
                showToast(
                    "Stok ${currentItem.product.name} tidak cukup untuk ${currentItem.qty} $targetUnit (tersedia ${currentItem.product.stock} ${currentItem.product.unit}).",
                    ToastType.WARNING
                )
                return@update curr
            }

            val updatedItems = if (existingSameTarget != null) {
                remainingItems.map {
                    if (it.product.id == productId && it.resolvedUnitName.equals(targetUnit, ignoreCase = true)) {
                        it.copy(qty = it.qty + currentItem.qty)
                    } else it
                }
            } else {
                curr.cartItems.map {
                    if (it.product.id == productId && it.resolvedUnitName.equals(oldUnitName, ignoreCase = true)) {
                        it.copy(
                            selectedUnit = targetUnit,
                            conversionFactor = newFactor,
                            customUnitSellPrice = newCustomPrice
                        )
                    } else it
                }
            }
            val nextState = curr.copy(cartItems = updatedItems)
            if (nextState.selectedPaymentMethod != PaymentMethod.TUNAI) {
                nextState.copy(amountPaidText = nextState.cartGrandTotal.toLong().toString())
            } else nextState
        }
    }

    fun removeCartItem(productId: String, unitName: String = "") {
        _uiState.update { curr ->
            val nextItems = curr.cartItems.filterNot {
                it.product.id == productId &&
                    (unitName.isBlank() || it.resolvedUnitName.equals(unitName, ignoreCase = true))
            }
            val nextState = curr.copy(cartItems = nextItems)
            if (nextState.selectedPaymentMethod != PaymentMethod.TUNAI && nextItems.isNotEmpty()) {
                nextState.copy(amountPaidText = nextState.cartGrandTotal.toLong().toString())
            } else nextState
        }
    }

    fun selectCartCustomer(customer: Customer?) {
        _uiState.update { curr ->
            val changed = curr.selectedCustomer?.id != customer?.id
            curr.copy(
                selectedCustomer = customer,
                cartRedeemPoints = if (changed) 0 else curr.cartRedeemPoints
            )
        }
    }

    fun applyCartRedeemPoints(points: Int) {
        val state = _uiState.value
        val customer = state.selectedCustomer
        if (customer == null) {
            showToast("Pilih pelanggan terlebih dahulu untuk redeem poin.", ToastType.WARNING)
            return
        }
        val cleanPoints = points.coerceAtLeast(0)
        if (cleanPoints > customer.loyaltyPoints) {
            showToast("Poin pelanggan tidak mencukupi (tersedia ${customer.loyaltyPoints} poin).", ToastType.WARNING)
            return
        }
        val lockedValue = state.lockedRedeemPointValue.coerceAtLeast(1.0)
        _uiState.update { curr ->
            val updated = curr.copy(
                cartRedeemPoints = cleanPoints,
                cartRedeemPointValue = lockedValue
            )
            if (updated.selectedPaymentMethod != PaymentMethod.TUNAI) {
                updated.copy(amountPaidText = updated.cartGrandTotal.toLong().toString())
            } else {
                updated
            }
        }
        if (cleanPoints > 0) {
            val appliedDisc = _uiState.value.cartRedeemDiscountAmount
            showToast(
                "Redeem $cleanPoints poin diterapkan (-${FormatUtils.formatRupiah(appliedDisc)})",
                ToastType.SUCCESS
            )
        } else {
            showToast("Redeem poin dibatalkan.", ToastType.INFO)
        }
    }

    fun onCustomerBarcodeScanned(code: String) {
        val clean = code.trim()
        if (clean.isBlank()) return
        popOverlay()

        val state = _uiState.value
        val localCandidates = (state.customers + localStore.getCachedCustomers())
            .distinctBy { it.id.ifBlank { it.clientId ?: it.name } }
        val localMatch = findCustomerByBarcode(localCandidates, clean)
        if (localMatch != null) {
            selectCartCustomer(localMatch)
            showToast(
                "Pelanggan dipilih: ${localMatch.name} (${localMatch.loyaltyPoints} poin)",
                ToastType.SUCCESS
            )
            return
        }

        if (!state.isOnline) {
            showToast("Pelanggan dengan ID \"$clean\" tidak ditemukan di data lokal.", ToastType.WARNING)
            return
        }

        viewModelScope.launch {
            try {
                val res = repository.getCustomers(limit = 200, offset = 0, keyword = "", isOnline = state.isOnline)
                val remoteMatch = findCustomerByBarcode(res.items, clean)
                if (remoteMatch != null) {
                    _uiState.update { curr ->
                        val merged = (res.items + curr.customers).distinctBy { it.id }
                        val changed = curr.selectedCustomer?.id != remoteMatch.id
                        curr.copy(
                            customers = merged,
                            selectedCustomer = remoteMatch,
                            cartRedeemPoints = if (changed) 0 else curr.cartRedeemPoints
                        )
                    }
                    showToast(
                        "Pelanggan dipilih: ${remoteMatch.name} (${remoteMatch.loyaltyPoints} poin)",
                        ToastType.SUCCESS
                    )
                } else {
                    showToast("Pelanggan dengan ID \"$clean\" tidak ditemukan.", ToastType.WARNING)
                }
            } catch (_: Throwable) {
                showToast("Gagal mencari pelanggan dengan ID \"$clean\".", ToastType.WARNING)
            }
        }
    }

    private fun findCustomerByBarcode(list: List<Customer>, code: String): Customer? {
        return list.firstOrNull {
            it.id.equals(code, ignoreCase = true) ||
                it.clientId?.equals(code, ignoreCase = true) == true
        }
    }

    fun updateCartDiscount(value: String) {
        val digits = value.filter { it.isDigit() }
        _uiState.update { curr ->
            val next = curr.copy(cartDiscountText = digits)
            if (next.selectedPaymentMethod != PaymentMethod.TUNAI) {
                next.copy(amountPaidText = next.cartGrandTotal.toLong().toString())
            } else next
        }
    }

    fun selectPaymentMethod(method: PaymentMethod) {
        _uiState.update { state ->
            val nextPaid = if (method != PaymentMethod.TUNAI) {
                state.cartGrandTotal.toLong().toString()
            } else state.amountPaidText
            state.copy(selectedPaymentMethod = method, amountPaidText = nextPaid)
        }
    }

    fun updateAmountPaid(value: String) {
        val digits = value.filter { it.isDigit() }
        _uiState.update { it.copy(amountPaidText = digits) }
    }

    fun setExactCashAmount() {
        _uiState.update {
            it.copy(amountPaidText = it.cartGrandTotal.toLong().toString())
        }
    }

    fun updateCartNotes(notes: String) {
        _uiState.update { it.copy(cartNotes = notes) }
    }

    fun holdCurrentBill(label: String) {
        val state = _uiState.value
        if (state.isCashierBlocked) {
            showToast("Akun ${state.currentUser?.roleLabel ?: "Manajemen"} tidak memiliki akses mesin kasir.", ToastType.WARNING)
            return
        }
        if (state.cartItems.isEmpty()) return
        val bill = HoldBill(
            id = FormatUtils.generateClientId(),
            label = label.trim().ifBlank {
                state.selectedCustomer?.name?.ifBlank { null } ?: "Pesanan #${state.holdBills.size + 1}"
            },
            branchId = state.activeBranchId,
            customerId = state.selectedCustomer?.id.orEmpty(),
            customerName = state.selectedCustomer?.name.orEmpty(),
            discountAmount = state.cartDiscountAmount,
            notes = state.cartNotes,
            items = state.cartItems,
            savedAt = System.currentTimeMillis()
        )
        val updated = listOf(bill) + state.holdBills
        localStore.saveHoldBills(updated)
        _uiState.update {
            it.copy(
                holdBills = updated,
                cartItems = emptyList(),
                selectedCustomer = null,
                cartDiscountText = "",
                cartRedeemPoints = 0,
                amountPaidText = "",
                cartNotes = ""
            )
        }
        popOverlay()
        showToast("Pesanan ditahan: ${bill.label}", ToastType.SUCCESS)
    }

    fun resumeHoldBill(bill: HoldBill) {
        val state = _uiState.value
        if (state.isCashierBlocked) {
            showToast("Akun ${state.currentUser?.roleLabel ?: "Manajemen"} tidak memiliki akses mesin kasir.", ToastType.WARNING)
            return
        }
        val customer = state.customers.firstOrNull { it.id == bill.customerId }
            ?: if (bill.customerName.isNotBlank()) Customer(id = bill.customerId, name = bill.customerName) else null
        val updatedHolds = state.holdBills.filterNot { it.id == bill.id }
        localStore.saveHoldBills(updatedHolds)
        _uiState.update {
            it.copy(
                holdBills = updatedHolds,
                cartItems = bill.items,
                selectedCustomer = customer,
                cartDiscountText = if (bill.discountAmount > 0) bill.discountAmount.toLong().toString() else "",
                cartRedeemPoints = 0,
                cartNotes = bill.notes,
                amountPaidText = ""
            )
        }
        replaceTopOverlay(PosOverlay.CartSheet)
        showToast("Melanjutkan pesanan: ${bill.label}", ToastType.INFO)
    }

    fun deleteHoldBill(billId: String) {
        val updated = _uiState.value.holdBills.filterNot { it.id == billId }
        localStore.saveHoldBills(updated)
        _uiState.update { it.copy(holdBills = updated) }
    }

    fun processPayment() {
        val state = _uiState.value
        if (state.isCashierBlocked) {
            showToast("Akun ${state.currentUser?.roleLabel ?: "Manajemen"} tidak diizinkan melakukan transaksi penjualan kasir.", ToastType.WARNING)
            return
        }
        if (state.isProcessingPayment) return
        if (state.activeShift == null) {
            showToast("Buka shift kasir terlebih dahulu sebelum bertransaksi.", ToastType.WARNING)
            return
        }
        if (state.cartItems.isEmpty()) {
            showToast("Keranjang masih kosong.", ToastType.WARNING)
            return
        }
        val grandTotal = state.cartGrandTotal
        val paid = if (state.selectedPaymentMethod == PaymentMethod.TUNAI) {
            state.parsedAmountPaid
        } else {
            if (state.parsedAmountPaid <= 0.0) grandTotal else state.parsedAmountPaid
        }
        if (state.selectedPaymentMethod == PaymentMethod.TUNAI && paid < grandTotal) {
            showToast("Jumlah bayar tunai kurang dari total tagihan.", ToastType.WARNING)
            return
        }

        val user = state.currentUser
        val selectedCustomerBefore = state.selectedCustomer
        val redeemPoints = if (selectedCustomerBefore != null) {
            state.cartRedeemPoints.coerceIn(0, selectedCustomerBefore.loyaltyPoints)
        } else 0
        val redeemDiscount = if (redeemPoints > 0) state.cartRedeemDiscountAmount else 0.0
        val redeemPointVal = state.lockedRedeemPointValue
        val manualDiscount = state.cartDiscountAmount

        viewModelScope.launch {
            _uiState.update { it.copy(isProcessingPayment = true) }
            try {
                val res = repository.createTransaction(
                    shiftId = state.activeShift.id,
                    customerId = selectedCustomerBefore?.id.orEmpty(),
                    customerName = selectedCustomerBefore?.name.orEmpty(),
                    cartItems = state.cartItems,
                    discountAmount = manualDiscount,
                    redeemPoints = redeemPoints,
                    redeemDiscountAmount = redeemDiscount,
                    redeemPointValue = redeemPointVal,
                    taxAmount = state.cartTaxAmount,
                    paymentMethod = state.selectedPaymentMethod.code,
                    amountPaid = paid,
                    notes = state.cartNotes,
                    cashierId = user?.id.orEmpty(),
                    cashierName = user?.fullName?.ifBlank { user.username }.orEmpty(),
                    isOnline = state.isOnline
                )

                val finalTx = if (selectedCustomerBefore != null || res.transaction.customerId.isNotBlank()) {
                    val beforePts = selectedCustomerBefore?.loyaltyPoints ?: 0
                    val perAmt = state.storeSettings.pointsPerAmount
                    val expectedEarned = if (perAmt > 0.0) {
                        kotlin.math.floor(res.transaction.grandTotal / perAmt).toInt().coerceAtLeast(0)
                    } else 0
                    val updatedCust = res.updatedCustomer
                    val serverReturnedFullSnapshot = res.transaction.customerPointsBefore != null &&
                        res.transaction.customerPointsAfter != null &&
                        (redeemPoints == 0 || (res.transaction.customerPointsRedeemed ?: 0) == redeemPoints)
                    val (resolvedBefore, resolvedRedeemed, resolvedEarned, resolvedAfter) = if (serverReturnedFullSnapshot) {
                        listOf(
                            res.transaction.customerPointsBefore!!,
                            res.transaction.customerPointsRedeemed ?: redeemPoints,
                            res.transaction.customerPointsEarned ?: expectedEarned,
                            res.transaction.customerPointsAfter!!
                        )
                    } else if (updatedCust != null && redeemPoints == 0) {
                        val afterPts = updatedCust.loyaltyPoints
                        val delta = afterPts - beforePts
                        val earnedPts = if (selectedCustomerBefore != null && delta >= 0) delta else expectedEarned
                        val bPts = (afterPts - earnedPts).coerceAtLeast(0)
                        listOf(bPts, 0, earnedPts, afterPts)
                    } else {
                        val afterPts = (beforePts - redeemPoints).coerceAtLeast(0) + expectedEarned
                        listOf(beforePts, redeemPoints, expectedEarned, afterPts)
                    }
                    res.transaction.copy(
                        discountAmount = manualDiscount,
                        redeemDiscountAmount = if (res.transaction.redeemDiscountAmount > 0.0) {
                            res.transaction.redeemDiscountAmount
                        } else {
                            redeemDiscount
                        },
                        customerPointsBefore = resolvedBefore,
                        customerPointsRedeemed = resolvedRedeemed,
                        customerPointsEarned = resolvedEarned,
                        customerPointsAfter = resolvedAfter
                    )
                } else {
                    res.transaction
                }

                val resolvedCustomerUpdate: Customer? = when {
                    res.updatedCustomer != null -> {
                        val targetAfter = finalTx.customerPointsAfter
                        if (targetAfter != null && redeemPoints > 0 && res.updatedCustomer.loyaltyPoints != targetAfter) {
                            res.updatedCustomer.copy(loyaltyPoints = targetAfter)
                        } else {
                            res.updatedCustomer
                        }
                    }
                    selectedCustomerBefore != null -> {
                        val afterPts = finalTx.customerPointsAfter ?: selectedCustomerBefore.loyaltyPoints
                        selectedCustomerBefore.copy(
                            loyaltyPoints = afterPts,
                            totalSpent = selectedCustomerBefore.totalSpent + finalTx.grandTotal,
                            transactionCount = selectedCustomerBefore.transactionCount + 1
                        )
                    }
                    else -> null
                }

                var customersToCache: List<Customer>? = null
                _uiState.update { curr ->
                    val updatedMap = res.updatedProducts.associateBy { it.id }
                    val newPosProducts = curr.posProducts.map { p -> updatedMap[p.id] ?: p }
                    val newCatalog = curr.catalogProducts.map { p -> updatedMap[p.id] ?: p }
                    val newCustomers = if (resolvedCustomerUpdate != null) {
                        val exists = curr.customers.any { it.id == resolvedCustomerUpdate.id }
                        if (exists) {
                            curr.customers.map { c ->
                                if (c.id == resolvedCustomerUpdate.id) resolvedCustomerUpdate else c
                            }
                        } else {
                            listOf(resolvedCustomerUpdate) + curr.customers
                        }
                    } else curr.customers

                    if (resolvedCustomerUpdate != null) {
                        customersToCache = newCustomers
                    }

                    val nextTransactions = (listOf(finalTx) + curr.transactions)
                        .distinctBy { it.clientId ?: it.id }

                    val optimisticActiveShift = if (res.queuedOffline) {
                        localStore.getActiveShift() ?: curr.activeShift
                    } else {
                        curr.activeShift?.let { active ->
                            val cashDelta = if (finalTx.paymentMethod.equals("TUNAI", ignoreCase = true)) {
                                finalTx.grandTotal
                            } else 0.0
                            val nonCashDelta = if (!finalTx.paymentMethod.equals("TUNAI", ignoreCase = true)) {
                                finalTx.grandTotal
                            } else 0.0
                            active.copy(
                                totalSales = active.totalSales + finalTx.grandTotal,
                                cashSales = active.cashSales + cashDelta,
                                nonCashSales = active.nonCashSales + nonCashDelta,
                                expectedCash = active.expectedCash + cashDelta,
                                transactionCount = active.transactionCount + 1
                            )
                        }
                    }

                    curr.copy(
                        isProcessingPayment = false,
                        cartItems = emptyList(),
                        selectedCustomer = null,
                        cartDiscountText = "",
                        cartRedeemPoints = 0,
                        amountPaidText = "",
                        cartNotes = "",
                        selectedPaymentMethod = PaymentMethod.TUNAI,
                        posProducts = newPosProducts,
                        catalogProducts = newCatalog,
                        customers = newCustomers,
                        transactions = nextTransactions,
                        activeShift = optimisticActiveShift
                    )
                }

                val snapshotCustomers = customersToCache
                viewModelScope.launch(Dispatchers.IO) {
                    if (snapshotCustomers != null) {
                        localStore.saveCachedCustomers(snapshotCustomers)
                    }
                    localStore.saveCachedTransactions(
                        (listOf(finalTx) + localStore.getCachedTransactions())
                            .distinctBy { it.clientId ?: it.id }
                    )
                }

                replaceTopOverlay(PosOverlay.ReceiptModal(finalTx))
                if (res.queuedOffline) {
                    showToast("Disimpan secara offline di Firestore. Akan disinkronkan saat online.", ToastType.WARNING)
                } else {
                    showToast("Pembayaran berhasil!", ToastType.SUCCESS)
                    loadActiveShift()
                }
                if (state.bluetoothPrinterConfig.isConnected && state.bluetoothPrinterConfig.autoPrintOnPayment) {
                    printTransactionBluetooth(finalTx, silentIfNotConnected = true)
                }
            } catch (e: ApiException) {
                _uiState.update { it.copy(isProcessingPayment = false) }
                showToast(e.message, ToastType.ERROR)
            }
        }
    }

    // ==================== STORE DAY (SOD / EOD / SAFE DROP) ====================

    fun loadStoreDayState() {
        val state = _uiState.value
        val online = state.isOnline
        val branchId = state.activeBranchId.ifBlank { repository.activeBranchId() }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingStoreDay = true) }
            try {
                val activeDay = repository.getActiveStoreDay(branchId = branchId, isOnline = online)
                val days = repository.getStoreDays(branchFilterId = branchId, limit = 60, isOnline = online)
                val drops = repository.getSafeDrops(
                    branchId = branchId,
                    businessDate = activeDay?.businessDate.orEmpty(),
                    isOnline = online
                )
                _uiState.update {
                    it.copy(
                        activeStoreDay = activeDay,
                        storeDays = days,
                        safeDrops = drops,
                        isLoadingStoreDay = false
                    )
                }
            } catch (_: Throwable) {
                _uiState.update { it.copy(isLoadingStoreDay = false) }
            }
        }
    }

    fun prepareStartOfDay() {
        val state = _uiState.value
        if (state.currentUser?.isAdmin != true) {
            showToast("Fitur Start of Day (SOD) hanya untuk Kepala Toko / Admin / Owner.", ToastType.WARNING)
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingStoreDay = true, sodPrecheck = null) }
            pushOverlay(PosOverlay.StartOfDayModal)
            try {
                val precheck = repository.previewStartOfDay(
                    branchId = state.activeBranchId.ifBlank { repository.activeBranchId() },
                    isOnline = state.isOnline
                )
                _uiState.update { it.copy(sodPrecheck = precheck, isLoadingStoreDay = false) }
            } catch (e: ApiException) {
                _uiState.update { it.copy(isLoadingStoreDay = false) }
                showToast(e.message, ToastType.ERROR)
            }
        }
    }

    fun openStartOfDay(
        openingSafeCash: Double,
        deviceChecked: Boolean,
        stockValidated: Boolean,
        overrideReason: String,
        briefingNotes: String
    ) {
        val state = _uiState.value
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmittingAction = true) }
            try {
                val (day, queued) = repository.openStartOfDay(
                    openingSafeCash = openingSafeCash,
                    deviceChecked = deviceChecked,
                    stockValidated = stockValidated,
                    overrideReason = overrideReason,
                    briefingNotes = briefingNotes,
                    isOnline = state.isOnline
                )
                _uiState.update { curr ->
                    curr.copy(
                        isSubmittingAction = false,
                        activeStoreDay = day,
                        storeDays = (listOf(day) + curr.storeDays).distinctBy { it.id },
                        safeDrops = emptyList(),
                        branches = curr.branches.map { b ->
                            if (b.id == day.branchId) b.copy(activeBusinessDate = day.businessDate) else b
                        }
                    )
                }
                popOverlay()
                showToast(
                    if (queued) "SOD dibuka secara offline. Akan sinkron saat online."
                    else "Toko dibuka (SOD) untuk tanggal ${FormatUtils.apiDateToDisplay(day.businessDate)}.",
                    if (queued) ToastType.WARNING else ToastType.SUCCESS
                )
            } catch (e: ApiException) {
                _uiState.update { it.copy(isSubmittingAction = false) }
                showToast(e.message, ToastType.ERROR)
            }
        }
    }

    fun prepareEndOfDay() {
        val state = _uiState.value
        if (state.currentUser?.isAdmin != true) {
            showToast("Fitur End of Day (EOD) hanya untuk Kepala Toko / Admin / Owner.", ToastType.WARNING)
            return
        }
        val activeDay = state.activeStoreDay
        if (activeDay == null || !activeDay.isOpenForBusiness) {
            showToast("Tidak ada hari operasional aktif. Jalankan SOD terlebih dahulu.", ToastType.WARNING)
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingStoreDay = true, eodPreview = null) }
            pushOverlay(PosOverlay.EndOfDayModal)
            try {
                val preview = repository.previewEndOfDay(
                    storeDayId = activeDay.id,
                    holdBillCountOverride = state.holdBills.size,
                    isOnline = state.isOnline
                )
                _uiState.update { it.copy(eodPreview = preview, isLoadingStoreDay = false) }
            } catch (e: ApiException) {
                _uiState.update { it.copy(isLoadingStoreDay = false) }
                showToast(e.message, ToastType.ERROR)
            }
        }
    }

    fun closeEndOfDay(
        storeDayId: String,
        actualCash: Double,
        actualQrisSettlement: Double,
        actualTransferSettlement: Double,
        actualDebitSettlement: Double,
        varianceReason: String,
        varianceApproved: Boolean,
        notes: String,
        generateAutoPo: Boolean = true
    ) {
        val state = _uiState.value
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmittingAction = true) }
            try {
                val res = repository.closeEndOfDay(
                    storeDayId = storeDayId,
                    actualCash = actualCash,
                    actualQrisSettlement = actualQrisSettlement,
                    actualTransferSettlement = actualTransferSettlement,
                    actualDebitSettlement = actualDebitSettlement,
                    varianceReason = varianceReason,
                    varianceApproved = varianceApproved,
                    notes = notes,
                    holdBillCount = state.holdBills.size,
                    generateAutoPo = generateAutoPo,
                    isOnline = state.isOnline
                )
                val closedDay = res.storeDay
                val queued = res.queuedOffline
                val createdAutoPos = res.createdAutoPos
                _uiState.update { curr ->
                    curr.copy(
                        isSubmittingAction = false,
                        activeStoreDay = null,
                        eodPreview = null,
                        storeDays = (listOf(closedDay) + curr.storeDays).distinctBy { it.id },
                        purchaseOrders = (createdAutoPos + curr.purchaseOrders).distinctBy { it.id },
                        branches = curr.branches.map { b ->
                            if (b.id == closedDay.branchId) b.copy(activeBusinessDate = "") else b
                        }
                    )
                }
                if (createdAutoPos.isNotEmpty() || closedDay.autoPoNumber.isNotBlank()) {
                    loadPurchaseOrders()
                }
                replaceTopOverlay(PosOverlay.StoreDaySummaryModal(closedDay))
                if (createdAutoPos.isNotEmpty()) {
                    pushOverlay(
                        PosOverlay.DocumentPrintPromptModal(
                            heading = "Cetak Draft PO Otomatis EOD",
                            subtitle = "${createdAutoPos.size} Draft PO terbentuk otomatis (${closedDay.autoPoItemCount} SKU)",
                            targets = createdAutoPos.map { com.example.util.DocumentPrintTarget.PurchaseOrderDoc(it) }
                        )
                    )
                }
                val poSuffix = if (closedDay.autoPoNumber.isNotBlank()) " + PO Otomatis (${closedDay.autoPoItemCount} SKU)" else ""
                showToast(
                    if (queued) "EOD disimpan offline (Pending Sync)$poSuffix. Data akan terkirim saat online."
                    else "EOD selesai & hari bisnis ${FormatUtils.apiDateToDisplay(closedDay.businessDate)} dikunci$poSuffix.",
                    if (queued) ToastType.WARNING else ToastType.SUCCESS
                )
                if (state.bluetoothPrinterConfig.isConnected) {
                    printEodReportBluetooth(closedDay, silentIfNotConnected = true)
                }
            } catch (e: ApiException) {
                _uiState.update { it.copy(isSubmittingAction = false) }
                showToast(e.message, ToastType.ERROR)
            }
        }
    }

    fun createSafeDrop(
        type: String,
        amount: Double,
        referenceNo: String,
        notes: String
    ) {
        val state = _uiState.value
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmittingAction = true) }
            try {
                val (drop, queued) = repository.createSafeDrop(
                    type = type,
                    amount = amount,
                    referenceNo = referenceNo,
                    notes = notes,
                    isOnline = state.isOnline
                )
                val updatedDay = repository.getActiveStoreDay(
                    branchId = state.activeBranchId.ifBlank { repository.activeBranchId() },
                    isOnline = state.isOnline
                )
                _uiState.update { curr ->
                    curr.copy(
                        isSubmittingAction = false,
                        activeStoreDay = updatedDay ?: curr.activeStoreDay,
                        safeDrops = (listOf(drop) + curr.safeDrops).distinctBy { it.id }
                    )
                }
                popOverlay()
                val label = if (drop.type == "BANK_DEPOSIT") "Setoran Bank" else "Safe Drop Brankas"
                showToast(
                    if (queued) "$label ${FormatUtils.formatRupiah(drop.amount)} dicatat (offline)."
                    else "$label ${FormatUtils.formatRupiah(drop.amount)} berhasil dicatat.",
                    if (queued) ToastType.WARNING else ToastType.SUCCESS
                )
            } catch (e: ApiException) {
                _uiState.update { it.copy(isSubmittingAction = false) }
                showToast(e.message, ToastType.ERROR)
            }
        }
    }

    fun openStoreDayHistory() {
        val state = _uiState.value
        pushOverlay(PosOverlay.StoreDayHistoryModal)
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingStoreDay = true) }
            try {
                val branchId = if (state.isOwner) state.effectiveReportBranchId else state.activeBranchId
                val days = repository.getStoreDays(branchFilterId = branchId, limit = 60, isOnline = state.isOnline)
                val drops = repository.getSafeDrops(branchId = branchId, businessDate = "", isOnline = state.isOnline)
                _uiState.update {
                    it.copy(
                        storeDays = days,
                        safeDrops = drops,
                        isLoadingStoreDay = false
                    )
                }
            } catch (_: Throwable) {
                _uiState.update { it.copy(isLoadingStoreDay = false) }
            }
        }
    }

    fun openBranchDayMonitor() {
        if (!_uiState.value.isOwner) {
            showToast("Pemantauan SOD & EOD seluruh cabang khusus Owner.", ToastType.WARNING)
            return
        }
        pushOverlay(PosOverlay.BranchDayMonitorModal)
        refreshBranchDayMonitor()
    }

    fun refreshBranchDayMonitor() {
        val state = _uiState.value
        if (!state.isOwner) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingBranchDayMonitor = true) }
            try {
                val items = repository.getBranchDayMonitors(isOnline = state.isOnline)
                _uiState.update { it.copy(branchDayMonitors = items, isLoadingBranchDayMonitor = false) }
            } catch (e: ApiException) {
                _uiState.update { it.copy(isLoadingBranchDayMonitor = false) }
                showToast(e.message, ToastType.ERROR)
            }
        }
    }

    fun reopenStoreDay(storeDayId: String, reason: String) {
        val state = _uiState.value
        if (!state.isOwner) {
            showToast("Buka Ulang EOD khusus Owner.", ToastType.WARNING)
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmittingAction = true) }
            try {
                val reopened = repository.reopenEndOfDay(
                    storeDayId = storeDayId,
                    reason = reason,
                    isOnline = state.isOnline
                )
                _uiState.update { curr ->
                    val nextActive = if (reopened.branchId == curr.activeBranchId) reopened else curr.activeStoreDay
                    curr.copy(
                        isSubmittingAction = false,
                        activeStoreDay = nextActive,
                        storeDays = (listOf(reopened) + curr.storeDays).distinctBy { it.id },
                        branches = curr.branches.map { b ->
                            if (b.id == reopened.branchId) b.copy(activeBusinessDate = reopened.businessDate) else b
                        }
                    )
                }
                popOverlay()
                // Replace summary modal if it is currently on top
                if (_uiState.value.overlayStack.lastOrNull() is PosOverlay.StoreDaySummaryModal) {
                    replaceTopOverlay(PosOverlay.StoreDaySummaryModal(reopened))
                }
                if (_uiState.value.overlayStack.any { it is PosOverlay.BranchDayMonitorModal }) {
                    refreshBranchDayMonitor()
                }
                showToast(
                    "EOD ${FormatUtils.apiDateToDisplay(reopened.businessDate)} dibuka ulang.",
                    ToastType.SUCCESS
                )
            } catch (e: ApiException) {
                _uiState.update { it.copy(isSubmittingAction = false) }
                showToast(e.message, ToastType.ERROR)
            }
        }
    }

    fun retrySyncStoreDay(storeDayId: String) {
        val state = _uiState.value
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmittingAction = true) }
            try {
                val synced = repository.retrySyncStoreDay(storeDayId, isOnline = state.isOnline)
                _uiState.update { curr ->
                    curr.copy(
                        isSubmittingAction = false,
                        storeDays = (listOf(synced) + curr.storeDays).distinctBy { it.id }
                    )
                }
                if (_uiState.value.overlayStack.lastOrNull() is PosOverlay.StoreDaySummaryModal) {
                    replaceTopOverlay(PosOverlay.StoreDaySummaryModal(synced))
                }
                if (_uiState.value.overlayStack.any { it is PosOverlay.BranchDayMonitorModal }) {
                    refreshBranchDayMonitor()
                }
                showToast("Laporan EOD berhasil disinkronkan ke pusat.", ToastType.SUCCESS)
            } catch (e: ApiException) {
                _uiState.update { it.copy(isSubmittingAction = false) }
                showToast(e.message, ToastType.ERROR)
            }
        }
    }

    // ==================== TRANSFER STOK, PKM & PURCHASE ORDERS ====================

    fun openStockTransfersModal() {
        if (_uiState.value.currentUser?.isAdmin != true) {
            showToast("Fitur transfer stok hanya untuk Admin / Owner.", ToastType.WARNING)
            return
        }
        pushOverlay(PosOverlay.StockTransferListModal)
        loadStockTransfers()
    }

    fun openCreateStockTransferModal() {
        val state = _uiState.value
        if (state.currentUser?.isAdmin != true) {
            showToast("Transfer stok khusus Admin / Owner.", ToastType.WARNING)
            return
        }
        if (state.branches.count { it.isActive } < 2) {
            showToast("Minimal harus ada 2 cabang aktif untuk melakukan transfer stok.", ToastType.WARNING)
            return
        }
        if (state.catalogProducts.isEmpty()) {
            loadCatalogProducts(reset = true)
        }
        pushOverlay(PosOverlay.CreateStockTransferModal)
    }

    fun loadStockTransfers(branchFilterId: String = if (_uiState.value.isDcManager) "ALL" else _uiState.value.activeBranchId) {
        val state = _uiState.value
        if (state.currentUser?.isAdmin != true) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingTransfers = true) }
            try {
                val items = repository.getStockTransfers(
                    branchFilterId = branchFilterId,
                    isOnline = state.isOnline
                )
                _uiState.update { it.copy(stockTransfers = items, isLoadingTransfers = false) }
            } catch (e: ApiException) {
                _uiState.update { it.copy(isLoadingTransfers = false) }
                if (!e.isNetworkError) showToast(e.message, ToastType.ERROR)
            }
        }
    }

    fun createAndDispatchStockTransfer(
        sourceBranchId: String,
        targetBranchId: String,
        items: List<StockTransferItemInput>,
        notes: String
    ) {
        val state = _uiState.value
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmittingAction = true) }
            try {
                val created = repository.createAndDispatchStockTransfer(
                    sourceBranchId = sourceBranchId,
                    targetBranchId = targetBranchId,
                    items = items,
                    notes = notes,
                    isOnline = state.isOnline
                )
                _uiState.update { curr ->
                    curr.copy(
                        isSubmittingAction = false,
                        stockTransfers = (listOf(created) + curr.stockTransfers).distinctBy { it.id }
                    )
                }
                popOverlay()
                showToast("Transfer ${created.transferNumber} dikirim ke ${created.targetBranchName}.", ToastType.SUCCESS)
                pushOverlay(
                    PosOverlay.DocumentPrintPromptModal(
                        heading = "Cetak Draft Kiriman DC",
                        subtitle = "Surat jalan ${created.transferNumber} (${created.totalQty} unit) ke ${created.targetBranchName}",
                        targets = listOf(com.example.util.DocumentPrintTarget.StockTransferDoc(created))
                    )
                )
                loadCatalogProducts(reset = true)
                loadPosProducts(reset = true)
            } catch (e: ApiException) {
                _uiState.update { it.copy(isSubmittingAction = false) }
                showToast(e.message, ToastType.ERROR)
            }
        }
    }

    fun receiveStockTransfer(transferId: String) {
        val state = _uiState.value
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmittingAction = true) }
            try {
                val updated = repository.receiveStockTransfer(transferId, isOnline = state.isOnline)
                _uiState.update { curr ->
                    val nextList = curr.stockTransfers.map { if (it.id == updated.id) updated else it }
                    val nextOverlays = curr.overlayStack.map { ov ->
                        if (ov is PosOverlay.StockTransferDetailModal && ov.transfer.id == updated.id) {
                            PosOverlay.StockTransferDetailModal(updated)
                        } else ov
                    }
                    curr.copy(
                        isSubmittingAction = false,
                        stockTransfers = nextList,
                        overlayStack = nextOverlays
                    )
                }
                showToast("Transfer ${updated.transferNumber} diterima di ${updated.targetBranchName}.", ToastType.SUCCESS)
                pushOverlay(
                    PosOverlay.DocumentPrintPromptModal(
                        heading = "Cetak Bukti Receipt Kiriman DC",
                        subtitle = "Penerimaan ${updated.transferNumber} (${updated.totalQty} unit) di ${updated.targetBranchName}",
                        targets = listOf(com.example.util.DocumentPrintTarget.StockTransferDoc(updated))
                    )
                )
                loadCatalogProducts(reset = true)
                loadPosProducts(reset = true)
            } catch (e: ApiException) {
                _uiState.update { it.copy(isSubmittingAction = false) }
                showToast(e.message, ToastType.ERROR)
            }
        }
    }

    fun cancelStockTransfer(transferId: String, reason: String) {
        val state = _uiState.value
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmittingAction = true) }
            try {
                val updated = repository.cancelStockTransfer(transferId, reason, isOnline = state.isOnline)
                _uiState.update { curr ->
                    val nextList = curr.stockTransfers.map { if (it.id == updated.id) updated else it }
                    val nextOverlays = curr.overlayStack.map { ov ->
                        if (ov is PosOverlay.StockTransferDetailModal && ov.transfer.id == updated.id) {
                            PosOverlay.StockTransferDetailModal(updated)
                        } else ov
                    }
                    curr.copy(
                        isSubmittingAction = false,
                        stockTransfers = nextList,
                        overlayStack = nextOverlays
                    )
                }
                showToast("Transfer ${updated.transferNumber} dibatalkan & stok dikembalikan.", ToastType.SUCCESS)
                loadCatalogProducts(reset = true)
                loadPosProducts(reset = true)
            } catch (e: ApiException) {
                _uiState.update { it.copy(isSubmittingAction = false) }
                showToast(e.message, ToastType.ERROR)
            }
        }
    }

    fun openPkmManagerModal(branchId: String = _uiState.value.activeBranchId) {
        if (!_uiState.value.isDcManager) {
            showToast("Pengaturan PKM & Minor Stok khusus Owner / Admin DC.", ToastType.WARNING)
            return
        }
        val targetBid = branchId.ifBlank { _uiState.value.activeBranchId }
        _uiState.update { it.copy(pkmSelectedBranchId = targetBid) }
        pushOverlay(PosOverlay.PkmManagerModal)
        calculateBranchPkm(targetBid)
    }

    fun openEditPkmConfigModal(product: Product, branchId: String = _uiState.value.activeBranchId) {
        if (!_uiState.value.isDcManager) {
            showToast("Pengaturan PKM & Minor per SKU khusus Owner / Admin DC.", ToastType.WARNING)
            return
        }
        pushOverlay(PosOverlay.EditPkmConfigModal(product, branchId.ifBlank { _uiState.value.activeBranchId }))
    }

    fun calculateBranchPkm(
        branchId: String = _uiState.value.pkmSelectedBranchId.ifBlank { _uiState.value.activeBranchId },
        windowDaysOverride: Int? = null
    ) {
        val state = _uiState.value
        val resolvedBid = branchId.ifBlank { state.activeBranchId }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingPkm = true, pkmSelectedBranchId = resolvedBid) }
            try {
                val items = repository.calculateBranchPkmSuggestions(
                    branchId = resolvedBid,
                    windowDaysOverride = windowDaysOverride,
                    isOnline = state.isOnline
                )
                _uiState.update { it.copy(pkmCalculations = items, isLoadingPkm = false) }
            } catch (e: ApiException) {
                _uiState.update { it.copy(isLoadingPkm = false) }
                showToast(e.message, ToastType.ERROR)
            }
        }
    }

    fun saveProductPkmConfig(
        branchId: String,
        productId: String,
        pkmQty: Int,
        displayMinCapacity: Int,
        maxStockCapacity: Int,
        leadTimeDays: Int,
        safetyStockDays: Int,
        shelfLifeDays: Int,
        pkmWindowDays: Int,
        minItemOrderQty: Int,
        skipBelowMinor: Boolean
    ) {
        val state = _uiState.value
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmittingAction = true) }
            try {
                repository.saveProductPkmConfig(
                    branchId = branchId,
                    productId = productId,
                    pkmQty = pkmQty,
                    displayMinCapacity = displayMinCapacity,
                    maxStockCapacity = maxStockCapacity,
                    leadTimeDays = leadTimeDays,
                    safetyStockDays = safetyStockDays,
                    shelfLifeDays = shelfLifeDays,
                    pkmWindowDays = pkmWindowDays,
                    minItemOrderQty = minItemOrderQty,
                    skipBelowMinor = skipBelowMinor,
                    isOnline = state.isOnline
                )
                _uiState.update { it.copy(isSubmittingAction = false) }
                popOverlay()
                showToast("Konfigurasi PKM & kapasitas rak berhasil disimpan.", ToastType.SUCCESS)
                loadCatalogProducts(reset = true)
                loadPosProducts(reset = true)
                if (_uiState.value.overlayStack.any { it is PosOverlay.PkmManagerModal }) {
                    calculateBranchPkm(branchId)
                }
            } catch (e: ApiException) {
                _uiState.update { it.copy(isSubmittingAction = false) }
                showToast(e.message, ToastType.ERROR)
            }
        }
    }

    fun applyRecalculatedPkm(branchId: String, windowDaysOverride: Int? = null) {
        val state = _uiState.value
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmittingAction = true) }
            try {
                val updated = repository.applyRecalculatedPkmForBranch(
                    branchId = branchId,
                    windowDaysOverride = windowDaysOverride,
                    isOnline = state.isOnline
                )
                _uiState.update { it.copy(isSubmittingAction = false, pkmCalculations = updated) }
                showToast("PKM otomatis (${updated.size} SKU) diterapkan ke cabang.", ToastType.SUCCESS)
                loadCatalogProducts(reset = true)
                loadPosProducts(reset = true)
            } catch (e: ApiException) {
                _uiState.update { it.copy(isSubmittingAction = false) }
                showToast(e.message, ToastType.ERROR)
            }
        }
    }

    fun openPurchaseOrdersModal() {
        if (_uiState.value.currentUser?.isAdmin != true) {
            showToast("Fitur Purchase Order (PO) hanya untuk Admin / Owner.", ToastType.WARNING)
            return
        }
        pushOverlay(PosOverlay.PurchaseOrderListModal)
        loadPurchaseOrders()
    }

    fun openCreatePurchaseOrderModal() {
        val state = _uiState.value
        if (state.currentUser?.isAdmin != true) {
            showToast("Buat PO hanya untuk Admin / Owner.", ToastType.WARNING)
            return
        }
        if (state.suppliers.isEmpty()) loadSuppliersData()
        if (state.catalogProducts.isEmpty()) loadCatalogProducts(reset = true)
        calculateBranchPkm(state.activeBranchId)
        pushOverlay(PosOverlay.CreatePurchaseOrderModal)
    }

    fun loadPurchaseOrders(branchFilterId: String = if (_uiState.value.isDcManager) "ALL" else _uiState.value.activeBranchId) {
        val state = _uiState.value
        if (state.currentUser?.isAdmin != true) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingPurchaseOrders = true) }
            try {
                val items = repository.getPurchaseOrders(
                    branchFilterId = branchFilterId,
                    isOnline = state.isOnline
                )
                _uiState.update { it.copy(purchaseOrders = items, isLoadingPurchaseOrders = false) }
            } catch (e: ApiException) {
                _uiState.update { it.copy(isLoadingPurchaseOrders = false) }
                if (!e.isNetworkError) showToast(e.message, ToastType.ERROR)
            }
        }
    }

    fun createPurchaseOrder(
        branchId: String,
        supplierId: String,
        items: List<PurchaseOrderItemInput>,
        notes: String
    ) {
        val state = _uiState.value
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmittingAction = true) }
            try {
                val createdPos = repository.createPurchaseOrdersSplit(
                    branchId = branchId,
                    supplierId = supplierId,
                    items = items,
                    notes = notes,
                    isOnline = state.isOnline
                )
                _uiState.update { curr ->
                    curr.copy(
                        isSubmittingAction = false,
                        purchaseOrders = (createdPos + curr.purchaseOrders).distinctBy { it.id }
                    )
                }
                popOverlay()
                val msg = when {
                    createdPos.size > 1 ->
                        "${createdPos.size} PO terbentuk (dipisah DC & Draft BKL Supplier): ${createdPos.joinToString(", ") { it.poNumber }}"
                    createdPos.firstOrNull()?.isBklPo == true ->
                        "Draft PO BKL ${createdPos.first().poNumber} siap dikirim ke Supplier cabang."
                    else ->
                        "PO ${createdPos.firstOrNull()?.poNumber.orEmpty()} dikirim ke DC / Owner."
                }
                showToast(msg, ToastType.SUCCESS)
                if (createdPos.isNotEmpty()) {
                    pushOverlay(
                        PosOverlay.DocumentPrintPromptModal(
                            heading = "Cetak Draft PO Cabang",
                            subtitle = msg,
                            targets = createdPos.map { com.example.util.DocumentPrintTarget.PurchaseOrderDoc(it) }
                        )
                    )
                }
            } catch (e: ApiException) {
                _uiState.update { it.copy(isSubmittingAction = false) }
                showToast(e.message, ToastType.ERROR)
            }
        }
    }

    fun approvePurchaseOrder(poId: String) {
        val state = _uiState.value
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmittingAction = true) }
            try {
                val updated = repository.approvePurchaseOrder(poId, isOnline = state.isOnline)
                _uiState.update { curr ->
                    val nextList = curr.purchaseOrders.map { if (it.id == updated.id) updated else it }
                    val nextOverlays = curr.overlayStack.map { ov ->
                        if (ov is PosOverlay.PurchaseOrderDetailModal && ov.po.id == updated.id) {
                            PosOverlay.PurchaseOrderDetailModal(updated)
                        } else ov
                    }
                    curr.copy(isSubmittingAction = false, purchaseOrders = nextList, overlayStack = nextOverlays)
                }
                showToast("PO ${updated.poNumber} disetujui (Dalam Perjalanan).", ToastType.SUCCESS)
                loadCatalogProducts(reset = true)
            } catch (e: ApiException) {
                _uiState.update { it.copy(isSubmittingAction = false) }
                showToast(e.message, ToastType.ERROR)
            }
        }
    }

    fun rejectPurchaseOrder(poId: String, reason: String) {
        val state = _uiState.value
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmittingAction = true) }
            try {
                val updated = repository.rejectPurchaseOrder(poId, reason, isOnline = state.isOnline)
                _uiState.update { curr ->
                    val nextList = curr.purchaseOrders.map { if (it.id == updated.id) updated else it }
                    val nextOverlays = curr.overlayStack.map { ov ->
                        if (ov is PosOverlay.PurchaseOrderDetailModal && ov.po.id == updated.id) {
                            PosOverlay.PurchaseOrderDetailModal(updated)
                        } else ov
                    }
                    curr.copy(isSubmittingAction = false, purchaseOrders = nextList, overlayStack = nextOverlays)
                }
                showToast("PO ${updated.poNumber} ditolak.", ToastType.INFO)
            } catch (e: ApiException) {
                _uiState.update { it.copy(isSubmittingAction = false) }
                showToast(e.message, ToastType.ERROR)
            }
        }
    }

    fun receivePurchaseOrder(
        poId: String,
        receivedQtyByProduct: Map<String, Int>? = null,
        bklInvoiceNumber: String = "",
        paymentStatusInput: String = "PAID",
        paidAmountInput: Double = 0.0,
        dueDate: String = "",
        receiptNotes: String = "",
        closePoNow: Boolean = false
    ) {
        val state = _uiState.value
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmittingAction = true) }
            try {
                val updated = repository.receivePurchaseOrder(
                    poId = poId,
                    isOnline = state.isOnline,
                    receivedQtyByProduct = receivedQtyByProduct,
                    bklInvoiceNumber = bklInvoiceNumber,
                    paymentStatusInput = paymentStatusInput,
                    paidAmountInput = paidAmountInput,
                    dueDate = dueDate,
                    receiptNotes = receiptNotes,
                    closePoNow = closePoNow
                )
                _uiState.update { curr ->
                    val nextList = curr.purchaseOrders.map { if (it.id == updated.id) updated else it }
                    val nextOverlays = curr.overlayStack.map { ov ->
                        if (ov is PosOverlay.PurchaseOrderDetailModal && ov.po.id == updated.id) {
                            PosOverlay.PurchaseOrderDetailModal(updated)
                        } else ov
                    }
                    curr.copy(isSubmittingAction = false, purchaseOrders = nextList, overlayStack = nextOverlays)
                }
                val isBkl = updated.isBklPo || updated.poType.contains("BKL", ignoreCase = true)
                val isPartial = updated.status.equals("PARTIAL_RECEIVED", ignoreCase = true)
                val receivedNowQty = receivedQtyByProduct?.values?.sum() ?: updated.totalOrderedQty
                showToast(
                    if (isPartial) {
                        "Penerimaan parsial PO BKL ${updated.poNumber} (+$receivedNowQty unit) tersimpan di ${updated.branchName}."
                    } else {
                        "Barang PO ${updated.poNumber} masuk ke stok ${updated.branchName}."
                    },
                    ToastType.SUCCESS
                )
                pushOverlay(
                    PosOverlay.DocumentPrintPromptModal(
                        heading = if (isBkl) {
                            if (isPartial) "Cetak Bukti Receipt Parsial BKL" else "Cetak Faktur Receipt PO BKL"
                        } else {
                            "Cetak Bukti Receipt PO"
                        },
                        subtitle = "Penerimaan ${updated.poNumber} ($receivedNowQty unit) di ${updated.branchName}",
                        targets = listOf(com.example.util.DocumentPrintTarget.PurchaseOrderDoc(updated))
                    )
                )
                if (isBkl) loadSuppliersData()
                loadCatalogProducts(reset = true)
                loadPosProducts(reset = true)
            } catch (e: ApiException) {
                _uiState.update { it.copy(isSubmittingAction = false) }
                showToast(e.message, ToastType.ERROR)
            }
        }
    }

    fun dispatchBranchPoFromDcStock(poId: String, notes: String = "") {
        val state = _uiState.value
        if (!state.isDcManager) {
            showToast("Kirim PO dari stok DC khusus Owner / Admin DC.", ToastType.WARNING)
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmittingAction = true) }
            try {
                val (updatedPo, transfer) = repository.dispatchBranchPoFromDcStock(
                    poId = poId,
                    notes = notes,
                    isOnline = state.isOnline
                )
                _uiState.update { curr ->
                    val nextPos = curr.purchaseOrders.map { if (it.id == updatedPo.id) updatedPo else it }
                    val nextTrfs = (listOf(transfer) + curr.stockTransfers).distinctBy { it.id }
                    val nextOverlays = curr.overlayStack.map { ov ->
                        if (ov is PosOverlay.PurchaseOrderDetailModal && ov.po.id == updatedPo.id) {
                            PosOverlay.PurchaseOrderDetailModal(updatedPo)
                        } else ov
                    }
                    curr.copy(
                        isSubmittingAction = false,
                        purchaseOrders = nextPos,
                        stockTransfers = nextTrfs,
                        overlayStack = nextOverlays
                    )
                }
                showToast(
                    "Draft Kiriman ${transfer.transferNumber} dibuat & stok DC dikunci (${transfer.totalQty} unit).",
                    ToastType.SUCCESS
                )
                pushOverlay(
                    PosOverlay.DocumentPrintPromptModal(
                        heading = "Cetak Draft Kiriman DC",
                        subtitle = "Surat jalan ${transfer.transferNumber} untuk PO ${updatedPo.poNumber} -> ${transfer.targetBranchName}",
                        targets = listOf(com.example.util.DocumentPrintTarget.StockTransferDoc(transfer))
                    )
                )
                loadCatalogProducts(reset = true)
                loadPosProducts(reset = true)
            } catch (e: ApiException) {
                _uiState.update { it.copy(isSubmittingAction = false) }
                showToast(e.message, ToastType.ERROR)
            }
        }
    }

    // ==================== DISTRIBUTOR CENTER (DC) HUB, PO INDUK & SKU ACTIVATION ====================

    fun openDcHub() {
        if (!_uiState.value.isDcManager) {
            showToast("Hub Distributor Center (DC) khusus Owner / Admin DC.", ToastType.WARNING)
            return
        }
        pushOverlay(PosOverlay.DcHubModal)
        loadPurchaseOrders("ALL")
        loadDcMasterPos()
        loadStockTransfers("ALL")
        loadBranchReturns("ALL")
        loadDcBadStocks()
        if (_uiState.value.suppliers.isEmpty()) loadSuppliersData()
        if (_uiState.value.catalogProducts.isEmpty()) loadCatalogProducts(reset = true)
    }

    fun openBranchSkuActivationModal(initialBranchId: String = "") {
        val state = _uiState.value
        if (!state.isDcManager) {
            showToast("Aktivasi SKU cabang khusus Owner / Admin DC.", ToastType.WARNING)
            return
        }
        val retailDefault = initialBranchId.ifBlank {
            state.branches.firstOrNull { it.isActive && !it.isHeadOffice }?.id
                ?: state.branches.firstOrNull { it.isActive }?.id
                ?: state.activeBranchId
        }
        _uiState.update { it.copy(skuActivationTargetBranchId = retailDefault) }
        pushOverlay(PosOverlay.BranchSkuActivationModal(retailDefault))
        if (retailDefault.isNotBlank()) {
            loadBranchSkuActivationCatalog(retailDefault)
        }
    }

    fun loadBranchSkuActivationCatalog(branchId: String) {
        val state = _uiState.value
        if (!state.isDcManager || branchId.isBlank()) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoadingSkuActivation = true,
                    skuActivationTargetBranchId = branchId
                )
            }
            try {
                val items = repository.getBranchSkuActivationCatalog(
                    branchId = branchId,
                    isOnline = state.isOnline
                )
                _uiState.update {
                    it.copy(
                        skuActivationItems = items,
                        skuActivationTargetBranchId = branchId,
                        isLoadingSkuActivation = false
                    )
                }
            } catch (e: ApiException) {
                _uiState.update { it.copy(isLoadingSkuActivation = false) }
                showToast(e.message, ToastType.ERROR)
            }
        }
    }

    fun activateBranchSkus(
        branchId: String,
        productIdsToActivate: List<String>,
        productIdsToDeactivate: List<String>
    ) {
        val state = _uiState.value
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmittingAction = true) }
            try {
                val count = repository.activateBranchSkus(
                    branchId = branchId,
                    productIdsToActivate = productIdsToActivate,
                    productIdsToDeactivate = productIdsToDeactivate,
                    isOnline = state.isOnline
                )
                _uiState.update { it.copy(isSubmittingAction = false) }
                showToast(
                    "$count SKU aktif di cabang beserta aturan PKM/Display/Minor berhasil disimpan.",
                    ToastType.SUCCESS
                )
                loadBranchSkuActivationCatalog(branchId)
                if (branchId == _uiState.value.activeBranchId) {
                    loadCatalogProducts(reset = true)
                }
            } catch (e: ApiException) {
                _uiState.update { it.copy(isSubmittingAction = false) }
                showToast(e.message, ToastType.ERROR)
            }
        }
    }

    fun copyActiveSkusFromBranch(sourceBranchId: String, targetBranchId: String) {
        val state = _uiState.value
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmittingAction = true) }
            try {
                val copied = repository.copyActiveSkusFromBranch(
                    sourceBranchId = sourceBranchId,
                    targetBranchId = targetBranchId,
                    isOnline = state.isOnline
                )
                _uiState.update { it.copy(isSubmittingAction = false) }
                showToast("$copied SKU & aturan PKM berhasil disalin ke cabang tujuan.", ToastType.SUCCESS)
                loadBranchSkuActivationCatalog(targetBranchId)
                if (targetBranchId == _uiState.value.activeBranchId) {
                    loadCatalogProducts(reset = true)
                }
            } catch (e: ApiException) {
                _uiState.update { it.copy(isSubmittingAction = false) }
                showToast(e.message, ToastType.ERROR)
            }
        }
    }

    fun loadDcMasterPos() {
        val state = _uiState.value
        if (!state.isDcManager) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingDcMasterPos = true) }
            try {
                val items = repository.getDcMasterPos(isOnline = state.isOnline)
                _uiState.update { it.copy(dcMasterPos = items, isLoadingDcMasterPos = false) }
            } catch (e: ApiException) {
                _uiState.update { it.copy(isLoadingDcMasterPos = false) }
                if (!e.isNetworkError) showToast(e.message, ToastType.ERROR)
            }
        }
    }

    fun consolidateBranchPosToMasterPo(branchPoIds: List<String>, notes: String = "") {
        val state = _uiState.value
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmittingAction = true) }
            try {
                val created = repository.consolidateBranchPosToMasterPo(
                    branchPoIds = branchPoIds,
                    notes = notes,
                    isOnline = state.isOnline
                )
                _uiState.update { curr ->
                    curr.copy(
                        isSubmittingAction = false,
                        dcMasterPos = (created + curr.dcMasterPos).distinctBy { it.id }
                    )
                }
                popOverlay()
                showToast("${created.size} Draft PO Induk DC berhasil dibuat per Supplier.", ToastType.SUCCESS)
                loadPurchaseOrders("ALL")
            } catch (e: ApiException) {
                _uiState.update { it.copy(isSubmittingAction = false) }
                showToast(e.message, ToastType.ERROR)
            }
        }
    }

    fun createDcBufferPo(
        supplierId: String,
        items: List<PurchaseOrderItemInput>,
        notes: String = ""
    ) {
        val state = _uiState.value
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmittingAction = true) }
            try {
                val created = repository.createDcBufferPo(
                    supplierId = supplierId,
                    items = items,
                    notes = notes,
                    isOnline = state.isOnline
                )
                _uiState.update { curr ->
                    curr.copy(
                        isSubmittingAction = false,
                        dcMasterPos = (listOf(created) + curr.dcMasterPos).distinctBy { it.id }
                    )
                }
                popOverlay()
                showToast("Draft PO Buffer DC ${created.masterPoNumber} berhasil dibuat.", ToastType.SUCCESS)
            } catch (e: ApiException) {
                _uiState.update { it.copy(isSubmittingAction = false) }
                showToast(e.message, ToastType.ERROR)
            }
        }
    }

    fun sendDcMasterPoToSupplier(masterPoId: String) {
        val state = _uiState.value
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmittingAction = true) }
            try {
                val updated = repository.sendDcMasterPoToSupplier(masterPoId, isOnline = state.isOnline)
                _uiState.update { curr ->
                    val nextList = curr.dcMasterPos.map { if (it.id == updated.id) updated else it }
                    val nextOverlays = curr.overlayStack.map { ov ->
                        if (ov is PosOverlay.DcMasterPoDetailModal && ov.masterPo.id == updated.id) {
                            PosOverlay.DcMasterPoDetailModal(updated)
                        } else ov
                    }
                    curr.copy(isSubmittingAction = false, dcMasterPos = nextList, overlayStack = nextOverlays)
                }
                showToast("PO ${updated.masterPoNumber} dikirim ke ${updated.supplierName}.", ToastType.SUCCESS)
            } catch (e: ApiException) {
                _uiState.update { it.copy(isSubmittingAction = false) }
                showToast(e.message, ToastType.ERROR)
            }
        }
    }

    fun receiptDcMasterPoToStock(
        masterPoId: String,
        invoiceNumber: String,
        invoiceDate: String,
        adjustedItems: List<DcReceiptItemInput>,
        recordAsExpense: Boolean,
        paymentStatus: String,
        paidAmount: Double,
        dueDate: String,
        notes: String
    ) {
        val state = _uiState.value
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmittingAction = true) }
            try {
                val updated = repository.receiptDcMasterPoToStock(
                    masterPoId = masterPoId,
                    invoiceNumber = invoiceNumber,
                    invoiceDate = invoiceDate,
                    adjustedItems = adjustedItems,
                    recordAsExpense = recordAsExpense,
                    paymentStatusInput = paymentStatus,
                    paidAmountInput = paidAmount,
                    dueDate = dueDate,
                    notes = notes,
                    isOnline = state.isOnline
                )
                _uiState.update { curr ->
                    val nextList = curr.dcMasterPos.map { if (it.id == updated.id) updated else it }
                    val nextOverlays = curr.overlayStack
                        .filterNot { it is PosOverlay.DcMasterPoReceiptModal }
                        .map { ov ->
                            if (ov is PosOverlay.DcMasterPoDetailModal && ov.masterPo.id == updated.id) {
                                PosOverlay.DcMasterPoDetailModal(updated)
                            } else ov
                        }
                    curr.copy(isSubmittingAction = false, dcMasterPos = nextList, overlayStack = nextOverlays)
                }
                showToast(
                    "Receipt ${updated.masterPoNumber} (${updated.totalReceivedQty} unit) masuk stok DC.",
                    ToastType.SUCCESS
                )
                pushOverlay(
                    PosOverlay.DocumentPrintPromptModal(
                        heading = "Cetak Faktur Receipt PO DC",
                        subtitle = "Faktur ${updated.supplierInvoiceNumber} (${updated.masterPoNumber}) masuk stok DC",
                        targets = listOf(com.example.util.DocumentPrintTarget.DcMasterPoDoc(updated))
                    )
                )
                loadPurchaseOrders("ALL")
                loadCatalogProducts(reset = true)
                loadSuppliersData()
            } catch (e: ApiException) {
                _uiState.update { it.copy(isSubmittingAction = false) }
                showToast(e.message, ToastType.ERROR)
            }
        }
    }

    // ==================== RETUR CABANG KE DC (2 ARAH) & BAD STOCK DC ====================

    fun openBranchReturnsModal() {
        if (_uiState.value.currentUser?.isAdmin != true) {
            showToast("Fitur Retur Cabang ke DC khusus Admin / Owner.", ToastType.WARNING)
            return
        }
        pushOverlay(PosOverlay.BranchReturnListModal)
        loadBranchReturns()
        loadStockTransfers()
        if (_uiState.value.catalogProducts.isEmpty()) loadCatalogProducts(reset = true)
    }

    fun openCreateBranchReturnModal() {
        val state = _uiState.value
        if (state.currentUser?.isAdmin != true) {
            showToast("Buat retur khusus Admin / Owner.", ToastType.WARNING)
            return
        }
        val activeBranch = state.activeBranch
        if (activeBranch?.isHeadOffice == true && !state.isOwner) {
            showToast("Akun Admin DC memproses/menerima retur cabang, bukan mengirim retur toko.", ToastType.WARNING)
            return
        }
        if (state.stockTransfers.isEmpty()) loadStockTransfers()
        if (state.catalogProducts.isEmpty()) loadCatalogProducts(reset = true)
        pushOverlay(PosOverlay.CreateBranchReturnModal)
    }

    fun loadBranchReturns(branchFilterId: String = if (_uiState.value.isDcManager) "ALL" else _uiState.value.activeBranchId) {
        val state = _uiState.value
        if (state.currentUser?.isAdmin != true) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingBranchReturns = true) }
            try {
                val items = repository.getBranchReturns(
                    branchFilterId = branchFilterId,
                    isOnline = state.isOnline
                )
                _uiState.update { it.copy(branchReturns = items, isLoadingBranchReturns = false) }
            } catch (e: ApiException) {
                _uiState.update { it.copy(isLoadingBranchReturns = false) }
                if (!e.isNetworkError) showToast(e.message, ToastType.ERROR)
            }
        }
    }

    fun createBranchReturn(
        branchId: String,
        returnCode: String,
        blCondition: String,
        refTransferId: String,
        items: List<BranchReturnInputItem>,
        notes: String
    ) {
        val state = _uiState.value
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmittingAction = true) }
            try {
                val created = repository.createBranchReturn(
                    branchId = branchId,
                    returnCode = returnCode,
                    blCondition = blCondition,
                    refTransferId = refTransferId,
                    items = items,
                    notes = notes,
                    isOnline = state.isOnline
                )
                _uiState.update { curr ->
                    curr.copy(
                        isSubmittingAction = false,
                        branchReturns = (listOf(created) + curr.branchReturns).distinctBy { it.id }
                    )
                }
                popOverlay()
                val msg = when (created.status) {
                    "PENDING_BTA_AUTH" -> "Retur BTA >24 jam (${created.returnNumber}) menunggu otorisasi Owner / Admin DC."
                    "BL_SAVED_AT_BRANCH" -> "BL ${created.returnNumber} disimpan di cabang (+stok cabang, -stok DC)."
                    else -> "Draft Retur ${created.returnCode} (${created.returnNumber}) dikirim ke DC."
                }
                showToast(msg, ToastType.SUCCESS)
                pushOverlay(
                    PosOverlay.DocumentPrintPromptModal(
                        heading = "Cetak Nota Retur Cabang (${created.returnCode})",
                        subtitle = msg,
                        targets = listOf(com.example.util.DocumentPrintTarget.BranchReturnDoc(created))
                    )
                )
                loadCatalogProducts(reset = true)
                loadPosProducts(reset = true)
            } catch (e: ApiException) {
                _uiState.update { it.copy(isSubmittingAction = false) }
                showToast(e.message, ToastType.ERROR)
            }
        }
    }

    fun authorizeBtaOver24h(returnId: String) {
        val state = _uiState.value
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmittingAction = true) }
            try {
                val updated = repository.authorizeBtaOver24h(returnId, isOnline = state.isOnline)
                _uiState.update { curr ->
                    val nextList = curr.branchReturns.map { if (it.id == updated.id) updated else it }
                    val nextOverlays = curr.overlayStack.map { ov ->
                        if (ov is PosOverlay.BranchReturnDetailModal && ov.branchReturn.id == updated.id) {
                            PosOverlay.BranchReturnDetailModal(updated)
                        } else ov
                    }
                    curr.copy(isSubmittingAction = false, branchReturns = nextList, overlayStack = nextOverlays)
                }
                showToast("Retur BTA >24 jam ${updated.returnNumber} diotorisasi & masuk Draft DC.", ToastType.SUCCESS)
                loadCatalogProducts(reset = true)
            } catch (e: ApiException) {
                _uiState.update { it.copy(isSubmittingAction = false) }
                showToast(e.message, ToastType.ERROR)
            }
        }
    }

    fun receiptBranchReturnByDc(returnId: String) {
        val state = _uiState.value
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmittingAction = true) }
            try {
                val updated = repository.receiptBranchReturnByDc(returnId, isOnline = state.isOnline)
                _uiState.update { curr ->
                    val nextList = curr.branchReturns.map { if (it.id == updated.id) updated else it }
                    val nextOverlays = curr.overlayStack.map { ov ->
                        if (ov is PosOverlay.BranchReturnDetailModal && ov.branchReturn.id == updated.id) {
                            PosOverlay.BranchReturnDetailModal(updated)
                        } else ov
                    }
                    curr.copy(isSubmittingAction = false, branchReturns = nextList, overlayStack = nextOverlays)
                }
                val destMsg = if (updated.returnCode in setOf("BRP", "BKE")) {
                    "Retur ${updated.returnNumber} di-Receipt ke Bad Stock DC."
                } else {
                    "Retur ${updated.returnNumber} di-Receipt ke stok siap jual DC."
                }
                showToast(destMsg, ToastType.SUCCESS)
                pushOverlay(
                    PosOverlay.DocumentPrintPromptModal(
                        heading = "Cetak Bukti Receipt Retur DC",
                        subtitle = destMsg,
                        targets = listOf(com.example.util.DocumentPrintTarget.BranchReturnDoc(updated))
                    )
                )
                loadDcBadStocks()
                loadCatalogProducts(reset = true)
            } catch (e: ApiException) {
                _uiState.update { it.copy(isSubmittingAction = false) }
                showToast(e.message, ToastType.ERROR)
            }
        }
    }

    fun rejectBranchReturnByDc(returnId: String, reason: String) {
        val state = _uiState.value
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmittingAction = true) }
            try {
                val updated = repository.rejectBranchReturnByDc(returnId, reason, isOnline = state.isOnline)
                _uiState.update { curr ->
                    val nextList = curr.branchReturns.map { if (it.id == updated.id) updated else it }
                    val nextOverlays = curr.overlayStack.map { ov ->
                        if (ov is PosOverlay.BranchReturnDetailModal && ov.branchReturn.id == updated.id) {
                            PosOverlay.BranchReturnDetailModal(updated)
                        } else ov
                    }
                    curr.copy(isSubmittingAction = false, branchReturns = nextList, overlayStack = nextOverlays)
                }
                val rejectMsg = "Draft retur ${updated.returnNumber} ditolak DC ke ${updated.branchName}."
                showToast(rejectMsg, ToastType.INFO)
                pushOverlay(
                    PosOverlay.DocumentPrintPromptModal(
                        heading = "Cetak Nota Tolak Retur DC",
                        subtitle = rejectMsg,
                        targets = listOf(com.example.util.DocumentPrintTarget.BranchReturnDoc(updated))
                    )
                )
            } catch (e: ApiException) {
                _uiState.update { it.copy(isSubmittingAction = false) }
                showToast(e.message, ToastType.ERROR)
            }
        }
    }

    fun acceptRejectedReturnByStore(returnId: String) {
        val state = _uiState.value
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmittingAction = true) }
            try {
                val updated = repository.acceptRejectedReturnByStore(returnId, isOnline = state.isOnline)
                _uiState.update { curr ->
                    val nextList = curr.branchReturns.map { if (it.id == updated.id) updated else it }
                    val nextOverlays = curr.overlayStack.map { ov ->
                        if (ov is PosOverlay.BranchReturnDetailModal && ov.branchReturn.id == updated.id) {
                            PosOverlay.BranchReturnDetailModal(updated)
                        } else ov
                    }
                    curr.copy(isSubmittingAction = false, branchReturns = nextList, overlayStack = nextOverlays)
                }
                showToast("Tolak retur ${updated.returnNumber} diterima cabang & stok dikembalikan.", ToastType.SUCCESS)
                loadCatalogProducts(reset = true)
                loadPosProducts(reset = true)
            } catch (e: ApiException) {
                _uiState.update { it.copy(isSubmittingAction = false) }
                showToast(e.message, ToastType.ERROR)
            }
        }
    }

    fun disputeRejectedReturnByStore(returnId: String, reason: String) {
        val state = _uiState.value
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmittingAction = true) }
            try {
                val updated = repository.disputeRejectedReturnByStore(returnId, reason, isOnline = state.isOnline)
                _uiState.update { curr ->
                    val nextList = curr.branchReturns.map { if (it.id == updated.id) updated else it }
                    val nextOverlays = curr.overlayStack.map { ov ->
                        if (ov is PosOverlay.BranchReturnDetailModal && ov.branchReturn.id == updated.id) {
                            PosOverlay.BranchReturnDetailModal(updated)
                        } else ov
                    }
                    curr.copy(isSubmittingAction = false, branchReturns = nextList, overlayStack = nextOverlays)
                }
                showToast("Tolak retur ${updated.returnNumber} disanggah kembali ke DC.", ToastType.INFO)
            } catch (e: ApiException) {
                _uiState.update { it.copy(isSubmittingAction = false) }
                showToast(e.message, ToastType.ERROR)
            }
        }
    }

    fun ownerResolveBranchReturnDispute(returnId: String, winnerSide: String, note: String) {
        val state = _uiState.value
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmittingAction = true) }
            try {
                val updated = repository.ownerResolveBranchReturnDispute(
                    returnId = returnId,
                    winnerSide = winnerSide,
                    note = note,
                    isOnline = state.isOnline
                )
                _uiState.update { curr ->
                    val nextList = curr.branchReturns.map { if (it.id == updated.id) updated else it }
                    val nextOverlays = curr.overlayStack.map { ov ->
                        if (ov is PosOverlay.BranchReturnDetailModal && ov.branchReturn.id == updated.id) {
                            PosOverlay.BranchReturnDetailModal(updated)
                        } else ov
                    }
                    curr.copy(isSubmittingAction = false, branchReturns = nextList, overlayStack = nextOverlays)
                }
                showToast("Sengketa retur ${updated.returnNumber} diputuskan oleh Owner.", ToastType.SUCCESS)
                pushOverlay(
                    PosOverlay.DocumentPrintPromptModal(
                        heading = "Cetak Putusan Sengketa Retur",
                        subtitle = "Putusan final ${updated.returnNumber} oleh Owner",
                        targets = listOf(com.example.util.DocumentPrintTarget.BranchReturnDoc(updated))
                    )
                )
                loadDcBadStocks()
                loadCatalogProducts(reset = true)
            } catch (e: ApiException) {
                _uiState.update { it.copy(isSubmittingAction = false) }
                showToast(e.message, ToastType.ERROR)
            }
        }
    }

    fun openDcBadStockModal() {
        if (!_uiState.value.isDcManager) {
            showToast("Bad Stock DC khusus Owner / Admin DC.", ToastType.WARNING)
            return
        }
        pushOverlay(PosOverlay.DcBadStockModal)
        loadDcBadStocks()
    }

    fun loadDcBadStocks() {
        val state = _uiState.value
        if (!state.isDcManager) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingDcBadStocks = true) }
            try {
                val items = repository.getDcBadStocks(isOnline = state.isOnline)
                val logs = runCatching { repository.getDcBadStockLogs(isOnline = state.isOnline) }
                    .getOrDefault(state.dcBadStockLogs)
                _uiState.update {
                    it.copy(
                        dcBadStocks = items,
                        dcBadStockLogs = logs,
                        isLoadingDcBadStocks = false
                    )
                }
            } catch (e: ApiException) {
                _uiState.update { it.copy(isLoadingDcBadStocks = false) }
                if (!e.isNetworkError) showToast(e.message, ToastType.ERROR)
            }
        }
    }

    fun disposeDcBadStock(badStockId: String, actionStatus: String, notes: String) {
        val state = _uiState.value
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmittingAction = true) }
            try {
                val updated = repository.disposeDcBadStock(
                    badStockId = badStockId,
                    actionStatus = actionStatus,
                    notes = notes,
                    isOnline = state.isOnline
                )
                val refreshedLogs = runCatching { repository.getDcBadStockLogs(isOnline = state.isOnline) }
                    .getOrDefault(_uiState.value.dcBadStockLogs)
                _uiState.update { curr ->
                    curr.copy(
                        isSubmittingAction = false,
                        dcBadStocks = curr.dcBadStocks.map { if (it.id == updated.id) updated else it },
                        dcBadStockLogs = refreshedLogs
                    )
                }
                val isClaim = actionStatus.equals("CLAIMED_SUPPLIER", ignoreCase = true)
                val label = if (isClaim) "Klaim Supplier" else "Musnahkan"
                showToast("Bad Stock ${updated.productName} diproses ($label).", ToastType.SUCCESS)
                pushOverlay(
                    PosOverlay.DocumentPrintPromptModal(
                        heading = if (isClaim) "Bukti Klaim Bad Stock Siap Dicetak" else "Berita Acara Pemusnahan Siap Dicetak",
                        subtitle = "${updated.productName} (${updated.qty} ${updated.unit}) telah diproses sebagai $label.",
                        targets = listOf(com.example.util.DocumentPrintTarget.BadStockDisposalDoc(updated))
                    )
                )
            } catch (e: ApiException) {
                _uiState.update { it.copy(isSubmittingAction = false) }
                showToast(e.message, ToastType.ERROR)
            }
        }
    }

    // ==================== SHIFTS ====================

    fun openShift(openingCash: Double, notes: String) {
        val state = _uiState.value
        if (state.isCashierBlocked) {
            showToast("Akun ${state.currentUser?.roleLabel ?: "Manajemen"} tidak diizinkan membuka shift kasir.", ToastType.WARNING)
            return
        }
        val user = state.currentUser
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmittingAction = true) }
            try {
                val (shift, queued) = repository.openShift(
                    openingCash = openingCash,
                    notes = notes,
                    cashierName = user?.fullName?.ifBlank { user.username }.orEmpty(),
                    userId = user?.id.orEmpty(),
                    isOnline = state.isOnline
                )
                _uiState.update {
                    it.copy(
                        isSubmittingAction = false,
                        activeShift = shift
                    )
                }
                popOverlay()
                showToast(
                    if (queued) "Shift dibuka secara offline. Akan sinkron saat online." else "Shift kasir berhasil dibuka.",
                    if (queued) ToastType.WARNING else ToastType.SUCCESS
                )
                if (!queued) loadShifts(reset = true)
            } catch (e: ApiException) {
                _uiState.update { it.copy(isSubmittingAction = false) }
                showToast(e.message, ToastType.ERROR)
            }
        }
    }

    fun closeShift(shift: Shift, actualCash: Double, notes: String) {
        val state = _uiState.value
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmittingAction = true) }
            try {
                val (rawClosedShift, queued) = repository.closeShift(
                    shift = shift,
                    actualCash = actualCash,
                    notes = notes,
                    isOnline = state.isOnline
                )
                val knownTxs = (state.transactions + localStore.getCachedTransactions())
                    .distinctBy { it.clientId ?: it.id }
                val closedShift = mergeShiftStatsFallback(rawClosedShift, shift, knownTxs)
                _uiState.update {
                    it.copy(
                        isSubmittingAction = false,
                        activeShift = null,
                        shifts = listOf(closedShift) + it.shifts.filterNot { s ->
                            if (!closedShift.clientId.isNullOrBlank()) {
                                s.clientId == closedShift.clientId
                            } else {
                                s.id == closedShift.id
                            }
                        }
                    )
                }
                replaceTopOverlay(PosOverlay.ShiftSummaryModal(closedShift))
                showToast(
                    if (queued) "Shift ditutup secara offline. Akan sinkron saat online." else "Shift kasir berhasil ditutup.",
                    if (queued) ToastType.WARNING else ToastType.SUCCESS
                )
                if (state.bluetoothPrinterConfig.isConnected) {
                    printShiftReportBluetooth(closedShift, silentIfNotConnected = true)
                }
            } catch (e: ApiException) {
                _uiState.update { it.copy(isSubmittingAction = false) }
                showToast(e.message, ToastType.ERROR)
                if (!e.isNetworkError) {
                    loadActiveShift()
                    loadShifts(reset = true)
                }
            }
        }
    }

    fun updateShiftDateFilter(
        filter: ShiftDateFilter,
        customFrom: String = _uiState.value.shiftCustomFrom,
        customTo: String = _uiState.value.shiftCustomTo
    ) {
        _uiState.update {
            it.copy(
                shiftDateFilter = filter,
                shiftCustomFrom = customFrom,
                shiftCustomTo = customTo
            )
        }
        val current = _uiState.value
        if (current.shifts.isEmpty()) {
            loadShifts(reset = true)
        } else if (filter != ShiftDateFilter.TODAY && filter != ShiftDateFilter.ALL && current.shiftsHasMore && current.shifts.size < 100) {
            loadShifts(reset = false)
        }
    }

    fun loadShifts(reset: Boolean) {
        val state = _uiState.value
        if (state.isLoadingShiftsList) return
        val offset = if (reset) 0 else state.shifts.size
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingShiftsList = true) }
            try {
                val res = repository.getShifts(
                    limit = 50,
                    offset = offset,
                    branchFilterId = state.effectiveReportBranchId,
                    isOnline = state.isOnline
                )
                _uiState.update { curr ->
                    val merged = if (reset) res.items else (curr.shifts + res.items).distinctBy { it.clientId ?: it.id }
                    curr.copy(
                        shifts = merged,
                        shiftsHasMore = res.hasMore,
                        isLoadingShiftsList = false
                    )
                }
            } catch (_: Throwable) {
                _uiState.update { it.copy(isLoadingShiftsList = false) }
            }
        }
    }

    fun openShiftDetail(shift: Shift) {
        if (!shift.status.equals("CLOSED", ignoreCase = true)) return
        val state = _uiState.value
        val localKnown = (state.transactions + localStore.getCachedTransactions())
            .distinctBy { it.clientId ?: it.id }
            .filter { txMatchesShift(it, shift) }
            .sortedByDescending { it.createdAt }
        val initialShift = mergeShiftStatsFallback(shift, shift, localKnown)
        val shouldFetchRemote = !shift.id.startsWith("SHF-OFF-") && !shift.id.startsWith("SHIFT-")

        _uiState.update {
            it.copy(
                selectedShiftTransactions = localKnown,
                isLoadingShiftTransactions = shouldFetchRemote
            )
        }
        pushOverlay(PosOverlay.ShiftDetailModal(initialShift))

        if (!shouldFetchRemote) return

        viewModelScope.launch {
            try {
                val res = repository.getTransactions(
                    limit = 500,
                    offset = 0,
                    shiftId = shift.id,
                    shiftClientId = shift.clientId.orEmpty(),
                    branchFilterId = shift.branchId.ifBlank { state.effectiveReportBranchId },
                    isOnline = state.isOnline
                )
                val remoteMatched = mergePointSnapshots(
                    res.items.filter { txMatchesShift(it, shift) },
                    localKnown
                )
                val mergedTxs = (localKnown.filter { it.isPendingSync } + remoteMatched)
                    .distinctBy { it.clientId ?: it.id }
                    .sortedByDescending { it.createdAt }
                val updatedShift = mergeShiftStatsFallback(shift, initialShift, mergedTxs)

                _uiState.update { curr ->
                    val updatedStack = curr.overlayStack.map { ov ->
                        if (ov is PosOverlay.ShiftDetailModal && ov.shift.id == shift.id) {
                            PosOverlay.ShiftDetailModal(updatedShift)
                        } else {
                            ov
                        }
                    }
                    curr.copy(
                        selectedShiftTransactions = mergedTxs,
                        isLoadingShiftTransactions = false,
                        overlayStack = updatedStack,
                        shifts = curr.shifts.map { s -> if (s.id == updatedShift.id) updatedShift else s }
                    )
                }
            } catch (_: Throwable) {
                _uiState.update { it.copy(isLoadingShiftTransactions = false) }
            }
        }
    }

    private fun txMatchesShift(tx: Transaction, shift: Shift): Boolean {
        val txShiftId = tx.shiftId.trim()
        val sId = shift.id.trim()
        val sClientId = shift.clientId.orEmpty().trim()
        if (txShiftId.isNotBlank()) {
            if (sId.isNotBlank() && txShiftId == sId) return true
            if (sClientId.isNotBlank() && (txShiftId == sClientId || txShiftId == "SHIFT-$sClientId")) return true
            return false
        }
        val openedMs = FormatUtils.parseTimestampMillis(shift.openedAt)
        val txMs = FormatUtils.parseTimestampMillis(tx.createdAt)
        if (openedMs <= 0L || txMs <= 0L || txMs < openedMs) return false
        val closedMs = FormatUtils.parseTimestampMillis(shift.closedAt)
        if (closedMs > 0L && txMs > closedMs) return false
        return shift.cashierName.isBlank() || tx.cashierName.equals(shift.cashierName, ignoreCase = true)
    }

    private fun mergeShiftStatsFallback(
        target: Shift,
        previous: Shift,
        knownTxs: List<Transaction>
    ): Shift {
        val matchingCompleted = knownTxs.filter {
            txMatchesShift(it, target) && it.status.equals("COMPLETED", ignoreCase = true)
        }
        val txCountFromLogs = matchingCompleted.size
        val cashFromLogs = matchingCompleted
            .filter { it.paymentMethod.equals("TUNAI", ignoreCase = true) }
            .sumOf { it.grandTotal }
        val nonCashFromLogs = matchingCompleted
            .filterNot { it.paymentMethod.equals("TUNAI", ignoreCase = true) }
            .sumOf { it.grandTotal }
        val totalFromLogs = cashFromLogs + nonCashFromLogs

        val resolvedCount = when {
            target.transactionCount > 0 -> target.transactionCount
            txCountFromLogs > 0 -> txCountFromLogs
            else -> previous.transactionCount
        }
        val resolvedCash = when {
            target.cashSales > 0.0 -> target.cashSales
            cashFromLogs > 0.0 -> cashFromLogs
            previous.cashSales > 0.0 -> previous.cashSales
            target.expectedCash > target.openingCash -> target.expectedCash - target.openingCash
            else -> 0.0
        }
        val resolvedTotal = when {
            target.totalSales > 0.0 -> target.totalSales
            totalFromLogs > 0.0 -> totalFromLogs
            else -> previous.totalSales
        }
        val resolvedNonCash = when {
            target.nonCashSales > 0.0 -> target.nonCashSales
            nonCashFromLogs > 0.0 -> nonCashFromLogs
            previous.nonCashSales > 0.0 -> previous.nonCashSales
            resolvedTotal > resolvedCash -> (resolvedTotal - resolvedCash).coerceAtLeast(0.0)
            else -> 0.0
        }
        val resolvedExpected = if (target.expectedCash > 0.0) {
            target.expectedCash
        } else {
            target.openingCash + resolvedCash
        }
        return target.copy(
            cashierName = target.cashierName.ifBlank { previous.cashierName },
            transactionCount = resolvedCount,
            totalSales = resolvedTotal,
            cashSales = resolvedCash,
            nonCashSales = resolvedNonCash,
            expectedCash = resolvedExpected
        )
    }

    // ==================== TRANSACTIONS ====================

    fun updateTxFilters(
        keyword: String = _uiState.value.txSearchQuery,
        status: String = _uiState.value.txStatusFilter,
        dateFilter: DateRangeFilter = _uiState.value.txDateFilter,
        customFrom: String = _uiState.value.txCustomFrom,
        customTo: String = _uiState.value.txCustomTo
    ) {
        _uiState.update {
            it.copy(
                txSearchQuery = keyword,
                txStatusFilter = status,
                txDateFilter = dateFilter,
                txCustomFrom = customFrom,
                txCustomTo = customTo
            )
        }
        loadTransactions(reset = true)
    }

    fun loadTransactions(reset: Boolean, isRefresh: Boolean = false) {
        val state = _uiState.value
        val offset = if (reset) 0 else state.transactions.size
        val (dateFrom, dateTo) = resolveDateRange(state.txDateFilter, state.txCustomFrom, state.txCustomTo)

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoadingTransactions = reset && !isRefresh && it.transactions.isEmpty(),
                    isRefreshingTransactions = isRefresh
                )
            }
            try {
                val res = repository.getTransactions(
                    limit = 30,
                    offset = offset,
                    keyword = state.txSearchQuery,
                    status = state.txStatusFilter,
                    dateFrom = dateFrom,
                    dateTo = dateTo,
                    branchFilterId = state.effectiveReportBranchId,
                    isOnline = state.isOnline
                )
                _uiState.update { curr ->
                    val existingById = (curr.transactions + localStore.getCachedTransactions())
                        .distinctBy { it.clientId ?: it.id }
                    val mergedRemote = mergePointSnapshots(res.items, existingById)
                    val pending = if (reset) curr.transactions.filter { it.isPendingSync } else emptyList()
                    val merged = if (reset) {
                        (pending + mergedRemote).distinctBy { it.clientId ?: it.id }
                    } else {
                        (curr.transactions + mergedRemote).distinctBy { it.clientId ?: it.id }
                    }
                    curr.copy(
                        transactions = merged,
                        txHasMore = res.hasMore,
                        isLoadingTransactions = false,
                        isRefreshingTransactions = false
                    )
                }
            } catch (e: ApiException) {
                _uiState.update {
                    it.copy(isLoadingTransactions = false, isRefreshingTransactions = false)
                }
                if (!e.isNetworkError && e.code != "AUTH") showToast(e.message, ToastType.ERROR)
            }
        }
    }

    private fun mergePointSnapshots(
        remote: List<Transaction>,
        known: List<Transaction>
    ): List<Transaction> {
        if (known.isEmpty()) return remote
        val byId = known.filter { it.hasCustomerPoints() }.associateBy { it.id }
        val byClientId = known.filter { it.hasCustomerPoints() && !it.clientId.isNullOrBlank() }
            .associateBy { it.clientId!! }
        return remote.map { tx ->
            if (tx.hasCustomerPoints()) tx
            else {
                val snap = byId[tx.id] ?: tx.clientId?.let { byClientId[it] }
                if (snap != null) {
                    val manualDisc = if (snap.redeemDiscountAmount > 0.0 && tx.redeemDiscountAmount == 0.0) {
                        (tx.discountAmount - snap.redeemDiscountAmount).coerceAtLeast(0.0)
                    } else tx.discountAmount
                    tx.copy(
                        discountAmount = manualDisc,
                        redeemDiscountAmount = if (tx.redeemDiscountAmount > 0.0) tx.redeemDiscountAmount else snap.redeemDiscountAmount,
                        customerPointsBefore = snap.customerPointsBefore,
                        customerPointsRedeemed = snap.customerPointsRedeemed,
                        customerPointsEarned = snap.customerPointsEarned,
                        customerPointsAfter = snap.customerPointsAfter
                    )
                } else tx
            }
        }
    }

    fun voidTransaction(tx: Transaction, reason: String) {
        if (reason.isBlank()) {
            showToast("Alasan pembatalan wajib diisi.", ToastType.WARNING)
            return
        }
        val snapshot = _uiState.value.transactions
        viewModelScope.launch {
            _uiState.update { curr ->
                curr.copy(
                    isSubmittingAction = true,
                    transactions = curr.transactions.map {
                        if (it.id == tx.id) it.copy(status = "VOID", voidReason = reason) else it
                    }
                )
            }
            try {
                val rawUpdatedTx = repository.voidTransaction(tx.id, reason, isOnline = _uiState.value.isOnline)
                val updatedTx = if (!rawUpdatedTx.hasCustomerPoints() && tx.hasCustomerPoints()) {
                    rawUpdatedTx.copy(
                        discountAmount = tx.discountAmount,
                        redeemDiscountAmount = tx.redeemDiscountAmount,
                        customerPointsBefore = tx.customerPointsBefore,
                        customerPointsRedeemed = tx.customerPointsRedeemed,
                        customerPointsEarned = tx.customerPointsEarned,
                        customerPointsAfter = tx.customerPointsAfter
                    )
                } else rawUpdatedTx
                _uiState.update { curr ->
                    curr.copy(
                        isSubmittingAction = false,
                        transactions = curr.transactions.map { if (it.id == updatedTx.id) updatedTx else it }
                    )
                }
                popOverlay()
                replaceTopOverlay(PosOverlay.TransactionDetailSheet(updatedTx))
                showToast("Transaksi berhasil di-VOID.", ToastType.SUCCESS)
                loadPosProducts(reset = true)
                loadActiveShift()
                loadCustomers(reset = true)
            } catch (e: ApiException) {
                _uiState.update { it.copy(isSubmittingAction = false, transactions = snapshot) }
                showToast(e.message, ToastType.ERROR)
            }
        }
    }

    // ==================== PRODUCTS & STOCK ====================

    fun selectCatalogSubTab(index: Int) {
        _uiState.update { it.copy(catalogSubTab = index) }
        when (index) {
            1 -> loadStockLogs(reset = true)
            2 -> loadSuppliersData()
        }
    }

    fun updateCatalogFilters(
        keyword: String = _uiState.value.catalogSearchQuery,
        category: String = _uiState.value.catalogCategory,
        lowStockOnly: Boolean = _uiState.value.catalogLowStockOnly
    ) {
        _uiState.update {
            it.copy(
                catalogSearchQuery = keyword,
                catalogCategory = category,
                catalogLowStockOnly = lowStockOnly
            )
        }
        loadCatalogProducts(reset = true)
    }

    fun loadCatalogProducts(reset: Boolean, isRefresh: Boolean = false) {
        val state = _uiState.value
        val offset = if (reset) 0 else state.catalogProducts.size
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoadingCatalog = reset && !isRefresh && it.catalogProducts.isEmpty(),
                    isRefreshingCatalog = isRefresh
                )
            }
            try {
                val res = repository.getProducts(
                    limit = 40,
                    offset = offset,
                    keyword = state.catalogSearchQuery,
                    category = state.catalogCategory,
                    lowStockOnly = state.catalogLowStockOnly,
                    isOnline = state.isOnline
                )
                _uiState.update { curr ->
                    val merged = if (reset) res.items else (curr.catalogProducts + res.items).distinctBy { it.id }
                    val cats = if (res.categories.isNotEmpty()) res.categories else curr.posCategories
                    curr.copy(
                        catalogProducts = merged,
                        posCategories = cats,
                        catalogHasMore = res.hasMore,
                        isLoadingCatalog = false,
                        isRefreshingCatalog = false
                    )
                }
            } catch (e: ApiException) {
                val fallback = filterLocalProducts(
                    state.catalogSearchQuery,
                    state.catalogCategory,
                    state.catalogLowStockOnly
                )
                _uiState.update {
                    it.copy(
                        catalogProducts = if (reset && fallback.isNotEmpty()) fallback else it.catalogProducts,
                        isLoadingCatalog = false,
                        isRefreshingCatalog = false
                    )
                }
                if (!e.isNetworkError && e.code != "AUTH") showToast(e.message, ToastType.ERROR)
            }
        }
    }

    fun saveProduct(
        id: String,
        sku: String,
        name: String,
        category: String,
        costPrice: Double,
        sellPrice: Double,
        stock: Int,
        minStock: Int,
        unit: String,
        isActive: Boolean,
        additionalUnits: List<ProductUnitOption> = emptyList(),
        wholesaleTiers: List<WholesaleTier> = emptyList(),
        isBkl: Boolean = false,
        minorQty: Int = 1
    ) {
        if (name.isBlank() || sellPrice <= 0.0) {
            showToast("Nama produk dan harga jual wajib valid.", ToastType.WARNING)
            return
        }
        val prevCatalog = _uiState.value.catalogProducts
        val prevPos = _uiState.value.posProducts
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmittingAction = true) }
            try {
                val saved = repository.saveProduct(
                    id = id,
                    sku = sku,
                    name = name,
                    category = category,
                    costPrice = costPrice,
                    sellPrice = sellPrice,
                    stock = stock,
                    minStock = minStock,
                    unit = unit,
                    isActive = isActive,
                    additionalUnits = additionalUnits,
                    wholesaleTiers = wholesaleTiers,
                    isBkl = isBkl,
                    minorQty = minorQty,
                    isOnline = _uiState.value.isOnline
                )
                _uiState.update { curr ->
                    val nextCatalog = if (id.isBlank()) listOf(saved) + curr.catalogProducts
                    else curr.catalogProducts.map { if (it.id == saved.id) saved else it }
                    val nextPos = if (id.isBlank()) listOf(saved) + curr.posProducts
                    else curr.posProducts.map { if (it.id == saved.id) saved else it }
                    curr.copy(
                        isSubmittingAction = false,
                        catalogProducts = nextCatalog,
                        posProducts = nextPos
                    )
                }
                popOverlay()
                showToast("Produk berhasil disimpan.", ToastType.SUCCESS)
                loadCatalogProducts(reset = true)
            } catch (e: ApiException) {
                _uiState.update {
                    it.copy(isSubmittingAction = false, catalogProducts = prevCatalog, posProducts = prevPos)
                }
                showToast(e.message, ToastType.ERROR)
            }
        }
    }

    fun deleteProduct(product: Product) {
        val prevCatalog = _uiState.value.catalogProducts
        val prevPos = _uiState.value.posProducts
        viewModelScope.launch {
            _uiState.update { curr ->
                curr.copy(
                    isSubmittingAction = true,
                    catalogProducts = curr.catalogProducts.filterNot { it.id == product.id },
                    posProducts = curr.posProducts.filterNot { it.id == product.id }
                )
            }
            try {
                repository.deleteProduct(product.id, isOnline = _uiState.value.isOnline)
                _uiState.update { it.copy(isSubmittingAction = false) }
                popOverlay()
                showToast("Produk dihapus.", ToastType.SUCCESS)
            } catch (e: ApiException) {
                _uiState.update {
                    it.copy(isSubmittingAction = false, catalogProducts = prevCatalog, posProducts = prevPos)
                }
                showToast(e.message, ToastType.ERROR)
            }
        }
    }

    fun adjustStock(product: Product, type: String, qtyChange: Int, notes: String) {
        if (qtyChange == 0 && type != "OPNAME") {
            showToast("Jumlah perubahan stok tidak boleh 0.", ToastType.WARNING)
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmittingAction = true) }
            try {
                val (updatedProduct, log) = repository.adjustStock(
                    product.id, type, qtyChange, notes, isOnline = _uiState.value.isOnline
                )
                _uiState.update { curr ->
                    val nextCatalog = if (updatedProduct != null) {
                        curr.catalogProducts.map { if (it.id == updatedProduct.id) updatedProduct else it }
                    } else curr.catalogProducts
                    val nextPos = if (updatedProduct != null) {
                        curr.posProducts.map { if (it.id == updatedProduct.id) updatedProduct else it }
                    } else curr.posProducts
                    val nextLogs = if (log != null) listOf(log) + curr.stockLogs else curr.stockLogs
                    val nextReportOpnameLogs = if (log != null && type.equals("OPNAME", ignoreCase = true)) {
                        (listOf(log) + curr.reportOpnameLogs).distinctBy { it.id }
                    } else curr.reportOpnameLogs
                    curr.copy(
                        isSubmittingAction = false,
                        catalogProducts = nextCatalog,
                        posProducts = nextPos,
                        stockLogs = nextLogs,
                        reportOpnameLogs = nextReportOpnameLogs
                    )
                }
                popOverlay()
                showToast("Stok berhasil disesuaikan.", ToastType.SUCCESS)
                if (type.equals("OPNAME", ignoreCase = true)) {
                    loadReportOpnameLogs()
                }
            } catch (e: ApiException) {
                _uiState.update { it.copy(isSubmittingAction = false) }
                showToast(e.message, ToastType.ERROR)
            }
        }
    }

    fun updateStockLogsSearch(query: String) {
        _uiState.update { it.copy(stockLogsSearchQuery = query) }
    }

    fun selectStockLogsViewMode(mode: Int) {
        val prevMode = _uiState.value.stockLogsViewMode
        if (prevMode == mode) return
        _uiState.update { it.copy(stockLogsViewMode = mode) }
        if (_uiState.value.stockLogsDateFilter != StockDateFilter.ALL) {
            loadStockLogs(reset = true)
        }
    }

    fun selectStockLogsTypeFilter(typeFilter: String) {
        _uiState.update { it.copy(stockLogsTypeFilter = typeFilter) }
    }

    fun updateStockLogsDateFilter(
        filter: StockDateFilter,
        customFrom: String = _uiState.value.stockLogsCustomFrom,
        customTo: String = _uiState.value.stockLogsCustomTo
    ) {
        _uiState.update {
            it.copy(
                stockLogsDateFilter = filter,
                stockLogsCustomFrom = customFrom,
                stockLogsCustomTo = customTo
            )
        }
        loadStockLogs(reset = true)
    }

    fun onStockLogsBarcodeScanned(code: String) {
        val clean = code.trim()
        if (clean.isBlank()) return
        popOverlay()
        val match = (_uiState.value.catalogProducts + _uiState.value.posProducts + localStore.getCachedProducts())
            .firstOrNull { it.matchesBarcode(clean) }
        val searchKey = match?.sku?.ifBlank { clean } ?: clean
        _uiState.update { it.copy(stockLogsSearchQuery = searchKey) }
        if (match != null) {
            showToast("Menampilkan mutasi: ${match.name}", ToastType.SUCCESS)
        } else {
            showToast("Mencari SKU \"$clean\" di mutasi stok", ToastType.INFO)
        }
    }

    fun loadStockLogs(reset: Boolean, typeFilter: String = _uiState.value.stockLogsTypeFilter) {
        _uiState.update { it.copy(stockLogsTypeFilter = typeFilter) }
        val state = _uiState.value
        val offset = if (reset) 0 else state.stockLogs.size
        val (dateFrom, dateTo) = if (state.stockLogsViewMode == 0) {
            resolveStockDateRange(
                state.stockLogsDateFilter,
                state.stockLogsCustomFrom,
                state.stockLogsCustomTo
            )
        } else {
            "" to ""
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingStockLogs = reset && it.stockLogs.isEmpty()) }
            try {
                // Fetch all movement types (up to 250 per page) so daily summary rows compute
                // Saldo Awal, Sale, In, Out, Opname, and Saldo Akhir accurately without missing types.
                val res = repository.getStockLogs(
                    limit = 250,
                    offset = offset,
                    type = "",
                    dateFrom = dateFrom,
                    dateTo = dateTo,
                    branchFilterId = state.activeBranchId,
                    isOnline = state.isOnline
                )
                _uiState.update { curr ->
                    val merged = if (reset) res.items else (curr.stockLogs + res.items).distinctBy { it.id }
                    curr.copy(
                        stockLogs = merged,
                        stockLogsHasMore = res.hasMore,
                        isLoadingStockLogs = false
                    )
                }
            } catch (e: ApiException) {
                _uiState.update { it.copy(isLoadingStockLogs = false) }
                if (!e.isNetworkError && e.code != "AUTH") showToast(e.message, ToastType.ERROR)
            }
        }
    }

    // ==================== SUPPLIERS & PURCHASE INVOICES ====================

    fun updateSupplierSearch(query: String) {
        _uiState.update { it.copy(supplierSearchQuery = query) }
    }

    fun updateSupplierInvoiceFilter(filter: String) {
        _uiState.update { it.copy(supplierInvoiceFilter = filter) }
    }

    fun selectSupplierSubView(mode: Int) {
        _uiState.update { it.copy(supplierSubView = mode) }
        val curr = _uiState.value
        if ((mode == 1 && curr.supplierInvoices.isEmpty()) ||
            (mode == 2 && curr.supplierReturns.isEmpty())
        ) {
            loadSuppliersData()
        }
    }

    fun loadSuppliersData(isRefresh: Boolean = false) {
        val state = _uiState.value
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoadingSuppliers = isRefresh || it.suppliers.isEmpty(),
                    isLoadingSupplierInvoices = isRefresh || it.supplierInvoices.isEmpty(),
                    isLoadingSupplierReturns = isRefresh || it.supplierReturns.isEmpty()
                )
            }
            try {
                val catalogDeferred = runCatching {
                    repository.getProducts(limit = 500, offset = 0, isOnline = state.isOnline).items
                }.getOrNull()
                val fallbackProducts = (state.posProducts + state.catalogProducts + localStore.getCachedProducts())
                    .distinctBy { it.id }
                val masterProducts = if (!catalogDeferred.isNullOrEmpty()) catalogDeferred else fallbackProducts

                val suppliersList = repository.getSuppliers(isOnline = state.isOnline)
                val invoicesList = repository.getSupplierInvoices(isOnline = state.isOnline)
                val returnsList = runCatching {
                    repository.getSupplierReturns(isOnline = state.isOnline)
                }.getOrElse { emptyList() }
                val debtPaymentsList = runCatching {
                    repository.getSupplierDebtPayments(isOnline = state.isOnline)
                }.getOrElse { emptyList() }

                _uiState.update { curr ->
                    curr.copy(
                        suppliers = suppliersList,
                        supplierInvoices = invoicesList,
                        supplierDebtPayments = debtPaymentsList,
                        supplierReturns = returnsList,
                        supplierCatalogProducts = masterProducts,
                        isLoadingSuppliers = false,
                        isLoadingSupplierInvoices = false,
                        isLoadingSupplierReturns = false
                    )
                }
            } catch (e: ApiException) {
                _uiState.update {
                    it.copy(
                        isLoadingSuppliers = false,
                        isLoadingSupplierInvoices = false,
                        isLoadingSupplierReturns = false
                    )
                }
                if (!e.isNetworkError && e.code != "AUTH") showToast(e.message, ToastType.ERROR)
            }
        }
    }

    fun saveSupplier(
        id: String,
        name: String,
        phone: String,
        address: String,
        notes: String,
        productIds: List<String>,
        minOrderAmount: Double = 0.0,
        minOrderQty: Int = 0,
        leadTimeDays: Int = 2,
        isActive: Boolean
    ) {
        if (name.isBlank()) {
            showToast("Nama supplier wajib diisi.", ToastType.WARNING)
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmittingAction = true) }
            try {
                val saved = repository.saveSupplier(
                    id = id,
                    name = name,
                    phone = phone,
                    address = address,
                    notes = notes,
                    productIds = productIds,
                    minOrderAmount = minOrderAmount,
                    minOrderQty = minOrderQty,
                    leadTimeDays = leadTimeDays,
                    isActive = isActive,
                    isOnline = _uiState.value.isOnline
                )
                _uiState.update { curr ->
                    val next = (curr.suppliers.filterNot { it.id == saved.id } + saved)
                        .sortedBy { it.name.lowercase() }
                    curr.copy(
                        isSubmittingAction = false,
                        suppliers = next
                    )
                }
                popOverlay()
                showToast("Supplier berhasil disimpan.", ToastType.SUCCESS)
            } catch (e: ApiException) {
                _uiState.update { it.copy(isSubmittingAction = false) }
                showToast(e.message, ToastType.ERROR)
            }
        }
    }

    fun updateSupplierProducts(supplierId: String, productIds: List<String>) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmittingAction = true) }
            try {
                val updated = repository.updateSupplierProducts(
                    supplierId = supplierId,
                    productIds = productIds,
                    isOnline = _uiState.value.isOnline
                )
                _uiState.update { curr ->
                    curr.copy(
                        isSubmittingAction = false,
                        suppliers = curr.suppliers.map { if (it.id == updated.id) updated else it }
                    )
                }
                popOverlay()
                showToast("Daftar SKU supplier \"${updated.name}\" diperbarui.", ToastType.SUCCESS)
            } catch (e: ApiException) {
                _uiState.update { it.copy(isSubmittingAction = false) }
                showToast(e.message, ToastType.ERROR)
            }
        }
    }

    fun deleteSupplier(supplier: Supplier) {
        val prev = _uiState.value.suppliers
        viewModelScope.launch {
            _uiState.update { curr ->
                curr.copy(
                    isSubmittingAction = true,
                    suppliers = curr.suppliers.filterNot { it.id == supplier.id }
                )
            }
            try {
                repository.deleteSupplier(supplier.id, isOnline = _uiState.value.isOnline)
                _uiState.update { it.copy(isSubmittingAction = false) }
                popOverlay()
                showToast("Supplier \"${supplier.name}\" dihapus.", ToastType.SUCCESS)
            } catch (e: ApiException) {
                _uiState.update { it.copy(isSubmittingAction = false, suppliers = prev) }
                showToast(e.message, ToastType.ERROR)
            }
        }
    }

    fun receiveSupplierInvoice(
        supplierId: String,
        invoiceNumber: String,
        invoiceDate: String,
        notes: String,
        items: List<SupplierInvoiceItemInput>,
        recordAsExpense: Boolean,
        paymentStatus: String = "PAID",
        paidAmount: Double = 0.0,
        dueDate: String = ""
    ) {
        val state = _uiState.value
        if (supplierId.isBlank()) {
            showToast("Pilih supplier terlebih dahulu.", ToastType.WARNING)
            return
        }
        if (invoiceNumber.isBlank()) {
            showToast("Nomor faktur wajib diisi.", ToastType.WARNING)
            return
        }
        if (items.none { it.qty > 0 }) {
            showToast("Isi minimal 1 barang dengan Qty Masuk > 0.", ToastType.WARNING)
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmittingAction = true) }
            try {
                val res = repository.receiveSupplierInvoice(
                    supplierId = supplierId,
                    invoiceNumber = invoiceNumber,
                    invoiceDate = invoiceDate,
                    notes = notes,
                    items = items,
                    recordAsExpense = recordAsExpense,
                    paymentStatusInput = paymentStatus,
                    paidAmountInput = paidAmount,
                    dueDate = dueDate,
                    isOnline = state.isOnline
                )
                val updatedById = res.updatedProducts.associateBy { it.id }
                _uiState.update { curr ->
                    val nextPos = curr.posProducts.map { updatedById[it.id] ?: it }
                    val nextCatalog = curr.catalogProducts.map { updatedById[it.id] ?: it }
                    val nextSupplierCatalog = if (curr.supplierCatalogProducts.isNotEmpty()) {
                        curr.supplierCatalogProducts.map { updatedById[it.id] ?: it }
                    } else {
                        res.updatedProducts
                    }
                    val nextLogs = (res.newStockLogs + curr.stockLogs).distinctBy { it.id }
                    val nextInvoices = (listOf(res.invoice) + curr.supplierInvoices).distinctBy { it.id }
                    val nextExpenses = if (res.createdExpense != null) {
                        (listOf(res.createdExpense) + curr.expenses).distinctBy { it.id }
                    } else {
                        curr.expenses
                    }
                    curr.copy(
                        isSubmittingAction = false,
                        posProducts = nextPos,
                        catalogProducts = nextCatalog,
                        supplierCatalogProducts = nextSupplierCatalog,
                        stockLogs = nextLogs,
                        supplierInvoices = nextInvoices,
                        expenses = nextExpenses
                    )
                }
                popOverlay()
                val msg = when {
                    !res.invoice.isPaid -> "Faktur Tempo ${res.invoice.invoiceNumber} disimpan (Sisa Hutang ${FormatUtils.formatRupiah(res.invoice.remainingDebt)})."
                    res.createdExpense != null -> "Faktur ${res.invoice.invoiceNumber} disimpan, stok & HPP diperbarui, serta dicatat ke Arus Kas Modal Stok."
                    else -> "Faktur ${res.invoice.invoiceNumber} disimpan, stok & HPP diperbarui."
                }
                showToast(msg, ToastType.SUCCESS)
                val sup = _uiState.value.suppliers.firstOrNull { it.id == res.invoice.supplierId }
                pushOverlay(
                    PosOverlay.DocumentPrintPromptModal(
                        heading = "Cetak Faktur Receipt Pembelian",
                        subtitle = msg,
                        targets = listOf(com.example.util.DocumentPrintTarget.SupplierInvoiceDoc(res.invoice, sup))
                    )
                )
            } catch (e: ApiException) {
                _uiState.update { it.copy(isSubmittingAction = false) }
                showToast(e.message, ToastType.ERROR)
            }
        }
    }

    fun paySupplierDebt(
        invoiceId: String,
        amount: Double,
        paymentDate: String,
        paymentMethod: String,
        notes: String,
        recordAsExpense: Boolean
    ) {
        val state = _uiState.value
        if (amount <= 0.0) {
            showToast("Nominal pembayaran harus lebih dari Rp 0.", ToastType.WARNING)
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmittingAction = true) }
            try {
                val res = repository.paySupplierInvoiceDebt(
                    invoiceId = invoiceId,
                    amount = amount,
                    paymentDate = paymentDate,
                    paymentMethod = paymentMethod,
                    notes = notes,
                    recordAsExpense = recordAsExpense,
                    isOnline = state.isOnline
                )
                _uiState.update { curr ->
                    val nextInvoices = curr.supplierInvoices.map {
                        if (it.id == res.updatedInvoice.id) res.updatedInvoice else it
                    }
                    val nextPayments = (listOf(res.payment) + curr.supplierDebtPayments).distinctBy { it.id }
                    val nextExpenses = if (res.createdExpense != null) {
                        (listOf(res.createdExpense) + curr.expenses).distinctBy { it.id }
                    } else curr.expenses
                    val nextOverlays = curr.overlayStack.map { ov ->
                        if (ov is PosOverlay.SupplierInvoiceDetailModal && ov.invoice.id == res.updatedInvoice.id) {
                            PosOverlay.SupplierInvoiceDetailModal(res.updatedInvoice)
                        } else ov
                    }
                    curr.copy(
                        isSubmittingAction = false,
                        supplierInvoices = nextInvoices,
                        supplierDebtPayments = nextPayments,
                        expenses = nextExpenses,
                        overlayStack = nextOverlays
                    )
                }
                popOverlay()
                val msg = if (res.updatedInvoice.isPaid) {
                    "Faktur ${res.updatedInvoice.invoiceNumber} berhasil dilunasi!"
                } else {
                    "Cicilan ${FormatUtils.formatRupiah(res.payment.amount)} disimpan (Sisa ${FormatUtils.formatRupiah(res.updatedInvoice.remainingDebt)})."
                }
                showToast(msg, ToastType.SUCCESS)
            } catch (e: ApiException) {
                _uiState.update { it.copy(isSubmittingAction = false) }
                showToast(e.message, ToastType.ERROR)
            }
        }
    }

    fun createSupplierReturn(
        supplierId: String,
        invoiceId: String,
        returnDate: String,
        reason: String,
        notes: String,
        items: List<SupplierReturnItemInput>,
        recordAsExpenseRefund: Boolean,
        reduceInvoiceDebt: Boolean = false
    ) {
        val state = _uiState.value
        if (supplierId.isBlank()) {
            showToast("Pilih supplier terlebih dahulu.", ToastType.WARNING)
            return
        }
        if (reason.isBlank()) {
            showToast("Alasan retur wajib diisi.", ToastType.WARNING)
            return
        }
        if (items.none { it.qty > 0 }) {
            showToast("Isi minimal 1 barang dengan Qty Retur > 0.", ToastType.WARNING)
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmittingAction = true) }
            try {
                val res = repository.createSupplierReturn(
                    supplierId = supplierId,
                    invoiceId = invoiceId,
                    returnDate = returnDate,
                    reason = reason,
                    notes = notes,
                    items = items,
                    recordAsExpenseRefund = recordAsExpenseRefund,
                    reduceInvoiceDebt = reduceInvoiceDebt,
                    isOnline = state.isOnline
                )
                val updatedById = res.updatedProducts.associateBy { it.id }
                _uiState.update { curr ->
                    val nextPos = curr.posProducts.map { updatedById[it.id] ?: it }
                    val nextCatalog = curr.catalogProducts.map { updatedById[it.id] ?: it }
                    val nextSupplierCatalog = if (curr.supplierCatalogProducts.isNotEmpty()) {
                        curr.supplierCatalogProducts.map { updatedById[it.id] ?: it }
                    } else {
                        res.updatedProducts
                    }
                    val nextLogs = (res.newStockLogs + curr.stockLogs).distinctBy { it.id }
                    val nextReturns = (listOf(res.supplierReturn) + curr.supplierReturns).distinctBy { it.id }
                    val nextExpenses = if (res.createdExpense != null) {
                        (listOf(res.createdExpense) + curr.expenses).distinctBy { it.id }
                    } else {
                        curr.expenses
                    }
                    val nextInvoices = if (res.updatedInvoice != null) {
                        curr.supplierInvoices.map {
                            if (it.id == res.updatedInvoice.id) res.updatedInvoice else it
                        }
                    } else curr.supplierInvoices
                    val nextOverlays = if (res.updatedInvoice != null) {
                        curr.overlayStack.map { ov ->
                            if (ov is PosOverlay.SupplierInvoiceDetailModal && ov.invoice.id == res.updatedInvoice.id) {
                                PosOverlay.SupplierInvoiceDetailModal(res.updatedInvoice)
                            } else ov
                        }
                    } else curr.overlayStack
                    curr.copy(
                        isSubmittingAction = false,
                        posProducts = nextPos,
                        catalogProducts = nextCatalog,
                        supplierCatalogProducts = nextSupplierCatalog,
                        stockLogs = nextLogs,
                        supplierInvoices = nextInvoices,
                        supplierReturns = nextReturns,
                        expenses = nextExpenses,
                        overlayStack = nextOverlays
                    )
                }
                popOverlay()
                val msg = when {
                    res.supplierReturn.debtDeductionAmount > 0.0 ->
                        "Retur ${res.supplierReturn.returnNumber} disimpan & memotong hutang sebesar ${FormatUtils.formatRupiah(res.supplierReturn.debtDeductionAmount)}."
                    res.createdExpense != null ->
                        "Retur ${res.supplierReturn.returnNumber} disimpan, stok dikurangi & refund dicatat."
                    else ->
                        "Retur ${res.supplierReturn.returnNumber} disimpan & stok dikurangi."
                }
                showToast(msg, ToastType.SUCCESS)
                val sup = _uiState.value.suppliers.firstOrNull { it.id == res.supplierReturn.supplierId }
                pushOverlay(
                    PosOverlay.DocumentPrintPromptModal(
                        heading = "Cetak Bukti Retur Supplier",
                        subtitle = msg,
                        targets = listOf(com.example.util.DocumentPrintTarget.SupplierReturnDoc(res.supplierReturn, sup))
                    )
                )
            } catch (e: ApiException) {
                _uiState.update { it.copy(isSubmittingAction = false) }
                showToast(e.message, ToastType.ERROR)
            }
        }
    }

    // ==================== IMPORT EXCEL / CSV (PRODUK + SUPPLIER) ====================

    fun clearImportPreview() {
        _uiState.update { it.copy(importPreview = null) }
    }

    fun prepareImportPreview(context: Context, productUri: Uri?, supplierUri: Uri?) {
        if (productUri == null && supplierUri == null) {
            _uiState.update { it.copy(importPreview = null) }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmittingAction = true) }
            try {
                val state = _uiState.value
                val knownProducts = withContext(Dispatchers.IO) {
                    runCatching { repository.getProducts(limit = 3000, offset = 0, isOnline = state.isOnline).items }
                        .getOrElse { (state.catalogProducts + state.posProducts + localStore.getCachedProducts()).distinctBy { it.id } }
                }
                val knownSuppliers = withContext(Dispatchers.IO) {
                    runCatching { repository.getSuppliers(isOnline = state.isOnline) }
                        .getOrElse { state.suppliers }
                }
                val preview = withContext(Dispatchers.IO) {
                    ProductSupplierImporter.parseUriAndBuildPreview(
                        context = context,
                        productUri = productUri,
                        supplierUri = supplierUri,
                        existingProducts = knownProducts,
                        existingSuppliers = knownSuppliers
                    )
                }
                _uiState.update {
                    it.copy(
                        isSubmittingAction = false,
                        importPreview = preview,
                        suppliers = if (knownSuppliers.isNotEmpty()) knownSuppliers else it.suppliers
                    )
                }
            } catch (e: Throwable) {
                _uiState.update { it.copy(isSubmittingAction = false, importPreview = null) }
                showToast(e.message ?: "Gagal membaca file impor.", ToastType.ERROR)
            }
        }
    }

    fun executeCatalogImport(duplicateMode: ImportDuplicateMode) {
        val state = _uiState.value
        val preview = state.importPreview
        if (preview == null || (preview.products.isEmpty() && preview.suppliers.isEmpty())) {
            showToast("Pilih file Excel/CSV yang valid terlebih dahulu.", ToastType.WARNING)
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmittingAction = true) }
            try {
                val res = withContext(Dispatchers.IO) {
                    repository.importProductsAndSuppliers(
                        productPayloads = preview.products,
                        supplierPayloads = preview.suppliers,
                        duplicateMode = duplicateMode,
                        isOnline = state.isOnline
                    )
                }
                _uiState.update { it.copy(isSubmittingAction = false, importPreview = null) }
                popOverlay()
                val msg = buildString {
                    append("Impor selesai: ")
                    append("${res.createdProducts} produk baru")
                    if (res.updatedProducts > 0) append(", ${res.updatedProducts} produk diperbarui")
                    if (res.createdSuppliers > 0 || res.updatedSuppliers > 0) {
                        append(", ${res.createdSuppliers} supplier baru")
                        if (res.updatedSuppliers > 0) append(" & ${res.updatedSuppliers} supplier di-link")
                    }
                    append(".")
                }
                showToast(msg, ToastType.SUCCESS)
                loadCatalogProducts(reset = true)
                loadPosProducts(reset = true)
                loadSuppliersData(isRefresh = true)
            } catch (e: ApiException) {
                _uiState.update { it.copy(isSubmittingAction = false) }
                showToast(e.message, ToastType.ERROR)
            }
        }
    }

    fun shareImportTemplate(context: Context, kind: String) {
        viewModelScope.launch {
            try {
                val (file, format, title) = withContext(Dispatchers.IO) {
                    when (kind) {
                        "XLSX" -> Triple(
                            ProductSupplierImporter.generateMultiSheetTemplateXlsx(context),
                            ExportFileFormat.EXCEL,
                            "Bagikan Template Excel (.xlsx) Produk & Supplier"
                        )
                        "CSV_PRODUCT" -> Triple(
                            ProductSupplierImporter.generateProductCsvTemplate(context),
                            ExportFileFormat.CSV,
                            "Bagikan Template CSV Produk"
                        )
                        else -> Triple(
                            ProductSupplierImporter.generateSupplierCsvTemplate(context),
                            ExportFileFormat.CSV,
                            "Bagikan Template CSV Supplier"
                        )
                    }
                }
                val shared = ReportExporter.shareExportFile(context, file, format, title)
                if (!shared) {
                    showToast("File template tersimpan di cache: ${file.name}", ToastType.INFO)
                }
            } catch (e: Throwable) {
                showToast(e.message ?: "Gagal membuat template.", ToastType.ERROR)
            }
        }
    }

    // ==================== REPORTS & EXPENSES ====================

    fun updateReportDateFilter(
        filter: DateRangeFilter,
        customFrom: String = _uiState.value.reportCustomFrom,
        customTo: String = _uiState.value.reportCustomTo
    ) {
        _uiState.update {
            it.copy(
                reportDateFilter = filter,
                reportCustomFrom = customFrom,
                reportCustomTo = customTo
            )
        }
        loadDashboardSummary()
        loadReportOpnameLogs()
        loadExpenses(reset = true)
    }

    fun loadDashboardSummary() {
        val state = _uiState.value
        val (dateFrom, dateTo) = resolveDateRange(
            state.reportDateFilter,
            state.reportCustomFrom,
            state.reportCustomTo
        )
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingReports = true) }
            try {
                val summary = repository.getDashboardSummary(
                    dateFrom = dateFrom,
                    dateTo = dateTo,
                    branchFilterId = state.effectiveReportBranchId,
                    isOnline = state.isOnline
                )
                _uiState.update { it.copy(dashboardSummary = summary, isLoadingReports = false) }
            } catch (e: ApiException) {
                _uiState.update { it.copy(isLoadingReports = false) }
                if (!e.isNetworkError && e.code != "AUTH") showToast(e.message, ToastType.ERROR)
            }
        }
    }

    fun loadReportOpnameLogs() {
        val state = _uiState.value
        val (dateFrom, dateTo) = resolveDateRange(
            state.reportDateFilter,
            state.reportCustomFrom,
            state.reportCustomTo
        )
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingReportOpname = true) }
            try {
                if (_uiState.value.catalogProducts.isEmpty() && _uiState.value.posProducts.isEmpty()) {
                    runCatching { repository.getProducts(limit = 200, offset = 0, isOnline = state.isOnline) }.onSuccess { prodRes ->
                        if (prodRes.items.isNotEmpty()) {
                            _uiState.update { curr ->
                                curr.copy(
                                    catalogProducts = prodRes.items,
                                    posProducts = if (curr.posProducts.isEmpty()) prodRes.items else curr.posProducts
                                )
                            }
                        }
                    }
                }
                val collected = mutableListOf<StockLog>()
                var offset = 0
                while (collected.size < 1000) {
                    val res = repository.getStockLogs(
                        limit = 250,
                        offset = offset,
                        type = "OPNAME",
                        dateFrom = dateFrom,
                        dateTo = dateTo,
                        branchFilterId = state.effectiveReportBranchId,
                        isOnline = state.isOnline
                    )
                    collected.addAll(res.items)
                    if (!res.hasMore || res.items.isEmpty()) break
                    offset += res.items.size
                }
                val filtered = collected
                    .distinctBy { it.id }
                    .filter { log ->
                        log.type.uppercase().startsWith("OPNA") &&
                            FormatUtils.toApiDateKey(log.createdAt).let { d ->
                                d.length != 10 || (d >= dateFrom && d <= dateTo)
                            }
                    }
                val knownProductIds = (_uiState.value.catalogProducts + _uiState.value.posProducts)
                    .map { it.id }
                    .toSet()
                val hasMissingProduct = filtered.any { it.productId.isNotBlank() && it.productId !in knownProductIds }
                if (hasMissingProduct) {
                    val allProducts = fetchAllProducts(_uiState.value)
                    if (allProducts.isNotEmpty()) {
                        _uiState.update { curr ->
                            curr.copy(
                                catalogProducts = (allProducts + curr.catalogProducts).distinctBy { it.id }
                            )
                        }
                    }
                }
                _uiState.update {
                    it.copy(reportOpnameLogs = filtered, isLoadingReportOpname = false)
                }
            } catch (_: Throwable) {
                val fallback = (_uiState.value.stockLogs + _uiState.value.reportOpnameLogs)
                    .distinctBy { it.id }
                    .filter { log ->
                        log.type.uppercase().startsWith("OPNA") &&
                            FormatUtils.toApiDateKey(log.createdAt).let { d ->
                                d.length != 10 || (d >= dateFrom && d <= dateTo)
                            }
                    }
                _uiState.update {
                    it.copy(reportOpnameLogs = fallback, isLoadingReportOpname = false)
                }
            }
        }
    }

    fun loadExpenses(reset: Boolean) {
        val state = _uiState.value
        val offset = if (reset) 0 else state.expenses.size
        val (dateFrom, dateTo) = resolveDateRange(
            state.reportDateFilter,
            state.reportCustomFrom,
            state.reportCustomTo
        )
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingExpenses = reset && it.expenses.isEmpty()) }
            try {
                val res = repository.getExpenses(
                    limit = 30,
                    offset = offset,
                    dateFrom = dateFrom,
                    dateTo = dateTo,
                    branchFilterId = state.effectiveReportBranchId,
                    isOnline = state.isOnline
                )
                _uiState.update { curr ->
                    val pending = if (reset) curr.expenses.filter { it.isPendingSync } else emptyList()
                    val merged = if (reset) {
                        (pending + res.items).distinctBy { it.clientId ?: it.id }
                    } else {
                        (curr.expenses + res.items).distinctBy { it.clientId ?: it.id }
                    }
                    curr.copy(
                        expenses = merged,
                        expensesHasMore = res.hasMore,
                        isLoadingExpenses = false
                    )
                }
            } catch (e: ApiException) {
                _uiState.update { it.copy(isLoadingExpenses = false) }
                if (!e.isNetworkError && e.code != "AUTH") showToast(e.message, ToastType.ERROR)
            }
        }
    }

    fun saveExpense(id: String, expenseDate: String, category: String, description: String, amount: Double) {
        if (category.isBlank() || amount <= 0.0) {
            showToast("Kategori dan nominal pengeluaran wajib diisi.", ToastType.WARNING)
            return
        }
        val state = _uiState.value
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmittingAction = true) }
            try {
                val (saved, queued) = repository.saveExpense(
                    id = id,
                    expenseDate = expenseDate.ifBlank { FormatUtils.todayApiDate() },
                    category = category,
                    description = description,
                    amount = amount,
                    isOnline = state.isOnline
                )
                _uiState.update { curr ->
                    val nextList = if (id.isBlank()) listOf(saved) + curr.expenses
                    else curr.expenses.map { if (it.id == saved.id) saved else it }
                    curr.copy(
                        isSubmittingAction = false,
                        expenses = nextList
                    )
                }
                popOverlay()
                showToast(
                    if (queued) "Pengeluaran disimpan secara offline. Akan sinkron saat online." else "Pengeluaran berhasil dicatat.",
                    if (queued) ToastType.WARNING else ToastType.SUCCESS
                )
                if (!queued) loadDashboardSummary()
            } catch (e: ApiException) {
                _uiState.update { it.copy(isSubmittingAction = false) }
                showToast(e.message, ToastType.ERROR)
            }
        }
    }

    fun deleteExpense(expense: Expense) {
        val snapshot = _uiState.value.expenses
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isSubmittingAction = true,
                    expenses = it.expenses.filterNot { e -> e.id == expense.id }
                )
            }
            try {
                repository.deleteExpense(expense.id, isOnline = _uiState.value.isOnline)
                _uiState.update { it.copy(isSubmittingAction = false) }
                popOverlay()
                showToast("Pengeluaran dihapus.", ToastType.SUCCESS)
                loadDashboardSummary()
            } catch (e: ApiException) {
                _uiState.update { it.copy(isSubmittingAction = false, expenses = snapshot) }
                showToast(e.message, ToastType.ERROR)
            }
        }
    }

    // ==================== CUSTOMERS, USERS, SETTINGS ====================

    fun updateCustomerSearch(query: String) {
        _uiState.update { it.copy(customerSearchQuery = query) }
        loadCustomers(reset = true)
    }

    fun loadCustomers(reset: Boolean) {
        val state = _uiState.value
        val offset = if (reset) 0 else state.customers.size
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingCustomers = reset && it.customers.isEmpty()) }
            try {
                val res = repository.getCustomers(
                    limit = 40,
                    offset = offset,
                    keyword = state.customerSearchQuery,
                    isOnline = state.isOnline
                )
                _uiState.update { curr ->
                    val merged = if (reset) res.items else (curr.customers + res.items).distinctBy { it.id }
                    curr.copy(
                        customers = merged,
                        customersHasMore = res.hasMore,
                        isLoadingCustomers = false
                    )
                }
            } catch (e: ApiException) {
                _uiState.update { it.copy(isLoadingCustomers = false) }
                if (!e.isNetworkError && e.code != "AUTH") showToast(e.message, ToastType.ERROR)
            }
        }
    }

    fun saveCustomer(id: String, name: String, phone: String, notes: String, selectForCart: Boolean = false) {
        if (name.isBlank()) {
            showToast("Nama pelanggan wajib diisi.", ToastType.WARNING)
            return
        }
        val state = _uiState.value
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmittingAction = true) }
            try {
                val (saved, queued) = repository.saveCustomer(
                    id = id,
                    name = name,
                    phone = phone,
                    notes = notes,
                    isOnline = state.isOnline
                )
                _uiState.update { curr ->
                    val nextList = if (id.isBlank()) listOf(saved) + curr.customers
                    else curr.customers.map { if (it.id == saved.id) saved else it }
                    curr.copy(
                        isSubmittingAction = false,
                        customers = nextList,
                        selectedCustomer = if (selectForCart) saved else curr.selectedCustomer
                    )
                }
                popOverlay()
                showToast(
                    if (queued) "Pelanggan disimpan secara offline. Akan sinkron saat online." else "Data pelanggan disimpan.",
                    if (queued) ToastType.WARNING else ToastType.SUCCESS
                )
            } catch (e: ApiException) {
                _uiState.update { it.copy(isSubmittingAction = false) }
                showToast(e.message, ToastType.ERROR)
            }
        }
    }

    fun deleteCustomer(customer: Customer) {
        val snapshot = _uiState.value.customers
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isSubmittingAction = true,
                    customers = it.customers.filterNot { c -> c.id == customer.id }
                )
            }
            try {
                repository.deleteCustomer(customer.id, isOnline = _uiState.value.isOnline)
                _uiState.update { it.copy(isSubmittingAction = false) }
                popOverlay()
                showToast("Pelanggan dihapus.", ToastType.SUCCESS)
            } catch (e: ApiException) {
                _uiState.update { it.copy(isSubmittingAction = false, customers = snapshot) }
                showToast(e.message, ToastType.ERROR)
            }
        }
    }

    fun loadUsers() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingUsers = true) }
            try {
                val items = repository.getUsers(isOnline = _uiState.value.isOnline)
                _uiState.update { it.copy(users = items, isLoadingUsers = false) }
            } catch (e: ApiException) {
                _uiState.update { it.copy(isLoadingUsers = false) }
                showToast(e.message, ToastType.ERROR)
            }
        }
    }

    fun saveUser(
        id: String,
        username: String,
        fullName: String,
        pin: String,
        role: String,
        branchId: String,
        isActive: Boolean
    ) {
        if (username.isBlank() || fullName.isBlank()) {
            showToast("Username dan nama lengkap wajib diisi.", ToastType.WARNING)
            return
        }
        if (id.isBlank() && pin.length != 6) {
            showToast("PIN awal wajib 6 digit.", ToastType.WARNING)
            return
        }
        if (pin.isNotBlank() && pin.length != 6) {
            showToast("PIN harus 6 digit angka.", ToastType.WARNING)
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmittingAction = true) }
            try {
                val saved = repository.saveUser(
                    id = id,
                    username = username,
                    fullName = fullName,
                    pin = pin,
                    role = role,
                    branchId = branchId,
                    isActive = isActive
                )
                _uiState.update { curr ->
                    val nextList = if (id.isBlank()) listOf(saved) + curr.users
                    else curr.users.map { if (it.id == saved.id) saved else it }
                    curr.copy(isSubmittingAction = false, users = nextList)
                }
                popOverlay()
                showToast("Akun pengguna disimpan.", ToastType.SUCCESS)
            } catch (e: ApiException) {
                _uiState.update { it.copy(isSubmittingAction = false) }
                showToast(e.message, ToastType.ERROR)
            }
        }
    }

    fun deleteUser(user: User) {
        val snapshot = _uiState.value.users
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isSubmittingAction = true,
                    users = it.users.filterNot { u -> u.id == user.id }
                )
            }
            try {
                repository.deleteUser(user.id)
                _uiState.update { it.copy(isSubmittingAction = false) }
                popOverlay()
                showToast("Pengguna dihapus.", ToastType.SUCCESS)
            } catch (e: ApiException) {
                _uiState.update { it.copy(isSubmittingAction = false, users = snapshot) }
                showToast(e.message, ToastType.ERROR)
            }
        }
    }

    fun saveStoreSettings(settings: StoreSettings) {
        if (settings.storeName.isBlank()) {
            showToast("Nama toko wajib diisi.", ToastType.WARNING)
            return
        }
        if (settings.redeemPointValue < 1.0) {
            showToast("Nilai tukar 1 poin minimal Rp 1.", ToastType.WARNING)
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmittingAction = true) }
            try {
                val updated = repository.saveStoreSettings(settings, isOnline = _uiState.value.isOnline)
                val updatedBranches = runCatching {
                    repository.getBranches(isOnline = false)
                }.getOrElse { _uiState.value.branches }
                val lockedVal = updated.redeemPointValue.coerceAtLeast(1.0)
                _uiState.update { curr ->
                    val next = curr.copy(
                        isSubmittingAction = false,
                        branches = updatedBranches,
                        storeSettings = updated,
                        cartRedeemPointValue = lockedVal
                    )
                    if (next.selectedPaymentMethod != PaymentMethod.TUNAI && next.cartItems.isNotEmpty()) {
                        next.copy(amountPaidText = next.cartGrandTotal.toLong().toString())
                    } else next
                }
                popOverlay()
                showToast("Pengaturan toko disimpan.", ToastType.SUCCESS)
            } catch (e: ApiException) {
                _uiState.update { it.copy(isSubmittingAction = false) }
                showToast(e.message, ToastType.ERROR)
            } catch (t: Throwable) {
                _uiState.update { it.copy(isSubmittingAction = false) }
                showToast(t.message ?: "Gagal menyimpan pengaturan toko.", ToastType.ERROR)
            }
        }
    }

    fun changePin(oldPin: String, newPin: String, confirmPin: String) {
        if (oldPin.length != 6 || newPin.length != 6) {
            showToast("PIN lama dan PIN baru harus 6 digit.", ToastType.WARNING)
            return
        }
        if (newPin != confirmPin) {
            showToast("Konfirmasi PIN baru tidak cocok.", ToastType.WARNING)
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmittingAction = true) }
            try {
                repository.changePin(oldPin, newPin)
                _uiState.update { it.copy(isSubmittingAction = false) }
                popOverlay()
                showToast("PIN berhasil diperbarui.", ToastType.SUCCESS)
            } catch (e: ApiException) {
                _uiState.update { it.copy(isSubmittingAction = false) }
                showToast(e.message, ToastType.ERROR)
            }
        }
    }

    fun syncWithFirebase(showResultToast: Boolean = true) {
        if (_uiState.value.isSyncing) return
        val online = _uiState.value.isOnline
        viewModelScope.launch {
            _uiState.update { it.copy(isSyncing = true) }
            try {
                val res = repository.waitForPendingSync(online)
                val syncedSettings = runCatching { repository.getStoreSettings(isOnline = online) }
                    .getOrElse { localStore.getStoreSettings() }
                _uiState.update {
                    it.copy(
                        isSyncing = false,
                        storeSettings = syncedSettings,
                        cartRedeemPointValue = syncedSettings.redeemPointValue.coerceAtLeast(1.0)
                    )
                }
                if (online) {
                    refreshAllInitialData()
                    loadStoreDayState()
                    loadShifts(reset = true)
                    loadDashboardSummary()
                    loadExpenses(reset = true)
                }
                if (showResultToast) {
                    showToast(
                        res.message,
                        if (res.syncedPendingWrites) ToastType.SUCCESS else ToastType.INFO
                    )
                }
            } catch (e: ApiException) {
                _uiState.update { it.copy(isSyncing = false) }
                if (showResultToast && e.code != "AUTH") showToast(e.message, ToastType.ERROR)
            }
        }
    }

    private fun resolveDateRange(
        filter: DateRangeFilter,
        customFrom: String,
        customTo: String
    ): Pair<String, String> {
        return when (filter) {
            DateRangeFilter.TODAY -> FormatUtils.todayApiDate() to FormatUtils.todayApiDate()
            DateRangeFilter.LAST_7_DAYS -> FormatUtils.dateOffsetApiDate(6) to FormatUtils.todayApiDate()
            DateRangeFilter.THIS_MONTH -> FormatUtils.monthStartApiDate() to FormatUtils.todayApiDate()
            DateRangeFilter.CUSTOM -> {
                val from = customFrom.ifBlank { FormatUtils.todayApiDate() }
                val to = customTo.ifBlank { FormatUtils.todayApiDate() }
                from to to
            }
        }
    }

    private fun resolveStockDateRange(
        filter: StockDateFilter,
        customFrom: String,
        customTo: String
    ): Pair<String, String> {
        return when (filter) {
            StockDateFilter.ALL -> "" to ""
            StockDateFilter.TODAY -> FormatUtils.todayApiDate() to FormatUtils.todayApiDate()
            StockDateFilter.LAST_7_DAYS -> FormatUtils.dateOffsetApiDate(6) to FormatUtils.todayApiDate()
            StockDateFilter.THIS_MONTH -> FormatUtils.monthStartApiDate() to FormatUtils.todayApiDate()
            StockDateFilter.CUSTOM -> {
                val from = customFrom.ifBlank { FormatUtils.todayApiDate() }
                val to = customTo.ifBlank { FormatUtils.todayApiDate() }
                from to to
            }
        }
    }

    // ==================== BLUETOOTH THERMAL PRINTER ====================

    fun refreshPairedBluetoothPrinters() {
        val devices = BluetoothPrinterManager.getPairedDevices(getApplication())
        _uiState.update { it.copy(pairedBluetoothDevices = devices) }
    }

    fun selectBluetoothPrinter(device: BluetoothPrinterDevice) {
        val updated = _uiState.value.bluetoothPrinterConfig.copy(
            deviceName = device.name,
            deviceAddress = device.address
        )
        localStore.saveBluetoothPrinterConfig(updated)
        _uiState.update { it.copy(bluetoothPrinterConfig = updated) }
        showToast("Printer terhubung: ${device.name}", ToastType.SUCCESS)
    }

    fun disconnectBluetoothPrinter() {
        val updated = _uiState.value.bluetoothPrinterConfig.copy(
            deviceName = "",
            deviceAddress = ""
        )
        localStore.saveBluetoothPrinterConfig(updated)
        _uiState.update { it.copy(bluetoothPrinterConfig = updated) }
        showToast("Koneksi printer Bluetooth diputus.", ToastType.INFO)
    }

    fun updateBluetoothPaperWidth(widthMm: Int) {
        val updated = _uiState.value.bluetoothPrinterConfig.copy(paperWidthMm = widthMm)
        localStore.saveBluetoothPrinterConfig(updated)
        _uiState.update { it.copy(bluetoothPrinterConfig = updated) }
    }

    fun updateBluetoothAutoPrint(enabled: Boolean) {
        val updated = _uiState.value.bluetoothPrinterConfig.copy(autoPrintOnPayment = enabled)
        localStore.saveBluetoothPrinterConfig(updated)
        _uiState.update { it.copy(bluetoothPrinterConfig = updated) }
    }

    fun testPrintBluetooth() {
        val state = _uiState.value
        if (state.isPrintingBluetooth) return
        viewModelScope.launch {
            _uiState.update { it.copy(isPrintingBluetooth = true) }
            val result = BluetoothPrinterManager.printTestSlip(
                context = getApplication(),
                config = state.bluetoothPrinterConfig,
                settings = state.storeSettings
            )
            _uiState.update { it.copy(isPrintingBluetooth = false) }
            result.onSuccess {
                showToast("Tes cetak Bluetooth berhasil!", ToastType.SUCCESS)
            }.onFailure { err ->
                showToast(err.message ?: "Gagal tes cetak Bluetooth.", ToastType.ERROR)
            }
        }
    }

    fun printTransactionBluetooth(tx: Transaction, silentIfNotConnected: Boolean = false) {
        val state = _uiState.value
        if (!state.bluetoothPrinterConfig.isConnected) {
            if (!silentIfNotConnected) {
                showToast("Hubungkan printer Bluetooth terlebih dahulu.", ToastType.WARNING)
                pushOverlay(PosOverlay.BluetoothPrinterSheet)
            }
            return
        }
        if (state.isPrintingBluetooth) return
        viewModelScope.launch {
            _uiState.update { it.copy(isPrintingBluetooth = true) }
            val result = BluetoothPrinterManager.printReceipt(
                context = getApplication(),
                config = state.bluetoothPrinterConfig,
                tx = tx,
                settings = state.storeSettings
            )
            _uiState.update { it.copy(isPrintingBluetooth = false) }
            result.onSuccess {
                showToast("Struk dicetak ke ${state.bluetoothPrinterConfig.deviceName}.", ToastType.SUCCESS)
            }.onFailure { err ->
                showToast(err.message ?: "Gagal mencetak ke printer Bluetooth.", ToastType.ERROR)
            }
        }
    }

    fun printShiftReportBluetooth(shift: Shift, silentIfNotConnected: Boolean = false) {
        val state = _uiState.value
        if (!state.bluetoothPrinterConfig.isConnected) {
            if (!silentIfNotConnected) {
                showToast("Hubungkan printer Bluetooth terlebih dahulu.", ToastType.WARNING)
                pushOverlay(PosOverlay.BluetoothPrinterSheet)
            }
            return
        }
        if (state.isPrintingBluetooth) return
        viewModelScope.launch {
            _uiState.update { it.copy(isPrintingBluetooth = true) }
            val result = BluetoothPrinterManager.printShiftReport(
                context = getApplication(),
                config = state.bluetoothPrinterConfig,
                shift = shift,
                settings = state.storeSettings
            )
            _uiState.update { it.copy(isPrintingBluetooth = false) }
            result.onSuccess {
                showToast("Laporan tutup shift dicetak ke ${state.bluetoothPrinterConfig.deviceName}.", ToastType.SUCCESS)
            }.onFailure { err ->
                showToast(err.message ?: "Gagal mencetak laporan shift ke printer Bluetooth.", ToastType.ERROR)
            }
        }
    }

    fun printEodReportBluetooth(day: StoreDay, silentIfNotConnected: Boolean = false) {
        val state = _uiState.value
        if (!state.bluetoothPrinterConfig.isConnected) {
            if (!silentIfNotConnected) {
                showToast("Hubungkan printer Bluetooth terlebih dahulu.", ToastType.WARNING)
                pushOverlay(PosOverlay.BluetoothPrinterSheet)
            }
            return
        }
        if (state.isPrintingBluetooth) return
        viewModelScope.launch {
            _uiState.update { it.copy(isPrintingBluetooth = true) }
            val result = BluetoothPrinterManager.printEodReport(
                context = getApplication(),
                config = state.bluetoothPrinterConfig,
                day = day,
                settings = state.storeSettings
            )
            _uiState.update { it.copy(isPrintingBluetooth = false) }
            result.onSuccess {
                showToast("Laporan EOD dicetak ke ${state.bluetoothPrinterConfig.deviceName}.", ToastType.SUCCESS)
            }.onFailure { err ->
                showToast(err.message ?: "Gagal mencetak laporan EOD ke printer Bluetooth.", ToastType.ERROR)
            }
        }
    }

    fun printCustomerBarcodeBluetooth(customer: Customer) {
        val state = _uiState.value
        if (!state.bluetoothPrinterConfig.isConnected) {
            showToast("Hubungkan printer Bluetooth terlebih dahulu.", ToastType.WARNING)
            pushOverlay(PosOverlay.BluetoothPrinterSheet)
            return
        }
        if (state.isPrintingBluetooth) return
        viewModelScope.launch {
            _uiState.update { it.copy(isPrintingBluetooth = true) }
            val result = BluetoothPrinterManager.printCustomerBarcode(
                context = getApplication(),
                config = state.bluetoothPrinterConfig,
                customer = customer,
                settings = state.storeSettings
            )
            _uiState.update { it.copy(isPrintingBluetooth = false) }
            result.onSuccess {
                showToast("Barcode pelanggan dicetak ke ${state.bluetoothPrinterConfig.deviceName}.", ToastType.SUCCESS)
            }.onFailure { err ->
                showToast(err.message ?: "Gagal mencetak barcode pelanggan ke printer Bluetooth.", ToastType.ERROR)
            }
        }
    }

    fun printSupplierInvoiceBluetooth(invoice: SupplierInvoice, supplier: Supplier? = null) {
        val state = _uiState.value
        if (!state.bluetoothPrinterConfig.isConnected) {
            showToast("Hubungkan printer Bluetooth terlebih dahulu.", ToastType.WARNING)
            pushOverlay(PosOverlay.BluetoothPrinterSheet)
            return
        }
        if (state.isPrintingBluetooth) return
        viewModelScope.launch {
            _uiState.update { it.copy(isPrintingBluetooth = true) }
            val result = BluetoothPrinterManager.printSupplierInvoice(
                context = getApplication(),
                config = state.bluetoothPrinterConfig,
                invoice = invoice,
                settings = state.storeSettings,
                supplier = supplier
            )
            _uiState.update { it.copy(isPrintingBluetooth = false) }
            result.onSuccess {
                showToast("Bukti faktur dicetak ke ${state.bluetoothPrinterConfig.deviceName}.", ToastType.SUCCESS)
            }.onFailure { err ->
                showToast(err.message ?: "Gagal mencetak faktur ke printer Bluetooth.", ToastType.ERROR)
            }
        }
    }

    fun printSupplierReturnBluetooth(supplierReturn: SupplierReturn, supplier: Supplier? = null) {
        val state = _uiState.value
        if (!state.bluetoothPrinterConfig.isConnected) {
            showToast("Hubungkan printer Bluetooth terlebih dahulu.", ToastType.WARNING)
            pushOverlay(PosOverlay.BluetoothPrinterSheet)
            return
        }
        if (state.isPrintingBluetooth) return
        viewModelScope.launch {
            _uiState.update { it.copy(isPrintingBluetooth = true) }
            val result = BluetoothPrinterManager.printSupplierReturn(
                context = getApplication(),
                config = state.bluetoothPrinterConfig,
                supplierReturn = supplierReturn,
                settings = state.storeSettings,
                supplier = supplier
            )
            _uiState.update { it.copy(isPrintingBluetooth = false) }
            result.onSuccess {
                showToast("Bukti retur dicetak ke ${state.bluetoothPrinterConfig.deviceName}.", ToastType.SUCCESS)
            }.onFailure { err ->
                showToast(err.message ?: "Gagal mencetak bukti retur ke printer Bluetooth.", ToastType.ERROR)
            }
        }
    }

    // ==================== EXPORT LAPORAN ====================

    fun exportReport(
        reportType: ExportReportType,
        format: ExportFileFormat,
        dateFilter: DateRangeFilter,
        customFrom: String,
        customTo: String,
        onReady: (File, ExportFileFormat) -> Unit
    ) {
        val state = _uiState.value
        if (state.isExportingReport) return

        val (dateFrom, dateTo) = resolveDateRange(dateFilter, customFrom, customTo)
        val periodLabel = if (!reportType.usesDateRange) {
            "Snapshot Saat Ini (${FormatUtils.apiDateToDisplay(FormatUtils.todayApiDate())})"
        } else if (dateFrom == dateTo) {
            FormatUtils.apiDateToDisplay(dateFrom)
        } else {
            "${FormatUtils.apiDateToDisplay(dateFrom)} - ${FormatUtils.apiDateToDisplay(dateTo)}"
        }
        val dateSuffix = if (!reportType.usesDateRange) {
            FormatUtils.todayApiDate()
        } else if (dateFrom == dateTo) {
            dateFrom
        } else {
            "${dateFrom}_sd_$dateTo"
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isExportingReport = true) }
            try {
                if (reportType == ExportReportType.DATABASE_TABLES) {
                    val tables = repository.fetchAllDatabaseTables(state.isOnline)
                    val worksheets = tables.map { table ->
                        val allKeys = linkedSetOf<String>()
                        table.defaultColumns.forEach { col ->
                            if (table.documents.isEmpty() || table.documents.any { it.containsKey(col) }) {
                                allKeys.add(col)
                            }
                        }
                        val extraKeys = table.documents
                            .flatMap { it.keys }
                            .filterNot { it in allKeys }
                            .distinct()
                            .sorted()
                        allKeys.addAll(extraKeys)
                        val headers = allKeys.toList()
                        val rows = table.documents.map { docMap ->
                            headers.map { col ->
                                val rawVal = docMap[col]
                                when (rawVal) {
                                    is Number -> {
                                        val d = rawVal.toDouble()
                                        val txt = if (d % 1.0 == 0.0) d.toLong().toString() else d.toString()
                                        ExportCell(text = txt, numericValue = d)
                                    }
                                    else -> ExportCell(text = rawVal?.toString().orEmpty())
                                }
                            }
                        }
                        ExcelWorksheetData(
                            sheetName = table.tableName,
                            headers = headers,
                            rows = rows,
                            freezeHeaderRow = true,
                            enableAutoFilter = true
                        )
                    }
                    val file = withContext(Dispatchers.IO) {
                        ReportExporter.generateMultiSheetExcelFile(
                            context = getApplication(),
                            fileNamePrefix = "Database_KasirPro",
                            sheets = worksheets,
                            dateSuffix = FormatUtils.todayApiDate()
                        )
                    }
                    _uiState.update { it.copy(isExportingReport = false) }
                    onReady(file, ExportFileFormat.EXCEL)
                    return@launch
                }

                val doc = buildExportDocument(
                    reportType = reportType,
                    dateFrom = dateFrom,
                    dateTo = dateTo,
                    periodLabel = periodLabel,
                    state = state
                )
                val file = withContext(Dispatchers.IO) {
                    ReportExporter.generateExportFile(
                        context = getApplication(),
                        doc = doc,
                        format = format,
                        dateSuffix = dateSuffix
                    )
                }
                _uiState.update { it.copy(isExportingReport = false) }
                onReady(file, format)
            } catch (e: ApiException) {
                _uiState.update { it.copy(isExportingReport = false) }
                showToast(e.message, ToastType.ERROR)
            } catch (t: Throwable) {
                _uiState.update { it.copy(isExportingReport = false) }
                showToast(t.message ?: "Gagal membuat file laporan.", ToastType.ERROR)
            }
        }
    }

    private suspend fun fetchAllTransactionsInRange(
        dateFrom: String,
        dateTo: String,
        state: PosUiState
    ): List<Transaction> {
        val fetched = runCatching {
            val all = mutableListOf<Transaction>()
            var offset = 0
            while (all.size < 3000) {
                val res = repository.getTransactions(
                    limit = 200,
                    offset = offset,
                    dateFrom = dateFrom,
                    dateTo = dateTo,
                    branchFilterId = state.effectiveReportBranchId,
                    isOnline = state.isOnline
                )
                all.addAll(res.items)
                if (!res.hasMore || res.items.isEmpty()) break
                offset += res.items.size
            }
            all
        }.getOrElse {
            reportCacheBranchIds(state).flatMap { localStore.getCachedTransactions(it) }
                .distinctBy { it.clientId ?: it.id }
        }
        val pendingLocal = state.transactions.filter { it.isPendingSync } +
            reportCacheBranchIds(state).flatMap { localStore.getCachedTransactions(it) }
                .filter { it.isPendingSync }
        return (pendingLocal + fetched)
            .distinctBy { it.clientId ?: it.id }
            .filter { tx ->
                val d = tx.businessDate.trim().takeIf { it.length == 10 }
                    ?: FormatUtils.toApiDateKey(tx.createdAt)
                d.length != 10 || (d >= dateFrom && d <= dateTo)
            }
            .sortedByDescending { it.createdAt }
    }

    private fun reportCacheBranchIds(state: PosUiState): List<String> {
        val filter = state.effectiveReportBranchId
        return if (filter.equals("ALL", ignoreCase = true)) {
            val ids = state.branches.map { it.id }.filter { it.isNotBlank() }
            if (ids.isNotEmpty()) ids else listOf(state.activeBranchId)
        } else {
            listOf(filter)
        }
    }

    private suspend fun fetchAllExpensesInRange(
        dateFrom: String,
        dateTo: String,
        state: PosUiState
    ): List<Expense> {
        val fetched = runCatching {
            val all = mutableListOf<Expense>()
            var offset = 0
            while (all.size < 3000) {
                val res = repository.getExpenses(
                    limit = 200,
                    offset = offset,
                    dateFrom = dateFrom,
                    dateTo = dateTo,
                    branchFilterId = state.effectiveReportBranchId,
                    isOnline = state.isOnline
                )
                all.addAll(res.items)
                if (!res.hasMore || res.items.isEmpty()) break
                offset += res.items.size
            }
            all
        }.getOrElse {
            reportCacheBranchIds(state).flatMap { localStore.getCachedExpenses(it) }
                .distinctBy { it.clientId ?: it.id }
        }
        val pendingLocal = state.expenses.filter { it.isPendingSync } +
            reportCacheBranchIds(state).flatMap { localStore.getCachedExpenses(it) }
                .filter { it.isPendingSync }
        return (pendingLocal + fetched)
            .distinctBy { it.clientId ?: it.id }
            .filter { exp ->
                val d = FormatUtils.toApiDateKey(exp.expenseDate.ifBlank { exp.createdAt })
                d.length != 10 || (d >= dateFrom && d <= dateTo)
            }
            .sortedByDescending { it.expenseDate.ifBlank { it.createdAt } }
    }

    private suspend fun fetchAllProducts(state: PosUiState): List<Product> {
        val branchFilter = state.effectiveReportBranchId
        return runCatching {
            val all = mutableListOf<Product>()
            var offset = 0
            while (all.size < 3000) {
                val res = repository.getProducts(
                    limit = 200,
                    offset = offset,
                    branchFilterId = branchFilter,
                    isOnline = state.isOnline
                )
                all.addAll(res.items)
                if (!res.hasMore || res.items.isEmpty()) break
                offset += res.items.size
            }
            if (all.isNotEmpty()) all else (state.catalogProducts + state.posProducts).distinctBy { it.id }
        }.getOrElse {
            val cached = if (branchFilter.equals("ALL", ignoreCase = true)) {
                localStore.getCachedProducts(state.activeBranchId)
            } else {
                localStore.getCachedProducts(branchFilter)
            }
            (cached + state.catalogProducts + state.posProducts).distinctBy { it.id }
        }
    }

    private suspend fun fetchAllShiftsInRange(
        dateFrom: String,
        dateTo: String,
        state: PosUiState
    ): List<Shift> {
        val fetched = runCatching {
            val all = mutableListOf<Shift>()
            var offset = 0
            while (all.size < 1000) {
                val res = repository.getShifts(
                    limit = 100,
                    offset = offset,
                    branchFilterId = state.effectiveReportBranchId,
                    isOnline = state.isOnline
                )
                all.addAll(res.items)
                if (!res.hasMore || res.items.isEmpty()) break
                offset += res.items.size
            }
            all
        }.getOrElse {
            (listOfNotNull(state.activeShift) +
                state.shifts +
                reportCacheBranchIds(state).flatMap { localStore.getCachedShifts(it) })
                .distinctBy { it.clientId ?: it.id }
        }
        return fetched.filter { shift ->
            val openedKey = FormatUtils.toApiDateKey(shift.openedAt)
            val closedKey = FormatUtils.toApiDateKey(shift.closedAt)
            (openedKey.length == 10 && openedKey >= dateFrom && openedKey <= dateTo) ||
                (closedKey.length == 10 && closedKey >= dateFrom && closedKey <= dateTo)
        }
    }

    private suspend fun fetchAllStockLogsInRange(
        dateFrom: String,
        dateTo: String,
        state: PosUiState
    ): List<StockLog> {
        val fetched = runCatching {
            val all = mutableListOf<StockLog>()
            var offset = 0
            while (all.size < 3000) {
                val res = repository.getStockLogs(
                    limit = 250,
                    offset = offset,
                    dateFrom = dateFrom,
                    dateTo = dateTo,
                    branchFilterId = state.effectiveReportBranchId,
                    isOnline = state.isOnline
                )
                all.addAll(res.items)
                if (!res.hasMore || res.items.isEmpty()) break
                offset += res.items.size
            }
            all
        }.getOrElse { state.stockLogs }
        return fetched.distinctBy { it.id }.filter { log ->
            val d = FormatUtils.toApiDateKey(log.createdAt)
            d.length != 10 || (d >= dateFrom && d <= dateTo)
        }
    }

    private suspend fun fetchAllSupplierInvoicesInRange(
        dateFrom: String,
        dateTo: String,
        state: PosUiState
    ): List<SupplierInvoice> {
        val all = try {
            repository.getSupplierInvoices(isOnline = state.isOnline)
        } catch (e: ApiException) {
            if (e.isNetworkError && state.supplierInvoices.isNotEmpty()) {
                state.supplierInvoices
            } else {
                throw e
            }
        }
        return all.filter { inv ->
            val d = FormatUtils.toApiDateKey(inv.invoiceDate.ifBlank { inv.createdAt })
            d.length != 10 || (d >= dateFrom && d <= dateTo)
        }
    }

    private suspend fun fetchAllSupplierReturnsInRange(
        dateFrom: String,
        dateTo: String,
        state: PosUiState
    ): List<SupplierReturn> {
        val all = try {
            repository.getSupplierReturns(isOnline = state.isOnline)
        } catch (e: ApiException) {
            if (e.isNetworkError && state.supplierReturns.isNotEmpty()) {
                state.supplierReturns
            } else {
                throw e
            }
        }
        return all.filter { ret ->
            val d = FormatUtils.toApiDateKey(ret.returnDate.ifBlank { ret.createdAt })
            d.length != 10 || (d >= dateFrom && d <= dateTo)
        }
    }

    private suspend fun fetchAllSupplierDebtPaymentsInRange(
        dateFrom: String,
        dateTo: String,
        state: PosUiState
    ): List<SupplierDebtPayment> {
        val all = try {
            repository.getSupplierDebtPayments(isOnline = state.isOnline)
        } catch (e: ApiException) {
            if (e.isNetworkError && state.supplierDebtPayments.isNotEmpty()) {
                state.supplierDebtPayments
            } else {
                throw e
            }
        }
        return all.filter { pay ->
            val d = FormatUtils.toApiDateKey(pay.paymentDate.ifBlank { pay.createdAt })
            d.length != 10 || (d >= dateFrom && d <= dateTo)
        }
    }

    private suspend fun buildExportDocument(
        reportType: ExportReportType,
        dateFrom: String,
        dateTo: String,
        periodLabel: String,
        state: PosUiState
    ): ExportReportDocument {
        val baseName = state.storeSettings.storeName.ifBlank { "KasirPro POS" }
        val effectiveBranch = state.effectiveReportBranchId
        val selectedBranch = state.branches.firstOrNull { it.id == effectiveBranch }
        val storeName = when {
            state.isOwner && effectiveBranch.equals("ALL", ignoreCase = true) -> "$baseName (Semua Cabang)"
            selectedBranch != null && state.branches.size > 1 -> "$baseName - ${selectedBranch.name}"
            else -> baseName
        }
        val generatedAt = FormatUtils.formatMillisDisplay(System.currentTimeMillis())
        val branchMap = state.branches.associateBy { it.id }
        fun branchLabel(branchId: String, branchName: String): String {
            return branchName.ifBlank {
                branchMap[branchId]?.name?.ifBlank { branchMap[branchId]?.code.orEmpty() }
                    ?: branchId.ifBlank { "Pusat" }
            }
        }

        return when (reportType) {
            ExportReportType.SALES_DETAIL -> {
                val txs = fetchAllTransactionsInRange(dateFrom, dateTo, state)
                val completed = txs.filter { !it.status.equals("VOID", ignoreCase = true) }
                val productCostMap = (state.catalogProducts + state.posProducts + localStore.getCachedProducts())
                    .associate { it.id to it.costPrice }

                var totalQty = 0
                var totalSales = 0.0
                var totalHpp = 0.0
                var totalProfit = 0.0

                val rows = mutableListOf<List<ExportCell>>()
                completed.forEach { tx ->
                    val dt = FormatUtils.formatDateTimeDisplay(tx.createdAt)
                    val nota = tx.invoiceNumber.ifBlank { tx.id }
                    val brName = branchLabel(tx.branchId, tx.branchName)
                    val cashier = tx.cashierName.ifBlank { "-" }
                    tx.items.forEach { item ->
                        val unitCost = if (item.costPrice > 0.0) item.costPrice else (productCostMap[item.productId] ?: 0.0)
                        val lineHpp = unitCost * item.resolvedBaseQty
                        val lineProfit = item.subtotal - lineHpp
                        totalQty += item.qty
                        totalSales += item.subtotal
                        totalHpp += lineHpp
                        totalProfit += lineProfit

                        rows.add(
                            listOf(
                                ExportCell(dt),
                                ExportCell(nota),
                                ExportCell(brName),
                                ExportCell(cashier),
                                ExportCell(item.productName),
                                ExportCell(item.qty.toString(), numericValue = item.qty.toDouble()),
                                ExportCell(FormatUtils.formatRupiah(item.price), numericValue = item.price),
                                ExportCell(FormatUtils.formatRupiah(item.subtotal), numericValue = item.subtotal),
                                ExportCell(FormatUtils.formatRupiah(lineHpp), numericValue = lineHpp),
                                ExportCell(FormatUtils.formatRupiah(lineProfit), numericValue = lineProfit),
                                ExportCell(tx.paymentMethod)
                            )
                        )
                    }
                }
                if (rows.isNotEmpty()) {
                    rows.add(
                        listOf(
                            ExportCell("TOTAL", isBold = true),
                            ExportCell("", isBold = true),
                            ExportCell("", isBold = true),
                            ExportCell("", isBold = true),
                            ExportCell("${rows.size} baris", isBold = true),
                            ExportCell(totalQty.toString(), numericValue = totalQty.toDouble(), isBold = true),
                            ExportCell("", isBold = true),
                            ExportCell(FormatUtils.formatRupiah(totalSales), numericValue = totalSales, isBold = true),
                            ExportCell(FormatUtils.formatRupiah(totalHpp), numericValue = totalHpp, isBold = true),
                            ExportCell(FormatUtils.formatRupiah(totalProfit), numericValue = totalProfit, isBold = true),
                            ExportCell("", isBold = true)
                        )
                    )
                }

                ExportReportDocument(
                    fileNamePrefix = "Laporan_Detail_Penjualan",
                    title = reportType.title,
                    storeName = storeName,
                    periodLabel = periodLabel,
                    generatedAt = generatedAt,
                    summaryRows = listOf(
                        "Jumlah Transaksi Selesai" to "${completed.size}",
                        "Total Qty Terjual" to "$totalQty",
                        "Total Penjualan Item" to FormatUtils.formatRupiah(totalSales),
                        "Total HPP" to FormatUtils.formatRupiah(totalHpp),
                        "Estimasi Laba Item" to FormatUtils.formatRupiah(totalProfit)
                    ),
                    sections = listOf(
                        ExportTableSection(
                            title = "Rincian Penjualan Item",
                            headers = listOf("Waktu", "No. Nota", "Cabang", "Kasir", "Produk", "Qty", "Harga", "Subtotal", "HPP", "Laba", "Metode"),
                            columnWeights = listOf(1.3f, 1.3f, 1.1f, 1.0f, 1.9f, 0.7f, 1.05f, 1.15f, 1.05f, 1.05f, 0.85f),
                            rightAlignedCols = setOf(5, 6, 7, 8, 9),
                            rows = rows
                        )
                    )
                )
            }

            ExportReportType.FINANCIAL -> {
                val summary = runCatching {
                    repository.getDashboardSummary(
                        dateFrom = dateFrom,
                        dateTo = dateTo,
                        branchFilterId = state.effectiveReportBranchId,
                        isOnline = state.isOnline
                    )
                }.getOrElse {
                    state.dashboardSummary ?: DashboardSummary()
                }
                val allExpenses = fetchAllExpensesInRange(dateFrom, dateTo, state)
                val opexExpenses = allExpenses.filterNot { it.isStockCapitalFlow }
                val stockCashFlows = allExpenses.filter { it.isStockCapitalFlow }

                val paymentRows = summary.paymentBreakdown.map { pb ->
                    listOf(
                        ExportCell(pb.method),
                        ExportCell(pb.count.toString(), numericValue = pb.count.toDouble()),
                        ExportCell(FormatUtils.formatRupiah(pb.amount), numericValue = pb.amount)
                    )
                }
                val topProductRows = summary.topProducts.take(10).mapIndexed { idx, tp ->
                    listOf(
                        ExportCell("${idx + 1}", numericValue = (idx + 1).toDouble()),
                        ExportCell(tp.name),
                        ExportCell(tp.qtySold.toString(), numericValue = tp.qtySold.toDouble()),
                        ExportCell(tp.transactionCount.toString(), numericValue = tp.transactionCount.toDouble()),
                        ExportCell(FormatUtils.formatRupiah(tp.revenue), numericValue = tp.revenue)
                    )
                }
                val expenseRows = opexExpenses.map { exp ->
                    listOf(
                        ExportCell(FormatUtils.apiDateToDisplay(exp.expenseDate.ifBlank { FormatUtils.toApiDateKey(exp.createdAt) })),
                        ExportCell(exp.category),
                        ExportCell(exp.description.ifBlank { "-" }),
                        ExportCell(FormatUtils.formatRupiah(exp.amount), numericValue = exp.amount)
                    )
                }.toMutableList()
                if (opexExpenses.isNotEmpty()) {
                    val expTotal = opexExpenses.sumOf { it.amount }
                    expenseRows.add(
                        listOf(
                            ExportCell("TOTAL BIAYA OPERASIONAL", isBold = true),
                            ExportCell("", isBold = true),
                            ExportCell("${opexExpenses.size} item", isBold = true),
                            ExportCell(FormatUtils.formatRupiah(expTotal), numericValue = expTotal, isBold = true)
                        )
                    )
                }
                val stockFlowRows = stockCashFlows.map { exp ->
                    listOf(
                        ExportCell(FormatUtils.apiDateToDisplay(exp.expenseDate.ifBlank { FormatUtils.toApiDateKey(exp.createdAt) })),
                        ExportCell(exp.category),
                        ExportCell(exp.description.ifBlank { "-" }),
                        ExportCell(FormatUtils.formatRupiah(exp.amount), numericValue = exp.amount)
                    )
                }.toMutableList()
                if (stockCashFlows.isNotEmpty()) {
                    val stockTotal = stockCashFlows.sumOf { it.amount }
                    stockFlowRows.add(
                        listOf(
                            ExportCell("TOTAL ARUS KAS MODAL STOK (NON-OPEX)", isBold = true),
                            ExportCell("", isBold = true),
                            ExportCell("${stockCashFlows.size} item", isBold = true),
                            ExportCell(FormatUtils.formatRupiah(stockTotal), numericValue = stockTotal, isBold = true)
                        )
                    )
                }

                val grossMarginPct = summary.grossMarginPercent
                val grossMarginLabel = String.format(FormatUtils.localeId, "%.2f%%", grossMarginPct)
                val hasPaymentDiff = kotlin.math.abs(summary.totalCollected - summary.totalRevenue) > 0.5 ||
                    summary.totalDiscount > 0.5 || summary.totalTax > 0.5

                val financialSummaryRows = buildList {
                    add("Total Omzet (Qty x Harga Jual)" to FormatUtils.formatRupiah(summary.totalRevenue))
                    add("Jumlah Transaksi" to "${summary.transactionCount}")
                    add("Rata-rata Belanja" to FormatUtils.formatRupiah(summary.avgBasketSize))
                    add("Total HPP Omset" to FormatUtils.formatRupiah(summary.totalCost))
                    add("Laba Kotor / Margin" to FormatUtils.formatRupiah(summary.grossProfit))
                    add("Margin (%)" to grossMarginLabel)
                    add("Biaya Operasional (OPEX)" to FormatUtils.formatRupiah(summary.totalExpenses))
                    add("Laba Bersih (Laba Kotor - OPEX)" to FormatUtils.formatRupiah(summary.netProfit))
                    if (hasPaymentDiff) {
                        if (summary.totalDiscount > 0.5) add("Info Diskon & Poin Nota" to FormatUtils.formatRupiah(summary.totalDiscount))
                        if (summary.totalTax > 0.5) add("Info PPN Terkumpul" to FormatUtils.formatRupiah(summary.totalTax))
                        add("Info Total Uang Masuk (Grand Total)" to FormatUtils.formatRupiah(summary.totalCollected))
                    }
                    add("Arus Kas Modal Stok (Non-OPEX)" to FormatUtils.formatRupiah(summary.totalStockSpend))
                }

                val financialTableRows = buildList {
                    add(listOf(ExportCell("Total Omzet (Qty x Harga Jual)"), ExportCell(FormatUtils.formatRupiah(summary.totalRevenue), numericValue = summary.totalRevenue)))
                    add(listOf(ExportCell("Jumlah Transaksi"), ExportCell("${summary.transactionCount}", numericValue = summary.transactionCount.toDouble())))
                    add(listOf(ExportCell("Rata-rata Belanja"), ExportCell(FormatUtils.formatRupiah(summary.avgBasketSize), numericValue = summary.avgBasketSize)))
                    add(listOf(ExportCell("Total HPP Omset"), ExportCell(FormatUtils.formatRupiah(summary.totalCost), numericValue = summary.totalCost)))
                    add(listOf(ExportCell("Laba Kotor / Margin"), ExportCell(FormatUtils.formatRupiah(summary.grossProfit), numericValue = summary.grossProfit)))
                    add(listOf(ExportCell("Margin (%)"), ExportCell(grossMarginLabel)))
                    add(listOf(ExportCell("Biaya Operasional (OPEX)"), ExportCell(FormatUtils.formatRupiah(summary.totalExpenses), numericValue = summary.totalExpenses)))
                    add(listOf(ExportCell("Laba Bersih (Laba Kotor - OPEX)", isBold = true), ExportCell(FormatUtils.formatRupiah(summary.netProfit), numericValue = summary.netProfit, isBold = true)))
                    if (hasPaymentDiff) {
                        if (summary.totalDiscount > 0.5) {
                            add(listOf(ExportCell("Info Diskon & Poin Nota"), ExportCell(FormatUtils.formatRupiah(summary.totalDiscount), numericValue = summary.totalDiscount)))
                        }
                        if (summary.totalTax > 0.5) {
                            add(listOf(ExportCell("Info PPN Terkumpul"), ExportCell(FormatUtils.formatRupiah(summary.totalTax), numericValue = summary.totalTax)))
                        }
                        add(listOf(ExportCell("Info Total Uang Masuk (Grand Total)"), ExportCell(FormatUtils.formatRupiah(summary.totalCollected), numericValue = summary.totalCollected)))
                    }
                    add(listOf(ExportCell("Arus Kas Modal Stok (Info Non-OPEX)"), ExportCell(FormatUtils.formatRupiah(summary.totalStockSpend), numericValue = summary.totalStockSpend)))
                }

                ExportReportDocument(
                    fileNamePrefix = "Laporan_Keuangan",
                    title = reportType.title,
                    storeName = storeName,
                    periodLabel = periodLabel,
                    generatedAt = generatedAt,
                    summaryRows = financialSummaryRows,
                    sections = buildList {
                        add(
                            ExportTableSection(
                                title = "Ringkasan Keuangan (Laba Rugi Akuntansi)",
                                headers = listOf("Komponen Keuangan", "Nilai"),
                                columnWeights = listOf(2.2f, 1.5f),
                                rightAlignedCols = setOf(1),
                                rows = financialTableRows
                            )
                        )
                        if (summary.branchBreakdown.isNotEmpty()) {
                            val branchRows = summary.branchBreakdown.map { br ->
                                val actualMargin = if (br.totalRevenue > 0.0) (br.grossProfit / br.totalRevenue) * 100.0 else 0.0
                                listOf(
                                    ExportCell("${br.branchCode} • ${br.branchName}"),
                                    ExportCell(br.transactionCount.toString(), numericValue = br.transactionCount.toDouble()),
                                    ExportCell(FormatUtils.formatRupiah(br.totalRevenue), numericValue = br.totalRevenue),
                                    ExportCell(FormatUtils.formatRupiah(br.grossProfit), numericValue = br.grossProfit),
                                    ExportCell(String.format(FormatUtils.localeId, "%.1f%%", actualMargin)),
                                    ExportCell(FormatUtils.formatRupiah(br.totalExpenses), numericValue = br.totalExpenses),
                                    ExportCell(FormatUtils.formatRupiah(br.netProfit), numericValue = br.netProfit, isBold = true)
                                )
                            }
                            add(
                                ExportTableSection(
                                    title = "Perbandingan Performa Antar Cabang",
                                    headers = listOf("Cabang", "Struk", "Omzet", "Laba Kotor", "Margin", "OPEX", "Laba Bersih"),
                                    columnWeights = listOf(1.6f, 0.6f, 1.2f, 1.15f, 0.75f, 1.1f, 1.2f),
                                    rightAlignedCols = setOf(1, 2, 3, 4, 5, 6),
                                    rows = branchRows
                                )
                            )
                        }
                        if (paymentRows.isNotEmpty()) {
                            add(
                                ExportTableSection(
                                    title = "Rincian Metode Pembayaran",
                                    headers = listOf("Metode", "Transaksi", "Nominal"),
                                    columnWeights = listOf(1.5f, 1f, 1.5f),
                                    rightAlignedCols = setOf(1, 2),
                                    rows = paymentRows
                                )
                            )
                        }
                        if (topProductRows.isNotEmpty()) {
                            add(
                                ExportTableSection(
                                    title = "Top 10 Produk Terlaris",
                                    headers = listOf("No", "Produk", "Qty Terjual", "Jml Struk", "Total Rupiah"),
                                    columnWeights = listOf(0.5f, 2.2f, 1f, 1f, 1.4f),
                                    rightAlignedCols = setOf(0, 2, 3, 4),
                                    rows = topProductRows
                                )
                            )
                        }
                        if (expenseRows.isNotEmpty()) {
                            add(
                                ExportTableSection(
                                    title = "Rincian Biaya Operasional (OPEX)",
                                    headers = listOf("Tanggal", "Kategori", "Deskripsi", "Nominal"),
                                    columnWeights = listOf(1.1f, 1.2f, 2.2f, 1.2f),
                                    rightAlignedCols = setOf(3),
                                    rows = expenseRows
                                )
                            )
                        }
                        if (stockFlowRows.isNotEmpty()) {
                            add(
                                ExportTableSection(
                                    title = "Rincian Arus Kas Modal Stok & Supplier (Non-OPEX)",
                                    headers = listOf("Tanggal", "Kategori", "Deskripsi", "Nominal"),
                                    columnWeights = listOf(1.1f, 1.2f, 2.2f, 1.2f),
                                    rightAlignedCols = setOf(3),
                                    rows = stockFlowRows
                                )
                            )
                        }
                    }
                )
            }

            ExportReportType.GROSS_MARGIN -> {
                val txs = fetchAllTransactionsInRange(dateFrom, dateTo, state)
                val completed = txs.filter { !it.status.equals("VOID", ignoreCase = true) }
                val allKnownProducts = (state.catalogProducts + state.posProducts + localStore.getCachedProducts())
                    .distinctBy { it.id }
                val productById = allKnownProducts.associateBy { it.id }

                data class ProdMarginAgg(
                    val key: String,
                    val sku: String,
                    val name: String,
                    val category: String,
                    var baseQty: Int = 0,
                    var revenue: Double = 0.0,
                    var hpp: Double = 0.0
                )

                data class CatMarginAgg(
                    val category: String,
                    val skuKeys: MutableSet<String> = hashSetOf(),
                    var baseQty: Int = 0,
                    var revenue: Double = 0.0,
                    var hpp: Double = 0.0
                )

                val prodMap = linkedMapOf<String, ProdMarginAgg>()
                val catMap = linkedMapOf<String, CatMarginAgg>()

                completed.forEach { tx ->
                    tx.items.forEach { item ->
                        val prod = productById[item.productId]
                        val key = item.productId.ifBlank { item.sku.ifBlank { item.productName.ifBlank { "UNKNOWN" } } }
                        val resolvedSku = item.sku.ifBlank { prod?.sku.orEmpty() }
                        val resolvedName = item.productName.ifBlank { prod?.name ?: key }
                        val resolvedCat = prod?.category?.ifBlank { "Umum" } ?: "Umum"
                        val baseQty = item.resolvedBaseQty
                        val lineSales = if (item.subtotal > 0.0 || item.price <= 0.0) item.subtotal else (item.qty * item.price)
                        val unitCost = if (item.costPrice > 0.0) item.costPrice else (prod?.costPrice ?: 0.0)
                        val lineHpp = unitCost * baseQty

                        val pAgg = prodMap.getOrPut(key) {
                            ProdMarginAgg(key = key, sku = resolvedSku, name = resolvedName, category = resolvedCat)
                        }
                        pAgg.baseQty += baseQty
                        pAgg.revenue += lineSales
                        pAgg.hpp += lineHpp

                        val cAgg = catMap.getOrPut(resolvedCat) { CatMarginAgg(category = resolvedCat) }
                        cAgg.skuKeys.add(key)
                        cAgg.baseQty += baseQty
                        cAgg.revenue += lineSales
                        cAgg.hpp += lineHpp
                    }
                }

                fun fmtPct(pct: Double): String = String.format(FormatUtils.localeId, "%.2f%%", pct)

                val sortedProducts = prodMap.values.sortedByDescending { it.revenue - it.hpp }
                val totalQty = sortedProducts.sumOf { it.baseQty }
                val totalSales = sortedProducts.sumOf { it.revenue }
                val totalHpp = sortedProducts.sumOf { it.hpp }
                val totalGrossProfit = totalSales - totalHpp
                val overallMarginPct = if (totalSales > 0.0) (totalGrossProfit / totalSales) * 100.0 else 0.0
                val totalNotaDiscount = completed.sumOf { it.discountAmount + it.redeemDiscountAmount }
                val totalTax = completed.sumOf { it.taxAmount }

                val productRows = sortedProducts.map { agg ->
                    val profit = agg.revenue - agg.hpp
                    val marginPct = if (agg.revenue > 0.0) (profit / agg.revenue) * 100.0 else 0.0
                    listOf(
                        ExportCell(agg.sku.ifBlank { "-" }),
                        ExportCell(agg.name),
                        ExportCell(agg.category),
                        ExportCell(agg.baseQty.toString(), numericValue = agg.baseQty.toDouble()),
                        ExportCell(FormatUtils.formatRupiah(agg.revenue), numericValue = agg.revenue),
                        ExportCell(FormatUtils.formatRupiah(agg.hpp), numericValue = agg.hpp),
                        ExportCell(FormatUtils.formatRupiah(profit), numericValue = profit),
                        ExportCell(fmtPct(marginPct))
                    )
                }.toMutableList()

                if (productRows.isNotEmpty()) {
                    productRows.add(
                        listOf(
                            ExportCell("TOTAL", isBold = true),
                            ExportCell("${sortedProducts.size} SKU", isBold = true),
                            ExportCell("", isBold = true),
                            ExportCell(totalQty.toString(), numericValue = totalQty.toDouble(), isBold = true),
                            ExportCell(FormatUtils.formatRupiah(totalSales), numericValue = totalSales, isBold = true),
                            ExportCell(FormatUtils.formatRupiah(totalHpp), numericValue = totalHpp, isBold = true),
                            ExportCell(FormatUtils.formatRupiah(totalGrossProfit), numericValue = totalGrossProfit, isBold = true),
                            ExportCell(fmtPct(overallMarginPct), isBold = true)
                        )
                    )
                }

                val sortedCategories = catMap.values.sortedByDescending { it.revenue - it.hpp }
                val categoryRows = sortedCategories.map { agg ->
                    val profit = agg.revenue - agg.hpp
                    val marginPct = if (agg.revenue > 0.0) (profit / agg.revenue) * 100.0 else 0.0
                    listOf(
                        ExportCell(agg.category),
                        ExportCell(agg.skuKeys.size.toString(), numericValue = agg.skuKeys.size.toDouble()),
                        ExportCell(agg.baseQty.toString(), numericValue = agg.baseQty.toDouble()),
                        ExportCell(FormatUtils.formatRupiah(agg.revenue), numericValue = agg.revenue),
                        ExportCell(FormatUtils.formatRupiah(agg.hpp), numericValue = agg.hpp),
                        ExportCell(FormatUtils.formatRupiah(profit), numericValue = profit),
                        ExportCell(fmtPct(marginPct))
                    )
                }.toMutableList()

                if (categoryRows.isNotEmpty()) {
                    categoryRows.add(
                        listOf(
                            ExportCell("TOTAL", isBold = true),
                            ExportCell(sortedProducts.size.toString(), numericValue = sortedProducts.size.toDouble(), isBold = true),
                            ExportCell(totalQty.toString(), numericValue = totalQty.toDouble(), isBold = true),
                            ExportCell(FormatUtils.formatRupiah(totalSales), numericValue = totalSales, isBold = true),
                            ExportCell(FormatUtils.formatRupiah(totalHpp), numericValue = totalHpp, isBold = true),
                            ExportCell(FormatUtils.formatRupiah(totalGrossProfit), numericValue = totalGrossProfit, isBold = true),
                            ExportCell(fmtPct(overallMarginPct), isBold = true)
                        )
                    )
                }

                val summaryList = buildList {
                    add("Transaksi Selesai" to "${completed.size} struk")
                    add("Jumlah SKU Terjual" to "${sortedProducts.size} SKU ($totalQty unit dasar)")
                    add("Total Omzet Item" to FormatUtils.formatRupiah(totalSales))
                    add("Total HPP" to FormatUtils.formatRupiah(totalHpp))
                    add("Laba Kotor" to FormatUtils.formatRupiah(totalGrossProfit))
                    add("Gross Margin (%)" to fmtPct(overallMarginPct))
                    if (totalNotaDiscount > 0.0) {
                        add("Info Diskon & Poin Nota" to FormatUtils.formatRupiah(totalNotaDiscount))
                    }
                    if (totalTax > 0.0) {
                        add("Info PPN Terkumpul" to FormatUtils.formatRupiah(totalTax))
                    }
                }

                ExportReportDocument(
                    fileNamePrefix = "Laporan_Gross_Margin",
                    title = reportType.title,
                    storeName = storeName,
                    periodLabel = periodLabel,
                    generatedAt = generatedAt,
                    summaryRows = summaryList,
                    sections = listOf(
                        ExportTableSection(
                            title = "Gross Margin per Produk",
                            headers = listOf("SKU", "Produk", "Kategori", "Qty Dasar", "Omzet (Rp)", "HPP (Rp)", "Laba Kotor", "Margin (%)"),
                            columnWeights = listOf(1.1f, 2.0f, 1.2f, 0.9f, 1.3f, 1.3f, 1.3f, 0.9f),
                            rightAlignedCols = setOf(3, 4, 5, 6, 7),
                            rows = productRows
                        ),
                        ExportTableSection(
                            title = "Gross Margin per Kategori",
                            headers = listOf("Kategori", "Jml SKU", "Qty Dasar", "Omzet (Rp)", "HPP (Rp)", "Laba Kotor", "Margin (%)"),
                            columnWeights = listOf(1.6f, 0.8f, 0.9f, 1.3f, 1.3f, 1.3f, 0.9f),
                            rightAlignedCols = setOf(1, 2, 3, 4, 5, 6),
                            rows = categoryRows
                        )
                    )
                )
            }

            ExportReportType.DAILY_PERFORMANCE -> {
                val txs = fetchAllTransactionsInRange(dateFrom, dateTo, state)
                val completed = txs.filter { it.status.equals("COMPLETED", ignoreCase = true) || it.status.isBlank() }
                val productCostMap = (localStore.getCachedProducts() + state.posProducts + state.catalogProducts)
                    .filter { it.costPrice > 0.0 }
                    .associate { it.id to it.costPrice }

                data class DailyPerfAgg(
                    val dateKey: String,
                    var sales: Double = 0.0,
                    var receiptCount: Int = 0,
                    var hpp: Double = 0.0
                )

                val dailyMap = sortedMapOf<String, DailyPerfAgg>()
                completed.forEach { tx ->
                    val rawKey = tx.businessDate.trim().takeIf { it.length == 10 }
                        ?: FormatUtils.toApiDateKey(tx.createdAt)
                    val dateKey = if (rawKey.length == 10) rawKey else "Tanpa Tanggal"
                    val agg = dailyMap.getOrPut(dateKey) { DailyPerfAgg(dateKey = dateKey) }
                    agg.receiptCount += 1
                    tx.items.forEach { item ->
                        val itemSales = if (item.subtotal > 0.0 || item.price <= 0.0) item.subtotal else (item.qty * item.price)
                        val unitCost = if (item.costPrice > 0.0) item.costPrice else (productCostMap[item.productId] ?: 0.0)
                        agg.sales += itemSales
                        agg.hpp += unitCost * item.resolvedBaseQty
                    }
                }

                fun fmtPct(pct: Double): String = String.format(FormatUtils.localeId, "%.2f%%", pct)

                val dailyRows = dailyMap.values.map { agg ->
                    val avgBasket = if (agg.receiptCount > 0) agg.sales / agg.receiptCount else 0.0
                    val grossProfit = agg.sales - agg.hpp
                    val marginPct = if (agg.sales > 0.0) (grossProfit / agg.sales) * 100.0 else 0.0
                    val dateDisp = if (agg.dateKey.length == 10) FormatUtils.apiDateToDisplay(agg.dateKey) else agg.dateKey
                    listOf(
                        ExportCell(dateDisp),
                        ExportCell(FormatUtils.formatRupiah(agg.sales), numericValue = agg.sales),
                        ExportCell(agg.receiptCount.toString(), numericValue = agg.receiptCount.toDouble()),
                        ExportCell(FormatUtils.formatRupiah(avgBasket), numericValue = avgBasket),
                        ExportCell(FormatUtils.formatRupiah(agg.hpp), numericValue = agg.hpp),
                        ExportCell(FormatUtils.formatRupiah(grossProfit), numericValue = grossProfit),
                        ExportCell(fmtPct(marginPct))
                    )
                }.toMutableList()

                val totalSales = dailyMap.values.sumOf { it.sales }
                val totalReceipts = dailyMap.values.sumOf { it.receiptCount }
                val overallAvgBasket = if (totalReceipts > 0) totalSales / totalReceipts else 0.0
                val totalHpp = dailyMap.values.sumOf { it.hpp }
                val totalGrossProfit = totalSales - totalHpp
                val overallMarginPct = if (totalSales > 0.0) (totalGrossProfit / totalSales) * 100.0 else 0.0

                if (dailyRows.isNotEmpty()) {
                    dailyRows.add(
                        listOf(
                            ExportCell("TOTAL / RATA-RATA", isBold = true),
                            ExportCell(FormatUtils.formatRupiah(totalSales), numericValue = totalSales, isBold = true),
                            ExportCell(totalReceipts.toString(), numericValue = totalReceipts.toDouble(), isBold = true),
                            ExportCell(FormatUtils.formatRupiah(overallAvgBasket), numericValue = overallAvgBasket, isBold = true),
                            ExportCell(FormatUtils.formatRupiah(totalHpp), numericValue = totalHpp, isBold = true),
                            ExportCell(FormatUtils.formatRupiah(totalGrossProfit), numericValue = totalGrossProfit, isBold = true),
                            ExportCell(fmtPct(overallMarginPct), isBold = true)
                        )
                    )
                }

                ExportReportDocument(
                    fileNamePrefix = "Laporan_Daily_Performance",
                    title = reportType.title,
                    storeName = storeName,
                    periodLabel = periodLabel,
                    generatedAt = generatedAt,
                    summaryRows = listOf(
                        "Jumlah Hari Aktif" to "${dailyMap.size} hari",
                        "Total Sales (Qty x Jual)" to FormatUtils.formatRupiah(totalSales),
                        "Total Struk Keluar" to "$totalReceipts struk",
                        "Rata-rata Belanja" to FormatUtils.formatRupiah(overallAvgBasket),
                        "Total HPP" to FormatUtils.formatRupiah(totalHpp),
                        "Total Laba Kotor" to FormatUtils.formatRupiah(totalGrossProfit),
                        "Gross Margin (%)" to fmtPct(overallMarginPct)
                    ),
                    sections = listOf(
                        ExportTableSection(
                            title = "Kinerja Penjualan Harian (Sales = Total Qty x Harga Jual)",
                            headers = listOf("Tanggal", "Sales Harian", "Jml Struk", "Rata-rata Belanja", "HPP Harian", "Laba Kotor", "Margin (%)"),
                            columnWeights = listOf(1.1f, 1.3f, 0.9f, 1.3f, 1.3f, 1.3f, 0.9f),
                            rightAlignedCols = setOf(1, 2, 3, 4, 5, 6),
                            rows = dailyRows
                        )
                    )
                )
            }

            ExportReportType.TAX_DISCOUNT_EROSION -> {
                val txs = fetchAllTransactionsInRange(dateFrom, dateTo, state)
                val completed = txs.filter { !it.status.equals("VOID", ignoreCase = true) }
                val productCostMap = (state.catalogProducts + state.posProducts + localStore.getCachedProducts())
                    .associate { it.id to it.costPrice }

                data class ErosionBucket(
                    val key: String,
                    var receiptCount: Int = 0,
                    var grossSales: Double = 0.0,
                    var hpp: Double = 0.0,
                    var promoDiscount: Double = 0.0,
                    var pointDiscount: Double = 0.0,
                    var pointsRedeemed: Int = 0,
                    var taxAmount: Double = 0.0
                )

                val dailyBuckets = sortedMapOf<String, ErosionBucket>()
                val monthlyBuckets = sortedMapOf<String, ErosionBucket>()
                val discountedReceipts = mutableListOf<Transaction>()

                completed.forEach { tx ->
                    val rawKey = FormatUtils.toApiDateKey(tx.createdAt)
                    val dateKey = if (rawKey.length == 10) rawKey else "Tanpa Tanggal"
                    val monthKey = if (rawKey.length >= 7) rawKey.substring(0, 7) else dateKey

                    val txGross = if (tx.items.isNotEmpty()) {
                        tx.items.sumOf { item ->
                            if (item.subtotal > 0.0 || item.price <= 0.0) item.subtotal else (item.qty * item.price)
                        }
                    } else tx.subtotal
                    val txHpp = tx.items.sumOf { item ->
                        val unitCost = if (item.costPrice > 0.0) item.costPrice else (productCostMap[item.productId] ?: 0.0)
                        unitCost * item.resolvedBaseQty
                    }
                    val promoDisc = tx.discountAmount.coerceAtLeast(0.0)
                    val pointDisc = tx.redeemDiscountAmount.coerceAtLeast(0.0)
                    val ptsRedeemed = (tx.customerPointsRedeemed ?: 0).coerceAtLeast(0)
                    val tax = tx.taxAmount.coerceAtLeast(0.0)

                    listOf(
                        dailyBuckets.getOrPut(dateKey) { ErosionBucket(dateKey) },
                        monthlyBuckets.getOrPut(monthKey) { ErosionBucket(monthKey) }
                    ).forEach { b ->
                        b.receiptCount += 1
                        b.grossSales += txGross
                        b.hpp += txHpp
                        b.promoDiscount += promoDisc
                        b.pointDiscount += pointDisc
                        b.pointsRedeemed += ptsRedeemed
                        b.taxAmount += tax
                    }

                    if (promoDisc > 0.0 || pointDisc > 0.0 || tax > 0.0) {
                        discountedReceipts.add(tx)
                    }
                }

                fun fmtPct(pct: Double): String = String.format(FormatUtils.localeId, "%.2f%%", pct)

                fun monthDisplay(ym: String): String {
                    val m = Regex("""^(\d{4})-(\d{2})$""").matchEntire(ym)
                    return if (m != null) "${m.groupValues[2]}/${m.groupValues[1]}" else ym
                }

                fun bucketToRow(label: String, b: ErosionBucket, isBold: Boolean = false): List<ExportCell> {
                    val totalPromo = b.promoDiscount + b.pointDiscount
                    val netSales = (b.grossSales - totalPromo).coerceAtLeast(0.0)
                    val profitBefore = b.grossSales - b.hpp
                    val profitAfter = netSales - b.hpp
                    val marginBefore = if (b.grossSales > 0.0) (profitBefore / b.grossSales) * 100.0 else 0.0
                    val marginAfter = if (netSales > 0.0) (profitAfter / netSales) * 100.0 else 0.0
                    val erosionPct = if (profitBefore > 0.0) (totalPromo / profitBefore) * 100.0 else 0.0
                    return listOf(
                        ExportCell(label, isBold = isBold),
                        ExportCell(b.receiptCount.toString(), numericValue = b.receiptCount.toDouble(), isBold = isBold),
                        ExportCell(FormatUtils.formatRupiah(b.grossSales), numericValue = b.grossSales, isBold = isBold),
                        ExportCell(FormatUtils.formatRupiah(b.promoDiscount), numericValue = b.promoDiscount, isBold = isBold),
                        ExportCell(FormatUtils.formatRupiah(b.pointDiscount), numericValue = b.pointDiscount, isBold = isBold),
                        ExportCell(FormatUtils.formatRupiah(b.taxAmount), numericValue = b.taxAmount, isBold = isBold),
                        ExportCell(FormatUtils.formatRupiah(b.hpp), numericValue = b.hpp, isBold = isBold),
                        ExportCell(FormatUtils.formatRupiah(profitBefore), numericValue = profitBefore, isBold = isBold),
                        ExportCell(FormatUtils.formatRupiah(profitAfter), numericValue = profitAfter, isBold = isBold),
                        ExportCell(fmtPct(marginBefore), isBold = isBold),
                        ExportCell(fmtPct(marginAfter), isBold = isBold),
                        ExportCell(fmtPct(erosionPct), isBold = isBold)
                    )
                }

                val totalBucket = ErosionBucket(key = "TOTAL").apply {
                    dailyBuckets.values.forEach { b ->
                        receiptCount += b.receiptCount
                        grossSales += b.grossSales
                        hpp += b.hpp
                        promoDiscount += b.promoDiscount
                        pointDiscount += b.pointDiscount
                        pointsRedeemed += b.pointsRedeemed
                        taxAmount += b.taxAmount
                    }
                }

                val monthlyRows = monthlyBuckets.values.map { b ->
                    bucketToRow(monthDisplay(b.key), b)
                }.toMutableList()
                if (monthlyRows.isNotEmpty()) {
                    monthlyRows.add(bucketToRow("TOTAL PERIODE", totalBucket, isBold = true))
                }

                val dailyRows = dailyBuckets.values.map { b ->
                    val label = if (b.key.length == 10) FormatUtils.apiDateToDisplay(b.key) else b.key
                    bucketToRow(label, b)
                }.toMutableList()
                if (dailyRows.isNotEmpty()) {
                    dailyRows.add(bucketToRow("TOTAL PERIODE", totalBucket, isBold = true))
                }

                val auditRows = discountedReceipts.map { tx ->
                    listOf(
                        ExportCell(FormatUtils.formatDateTimeDisplay(tx.createdAt)),
                        ExportCell(tx.invoiceNumber.ifBlank { tx.id }),
                        ExportCell(tx.cashierName.ifBlank { "-" }),
                        ExportCell(tx.customerName.ifBlank { "Umum" }),
                        ExportCell(FormatUtils.formatRupiah(tx.subtotal), numericValue = tx.subtotal),
                        ExportCell(FormatUtils.formatRupiah(tx.discountAmount), numericValue = tx.discountAmount),
                        ExportCell(FormatUtils.formatRupiah(tx.redeemDiscountAmount), numericValue = tx.redeemDiscountAmount),
                        ExportCell(FormatUtils.formatRupiah(tx.taxAmount), numericValue = tx.taxAmount),
                        ExportCell(FormatUtils.formatRupiah(tx.grandTotal), numericValue = tx.grandTotal)
                    )
                }

                val totalPromoAll = totalBucket.promoDiscount + totalBucket.pointDiscount
                val totalNetSales = (totalBucket.grossSales - totalPromoAll).coerceAtLeast(0.0)
                val profitBeforeAll = totalBucket.grossSales - totalBucket.hpp
                val profitAfterAll = totalNetSales - totalBucket.hpp
                val marginBeforeAll = if (totalBucket.grossSales > 0.0) (profitBeforeAll / totalBucket.grossSales) * 100.0 else 0.0
                val marginAfterAll = if (totalNetSales > 0.0) (profitAfterAll / totalNetSales) * 100.0 else 0.0
                val marginDropPts = marginBeforeAll - marginAfterAll
                val erosionTotalPct = if (profitBeforeAll > 0.0) (totalPromoAll / profitBeforeAll) * 100.0 else 0.0
                val erosionPromoPct = if (profitBeforeAll > 0.0) (totalBucket.promoDiscount / profitBeforeAll) * 100.0 else 0.0
                val erosionPointPct = if (profitBeforeAll > 0.0) (totalBucket.pointDiscount / profitBeforeAll) * 100.0 else 0.0

                val headersMonthly = listOf(
                    "Bulan", "Struk", "Jual Kotor", "Diskon Struk", "Pot. Poin",
                    "PPN", "HPP", "Laba Awal", "Laba Akhir", "Margin Awal", "Margin Akhir", "Laba Tergerus"
                )
                val headersDaily = listOf(
                    "Tanggal", "Struk", "Jual Kotor", "Diskon Struk", "Pot. Poin",
                    "PPN", "HPP", "Laba Awal", "Laba Akhir", "Margin Awal", "Margin Akhir", "Laba Tergerus"
                )
                val erosionWeights = listOf(1.1f, 0.65f, 1.2f, 1.1f, 1.05f, 1.0f, 1.15f, 1.15f, 1.15f, 0.9f, 0.9f, 0.95f)

                ExportReportDocument(
                    fileNamePrefix = "Laporan_Pajak_Diskon_Margin",
                    title = reportType.title,
                    storeName = storeName,
                    periodLabel = periodLabel,
                    generatedAt = generatedAt,
                    summaryRows = listOf(
                        "Transaksi Selesai" to "${totalBucket.receiptCount} struk",
                        "Penjualan Kotor (Sebelum Diskon)" to FormatUtils.formatRupiah(totalBucket.grossSales),
                        "Total HPP" to FormatUtils.formatRupiah(totalBucket.hpp),
                        "Laba Kotor Awal" to "${FormatUtils.formatRupiah(profitBeforeAll)} (${fmtPct(marginBeforeAll)})",
                        "Total Diskon / Promo Struk" to FormatUtils.formatRupiah(totalBucket.promoDiscount),
                        "Total Potongan Poin" to "${FormatUtils.formatRupiah(totalBucket.pointDiscount)} (${totalBucket.pointsRedeemed} poin)",
                        "Total Beban Diskon & Poin" to FormatUtils.formatRupiah(totalPromoAll),
                        "Penjualan Bersih (Tanpa PPN)" to FormatUtils.formatRupiah(totalNetSales),
                        "Laba Kotor Akhir" to "${FormatUtils.formatRupiah(profitAfterAll)} (${fmtPct(marginAfterAll)})",
                        "Penurunan Margin (% Poin)" to "${fmtPct(marginDropPts)} (${fmtPct(marginBeforeAll)} -> ${fmtPct(marginAfterAll)})",
                        "Laba Kotor Tergerus (%)" to "${fmtPct(erosionTotalPct)} (Diskon ${fmtPct(erosionPromoPct)} + Poin ${fmtPct(erosionPointPct)})",
                        "Total Pajak (PPN Terkumpul)" to FormatUtils.formatRupiah(totalBucket.taxAmount)
                    ),
                    sections = buildList {
                        add(
                            ExportTableSection(
                                title = "Rekap Bulanan (Pajak PPN, Diskon, Poin & Erosi Margin)",
                                headers = headersMonthly,
                                columnWeights = erosionWeights,
                                rightAlignedCols = setOf(1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11),
                                rows = monthlyRows
                            )
                        )
                        add(
                            ExportTableSection(
                                title = "Rekap Harian (Pajak PPN, Diskon, Poin & Erosi Margin)",
                                headers = headersDaily,
                                columnWeights = erosionWeights,
                                rightAlignedCols = setOf(1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11),
                                rows = dailyRows
                            )
                        )
                        if (auditRows.isNotEmpty()) {
                            add(
                                ExportTableSection(
                                    title = "Rincian Struk dengan Diskon / Potongan Poin / PPN",
                                    headers = listOf("Waktu", "No. Nota", "Kasir", "Pelanggan", "Subtotal", "Diskon Struk", "Pot. Poin", "PPN", "Total Nota"),
                                    columnWeights = listOf(1.3f, 1.3f, 1.0f, 1.2f, 1.15f, 1.1f, 1.05f, 1.0f, 1.2f),
                                    rightAlignedCols = setOf(4, 5, 6, 7, 8),
                                    rows = auditRows
                                )
                            )
                        }
                    }
                )
            }

            ExportReportType.TRANSACTIONS -> {
                val txs = fetchAllTransactionsInRange(dateFrom, dateTo, state)
                val completed = txs.filter { !it.status.equals("VOID", ignoreCase = true) }
                val totalOmzet = completed.sumOf { it.grandTotal }
                val totalDiscount = completed.sumOf { it.discountAmount + it.redeemDiscountAmount }
                val totalTax = completed.sumOf { it.taxAmount }

                val rows = txs.map { tx ->
                    val txTotalDisc = tx.discountAmount + tx.redeemDiscountAmount
                    listOf(
                        ExportCell(FormatUtils.formatDateTimeDisplay(tx.createdAt)),
                        ExportCell(tx.invoiceNumber.ifBlank { tx.id }),
                        ExportCell(branchLabel(tx.branchId, tx.branchName)),
                        ExportCell(tx.cashierName.ifBlank { "-" }),
                        ExportCell(tx.customerName.ifBlank { "Umum" }),
                        ExportCell(tx.items.sumOf { it.qty }.toString(), numericValue = tx.items.sumOf { it.qty }.toDouble()),
                        ExportCell(FormatUtils.formatRupiah(tx.subtotal), numericValue = tx.subtotal),
                        ExportCell(FormatUtils.formatRupiah(txTotalDisc), numericValue = txTotalDisc),
                        ExportCell(FormatUtils.formatRupiah(tx.taxAmount), numericValue = tx.taxAmount),
                        ExportCell(FormatUtils.formatRupiah(tx.grandTotal), numericValue = tx.grandTotal),
                        ExportCell(tx.paymentMethod),
                        ExportCell(tx.status)
                    )
                }.toMutableList()
                if (rows.isNotEmpty()) {
                    rows.add(
                        listOf(
                            ExportCell("TOTAL (COMPLETED)", isBold = true),
                            ExportCell("", isBold = true),
                            ExportCell("", isBold = true),
                            ExportCell("", isBold = true),
                            ExportCell("${completed.size} nota", isBold = true),
                            ExportCell(completed.sumOf { t -> t.items.sumOf { it.qty } }.toString(), numericValue = completed.sumOf { t -> t.items.sumOf { it.qty } }.toDouble(), isBold = true),
                            ExportCell(FormatUtils.formatRupiah(completed.sumOf { it.subtotal }), numericValue = completed.sumOf { it.subtotal }, isBold = true),
                            ExportCell(FormatUtils.formatRupiah(totalDiscount), numericValue = totalDiscount, isBold = true),
                            ExportCell(FormatUtils.formatRupiah(totalTax), numericValue = totalTax, isBold = true),
                            ExportCell(FormatUtils.formatRupiah(totalOmzet), numericValue = totalOmzet, isBold = true),
                            ExportCell("", isBold = true),
                            ExportCell("", isBold = true)
                        )
                    )
                }

                ExportReportDocument(
                    fileNamePrefix = "Laporan_Transaksi",
                    title = reportType.title,
                    storeName = storeName,
                    periodLabel = periodLabel,
                    generatedAt = generatedAt,
                    summaryRows = listOf(
                        "Total Nota (Semua Status)" to "${txs.size}",
                        "Nota Selesai (COMPLETED)" to "${completed.size}",
                        "Nota VOID" to "${txs.size - completed.size}",
                        "Total Diskon" to FormatUtils.formatRupiah(totalDiscount),
                        "Total Pajak" to FormatUtils.formatRupiah(totalTax),
                        "Total Omzet Bersih" to FormatUtils.formatRupiah(totalOmzet)
                    ),
                    sections = listOf(
                        ExportTableSection(
                            title = "Daftar Transaksi",
                            headers = listOf("Waktu", "No. Nota", "Cabang", "Kasir", "Pelanggan", "Qty", "Subtotal", "Diskon", "Pajak", "Total", "Metode", "Status"),
                            columnWeights = listOf(1.25f, 1.25f, 1.05f, 0.95f, 1.05f, 0.6f, 0.95f, 0.85f, 0.85f, 1.05f, 0.85f, 0.85f),
                            rightAlignedCols = setOf(5, 6, 7, 8, 9),
                            rows = rows
                        )
                    )
                )
            }

            ExportReportType.CASHIER_SALES -> {
                val txs = fetchAllTransactionsInRange(dateFrom, dateTo, state)
                val shifts = fetchAllShiftsInRange(dateFrom, dateTo, state)

                data class CashierAgg(
                    val cashier: String,
                    var completedCount: Int = 0,
                    var voidCount: Int = 0,
                    var cashSales: Double = 0.0,
                    var nonCashSales: Double = 0.0,
                    var totalSales: Double = 0.0
                )
                val map = linkedMapOf<String, CashierAgg>()
                txs.forEach { tx ->
                    val name = tx.cashierName.ifBlank { "Kasir" }
                    val agg = map.getOrPut(name) { CashierAgg(name) }
                    if (tx.status.equals("VOID", ignoreCase = true)) {
                        agg.voidCount++
                    } else {
                        agg.completedCount++
                        agg.totalSales += tx.grandTotal
                        if (tx.paymentMethod.equals("TUNAI", ignoreCase = true)) {
                            agg.cashSales += tx.grandTotal
                        } else {
                            agg.nonCashSales += tx.grandTotal
                        }
                    }
                }
                val shiftCountByCashier = shifts.groupBy { it.cashierName.ifBlank { "Kasir" } }
                    .mapValues { it.value.size }
                shiftCountByCashier.keys.forEach { name ->
                    if (!map.containsKey(name)) map[name] = CashierAgg(name)
                }

                val cashierRows = map.values.sortedByDescending { it.totalSales }.map { agg ->
                    val sCount = shiftCountByCashier[agg.cashier] ?: 0
                    listOf(
                        ExportCell(agg.cashier),
                        ExportCell(sCount.toString(), numericValue = sCount.toDouble()),
                        ExportCell(agg.completedCount.toString(), numericValue = agg.completedCount.toDouble()),
                        ExportCell(agg.voidCount.toString(), numericValue = agg.voidCount.toDouble()),
                        ExportCell(FormatUtils.formatRupiah(agg.cashSales), numericValue = agg.cashSales),
                        ExportCell(FormatUtils.formatRupiah(agg.nonCashSales), numericValue = agg.nonCashSales),
                        ExportCell(FormatUtils.formatRupiah(agg.totalSales), numericValue = agg.totalSales)
                    )
                }.toMutableList()

                val grandCash = map.values.sumOf { it.cashSales }
                val grandNonCash = map.values.sumOf { it.nonCashSales }
                val grandTotal = map.values.sumOf { it.totalSales }
                val grandTrx = map.values.sumOf { it.completedCount }
                val grandVoid = map.values.sumOf { it.voidCount }

                if (cashierRows.isNotEmpty()) {
                    cashierRows.add(
                        listOf(
                            ExportCell("TOTAL", isBold = true),
                            ExportCell(shifts.size.toString(), numericValue = shifts.size.toDouble(), isBold = true),
                            ExportCell(grandTrx.toString(), numericValue = grandTrx.toDouble(), isBold = true),
                            ExportCell(grandVoid.toString(), numericValue = grandVoid.toDouble(), isBold = true),
                            ExportCell(FormatUtils.formatRupiah(grandCash), numericValue = grandCash, isBold = true),
                            ExportCell(FormatUtils.formatRupiah(grandNonCash), numericValue = grandNonCash, isBold = true),
                            ExportCell(FormatUtils.formatRupiah(grandTotal), numericValue = grandTotal, isBold = true)
                        )
                    )
                }

                val shiftRows = shifts.map { s ->
                    listOf(
                        ExportCell(s.cashierName.ifBlank { "Kasir" }),
                        ExportCell(FormatUtils.formatDateTimeDisplay(s.openedAt)),
                        ExportCell(FormatUtils.formatDateTimeDisplay(s.closedAt)),
                        ExportCell(s.status),
                        ExportCell(FormatUtils.formatRupiah(s.openingCash), numericValue = s.openingCash),
                        ExportCell(s.transactionCount.toString(), numericValue = s.transactionCount.toDouble()),
                        ExportCell(FormatUtils.formatRupiah(s.cashSales), numericValue = s.cashSales),
                        ExportCell(FormatUtils.formatRupiah(s.nonCashSales), numericValue = s.nonCashSales),
                        ExportCell(FormatUtils.formatRupiah(s.totalSales), numericValue = s.totalSales),
                        ExportCell(FormatUtils.formatRupiah(s.actualCash), numericValue = s.actualCash),
                        ExportCell(FormatUtils.formatRupiah(s.cashDifference), numericValue = s.cashDifference)
                    )
                }

                ExportReportDocument(
                    fileNamePrefix = "Laporan_Penjualan_Kasir",
                    title = reportType.title,
                    storeName = storeName,
                    periodLabel = periodLabel,
                    generatedAt = generatedAt,
                    summaryRows = listOf(
                        "Jumlah Kasir Aktif" to "${map.size}",
                        "Total Transaksi Selesai" to "$grandTrx",
                        "Penjualan Tunai" to FormatUtils.formatRupiah(grandCash),
                        "Penjualan Non-Tunai" to FormatUtils.formatRupiah(grandNonCash),
                        "Total Omzet Kasir" to FormatUtils.formatRupiah(grandTotal)
                    ),
                    sections = buildList {
                        add(
                            ExportTableSection(
                                title = "Rekap Penjualan per Kasir",
                                headers = listOf("Kasir", "Shift", "Trx Selesai", "Void", "Tunai", "Non-Tunai", "Total Omzet"),
                                columnWeights = listOf(1.6f, 0.7f, 0.9f, 0.7f, 1.3f, 1.3f, 1.4f),
                                rightAlignedCols = setOf(1, 2, 3, 4, 5, 6),
                                rows = cashierRows
                            )
                        )
                        if (shiftRows.isNotEmpty()) {
                            add(
                                ExportTableSection(
                                    title = "Rincian Shift Kasir",
                                    headers = listOf("Kasir", "Dibuka", "Ditutup", "Status", "Modal", "Trx", "Tunai", "Non-Tunai", "Omzet", "Fisik", "Selisih"),
                                    columnWeights = listOf(1.1f, 1.2f, 1.2f, 0.8f, 1.0f, 0.6f, 1.0f, 1.0f, 1.1f, 1.0f, 1.0f),
                                    rightAlignedCols = setOf(4, 5, 6, 7, 8, 9, 10),
                                    rows = shiftRows
                                )
                            )
                        }
                    }
                )
            }

            ExportReportType.STOCK_MUTATION -> {
                val logs = fetchAllStockLogsInRange(dateFrom, dateTo, state)
                val products = fetchAllProducts(state)
                val skuMap = products.filter { it.id.isNotBlank() && it.sku.isNotBlank() }
                    .associate { it.id to it.sku }
                val dailyRows = buildDailyStockMutations(logs, skuMap)
                    .filter { it.date.length != 10 || (it.date >= dateFrom && it.date <= dateTo) }

                val rows = dailyRows.map { r ->
                    val outText = if (r.outReturnNote.isNotBlank()) "${r.outQty} (${r.outReturnNote})" else r.outQty.toString()
                    val inText = if (r.inNote.isNotBlank()) "${r.inQty} (${r.inNote})" else r.inQty.toString()
                    listOf(
                        ExportCell(r.date),
                        ExportCell(r.sku.ifBlank { r.productId }),
                        ExportCell(r.productName),
                        ExportCell(r.openingStock.toString(), numericValue = r.openingStock.toDouble()),
                        ExportCell(r.saleQty.toString(), numericValue = r.saleQty.toDouble()),
                        ExportCell(inText, numericValue = r.inQty.toDouble()),
                        ExportCell(r.matInQty.toString(), numericValue = r.matInQty.toDouble()),
                        ExportCell(outText, numericValue = r.outQty.toDouble()),
                        ExportCell(r.matOutQty.toString(), numericValue = r.matOutQty.toDouble()),
                        ExportCell(r.opnameQty.toString(), numericValue = r.opnameQty.toDouble()),
                        ExportCell(r.voidQty.toString(), numericValue = r.voidQty.toDouble()),
                        ExportCell(r.closingStock.toString(), numericValue = r.closingStock.toDouble(), isBold = true)
                    )
                }

                ExportReportDocument(
                    fileNamePrefix = "Laporan_Mutasi_Stok",
                    title = reportType.title,
                    storeName = storeName,
                    periodLabel = periodLabel,
                    generatedAt = generatedAt,
                    summaryRows = listOf(
                        "Jumlah Baris Mutasi Harian" to "${dailyRows.size}",
                        "Total Penjualan (Sale)" to "${dailyRows.sumOf { it.saleQty }}",
                        "Total Stok Masuk (In + BL)" to "${dailyRows.sumOf { it.inQty }} (BL: ${dailyRows.sumOf { it.blInQty }})",
                        "Total MAT In (Terima Transfer)" to "${dailyRows.sumOf { it.matInQty }}",
                        "Total Keluar (Out + Retur BTA/BRP/BKE)" to "${dailyRows.sumOf { it.outQty }} (BTA:${dailyRows.sumOf { it.btaOutQty }}, BRP:${dailyRows.sumOf { it.brpOutQty }}, BKE:${dailyRows.sumOf { it.bkeOutQty }})",
                        "Total MAT Out (Kirim / Potong BL DC)" to "${dailyRows.sumOf { it.matOutQty }}",
                        "Total Selisih Opname" to "${dailyRows.sumOf { it.opnameQty }}",
                        "Total Void (Batal Transaksi)" to "${dailyRows.sumOf { it.voidQty }}"
                    ),
                    sections = listOf(
                        ExportTableSection(
                            title = "Tabel Mutasi Stok Harian (MAT In/Out & Retur Terpisah)",
                            headers = listOf("Tanggal", "SKU / ID", "Produk", "Awal", "Sale", "In (BL)", "MAT In", "Out (Retur)", "MAT Out", "Opname", "Void", "Akhir"),
                            columnWeights = listOf(1.0f, 1.1f, 1.9f, 0.7f, 0.65f, 0.9f, 0.7f, 1.1f, 0.7f, 0.75f, 0.65f, 0.75f),
                            rightAlignedCols = setOf(3, 4, 5, 6, 7, 8, 9, 10, 11),
                            rows = rows
                        )
                    )
                )
            }

            ExportReportType.OPNAME_LOSS -> {
                val logs = fetchAllStockLogsInRange(dateFrom, dateTo, state)
                val products = fetchAllProducts(state)
                val summary = buildOpnameLossSummary(logs, products)

                val rows = summary.items.map { item ->
                    val l = item.log
                    val sign = if (l.qtyChange > 0) "+" else ""
                    val statusLabel = when {
                        l.qtyChange < 0 -> "KURANG"
                        l.qtyChange > 0 -> "LEBIH"
                        else -> "SESUAI"
                    }
                    listOf(
                        ExportCell(FormatUtils.formatDateTimeDisplay(l.createdAt)),
                        ExportCell(item.sku.ifBlank { l.productId }),
                        ExportCell(l.productName.ifBlank { l.productId }),
                        ExportCell(l.stockBefore.toString(), numericValue = l.stockBefore.toDouble()),
                        ExportCell(l.stockAfter.toString(), numericValue = l.stockAfter.toDouble()),
                        ExportCell("$sign${l.qtyChange}", numericValue = l.qtyChange.toDouble()),
                        ExportCell(statusLabel),
                        ExportCell(FormatUtils.formatRupiah(item.unitCost), numericValue = item.unitCost),
                        ExportCell(FormatUtils.formatRupiah(item.potentialLossCost), numericValue = item.potentialLossCost),
                        ExportCell(FormatUtils.formatRupiah(item.potentialLossRevenue), numericValue = item.potentialLossRevenue),
                        ExportCell(l.createdBy.ifBlank { "-" }),
                        ExportCell(l.notes.ifBlank { "-" })
                    )
                }.toMutableList()

                if (rows.isNotEmpty()) {
                    val netUnit = summary.totalSurplusUnits - summary.totalShortageUnits
                    val netSign = if (netUnit > 0) "+" else ""
                    rows.add(
                        listOf(
                            ExportCell("TOTAL", isBold = true),
                            ExportCell("", isBold = true),
                            ExportCell("${summary.totalRecords} catatan", isBold = true),
                            ExportCell("", isBold = true),
                            ExportCell("", isBold = true),
                            ExportCell("$netSign$netUnit", numericValue = netUnit.toDouble(), isBold = true),
                            ExportCell("-${summary.totalShortageUnits} / +${summary.totalSurplusUnits}", isBold = true),
                            ExportCell("", isBold = true),
                            ExportCell(FormatUtils.formatRupiah(summary.totalPotentialLossCost), numericValue = summary.totalPotentialLossCost, isBold = true),
                            ExportCell(FormatUtils.formatRupiah(summary.totalPotentialLossRevenue), numericValue = summary.totalPotentialLossRevenue, isBold = true),
                            ExportCell("", isBold = true),
                            ExportCell("", isBold = true)
                        )
                    )
                }

                ExportReportDocument(
                    fileNamePrefix = "Laporan_Opname_Kerugian",
                    title = reportType.title,
                    storeName = storeName,
                    periodLabel = periodLabel,
                    generatedAt = generatedAt,
                    summaryRows = listOf(
                        "Total Catatan Opname" to "${summary.totalRecords} (${summary.shortageRecords} kurang, ${summary.surplusRecords} lebih)",
                        "Total Unit Kurang (Minus)" to "-${summary.totalShortageUnits} unit",
                        "Total Unit Lebih (Plus)" to "+${summary.totalSurplusUnits} unit",
                        "Potensi Kerugian (Modal/HPP)" to FormatUtils.formatRupiah(summary.totalPotentialLossCost),
                        "Potensi Kehilangan Omzet (Jual)" to FormatUtils.formatRupiah(summary.totalPotentialLossRevenue),
                        "Nilai Kelebihan Stok (HPP)" to FormatUtils.formatRupiah(summary.totalSurplusCost),
                        "Dampak Bersih Nilai Opname (HPP)" to FormatUtils.formatRupiah(summary.netCostImpact)
                    ),
                    sections = listOf(
                        ExportTableSection(
                            title = "Rincian Opname & Potensi Kerugian Barang",
                            headers = listOf("Waktu", "SKU", "Produk", "Sblm", "Ssdh", "Selisih", "Status", "HPP/Unit", "Potensi Rugi (HPP)", "Potensi Rugi (Jual)", "Oleh", "Catatan"),
                            columnWeights = listOf(1.2f, 1.1f, 1.8f, 0.6f, 0.6f, 0.7f, 0.8f, 1.0f, 1.2f, 1.2f, 1.0f, 1.4f),
                            rightAlignedCols = setOf(3, 4, 5, 7, 8, 9),
                            rows = rows
                        )
                    )
                )
            }

            ExportReportType.PRODUCT_STOCK -> {
                val products = fetchAllProducts(state).sortedBy { it.name.lowercase() }
                val totalUnits = products.sumOf { it.stock }
                val totalAssetHpp = products.sumOf { it.stock * it.costPrice }
                val totalSellValue = products.sumOf { it.stock * it.sellPrice }
                val lowCount = products.count { it.isLowStock }

                val rows = products.map { p ->
                    val assetHpp = p.stock * p.costPrice
                    val status = if (p.isLowStock) "MENIPIS" else "AMAN"
                    listOf(
                        ExportCell(p.sku.ifBlank { p.id }),
                        ExportCell(p.name),
                        ExportCell(p.category.ifBlank { "Umum" }),
                        ExportCell(p.unit.ifBlank { "pcs" }),
                        ExportCell(FormatUtils.formatRupiah(p.costPrice), numericValue = p.costPrice),
                        ExportCell(FormatUtils.formatRupiah(p.sellPrice), numericValue = p.sellPrice),
                        ExportCell(p.stock.toString(), numericValue = p.stock.toDouble()),
                        ExportCell(p.minStock.toString(), numericValue = p.minStock.toDouble()),
                        ExportCell(FormatUtils.formatRupiah(assetHpp), numericValue = assetHpp),
                        ExportCell(status)
                    )
                }.toMutableList()
                if (rows.isNotEmpty()) {
                    rows.add(
                        listOf(
                            ExportCell("TOTAL", isBold = true),
                            ExportCell("${products.size} produk", isBold = true),
                            ExportCell("", isBold = true),
                            ExportCell("", isBold = true),
                            ExportCell("", isBold = true),
                            ExportCell("", isBold = true),
                            ExportCell(totalUnits.toString(), numericValue = totalUnits.toDouble(), isBold = true),
                            ExportCell("", isBold = true),
                            ExportCell(FormatUtils.formatRupiah(totalAssetHpp), numericValue = totalAssetHpp, isBold = true),
                            ExportCell("$lowCount menipis", isBold = true)
                        )
                    )
                }

                ExportReportDocument(
                    fileNamePrefix = "Laporan_Stok_Produk",
                    title = reportType.title,
                    storeName = storeName,
                    periodLabel = periodLabel,
                    generatedAt = generatedAt,
                    summaryRows = listOf(
                        "Total Produk" to "${products.size}",
                        "Produk Stok Menipis" to "$lowCount",
                        "Total Unit Tersedia" to "$totalUnits",
                        "Total Nilai Aset (HPP)" to FormatUtils.formatRupiah(totalAssetHpp),
                        "Potensi Nilai Jual" to FormatUtils.formatRupiah(totalSellValue)
                    ),
                    sections = listOf(
                        ExportTableSection(
                            title = "Daftar Stok & Nilai Aset Produk",
                            headers = listOf("SKU / ID", "Nama Produk", "Kategori", "Satuan", "HPP", "Harga Jual", "Stok", "Min", "Nilai HPP", "Status"),
                            columnWeights = listOf(1.2f, 2.0f, 1.0f, 0.7f, 1.0f, 1.0f, 0.7f, 0.6f, 1.2f, 0.9f),
                            rightAlignedCols = setOf(4, 5, 6, 7, 8),
                            rows = rows
                        )
                    )
                )
            }

            ExportReportType.EXPENSES -> {
                val expenses = fetchAllExpensesInRange(dateFrom, dateTo, state)
                val opexTotal = expenses.filterNot { it.isStockCapitalFlow }.sumOf { it.amount }
                val stockFlowTotal = expenses.filter { it.isStockCapitalFlow }.sumOf { it.amount }
                val totalExp = expenses.sumOf { it.amount }
                val rows = expenses.map { e ->
                    val typeTag = if (e.isStockCapitalFlow) "Modal Stok" else "OPEX"
                    listOf(
                        ExportCell(FormatUtils.apiDateToDisplay(e.expenseDate.ifBlank { FormatUtils.toApiDateKey(e.createdAt) })),
                        ExportCell(branchLabel(e.branchId, e.branchName)),
                        ExportCell("${e.category} [$typeTag]"),
                        ExportCell(e.description.ifBlank { "-" }),
                        ExportCell(e.createdBy.ifBlank { "-" }),
                        ExportCell(FormatUtils.formatRupiah(e.amount), numericValue = e.amount)
                    )
                }.toMutableList()
                if (rows.isNotEmpty()) {
                    rows.add(
                        listOf(
                            ExportCell("TOTAL ARUS KAS KELUAR", isBold = true),
                            ExportCell("", isBold = true),
                            ExportCell("", isBold = true),
                            ExportCell("${expenses.size} catatan", isBold = true),
                            ExportCell("", isBold = true),
                            ExportCell(FormatUtils.formatRupiah(totalExp), numericValue = totalExp, isBold = true)
                        )
                    )
                }

                ExportReportDocument(
                    fileNamePrefix = "Laporan_Pengeluaran",
                    title = reportType.title,
                    storeName = storeName,
                    periodLabel = periodLabel,
                    generatedAt = generatedAt,
                    summaryRows = listOf(
                        "Jumlah Catatan" to "${expenses.size}",
                        "Biaya Operasional (OPEX)" to FormatUtils.formatRupiah(opexTotal),
                        "Arus Kas Modal Stok (Non-OPEX)" to FormatUtils.formatRupiah(stockFlowTotal),
                        "Total Arus Kas Keluar" to FormatUtils.formatRupiah(totalExp)
                    ),
                    sections = listOf(
                        ExportTableSection(
                            title = "Daftar Pengeluaran & Arus Kas Keluar",
                            headers = listOf("Tanggal", "Cabang", "Kategori", "Deskripsi", "Oleh", "Nominal"),
                            columnWeights = listOf(1.0f, 1.1f, 1.35f, 2.0f, 0.95f, 1.25f),
                            rightAlignedCols = setOf(5),
                            rows = rows
                        )
                    )
                )
            }

            ExportReportType.SUPPLIER_PURCHASES -> {
                val invoices = fetchAllSupplierInvoicesInRange(dateFrom, dateTo, state)
                val totalPurchase = invoices.sumOf { it.totalAmount }
                val totalPaid = invoices.sumOf { it.paidAmount }
                val totalDebt = invoices.sumOf { it.remainingDebt }
                val totalQty = invoices.sumOf { it.totalQty }
                val expenseInvoices = invoices.filter { it.recordAsExpense }

                data class SupAgg(
                    val name: String,
                    var invoiceCount: Int = 0,
                    var qty: Int = 0,
                    var paid: Double = 0.0,
                    var debt: Double = 0.0,
                    var total: Double = 0.0
                )
                val bySupplier = linkedMapOf<String, SupAgg>()
                invoices.forEach { inv ->
                    val sName = inv.supplierName.ifBlank { inv.supplierId.ifBlank { "Supplier" } }
                    val agg = bySupplier.getOrPut(sName) { SupAgg(sName) }
                    agg.invoiceCount++
                    agg.qty += inv.totalQty
                    agg.paid += inv.paidAmount
                    agg.debt += inv.remainingDebt
                    agg.total += inv.totalAmount
                }

                val supplierRows = bySupplier.values
                    .sortedByDescending { it.total }
                    .map { agg ->
                        listOf(
                            ExportCell(agg.name),
                            ExportCell(agg.invoiceCount.toString(), numericValue = agg.invoiceCount.toDouble()),
                            ExportCell(agg.qty.toString(), numericValue = agg.qty.toDouble()),
                            ExportCell(FormatUtils.formatRupiah(agg.paid), numericValue = agg.paid),
                            ExportCell(FormatUtils.formatRupiah(agg.debt), numericValue = agg.debt),
                            ExportCell(FormatUtils.formatRupiah(agg.total), numericValue = agg.total)
                        )
                    }.toMutableList()
                if (supplierRows.isNotEmpty()) {
                    supplierRows.add(
                        listOf(
                            ExportCell("TOTAL", isBold = true),
                            ExportCell(invoices.size.toString(), numericValue = invoices.size.toDouble(), isBold = true),
                            ExportCell(totalQty.toString(), numericValue = totalQty.toDouble(), isBold = true),
                            ExportCell(FormatUtils.formatRupiah(totalPaid), numericValue = totalPaid, isBold = true),
                            ExportCell(FormatUtils.formatRupiah(totalDebt), numericValue = totalDebt, isBold = true),
                            ExportCell(FormatUtils.formatRupiah(totalPurchase), numericValue = totalPurchase, isBold = true)
                        )
                    )
                }

                val invoiceRows = invoices.map { inv ->
                    val statusLabel = when {
                        inv.isPaid -> "LUNAS"
                        inv.paidAmount > 0.01 -> "CICIL"
                        else -> "TEMPO"
                    }
                    listOf(
                        ExportCell(FormatUtils.apiDateToDisplay(inv.invoiceDate.ifBlank { inv.createdAt })),
                        ExportCell(inv.invoiceNumber.ifBlank { inv.id }),
                        ExportCell(inv.supplierName.ifBlank { inv.supplierId }),
                        ExportCell(statusLabel),
                        ExportCell(if (inv.dueDate.isNotBlank()) FormatUtils.apiDateToDisplay(inv.dueDate) else "-"),
                        ExportCell(inv.totalQty.toString(), numericValue = inv.totalQty.toDouble()),
                        ExportCell(FormatUtils.formatRupiah(inv.totalAmount), numericValue = inv.totalAmount),
                        ExportCell(FormatUtils.formatRupiah(inv.paidAmount), numericValue = inv.paidAmount),
                        ExportCell(FormatUtils.formatRupiah(inv.remainingDebt), numericValue = inv.remainingDebt),
                        ExportCell(inv.notes.ifBlank { "-" })
                    )
                }.toMutableList()
                if (invoiceRows.isNotEmpty()) {
                    invoiceRows.add(
                        listOf(
                            ExportCell("TOTAL", isBold = true),
                            ExportCell("${invoices.size} faktur", isBold = true),
                            ExportCell("", isBold = true),
                            ExportCell("", isBold = true),
                            ExportCell("", isBold = true),
                            ExportCell(totalQty.toString(), numericValue = totalQty.toDouble(), isBold = true),
                            ExportCell(FormatUtils.formatRupiah(totalPurchase), numericValue = totalPurchase, isBold = true),
                            ExportCell(FormatUtils.formatRupiah(totalPaid), numericValue = totalPaid, isBold = true),
                            ExportCell(FormatUtils.formatRupiah(totalDebt), numericValue = totalDebt, isBold = true),
                            ExportCell("", isBold = true)
                        )
                    )
                }

                val itemRows = mutableListOf<List<ExportCell>>()
                invoices.forEach { inv ->
                    val invDateDisplay = FormatUtils.apiDateToDisplay(inv.invoiceDate.ifBlank { inv.createdAt })
                    val invNo = inv.invoiceNumber.ifBlank { inv.id }
                    val supName = inv.supplierName.ifBlank { inv.supplierId }
                    inv.items.forEach { item ->
                        itemRows.add(
                            listOf(
                                ExportCell(invDateDisplay),
                                ExportCell(invNo),
                                ExportCell(supName),
                                ExportCell(item.sku.ifBlank { item.productId }),
                                ExportCell(item.productName),
                                ExportCell(item.qty.toString(), numericValue = item.qty.toDouble()),
                                ExportCell(item.unit.ifBlank { "pcs" }),
                                ExportCell(FormatUtils.formatRupiah(item.previousCostPrice), numericValue = item.previousCostPrice),
                                ExportCell(FormatUtils.formatRupiah(item.costPrice), numericValue = item.costPrice),
                                ExportCell(FormatUtils.formatRupiah(item.subtotal), numericValue = item.subtotal)
                            )
                        )
                    }
                }
                if (itemRows.isNotEmpty()) {
                    itemRows.add(
                        listOf(
                            ExportCell("TOTAL", isBold = true),
                            ExportCell("", isBold = true),
                            ExportCell("", isBold = true),
                            ExportCell("", isBold = true),
                            ExportCell("${itemRows.size} baris", isBold = true),
                            ExportCell(totalQty.toString(), numericValue = totalQty.toDouble(), isBold = true),
                            ExportCell("", isBold = true),
                            ExportCell("", isBold = true),
                            ExportCell("", isBold = true),
                            ExportCell(FormatUtils.formatRupiah(totalPurchase), numericValue = totalPurchase, isBold = true)
                        )
                    )
                }

                ExportReportDocument(
                    fileNamePrefix = "Laporan_Pembelian_Supplier",
                    title = reportType.title,
                    storeName = storeName,
                    periodLabel = periodLabel,
                    generatedAt = generatedAt,
                    summaryRows = listOf(
                        "Jumlah Faktur Masuk" to "${invoices.size}",
                        "Jumlah Supplier" to "${bySupplier.size}",
                        "Total Unit Masuk" to "+$totalQty",
                        "Total Nilai Pembelian" to FormatUtils.formatRupiah(totalPurchase),
                        "Total Sudah Dibayar" to FormatUtils.formatRupiah(totalPaid),
                        "Total Sisa Hutang Tempo" to FormatUtils.formatRupiah(totalDebt),
                        "Faktur Tercatat ke Arus Kas" to "${expenseInvoices.size} faktur"
                    ),
                    sections = listOf(
                        ExportTableSection(
                            title = "Rekap Pembelian per Supplier",
                            headers = listOf("Supplier", "Jml Faktur", "Total Qty", "Dibayar", "Sisa Hutang", "Total Pembelian"),
                            columnWeights = listOf(1.8f, 0.8f, 0.8f, 1.2f, 1.2f, 1.3f),
                            rightAlignedCols = setOf(1, 2, 3, 4, 5),
                            rows = supplierRows
                        ),
                        ExportTableSection(
                            title = "Daftar Faktur Pembelian Supplier",
                            headers = listOf("Tgl Faktur", "No. Faktur", "Supplier", "Status", "Jatuh Tempo", "Qty", "Total", "Dibayar", "Sisa Hutang", "Catatan"),
                            columnWeights = listOf(0.95f, 1.1f, 1.4f, 0.75f, 0.95f, 0.65f, 1.15f, 1.15f, 1.15f, 1.1f),
                            rightAlignedCols = setOf(5, 6, 7, 8),
                            rows = invoiceRows
                        ),
                        ExportTableSection(
                            title = "Rincian Barang per Faktur",
                            headers = listOf("Tgl Faktur", "No. Faktur", "Supplier", "SKU", "Nama Produk", "Qty", "Sat", "HPP Sblm", "HPP Beli", "Subtotal"),
                            columnWeights = listOf(1.0f, 1.1f, 1.4f, 1.0f, 1.8f, 0.6f, 0.6f, 1.0f, 1.0f, 1.2f),
                            rightAlignedCols = setOf(5, 7, 8, 9),
                            rows = itemRows
                        )
                    )
                )
            }

            ExportReportType.SUPPLIER_DEBTS -> {
                val allInvoices = try {
                    repository.getSupplierInvoices(isOnline = state.isOnline)
                } catch (e: ApiException) {
                    if (e.isNetworkError && state.supplierInvoices.isNotEmpty()) state.supplierInvoices else throw e
                }
                val todayApi = FormatUtils.todayApiDate()
                val tempoInvoices = allInvoices.filter { inv ->
                    !inv.isPaid || inv.dueDate.isNotBlank() || inv.paymentStatus != "PAID"
                }
                val unpaidInvoices = tempoInvoices.filter { !it.isPaid }
                val overdueInvoices = unpaidInvoices.filter { it.isOverdue(todayApi) }
                val payments = fetchAllSupplierDebtPaymentsInRange(dateFrom, dateTo, state)

                val totalTempoAmount = tempoInvoices.sumOf { it.totalAmount }
                val totalPaidAll = tempoInvoices.sumOf { it.paidAmount }
                val totalOutstanding = unpaidInvoices.sumOf { it.remainingDebt }
                val totalPaymentsInRange = payments.sumOf { it.amount }

                data class DebtSupAgg(
                    val name: String,
                    var openInvoices: Int = 0,
                    var overdueCount: Int = 0,
                    var totalAmount: Double = 0.0,
                    var paidAmount: Double = 0.0,
                    var remainingDebt: Double = 0.0
                )
                val bySupplier = linkedMapOf<String, DebtSupAgg>()
                unpaidInvoices.forEach { inv ->
                    val sName = inv.supplierName.ifBlank { inv.supplierId.ifBlank { "Supplier" } }
                    val agg = bySupplier.getOrPut(sName) { DebtSupAgg(sName) }
                    agg.openInvoices++
                    if (inv.isOverdue(todayApi)) agg.overdueCount++
                    agg.totalAmount += inv.totalAmount
                    agg.paidAmount += inv.paidAmount
                    agg.remainingDebt += inv.remainingDebt
                }

                val supplierDebtRows = bySupplier.values
                    .sortedByDescending { it.remainingDebt }
                    .map { agg ->
                        listOf(
                            ExportCell(agg.name),
                            ExportCell(agg.openInvoices.toString(), numericValue = agg.openInvoices.toDouble()),
                            ExportCell(agg.overdueCount.toString(), numericValue = agg.overdueCount.toDouble()),
                            ExportCell(FormatUtils.formatRupiah(agg.totalAmount), numericValue = agg.totalAmount),
                            ExportCell(FormatUtils.formatRupiah(agg.paidAmount), numericValue = agg.paidAmount),
                            ExportCell(FormatUtils.formatRupiah(agg.remainingDebt), numericValue = agg.remainingDebt, isBold = true)
                        )
                    }.toMutableList()
                if (supplierDebtRows.isNotEmpty()) {
                    supplierDebtRows.add(
                        listOf(
                            ExportCell("TOTAL HUTANG AKTIF", isBold = true),
                            ExportCell(unpaidInvoices.size.toString(), numericValue = unpaidInvoices.size.toDouble(), isBold = true),
                            ExportCell(overdueInvoices.size.toString(), numericValue = overdueInvoices.size.toDouble(), isBold = true),
                            ExportCell(FormatUtils.formatRupiah(unpaidInvoices.sumOf { it.totalAmount }), numericValue = unpaidInvoices.sumOf { it.totalAmount }, isBold = true),
                            ExportCell(FormatUtils.formatRupiah(unpaidInvoices.sumOf { it.paidAmount }), numericValue = unpaidInvoices.sumOf { it.paidAmount }, isBold = true),
                            ExportCell(FormatUtils.formatRupiah(totalOutstanding), numericValue = totalOutstanding, isBold = true)
                        )
                    )
                }

                val invoiceRows = tempoInvoices.map { inv ->
                    val statusLabel = when {
                        inv.isPaid -> "LUNAS"
                        inv.isOverdue(todayApi) -> "JATUH TEMPO"
                        inv.paidAmount > 0.01 -> "CICIL"
                        else -> "BELUM LUNAS"
                    }
                    listOf(
                        ExportCell(FormatUtils.apiDateToDisplay(inv.invoiceDate.ifBlank { inv.createdAt })),
                        ExportCell(inv.invoiceNumber.ifBlank { inv.id }),
                        ExportCell(inv.supplierName.ifBlank { inv.supplierId }),
                        ExportCell(if (inv.dueDate.isNotBlank()) FormatUtils.apiDateToDisplay(inv.dueDate) else "-"),
                        ExportCell(statusLabel),
                        ExportCell(FormatUtils.formatRupiah(inv.totalAmount), numericValue = inv.totalAmount),
                        ExportCell(FormatUtils.formatRupiah(inv.paidAmount), numericValue = inv.paidAmount),
                        ExportCell(FormatUtils.formatRupiah(inv.remainingDebt), numericValue = inv.remainingDebt)
                    )
                }.toMutableList()
                if (invoiceRows.isNotEmpty()) {
                    invoiceRows.add(
                        listOf(
                            ExportCell("TOTAL", isBold = true),
                            ExportCell("${tempoInvoices.size} faktur", isBold = true),
                            ExportCell("", isBold = true),
                            ExportCell("", isBold = true),
                            ExportCell("", isBold = true),
                            ExportCell(FormatUtils.formatRupiah(totalTempoAmount), numericValue = totalTempoAmount, isBold = true),
                            ExportCell(FormatUtils.formatRupiah(totalPaidAll), numericValue = totalPaidAll, isBold = true),
                            ExportCell(FormatUtils.formatRupiah(totalOutstanding), numericValue = totalOutstanding, isBold = true)
                        )
                    )
                }

                val paymentRows = payments.map { pay ->
                    listOf(
                        ExportCell(FormatUtils.apiDateToDisplay(pay.paymentDate.ifBlank { pay.createdAt })),
                        ExportCell(pay.paymentNumber.ifBlank { pay.id }),
                        ExportCell(pay.invoiceNumber.ifBlank { pay.invoiceId }),
                        ExportCell(pay.supplierName.ifBlank { pay.supplierId }),
                        ExportCell(pay.paymentMethod),
                        ExportCell(FormatUtils.formatRupiah(pay.amount), numericValue = pay.amount),
                        ExportCell(pay.notes.ifBlank { "-" })
                    )
                }.toMutableList()
                if (paymentRows.isNotEmpty()) {
                    paymentRows.add(
                        listOf(
                            ExportCell("TOTAL CICILAN PERIODE", isBold = true),
                            ExportCell("${payments.size} bayar", isBold = true),
                            ExportCell("", isBold = true),
                            ExportCell("", isBold = true),
                            ExportCell("", isBold = true),
                            ExportCell(FormatUtils.formatRupiah(totalPaymentsInRange), numericValue = totalPaymentsInRange, isBold = true),
                            ExportCell("", isBold = true)
                        )
                    )
                }

                ExportReportDocument(
                    fileNamePrefix = "Laporan_Hutang_Supplier",
                    title = reportType.title,
                    storeName = storeName,
                    periodLabel = periodLabel,
                    generatedAt = generatedAt,
                    summaryRows = listOf(
                        "Faktur Belum Lunas" to "${unpaidInvoices.size} faktur",
                        "Faktur Jatuh Tempo" to "${overdueInvoices.size} faktur",
                        "Total Sisa Hutang Aktif" to FormatUtils.formatRupiah(totalOutstanding),
                        "Pembayaran Hutang (Periode)" to "${payments.size} transaksi (${FormatUtils.formatRupiah(totalPaymentsInRange)})"
                    ),
                    sections = buildList {
                        add(
                            ExportTableSection(
                                title = "Rekap Sisa Hutang per Supplier",
                                headers = listOf("Supplier", "Faktur Aktif", "Jatuh Tempo", "Total Faktur", "Dibayar", "Sisa Hutang"),
                                columnWeights = listOf(1.8f, 0.85f, 0.85f, 1.2f, 1.2f, 1.3f),
                                rightAlignedCols = setOf(1, 2, 3, 4, 5),
                                rows = supplierDebtRows
                            )
                        )
                        add(
                            ExportTableSection(
                                title = "Daftar Faktur Tempo Supplier",
                                headers = listOf("Tgl Faktur", "No. Faktur", "Supplier", "Jatuh Tempo", "Status", "Total", "Dibayar", "Sisa Hutang"),
                                columnWeights = listOf(0.95f, 1.15f, 1.4f, 0.95f, 0.95f, 1.15f, 1.15f, 1.15f),
                                rightAlignedCols = setOf(5, 6, 7),
                                rows = invoiceRows
                            )
                        )
                        if (paymentRows.isNotEmpty()) {
                            add(
                                ExportTableSection(
                                    title = "Riwayat Pembayaran & Cicilan Hutang (Periode Dipilih)",
                                    headers = listOf("Tgl Bayar", "No. Bayar", "No. Faktur", "Supplier", "Metode", "Nominal", "Catatan"),
                                    columnWeights = listOf(0.95f, 1.15f, 1.1f, 1.35f, 0.8f, 1.2f, 1.3f),
                                    rightAlignedCols = setOf(5),
                                    rows = paymentRows
                                )
                            )
                        }
                    }
                )
            }

            ExportReportType.SUPPLIER_RETURNS -> {
                val returns = fetchAllSupplierReturnsInRange(dateFrom, dateTo, state)
                val totalReturnAmount = returns.sumOf { it.totalAmount }
                val totalQty = returns.sumOf { it.totalQty }
                val refundReturns = returns.filter { it.recordAsExpenseRefund }
                val refundTotal = refundReturns.sumOf { it.totalAmount }

                data class SupRetAgg(
                    val name: String,
                    var returnCount: Int = 0,
                    var qty: Int = 0,
                    var refundCount: Int = 0,
                    var total: Double = 0.0
                )
                val bySupplier = linkedMapOf<String, SupRetAgg>()
                returns.forEach { ret ->
                    val sName = ret.supplierName.ifBlank { ret.supplierId.ifBlank { "Supplier" } }
                    val agg = bySupplier.getOrPut(sName) { SupRetAgg(sName) }
                    agg.returnCount++
                    agg.qty += ret.totalQty
                    if (ret.recordAsExpenseRefund) agg.refundCount++
                    agg.total += ret.totalAmount
                }

                val supplierRows = bySupplier.values
                    .sortedByDescending { it.total }
                    .map { agg ->
                        listOf(
                            ExportCell(agg.name),
                            ExportCell(agg.returnCount.toString(), numericValue = agg.returnCount.toDouble()),
                            ExportCell(agg.qty.toString(), numericValue = agg.qty.toDouble()),
                            ExportCell("${agg.refundCount} nota", numericValue = agg.refundCount.toDouble()),
                            ExportCell(FormatUtils.formatRupiah(agg.total), numericValue = agg.total)
                        )
                    }.toMutableList()
                if (supplierRows.isNotEmpty()) {
                    supplierRows.add(
                        listOf(
                            ExportCell("TOTAL", isBold = true),
                            ExportCell(returns.size.toString(), numericValue = returns.size.toDouble(), isBold = true),
                            ExportCell(totalQty.toString(), numericValue = totalQty.toDouble(), isBold = true),
                            ExportCell("${refundReturns.size} nota", numericValue = refundReturns.size.toDouble(), isBold = true),
                            ExportCell(FormatUtils.formatRupiah(totalReturnAmount), numericValue = totalReturnAmount, isBold = true)
                        )
                    )
                }

                val returnRows = returns.map { ret ->
                    listOf(
                        ExportCell(FormatUtils.apiDateToDisplay(ret.returnDate.ifBlank { ret.createdAt })),
                        ExportCell(ret.returnNumber.ifBlank { ret.id }),
                        ExportCell(ret.invoiceNumber.ifBlank { "Tanpa Faktur" }),
                        ExportCell(ret.supplierName.ifBlank { ret.supplierId }),
                        ExportCell(ret.items.size.toString(), numericValue = ret.items.size.toDouble()),
                        ExportCell(ret.totalQty.toString(), numericValue = ret.totalQty.toDouble()),
                        ExportCell(FormatUtils.formatRupiah(ret.totalAmount), numericValue = ret.totalAmount),
                        ExportCell(if (ret.recordAsExpenseRefund) "Ya (${ret.expenseId})" else "Tidak"),
                        ExportCell(ret.reason.ifBlank { "-" }),
                        ExportCell(ret.createdBy.ifBlank { "-" })
                    )
                }.toMutableList()
                if (returnRows.isNotEmpty()) {
                    returnRows.add(
                        listOf(
                            ExportCell("TOTAL", isBold = true),
                            ExportCell("${returns.size} nota", isBold = true),
                            ExportCell("", isBold = true),
                            ExportCell("", isBold = true),
                            ExportCell(returns.sumOf { it.items.size }.toString(), numericValue = returns.sumOf { it.items.size }.toDouble(), isBold = true),
                            ExportCell(totalQty.toString(), numericValue = totalQty.toDouble(), isBold = true),
                            ExportCell(FormatUtils.formatRupiah(totalReturnAmount), numericValue = totalReturnAmount, isBold = true),
                            ExportCell("", isBold = true),
                            ExportCell("", isBold = true),
                            ExportCell("", isBold = true)
                        )
                    )
                }

                val itemRows = mutableListOf<List<ExportCell>>()
                returns.forEach { ret ->
                    val retDateDisplay = FormatUtils.apiDateToDisplay(ret.returnDate.ifBlank { ret.createdAt })
                    val retNo = ret.returnNumber.ifBlank { ret.id }
                    val invNo = ret.invoiceNumber.ifBlank { "-" }
                    val supName = ret.supplierName.ifBlank { ret.supplierId }
                    ret.items.forEach { item ->
                        itemRows.add(
                            listOf(
                                ExportCell(retDateDisplay),
                                ExportCell(retNo),
                                ExportCell(invNo),
                                ExportCell(supName),
                                ExportCell(item.sku.ifBlank { item.productId }),
                                ExportCell(item.productName),
                                ExportCell(item.qty.toString(), numericValue = item.qty.toDouble()),
                                ExportCell(item.unit.ifBlank { "pcs" }),
                                ExportCell(FormatUtils.formatRupiah(item.costPrice), numericValue = item.costPrice),
                                ExportCell(FormatUtils.formatRupiah(item.subtotal), numericValue = item.subtotal)
                            )
                        )
                    }
                }
                if (itemRows.isNotEmpty()) {
                    itemRows.add(
                        listOf(
                            ExportCell("TOTAL", isBold = true),
                            ExportCell("", isBold = true),
                            ExportCell("", isBold = true),
                            ExportCell("", isBold = true),
                            ExportCell("", isBold = true),
                            ExportCell("${itemRows.size} baris", isBold = true),
                            ExportCell(totalQty.toString(), numericValue = totalQty.toDouble(), isBold = true),
                            ExportCell("", isBold = true),
                            ExportCell("", isBold = true),
                            ExportCell(FormatUtils.formatRupiah(totalReturnAmount), numericValue = totalReturnAmount, isBold = true)
                        )
                    )
                }

                ExportReportDocument(
                    fileNamePrefix = "Laporan_Retur_Supplier",
                    title = reportType.title,
                    storeName = storeName,
                    periodLabel = periodLabel,
                    generatedAt = generatedAt,
                    summaryRows = listOf(
                        "Jumlah Nota Retur" to "${returns.size}",
                        "Jumlah Supplier" to "${bySupplier.size}",
                        "Total Unit Diretur" to "-$totalQty",
                        "Total Nilai Retur" to FormatUtils.formatRupiah(totalReturnAmount),
                        "Tercatat Refund Pengeluaran" to "${refundReturns.size} nota (${FormatUtils.formatRupiah(refundTotal)})"
                    ),
                    sections = listOf(
                        ExportTableSection(
                            title = "Rekap Retur per Supplier",
                            headers = listOf("Supplier", "Jml Retur", "Total Qty", "Refund Biaya", "Total Nilai Retur"),
                            columnWeights = listOf(2.0f, 0.9f, 0.9f, 1.1f, 1.4f),
                            rightAlignedCols = setOf(1, 2, 3, 4),
                            rows = supplierRows
                        ),
                        ExportTableSection(
                            title = "Daftar Nota Retur Supplier",
                            headers = listOf("Tgl Retur", "No. Retur", "Ref Faktur", "Supplier", "SKU", "Qty", "Nilai Retur", "Refund", "Alasan", "Oleh"),
                            columnWeights = listOf(1.0f, 1.1f, 1.1f, 1.4f, 0.6f, 0.7f, 1.2f, 1.0f, 1.3f, 0.9f),
                            rightAlignedCols = setOf(4, 5, 6),
                            rows = returnRows
                        ),
                        ExportTableSection(
                            title = "Rincian Barang Retur",
                            headers = listOf("Tgl Retur", "No. Retur", "Ref Faktur", "Supplier", "SKU", "Nama Produk", "Qty", "Sat", "HPP Satuan", "Subtotal"),
                            columnWeights = listOf(1.0f, 1.1f, 1.0f, 1.3f, 1.0f, 1.8f, 0.6f, 0.6f, 1.0f, 1.2f),
                            rightAlignedCols = setOf(6, 8, 9),
                            rows = itemRows
                        )
                    )
                )
            }

            ExportReportType.BRANCH_CONSOLIDATED -> {
                val items = repository.getBranchConsolidatedReport(dateFrom, dateTo, state.isOnline)
                val totalTx = items.sumOf { it.transactionCount }
                val totalRev = items.sumOf { it.totalRevenue }
                val totalHpp = items.sumOf { it.totalCost }
                val totalGp = items.sumOf { it.grossProfit }
                val totalOpex = items.sumOf { it.totalExpenses }
                val totalNp = items.sumOf { it.netProfit }
                val totalStockVal = items.sumOf { it.stockAssetValue }
                val totalLowStock = items.sumOf { it.lowStockCount }
                val overallMargin = if (totalRev > 0.0) (totalGp / totalRev) * 100.0 else 0.0

                val rows = items.map { br ->
                    val actualMargin = if (br.totalRevenue > 0.0) (br.grossProfit / br.totalRevenue) * 100.0 else 0.0
                    listOf(
                        ExportCell(br.branchCode),
                        ExportCell(br.branchName),
                        ExportCell("${br.clusterName} (${String.format(FormatUtils.localeId, "%.0f%%", br.targetGrossMarginPercent)})"),
                        ExportCell(br.sodEodStatus),
                        ExportCell(br.transactionCount.toString(), numericValue = br.transactionCount.toDouble()),
                        ExportCell(FormatUtils.formatRupiah(br.totalRevenue), numericValue = br.totalRevenue),
                        ExportCell(FormatUtils.formatRupiah(br.totalCost), numericValue = br.totalCost),
                        ExportCell(FormatUtils.formatRupiah(br.grossProfit), numericValue = br.grossProfit),
                        ExportCell(String.format(FormatUtils.localeId, "%.1f%%", actualMargin)),
                        ExportCell(FormatUtils.formatRupiah(br.totalExpenses), numericValue = br.totalExpenses),
                        ExportCell(FormatUtils.formatRupiah(br.netProfit), numericValue = br.netProfit, isBold = true),
                        ExportCell(FormatUtils.formatRupiah(br.stockAssetValue), numericValue = br.stockAssetValue),
                        ExportCell(br.lowStockCount.toString(), numericValue = br.lowStockCount.toDouble())
                    )
                }.toMutableList()

                if (rows.isNotEmpty()) {
                    rows.add(
                        listOf(
                            ExportCell("TOTAL", isBold = true),
                            ExportCell("${items.size} cabang", isBold = true),
                            ExportCell("", isBold = true),
                            ExportCell("", isBold = true),
                            ExportCell(totalTx.toString(), numericValue = totalTx.toDouble(), isBold = true),
                            ExportCell(FormatUtils.formatRupiah(totalRev), numericValue = totalRev, isBold = true),
                            ExportCell(FormatUtils.formatRupiah(totalHpp), numericValue = totalHpp, isBold = true),
                            ExportCell(FormatUtils.formatRupiah(totalGp), numericValue = totalGp, isBold = true),
                            ExportCell(String.format(FormatUtils.localeId, "%.1f%%", overallMargin), isBold = true),
                            ExportCell(FormatUtils.formatRupiah(totalOpex), numericValue = totalOpex, isBold = true),
                            ExportCell(FormatUtils.formatRupiah(totalNp), numericValue = totalNp, isBold = true),
                            ExportCell(FormatUtils.formatRupiah(totalStockVal), numericValue = totalStockVal, isBold = true),
                            ExportCell(totalLowStock.toString(), numericValue = totalLowStock.toDouble(), isBold = true)
                        )
                    )
                }

                ExportReportDocument(
                    fileNamePrefix = "Laporan_Konsolidasi_Cabang",
                    title = reportType.title,
                    storeName = "$baseName (Konsolidasi Semua Cabang)",
                    periodLabel = periodLabel,
                    generatedAt = generatedAt,
                    summaryRows = listOf(
                        "Jumlah Cabang Aktif" to "${items.size} cabang",
                        "Total Transaksi Gabungan" to "$totalTx struk",
                        "Total Omzet Gabungan" to FormatUtils.formatRupiah(totalRev),
                        "Total HPP Gabungan" to FormatUtils.formatRupiah(totalHpp),
                        "Total Laba Kotor" to "${FormatUtils.formatRupiah(totalGp)} (${String.format(FormatUtils.localeId, "%.2f%%", overallMargin)})",
                        "Total Biaya Operasional (OPEX)" to FormatUtils.formatRupiah(totalOpex),
                        "Total Laba Bersih Gabungan" to FormatUtils.formatRupiah(totalNp),
                        "Total Nilai Aset Stok Semua Cabang" to FormatUtils.formatRupiah(totalStockVal)
                    ),
                    sections = listOf(
                        ExportTableSection(
                            title = "Rincian Performa & Aset per Cabang",
                            headers = listOf("Kode", "Cabang", "Cluster", "SOD/EOD", "Struk", "Omzet", "HPP", "Laba Kotor", "Margin", "OPEX", "Laba Bersih", "Aset Stok", "SKU Min"),
                            columnWeights = listOf(0.75f, 1.35f, 1.15f, 0.9f, 0.6f, 1.15f, 1.05f, 1.1f, 0.7f, 1.0f, 1.15f, 1.15f, 0.65f),
                            rightAlignedCols = setOf(4, 5, 6, 7, 8, 9, 10, 11, 12),
                            rows = rows
                        )
                    )
                )
            }

            ExportReportType.LOGISTICS_PO_TRANSFER -> {
                val scopeBranch = state.effectiveReportBranchId.ifBlank { "ALL" }
                val transfersAll = runCatching {
                    repository.getStockTransfers(branchFilterId = scopeBranch, isOnline = state.isOnline)
                }.getOrDefault(state.stockTransfers)
                val transfers = transfersAll.filter { tr ->
                    val d = FormatUtils.toApiDateKey(tr.transferDate.ifBlank { tr.dispatchedAt })
                    d.length != 10 || (d >= dateFrom && d <= dateTo)
                }

                val posAll = runCatching {
                    repository.getPurchaseOrders(branchFilterId = scopeBranch, isOnline = state.isOnline)
                }.getOrDefault(state.purchaseOrders)
                val pos = posAll.filter { po ->
                    val d = FormatUtils.toApiDateKey(po.poDate.ifBlank { po.createdAt })
                    d.length != 10 || (d >= dateFrom && d <= dateTo)
                }

                val transferRows = transfers.map { tr ->
                    listOf(
                        ExportCell(FormatUtils.apiDateToDisplay(tr.transferDate.ifBlank { tr.dispatchedAt })),
                        ExportCell(tr.transferNumber.ifBlank { tr.id }),
                        ExportCell(tr.sourceBranchName.ifBlank { tr.sourceBranchId }),
                        ExportCell(tr.targetBranchName.ifBlank { tr.targetBranchId }),
                        ExportCell(tr.status),
                        ExportCell(tr.totalQty.toString(), numericValue = tr.totalQty.toDouble()),
                        ExportCell(FormatUtils.formatRupiah(tr.totalValue), numericValue = tr.totalValue),
                        ExportCell(tr.notes.ifBlank { "-" })
                    )
                }.toMutableList()
                if (transferRows.isNotEmpty()) {
                    val trQty = transfers.sumOf { it.totalQty }
                    val trVal = transfers.sumOf { it.totalValue }
                    transferRows.add(
                        listOf(
                            ExportCell("TOTAL TRANSFER", isBold = true),
                            ExportCell("${transfers.size} dok", isBold = true),
                            ExportCell("", isBold = true),
                            ExportCell("", isBold = true),
                            ExportCell("", isBold = true),
                            ExportCell(trQty.toString(), numericValue = trQty.toDouble(), isBold = true),
                            ExportCell(FormatUtils.formatRupiah(trVal), numericValue = trVal, isBold = true),
                            ExportCell("", isBold = true)
                        )
                    )
                }

                val poRows = pos.map { po ->
                    listOf(
                        ExportCell(FormatUtils.apiDateToDisplay(po.poDate.ifBlank { po.createdAt })),
                        ExportCell(po.poNumber.ifBlank { po.id }),
                        ExportCell(po.branchName.ifBlank { po.branchId }),
                        ExportCell(po.supplierName.ifBlank { "Umum" }),
                        ExportCell(po.poType),
                        ExportCell(po.status),
                        ExportCell(po.items.size.toString(), numericValue = po.items.size.toDouble()),
                        ExportCell(po.totalOrderedQty.toString(), numericValue = po.totalOrderedQty.toDouble()),
                        ExportCell(FormatUtils.formatRupiah(po.totalEstimatedAmount), numericValue = po.totalEstimatedAmount)
                    )
                }.toMutableList()
                if (poRows.isNotEmpty()) {
                    val poQty = pos.sumOf { it.totalOrderedQty }
                    val poVal = pos.sumOf { it.totalEstimatedAmount }
                    poRows.add(
                        listOf(
                            ExportCell("TOTAL PO", isBold = true),
                            ExportCell("${pos.size} PO", isBold = true),
                            ExportCell("", isBold = true),
                            ExportCell("", isBold = true),
                            ExportCell("", isBold = true),
                            ExportCell("", isBold = true),
                            ExportCell(pos.sumOf { it.items.size }.toString(), numericValue = pos.sumOf { it.items.size }.toDouble(), isBold = true),
                            ExportCell(poQty.toString(), numericValue = poQty.toDouble(), isBold = true),
                            ExportCell(FormatUtils.formatRupiah(poVal), numericValue = poVal, isBold = true)
                        )
                    )
                }

                ExportReportDocument(
                    fileNamePrefix = "Laporan_Transfer_dan_PO",
                    title = reportType.title,
                    storeName = storeName,
                    periodLabel = periodLabel,
                    generatedAt = generatedAt,
                    summaryRows = listOf(
                        "Total Dokumen Transfer Stok" to "${transfers.size} (${transfers.count { it.status == "IN_TRANSIT" }} in-transit)",
                        "Total Unit Ditransfer" to "${transfers.sumOf { it.totalQty }} unit (${FormatUtils.formatRupiah(transfers.sumOf { it.totalValue })})",
                        "Total Purchase Order (PO)" to "${pos.size} (${pos.count { it.poType == "AUTO_EOD" }} Auto-PO EOD)",
                        "Total Estimasi Nilai PO" to FormatUtils.formatRupiah(pos.sumOf { it.totalEstimatedAmount })
                    ),
                    sections = listOf(
                        ExportTableSection(
                            title = "Daftar Transfer Stok Antar Cabang",
                            headers = listOf("Tanggal", "No. Transfer", "Asal", "Tujuan", "Status", "Qty", "Nilai HPP", "Catatan"),
                            columnWeights = listOf(0.95f, 1.25f, 1.2f, 1.2f, 0.9f, 0.65f, 1.15f, 1.2f),
                            rightAlignedCols = setOf(5, 6),
                            rows = transferRows
                        ),
                        ExportTableSection(
                            title = "Daftar Purchase Order (PO & Auto-PO EOD PKM)",
                            headers = listOf("Tanggal", "No. PO", "Cabang", "Supplier", "Tipe", "Status", "SKU", "Qty", "Estimasi Nilai"),
                            columnWeights = listOf(0.95f, 1.25f, 1.15f, 1.25f, 0.85f, 1.0f, 0.55f, 0.65f, 1.2f),
                            rightAlignedCols = setOf(6, 7, 8),
                            rows = poRows
                        )
                    )
                )
            }

            ExportReportType.DATABASE_TABLES -> ExportReportDocument(
                fileNamePrefix = "Database_KasirPro",
                title = reportType.title,
                storeName = storeName,
                periodLabel = periodLabel,
                generatedAt = generatedAt
            )
        }
    }

    override fun onCleared() {
        super.onCleared()
        connectivityObserver.unregister()
    }
}
