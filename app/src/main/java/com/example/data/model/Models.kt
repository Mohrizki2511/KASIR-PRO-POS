package com.example.data.model

data class Branch(
    val id: String = "",
    val code: String = "",
    val name: String = "",
    val address: String = "",
    val phone: String = "",
    val receiptFooter: String = "Terima kasih atas kunjungan Anda!",
    val taxPercent: Double = 0.0,
    val clusterId: String = "",
    val isHeadOffice: Boolean = false,
    val cashToleranceAmount: Double = 0.0,
    val activeBusinessDate: String = "",
    val isActive: Boolean = true,
    val createdAt: String = "",
    val updatedAt: String = ""
)

data class PriceCluster(
    val id: String = "",
    val name: String = "",
    val grossMarginPercent: Double = 0.0,
    val roundingStep: Int = 0, // 0 = Rp 1, 50, 100, 500, 1000
    val description: String = "",
    val isActive: Boolean = true,
    val createdAt: String = "",
    val updatedAt: String = ""
) {
    fun calculateSellPrice(costPrice: Double, fallbackSellPrice: Double): Double {
        if (!isActive || grossMarginPercent <= 0.0 || grossMarginPercent >= 99.5 || costPrice <= 0.0) {
            return fallbackSellPrice
        }
        val raw = costPrice / (1.0 - (grossMarginPercent / 100.0))
        return roundPrice(raw)
    }

    fun roundPrice(raw: Double): Double {
        if (raw <= 0.0) return 0.0
        return if (roundingStep > 1) {
            (kotlin.math.round(raw / roundingStep.toDouble()) * roundingStep.toDouble())
                .coerceAtLeast(roundingStep.toDouble())
        } else {
            kotlin.math.round(raw)
        }
    }
}

data class BranchStock(
    val id: String = "",
    val branchId: String = "",
    val branchName: String = "",
    val productId: String = "",
    val stock: Int = 0,
    val minStock: Int = 5,
    val displayMinCapacity: Int = 0,
    val maxStockCapacity: Int = 0,
    val pkmQty: Int = 0,
    val inTransitQty: Int = 0,
    val leadTimeDays: Int = 2,
    val safetyStockDays: Int = 1,
    val shelfLifeDays: Int = 0,
    val pkmWindowDays: Int = 28,
    val minItemOrderQty: Int = 1,
    val skipBelowMinor: Boolean = false,
    val avgDailySales: Double = 0.0,
    val pkmUpdatedAt: String = "",
    val reservedQty: Int = 0,
    val badStockQty: Int = 0,
    val isActiveAtBranch: Boolean = true,
    val updatedAt: String = ""
)

data class User(
    val id: String = "",
    val username: String = "",
    val fullName: String = "",
    val role: String = "kasir", // "owner" | "admin_dc" | "admin" | "kasir"
    val branchId: String = "",
    val branchName: String = "",
    val isActive: Boolean = true
) {
    val isOwner: Boolean
        get() = role.equals("owner", ignoreCase = true)

    val isAdminDc: Boolean
        get() = role.equals("admin_dc", ignoreCase = true)

    val isDcManager: Boolean
        get() = isOwner || isAdminDc

    val isAdmin: Boolean
        get() = isOwner || isAdminDc || role.equals("admin", ignoreCase = true)

    val isCashierBlocked: Boolean
        get() = isOwner || isAdminDc

    val roleLabel: String
        get() = when {
            isOwner -> "Owner"
            isAdminDc -> "Admin DC"
            role.equals("admin", ignoreCase = true) -> "Admin Cabang"
            else -> "Kasir"
        }
}

data class StoreSettings(
    val storeName: String = "KasirPro POS",
    val storeAddress: String = "",
    val storePhone: String = "",
    val receiptFooter: String = "Terima kasih atas kunjungan Anda!",
    val taxPercent: Double = 0.0,
    val pointsPerAmount: Double = 10000.0,
    val redeemPointValue: Double = 100.0
)

data class ProductUnitOption(
    val unitName: String = "",
    val conversionFactor: Int = 1,
    val sellPrice: Double = 0.0,
    val barcode: String = ""
)

data class WholesaleTier(
    val minQty: Int = 2,
    val unitPrice: Double = 0.0
)

