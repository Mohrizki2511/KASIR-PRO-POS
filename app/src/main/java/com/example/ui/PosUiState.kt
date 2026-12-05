package com.example.ui

import com.example.config.FirebaseProjectConfig
import com.example.data.model.BluetoothPrinterConfig
import com.example.data.model.BluetoothPrinterDevice
import com.example.data.model.Branch
import com.example.data.model.BranchDayMonitorItem
import com.example.data.model.BranchReturn
import com.example.data.model.BranchSkuActivationItem
import com.example.data.model.CartItem
import com.example.data.model.Customer
import com.example.data.model.DashboardSummary
import com.example.data.model.DateRangeFilter
import com.example.data.model.DcBadStockEntry
import com.example.data.model.DcBadStockLog
import com.example.data.model.DcMasterPo
import com.example.data.model.EodPreviewSummary
import com.example.data.model.Expense
import com.example.data.model.ExportReportType
import com.example.data.model.HoldBill
import com.example.data.model.MainTab
import com.example.data.model.PaymentMethod
import com.example.data.model.PkmCalculationItem
import com.example.data.model.PriceCluster
import com.example.data.model.Product
import com.example.data.model.PurchaseOrder
import com.example.data.model.SafeDrop
import com.example.data.model.Shift
import com.example.data.model.ShiftDateFilter
import com.example.data.model.SodPrecheckSummary
import com.example.data.model.StockDateFilter
import com.example.data.model.StockLog
import com.example.data.model.StockTransfer
import com.example.data.model.StoreDay
import com.example.data.model.StoreSettings
import com.example.data.model.Supplier
import com.example.data.model.SupplierDebtPayment
import com.example.data.model.SupplierInvoice
import com.example.data.model.SupplierReturn
import com.example.data.model.ToastMessage
import com.example.data.model.Transaction
import com.example.data.model.User
import com.example.util.DocumentPrintTarget
import com.example.util.ImportPreviewResult

sealed interface PosOverlay {
    data object CartSheet : PosOverlay
    data object HoldBillsSheet : PosOverlay
    data object OpenShiftModal : PosOverlay
    data class CloseShiftModal(val shift: Shift) : PosOverlay
    data class ShiftSummaryModal(val closedShift: Shift) : PosOverlay
    data class ShiftDetailModal(val shift: Shift) : PosOverlay
    data object ShiftHistoryModal : PosOverlay
    data class ReceiptModal(val transaction: Transaction) : PosOverlay
    data class TransactionDetailSheet(val transaction: Transaction) : PosOverlay
    data class VoidTransactionModal(val transaction: Transaction) : PosOverlay
    data object BarcodeScannerModal : PosOverlay
    data object StockLogsBarcodeScannerModal : PosOverlay
    data object CustomerBarcodeScannerModal : PosOverlay
    data class ProductFormModal(val product: Product?) : PosOverlay
    data class AdjustStockModal(val product: Product) : PosOverlay
    data class CustomerFormModal(val customer: Customer?) : PosOverlay
    data class CustomerBarcodeModal(val customer: Customer) : PosOverlay
    data class ExpenseFormModal(val expense: Expense?) : PosOverlay
    data class UserFormModal(val user: User?) : PosOverlay
    data object StoreSettingsModal : PosOverlay
    data object ChangePinModal : PosOverlay
    data object LogoutConfirmModal : PosOverlay
    data class DeleteProductConfirm(val product: Product) : PosOverlay
    data class DeleteCustomerConfirm(val customer: Customer) : PosOverlay
    data class DeleteExpenseConfirm(val expense: Expense) : PosOverlay
    data class DeleteUserConfirm(val user: User) : PosOverlay
    data object ManageUsersSheet : PosOverlay
    data object ManageBranchesSheet : PosOverlay
    data class BranchFormModal(val branch: Branch?) : PosOverlay
    data class DeleteBranchConfirm(val branch: Branch) : PosOverlay
    data object BranchSwitcherModal : PosOverlay
    data object ManagePriceClustersSheet : PosOverlay
    data class PriceClusterFormModal(val cluster: PriceCluster?) : PosOverlay
    data class DeletePriceClusterConfirm(val cluster: PriceCluster) : PosOverlay
    data object BluetoothPrinterSheet : PosOverlay
    data class ExportReportsModal(
        val initialReportType: ExportReportType = ExportReportType.SALES_DETAIL
    ) : PosOverlay
    data object FirebaseGuideModal : PosOverlay
    data object AppUserGuideModal : PosOverlay
    data object FirebaseConfigModal : PosOverlay
    data class SupplierFormModal(val supplier: Supplier?) : PosOverlay
    data class SupplierProductsModal(val supplier: Supplier) : PosOverlay
    data class ReceiveSupplierInvoiceModal(val preselectedSupplier: Supplier?) : PosOverlay
    data class SupplierInvoiceDetailModal(val invoice: SupplierInvoice) : PosOverlay
    data class PaySupplierDebtModal(val invoice: SupplierInvoice) : PosOverlay
    data class CreateSupplierReturnModal(
        val preselectedSupplier: Supplier? = null,
        val preselectedInvoice: SupplierInvoice? = null
    ) : PosOverlay
    data class SupplierReturnDetailModal(val supplierReturn: SupplierReturn) : PosOverlay
    data class DeleteSupplierConfirm(val supplier: Supplier) : PosOverlay
    data object ImportCatalogModal : PosOverlay
    data object StartOfDayModal : PosOverlay
    data object EndOfDayModal : PosOverlay
    data class StoreDaySummaryModal(val storeDay: StoreDay) : PosOverlay
    data object SafeDropModal : PosOverlay
    data object StoreDayHistoryModal : PosOverlay
    data object BranchDayMonitorModal : PosOverlay
    data class ReopenEodModal(val storeDay: StoreDay) : PosOverlay
    data object StockTransferListModal : PosOverlay
    data object CreateStockTransferModal : PosOverlay
    data class StockTransferDetailModal(val transfer: StockTransfer) : PosOverlay
    data object PkmManagerModal : PosOverlay
    data class EditPkmConfigModal(val product: Product, val branchId: String) : PosOverlay
    data object PurchaseOrderListModal : PosOverlay
    data object CreatePurchaseOrderModal : PosOverlay
    data class PurchaseOrderDetailModal(val po: PurchaseOrder) : PosOverlay
    data object DcHubModal : PosOverlay
    data object ConsolidateMasterPoModal : PosOverlay
    data object CreateDcBufferPoModal : PosOverlay
    data class DcMasterPoDetailModal(val masterPo: DcMasterPo) : PosOverlay
    data class DcMasterPoReceiptModal(val masterPo: DcMasterPo) : PosOverlay
    data class BranchSkuActivationModal(val initialBranchId: String = "") : PosOverlay
    data object BranchReturnListModal : PosOverlay
    data object CreateBranchReturnModal : PosOverlay
    data class BranchReturnDetailModal(val branchReturn: BranchReturn) : PosOverlay
    data object DcBadStockModal : PosOverlay
    data class DocumentPrintPromptModal(
        val heading: String,
        val subtitle: String,
        val targets: List<DocumentPrintTarget>
    ) : PosOverlay
}

