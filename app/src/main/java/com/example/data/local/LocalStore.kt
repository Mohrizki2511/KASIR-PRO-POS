package com.example.data.local

import android.content.Context
import android.content.SharedPreferences
import com.example.config.FirebaseProjectConfig
import com.example.data.model.BluetoothPrinterConfig
import com.example.data.model.Branch
import com.example.data.model.BranchReturn
import com.example.data.model.Customer
import com.example.data.model.DcBadStockEntry
import com.example.data.model.DcMasterPo
import com.example.data.model.Expense
import com.example.data.model.HoldBill
import com.example.data.model.PriceCluster
import com.example.data.model.Product
import com.example.data.model.PurchaseOrder
import com.example.data.model.SafeDrop
import com.example.data.model.Shift
import com.example.data.model.StockTransfer
import com.example.data.model.StoreDay
import com.example.data.model.StoreSettings
import com.example.data.model.Transaction
import com.example.data.model.User
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory

class LocalStore(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("kasirpro_pos_store", Context.MODE_PRIVATE)

    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val userAdapter = moshi.adapter(User::class.java)
    private val settingsAdapter = moshi.adapter(StoreSettings::class.java)
    private val shiftAdapter = moshi.adapter(Shift::class.java)
    private val storeDayAdapter = moshi.adapter(StoreDay::class.java)
    private val btPrinterAdapter = moshi.adapter(BluetoothPrinterConfig::class.java)
    private val firebaseConfigAdapter = moshi.adapter(FirebaseProjectConfig::class.java)

    private val branchListAdapter = moshi.adapter<List<Branch>>(
        Types.newParameterizedType(List::class.java, Branch::class.java)
    )
    private val priceClusterListAdapter = moshi.adapter<List<PriceCluster>>(
        Types.newParameterizedType(List::class.java, PriceCluster::class.java)
    )
    private val productListAdapter = moshi.adapter<List<Product>>(
        Types.newParameterizedType(List::class.java, Product::class.java)
    )
    private val stringListAdapter = moshi.adapter<List<String>>(
        Types.newParameterizedType(List::class.java, String::class.java)
    )
    private val customerListAdapter = moshi.adapter<List<Customer>>(
        Types.newParameterizedType(List::class.java, Customer::class.java)
    )
    private val txListAdapter = moshi.adapter<List<Transaction>>(
        Types.newParameterizedType(List::class.java, Transaction::class.java)
    )
    private val shiftListAdapter = moshi.adapter<List<Shift>>(
        Types.newParameterizedType(List::class.java, Shift::class.java)
    )
    private val expenseListAdapter = moshi.adapter<List<Expense>>(
        Types.newParameterizedType(List::class.java, Expense::class.java)
    )
    private val holdBillListAdapter = moshi.adapter<List<HoldBill>>(
        Types.newParameterizedType(List::class.java, HoldBill::class.java)
    )
    private val storeDayListAdapter = moshi.adapter<List<StoreDay>>(
        Types.newParameterizedType(List::class.java, StoreDay::class.java)
    )
    private val safeDropListAdapter = moshi.adapter<List<SafeDrop>>(
        Types.newParameterizedType(List::class.java, SafeDrop::class.java)
    )
    private val stockTransferListAdapter = moshi.adapter<List<StockTransfer>>(
        Types.newParameterizedType(List::class.java, StockTransfer::class.java)
    )
    private val purchaseOrderListAdapter = moshi.adapter<List<PurchaseOrder>>(
        Types.newParameterizedType(List::class.java, PurchaseOrder::class.java)
    )
    private val dcMasterPoListAdapter = moshi.adapter<List<DcMasterPo>>(
        Types.newParameterizedType(List::class.java, DcMasterPo::class.java)
    )
    private val branchReturnListAdapter = moshi.adapter<List<BranchReturn>>(
        Types.newParameterizedType(List::class.java, BranchReturn::class.java)
    )
    private val dcBadStockListAdapter = moshi.adapter<List<DcBadStockEntry>>(
        Types.newParameterizedType(List::class.java, DcBadStockEntry::class.java)
    )

    private fun scopedKey(base: String, branchId: String = getActiveBranchId()): String {
        val clean = branchId.trim()
        return if (clean.isBlank() || clean.equals("ALL", ignoreCase = true)) {
            base
        } else {
            "${base}_$clean"
        }
    }

    fun getActiveBranchId(): String = try {
        prefs.getString(KEY_ACTIVE_BRANCH_ID, "").orEmpty().trim()
    } catch (_: Throwable) {
        ""
    }

    fun saveActiveBranchId(branchId: String) {
        try {
            prefs.edit().apply {
                val clean = branchId.trim()
                if (clean.isBlank()) remove(KEY_ACTIVE_BRANCH_ID)
                else putString(KEY_ACTIVE_BRANCH_ID, clean)
            }.apply()
        } catch (_: Throwable) {
        }
    }

    fun getCachedBranches(): List<Branch> = try {
        prefs.getString(KEY_BRANCHES, null)?.let { branchListAdapter.fromJson(it) } ?: emptyList()
    } catch (_: Throwable) {
        emptyList()
    }

    fun saveCachedBranches(items: List<Branch>) {
        try {
            prefs.edit().putString(KEY_BRANCHES, branchListAdapter.toJson(items)).apply()
        } catch (_: Throwable) {
        }
    }

    fun getCachedPriceClusters(): List<PriceCluster> = try {
        prefs.getString(KEY_PRICE_CLUSTERS, null)?.let { priceClusterListAdapter.fromJson(it) } ?: emptyList()
    } catch (_: Throwable) {
        emptyList()
    }

    fun saveCachedPriceClusters(items: List<PriceCluster>) {
        try {
            prefs.edit().putString(KEY_PRICE_CLUSTERS, priceClusterListAdapter.toJson(items)).apply()
        } catch (_: Throwable) {
        }
    }

    fun getUser(): User? = try {
        prefs.getString(KEY_USER, null)?.let { userAdapter.fromJson(it) }
    } catch (_: Throwable) {
        null
    }

    fun saveUser(user: User?) {
        try {
            prefs.edit().apply {
                if (user == null) remove(KEY_USER) else putString(KEY_USER, userAdapter.toJson(user))
            }.apply()
        } catch (_: Throwable) {
        }
    }

    fun getStoreSettings(branchId: String = getActiveBranchId()): StoreSettings = try {
        val key = scopedKey(KEY_SETTINGS, branchId)
        val raw = prefs.getString(key, null) ?: prefs.getString(KEY_SETTINGS, null)
        raw?.let { settingsAdapter.fromJson(it) } ?: StoreSettings()
    } catch (_: Throwable) {
        StoreSettings()
    }

    fun saveStoreSettings(settings: StoreSettings, branchId: String = getActiveBranchId()) {
        try {
            prefs.edit().putString(scopedKey(KEY_SETTINGS, branchId), settingsAdapter.toJson(settings)).apply()
        } catch (_: Throwable) {
        }
    }

    fun getCachedProducts(branchId: String = getActiveBranchId()): List<Product> = try {
        prefs.getString(scopedKey(KEY_PRODUCTS, branchId), null)?.let { productListAdapter.fromJson(it) }
            ?: emptyList()
    } catch (_: Throwable) {
        emptyList()
    }

    fun saveCachedProducts(items: List<Product>, branchId: String = getActiveBranchId()) {
        try {
            prefs.edit().putString(scopedKey(KEY_PRODUCTS, branchId), productListAdapter.toJson(items)).apply()
        } catch (_: Throwable) {
        }
    }

    fun getCachedCategories(branchId: String = getActiveBranchId()): List<String> = try {
        prefs.getString(scopedKey(KEY_CATEGORIES, branchId), null)?.let { stringListAdapter.fromJson(it) }
            ?: emptyList()
    } catch (_: Throwable) {
        emptyList()
    }

    fun saveCachedCategories(categories: List<String>, branchId: String = getActiveBranchId()) {
        try {
            prefs.edit().putString(scopedKey(KEY_CATEGORIES, branchId), stringListAdapter.toJson(categories)).apply()
        } catch (_: Throwable) {
        }
    }

    fun getCachedCustomers(): List<Customer> = try {
        prefs.getString(KEY_CUSTOMERS, null)?.let { customerListAdapter.fromJson(it) } ?: emptyList()
    } catch (_: Throwable) {
        emptyList()
    }

    fun saveCachedCustomers(items: List<Customer>) {
        try {
            prefs.edit().putString(KEY_CUSTOMERS, customerListAdapter.toJson(items)).apply()
        } catch (_: Throwable) {
        }
    }

    fun getCachedTransactions(branchId: String = getActiveBranchId()): List<Transaction> = try {
        prefs.getString(scopedKey(KEY_TRANSACTIONS, branchId), null)?.let { txListAdapter.fromJson(it) }
            ?: emptyList()
    } catch (_: Throwable) {
        emptyList()
    }

    fun saveCachedTransactions(items: List<Transaction>, branchId: String = getActiveBranchId()) {
        try {
            prefs.edit().putString(scopedKey(KEY_TRANSACTIONS, branchId), txListAdapter.toJson(items.take(100))).apply()
        } catch (_: Throwable) {
        }
    }

    fun getActiveShift(branchId: String = getActiveBranchId()): Shift? = try {
        prefs.getString(scopedKey(KEY_ACTIVE_SHIFT, branchId), null)?.let { shiftAdapter.fromJson(it) }
    } catch (_: Throwable) {
        null
    }

    fun saveActiveShift(shift: Shift?, branchId: String = getActiveBranchId()) {
        try {
            val key = scopedKey(KEY_ACTIVE_SHIFT, branchId)
            prefs.edit().apply {
                if (shift == null) remove(key)
                else putString(key, shiftAdapter.toJson(shift))
            }.apply()
        } catch (_: Throwable) {
        }
    }

    fun getCachedShifts(branchId: String = getActiveBranchId()): List<Shift> = try {
        prefs.getString(scopedKey(KEY_SHIFTS, branchId), null)?.let { shiftListAdapter.fromJson(it) }
            ?: emptyList()
    } catch (_: Throwable) {
        emptyList()
    }

    fun saveCachedShifts(items: List<Shift>, branchId: String = getActiveBranchId()) {
        try {
            prefs.edit().putString(scopedKey(KEY_SHIFTS, branchId), shiftListAdapter.toJson(items.take(50))).apply()
        } catch (_: Throwable) {
        }
    }

    fun getCachedExpenses(branchId: String = getActiveBranchId()): List<Expense> = try {
        prefs.getString(scopedKey(KEY_EXPENSES, branchId), null)?.let { expenseListAdapter.fromJson(it) }
            ?: emptyList()
    } catch (_: Throwable) {
        emptyList()
    }

    fun saveCachedExpenses(items: List<Expense>, branchId: String = getActiveBranchId()) {
        try {
            prefs.edit().putString(scopedKey(KEY_EXPENSES, branchId), expenseListAdapter.toJson(items.take(100))).apply()
        } catch (_: Throwable) {
        }
    }

    fun getHoldBills(branchId: String = getActiveBranchId()): List<HoldBill> = try {
        prefs.getString(scopedKey(KEY_HOLD_BILLS, branchId), null)?.let { holdBillListAdapter.fromJson(it) }
            ?: emptyList()
    } catch (_: Throwable) {
        emptyList()
    }

    fun saveHoldBills(items: List<HoldBill>, branchId: String = getActiveBranchId()) {
        try {
            prefs.edit().putString(scopedKey(KEY_HOLD_BILLS, branchId), holdBillListAdapter.toJson(items)).apply()
        } catch (_: Throwable) {
        }
    }

    fun getActiveStoreDay(branchId: String = getActiveBranchId()): StoreDay? = try {
        prefs.getString(scopedKey(KEY_ACTIVE_STORE_DAY, branchId), null)?.let { storeDayAdapter.fromJson(it) }
    } catch (_: Throwable) {
        null
    }

    fun saveActiveStoreDay(day: StoreDay?, branchId: String = getActiveBranchId()) {
        try {
            val key = scopedKey(KEY_ACTIVE_STORE_DAY, branchId)
            prefs.edit().apply {
                if (day == null) remove(key)
                else putString(key, storeDayAdapter.toJson(day))
            }.apply()
        } catch (_: Throwable) {
        }
    }

    fun getCachedStoreDays(branchId: String = getActiveBranchId()): List<StoreDay> = try {
        prefs.getString(scopedKey(KEY_STORE_DAYS, branchId), null)?.let { storeDayListAdapter.fromJson(it) }
            ?: emptyList()
    } catch (_: Throwable) {
        emptyList()
    }

    fun saveCachedStoreDays(items: List<StoreDay>, branchId: String = getActiveBranchId()) {
        try {
            prefs.edit().putString(scopedKey(KEY_STORE_DAYS, branchId), storeDayListAdapter.toJson(items.take(60))).apply()
        } catch (_: Throwable) {
        }
    }

    fun getCachedSafeDrops(branchId: String = getActiveBranchId()): List<SafeDrop> = try {
        prefs.getString(scopedKey(KEY_SAFE_DROPS, branchId), null)?.let { safeDropListAdapter.fromJson(it) }
            ?: emptyList()
    } catch (_: Throwable) {
        emptyList()
    }

    fun saveCachedSafeDrops(items: List<SafeDrop>, branchId: String = getActiveBranchId()) {
        try {
            prefs.edit().putString(scopedKey(KEY_SAFE_DROPS, branchId), safeDropListAdapter.toJson(items.take(100))).apply()
        } catch (_: Throwable) {
        }
    }

    fun getCachedStockTransfers(branchId: String = getActiveBranchId()): List<StockTransfer> = try {
        prefs.getString(scopedKey(KEY_STOCK_TRANSFERS, branchId), null)?.let { stockTransferListAdapter.fromJson(it) }
            ?: emptyList()
    } catch (_: Throwable) {
        emptyList()
    }

    fun saveCachedStockTransfers(items: List<StockTransfer>, branchId: String = getActiveBranchId()) {
        try {
            prefs.edit().putString(scopedKey(KEY_STOCK_TRANSFERS, branchId), stockTransferListAdapter.toJson(items.take(80))).apply()
        } catch (_: Throwable) {
        }
    }

    fun getCachedPurchaseOrders(branchId: String = getActiveBranchId()): List<PurchaseOrder> = try {
        prefs.getString(scopedKey(KEY_PURCHASE_ORDERS, branchId), null)?.let { purchaseOrderListAdapter.fromJson(it) }
            ?: emptyList()
    } catch (_: Throwable) {
        emptyList()
    }

    fun saveCachedPurchaseOrders(items: List<PurchaseOrder>, branchId: String = getActiveBranchId()) {
        try {
            prefs.edit().putString(scopedKey(KEY_PURCHASE_ORDERS, branchId), purchaseOrderListAdapter.toJson(items.take(80))).apply()
        } catch (_: Throwable) {
        }
    }

    fun getCachedDcMasterPos(branchId: String = getActiveBranchId()): List<DcMasterPo> = try {
        prefs.getString(scopedKey(KEY_DC_MASTER_POS, branchId), null)?.let { dcMasterPoListAdapter.fromJson(it) }
            ?: emptyList()
    } catch (_: Throwable) {
        emptyList()
    }

    fun saveCachedDcMasterPos(items: List<DcMasterPo>, branchId: String = getActiveBranchId()) {
        try {
            prefs.edit().putString(scopedKey(KEY_DC_MASTER_POS, branchId), dcMasterPoListAdapter.toJson(items.take(80))).apply()
        } catch (_: Throwable) {
        }
    }

    fun getCachedBranchReturns(branchId: String = getActiveBranchId()): List<BranchReturn> = try {
        prefs.getString(scopedKey(KEY_BRANCH_RETURNS, branchId), null)?.let { branchReturnListAdapter.fromJson(it) }
            ?: emptyList()
    } catch (_: Throwable) {
        emptyList()
    }

    fun saveCachedBranchReturns(items: List<BranchReturn>, branchId: String = getActiveBranchId()) {
        try {
            prefs.edit().putString(scopedKey(KEY_BRANCH_RETURNS, branchId), branchReturnListAdapter.toJson(items.take(100))).apply()
        } catch (_: Throwable) {
        }
    }

    fun getCachedDcBadStocks(branchId: String = getActiveBranchId()): List<DcBadStockEntry> = try {
        prefs.getString(scopedKey(KEY_DC_BAD_STOCKS, branchId), null)?.let { dcBadStockListAdapter.fromJson(it) }
            ?: emptyList()
    } catch (_: Throwable) {
        emptyList()
    }

    fun saveCachedDcBadStocks(items: List<DcBadStockEntry>, branchId: String = getActiveBranchId()) {
        try {
            prefs.edit().putString(scopedKey(KEY_DC_BAD_STOCKS, branchId), dcBadStockListAdapter.toJson(items.take(100))).apply()
        } catch (_: Throwable) {
        }
    }

    fun clearBranchCache(branchId: String) {
        try {
            prefs.edit()
                .remove(scopedKey(KEY_SETTINGS, branchId))
                .remove(scopedKey(KEY_PRODUCTS, branchId))
                .remove(scopedKey(KEY_CATEGORIES, branchId))
                .remove(scopedKey(KEY_TRANSACTIONS, branchId))
                .remove(scopedKey(KEY_ACTIVE_SHIFT, branchId))
                .remove(scopedKey(KEY_SHIFTS, branchId))
                .remove(scopedKey(KEY_EXPENSES, branchId))
                .remove(scopedKey(KEY_HOLD_BILLS, branchId))
                .remove(scopedKey(KEY_ACTIVE_STORE_DAY, branchId))
                .remove(scopedKey(KEY_STORE_DAYS, branchId))
                .remove(scopedKey(KEY_SAFE_DROPS, branchId))
                .remove(scopedKey(KEY_STOCK_TRANSFERS, branchId))
                .remove(scopedKey(KEY_PURCHASE_ORDERS, branchId))
                .remove(scopedKey(KEY_DC_MASTER_POS, branchId))
                .remove(scopedKey(KEY_BRANCH_RETURNS, branchId))
                .remove(scopedKey(KEY_DC_BAD_STOCKS, branchId))
                .apply()
        } catch (_: Throwable) {
        }
    }

    fun getBluetoothPrinterConfig(): BluetoothPrinterConfig = try {
        prefs.getString(KEY_BT_PRINTER, null)?.let { btPrinterAdapter.fromJson(it) }
            ?: BluetoothPrinterConfig()
    } catch (_: Throwable) {
        BluetoothPrinterConfig()
    }

    fun saveBluetoothPrinterConfig(config: BluetoothPrinterConfig) {
        try {
            prefs.edit().putString(KEY_BT_PRINTER, btPrinterAdapter.toJson(config)).apply()
        } catch (_: Throwable) {
        }
    }

    fun getRedeemPointValue(): Double = try {
        val raw = prefs.getFloat(KEY_REDEEM_POINT_VALUE, 100f).toDouble()
        if (raw > 0.0) raw else 100.0
    } catch (_: Throwable) {
        100.0
    }

    fun saveRedeemPointValue(value: Double) {
        try {
            if (value > 0.0) {
                prefs.edit().putFloat(KEY_REDEEM_POINT_VALUE, value.toFloat()).apply()
            }
        } catch (_: Throwable) {
        }
    }

    fun getCustomFirebaseConfig(): FirebaseProjectConfig? = try {
        prefs.getString(KEY_CUSTOM_FIREBASE_CONFIG, null)?.let {
            firebaseConfigAdapter.fromJson(it)?.takeIf { cfg -> cfg.isValid() }
        }
    } catch (_: Throwable) {
        null
    }

    fun saveCustomFirebaseConfig(config: FirebaseProjectConfig?) {
        try {
            prefs.edit().apply {
                if (config == null || !config.isValid()) {
                    remove(KEY_CUSTOM_FIREBASE_CONFIG)
                } else {
                    putString(
                        KEY_CUSTOM_FIREBASE_CONFIG,
                        firebaseConfigAdapter.toJson(config.copy(isCustom = true))
                    )
                }
            }.apply()
        } catch (_: Throwable) {
        }
    }

    fun clearSession() {
        try {
            val activeBranch = getActiveBranchId()
            prefs.edit()
                .remove(KEY_USER)
                .remove(KEY_ACTIVE_BRANCH_ID)
                .remove(scopedKey(KEY_ACTIVE_SHIFT, activeBranch))
                .remove(KEY_ACTIVE_SHIFT)
                .apply()
        } catch (_: Throwable) {
        }
    }

    fun clearProjectData() {
        try {
            val editor = prefs.edit()
            prefs.all.keys
                .filter { it != KEY_BT_PRINTER && it != KEY_CUSTOM_FIREBASE_CONFIG }
                .forEach { editor.remove(it) }
            editor.apply()
        } catch (_: Throwable) {
        }
    }

    companion object {
        private const val KEY_CUSTOM_FIREBASE_CONFIG = "custom_firebase_config"
        private const val KEY_BT_PRINTER = "bt_printer_config"
        private const val KEY_REDEEM_POINT_VALUE = "redeem_point_value"
        private const val KEY_ACTIVE_BRANCH_ID = "active_branch_id"
        private const val KEY_BRANCHES = "cached_branches"
        private const val KEY_PRICE_CLUSTERS = "cached_price_clusters"
        private const val KEY_USER = "auth_user"
        private const val KEY_SETTINGS = "store_settings"
        private const val KEY_PRODUCTS = "cached_products"
        private const val KEY_CATEGORIES = "cached_categories"
        private const val KEY_CUSTOMERS = "cached_customers"
        private const val KEY_TRANSACTIONS = "cached_transactions"
        private const val KEY_ACTIVE_SHIFT = "cached_active_shift"
        private const val KEY_SHIFTS = "cached_shifts"
        private const val KEY_EXPENSES = "cached_expenses"
        private const val KEY_HOLD_BILLS = "hold_bills"
        private const val KEY_ACTIVE_STORE_DAY = "cached_active_store_day"
        private const val KEY_STORE_DAYS = "cached_store_days"
        private const val KEY_SAFE_DROPS = "cached_safe_drops"
        private const val KEY_STOCK_TRANSFERS = "cached_stock_transfers"
        private const val KEY_PURCHASE_ORDERS = "cached_purchase_orders"
        private const val KEY_DC_MASTER_POS = "cached_dc_master_pos"
        private const val KEY_BRANCH_RETURNS = "cached_branch_returns"
        private const val KEY_DC_BAD_STOCKS = "cached_dc_bad_stocks"
    }
}