data class Product(
    val id: String = "",
    val clientId: String? = null,
    val sku: String = "",
    val name: String = "",
    val category: String = "",
    val costPrice: Double = 0.0,
    val sellPrice: Double = 0.0,
    val stock: Int = 0,
    val minStock: Int = 5,
    val unit: String = "pcs",
    val isActive: Boolean = true,
    val additionalUnits: List<ProductUnitOption> = emptyList(),
    val wholesaleTiers: List<WholesaleTier> = emptyList(),
    val masterSellPrice: Double = sellPrice,
    val masterAdditionalUnits: List<ProductUnitOption> = additionalUnits,
    val masterWholesaleTiers: List<WholesaleTier> = wholesaleTiers,
    val appliedClusterId: String = "",
    val appliedClusterName: String = "",
    val appliedMarginPercent: Double = 0.0,
    val isBkl: Boolean = false,
    val minorQty: Int = 1,
    val displayMinCapacity: Int = 0,
    val maxStockCapacity: Int = 0,
    val pkmQty: Int = 0,
    val inTransitQty: Int = 0,
    val leadTimeDays: Int = 2,
    val safetyStockDays: Int = 1,
    val shelfLifeDays: Int = 0,
    val pkmWindowDays: Int = 28,
    val minItemOrderQty: Int = 1,
    val skipBelowMinor: Boolean = false,
    val avgDailySales: Double = 0.0,
    val reservedQty: Int = 0,
    val badStockQty: Int = 0,
    val isActiveAtBranch: Boolean = true
) {
    val isLowStock: Boolean
        get() = stock <= minStock

    val availableToDispatch: Int
        get() = (stock - reservedQty).coerceAtLeast(0)

    fun matchesBarcode(rawCode: String): Boolean {
        val code = rawCode.trim()
        if (code.isEmpty()) return false
        if (sku.equals(code, ignoreCase = true)) return true
        return additionalUnits.any { it.barcode.isNotBlank() && it.barcode.equals(code, ignoreCase = true) }
    }

    fun findUnitByBarcode(rawCode: String): ProductUnitOption? {
        val code = rawCode.trim()
        if (code.isEmpty()) return null
        return additionalUnits.firstOrNull {
            it.barcode.isNotBlank() && it.barcode.equals(code, ignoreCase = true)
        }
    }

    fun effectiveBaseUnitPrice(qtyInBaseUnit: Int): Double {
        if (wholesaleTiers.isEmpty() || qtyInBaseUnit <= 0) return sellPrice
        val matched = wholesaleTiers
            .filter { it.minQty >= 2 && it.unitPrice > 0.0 && qtyInBaseUnit >= it.minQty }
            .maxByOrNull { it.minQty }
        return matched?.unitPrice ?: sellPrice
    }

    fun hasWholesaleApplied(qtyInBaseUnit: Int): Boolean {
        if (wholesaleTiers.isEmpty() || qtyInBaseUnit <= 0) return false
        return wholesaleTiers.any { it.minQty >= 2 && it.unitPrice > 0.0 && qtyInBaseUnit >= it.minQty }
    }

    fun allUnitOptions(): List<ProductUnitOption> {
        val base = ProductUnitOption(
            unitName = unit.ifBlank { "pcs" },
            conversionFactor = 1,
            sellPrice = sellPrice,
            barcode = sku
        )
        val extra = additionalUnits
            .filter { it.unitName.isNotBlank() && it.conversionFactor >= 2 }
            .distinctBy { it.unitName.trim().lowercase() }
        return listOf(base) + extra
    }
}

data class StockLog(
    val id: String = "",
    val branchId: String = "",
    val branchName: String = "",
    val businessDate: String = "",
    val productId: String = "",
    val productName: String = "",
    val sku: String = "",
    val type: String = "", // IN | OUT | OPNAME | SALE | VOID
    val qtyChange: Int = 0,
    val stockBefore: Int = 0,
    val stockAfter: Int = 0,
    val notes: String = "",
    val createdBy: String = "",
    val createdAt: String = ""
)

data class DailyStockMutationRow(
    val date: String,
    val productId: String,
    val productName: String,
    val sku: String = "",
    val openingStock: Int,
    val saleQty: Int,
    val inQty: Int,
    val matInQty: Int = 0,
    val outQty: Int,
    val matOutQty: Int = 0,
    val blInQty: Int = 0,
    val btaOutQty: Int = 0,
    val brpOutQty: Int = 0,
    val bkeOutQty: Int = 0,
    val inNote: String = "",
    val outReturnNote: String = "",
    val opnameQty: Int,
    val voidQty: Int = 0,
    val closingStock: Int
)

data class OpnameLossItem(
    val log: StockLog,
    val sku: String = "",
    val unit: String = "pcs",
    val unitCost: Double = 0.0,
    val unitSellPrice: Double = 0.0,
    val potentialLossCost: Double = 0.0,
    val potentialLossRevenue: Double = 0.0,
    val surplusCostValue: Double = 0.0
)

data class OpnameLossSummary(
    val items: List<OpnameLossItem> = emptyList(),
    val totalRecords: Int = 0,
    val shortageRecords: Int = 0,
    val surplusRecords: Int = 0,
    val totalShortageUnits: Int = 0,
    val totalSurplusUnits: Int = 0,
    val totalPotentialLossCost: Double = 0.0,
    val totalPotentialLossRevenue: Double = 0.0,
    val totalSurplusCost: Double = 0.0,
    val netCostImpact: Double = 0.0
)

data class Customer(
    val id: String = "",
    val clientId: String? = null,
    val name: String = "",
    val phone: String = "",
    val notes: String = "",
    val totalSpent: Double = 0.0,
    val loyaltyPoints: Int = 0,
    val transactionCount: Int = 0,
    val registeredBranchId: String = "",
    val registeredBranchName: String = ""
)

data class Shift(
    val id: String = "",
    val clientId: String? = null,
    val branchId: String = "",
    val branchName: String = "",
    val businessDate: String = "",
    val userId: String = "",
    val cashierName: String = "",
    val status: String = "OPEN", // OPEN | CLOSED
    val openingCash: Double = 0.0,
    val expectedCash: Double = 0.0,
    val actualCash: Double = 0.0,
    val cashDifference: Double = 0.0,
    val totalSales: Double = 0.0,
    val cashSales: Double = 0.0,
    val nonCashSales: Double = 0.0,
    val transactionCount: Int = 0,
    val openedAt: String = "",
    val closedAt: String = "",
    val notes: String = ""
)

data class TransactionItem(
    val productId: String = "",
    val sku: String = "",
    val productName: String = "",
    val unit: String = "pcs",
    val qty: Int = 1,
    val price: Double = 0.0,
    val costPrice: Double = 0.0,
    val subtotal: Double = 0.0,
    val conversionFactor: Int = 1,
    val baseQty: Int = 0
) {
    val resolvedConversionFactor: Int
        get() = conversionFactor.coerceAtLeast(1)

    val resolvedBaseQty: Int
        get() = if (baseQty > 0) baseQty else qty * resolvedConversionFactor
}