data class PosUiState(
    val isOnline: Boolean = true,
    val isLoggedIn: Boolean = false,
    val isLoggingIn: Boolean = false,
    val loginError: String? = null,
    val currentUser: User? = null,
    val branches: List<Branch> = emptyList(),
    val activeBranchId: String = "",
    val isLoadingBranches: Boolean = false,
    val selectedReportBranchId: String = "",
    val priceClusters: List<PriceCluster> = emptyList(),
    val isLoadingPriceClusters: Boolean = false,
    val firebaseConfig: FirebaseProjectConfig = FirebaseProjectConfig(),
    val storeSettings: StoreSettings = StoreSettings(),
    val activeTab: MainTab = MainTab.POS,
    val overlayStack: List<PosOverlay> = emptyList(),
    val toasts: List<ToastMessage> = emptyList(),

    // Store Day (SOD / EOD / Safe Drop)
    val activeStoreDay: StoreDay? = null,
    val storeDays: List<StoreDay> = emptyList(),
    val safeDrops: List<SafeDrop> = emptyList(),
    val sodPrecheck: SodPrecheckSummary? = null,
    val eodPreview: EodPreviewSummary? = null,
    val branchDayMonitors: List<BranchDayMonitorItem> = emptyList(),
    val isLoadingStoreDay: Boolean = false,
    val isLoadingBranchDayMonitor: Boolean = false,

    // Shift
    val activeShift: Shift? = null,
    val shifts: List<Shift> = emptyList(),
    val shiftsHasMore: Boolean = false,
    val isLoadingShift: Boolean = false,
    val isLoadingShiftsList: Boolean = false,
    val shiftDateFilter: ShiftDateFilter = ShiftDateFilter.ALL,
    val shiftCustomFrom: String = "",
    val shiftCustomTo: String = "",
    val selectedShiftTransactions: List<Transaction> = emptyList(),
    val isLoadingShiftTransactions: Boolean = false,

    // POS & Products
    val posProducts: List<Product> = emptyList(),
    val posCategories: List<String> = emptyList(),
    val posSearchQuery: String = "",
    val posSelectedCategory: String = "",
    val posHasMore: Boolean = false,
    val isLoadingPosProducts: Boolean = false,
    val isRefreshingPos: Boolean = false,
    val lastTappedProductId: String? = null,

    // Cart & Checkout
    val cartItems: List<CartItem> = emptyList(),
    val selectedCustomer: Customer? = null,
    val cartDiscountText: String = "",
    val cartRedeemPoints: Int = 0,
    val cartRedeemPointValue: Double = 100.0,
    val selectedPaymentMethod: PaymentMethod = PaymentMethod.TUNAI,
    val amountPaidText: String = "",
    val cartNotes: String = "",
    val isProcessingPayment: Boolean = false,
    val holdBills: List<HoldBill> = emptyList(),

    // Transactions Tab
    val transactions: List<Transaction> = emptyList(),
    val txSearchQuery: String = "",
    val txStatusFilter: String = "", // "", COMPLETED, VOID
    val txDateFilter: DateRangeFilter = DateRangeFilter.TODAY,
    val txCustomFrom: String = "",
    val txCustomTo: String = "",
    val txHasMore: Boolean = false,
    val isLoadingTransactions: Boolean = false,
    val isRefreshingTransactions: Boolean = false,

    // Products & Stock Tab
    val catalogSubTab: Int = 0, // 0 = Produk, 1 = Mutasi Stok, 2 = Supplier
    val catalogProducts: List<Product> = emptyList(),
    val catalogSearchQuery: String = "",
    val catalogCategory: String = "",
    val catalogLowStockOnly: Boolean = false,
    val catalogHasMore: Boolean = false,
    val isLoadingCatalog: Boolean = false,
    val isRefreshingCatalog: Boolean = false,
    val stockLogs: List<StockLog> = emptyList(),
    val stockLogsSearchQuery: String = "",
    val stockLogsTypeFilter: String = "",
    val stockLogsViewMode: Int = 0, // 0 = Tabel Harian, 1 = Detail Log
    val stockLogsDateFilter: StockDateFilter = StockDateFilter.ALL,
    val stockLogsCustomFrom: String = "",
    val stockLogsCustomTo: String = "",
    val stockLogsHasMore: Boolean = false,
    val isLoadingStockLogs: Boolean = false,

    // Suppliers, Purchase Invoices & Returns (Products Tab - Admin)
    val suppliers: List<Supplier> = emptyList(),
    val supplierInvoices: List<SupplierInvoice> = emptyList(),
    val supplierDebtPayments: List<SupplierDebtPayment> = emptyList(),
    val supplierReturns: List<SupplierReturn> = emptyList(),
    val supplierSearchQuery: String = "",
    val supplierInvoiceFilter: String = "ALL", // ALL | UNPAID | OVERDUE | PAID
    val supplierSubView: Int = 0, // 0 = Daftar Supplier, 1 = Riwayat Faktur, 2 = Riwayat Retur
    val isLoadingSuppliers: Boolean = false,
    val isLoadingSupplierInvoices: Boolean = false,
    val isLoadingSupplierReturns: Boolean = false,
    val supplierCatalogProducts: List<Product> = emptyList(),
    val importPreview: ImportPreviewResult? = null,

    // Stock Transfers, PKM & Purchase Orders (Tahap 4)
    val stockTransfers: List<StockTransfer> = emptyList(),
    val isLoadingTransfers: Boolean = false,
    val purchaseOrders: List<PurchaseOrder> = emptyList(),
    val isLoadingPurchaseOrders: Boolean = false,
    val pkmCalculations: List<PkmCalculationItem> = emptyList(),
    val isLoadingPkm: Boolean = false,
    val pkmSelectedBranchId: String = "",

    // DC Master PO, Branch SKU Activation, Branch Returns & Bad Stock DC
    val dcMasterPos: List<DcMasterPo> = emptyList(),
    val isLoadingDcMasterPos: Boolean = false,
    val branchReturns: List<BranchReturn> = emptyList(),
    val isLoadingBranchReturns: Boolean = false,
    val dcBadStocks: List<DcBadStockEntry> = emptyList(),
    val dcBadStockLogs: List<DcBadStockLog> = emptyList(),
    val isLoadingDcBadStocks: Boolean = false,
    val skuActivationTargetBranchId: String = "",
    val skuActivationItems: List<BranchSkuActivationItem> = emptyList(),
    val isLoadingSkuActivation: Boolean = false,

    // Reports & Expenses Tab
    val reportDateFilter: DateRangeFilter = DateRangeFilter.TODAY,
    val reportCustomFrom: String = "",
    val reportCustomTo: String = "",
    val dashboardSummary: DashboardSummary? = null,
    val isLoadingReports: Boolean = false,
    val reportOpnameLogs: List<StockLog> = emptyList(),
    val isLoadingReportOpname: Boolean = false,
    val expenses: List<Expense> = emptyList(),
    val expensesHasMore: Boolean = false,
    val isLoadingExpenses: Boolean = false,

    // Customers & Users (More Tab)
    val customers: List<Customer> = emptyList(),
    val customerSearchQuery: String = "",
    val customersHasMore: Boolean = false,
    val isLoadingCustomers: Boolean = false,
    val users: List<User> = emptyList(),
    val isLoadingUsers: Boolean = false,

    // Sync & Global Submitting
    val isSyncing: Boolean = false,
    val isSubmittingAction: Boolean = false,

    // Bluetooth Thermal Printer
    val bluetoothPrinterConfig: BluetoothPrinterConfig = BluetoothPrinterConfig(),
    val pairedBluetoothDevices: List<BluetoothPrinterDevice> = emptyList(),
    val isPrintingBluetooth: Boolean = false,
    val isExportingReport: Boolean = false
) {
    val pendingSyncCount: Int
        get() = transactions.count { it.isPendingSync } +
            expenses.count { it.isPendingSync } +
            storeDays.count { it.isPendingSync } +
            safeDrops.count { it.isPendingSync } +
            purchaseOrders.count { it.isPendingSync } +
            dcMasterPos.count { it.isPendingSync } +
            branchReturns.count { it.isPendingSync }

    val isStoreOpenForTransactions: Boolean
        get() = activeStoreDay?.isOpenForBusiness == true

    val cartTotalCount: Int
        get() = cartItems.sumOf { it.qty }

    val cartSubtotal: Double
        get() = cartItems.sumOf { it.lineSubtotal }

    val cartDiscountAmount: Double
        get() = (cartDiscountText.toDoubleOrNull() ?: 0.0).coerceIn(0.0, cartSubtotal)

    val cartTaxAmount: Double
        get() {
            val taxable = (cartSubtotal - cartDiscountAmount).coerceAtLeast(0.0)
            return taxable * (storeSettings.taxPercent.coerceAtLeast(0.0) / 100.0)
        }

    val cartTotalBeforeRedeem: Double
        get() = ((cartSubtotal - cartDiscountAmount).coerceAtLeast(0.0) + cartTaxAmount)

    val lockedRedeemPointValue: Double
        get() = storeSettings.redeemPointValue.takeIf { it > 0.0 }
            ?: cartRedeemPointValue.takeIf { it > 0.0 }
            ?: 100.0

    val cartRedeemDiscountAmount: Double
        get() = if (selectedCustomer != null && cartRedeemPoints > 0 && lockedRedeemPointValue > 0.0) {
            (cartRedeemPoints * lockedRedeemPointValue).coerceIn(0.0, cartTotalBeforeRedeem)
        } else 0.0

    val cartGrandTotal: Double
        get() = (cartTotalBeforeRedeem - cartRedeemDiscountAmount).coerceAtLeast(0.0)

    val parsedAmountPaid: Double
        get() = amountPaidText.toDoubleOrNull() ?: 0.0

    val isOwner: Boolean
        get() = currentUser?.isOwner == true

    val isAdminDc: Boolean
        get() = currentUser?.isAdminDc == true

    val isDcManager: Boolean
        get() = currentUser?.isDcManager == true

    val isCashierBlocked: Boolean
        get() = currentUser?.isCashierBlocked == true

    val activeBranch: Branch?
        get() = branches.firstOrNull { it.id == activeBranchId }
            ?: branches.firstOrNull { it.isHeadOffice && it.isActive }
            ?: branches.firstOrNull { it.isActive }

    val activeBranchLabel: String
        get() = activeBranch?.name?.takeIf { it.isNotBlank() }
            ?: currentUser?.branchName?.takeIf { it.isNotBlank() }
            ?: storeSettings.storeName.ifBlank { "Cabang Pusat" }

    val activePriceCluster: PriceCluster?
        get() {
            val cid = activeBranch?.clusterId?.trim().orEmpty()
            if (cid.isBlank()) return null
            return priceClusters.firstOrNull { it.id == cid && it.isActive }
        }

    val effectiveReportBranchId: String
        get() = if (isOwner) {
            selectedReportBranchId.ifBlank { activeBranchId.ifBlank { "ALL" } }
        } else {
            activeBranchId
        }

    val cartChangeAmount: Double
        get() = if (selectedPaymentMethod == PaymentMethod.TUNAI) {
            (parsedAmountPaid - cartGrandTotal).coerceAtLeast(0.0)
        } else 0.0
}
