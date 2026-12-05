package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.PointOfSale
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PointOfSale
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarDefaults
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.model.MainTab
import com.example.data.model.ToastType
import com.example.ui.MainViewModel
import com.example.ui.PosOverlay
import com.example.ui.PosUiState
import com.example.ui.components.BarcodeScannerOverlay
import com.example.ui.components.ExportReportsModal
import com.example.ui.components.BluetoothPrinterModal
import com.example.ui.components.CustomConfirmDialog
import com.example.ui.components.AppUserGuideModal
import com.example.ui.components.FirebaseConfigModal
import com.example.ui.components.FirebaseGuideModal
import com.example.ui.components.LocalActivitySafeInsets
import com.example.ui.components.ReceiptModal
import com.example.ui.components.ToastHost
import com.example.ui.components.rememberActivitySafeInsets
import com.example.ui.screens.AdjustStockModal
import com.example.ui.screens.BranchDayMonitorModal
import com.example.ui.screens.BranchFormModal
import com.example.ui.screens.BranchReturnDetailModal
import com.example.ui.screens.BranchReturnListModal
import com.example.ui.screens.BranchSkuActivationModal
import com.example.ui.screens.BranchSwitcherModal
import com.example.ui.screens.CartBottomSheet
import com.example.ui.screens.DocumentPrintPromptModal
import com.example.ui.screens.ChangePinModal
import com.example.ui.screens.CloseShiftModal
import com.example.ui.screens.ConsolidateMasterPoModal
import com.example.ui.screens.CreateBranchReturnModal
import com.example.ui.screens.CreateDcBufferPoModal
import com.example.ui.screens.CreatePurchaseOrderModal
import com.example.ui.screens.CreateStockTransferModal
import com.example.ui.screens.CustomerBarcodeModal
import com.example.ui.screens.CustomerFormModal
import com.example.ui.screens.DcBadStockModal
import com.example.ui.screens.DcHubModal
import com.example.ui.screens.DcMasterPoDetailModal
import com.example.ui.screens.DcMasterPoReceiptModal
import com.example.ui.screens.EditPkmConfigModal
import com.example.ui.screens.EndOfDayModal
import com.example.ui.screens.ExpenseFormModal
import com.example.ui.screens.HoldBillsBottomSheet
import com.example.ui.screens.ImportProductsModal
import com.example.ui.screens.LoginScreen
import com.example.ui.screens.ManageBranchesBottomSheet
import com.example.ui.screens.ManagePriceClustersBottomSheet
import com.example.ui.screens.ManageUsersBottomSheet
import com.example.ui.screens.MoreScreen
import com.example.ui.screens.OpenShiftModal
import com.example.ui.screens.PaySupplierDebtModal
import com.example.ui.screens.PkmManagerModal
import com.example.ui.screens.PosScreen
import com.example.ui.screens.PriceClusterFormModal
import com.example.ui.screens.ProductFormModal
import com.example.ui.screens.ProductsScreen
import com.example.ui.screens.PurchaseOrderDetailModal
import com.example.ui.screens.PurchaseOrderListModal
import com.example.ui.screens.ReopenEodModal
import com.example.ui.screens.ReportsScreen
import com.example.ui.screens.SafeDropModal
import com.example.ui.screens.ShiftDetailModal
import com.example.ui.screens.ShiftHistoryModal
import com.example.ui.screens.ShiftSummaryModal
import com.example.ui.screens.StartOfDayModal
import com.example.ui.screens.StockTransferDetailModal
import com.example.ui.screens.StockTransferListModal
import com.example.ui.screens.StoreDayHistoryModal
import com.example.ui.screens.StoreDaySummaryModal
import com.example.ui.screens.StoreSettingsModal
import com.example.ui.screens.CreateSupplierReturnModal
import com.example.ui.screens.SupplierFormModal
import com.example.ui.screens.SupplierInvoiceDetailModal
import com.example.ui.screens.SupplierProductsModal
import com.example.ui.screens.SupplierReturnDetailModal
import com.example.ui.screens.ReceiveSupplierInvoiceModal
import com.example.ui.screens.TransactionDetailBottomSheet
import com.example.ui.screens.TransactionsScreen
import com.example.ui.screens.UserFormModal
import com.example.ui.screens.VoidTransactionModal
import com.example.ui.theme.BgPrimary
import com.example.ui.theme.BorderGlass
import com.example.ui.theme.KasirProTheme
import com.example.ui.theme.NeonGreen
import com.example.ui.theme.NeonGreenDim
import com.example.ui.theme.SurfaceGlass
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.WarningAmber

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        setContent {
            KasirProTheme {
                val viewModel: MainViewModel = viewModel()
                val state by viewModel.uiState.collectAsStateWithLifecycle()

                KasirProAppRoot(
                    state = state,
                    viewModel = viewModel
                )
            }
        }
    }
}

@Composable
private fun KasirProAppRoot(
    state: PosUiState,
    viewModel: MainViewModel
) {
    // Handle Android Back button: pop topmost overlay first; allow normal exit on main screen
    BackHandler(enabled = state.overlayStack.isNotEmpty()) {
        viewModel.popOverlay()
    }

    val activitySafeInsets = rememberActivitySafeInsets()

    CompositionLocalProvider(LocalActivitySafeInsets provides activitySafeInsets) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(BgPrimary)
        ) {
            if (!state.isLoggedIn) {
                LoginScreen(
                    isOnline = state.isOnline,
                    isLoggingIn = state.isLoggingIn,
                    loginError = state.loginError,
                    activeFirebaseProjectId = state.firebaseConfig.projectId,
                    isCustomFirebase = state.firebaseConfig.isCustom,
                    onOpenFirebaseConfig = { viewModel.pushOverlay(PosOverlay.FirebaseConfigModal) },
                    onLogin = { username, pin -> viewModel.login(username, pin) }
                )
            } else {
                MainAuthenticatedScaffold(state = state, viewModel = viewModel)
            }

            // Render active topmost overlay
            state.overlayStack.lastOrNull()?.let { overlay ->
                OverlayRenderer(
                    overlay = overlay,
                    state = state,
                    viewModel = viewModel
                )
            }

            // Global Toast Host
            ToastHost(
                toasts = state.toasts,
                onDismiss = { viewModel.dismissToast(it) },
                modifier = Modifier.align(Alignment.TopCenter)
            )
        }
    }
}