data class Transaction(
    val id: String = "",
    val clientId: String? = null,
    val branchId: String = "",
    val branchName: String = "",
    val businessDate: String = "",
    val invoiceNumber: String = "",
    val shiftId: String = "",
    val cashierId: String = "",
    val cashierName: String = "",
    val customerId: String = "",
    val customerName: String = "",
    val items: List<TransactionItem> = emptyList(),
    val subtotal: Double = 0.0,
    val discountAmount: Double = 0.0,
    val taxAmount: Double = 0.0,
    val grandTotal: Double = 0.0,
    val paymentMethod: String = "TUNAI", // TUNAI | QRIS | TRANSFER | DEBIT
    val amountPaid: Double = 0.0,
    val changeAmount: Double = 0.0,
    val status: String = "COMPLETED", // COMPLETED | VOID
    val voidReason: String = "",
    val notes: String = "",
    val createdAt: String = "",
    val isPendingSync: Boolean = false,
    val customerPointsBefore: Int? = null,
    val customerPointsRedeemed: Int? = null,
    val redeemDiscountAmount: Double = 0.0,
    val customerPointsEarned: Int? = null,
    val customerPointsAfter: Int? = null
) {
    fun hasCustomerPoints(): Boolean =
        (customerName.isNotBlank() || customerId.isNotBlank()) &&
            (customerPointsAfter != null ||
                customerPointsEarned != null ||
                customerPointsRedeemed != null ||
                customerPointsBefore != null)
}

data class Expense(
    val id: String = "",
    val clientId: String? = null,
    val branchId: String = "",
    val branchName: String = "",
    val businessDate: String = "",
    val expenseDate: String = "",
    val category: String = "",
    val description: String = "",
    val amount: Double = 0.0,
    val createdBy: String = "",
    val createdAt: String = "",
    val isPendingSync: Boolean = false
) {
    val isStockCapitalFlow: Boolean
        get() = isStockCapitalCategory(category)

    companion object {
        val STOCK_CAPITAL_CATEGORIES = setOf(
            "Pembelian Stok",
            "Pembayaran Hutang Supplier",
            "Retur Pembelian Stok"
        )

        fun isStockCapitalCategory(category: String): Boolean {
            return STOCK_CAPITAL_CATEGORIES.any { it.equals(category.trim(), ignoreCase = true) }
        }
    }
}

data class PaymentBreakdownItem(
    val method: String = "",
    val amount: Double = 0.0,
    val count: Int = 0
)

data class TopProductItem(
    val productId: String = "",
    val name: String = "",
    val qtySold: Int = 0,
    val revenue: Double = 0.0,
    val transactionCount: Int = 0
)

data class BranchPerformanceItem(
    val branchId: String = "",
    val branchCode: String = "",
    val branchName: String = "",
    val clusterName: String = "",
    val targetGrossMarginPercent: Double = 0.0,
    val transactionCount: Int = 0,
    val totalRevenue: Double = 0.0,
    val totalCost: Double = 0.0,
    val grossProfit: Double = 0.0,
    val totalExpenses: Double = 0.0,
    val netProfit: Double = 0.0,
    val lowStockCount: Int = 0,
    val stockAssetValue: Double = 0.0,
    val sodEodStatus: String = ""
)

data class DashboardSummary(
    val totalRevenue: Double = 0.0,
    val totalCost: Double = 0.0,
    val grossProfit: Double = 0.0,
    val totalExpenses: Double = 0.0,
    val totalStockSpend: Double = 0.0,
    val netProfit: Double = 0.0,
    val totalCollected: Double = 0.0,
    val totalDiscount: Double = 0.0,
    val totalTax: Double = 0.0,
    val transactionCount: Int = 0,
    val avgBasketSize: Double = 0.0,
    val paymentBreakdown: List<PaymentBreakdownItem> = emptyList(),
    val topProducts: List<TopProductItem> = emptyList(),
    val lowStockProducts: List<Product> = emptyList(),
    val branchBreakdown: List<BranchPerformanceItem> = emptyList()
) {
    val grossMarginPercent: Double
        get() = if (totalRevenue > 0.0) (grossProfit / totalRevenue) * 100.0 else 0.0
}

data class CartItem(
    val product: Product,
    val qty: Int,
    val selectedUnit: String = "",
    val conversionFactor: Int = 1,
    val customUnitSellPrice: Double? = null
) {
    val resolvedUnitName: String
        get() = selectedUnit.ifBlank { product.unit.ifBlank { "pcs" } }

    val resolvedConversionFactor: Int
        get() = conversionFactor.coerceAtLeast(1)

    val baseQty: Int
        get() = qty * resolvedConversionFactor

    val isWholesaleApplied: Boolean
        get() = resolvedConversionFactor == 1 &&
            customUnitSellPrice == null &&
            product.hasWholesaleApplied(qty)

    val effectiveUnitPrice: Double
        get() = when {
            resolvedConversionFactor == 1 && customUnitSellPrice == null ->
                product.effectiveBaseUnitPrice(qty)
            customUnitSellPrice != null && customUnitSellPrice > 0.0 ->
                customUnitSellPrice
            else -> product.sellPrice * resolvedConversionFactor
        }

    val lineSubtotal: Double
        get() = effectiveUnitPrice * qty
}

data class HoldBill(
    val id: String,
    val label: String,
    val customerId: String,
    val customerName: String,
    val discountAmount: Double,
    val notes: String,
    val items: List<CartItem>,
    val savedAt: Long,
    val branchId: String = ""
)

data class OfflineQueueItem(
    val id: String,
    val action: String,
    val payloadJson: String,
    val clientId: String,
    val label: String,
    val createdAt: Long
)

enum class MainTab(val title: String) {
    POS("Kasir"),
    TRANSACTIONS("Transaksi"),
    PRODUCTS("Produk"),
    REPORTS("Laporan"),
    MORE("Lainnya")
}

enum class DateRangeFilter(val label: String) {
    TODAY("Hari Ini"),
    LAST_7_DAYS("7 Hari Terakhir"),
    THIS_MONTH("Bulan Ini"),
    CUSTOM("Custom")
}

enum class StockDateFilter(val label: String) {
    ALL("Semua Tanggal"),
    TODAY("Hari Ini"),
    LAST_7_DAYS("7 Hari Terakhir"),
    THIS_MONTH("Bulan Ini"),
    CUSTOM("Pilih Tanggal")
}

enum class ShiftDateFilter(val label: String) {
    ALL("Semua"),
    TODAY("Hari Ini"),
    LAST_7_DAYS("7 Hari"),
    THIS_MONTH("Bulan Ini"),
    CUSTOM("Pilih Tanggal")
}

enum class ToastType {
    INFO, SUCCESS, WARNING, ERROR
}

data class ToastMessage(
    val id: String,
    val message: String,
    val type: ToastType = ToastType.INFO
)

enum class PaymentMethod(val code: String, val label: String) {
    TUNAI("TUNAI", "Tunai"),
    QRIS("QRIS", "QRIS"),
    TRANSFER("TRANSFER", "Transfer"),
    DEBIT("DEBIT", "Debit")
}

data class BluetoothPrinterDevice(
    val name: String,
    val address: String
)

data class BluetoothPrinterConfig(
    val deviceName: String = "",
    val deviceAddress: String = "",
    val paperWidthMm: Int = 58,
    val autoPrintOnPayment: Boolean = true
) {
    val isConnected: Boolean
        get() = deviceAddress.isNotBlank()
}

enum class ExportReportType(
    val title: String,
    val subtitle: String,
    val usesDateRange: Boolean = true,
    val excelOnly: Boolean = false
) {
    SALES_DETAIL(
        title = "Laporan Detail Penjualan",
        subtitle = "Rincian item produk terjual, qty, HPP & laba per nota",
        usesDateRange = true
    ),
    FINANCIAL(
        title = "Laporan Keuangan",
        subtitle = "Omzet, HPP, laba kotor/bersih, metode bayar & pengeluaran",
        usesDateRange = true
    ),
    GROSS_MARGIN(
        title = "Laporan Gross Margin",
        subtitle = "Omzet, HPP, laba kotor (Rp) & margin (%) per produk & kategori",
        usesDateRange = true
    ),
    DAILY_PERFORMANCE(
        title = "Laporan Daily Performance",
        subtitle = "Sales harian (Qty x Jual), jml struk, rata-rata belanja, HPP & margin",
        usesDateRange = true
    ),
    TAX_DISCOUNT_EROSION(
        title = "Laporan Pajak, Diskon & Erosi Margin",
        subtitle = "Rekap PPN, diskon struk, potongan poin & persentase margin tergerus",
        usesDateRange = true
    ),
    TRANSACTIONS(
        title = "Laporan Transaksi",
        subtitle = "Daftar nota transaksi, diskon, pajak, metode bayar & status",
        usesDateRange = true
    ),
    CASHIER_SALES(
        title = "Laporan Penjualan Kasir",
        subtitle = "Rekap omzet per kasir dan rincian shift kasir",
        usesDateRange = true
    ),
    STOCK_MUTATION(
        title = "Laporan Mutasi Stok Harian",
        subtitle = "Saldo awal, penjualan, masuk, keluar, opname & saldo akhir",
        usesDateRange = true
    ),
    OPNAME_LOSS(
        title = "Laporan Opname & Potensi Kerugian",
        subtitle = "Riwayat stok opname, selisih unit & potensi kerugian HPP/omzet",
        usesDateRange = true
    ),
    PRODUCT_STOCK(
        title = "Laporan Stok & Aset Produk",
        subtitle = "Daftar produk, harga modal/jual, stok & nilai aset",
        usesDateRange = false
    ),
    EXPENSES(
        title = "Laporan Pengeluaran",
        subtitle = "Daftar biaya operasional dan total pengeluaran",
        usesDateRange = true
    ),
    SUPPLIER_PURCHASES(
        title = "Laporan Pembelian Supplier",
        subtitle = "Riwayat faktur masuk, status lunas/tempo, HPP beli & rekap supplier",
        usesDateRange = true
    ),
    SUPPLIER_DEBTS(
        title = "Laporan Hutang Tempo Supplier",
        subtitle = "Daftar faktur tempo, jatuh tempo, sisa hutang & riwayat cicilan",
        usesDateRange = true
    ),
    SUPPLIER_RETURNS(
        title = "Laporan Retur Supplier",
        subtitle = "Riwayat retur barang ke supplier, nilai refund & rekap per supplier",
        usesDateRange = true
    ),
    BRANCH_CONSOLIDATED(
        title = "Laporan Konsolidasi Cabang",
        subtitle = "Perbandingan omzet, HPP, margin, OPEX, laba bersih, aset stok & status SOD/EOD antar cabang",
        usesDateRange = true
    ),
    LOGISTICS_PO_TRANSFER(
        title = "Laporan Transfer Stok & PO (PKM)",
        subtitle = "Rekap & rincian transfer stok antar cabang dan Purchase Order (termasuk Auto-PO EOD)",
        usesDateRange = true
    ),
    DATABASE_TABLES(
        title = "Tarik Data Database (Excel Multi-Sheet)",
        subtitle = "Tarik seluruh data database Firestore, dipisah per sheet sesuai nama tabel untuk analisa Microsoft Excel",
        usesDateRange = false,
        excelOnly = true
    )
}