@Composable
private fun MainAuthenticatedScaffold(
    state: PosUiState,
    viewModel: MainViewModel
) {
    Scaffold(
        containerColor = BgPrimary,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            NavigationBar(
                containerColor = SurfaceGlass,
                contentColor = TextPrimary,
                windowInsets = NavigationBarDefaults.windowInsets,
                tonalElevation = 0.dp,
                modifier = Modifier.border(1.dp, BorderGlass)
            ) {
                val visibleTabs = remember(state.isCashierBlocked) {
                    if (state.isCashierBlocked) MainTab.entries.filterNot { it == MainTab.POS }
                    else MainTab.entries
                }
                visibleTabs.forEach { tab ->
                    val selected = state.activeTab == tab
                    val (activeIcon, inactiveIcon) = when (tab) {
                        MainTab.POS -> Icons.Rounded.PointOfSale to Icons.Outlined.PointOfSale
                        MainTab.TRANSACTIONS -> Icons.Rounded.ReceiptLong to Icons.Outlined.ReceiptLong
                        MainTab.PRODUCTS -> Icons.Rounded.Inventory2 to Icons.Outlined.Inventory2
                        MainTab.REPORTS -> Icons.Rounded.Analytics to Icons.Outlined.Analytics
                        MainTab.MORE -> Icons.Rounded.GridView to Icons.Outlined.GridView
                    }

                    NavigationBarItem(
                        selected = selected,
                        onClick = { viewModel.selectTab(tab) },
                        icon = {
                            if (tab == MainTab.MORE && state.pendingSyncCount > 0) {
                                BadgedBox(
                                    badge = {
                                        Badge(containerColor = WarningAmber, contentColor = BgPrimary) {
                                            Text("${state.pendingSyncCount}")
                                        }
                                    }
                                ) {
                                    Icon(
                                        imageVector = if (selected) activeIcon else inactiveIcon,
                                        contentDescription = tab.title
                                    )
                                }
                            } else {
                                Icon(
                                    imageVector = if (selected) activeIcon else inactiveIcon,
                                    contentDescription = tab.title
                                )
                            }
                        },
                        label = {
                            Text(
                                text = tab.title,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1
                            )
                        },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = NeonGreen,
                            selectedTextColor = NeonGreen,
                            indicatorColor = NeonGreenDim,
                            unselectedIconColor = TextMuted,
                            unselectedTextColor = TextMuted
                        ),
                        modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}")
                    )
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .displayCutoutPadding()
                .windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Horizontal))
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
                .imePadding()
        ) {
            if (!state.isStoreOpenForTransactions && state.activeBranchId.isNotBlank()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(com.example.ui.theme.WarningAmberBg)
                        .padding(horizontal = 12.dp, vertical = 7.dp)
                        .testTag("sod_locked_banner")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = "Toko terkunci",
                            tint = com.example.ui.theme.WarningAmber,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Toko terkunci (Belum SOD / Sudah EOD) • Hanya preview & ekspor laporan aktif",
                            style = MaterialTheme.typography.labelSmall,
                            color = com.example.ui.theme.WarningAmber,
                            maxLines = 2
                        )
                    }
                    if (state.currentUser?.isAdmin == true) {
                        Spacer(Modifier.width(8.dp))
                        TextButton(
                            onClick = { viewModel.prepareStartOfDay() },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                            modifier = Modifier.testTag("sod_locked_banner_button")
                        ) {
                            Text(
                                text = "Buka SOD",
                                style = MaterialTheme.typography.labelSmall,
                                color = NeonGreen
                            )
                        }
                    }
                }
            }
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                val resolvedTab = if (state.activeTab == MainTab.POS && state.isCashierBlocked) {
                    if (state.isAdminDc) MainTab.PRODUCTS else MainTab.REPORTS
                } else {
                    state.activeTab
                }
                when (resolvedTab) {
                    MainTab.POS -> PosScreen(
                        state = state,
                        onSearchChange = { viewModel.onPosSearchChanged(it) },
                        onCategorySelect = { viewModel.onPosCategorySelected(it) },
                        onRefresh = { viewModel.loadPosProducts(reset = true, isRefresh = true) },
                        onLoadMore = { viewModel.loadPosProducts(reset = false) },
                        onProductTap = { viewModel.addToCart(it) },
                        onOpenOverlay = { viewModel.pushOverlay(it) },
                        onPrepareSod = { viewModel.prepareStartOfDay() }
                    )

                    MainTab.TRANSACTIONS -> TransactionsScreen(
                        state = state,
                        onUpdateFilters = { kw, st, df, cf, ct ->
                            viewModel.updateTxFilters(kw, st, df, cf, ct)
                        },
                        onSelectBranchFilter = { viewModel.selectReportBranchFilter(it) },
                        onRefresh = { viewModel.loadTransactions(reset = true, isRefresh = true) },
                        onLoadMore = { viewModel.loadTransactions(reset = false) },
                        onOpenOverlay = { viewModel.pushOverlay(it) }
                    )

                    MainTab.PRODUCTS -> ProductsScreen(
                        state = state,
                        onSelectSubTab = { viewModel.selectCatalogSubTab(it) },
                        onUpdateFilters = { kw, cat, low ->
                            viewModel.updateCatalogFilters(kw, cat, low)
                        },
                        onRefreshProducts = { viewModel.loadCatalogProducts(reset = true, isRefresh = true) },
                        onLoadMoreProducts = { viewModel.loadCatalogProducts(reset = false) },
                        onLoadStockLogs = { reset, type -> viewModel.loadStockLogs(reset, type) },
                        onUpdateStockLogsSearch = { viewModel.updateStockLogsSearch(it) },
                        onSelectStockLogsViewMode = { viewModel.selectStockLogsViewMode(it) },
                        onSelectStockLogsTypeFilter = { viewModel.selectStockLogsTypeFilter(it) },
                        onUpdateStockLogsDateFilter = { df, cf, ct ->
                            viewModel.updateStockLogsDateFilter(df, cf, ct)
                        },
                        onUpdateSupplierSearch = { viewModel.updateSupplierSearch(it) },
                        onSelectSupplierSubView = { viewModel.selectSupplierSubView(it) },
                        onInvoiceFilterChanged = { viewModel.updateSupplierInvoiceFilter(it) },
                        onRefreshSuppliers = { viewModel.loadSuppliersData(isRefresh = true) },
                        onOpenOverlay = { viewModel.pushOverlay(it) },
                        onOpenEditPkmConfig = { product -> viewModel.openEditPkmConfigModal(product) }
                    )

                    MainTab.REPORTS -> ReportsScreen(
                        state = state,
                        onUpdateDateFilter = { df, cf, ct ->
                            viewModel.updateReportDateFilter(df, cf, ct)
                        },
                        onSelectBranchFilter = { viewModel.selectReportBranchFilter(it) },
                        onRefresh = {
                            viewModel.loadDashboardSummary()
                            viewModel.loadReportOpnameLogs()
                            viewModel.loadExpenses(reset = true)
                        },
                        onLoadMoreExpenses = { viewModel.loadExpenses(reset = false) },
                        onOpenOverlay = { viewModel.pushOverlay(it) }
                    )

                    MainTab.MORE -> MoreScreen(
                        state = state,
                        onCustomerSearch = { viewModel.updateCustomerSearch(it) },
                        onLoadMoreCustomers = { viewModel.loadCustomers(reset = false) },
                        onLoadMoreShifts = { viewModel.loadShifts(reset = false) },
                        onUpdateShiftDateFilter = { df, cf, ct ->
                            viewModel.updateShiftDateFilter(df, cf, ct)
                        },
                        onSyncNow = { viewModel.syncWithFirebase(showResultToast = true) },
                        onOpenUsersManager = {
                            viewModel.loadUsers()
                            viewModel.pushOverlay(PosOverlay.ManageUsersSheet)
                        },
                        onOpenBranchesManager = {
                            viewModel.loadBranches()
                            viewModel.loadPriceClusters()
                            viewModel.pushOverlay(PosOverlay.ManageBranchesSheet)
                        },
                        onOpenPriceClustersManager = {
                            viewModel.loadPriceClusters()
                            viewModel.pushOverlay(PosOverlay.ManagePriceClustersSheet)
                        },
                        onPrepareSod = { viewModel.prepareStartOfDay() },
                        onPrepareEod = { viewModel.prepareEndOfDay() },
                        onOpenSafeDrop = { viewModel.pushOverlay(PosOverlay.SafeDropModal) },
                        onOpenStoreDayHistory = { viewModel.openStoreDayHistory() },
                        onOpenBranchDayMonitor = { viewModel.openBranchDayMonitor() },
                        onOpenStockTransfers = { viewModel.openStockTransfersModal() },
                        onOpenPurchaseOrders = { viewModel.openPurchaseOrdersModal() },
                        onOpenPkmManager = { viewModel.openPkmManagerModal() },
                        onOpenDcHub = { viewModel.openDcHub() },
                        onOpenBranchSkuActivation = { viewModel.openBranchSkuActivationModal() },
                        onOpenBranchReturns = { viewModel.openBranchReturnsModal() },
                        onOpenDcBadStock = { viewModel.openDcBadStockModal() },
                        onOpenShiftDetail = { shift -> viewModel.openShiftDetail(shift) },
                        onOpenOverlay = { viewModel.pushOverlay(it) }
                    )
                }
            }
        }
    }
}