enum class ExportFileFormat(
    val label: String,
    val extension: String,
    val mimeType: String
) {
    EXCEL(
        label = "Excel (.xlsx)",
        extension = "xlsx",
        mimeType = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
    ),
    PDF(
        label = "PDF (.pdf)",
        extension = "pdf",
        mimeType = "application/pdf"
    ),
    CSV(
        label = "CSV (.csv)",
        extension = "csv",
        mimeType = "text/csv"
    ),
    IMAGE(
        label = "Gambar (.png)",
        extension = "png",
        mimeType = "image/png"
    )
}

data class Supplier(
    val id: String = "",
    val clientId: String? = null,
    val name: String = "",
    val phone: String = "",
    val address: String = "",
    val notes: String = "",
    val productIds: List<String> = emptyList(),
    val minOrderAmount: Double = 0.0,
    val minOrderQty: Int = 0,
    val leadTimeDays: Int = 2,
    val isActive: Boolean = true,
    val createdAt: String = "",
    val updatedAt: String = ""
)

data class SupplierInvoiceItem(
    val productId: String = "",
    val sku: String = "",
    val productName: String = "",
    val unit: String = "pcs",
    val qty: Int = 0,
    val costPrice: Double = 0.0,
    val previousCostPrice: Double = 0.0,
    val subtotal: Double = 0.0,
    val conversionFactor: Int = 1,
    val baseQty: Int = 0
) {
    val resolvedConversionFactor: Int
        get() = conversionFactor.coerceAtLeast(1)

    val resolvedBaseQty: Int
        get() = if (baseQty > 0) baseQty else qty * resolvedConversionFactor
}

data class SupplierInvoice(
    val id: String = "",
    val clientId: String? = null,
    val invoiceNumber: String = "",
    val invoiceDate: String = "",
    val supplierId: String = "",
    val supplierName: String = "",
    val items: List<SupplierInvoiceItem> = emptyList(),
    val totalAmount: Double = 0.0,
    val totalQty: Int = 0,
    val recordAsExpense: Boolean = false,
    val expenseId: String = "",
    val paymentStatus: String = "PAID", // PAID | PARTIAL | UNPAID
    val paidAmount: Double = 0.0,
    val remainingDebt: Double = 0.0,
    val dueDate: String = "",
    val notes: String = "",
    val branchId: String = "",
    val branchName: String = "",
    val isBklInvoice: Boolean = false,
    val createdBy: String = "",
    val createdAt: String = ""
) {
    val isPaid: Boolean
        get() = paymentStatus.equals("PAID", ignoreCase = true) || remainingDebt <= 0.01

    fun isOverdue(todayApiDate: String): Boolean {
        if (isPaid || dueDate.isBlank()) return false
        val dueKey = com.example.util.FormatUtils.toComparableDateKey(dueDate)
        val todayKey = com.example.util.FormatUtils.toComparableDateKey(todayApiDate)
        return dueKey.isNotEmpty() && todayKey.isNotEmpty() && dueKey < todayKey
    }
}

data class SupplierInvoiceItemInput(
    val productId: String,
    val qty: Int,
    val unitCostPrice: Double,
    val unitName: String = "",
    val conversionFactor: Int = 1
)

data class SupplierDebtPayment(
    val id: String = "",
    val clientId: String? = null,
    val paymentNumber: String = "",
    val paymentDate: String = "",
    val supplierId: String = "",
    val supplierName: String = "",
    val invoiceId: String = "",
    val invoiceNumber: String = "",
    val amount: Double = 0.0,
    val paymentMethod: String = "TUNAI",
    val recordAsExpense: Boolean = true,
    val expenseId: String = "",
    val notes: String = "",
    val createdBy: String = "",
    val createdAt: String = ""
)

data class SupplierReturnItem(
    val productId: String = "",
    val sku: String = "",
    val productName: String = "",
    val unit: String = "pcs",
    val qty: Int = 0,
    val costPrice: Double = 0.0,
    val subtotal: Double = 0.0,
    val conversionFactor: Int = 1,
    val baseQty: Int = 0
) {
    val resolvedConversionFactor: Int
        get() = conversionFactor.coerceAtLeast(1)

    val resolvedBaseQty: Int
        get() = if (baseQty > 0) baseQty else qty * resolvedConversionFactor
}

data class SupplierReturn(
    val id: String = "",
    val clientId: String? = null,
    val returnNumber: String = "",
    val returnDate: String = "",
    val supplierId: String = "",
    val supplierName: String = "",
    val invoiceId: String = "",
    val invoiceNumber: String = "",
    val items: List<SupplierReturnItem> = emptyList(),
    val totalAmount: Double = 0.0,
    val totalQty: Int = 0,
    val reason: String = "",
    val notes: String = "",
    val recordAsExpenseRefund: Boolean = false,
    val settlementType: String = "CASH_REFUND", // CASH_REFUND | DEBT_DEDUCTION | STOCK_ONLY
    val debtDeductionAmount: Double = 0.0,
    val expenseId: String = "",
    val createdBy: String = "",
    val createdAt: String = ""
)

data class SupplierReturnItemInput(
    val productId: String,
    val qty: Int,
    val unitCostPrice: Double,
    val unitName: String = "",
    val conversionFactor: Int = 1
)

data class StoreDayAuditEntry(
    val timestamp: String = "",
    val actor: String = "",
    val action: String = "",
    val notes: String = ""
)

data class StoreDay(
    val id: String = "",
    val branchId: String = "",
    val branchName: String = "",
    val businessDate: String = "",
    val sodStatus: String = "OPEN", // OPEN | CLOSED
    val eodStatus: String = "NOT_STARTED", // NOT_STARTED | PENDING_SYNC | SENT_TO_HO | REOPENED
    val openedBy: String = "",
    val openedAt: String = "",
    val openingSafeCash: Double = 0.0,
    val deviceChecked: Boolean = false,
    val stockValidated: Boolean = false,
    val syncMode: String = "ONLINE", // ONLINE | OFFLINE_CACHE
    val overrideReason: String = "",
    val briefingNotes: String = "",
    val activeSkuCount: Int = 0,
    val lowStockSkuCount: Int = 0,
    val inTransitSkuCount: Int = 0,
    val closedBy: String = "",
    val closedAt: String = "",
    val totalTxCount: Int = 0,
    val voidTxCount: Int = 0,
    val voidTxAmount: Double = 0.0,
    val grossSales: Double = 0.0,
    val totalDiscount: Double = 0.0,
    val totalRedeemDiscount: Double = 0.0,
    val totalTax: Double = 0.0,
    val netSales: Double = 0.0,
    val totalCost: Double = 0.0,
    val grossProfit: Double = 0.0,
    val cashSales: Double = 0.0,
    val qrisSales: Double = 0.0,
    val transferSales: Double = 0.0,
    val debitSales: Double = 0.0,
    val nonCashSales: Double = 0.0,
    val totalShiftOpeningCash: Double = 0.0,
    val safeDropsTotal: Double = 0.0,
    val cashExpensesTotal: Double = 0.0,
    val stockMutationCount: Int = 0,
    val expectedCash: Double = 0.0,
    val actualCash: Double = 0.0,
    val cashVariance: Double = 0.0,
    val cashToleranceAmount: Double = 0.0,
    val varianceReason: String = "",
    val varianceApproved: Boolean = false,
    val varianceApprovedBy: String = "",
    val actualQrisSettlement: Double = 0.0,
    val actualTransferSettlement: Double = 0.0,
    val actualDebitSettlement: Double = 0.0,
    val nonCashVariance: Double = 0.0,
    val isLocked: Boolean = false,
    val unlockedBy: String = "",
    val unlockedAt: String = "",
    val unlockReason: String = "",
    val notes: String = "",
    val autoPoId: String = "",
    val autoPoNumber: String = "",
    val autoPoItemCount: Int = 0,
    val auditTrail: List<StoreDayAuditEntry> = emptyList(),
    val isPendingSync: Boolean = false,
    val updatedAt: String = ""
) {
    val isWithinTolerance: Boolean
        get() = kotlin.math.abs(cashVariance) <= cashToleranceAmount

    val isOpenForBusiness: Boolean
        get() = sodStatus.equals("OPEN", ignoreCase = true) && !isLocked
}

data class SafeDrop(
    val id: String = "",
    val clientId: String? = null,
    val branchId: String = "",
    val branchName: String = "",
    val businessDate: String = "",
    val storeDayId: String = "",
    val type: String = "SAFE_DROP", // SAFE_DROP | BANK_DEPOSIT
    val amount: Double = 0.0,
    val referenceNo: String = "",
    val notes: String = "",
    val createdBy: String = "",
    val createdAt: String = "",
    val isPendingSync: Boolean = false
)

data class SodPrecheckSummary(
    val targetBusinessDate: String = "",
    val hasUnclosedPreviousDay: Boolean = false,
    val previousOpenStoreDay: StoreDay? = null,
    val alreadyOpenedToday: StoreDay? = null,
    val activeSkuCount: Int = 0,
    val lowStockSkuCount: Int = 0,
    val inTransitSkuCount: Int = 0,
    val suggestedOpeningSafeCash: Double = 0.0
)

data class EodPreviewSummary(
    val storeDay: StoreDay,
    val openShiftCount: Int = 0,
    val openShiftCashiers: List<String> = emptyList(),
    val totalShiftCount: Int = 0,
    val holdBillCount: Int = 0,
    val totalTxCount: Int = 0,
    val voidTxCount: Int = 0,
    val voidTxAmount: Double = 0.0,
    val grossSales: Double = 0.0,
    val totalDiscount: Double = 0.0,
    val totalRedeemDiscount: Double = 0.0,
    val totalTax: Double = 0.0,
    val netSales: Double = 0.0,
    val totalCost: Double = 0.0,
    val grossProfit: Double = 0.0,
    val cashSales: Double = 0.0,
    val qrisSales: Double = 0.0,
    val transferSales: Double = 0.0,
    val debitSales: Double = 0.0,
    val nonCashSales: Double = 0.0,
    val totalShiftOpeningCash: Double = 0.0,
    val safeDropsTotal: Double = 0.0,
    val safeDropsCount: Int = 0,
    val cashExpensesTotal: Double = 0.0,
    val stockMutationCount: Int = 0,
    val expectedCash: Double = 0.0,
    val cashToleranceAmount: Double = 0.0,
    val safeDrops: List<SafeDrop> = emptyList(),
    val autoPoPreview: AutoPoPreviewSummary? = null
) {
    val canCloseEod: Boolean
        get() = openShiftCount == 0 && holdBillCount == 0
}

data class BranchDayMonitorItem(
    val branch: Branch,
    val targetDate: String,
    val latestStoreDay: StoreDay? = null,
    val todayStoreDay: StoreDay? = null,
    val unclosedPreviousDay: StoreDay? = null,
    val openShiftCount: Int = 0,
    val statusLabel: String = "",
    val alerts: List<String> = emptyList(),
    val hasAlert: Boolean = false
)