@Composable
private fun OverlayRenderer(
    overlay: PosOverlay,
    state: PosUiState,
    viewModel: MainViewModel
) {
    val isAdmin = state.currentUser?.isAdmin == true
    when (overlay) {
        is PosOverlay.CartSheet -> CartBottomSheet(
            state = state,
            onDismiss = { viewModel.popOverlay() },
            onUpdateQty = { id, unitName, delta -> viewModel.updateCartItemQty(id, delta, unitName) },
            onSetQty = { id, unitName, newQty -> viewModel.setCartItemQty(id, newQty, unitName) },
            onChangeUnit = { id, oldUnitName, newOption ->
                viewModel.changeCartItemUnit(id, oldUnitName, newOption)
            },
            onRemoveItem = { id, unitName -> viewModel.removeCartItem(id, unitName) },
            onSelectCustomer = { viewModel.selectCartCustomer(it) },
            onScanCustomerBarcode = { viewModel.pushOverlay(PosOverlay.CustomerBarcodeScannerModal) },
            onApplyRedeemPoints = { pts -> viewModel.applyCartRedeemPoints(pts) },
            onRedeemMessage = { msg -> viewModel.showToast(msg, ToastType.WARNING) },
            onQuickAddCustomer = { viewModel.pushOverlay(PosOverlay.CustomerFormModal(null)) },
            onDiscountChange = { viewModel.updateCartDiscount(it) },
            onSelectPaymentMethod = { viewModel.selectPaymentMethod(it) },
            onAmountPaidChange = { viewModel.updateAmountPaid(it) },
            onExactCash = { viewModel.setExactCashAmount() },
            onNotesChange = { viewModel.updateCartNotes(it) },
            onHoldBill = { label -> viewModel.holdCurrentBill(label) },
            onProcessPayment = { viewModel.processPayment() }
        )

        is PosOverlay.HoldBillsSheet -> HoldBillsBottomSheet(
            holdBills = state.holdBills,
            onResume = { viewModel.resumeHoldBill(it) },
            onDelete = { viewModel.deleteHoldBill(it) },
            onDismiss = { viewModel.popOverlay() }
        )

        is PosOverlay.OpenShiftModal -> OpenShiftModal(
            isSubmitting = state.isSubmittingAction,
            onSubmit = { cash, notes -> viewModel.openShift(cash, notes) },
            onDismiss = { viewModel.popOverlay() }
        )

        is PosOverlay.CloseShiftModal -> CloseShiftModal(
            shift = overlay.shift,
            isSubmitting = state.isSubmittingAction,
            onConfirmClose = { actual, notes -> viewModel.closeShift(overlay.shift, actual, notes) },
            onDismiss = { viewModel.popOverlay() }
        )

        is PosOverlay.ShiftSummaryModal -> ShiftSummaryModal(
            closedShift = overlay.closedShift,
            bluetoothConfig = state.bluetoothPrinterConfig,
            isPrintingBluetooth = state.isPrintingBluetooth,
            onPrintBluetooth = { viewModel.printShiftReportBluetooth(overlay.closedShift) },
            onOpenBluetoothSettings = { viewModel.pushOverlay(PosOverlay.BluetoothPrinterSheet) },
            onDismiss = { viewModel.popOverlay() }
        )

        is PosOverlay.ShiftDetailModal -> ShiftDetailModal(
            shift = overlay.shift,
            transactions = state.selectedShiftTransactions,
            isLoadingTransactions = state.isLoadingShiftTransactions,
            bluetoothConfig = state.bluetoothPrinterConfig,
            isPrintingBluetooth = state.isPrintingBluetooth,
            onPrintBluetooth = { viewModel.printShiftReportBluetooth(overlay.shift) },
            onOpenBluetoothSettings = { viewModel.pushOverlay(PosOverlay.BluetoothPrinterSheet) },
            onTransactionClick = { tx -> viewModel.pushOverlay(PosOverlay.TransactionDetailSheet(tx)) },
            onDismiss = { viewModel.popOverlay() }
        )

        is PosOverlay.ShiftHistoryModal -> ShiftHistoryModal(
            state = state,
            onUpdateShiftDateFilter = { df, cf, ct -> viewModel.updateShiftDateFilter(df, cf, ct) },
            onLoadMoreShifts = { viewModel.loadShifts(reset = false) },
            onOpenShiftDetail = { shift -> viewModel.openShiftDetail(shift) },
            onDismiss = { viewModel.popOverlay() }
        )

        is PosOverlay.ReceiptModal -> ReceiptModal(
            transaction = overlay.transaction,
            storeSettings = state.storeSettings,
            bluetoothConfig = state.bluetoothPrinterConfig,
            isPrintingBluetooth = state.isPrintingBluetooth,
            onPrintBluetooth = { viewModel.printTransactionBluetooth(overlay.transaction) },
            onOpenBluetoothSettings = { viewModel.pushOverlay(PosOverlay.BluetoothPrinterSheet) },
            onSharedToast = { msg -> viewModel.showToast(msg, ToastType.SUCCESS) },
            onDismiss = { viewModel.popOverlay() }
        )

        is PosOverlay.TransactionDetailSheet -> TransactionDetailBottomSheet(
            tx = overlay.transaction,
            storeSettings = state.storeSettings,
            bluetoothConfig = state.bluetoothPrinterConfig,
            isPrintingBluetooth = state.isPrintingBluetooth,
            isAdmin = isAdmin,
            onPrintBluetooth = { viewModel.printTransactionBluetooth(overlay.transaction) },
            onOpenBluetoothSettings = { viewModel.pushOverlay(PosOverlay.BluetoothPrinterSheet) },
            onSharedToast = { msg -> viewModel.showToast(msg, ToastType.SUCCESS) },
            onVoidClick = { tx -> viewModel.pushOverlay(PosOverlay.VoidTransactionModal(tx)) },
            onDismiss = { viewModel.popOverlay() }
        )

        is PosOverlay.VoidTransactionModal -> VoidTransactionModal(
            tx = overlay.transaction,
            isSubmitting = state.isSubmittingAction,
            onConfirmVoid = { reason -> viewModel.voidTransaction(overlay.transaction, reason) },
            onDismiss = { viewModel.popOverlay() }
        )

        is PosOverlay.BarcodeScannerModal -> BarcodeScannerOverlay(
            onCodeScanned = { code -> viewModel.onBarcodeScanned(code) },
            onDismiss = { viewModel.popOverlay() }
        )

        is PosOverlay.StockLogsBarcodeScannerModal -> BarcodeScannerOverlay(
            onCodeScanned = { code -> viewModel.onStockLogsBarcodeScanned(code) },
            onDismiss = { viewModel.popOverlay() },
            manualSubmitLabel = "Cari"
        )

        is PosOverlay.CustomerBarcodeScannerModal -> BarcodeScannerOverlay(
            onCodeScanned = { code -> viewModel.onCustomerBarcodeScanned(code) },
            onDismiss = { viewModel.popOverlay() },
            manualSubmitLabel = "Pilih",
            title = "Scan Barcode Pelanggan",
            cameraHint = "Arahkan kamera ke barcode kartu pelanggan",
            manualSectionTitle = "Input ID Pelanggan Manual",
            manualFieldLabel = "ID Pelanggan",
            manualPlaceholder = "Contoh: CST-0001"
        )

        is PosOverlay.ProductFormModal -> ProductFormModal(
            existing = overlay.product,
            activeCluster = state.activePriceCluster,
            isOwner = state.isDcManager,
            isSubmitting = state.isSubmittingAction,
            onSave = { id, sku, name, cat, cost, sell, stock, min, unit, active, additionalUnits, wholesaleTiers, isBkl, minorQty ->
                viewModel.saveProduct(
                    id = id,
                    sku = sku,
                    name = name,
                    category = cat,
                    costPrice = cost,
                    sellPrice = sell,
                    stock = stock,
                    minStock = min,
                    unit = unit,
                    isActive = active,
                    additionalUnits = additionalUnits,
                    wholesaleTiers = wholesaleTiers,
                    isBkl = isBkl,
                    minorQty = minorQty
                )
            },
            onDismiss = { viewModel.popOverlay() }
        )

        is PosOverlay.AdjustStockModal -> AdjustStockModal(
            product = overlay.product,
            isSubmitting = state.isSubmittingAction,
            onSubmit = { type, qty, notes -> viewModel.adjustStock(overlay.product, type, qty, notes) },
            onDismiss = { viewModel.popOverlay() }
        )

        is PosOverlay.CustomerFormModal -> {
            val launchedFromCart = state.overlayStack.dropLast(1).lastOrNull() is PosOverlay.CartSheet
            CustomerFormModal(
                existing = overlay.customer,
                isSubmitting = state.isSubmittingAction,
                onSave = { id, name, phone, notes ->
                    viewModel.saveCustomer(id, name, phone, notes, selectForCart = launchedFromCart)
                },
                onDismiss = { viewModel.popOverlay() }
            )
        }

        is PosOverlay.CustomerBarcodeModal -> CustomerBarcodeModal(
            customer = overlay.customer,
            storeSettings = state.storeSettings,
            bluetoothConfig = state.bluetoothPrinterConfig,
            isPrintingBluetooth = state.isPrintingBluetooth,
            onPrintBluetooth = { viewModel.printCustomerBarcodeBluetooth(overlay.customer) },
            onOpenBluetoothSettings = { viewModel.pushOverlay(PosOverlay.BluetoothPrinterSheet) },
            onSharedToast = { msg, success ->
                viewModel.showToast(msg, if (success) ToastType.SUCCESS else ToastType.ERROR)
            },
            onDismiss = { viewModel.popOverlay() }
        )

        is PosOverlay.ExpenseFormModal -> ExpenseFormModal(
            existing = overlay.expense,
            isSubmitting = state.isSubmittingAction,
            onSave = { id, date, cat, desc, amount ->
                viewModel.saveExpense(id, date, cat, desc, amount)
            },
            onDismiss = { viewModel.popOverlay() }
        )

        is PosOverlay.ManageUsersSheet -> ManageUsersBottomSheet(
            users = state.users,
            isLoading = state.isLoadingUsers,
            isCurrentUserOwner = state.isOwner,
            currentUsername = state.currentUser?.username.orEmpty(),
            onAddUser = { viewModel.pushOverlay(PosOverlay.UserFormModal(null)) },
            onEditUser = { u -> viewModel.pushOverlay(PosOverlay.UserFormModal(u)) },
            onDeleteUser = { u -> viewModel.pushOverlay(PosOverlay.DeleteUserConfirm(u)) },
            onDismiss = { viewModel.popOverlay() }
        )

        is PosOverlay.UserFormModal -> UserFormModal(
            existing = overlay.user,
            branches = state.branches,
            isCurrentUserOwner = state.isOwner,
            defaultBranchId = state.activeBranchId,
            isSubmitting = state.isSubmittingAction,
            onSave = { id, username, fullName, pin, role, branchId, active ->
                viewModel.saveUser(id, username, fullName, pin, role, branchId, active)
            },
            onDismiss = { viewModel.popOverlay() }
        )

        is PosOverlay.ManageBranchesSheet -> ManageBranchesBottomSheet(
            branches = state.branches,
            priceClusters = state.priceClusters,
            activeBranchId = state.activeBranchId,
            isLoading = state.isLoadingBranches,
            onAddBranch = { viewModel.pushOverlay(PosOverlay.BranchFormModal(null)) },
            onEditBranch = { b -> viewModel.pushOverlay(PosOverlay.BranchFormModal(b)) },
            onDeleteBranch = { b -> viewModel.pushOverlay(PosOverlay.DeleteBranchConfirm(b)) },
            onSwitchBranch = { b -> viewModel.switchActiveBranch(b) },
            onDismiss = { viewModel.popOverlay() }
        )

        is PosOverlay.BranchFormModal -> BranchFormModal(
            existing = overlay.branch,
            priceClusters = state.priceClusters,
            isSubmitting = state.isSubmittingAction,
            onSave = { id, code, name, address, phone, footer, tax, clusterId, isHo, tolerance, active ->
                viewModel.saveBranch(
                    id = id,
                    code = code,
                    name = name,
                    address = address,
                    phone = phone,
                    receiptFooter = footer,
                    taxPercent = tax,
                    clusterId = clusterId,
                    isHeadOffice = isHo,
                    cashToleranceAmount = tolerance,
                    isActive = active
                )
            },
            onDismiss = { viewModel.popOverlay() }
        )

        is PosOverlay.DeleteBranchConfirm -> CustomConfirmDialog(
            title = "Hapus Cabang",
            message = "Hapus cabang \"${overlay.branch.name}\" (${overlay.branch.code})? Pastikan tidak ada shift OPEN atau pengguna aktif di cabang ini.",
            confirmText = "Hapus",
            isDanger = true,
            isLoading = state.isSubmittingAction,
            onConfirm = { viewModel.deleteBranch(overlay.branch) },
            onDismiss = { viewModel.popOverlay() }
        )

        is PosOverlay.BranchSwitcherModal -> BranchSwitcherModal(
            branches = state.branches,
            priceClusters = state.priceClusters,
            activeBranchId = state.activeBranchId,
            isSubmitting = state.isSubmittingAction,
            onSelectBranch = { b -> viewModel.switchActiveBranch(b) },
            onManageBranches = if (state.isOwner) {
                {
                    viewModel.loadBranches()
                    viewModel.loadPriceClusters()
                    viewModel.replaceTopOverlay(PosOverlay.ManageBranchesSheet)
                }
            } else null,
            onDismiss = { viewModel.popOverlay() }
        )

        is PosOverlay.ManagePriceClustersSheet -> ManagePriceClustersBottomSheet(
            clusters = state.priceClusters,
            branches = state.branches,
            isLoading = state.isLoadingPriceClusters,
            onAddCluster = { viewModel.pushOverlay(PosOverlay.PriceClusterFormModal(null)) },
            onEditCluster = { c -> viewModel.pushOverlay(PosOverlay.PriceClusterFormModal(c)) },
            onDeleteCluster = { c -> viewModel.pushOverlay(PosOverlay.DeletePriceClusterConfirm(c)) },
            onDismiss = { viewModel.popOverlay() }
        )

        is PosOverlay.PriceClusterFormModal -> PriceClusterFormModal(
            existing = overlay.cluster,
            isSubmitting = state.isSubmittingAction,
            onSave = { id, name, gm, rounding, desc, active ->
                viewModel.savePriceCluster(
                    id = id,
                    name = name,
                    grossMarginPercent = gm,
                    roundingStep = rounding,
                    description = desc,
                    isActive = active
                )
            },
            onDismiss = { viewModel.popOverlay() }
        )

        is PosOverlay.DeletePriceClusterConfirm -> CustomConfirmDialog(
            title = "Hapus Cluster Harga",
            message = "Hapus cluster \"${overlay.cluster.name}\"? Pastikan tidak ada cabang yang masih menggunakan cluster ini.",
            confirmText = "Hapus",
            isDanger = true,
            isLoading = state.isSubmittingAction,
            onConfirm = { viewModel.deletePriceCluster(overlay.cluster) },
            onDismiss = { viewModel.popOverlay() }
        )

        is PosOverlay.StoreSettingsModal -> StoreSettingsModal(
            current = state.storeSettings,
            isOwner = state.isOwner,
            isSubmitting = state.isSubmittingAction,
            onSave = { viewModel.saveStoreSettings(it) },
            onDismiss = { viewModel.popOverlay() }
        )

        is PosOverlay.ChangePinModal -> ChangePinModal(
            isSubmitting = state.isSubmittingAction,
            onSubmit = { oldPin, newPin, confirmPin ->
                viewModel.changePin(oldPin, newPin, confirmPin)
            },
            onDismiss = { viewModel.popOverlay() }
        )

        is PosOverlay.LogoutConfirmModal -> CustomConfirmDialog(
            title = "Keluar Aplikasi",
            message = "Apakah Anda yakin ingin keluar dari sesi kasir saat ini?",
            confirmText = "Ya, Keluar",
            isDanger = true,
            isLoading = state.isSubmittingAction,
            onConfirm = { viewModel.logout() },
            onDismiss = { viewModel.popOverlay() }
        )

        is PosOverlay.DeleteProductConfirm -> CustomConfirmDialog(
            title = "Hapus Produk",
            message = "Hapus produk \"${overlay.product.name}\" dari katalog?",
            confirmText = "Hapus",
            isDanger = true,
            isLoading = state.isSubmittingAction,
            onConfirm = { viewModel.deleteProduct(overlay.product) },
            onDismiss = { viewModel.popOverlay() }
        )

        is PosOverlay.DeleteCustomerConfirm -> CustomConfirmDialog(
            title = "Hapus Pelanggan",
            message = "Hapus data pelanggan \"${overlay.customer.name}\"?",
            confirmText = "Hapus",
            isDanger = true,
            isLoading = state.isSubmittingAction,
            onConfirm = { viewModel.deleteCustomer(overlay.customer) },
            onDismiss = { viewModel.popOverlay() }
        )

        is PosOverlay.DeleteExpenseConfirm -> CustomConfirmDialog(
            title = "Hapus Pengeluaran",
            message = "Hapus catatan pengeluaran \"${overlay.expense.category}\"?",
            confirmText = "Hapus",
            isDanger = true,
            isLoading = state.isSubmittingAction,
            onConfirm = { viewModel.deleteExpense(overlay.expense) },
            onDismiss = { viewModel.popOverlay() }
        )

        is PosOverlay.DeleteUserConfirm -> CustomConfirmDialog(
            title = "Hapus Pengguna",
            message = "Hapus akun \"${overlay.user.username}\"?",
            confirmText = "Hapus",
            isDanger = true,
            isLoading = state.isSubmittingAction,
            onConfirm = { viewModel.deleteUser(overlay.user) },
            onDismiss = { viewModel.popOverlay() }
        )

        is PosOverlay.BluetoothPrinterSheet -> BluetoothPrinterModal(
            config = state.bluetoothPrinterConfig,
            pairedDevices = state.pairedBluetoothDevices,
            isPrinting = state.isPrintingBluetooth,
            onRefreshDevices = { viewModel.refreshPairedBluetoothPrinters() },
            onSelectDevice = { device -> viewModel.selectBluetoothPrinter(device) },
            onDisconnect = { viewModel.disconnectBluetoothPrinter() },
            onSelectPaperWidth = { width -> viewModel.updateBluetoothPaperWidth(width) },
            onToggleAutoPrint = { enabled -> viewModel.updateBluetoothAutoPrint(enabled) },
            onTestPrint = { viewModel.testPrintBluetooth() },
            onDismiss = { viewModel.popOverlay() }
        )

        is PosOverlay.ExportReportsModal -> {
            val exportScopeLabel = when {
                state.isOwner && state.effectiveReportBranchId.equals("ALL", ignoreCase = true) ->
                    "Semua Cabang (Konsolidasi)"
                else -> state.branches.firstOrNull { it.id == state.effectiveReportBranchId }?.name
                    ?: state.activeBranchLabel
            }
            ExportReportsModal(
                initialReportType = overlay.initialReportType,
                isAdmin = isAdmin,
                isOwner = state.isOwner,
                scopeLabel = exportScopeLabel,
                isExporting = state.isExportingReport,
            onExport = { reportType, format, dateFilter, customFrom, customTo, onReady ->
                viewModel.exportReport(
                    reportType = reportType,
                    format = format,
                    dateFilter = dateFilter,
                    customFrom = customFrom,
                    customTo = customTo,
                    onReady = onReady
                )
            },
            onNotify = { msg, success ->
                viewModel.showToast(msg, if (success) ToastType.SUCCESS else ToastType.ERROR)
            },
                onDismiss = { viewModel.popOverlay() }
            )
        }

        is PosOverlay.FirebaseGuideModal -> FirebaseGuideModal(
            onNotify = { msg, success ->
                viewModel.showToast(msg, if (success) ToastType.SUCCESS else ToastType.ERROR)
            },
            onDismiss = { viewModel.popOverlay() }
        )

        is PosOverlay.AppUserGuideModal -> AppUserGuideModal(
            onNotify = { msg, success ->
                viewModel.showToast(msg, if (success) ToastType.SUCCESS else ToastType.ERROR)
            },
            onDismiss = { viewModel.popOverlay() }
        )

        is PosOverlay.FirebaseConfigModal -> FirebaseConfigModal(
            currentConfig = state.firebaseConfig,
            isLoggedIn = state.isLoggedIn,
            isSubmitting = state.isSubmittingAction,
            onApplyConfig = { config -> viewModel.applyCustomFirebaseConfig(config) },
            onResetDefault = { viewModel.resetFirebaseConfigToDefault() },
            onOpenGuide = { viewModel.pushOverlay(PosOverlay.FirebaseGuideModal) },
            onNotify = { msg, success ->
                viewModel.showToast(msg, if (success) ToastType.SUCCESS else ToastType.ERROR)
            },
            onDismiss = { viewModel.popOverlay() }
        )

        is PosOverlay.SupplierFormModal -> SupplierFormModal(
            existing = overlay.supplier,
            isSubmitting = state.isSubmittingAction,
            onSave = { id, name, phone, address, notes, productIds, minOrderAmount, minOrderQty, leadTimeDays, active ->
                viewModel.saveSupplier(
                    id = id,
                    name = name,
                    phone = phone,
                    address = address,
                    notes = notes,
                    productIds = productIds,
                    minOrderAmount = minOrderAmount,
                    minOrderQty = minOrderQty,
                    leadTimeDays = leadTimeDays,
                    isActive = active
                )
            },
            onDismiss = { viewModel.popOverlay() }
        )

        is PosOverlay.SupplierProductsModal -> {
            val masterProducts = (state.supplierCatalogProducts + state.catalogProducts + state.posProducts)
                .distinctBy { it.id }
            SupplierProductsModal(
                supplier = state.suppliers.firstOrNull { it.id == overlay.supplier.id } ?: overlay.supplier,
                allProducts = masterProducts,
                isSubmitting = state.isSubmittingAction,
                onSave = { supId, productIds -> viewModel.updateSupplierProducts(supId, productIds) },
                onDismiss = { viewModel.popOverlay() }
            )
        }

        is PosOverlay.ReceiveSupplierInvoiceModal -> {
            val masterProducts = (state.supplierCatalogProducts + state.catalogProducts + state.posProducts)
                .distinctBy { it.id }
            ReceiveSupplierInvoiceModal(
                preselectedSupplier = overlay.preselectedSupplier,
                suppliers = state.suppliers,
                allProducts = masterProducts,
                isOwner = state.isDcManager,
                isSubmitting = state.isSubmittingAction,
                onOpenManageProducts = { sup ->
                    viewModel.pushOverlay(PosOverlay.SupplierProductsModal(sup))
                },
                onSubmitInvoice = { supId, invNo, invDate, invNotes, items, asExpense, paymentStatus, paidAmount, dueDate ->
                    viewModel.receiveSupplierInvoice(
                        supplierId = supId,
                        invoiceNumber = invNo,
                        invoiceDate = invDate,
                        notes = invNotes,
                        items = items,
                        recordAsExpense = asExpense,
                        paymentStatus = paymentStatus,
                        paidAmount = paidAmount,
                        dueDate = dueDate
                    )
                },
                onDismiss = { viewModel.popOverlay() }
            )
        }

        is PosOverlay.SupplierInvoiceDetailModal -> {
            val latestInvoice = state.supplierInvoices.firstOrNull { it.id == overlay.invoice.id } ?: overlay.invoice
            val matchedSupplier = state.suppliers.firstOrNull { it.id == latestInvoice.supplierId }
            SupplierInvoiceDetailModal(
                invoice = latestInvoice,
                supplier = matchedSupplier,
                debtPayments = state.supplierDebtPayments,
                storeSettings = state.storeSettings,
                bluetoothConfig = state.bluetoothPrinterConfig,
                isOwner = state.isOwner,
                isPrintingBluetooth = state.isPrintingBluetooth,
                onPrintBluetooth = {
                    viewModel.printSupplierInvoiceBluetooth(latestInvoice, matchedSupplier)
                },
                onOpenBluetoothSettings = { viewModel.pushOverlay(PosOverlay.BluetoothPrinterSheet) },
                onOpenPayDebt = { inv -> viewModel.pushOverlay(PosOverlay.PaySupplierDebtModal(inv)) },
                onOpenReturn = {
                    viewModel.pushOverlay(
                        PosOverlay.CreateSupplierReturnModal(
                            preselectedSupplier = matchedSupplier,
                            preselectedInvoice = latestInvoice
                        )
                    )
                },
                onSharedToast = { msg, success ->
                    viewModel.showToast(msg, if (success) ToastType.SUCCESS else ToastType.ERROR)
                },
                onDismiss = { viewModel.popOverlay() }
            )
        }

        is PosOverlay.PaySupplierDebtModal -> {
            val latestInvoice = state.supplierInvoices.firstOrNull { it.id == overlay.invoice.id } ?: overlay.invoice
            PaySupplierDebtModal(
                invoice = latestInvoice,
                isSubmitting = state.isSubmittingAction,
                onDismiss = { viewModel.popOverlay() },
                onSubmit = { amount, payDate, payMethod, payNotes, asExpense ->
                    viewModel.paySupplierDebt(
                        invoiceId = latestInvoice.id,
                        amount = amount,
                        paymentDate = payDate,
                        paymentMethod = payMethod,
                        notes = payNotes,
                        recordAsExpense = asExpense
                    )
                }
            )
        }

        is PosOverlay.ImportCatalogModal -> {
            val ctx = LocalContext.current
            ImportProductsModal(
                preview = state.importPreview,
                isSubmitting = state.isSubmittingAction,
                onPreparePreview = { prodUri, supUri ->
                    viewModel.prepareImportPreview(ctx, prodUri, supUri)
                },
                onClearPreview = { viewModel.clearImportPreview() },
                onShareTemplate = { kind -> viewModel.shareImportTemplate(ctx, kind) },
                onExecuteImport = { mode -> viewModel.executeCatalogImport(mode) },
                onDismiss = {
                    viewModel.clearImportPreview()
                    viewModel.popOverlay()
                }
            )
        }

        is PosOverlay.CreateSupplierReturnModal -> {
            val masterProducts = (state.supplierCatalogProducts + state.catalogProducts + state.posProducts)
                .distinctBy { it.id }
            CreateSupplierReturnModal(
                preselectedSupplier = overlay.preselectedSupplier,
                preselectedInvoice = overlay.preselectedInvoice,
                suppliers = state.suppliers,
                invoices = state.supplierInvoices,
                pastReturns = state.supplierReturns,
                allProducts = masterProducts,
                isSubmitting = state.isSubmittingAction,
                onSubmitReturn = { supId, invId, retDate, retReason, retNotes, items, asRefund, reduceDebt ->
                    viewModel.createSupplierReturn(
                        supplierId = supId,
                        invoiceId = invId,
                        returnDate = retDate,
                        reason = retReason,
                        notes = retNotes,
                        items = items,
                        recordAsExpenseRefund = asRefund,
                        reduceInvoiceDebt = reduceDebt
                    )
                },
                onDismiss = { viewModel.popOverlay() }
            )
        }

        is PosOverlay.SupplierReturnDetailModal -> {
            val matchedSupplier = state.suppliers.firstOrNull { it.id == overlay.supplierReturn.supplierId }
            SupplierReturnDetailModal(
                supplierReturn = overlay.supplierReturn,
                supplier = matchedSupplier,
                storeSettings = state.storeSettings,
                bluetoothConfig = state.bluetoothPrinterConfig,
                isPrintingBluetooth = state.isPrintingBluetooth,
                onPrintBluetooth = {
                    viewModel.printSupplierReturnBluetooth(overlay.supplierReturn, matchedSupplier)
                },
                onOpenBluetoothSettings = { viewModel.pushOverlay(PosOverlay.BluetoothPrinterSheet) },
                onSharedToast = { msg, success ->
                    viewModel.showToast(msg, if (success) ToastType.SUCCESS else ToastType.ERROR)
                },
                onDismiss = { viewModel.popOverlay() }
            )
        }

        is PosOverlay.DeleteSupplierConfirm -> CustomConfirmDialog(
            title = "Hapus Supplier",
            message = "Hapus data supplier \"${overlay.supplier.name}\"?",
            confirmText = "Hapus",
            isDanger = true,
            isLoading = state.isSubmittingAction,
            onConfirm = { viewModel.deleteSupplier(overlay.supplier) },
            onDismiss = { viewModel.popOverlay() }
        )

        is PosOverlay.StartOfDayModal -> StartOfDayModal(
            branchName = state.activeBranchLabel,
            isOnline = state.isOnline,
            precheck = state.sodPrecheck,
            isLoading = state.isLoadingStoreDay,
            isSubmitting = state.isSubmittingAction,
            onConfirmSod = { openingSafeCash, deviceChecked, stockValidated, overrideReason, briefingNotes ->
                viewModel.openStartOfDay(
                    openingSafeCash = openingSafeCash,
                    deviceChecked = deviceChecked,
                    stockValidated = stockValidated,
                    overrideReason = overrideReason,
                    briefingNotes = briefingNotes
                )
            },
            onDismiss = { viewModel.popOverlay() }
        )

        is PosOverlay.EndOfDayModal -> EndOfDayModal(
            branchName = state.activeBranchLabel,
            preview = state.eodPreview,
            isLoading = state.isLoadingStoreDay,
            isSubmitting = state.isSubmittingAction,
            onConfirmEod = { storeDayId, actualCash, actualQris, actualTransfer, actualDebit, varianceReason, varianceApproved, notes, generateAutoPo ->
                viewModel.closeEndOfDay(
                    storeDayId = storeDayId,
                    actualCash = actualCash,
                    actualQrisSettlement = actualQris,
                    actualTransferSettlement = actualTransfer,
                    actualDebitSettlement = actualDebit,
                    varianceReason = varianceReason,
                    varianceApproved = varianceApproved,
                    notes = notes,
                    generateAutoPo = generateAutoPo
                )
            },
            onDismiss = { viewModel.popOverlay() }
        )

        is PosOverlay.StoreDaySummaryModal -> {
            val latestDay = state.storeDays.firstOrNull { it.id == overlay.storeDay.id } ?: overlay.storeDay
            StoreDaySummaryModal(
                storeDay = latestDay,
                isOwner = state.isOwner,
                bluetoothConfig = state.bluetoothPrinterConfig,
                isPrintingBluetooth = state.isPrintingBluetooth,
                isSubmitting = state.isSubmittingAction,
                storeSettings = state.storeSettings,
                onFeedbackToast = { msg, ok -> viewModel.showToast(msg, if (ok) ToastType.SUCCESS else ToastType.ERROR) },
                onPrintBluetooth = { viewModel.printEodReportBluetooth(latestDay) },
                onRetrySync = { viewModel.retrySyncStoreDay(latestDay.id) },
                onRequestReopen = { viewModel.pushOverlay(PosOverlay.ReopenEodModal(latestDay)) },
                onDismiss = { viewModel.popOverlay() }
            )
        }

        is PosOverlay.SafeDropModal -> SafeDropModal(
            activeStoreDay = state.activeStoreDay,
            safeDrops = state.safeDrops,
            isSubmitting = state.isSubmittingAction,
            onSubmitSafeDrop = { type, amount, referenceNo, notes ->
                viewModel.createSafeDrop(
                    type = type,
                    amount = amount,
                    referenceNo = referenceNo,
                    notes = notes
                )
            },
            onDismiss = { viewModel.popOverlay() }
        )

        is PosOverlay.StoreDayHistoryModal -> StoreDayHistoryModal(
            storeDays = state.storeDays,
            safeDrops = state.safeDrops,
            isLoading = state.isLoadingStoreDay,
            onSelectStoreDay = { day -> viewModel.pushOverlay(PosOverlay.StoreDaySummaryModal(day)) },
            onDismiss = { viewModel.popOverlay() }
        )

        is PosOverlay.BranchDayMonitorModal -> BranchDayMonitorModal(
            monitors = state.branchDayMonitors,
            isLoading = state.isLoadingBranchDayMonitor,
            isSubmitting = state.isSubmittingAction,
            onRefresh = { viewModel.refreshBranchDayMonitor() },
            onSelectStoreDay = { day -> viewModel.pushOverlay(PosOverlay.StoreDaySummaryModal(day)) },
            onRetrySync = { dayId -> viewModel.retrySyncStoreDay(dayId) },
            onRequestReopen = { day -> viewModel.pushOverlay(PosOverlay.ReopenEodModal(day)) },
            onDismiss = { viewModel.popOverlay() }
        )

        is PosOverlay.ReopenEodModal -> ReopenEodModal(
            storeDay = overlay.storeDay,
            isSubmitting = state.isSubmittingAction,
            onConfirmReopen = { reason -> viewModel.reopenStoreDay(overlay.storeDay.id, reason) },
            onDismiss = { viewModel.popOverlay() }
        )

        is PosOverlay.StockTransferListModal -> StockTransferListModal(
            transfers = state.stockTransfers,
            activeBranchId = state.activeBranchId,
            isOwner = state.isDcManager,
            isLoading = state.isLoadingTransfers,
            onRefresh = { viewModel.loadStockTransfers() },
            onCreateClick = { viewModel.openCreateStockTransferModal() },
            onSelectTransfer = { trf -> viewModel.pushOverlay(PosOverlay.StockTransferDetailModal(trf)) },
            onDismiss = { viewModel.popOverlay() }
        )

        is PosOverlay.CreateStockTransferModal -> {
            val masterProducts = (state.supplierCatalogProducts + state.catalogProducts + state.posProducts)
                .distinctBy { it.id }
            CreateStockTransferModal(
                branches = state.branches,
                activeBranchId = state.activeBranchId,
                isOwner = state.isDcManager,
                products = masterProducts,
                isSubmitting = state.isSubmittingAction,
                onSubmit = { sourceBranchId, targetBranchId, items, notes ->
                    viewModel.createAndDispatchStockTransfer(
                        sourceBranchId = sourceBranchId,
                        targetBranchId = targetBranchId,
                        items = items,
                        notes = notes
                    )
                },
                onDismiss = { viewModel.popOverlay() }
            )
        }

        is PosOverlay.StockTransferDetailModal -> {
            val latestTransfer = state.stockTransfers.firstOrNull { it.id == overlay.transfer.id } ?: overlay.transfer
            StockTransferDetailModal(
                transfer = latestTransfer,
                activeBranchId = state.activeBranchId,
                isOwner = state.isDcManager,
                canOverrideReceive = state.isOwner,
                isSubmitting = state.isSubmittingAction,
                storeSettings = state.storeSettings,
                onFeedbackToast = { msg, ok -> viewModel.showToast(msg, if (ok) ToastType.SUCCESS else ToastType.ERROR) },
                onReceive = { trfId -> viewModel.receiveStockTransfer(trfId) },
                onCancel = { trfId, reason -> viewModel.cancelStockTransfer(trfId, reason) },
                onDismiss = { viewModel.popOverlay() }
            )
        }

        is PosOverlay.PkmManagerModal -> {
            val masterProducts = (state.supplierCatalogProducts + state.catalogProducts + state.posProducts)
                .distinctBy { it.id }
            PkmManagerModal(
                branches = state.branches,
                selectedBranchId = state.pkmSelectedBranchId.ifBlank { state.activeBranchId },
                items = state.pkmCalculations,
                products = masterProducts,
                isLoading = state.isLoadingPkm,
                isSubmitting = state.isSubmittingAction,
                onSelectBranch = { branchId, windowDays ->
                    viewModel.calculateBranchPkm(branchId = branchId, windowDaysOverride = windowDays)
                },
                onApplyRecalculatedPkm = { branchId, windowDays ->
                    viewModel.applyRecalculatedPkm(branchId = branchId, windowDaysOverride = windowDays)
                },
                onEditProductPkm = { product, branchId ->
                    viewModel.openEditPkmConfigModal(product = product, branchId = branchId)
                },
                onDismiss = { viewModel.popOverlay() }
            )
        }

        is PosOverlay.EditPkmConfigModal -> {
            val targetBranchName = state.branches.firstOrNull { it.id == overlay.branchId }?.name
                ?: state.activeBranchLabel
            EditPkmConfigModal(
                product = overlay.product,
                branchId = overlay.branchId,
                branchName = targetBranchName,
                isSubmitting = state.isSubmittingAction,
                onSave = { branchId, productId, pkmQty, displayMin, maxCap, leadTime, safetyDays, shelfLife, windowDays, minItemQty, skipBelowMinor ->
                    viewModel.saveProductPkmConfig(
                        branchId = branchId,
                        productId = productId,
                        pkmQty = pkmQty,
                        displayMinCapacity = displayMin,
                        maxStockCapacity = maxCap,
                        leadTimeDays = leadTime,
                        safetyStockDays = safetyDays,
                        shelfLifeDays = shelfLife,
                        pkmWindowDays = windowDays,
                        minItemOrderQty = minItemQty,
                        skipBelowMinor = skipBelowMinor
                    )
                },
                onDismiss = { viewModel.popOverlay() }
            )
        }

        is PosOverlay.PurchaseOrderListModal -> PurchaseOrderListModal(
            purchaseOrders = state.purchaseOrders,
            activeBranchId = state.activeBranchId,
            isOwner = state.isDcManager,
            isLoading = state.isLoadingPurchaseOrders,
            onRefresh = { viewModel.loadPurchaseOrders() },
            onCreateClick = { viewModel.openCreatePurchaseOrderModal() },
            onOpenConsolidate = { viewModel.pushOverlay(PosOverlay.ConsolidateMasterPoModal) },
            onSelectPo = { po -> viewModel.pushOverlay(PosOverlay.PurchaseOrderDetailModal(po)) },
            onDismiss = { viewModel.popOverlay() }
        )

        is PosOverlay.CreatePurchaseOrderModal -> {
            val masterProducts = (state.supplierCatalogProducts + state.catalogProducts + state.posProducts)
                .distinctBy { it.id }
            CreatePurchaseOrderModal(
                branches = state.branches,
                activeBranchId = state.activeBranchId,
                isOwner = state.isDcManager,
                suppliers = state.suppliers,
                products = masterProducts,
                pkmSuggestions = state.pkmCalculations,
                isSubmitting = state.isSubmittingAction,
                onSubmit = { branchId, supplierId, items, notes ->
                    viewModel.createPurchaseOrder(
                        branchId = branchId,
                        supplierId = supplierId,
                        items = items,
                        notes = notes
                    )
                },
                onDismiss = { viewModel.popOverlay() }
            )
        }

        is PosOverlay.PurchaseOrderDetailModal -> {
            val latestPo = state.purchaseOrders.firstOrNull { it.id == overlay.po.id } ?: overlay.po
            PurchaseOrderDetailModal(
                po = latestPo,
                activeBranchId = state.activeBranchId,
                isOwner = state.isDcManager,
                canOverrideReceive = state.isOwner,
                isSubmitting = state.isSubmittingAction,
                storeSettings = state.storeSettings,
                onFeedbackToast = { msg, ok -> viewModel.showToast(msg, if (ok) ToastType.SUCCESS else ToastType.ERROR) },
                onApprove = { poId -> viewModel.approvePurchaseOrder(poId) },
                onDispatchFromDc = { poId -> viewModel.dispatchBranchPoFromDcStock(poId) },
                onReject = { poId, reason -> viewModel.rejectPurchaseOrder(poId, reason) },
                onReceive = { poId -> viewModel.receivePurchaseOrder(poId) },
                onReceiveBkl = { poId, qtyMap, invNo, payStatus, paidAmt, dueDate, notes, closeNow ->
                    viewModel.receivePurchaseOrder(
                        poId = poId,
                        receivedQtyByProduct = qtyMap,
                        bklInvoiceNumber = invNo,
                        paymentStatusInput = payStatus,
                        paidAmountInput = paidAmt,
                        dueDate = dueDate,
                        receiptNotes = notes,
                        closePoNow = closeNow
                    )
                },
                onDismiss = { viewModel.popOverlay() }
            )
        }

        is PosOverlay.DcHubModal -> DcHubModal(
            state = state,
            onRefreshAll = {
                viewModel.loadPurchaseOrders("ALL")
                viewModel.loadDcMasterPos()
                viewModel.loadStockTransfers("ALL")
                viewModel.loadBranchReturns("ALL")
                viewModel.loadDcBadStocks()
            },
            onOpenBranchSkuActivation = { viewModel.openBranchSkuActivationModal() },
            onOpenBranchReturns = { viewModel.openBranchReturnsModal() },
            onOpenConsolidateMasterPo = { viewModel.pushOverlay(PosOverlay.ConsolidateMasterPoModal) },
            onOpenCreateBufferPo = { viewModel.pushOverlay(PosOverlay.CreateDcBufferPoModal) },
            onSelectBranchPo = { po -> viewModel.pushOverlay(PosOverlay.PurchaseOrderDetailModal(po)) },
            onDispatchBranchPoFromDc = { poId -> viewModel.dispatchBranchPoFromDcStock(poId) },
            onSelectMasterPo = { mpo -> viewModel.pushOverlay(PosOverlay.DcMasterPoDetailModal(mpo)) },
            onOpenCreateTransfer = { viewModel.openCreateStockTransferModal() },
            onSelectTransfer = { trf -> viewModel.pushOverlay(PosOverlay.StockTransferDetailModal(trf)) },
            onOpenBadStock = { viewModel.openDcBadStockModal() },
            onDismiss = { viewModel.popOverlay() }
        )

        is PosOverlay.ConsolidateMasterPoModal -> ConsolidateMasterPoModal(
            purchaseOrders = state.purchaseOrders,
            isSubmitting = state.isSubmittingAction,
            onConsolidate = { ids, notes -> viewModel.consolidateBranchPosToMasterPo(ids, notes) },
            onDismiss = { viewModel.popOverlay() }
        )

        is PosOverlay.CreateDcBufferPoModal -> {
            val masterProducts = (state.supplierCatalogProducts + state.catalogProducts + state.posProducts)
                .distinctBy { it.id }
            CreateDcBufferPoModal(
                suppliers = state.suppliers,
                products = masterProducts,
                isSubmitting = state.isSubmittingAction,
                onSubmit = { supId, items, notes -> viewModel.createDcBufferPo(supId, items, notes) },
                onDismiss = { viewModel.popOverlay() }
            )
        }

        is PosOverlay.DcMasterPoDetailModal -> {
            val latestMaster = state.dcMasterPos.firstOrNull { it.id == overlay.masterPo.id } ?: overlay.masterPo
            DcMasterPoDetailModal(
                masterPo = latestMaster,
                isSubmitting = state.isSubmittingAction,
                storeSettings = state.storeSettings,
                onFeedbackToast = { msg, ok -> viewModel.showToast(msg, if (ok) ToastType.SUCCESS else ToastType.ERROR) },
                onSendToSupplier = { id -> viewModel.sendDcMasterPoToSupplier(id) },
                onOpenReceipt = { mpo -> viewModel.pushOverlay(PosOverlay.DcMasterPoReceiptModal(mpo)) },
                onDismiss = { viewModel.popOverlay() }
            )
        }

        is PosOverlay.DcMasterPoReceiptModal -> {
            val latestMaster = state.dcMasterPos.firstOrNull { it.id == overlay.masterPo.id } ?: overlay.masterPo
            val masterProducts = (state.supplierCatalogProducts + state.catalogProducts + state.posProducts)
                .distinctBy { it.id }
            DcMasterPoReceiptModal(
                masterPo = latestMaster,
                allProducts = masterProducts,
                isSubmitting = state.isSubmittingAction,
                onSubmitReceipt = { masterPoId, invoiceNo, invoiceDate, adjustedItems, asExpense, paymentStatus, paidAmount, dueDate, notes ->
                    viewModel.receiptDcMasterPoToStock(
                        masterPoId = masterPoId,
                        invoiceNumber = invoiceNo,
                        invoiceDate = invoiceDate,
                        adjustedItems = adjustedItems,
                        recordAsExpense = asExpense,
                        paymentStatus = paymentStatus,
                        paidAmount = paidAmount,
                        dueDate = dueDate,
                        notes = notes
                    )
                },
                onDismiss = { viewModel.popOverlay() }
            )
        }

        is PosOverlay.BranchSkuActivationModal -> BranchSkuActivationModal(
            branches = state.branches,
            selectedBranchId = state.skuActivationTargetBranchId.ifBlank { overlay.initialBranchId },
            items = state.skuActivationItems,
            isLoading = state.isLoadingSkuActivation,
            isSubmitting = state.isSubmittingAction,
            onSelectBranch = { branchId -> viewModel.loadBranchSkuActivationCatalog(branchId) },
            onSaveActivation = { branchId, toActivate, toDeactivate ->
                viewModel.activateBranchSkus(branchId, toActivate, toDeactivate)
            },
            onCopyFromBranch = { sourceBranchId, targetBranchId ->
                viewModel.copyActiveSkusFromBranch(sourceBranchId, targetBranchId)
            },
            onDismiss = { viewModel.popOverlay() }
        )

        is PosOverlay.BranchReturnListModal -> BranchReturnListModal(
            returns = state.branchReturns,
            activeBranchId = state.activeBranchId,
            isOwner = state.isOwner,
            isDcManager = state.isDcManager,
            isHeadOfficeBranch = state.activeBranch?.isHeadOffice == true,
            isLoading = state.isLoadingBranchReturns,
            onRefresh = { viewModel.loadBranchReturns() },
            onCreateClick = { viewModel.openCreateBranchReturnModal() },
            onSelectReturn = { br -> viewModel.pushOverlay(PosOverlay.BranchReturnDetailModal(br)) },
            onDismiss = { viewModel.popOverlay() }
        )

        is PosOverlay.CreateBranchReturnModal -> {
            val masterProducts = (state.supplierCatalogProducts + state.catalogProducts + state.posProducts)
                .distinctBy { it.id }
            CreateBranchReturnModal(
                branches = state.branches,
                activeBranchId = state.activeBranchId,
                isDcManager = state.isDcManager,
                transfers = state.stockTransfers,
                products = masterProducts,
                isSubmitting = state.isSubmittingAction,
                onSubmit = { branchId, returnCode, blCondition, refTransferId, items, notes ->
                    viewModel.createBranchReturn(
                        branchId = branchId,
                        returnCode = returnCode,
                        blCondition = blCondition,
                        refTransferId = refTransferId,
                        items = items,
                        notes = notes
                    )
                },
                onDismiss = { viewModel.popOverlay() }
            )
        }

        is PosOverlay.BranchReturnDetailModal -> {
            val latestRet = state.branchReturns.firstOrNull { it.id == overlay.branchReturn.id } ?: overlay.branchReturn
            BranchReturnDetailModal(
                branchReturn = latestRet,
                activeBranchId = state.activeBranchId,
                isOwner = state.isOwner,
                isDcManager = state.isDcManager,
                isSubmitting = state.isSubmittingAction,
                storeSettings = state.storeSettings,
                onFeedbackToast = { msg, ok -> viewModel.showToast(msg, if (ok) ToastType.SUCCESS else ToastType.ERROR) },
                onAuthorizeBta = { id -> viewModel.authorizeBtaOver24h(id) },
                onReceiptByDc = { id -> viewModel.receiptBranchReturnByDc(id) },
                onRejectByDc = { id, reason -> viewModel.rejectBranchReturnByDc(id, reason) },
                onAcceptRejectedByStore = { id -> viewModel.acceptRejectedReturnByStore(id) },
                onDisputeRejectedByStore = { id, reason -> viewModel.disputeRejectedReturnByStore(id, reason) },
                onOwnerResolveDispute = { id, winner, note ->
                    viewModel.ownerResolveBranchReturnDispute(id, winner, note)
                },
                onDismiss = { viewModel.popOverlay() }
            )
        }

        is PosOverlay.DcBadStockModal -> DcBadStockModal(
            entries = state.dcBadStocks,
            logs = state.dcBadStockLogs,
            storeSettings = state.storeSettings,
            isLoading = state.isLoadingDcBadStocks,
            isSubmitting = state.isSubmittingAction,
            onRefresh = { viewModel.loadDcBadStocks() },
            onDispose = { badStockId, actionStatus, notes ->
                viewModel.disposeDcBadStock(badStockId, actionStatus, notes)
            },
            onFeedbackToast = { msg, isErr ->
                viewModel.showToast(msg, if (isErr) ToastType.ERROR else ToastType.SUCCESS)
            },
            onDismiss = { viewModel.popOverlay() }
        )

        is PosOverlay.DocumentPrintPromptModal -> DocumentPrintPromptModal(
            heading = overlay.heading,
            subtitle = overlay.subtitle,
            targets = overlay.targets,
            storeSettings = state.storeSettings,
            bluetoothConfig = state.bluetoothPrinterConfig,
            isPrintingBluetooth = state.isPrintingBluetooth,
            onPrintBluetoothEod = { day -> viewModel.printEodReportBluetooth(day) },
            onFeedbackToast = { msg, ok -> viewModel.showToast(msg, if (ok) ToastType.SUCCESS else ToastType.ERROR) },
            onDismiss = { viewModel.popOverlay() }
        )
    }
}