data class StockTransferItem(
    val productId: String = "",
    val sku: String = "",
    val productName: String = "",
    val unit: String = "pcs",
    val qty: Int = 0,
    val costPrice: Double = 0.0,
    val subtotal: Double = 0.0
)

data class StockTransferItemInput(
    val productId: String,
    val qty: Int
)

data class StockTransfer(
    val id: String = "",
    val transferNumber: String = "",
    val transferDate: String = "",
    val sourceBranchId: String = "",
    val sourceBranchName: String = "",
    val targetBranchId: String = "",
    val targetBranchName: String = "",
    val status: String = "IN_TRANSIT", // IN_TRANSIT | RECEIVED | CANCELLED
    val items: List<StockTransferItem> = emptyList(),
    val totalQty: Int = 0,
    val totalValue: Double = 0.0,
    val notes: String = "",
    val dispatchedBy: String = "",
    val dispatchedAt: String = "",
    val receivedBy: String = "",
    val receivedAt: String = "",
    val cancelledBy: String = "",
    val cancelledAt: String = "",
    val cancelReason: String = "",
    val transferMode: String = "DRAFT_RESERVE", // LEGACY | DRAFT_RESERVE
    val transferType: String = "STANDARD", // STANDARD | BRANCH_INIT | PO_FULFILLMENT
    val sourcePoId: String = "",
    val sourcePoNumber: String = "",
    val receiptTimestampMillis: Long = 0L,
    val updatedAt: String = "",
    val isPendingSync: Boolean = false
)

data class PurchaseOrderItem(
    val productId: String = "",
    val sku: String = "",
    val productName: String = "",
    val unit: String = "pcs",
    val supplierId: String = "",
    val supplierName: String = "",
    val pkmQty: Int = 0,
    val currentStock: Int = 0,
    val inTransitQty: Int = 0,
    val needQty: Int = 0,
    val minorQty: Int = 1,
    val minItemOrderQty: Int = 1,
    val suggestedQty: Int = 0,
    val orderedQty: Int = 0,
    val receivedQty: Int = 0,
    val unitCostPrice: Double = 0.0,
    val estimatedSubtotal: Double = 0.0,
    val isBkl: Boolean = false,
    val isSkippedBelowMinor: Boolean = false,
    val skipReason: String = ""
) {
    val remainingToReceiveQty: Int
        get() = (orderedQty - receivedQty).coerceAtLeast(0)
}

data class PurchaseOrderItemInput(
    val productId: String,
    val orderedQty: Int,
    val unitCostPrice: Double = 0.0
)

data class PurchaseOrder(
    val id: String = "",
    val poNumber: String = "",
    val poDate: String = "",
    val businessDate: String = "",
    val storeDayId: String = "",
    val branchId: String = "",
    val branchName: String = "",
    val supplierId: String = "",
    val supplierName: String = "",
    val poType: String = "AUTO_EOD", // AUTO_EOD | AUTO_EOD_BKL | MANUAL | MANUAL_BKL
    val status: String = "SUBMITTED", // SUBMITTED | BKL_DRAFT_SUPPLIER | CONSOLIDATED_TO_DC | READY_TO_DISPATCH | APPROVED_IN_TRANSIT | RECEIVED | REJECTED
    val isBklPo: Boolean = false,
    val items: List<PurchaseOrderItem> = emptyList(),
    val skippedItems: List<PurchaseOrderItem> = emptyList(),
    val totalOrderedQty: Int = 0,
    val totalEstimatedAmount: Double = 0.0,
    val minOrderAmountRequired: Double = 0.0,
    val minOrderQtyRequired: Int = 0,
    val belowMinNoteWarning: String = "",
    val notes: String = "",
    val createdBy: String = "",
    val createdAt: String = "",
    val approvedBy: String = "",
    val approvedAt: String = "",
    val receivedBy: String = "",
    val receivedAt: String = "",
    val rejectedBy: String = "",
    val rejectedAt: String = "",
    val rejectReason: String = "",
    val masterPoId: String = "",
    val masterPoNumber: String = "",
    val transferId: String = "",
    val transferNumber: String = "",
    val updatedAt: String = "",
    val isPendingSync: Boolean = false
)

data class PkmCalculationItem(
    val productId: String = "",
    val sku: String = "",
    val productName: String = "",
    val unit: String = "pcs",
    val currentStock: Int = 0,
    val inTransitQty: Int = 0,
    val minorQty: Int = 1,
    val leadTimeDays: Int = 2,
    val safetyStockDays: Int = 1,
    val displayMinCapacity: Int = 0,
    val maxStockCapacity: Int = 0,
    val shelfLifeDays: Int = 0,
    val windowDays: Int = 28,
    val activeSalesDays: Int = 0,
    val excludedSpikeDays: Int = 0,
    val avgDailySales: Double = 0.0,
    val safetyStockQty: Int = 0,
    val rawPkmQty: Int = 0,
    val previousPkmQty: Int = 0,
    val recommendedPkmQty: Int = 0,
    val minItemOrderQty: Int = 1,
    val skipBelowMinor: Boolean = false,
    val needQty: Int = 0,
    val suggestedOrderQty: Int = 0,
    val isSkippedBelowMinor: Boolean = false,
    val skipReason: String = ""
)

data class AutoPoPreviewSummary(
    val branchId: String = "",
    val branchName: String = "",
    val eligibleItems: List<PurchaseOrderItem> = emptyList(),
    val skippedItems: List<PurchaseOrderItem> = emptyList(),
    val totalOrderQty: Int = 0,
    val totalEstimatedAmount: Double = 0.0,
    val supplierMinNoteWarnings: List<String> = emptyList()
) {
    val dcItemCount: Int
        get() = eligibleItems.count { !it.isBkl }
    val bklItemCount: Int
        get() = eligibleItems.count { it.isBkl }
}

data class DcMasterPoItem(
    val productId: String = "",
    val sku: String = "",
    val productName: String = "",
    val unit: String = "pcs",
    val requestedQty: Int = 0,
    val receivedQty: Int = 0,
    val unitCostPrice: Double = 0.0,
    val subtotal: Double = 0.0,
    val isAddedOnReceipt: Boolean = false,
    val notes: String = ""
)

data class DcReceiptItemInput(
    val productId: String,
    val receivedQty: Int,
    val unitCostPrice: Double,
    val notes: String = ""
)

data class DcMasterPo(
    val id: String = "",
    val masterPoNumber: String = "",
    val poDate: String = "",
    val dcBranchId: String = "",
    val dcBranchName: String = "",
    val supplierId: String = "",
    val supplierName: String = "",
    val poType: String = "CONSOLIDATED", // CONSOLIDATED | BUFFER
    val status: String = "DRAFT", // DRAFT | SENT_TO_SUPPLIER | RECEIVED | CANCELLED
    val linkedBranchPoIds: List<String> = emptyList(),
    val linkedBranchPoNumbers: List<String> = emptyList(),
    val items: List<DcMasterPoItem> = emptyList(),
    val totalRequestedQty: Int = 0,
    val totalReceivedQty: Int = 0,
    val totalAmount: Double = 0.0,
    val supplierInvoiceId: String = "",
    val supplierInvoiceNumber: String = "",
    val notes: String = "",
    val createdBy: String = "",
    val createdAt: String = "",
    val sentAt: String = "",
    val receivedBy: String = "",
    val receivedAt: String = "",
    val updatedAt: String = "",
    val isPendingSync: Boolean = false
)

data class BranchReturnItem(
    val productId: String = "",
    val sku: String = "",
    val productName: String = "",
    val unit: String = "pcs",
    val qty: Int = 0,
    val unitCostPrice: Double = 0.0,
    val subtotal: Double = 0.0,
    val reason: String = ""
)

data class BranchReturnInputItem(
    val productId: String,
    val qty: Int,
    val unitCostPrice: Double = 0.0,
    val reason: String = ""
)

data class BranchReturn(
    val id: String = "",
    val returnNumber: String = "",
    val returnDate: String = "",
    val branchId: String = "",
    val branchName: String = "",
    val dcBranchId: String = "",
    val dcBranchName: String = "",
    val returnCode: String = "BTA", // BTA | BRP | BL | BKE
    val blCondition: String = "", // "" | SAVE_AT_BRANCH | RETURN_TO_DC
    val refTransferId: String = "",
    val refTransferNumber: String = "",
    val refReceiptTimestampMillis: Long = 0L,
    val isOver24h: Boolean = false,
    val status: String = "DRAFT_AT_DC",
    val items: List<BranchReturnItem> = emptyList(),
    val totalQty: Int = 0,
    val totalCostValue: Double = 0.0,
    val notes: String = "",
    val btaAuthorizedBy: String = "",
    val btaAuthorizedAt: String = "",
    val dcDecisionBy: String = "",
    val dcDecisionAt: String = "",
    val dcRejectReason: String = "",
    val storeDisputeReason: String = "",
    val storeAcceptedAt: String = "",
    val ownerResolvedBy: String = "",
    val ownerResolvedAt: String = "",
    val ownerResolveNote: String = "",
    val createdBy: String = "",
    val createdAt: String = "",
    val updatedAt: String = "",
    val isPendingSync: Boolean = false
)

data class DcBadStockEntry(
    val id: String = "",
    val dcBranchId: String = "",
    val sourceBranchId: String = "",
    val sourceBranchName: String = "",
    val sourceReturnId: String = "",
    val sourceReturnNumber: String = "",
    val returnCode: String = "BRP", // BRP | BKE
    val refTransferNumber: String = "",
    val productId: String = "",
    val sku: String = "",
    val productName: String = "",
    val unit: String = "pcs",
    val qty: Int = 0,
    val unitCostPrice: Double = 0.0,
    val totalLossCost: Double = 0.0,
    val reason: String = "",
    val status: String = "ACTIVE", // ACTIVE | WRITTEN_OFF | CLAIMED_SUPPLIER
    val dispositionNotes: String = "",
    val createdBy: String = "",
    val createdAt: String = "",
    val resolvedBy: String = "",
    val resolvedAt: String = ""
)

data class DcBadStockLog(
    val id: String = "",
    val dcBranchId: String = "",
    val businessDate: String = "",
    val badStockId: String = "",
    val sourceBranchId: String = "",
    val sourceBranchName: String = "",
    val sourceReturnNumber: String = "",
    val returnCode: String = "",
    val productId: String = "",
    val sku: String = "",
    val productName: String = "",
    val unit: String = "pcs",
    val type: String = "BAD_IN", // BAD_IN | BAD_WRITE_OFF | BAD_CLAIM_SUPPLIER
    val qtyChange: Int = 0,
    val badStockBefore: Int = 0,
    val badStockAfter: Int = 0,
    val unitCostPrice: Double = 0.0,
    val totalLossCost: Double = 0.0,
    val notes: String = "",
    val createdBy: String = "",
    val createdAt: String = ""
)

data class BranchSkuActivationItem(
    val product: Product,
    val isActiveAtBranch: Boolean = false,
    val branchStock: Int = 0,
    val pkmQty: Int = 0
)

