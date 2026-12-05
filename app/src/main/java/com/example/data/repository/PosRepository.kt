package com.example.data.repository

import android.content.Context
import com.example.config.ApiConfig
import com.example.config.FirebaseProjectConfig
import com.example.config.GoogleServicesJsonParser
import com.example.data.local.LocalStore
import com.example.data.model.AutoPoPreviewSummary
import com.example.data.model.Branch
import com.example.data.model.BranchDayMonitorItem
import com.example.data.model.BranchPerformanceItem
import com.example.data.model.BranchReturn
import com.example.data.model.BranchReturnInputItem
import com.example.data.model.BranchReturnItem
import com.example.data.model.BranchSkuActivationItem
import com.example.data.model.BranchStock
import com.example.data.model.CartItem
import com.example.data.model.Customer
import com.example.data.model.DashboardSummary
import com.example.data.model.DcBadStockEntry
import com.example.data.model.DcBadStockLog
import com.example.data.model.DcMasterPo
import com.example.data.model.DcMasterPoItem
import com.example.data.model.DcReceiptItemInput
import com.example.data.model.EodPreviewSummary
import com.example.data.model.Expense
import com.example.data.model.PaymentBreakdownItem
import com.example.data.model.PkmCalculationItem
import com.example.data.model.PriceCluster
import com.example.data.model.Product
import com.example.data.model.ProductUnitOption
import com.example.data.model.PurchaseOrder
import com.example.data.model.PurchaseOrderItem
import com.example.data.model.PurchaseOrderItemInput
import com.example.data.model.SafeDrop
import com.example.data.model.Shift
import com.example.data.model.SodPrecheckSummary
import com.example.data.model.StockLog
import com.example.data.model.StockTransfer
import com.example.data.model.StockTransferItem
import com.example.data.model.StockTransferItemInput
import com.example.data.model.StoreDay
import com.example.data.model.StoreDayAuditEntry
import com.example.data.model.StoreSettings
import com.example.data.model.Supplier
import com.example.data.model.SupplierDebtPayment
import com.example.data.model.SupplierInvoice
import com.example.data.model.SupplierInvoiceItem
import com.example.data.model.SupplierInvoiceItemInput
import com.example.data.model.SupplierReturn
import com.example.data.model.SupplierReturnItem
import com.example.data.model.SupplierReturnItemInput
import com.example.data.model.TopProductItem
import com.example.data.model.Transaction
import com.example.data.model.TransactionItem
import com.example.data.model.User
import com.example.data.model.WholesaleTier
import com.example.data.remote.ApiException
import com.example.data.remote.FirestoreMappers
import com.example.data.remote.FirestoreMappers.dbl
import com.example.data.remote.FirestoreMappers.flag
import com.example.data.remote.FirestoreMappers.intVal
import com.example.data.remote.FirestoreMappers.isSoftDeleted
import com.example.data.remote.FirestoreMappers.str
import com.example.util.FormatUtils
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseOptions
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.PersistentCacheSettings
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.QuerySnapshot
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.WriteBatch
import com.google.firebase.firestore.firestoreSettings
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.random.Random

data class PagedResult<T>(
    val items: List<T>,
    val total: Int,
    val hasMore: Boolean,
    val categories: List<String> = emptyList()
)

private data class CheckoutPreReads(
    val storeDay: DocumentSnapshot,
    val settings: DocumentSnapshot,
    val products: Map<String, DocumentSnapshot>,
    val branchStocks: Map<String, DocumentSnapshot>,
    val cluster: DocumentSnapshot?,
    val customer: DocumentSnapshot?
)

data class LoginResult(
    val token: String,
    val user: User,
    val storeSettings: StoreSettings,
    val branches: List<Branch> = emptyList(),
    val activeBranchId: String = ""
)

data class CreateTxResult(
    val transaction: Transaction,
    val updatedProducts: List<Product>,
    val updatedCustomer: Customer?,
    val queuedOffline: Boolean
)

data class SyncResult(
    val syncedPendingWrites: Boolean,
    val message: String
)

data class DatabaseTableDump(
    val tableName: String,
    val defaultColumns: List<String>,
    val documents: List<Map<String, Any?>>
)

data class ReceiveSupplierInvoiceResult(
    val invoice: SupplierInvoice,
    val updatedProducts: List<Product>,
    val newStockLogs: List<StockLog>,
    val createdExpense: Expense?
)

data class ReceiveSupplierReturnResult(
    val supplierReturn: SupplierReturn,
    val updatedProducts: List<Product>,
    val newStockLogs: List<StockLog>,
    val createdExpense: Expense?,
    val updatedInvoice: SupplierInvoice? = null
)

data class PaySupplierDebtResult(
    val payment: SupplierDebtPayment,
    val updatedInvoice: SupplierInvoice,
    val createdExpense: Expense?
)

data class CloseEndOfDayResult(
    val storeDay: StoreDay,
    val queuedOffline: Boolean,
    val createdAutoPos: List<PurchaseOrder> = emptyList()
)

enum class ImportDuplicateMode(val label: String, val description: String) {
    SKIP_EXISTING("Lewati SKU yang sudah ada", "Hanya menambah produk SKU baru; produk lama tidak diubah."),
    UPDATE_INFO_ONLY("Update Data & Harga saja", "Perbarui nama, kategori, harga, satuan, grosir. Stok lama aman."),
    UPDATE_WITH_STOCK("Update Data + Timpa Stok", "Perbarui seluruh data produk termasuk menimpa jumlah stok.")
}

data class ImportProductPayload(
    val sku: String,
    val name: String,
    val category: String,
    val unit: String,
    val costPrice: Double,
    val sellPrice: Double,
    val stock: Int,
    val minStock: Int,
    val isActive: Boolean = true,
    val supplierName: String = "",
    val additionalUnits: List<ProductUnitOption> = emptyList(),
    val wholesaleTiers: List<WholesaleTier> = emptyList(),
    val isBkl: Boolean = false,
    val minorQty: Int = 1,
    val displayMinCapacity: Int = 0,
    val maxStockCapacity: Int = 0,
    val pkmQty: Int = 0,
    val leadTimeDays: Int = 2,
    val safetyStockDays: Int = 1,
    val shelfLifeDays: Int = 0,
    val pkmWindowDays: Int = 28,
    val minItemOrderQty: Int = 1,
    val skipBelowMinor: Boolean = false
)

data class ImportSupplierPayload(
    val name: String,
    val phone: String = "",
    val address: String = "",
    val notes: String = "",
    val linkedSkus: List<String> = emptyList()
)

data class BulkImportResult(
    val createdProducts: Int,
    val updatedProducts: Int,
    val createdSuppliers: Int,
    val updatedSuppliers: Int
)

private object FirebaseBackend {
    @Volatile
    private var activeApp: FirebaseApp? = null
    @Volatile
    private var activeAuth: FirebaseAuth? = null
    @Volatile
    private var activeDb: FirebaseFirestore? = null
    @Volatile
    private var activeConfigKey: String = ""

    private fun buildConfigKey(config: FirebaseProjectConfig?): String {
        if (config == null || !config.isValid()) return "DEFAULT"
        val raw = "${config.projectId.trim()}|${config.applicationId.trim()}|${config.apiKey.trim()}"
        val hexHash = raw.hashCode().toUInt().toString(16)
        return "CUSTOM_$hexHash"
    }

    fun currentKey(): String = activeConfigKey.ifBlank { "DEFAULT" }

    @Synchronized
    fun ensureInitialized(appContext: Context, customConfig: FirebaseProjectConfig?) {
        val targetKey = buildConfigKey(customConfig)
        if (activeApp != null && activeAuth != null && activeDb != null && activeConfigKey == targetKey) {
            return
        }

        val app: FirebaseApp = if (targetKey == "DEFAULT" || customConfig == null || !customConfig.isValid()) {
            FirebaseApp.getApps(appContext).firstOrNull { it.name == FirebaseApp.DEFAULT_APP_NAME }
                ?: FirebaseApp.initializeApp(appContext)
                ?: FirebaseApp.getInstance()
        } else {
            val appName = "KasirPro_$targetKey"
            val optionsBuilder = FirebaseOptions.Builder()
                .setProjectId(customConfig.projectId.trim())
                .setApplicationId(customConfig.applicationId.trim())
                .setApiKey(customConfig.apiKey.trim())
            if (customConfig.projectNumber.isNotBlank()) {
                optionsBuilder.setGcmSenderId(customConfig.projectNumber.trim())
            }
            if (customConfig.storageBucket.isNotBlank()) {
                optionsBuilder.setStorageBucket(customConfig.storageBucket.trim())
            }
            if (customConfig.databaseUrl.isNotBlank()) {
                optionsBuilder.setDatabaseUrl(customConfig.databaseUrl.trim())
            }
            val options = optionsBuilder.build()
            FirebaseApp.getApps(appContext).firstOrNull { it.name == appName }
                ?: FirebaseApp.initializeApp(appContext, options, appName)
        }

        val authInstance = FirebaseAuth.getInstance(app)
        val dbInstance = FirebaseFirestore.getInstance(app).apply {
            try {
                firestoreSettings = firestoreSettings {
                    setLocalCacheSettings(PersistentCacheSettings.newBuilder().build())
                }
            } catch (_: IllegalStateException) {
                // Firestore settings were already initialized
            }
        }

        activeApp = app
        activeAuth = authInstance
        activeDb = dbInstance
        activeConfigKey = targetKey
    }

    fun getApp(appContext: Context, customConfig: FirebaseProjectConfig?): FirebaseApp {
        ensureInitialized(appContext, customConfig)
        return activeApp!!
    }

    fun getAuth(appContext: Context, customConfig: FirebaseProjectConfig?): FirebaseAuth {
        ensureInitialized(appContext, customConfig)
        return activeAuth!!
    }

    fun getDb(appContext: Context, customConfig: FirebaseProjectConfig?): FirebaseFirestore {
        ensureInitialized(appContext, customConfig)
        return activeDb!!
    }

    suspend fun switchConfig(appContext: Context, newCustomConfig: FirebaseProjectConfig?) {
        var prevCustomApp: FirebaseApp? = null
        var prevCustomDb: FirebaseFirestore? = null
        synchronized(this) {
            val wasCustom = activeConfigKey.startsWith("CUSTOM_")
            if (wasCustom) {
                prevCustomApp = activeApp
                prevCustomDb = activeDb
            }
            activeApp = null
            activeAuth = null
            activeDb = null
            activeConfigKey = ""
        }
        if (prevCustomDb != null) {
            runCatching { prevCustomDb?.terminate()?.await() }
        }
        if (prevCustomApp != null) {
            runCatching { prevCustomApp?.delete() }
        }
        ensureInitialized(appContext, newCustomConfig)
    }
}

class PosRepository(
    private val appContext: Context,
    val localStore: LocalStore
) {
    private val auth: FirebaseAuth
        get() = FirebaseBackend.getAuth(appContext, localStore.getCustomFirebaseConfig())

    private val db: FirebaseFirestore
        get() = FirebaseBackend.getDb(appContext, localStore.getCustomFirebaseConfig())

    fun getActiveFirebaseConfig(): FirebaseProjectConfig {
        val custom = localStore.getCustomFirebaseConfig()
        if (custom != null && custom.isValid()) {
            return custom.copy(isCustom = true)
        }
        return GoogleServicesJsonParser.getDefaultConfig(appContext)
    }

    suspend fun switchFirebaseConfig(config: FirebaseProjectConfig?): FirebaseProjectConfig {
        runCatching { auth.signOut() }
        localStore.clearProjectData()
        val normalized = if (config != null && config.isValid()) {
            config.copy(
                projectId = config.projectId.trim(),
                applicationId = config.applicationId.trim(),
                apiKey = config.apiKey.trim(),
                projectNumber = config.projectNumber.trim(),
                storageBucket = config.storageBucket.trim(),
                databaseUrl = config.databaseUrl.trim(),
                packageName = config.packageName.trim(),
                isCustom = true
            )
        } else {
            null
        }
        localStore.saveCustomFirebaseConfig(normalized)
        FirebaseBackend.switchConfig(appContext, normalized)
        return getActiveFirebaseConfig()
    }

    fun hasActiveFirebaseSession(): Boolean = auth.currentUser != null

    private fun requireOwner() {
        val current = localStore.getUser()
        if (current == null) {
            throw ApiException("Sesi berakhir, silakan masuk kembali.", code = "AUTH")
        }
        if (!current.isOwner) {
            throw ApiException("Akses ditolak. Fitur ini khusus Owner.", code = "FORBIDDEN")
        }
    }

    private fun requireDcManager() {
        val current = localStore.getUser()
        if (current == null) {
            throw ApiException("Sesi berakhir, silakan masuk kembali.", code = "AUTH")
        }
        if (!current.isDcManager) {
            throw ApiException("Akses ditolak. Fitur ini khusus Owner atau Admin DC.", code = "FORBIDDEN")
        }
    }

    private fun requireAdmin() {
        val current = localStore.getUser()
        if (current == null) {
            throw ApiException("Sesi berakhir, silakan masuk kembali.", code = "AUTH")
        }
        if (!current.isAdmin) {
            throw ApiException("Akses ditolak. Fitur ini khusus admin.", code = "FORBIDDEN")
        }
    }

    private fun currentUsername(): String {
        val u = localStore.getUser()
        if (u != null && u.username.isNotBlank()) return u.username
        val email = auth.currentUser?.email.orEmpty()
        return email.substringBefore("@").ifBlank { "kasir" }
    }

    private fun isCurrentOwner(): Boolean = localStore.getUser()?.isOwner == true

    private fun isCurrentAdminDc(): Boolean = localStore.getUser()?.isAdminDc == true

    private fun isCurrentDcManager(): Boolean = localStore.getUser()?.isDcManager == true

    private fun isCurrentCashierBlocked(): Boolean = localStore.getUser()?.isCashierBlocked == true

    private fun isCurrentAdmin(): Boolean = localStore.getUser()?.isAdmin == true

    fun activeBranchId(): String = localStore.getActiveBranchId()

    fun activeBranch(): Branch? {
        val bid = activeBranchId()
        if (bid.isBlank()) return null
        return localStore.getCachedBranches().firstOrNull { it.id == bid }
    }

    fun activeBranchName(): String {
        return activeBranch()?.name?.takeIf { it.isNotBlank() }
            ?: localStore.getUser()?.branchName.orEmpty()
    }

    private suspend fun resolveHeadOfficeBranch(isOnline: Boolean = true): Branch? {
        val cached = localStore.getCachedBranches()
        val fromCache = cached.firstOrNull { it.isHeadOffice && it.isActive }
            ?: cached.firstOrNull { it.isHeadOffice }
        if (fromCache != null) return fromCache
        val fetched = runCatching { getBranches(isOnline) }.getOrDefault(emptyList())
        return fetched.firstOrNull { it.isHeadOffice && it.isActive }
            ?: fetched.firstOrNull { it.isHeadOffice }
            ?: fetched.firstOrNull { it.isActive }
    }

    private fun resolveHeadOfficeBranchIdFallback(): String {
        val cached = localStore.getCachedBranches()
        return cached.firstOrNull { it.isHeadOffice && it.isActive }?.id
            ?: cached.firstOrNull { it.isHeadOffice }?.id
            ?: activeBranchId()
    }

    private fun branchStockDocId(branchId: String, productId: String): String {
        val cleanBranch = branchId.trim()
        val cleanProd = productId.trim()
        return if (cleanBranch.isBlank()) cleanProd else "${cleanBranch}__$cleanProd"
    }

    private suspend fun resolveClusterForBranch(branch: Branch?, isOnline: Boolean): PriceCluster? {
        val cid = branch?.clusterId?.trim().orEmpty()
        if (cid.isBlank()) return null
        val cached = localStore.getCachedPriceClusters().firstOrNull { it.id == cid && it.isActive }
        if (!isOnline) return cached
        val directSnap = runCatching {
            db.collection("price_clusters").document(cid).getSmart(true)
        }.getOrNull()
        if (directSnap != null && directSnap.exists() && !directSnap.isSoftDeleted()) {
            val parsed = FirestoreMappers.toPriceCluster(directSnap)
            return if (parsed.isActive) parsed else null
        }
        return cached
    }

    private suspend fun resolveBranchStocksMap(branchId: String, isOnline: Boolean): Map<String, BranchStock> {
        if (branchId.isBlank()) return emptyMap()
        val snap = db.collection("branch_stocks")
            .whereEqualTo("branchId", branchId)
            .getSmart(isOnline)
        return snap.documents
            .filterNot { it.isSoftDeleted() }
            .map(FirestoreMappers::toBranchStock)
            .filter { it.productId.isNotBlank() }
            .associateBy { it.productId }
    }

    private fun applyBranchStockAndCluster(
        master: Product,
        branchId: String,
        branchStock: BranchStock?,
        cluster: PriceCluster?
    ): Product {
        val resolvedStock = when {
            branchStock != null -> branchStock.stock
            branchId.isNotBlank() -> 0
            else -> master.stock
        }
        val resolvedMinStock = branchStock?.minStock ?: master.minStock
        val masterSell = master.masterSellPrice.takeIf { it > 0.0 } ?: master.sellPrice
        val masterUnits = master.masterAdditionalUnits.ifEmpty { master.additionalUnits }
        val masterTiers = master.masterWholesaleTiers.ifEmpty { master.wholesaleTiers }

        val activeCluster = cluster?.takeIf {
            it.isActive && it.grossMarginPercent > 0.0 && it.grossMarginPercent < 99.5
        }
        val effectiveSell = if (activeCluster != null && master.costPrice > 0.0) {
            activeCluster.calculateSellPrice(master.costPrice, masterSell)
        } else {
            masterSell
        }

        val priceRatio = if (activeCluster != null && masterSell > 0.0 && effectiveSell > 0.0) {
            effectiveSell / masterSell
        } else 1.0

        val scaledUnits = if (activeCluster != null && master.costPrice > 0.0) {
            masterUnits.map { opt ->
                val nextUnitPrice = when {
                    opt.sellPrice > 0.0 && masterSell > 0.0 -> activeCluster.roundPrice(opt.sellPrice * priceRatio)
                    else -> activeCluster.calculateSellPrice(master.costPrice * opt.conversionFactor, opt.sellPrice)
                }
                opt.copy(sellPrice = nextUnitPrice)
            }
        } else {
            masterUnits
        }

        val scaledTiers = if (activeCluster != null && master.costPrice > 0.0) {
            masterTiers.map { tier ->
                val nextTierPrice = if (masterSell > 0.0) {
                    activeCluster.roundPrice(tier.unitPrice * priceRatio)
                } else {
                    effectiveSell
                }
                tier.copy(unitPrice = nextTierPrice)
            }
        } else {
            masterTiers
        }

        return master.copy(
            sellPrice = effectiveSell,
            stock = resolvedStock,
            minStock = resolvedMinStock,
            additionalUnits = scaledUnits,
            wholesaleTiers = scaledTiers,
            masterSellPrice = masterSell,
            masterAdditionalUnits = masterUnits,
            masterWholesaleTiers = masterTiers,
            appliedClusterId = activeCluster?.id.orEmpty(),
            appliedClusterName = activeCluster?.name.orEmpty(),
            appliedMarginPercent = activeCluster?.grossMarginPercent ?: 0.0,
            displayMinCapacity = branchStock?.displayMinCapacity ?: master.displayMinCapacity,
            maxStockCapacity = branchStock?.maxStockCapacity ?: master.maxStockCapacity,
            pkmQty = branchStock?.pkmQty ?: master.pkmQty,
            inTransitQty = branchStock?.inTransitQty ?: master.inTransitQty,
            leadTimeDays = branchStock?.leadTimeDays ?: master.leadTimeDays,
            safetyStockDays = branchStock?.safetyStockDays ?: master.safetyStockDays,
            shelfLifeDays = branchStock?.shelfLifeDays ?: master.shelfLifeDays,
            pkmWindowDays = branchStock?.pkmWindowDays ?: master.pkmWindowDays,
            minItemOrderQty = branchStock?.minItemOrderQty ?: master.minItemOrderQty,
            skipBelowMinor = branchStock?.skipBelowMinor ?: master.skipBelowMinor,
            avgDailySales = branchStock?.avgDailySales ?: master.avgDailySales,
            reservedQty = branchStock?.reservedQty ?: master.reservedQty,
            badStockQty = branchStock?.badStockQty ?: master.badStockQty,
            isActiveAtBranch = branchStock?.isActiveAtBranch ?: master.isActiveAtBranch
        )
    }

    private fun branchCodeTag(branchId: String): String {
        if (branchId.isBlank()) return ""
        val cached = localStore.getCachedBranches().firstOrNull { it.id == branchId }
        val raw = (cached?.code?.takeIf { it.isNotBlank() } ?: branchId)
            .uppercase()
            .replace(Regex("""[^A-Z0-9_-]"""), "")
        return raw.ifBlank { branchId.uppercase() }
    }

    private fun scopedCounterDocId(prefix: String, branchId: String, dateKey: String): String {
        val tag = branchCodeTag(branchId)
        return if (tag.isNotBlank()) "${prefix}_${tag}_$dateKey" else "${prefix}_$dateKey"
    }

    private fun scopedDocId(prefix: String, branchId: String, dateKey: String, seq: Long): String {
        val tag = branchCodeTag(branchId)
        val num = seq.toString().padStart(4, '0')
        return if (tag.isNotBlank()) "$prefix-$tag-$dateKey-$num" else "$prefix-$dateKey-$num"
    }

    private fun scopedOfflineId(prefix: String, branchId: String, dateKey: String, clientId: String): String {
        val tag = branchCodeTag(branchId)
        val suffix = clientId.take(6).uppercase()
        return if (tag.isNotBlank()) "$prefix-OFF-$tag-$dateKey-$suffix" else "$prefix-OFF-$dateKey-$suffix"
    }

    private fun nowJakartaTimeCompact(): String {
        val sdf = java.text.SimpleDateFormat("HHmmss", java.util.Locale.US)
        sdf.timeZone = java.util.TimeZone.getTimeZone("Asia/Jakarta")
        return sdf.format(java.util.Date())
    }

    /**
     * Generates a collision-free document/receipt ID based on Jakarta time + unique code
     * so concurrent cashiers/admins never contend on a shared `_counters` document.
     * Example: TRX-MI01-20261204-143522-9F3A
     */
    private fun fastTimeUniqueDocId(
        prefix: String,
        branchId: String,
        dateKey: String,
        clientId: String,
        suffix: String = ""
    ): String {
        val tag = branchCodeTag(branchId)
        val timePart = nowJakartaTimeCompact()
        val uniqueCode = clientId.replace("-", "").takeLast(4).uppercase().padStart(4, '0')
        val base = if (tag.isNotBlank()) {
            "$prefix-$tag-$dateKey-$timePart-$uniqueCode"
        } else {
            "$prefix-$dateKey-$timePart-$uniqueCode"
        }
        return if (suffix.isNotBlank()) "$base-$suffix" else base
    }

    /**
     * Reads many documents by ID in parallel using Firestore `whereIn(documentId, chunk)` (max 30 per query).
     * Reduces e.g. 40 sequential round-trips down to 2 concurrent queries (~1 round-trip).
     */
    private suspend fun fetchDocumentsByIdsParallel(
        collection: String,
        ids: Collection<String>,
        isOnline: Boolean = true
    ): Map<String, DocumentSnapshot> {
        val distinctIds = ids.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        if (distinctIds.isEmpty()) return emptyMap()
        val chunks = distinctIds.chunked(30)
        val results = coroutineScope {
            chunks.map { chunk ->
                async {
                    db.collection(collection)
                        .whereIn(FieldPath.documentId(), chunk)
                        .getSmart(isOnline)
                        .documents
                }
            }.awaitAll()
        }
        val map = LinkedHashMap<String, DocumentSnapshot>(distinctIds.size)
        results.forEach { docs ->
            docs.forEach { snap -> map[snap.id] = snap }
        }
        return map
    }

    /**
     * Reads the freshest server snapshot when online (to guard against double-receipt),
     * falling back gracefully to [getSmart] if the network is slow.
     */
    private suspend fun DocumentReference.getFreshServerFirst(): DocumentSnapshot {
        return try {
            withTimeoutOrNull(8000L) { get(Source.SERVER).await() } ?: getSmart(true)
        } catch (e: FirebaseFirestoreException) {
            if (e.code == FirebaseFirestoreException.Code.UNAVAILABLE ||
                e.code == FirebaseFirestoreException.Code.DEADLINE_EXCEEDED
            ) {
                getSmart(true)
            } else {
                throw mapFirestoreException(e)
            }
        }
    }

    /**
     * Executes WriteBatch operations atomically in a single RPC when count <= 450
     * (Firestore hard limit is 500 ops/batch). Automatically splits into sequential
     * batches if a massive transfer/PO ever exceeds 450 ops.
     */
    private suspend fun commitBatchOperations(ops: List<(WriteBatch) -> Unit>) {
        if (ops.isEmpty()) return
        if (ops.size <= 450) {
            val batch = db.batch()
            ops.forEach { it(batch) }
            batch.commit().await()
            return
        }
        ops.chunked(450).forEach { chunk ->
            val batch = db.batch()
            chunk.forEach { it(batch) }
            batch.commit().await()
        }
    }

    private fun resolveEffectiveBranchFilter(requestedBranchFilterId: String): String {
        val ownBranch = activeBranchId()
        if (!isCurrentOwner()) {
            return ownBranch
        }
        val clean = requestedBranchFilterId.trim()
        return when {
            clean.equals("ALL", ignoreCase = true) -> "ALL"
            clean.isNotBlank() -> clean
            else -> ownBranch
        }
    }

    private fun resolveLogisticsBranchFilter(requestedBranchFilterId: String): String {
        val ownBranch = activeBranchId()
        if (!isCurrentDcManager()) {
            return ownBranch
        }
        val clean = requestedBranchFilterId.trim()
        return when {
            clean.equals("ALL", ignoreCase = true) -> "ALL"
            clean.isNotBlank() -> clean
            else -> "ALL"
        }
    }

    private fun matchesBranchFilter(docBranchId: String, effectiveFilter: String): Boolean {
        if (effectiveFilter.isBlank() || effectiveFilter.equals("ALL", ignoreCase = true)) {
            return true
        }
        return docBranchId == effectiveFilter
    }

    private suspend fun Query.getSmart(isOnline: Boolean): QuerySnapshot {
        if (!isOnline) {
            return get(Source.CACHE).await()
        }
        return try {
            withTimeoutOrNull(8000L) { get(Source.DEFAULT).await() }
                ?: get(Source.CACHE).await()
        } catch (e: FirebaseFirestoreException) {
            if (e.code == FirebaseFirestoreException.Code.UNAVAILABLE ||
                e.code == FirebaseFirestoreException.Code.DEADLINE_EXCEEDED
            ) {
                get(Source.CACHE).await()
            } else {
                throw mapFirestoreException(e)
            }
        }
    }

    private suspend fun DocumentReference.getSmart(isOnline: Boolean): DocumentSnapshot {
        if (!isOnline) {
            return get(Source.CACHE).await()
        }
        return try {
            withTimeoutOrNull(8000L) { get(Source.DEFAULT).await() }
                ?: get(Source.CACHE).await()
        } catch (e: FirebaseFirestoreException) {
            if (e.code == FirebaseFirestoreException.Code.UNAVAILABLE ||
                e.code == FirebaseFirestoreException.Code.DEADLINE_EXCEEDED
            ) {
                get(Source.CACHE).await()
            } else {
                throw mapFirestoreException(e)
            }
        }
    }

    private fun mapFirestoreException(t: Throwable): ApiException {
        if (t is ApiException) return t
        val cause = t.cause
        if (cause is ApiException) return cause
        return when (t) {
            is FirebaseFirestoreException -> {
                val isNet = t.code == FirebaseFirestoreException.Code.UNAVAILABLE ||
                    t.code == FirebaseFirestoreException.Code.DEADLINE_EXCEEDED
                val msg = when (t.code) {
                    FirebaseFirestoreException.Code.PERMISSION_DENIED ->
                        "Akses Firestore ditolak. Periksa Firestore Rules atau role akun Anda."
                    FirebaseFirestoreException.Code.UNAUTHENTICATED ->
                        "Sesi autentikasi berakhir. Silakan login ulang."
                    FirebaseFirestoreException.Code.UNAVAILABLE,
                    FirebaseFirestoreException.Code.DEADLINE_EXCEEDED ->
                        "Koneksi ke server Firebase terganggu."
                    else -> t.message ?: "Terjadi kesalahan Firestore."
                }
                ApiException(
                    message = msg,
                    code = if (t.code == FirebaseFirestoreException.Code.UNAUTHENTICATED) "AUTH" else t.code.name,
                    isNetworkError = isNet
                )
            }
            is FirebaseNetworkException -> ApiException(
                message = "Gagal terhubung ke Firebase. Periksa koneksi internet Anda.",
                code = "NETWORK",
                isNetworkError = true
            )
            else -> ApiException(message = t.message ?: "Terjadi kesalahan pada Firebase.")
        }
    }

    // ==================== AUTH ====================

    suspend fun login(username: String, pin: String, isOnline: Boolean = true): LoginResult {
        val cleanUsername = username.trim()
        val cleanPin = pin.trim()
        if (cleanUsername.isBlank() || cleanPin.length != 6) {
            throw ApiException("Masukkan username dan PIN 6 digit.", code = "VALIDATION")
        }
        val usernameLower = cleanUsername.lowercase()
        val virtualEmail = "$usernameLower@${ApiConfig.VIRTUAL_EMAIL_DOMAIN}"

        try {
            auth.signInWithEmailAndPassword(virtualEmail, cleanPin).await()
        } catch (e: Throwable) {
            val msg = when (e) {
                is FirebaseAuthInvalidUserException,
                is FirebaseAuthInvalidCredentialsException -> "Username atau PIN salah."
                is FirebaseTooManyRequestsException ->
                    "Terlalu banyak percobaan gagal. Coba lagi beberapa saat lagi."
                is FirebaseNetworkException ->
                    "Gagal terhubung ke Firebase Auth. Periksa koneksi internet Anda."
                else -> e.message ?: "Gagal login ke Firebase Auth."
            }
            throw ApiException(
                message = msg,
                code = "AUTH",
                isNetworkError = e is FirebaseNetworkException
            )
        }

        val userDoc = findUserDocument(usernameLower, cleanUsername, isOnline)
        if (userDoc == null || !userDoc.exists() || userDoc.isSoftDeleted()) {
            auth.signOut()
            throw ApiException(
                "Profil akun \"$cleanUsername\" belum terdaftar di Firestore koleksi users.",
                code = "AUTH"
            )
        }

        val user = FirestoreMappers.toUser(userDoc)
        if (!user.isActive) {
            auth.signOut()
            throw ApiException("Akun ini berstatus nonaktif. Hubungi admin.", code = "AUTH")
        }

        val branches = runCatching { getBranches(isOnline) }
            .getOrElse { localStore.getCachedBranches() }
        val activeBranches = branches.filter { it.isActive }

        val prevUser = localStore.getUser()
        val prevBranchId = localStore.getActiveBranchId()

        val resolvedBranchId: String = if (user.isOwner) {
            val savedMatches = activeBranches.firstOrNull { it.id == prevBranchId }?.id
            savedMatches
                ?: activeBranches.firstOrNull { it.isHeadOffice }?.id
                ?: activeBranches.firstOrNull()?.id
                ?: ""
        } else if (user.isAdminDc) {
            activeBranches.firstOrNull { it.isHeadOffice }?.id
                ?: user.branchId.trim().takeIf { it.isNotBlank() }
                ?: activeBranches.firstOrNull()?.id
                ?: ""
        } else {
            val assignedId = user.branchId.trim()
            if (assignedId.isNotBlank()) {
                val matched = branches.firstOrNull { it.id == assignedId }
                if (branches.isNotEmpty() && matched != null && !matched.isActive) {
                    auth.signOut()
                    throw ApiException(
                        "Cabang \"${matched.name.ifBlank { assignedId }}\" sedang nonaktif. Hubungi Owner.",
                        code = "AUTH"
                    )
                }
                assignedId
            } else {
                activeBranches.firstOrNull { it.isHeadOffice }?.id
                    ?: activeBranches.firstOrNull()?.id
                    ?: ""
            }
        }

        if (!user.isOwner && prevBranchId.isNotBlank() && resolvedBranchId.isNotBlank() && prevBranchId != resolvedBranchId) {
            localStore.clearBranchCache(prevBranchId)
        }
        if (prevUser != null && !prevUser.username.equals(user.username, ignoreCase = true) && resolvedBranchId.isNotBlank()) {
            localStore.saveActiveShift(null, resolvedBranchId)
        }

        val resolvedBranch = branches.firstOrNull { it.id == resolvedBranchId }
        val resolvedUser = if (resolvedBranch != null && (user.branchName.isBlank() || user.isAdminDc) && !user.isOwner) {
            user.copy(branchId = resolvedBranch.id, branchName = resolvedBranch.name)
        } else {
            user
        }

        localStore.saveUser(resolvedUser)
        localStore.saveActiveBranchId(resolvedBranchId)

        val settings = try {
            getStoreSettings(isOnline)
        } catch (_: Throwable) {
            localStore.getStoreSettings(resolvedBranchId)
        }
        localStore.saveRedeemPointValue(settings.redeemPointValue)
        localStore.saveStoreSettings(settings, resolvedBranchId)

        return LoginResult(
            token = auth.currentUser?.uid.orEmpty(),
            user = resolvedUser,
            storeSettings = settings,
            branches = branches,
            activeBranchId = resolvedBranchId
        )
    }

    private suspend fun findUserDocument(
        usernameLower: String,
        rawUsername: String,
        isOnline: Boolean
    ): DocumentSnapshot? {
        val direct = db.collection("users").document(usernameLower).getSmart(isOnline)
        if (direct.exists()) return direct

        val allUsers = db.collection("users")
            .whereEqualTo("isDeleted", "FALSE")
            .getSmart(isOnline)
        return allUsers.documents.firstOrNull { doc ->
            val u = doc.data?.str("username").orEmpty()
            u.equals(rawUsername, ignoreCase = true) || doc.id.equals(usernameLower, ignoreCase = true)
        }
    }

    suspend fun logout() {
        try {
            auth.signOut()
        } catch (_: Throwable) {
        } finally {
            localStore.clearSession()
        }
    }

    suspend fun changePin(oldPin: String, newPin: String): Boolean {
        val firebaseUser = auth.currentUser
            ?: throw ApiException("Sesi berakhir, silakan masuk kembali.", code = "AUTH")
        val email = firebaseUser.email
            ?: throw ApiException("Email autentikasi tidak ditemukan.", code = "AUTH")

        try {
            val credential = EmailAuthProvider.getCredential(email, oldPin.trim())
            firebaseUser.reauthenticate(credential).await()
            firebaseUser.updatePassword(newPin.trim()).await()
        } catch (e: Throwable) {
            val msg = when (e) {
                is FirebaseAuthInvalidCredentialsException -> "PIN lama tidak sesuai."
                is FirebaseNetworkException -> "Koneksi internet dibutuhkan untuk mengganti PIN."
                else -> e.message ?: "Gagal memperbarui PIN."
            }
            throw ApiException(message = msg, code = "VALIDATION")
        }

        val unameLower = email.substringBefore("@").lowercase()
        val now = FormatUtils.nowJakartaTimestamp()
        runCatching {
            val doc = db.collection("users").document(unameLower).getSmart(true)
            if (doc.exists()) {
                db.collection("users").document(unameLower)
                    .update(mapOf("updatedAt" to now))
                    .await()
            }
        }
        return true
    }

    // ==================== BRANCHES ====================

    suspend fun getBranches(isOnline: Boolean = true): List<Branch> {
        val snap = db.collection("branches").getSmart(isOnline)
        val list = snap.documents
            .filterNot { it.isSoftDeleted() }
            .map(FirestoreMappers::toBranch)
            .sortedWith(compareByDescending<Branch> { it.isHeadOffice }.thenBy { it.name.lowercase() })
        localStore.saveCachedBranches(list)
        return list
    }

    suspend fun saveBranch(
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
        isActive: Boolean,
        isOnline: Boolean = true
    ): Branch {
        requireOwner()
        if (!isOnline) {
            throw ApiException("Manajemen cabang membutuhkan koneksi internet.", code = "OFFLINE", isNetworkError = true)
        }
        val cleanCode = code.trim().uppercase().replace(Regex("""[^A-Z0-9_-]"""), "")
        val cleanName = name.trim()
        if (cleanCode.length < 2 || cleanCode.length > 20) {
            throw ApiException("Kode cabang wajib 2-20 karakter (huruf/angka/strip).", code = "VALIDATION")
        }
        if (cleanName.isBlank() || cleanName.length > 120) {
            throw ApiException("Nama cabang wajib diisi (maksimal 120 karakter).", code = "VALIDATION")
        }
        val cleanTax = taxPercent.coerceIn(0.0, 100.0)
        val cleanTolerance = cashToleranceAmount.coerceAtLeast(0.0)
        val cleanClusterId = clusterId.trim()

        val snap = db.collection("branches").getSmart(true)
        val activeBranches = snap.documents.filterNot { it.isSoftDeleted() }.map(FirestoreMappers::toBranch)
        val duplicateCode = activeBranches.firstOrNull {
            it.id != id && it.code.equals(cleanCode, ignoreCase = true)
        }
        if (duplicateCode != null) {
            throw ApiException("Kode cabang \"$cleanCode\" sudah digunakan oleh \"${duplicateCode.name}\".", code = "VALIDATION")
        }

        val now = FormatUtils.nowJakartaTimestamp()
        val existingDoc = if (id.isNotBlank()) {
            snap.documents.firstOrNull { !it.isSoftDeleted() && (it.id == id || it.data?.str("id") == id) }
                ?: throw ApiException("Cabang tidak ditemukan.", code = "VALIDATION")
        } else null

        val docId = existingDoc?.id ?: "BR-$cleanCode"
        val createdAt = existingDoc?.data?.str("createdAt").orEmpty().ifBlank { now }
        val cleanFooter = receiptFooter.trim().ifBlank { "Terima kasih atas kunjungan Anda!" }
        val cleanAddress = address.trim()
        val cleanPhone = phone.trim()

        if (isHeadOffice) {
            activeBranches.filter { it.id != docId && it.isHeadOffice }.forEach { other ->
                runCatching {
                    db.collection("branches").document(other.id)
                        .update(mapOf("isHeadOffice" to "FALSE", "updatedAt" to now))
                        .await()
                }
            }
        }

        val data = mapOf(
            "id" to docId,
            "code" to cleanCode,
            "name" to cleanName,
            "address" to cleanAddress,
            "phone" to cleanPhone,
            "receiptFooter" to cleanFooter,
            "taxPercent" to cleanTax,
            "clusterId" to cleanClusterId,
            "isHeadOffice" to FirestoreMappers.boolToFlag(isHeadOffice),
            "cashToleranceAmount" to cleanTolerance,
            "activeBusinessDate" to existingDoc?.data?.str("activeBusinessDate").orEmpty(),
            "isActive" to FirestoreMappers.boolToFlag(isActive),
            "createdAt" to createdAt,
            "updatedAt" to now,
            "isDeleted" to "FALSE"
        )
        db.collection("branches").document(docId).set(data, SetOptions.merge()).await()

        val saved = Branch(
            id = docId,
            code = cleanCode,
            name = cleanName,
            address = cleanAddress,
            phone = cleanPhone,
            receiptFooter = cleanFooter,
            taxPercent = cleanTax,
            clusterId = cleanClusterId,
            isHeadOffice = isHeadOffice,
            cashToleranceAmount = cleanTolerance,
            activeBusinessDate = existingDoc?.data?.str("activeBusinessDate").orEmpty(),
            isActive = isActive,
            createdAt = createdAt,
            updatedAt = now
        )

        val updatedList = (activeBranches.filterNot { it.id == saved.id } + saved)
            .sortedWith(compareByDescending<Branch> { it.isHeadOffice }.thenBy { it.name.lowercase() })
        localStore.saveCachedBranches(updatedList)

        if (activeBranchId().isBlank() && isActive) {
            localStore.saveActiveBranchId(saved.id)
        }
        if (activeBranchId() == saved.id) {
            runCatching { getStoreSettings(isOnline = true) }
        }
        return saved
    }

    suspend fun deleteBranch(id: String, isOnline: Boolean = true) {
        requireOwner()
        if (!isOnline) {
            throw ApiException("Hapus cabang membutuhkan koneksi internet.", code = "OFFLINE", isNetworkError = true)
        }
        val branches = getBranches(true)
        if (branches.size <= 1) {
            throw ApiException("Minimal harus ada 1 cabang aktif.", code = "VALIDATION")
        }
        if (id == activeBranchId()) {
            throw ApiException("Pindahkan cabang aktif ke cabang lain sebelum menghapus cabang ini.", code = "VALIDATION")
        }
        val usersSnap = db.collection("users").getSmart(true)
        val hasAssignedUser = usersSnap.documents.any { doc ->
            !doc.isSoftDeleted() &&
                doc.data?.flag("isActive", true) == true &&
                doc.data?.str("branchId") == id
        }
        if (hasAssignedUser) {
            throw ApiException("Cabang masih memiliki pengguna/kasir aktif. Pindahkan staf terlebih dahulu.", code = "VALIDATION")
        }
        val shiftsSnap = db.collection("shifts").whereEqualTo("branchId", id).getSmart(true)
        val hasOpenShift = shiftsSnap.documents.any { doc ->
            !doc.isSoftDeleted() && doc.data?.str("status").equals("OPEN", ignoreCase = true)
        }
        if (hasOpenShift) {
            throw ApiException("Cabang masih memiliki shift OPEN.", code = "VALIDATION")
        }

        db.collection("branches").document(id).update(
            mapOf(
                "isDeleted" to "TRUE",
                "isActive" to "FALSE",
                "updatedAt" to FormatUtils.nowJakartaTimestamp()
            )
        ).await()
        localStore.saveCachedBranches(branches.filterNot { it.id == id })
    }

    suspend fun switchActiveBranch(branchId: String, isOnline: Boolean = true): Pair<Branch, StoreSettings> {
        requireOwner()
        val branches = if (isOnline) {
            runCatching { getBranches(true) }.getOrElse { localStore.getCachedBranches() }
        } else {
            localStore.getCachedBranches()
        }
        val target = branches.firstOrNull { it.id == branchId }
            ?: throw ApiException("Cabang tidak ditemukan.", code = "VALIDATION")
        if (!target.isActive) {
            throw ApiException("Cabang \"${target.name}\" berstatus nonaktif.", code = "VALIDATION")
        }
        localStore.saveActiveBranchId(target.id)
        val settings = getStoreSettings(isOnline)
        return target to settings
    }

    // ==================== PRICE CLUSTERS (GROSS MARGIN) ====================

    suspend fun getPriceClusters(isOnline: Boolean = true): List<PriceCluster> {
        val snap = db.collection("price_clusters").getSmart(isOnline)
        val list = snap.documents
            .filterNot { it.isSoftDeleted() }
            .map(FirestoreMappers::toPriceCluster)
            .sortedBy { it.name.lowercase() }
        localStore.saveCachedPriceClusters(list)
        return list
    }

    suspend fun savePriceCluster(
        id: String,
        name: String,
        grossMarginPercent: Double,
        roundingStep: Int,
        description: String,
        isActive: Boolean,
        isOnline: Boolean = true
    ): PriceCluster {
        requireOwner()
        if (!isOnline) {
            throw ApiException("Manajemen cluster harga membutuhkan koneksi internet.", code = "OFFLINE", isNetworkError = true)
        }
        val cleanName = name.trim()
        if (cleanName.isBlank() || cleanName.length > 80) {
            throw ApiException("Nama cluster wajib diisi (maksimal 80 karakter).", code = "VALIDATION")
        }
        if (grossMarginPercent <= 0.0 || grossMarginPercent >= 99.5) {
            throw ApiException("Persen Gross Margin harus di antara 0.1% hingga 99%.", code = "VALIDATION")
        }
        val cleanRounding = roundingStep.coerceAtLeast(0)
        val cleanDesc = description.trim()

        val snap = db.collection("price_clusters").getSmart(true)
        val activeClusters = snap.documents.filterNot { it.isSoftDeleted() }.map(FirestoreMappers::toPriceCluster)
        val duplicateName = activeClusters.firstOrNull {
            it.id != id && it.name.equals(cleanName, ignoreCase = true)
        }
        if (duplicateName != null) {
            throw ApiException("Nama cluster \"$cleanName\" sudah terdaftar.", code = "VALIDATION")
        }

        val now = FormatUtils.nowJakartaTimestamp()
        val existingDoc = if (id.isNotBlank()) {
            snap.documents.firstOrNull { !it.isSoftDeleted() && (it.id == id || it.data?.str("id") == id) }
                ?: throw ApiException("Cluster harga tidak ditemukan.", code = "VALIDATION")
        } else null

        val docId = existingDoc?.id ?: generateMasterId("CLS")
        val createdAt = existingDoc?.data?.str("createdAt").orEmpty().ifBlank { now }
        val data = mapOf(
            "id" to docId,
            "name" to cleanName,
            "grossMarginPercent" to grossMarginPercent,
            "roundingStep" to cleanRounding,
            "description" to cleanDesc,
            "isActive" to FirestoreMappers.boolToFlag(isActive),
            "createdAt" to createdAt,
            "updatedAt" to now,
            "isDeleted" to "FALSE"
        )
        db.collection("price_clusters").document(docId).set(data, SetOptions.merge()).await()

        val saved = PriceCluster(
            id = docId,
            name = cleanName,
            grossMarginPercent = grossMarginPercent,
            roundingStep = cleanRounding,
            description = cleanDesc,
            isActive = isActive,
            createdAt = createdAt,
            updatedAt = now
        )
        val nextList = (activeClusters.filterNot { it.id == saved.id } + saved)
            .sortedBy { it.name.lowercase() }
        localStore.saveCachedPriceClusters(nextList)
        return saved
    }

    suspend fun deletePriceCluster(id: String, isOnline: Boolean = true) {
        requireOwner()
        if (!isOnline) {
            throw ApiException("Hapus cluster harga membutuhkan koneksi internet.", code = "OFFLINE", isNetworkError = true)
        }
        val branches = runCatching { getBranches(true) }.getOrElse { localStore.getCachedBranches() }
        val inUseBy = branches.firstOrNull { it.clusterId == id }
        if (inUseBy != null) {
            throw ApiException(
                "Cluster masih dipakai oleh cabang \"${inUseBy.name}\". Lepas atau pindahkan cluster cabang tersebut terlebih dahulu.",
                code = "VALIDATION"
            )
        }
        db.collection("price_clusters").document(id).update(
            mapOf(
                "isDeleted" to "TRUE",
                "isActive" to "FALSE",
                "updatedAt" to FormatUtils.nowJakartaTimestamp()
            )
        ).await()
        localStore.saveCachedPriceClusters(
            localStore.getCachedPriceClusters().filterNot { it.id == id }
        )
    }

    // ==================== USERS ====================

    suspend fun getUsers(isOnline: Boolean = true): List<User> {
        requireAdmin()
        val snap = db.collection("users").getSmart(isOnline)
        val all = snap.documents
            .filterNot { it.isSoftDeleted() }
            .map(FirestoreMappers::toUser)
        val scoped = when {
            isCurrentOwner() -> all
            isCurrentAdminDc() -> all.filter { u -> !u.isOwner }
            else -> {
                val myBranch = activeBranchId()
                all.filter { u ->
                    !u.isOwner && !u.isAdminDc && (myBranch.isBlank() || u.branchId.isBlank() || u.branchId == myBranch)
                }
            }
        }
        return scoped.sortedBy { it.username.lowercase() }
    }

    suspend fun saveUser(
        id: String,
        username: String,
        fullName: String,
        pin: String,
        role: String,
        branchId: String = "",
        isActive: Boolean
    ): User {
        requireAdmin()
        val cleanUsername = username.trim()
        val usernameLower = cleanUsername.lowercase()
        val cleanFullName = fullName.trim()
        val cleanPin = pin.trim()
        val normalizedRole = when (role.trim().lowercase()) {
            "owner" -> "owner"
            "admin_dc" -> "admin_dc"
            "admin" -> "admin"
            else -> "kasir"
        }

        if (normalizedRole == "owner" && !isCurrentOwner()) {
            throw ApiException("Hanya Owner yang dapat membuat atau mengubah role Owner.", code = "FORBIDDEN")
        }
        if (normalizedRole == "admin_dc" && !isCurrentOwner()) {
            throw ApiException("Hanya Owner yang dapat membuat atau mengubah akun Admin DC.", code = "FORBIDDEN")
        }

        if (cleanUsername.length < 3 || cleanUsername.length > 50 ||
            !Regex("""^[a-zA-Z0-9._-]+$""").matches(cleanUsername)
        ) {
            throw ApiException(
                "Username harus 3-50 karakter (huruf, angka, titik, underscore, atau strip).",
                code = "VALIDATION"
            )
        }
        if (cleanFullName.isBlank() || cleanFullName.length > 100) {
            throw ApiException("Nama lengkap wajib diisi (maksimal 100 karakter).", code = "VALIDATION")
        }
        if (id.isBlank() && cleanPin.length != 6) {
            throw ApiException("PIN awal wajib 6 digit.", code = "VALIDATION")
        }
        if (cleanPin.isNotBlank() && cleanPin.length != 6) {
            throw ApiException("PIN harus 6 digit angka.", code = "VALIDATION")
        }

        val branches = runCatching { getBranches(true) }.getOrElse { localStore.getCachedBranches() }
        val (resolvedBranchId, resolvedBranchName) = if (normalizedRole == "owner") {
            "" to "Semua Cabang"
        } else if (normalizedRole == "admin_dc") {
            val dcBranch = branches.firstOrNull { it.isHeadOffice && it.isActive }
                ?: branches.firstOrNull { it.isHeadOffice }
                ?: branches.firstOrNull { it.id == branchId.trim() && it.isActive }
            if (dcBranch == null && branches.isNotEmpty()) {
                throw ApiException("Aktifkan cabang Pusat / Distributor Center (HO) terlebih dahulu untuk akun Admin DC.", code = "VALIDATION")
            }
            (dcBranch?.id.orEmpty()) to (dcBranch?.name ?: "Distributor Center")
        } else {
            val candidateId = branchId.trim().ifBlank { activeBranchId() }
            if (!isCurrentDcManager() && activeBranchId().isNotBlank() && candidateId != activeBranchId()) {
                throw ApiException("Hanya Owner atau Admin DC yang dapat memindahkan atau menempatkan staf ke cabang lain.", code = "FORBIDDEN")
            }
            if (branches.isNotEmpty()) {
                val matched = branches.firstOrNull { it.id == candidateId }
                    ?: throw ApiException("Pilih cabang penempatan yang valid untuk Admin/Kasir.", code = "VALIDATION")
                if (!matched.isActive) {
                    throw ApiException("Cabang \"${matched.name}\" sedang nonaktif.", code = "VALIDATION")
                }
                matched.id to matched.name
            } else {
                "" to ""
            }
        }

        val allSnap = db.collection("users").getSmart(true)
        val duplicate = allSnap.documents.firstOrNull { doc ->
            !doc.isSoftDeleted() &&
                doc.id != id &&
                doc.data?.str("id") != id &&
                (doc.data?.str("username").orEmpty().equals(cleanUsername, ignoreCase = true) ||
                    doc.id.equals(usernameLower, ignoreCase = true))
        }
        if (duplicate != null) {
            throw ApiException("Username \"$cleanUsername\" sudah digunakan oleh akun lain.", code = "VALIDATION")
        }

        val now = FormatUtils.nowJakartaTimestamp()
        val currentUid = localStore.getUser()

        if (id.isNotBlank()) {
            val existingDoc = allSnap.documents.firstOrNull {
                !it.isSoftDeleted() && (it.id == id || it.data?.str("id") == id)
            } ?: throw ApiException("Pengguna tidak ditemukan.", code = "VALIDATION")

            val existingUser = FirestoreMappers.toUser(existingDoc)
            if (existingUser.isOwner && !isCurrentOwner()) {
                throw ApiException("Akun non-Owner tidak dapat mengubah akun Owner.", code = "FORBIDDEN")
            }
            if (existingUser.isAdminDc && !isCurrentOwner()) {
                throw ApiException("Hanya Owner yang dapat mengubah akun Admin DC.", code = "FORBIDDEN")
            }
            val isSelf = existingUser.username.equals(currentUsername(), ignoreCase = true) ||
                existingUser.id == currentUid?.id
            if (isSelf && !isActive) {
                throw ApiException("Tidak dapat menonaktifkan akun sendiri.", code = "VALIDATION")
            }
            if (isSelf && !normalizedRole.equals(existingUser.role, ignoreCase = true)) {
                throw ApiException("Tidak dapat mengubah role akun sendiri.", code = "VALIDATION")
            }

            // Guard against transferring staff who still have an OPEN shift
            if (existingUser.branchId.isNotBlank() && resolvedBranchId != existingUser.branchId) {
                if (!isCurrentOwner()) {
                    throw ApiException("Hanya Owner yang dapat memindahkan cabang staf.", code = "FORBIDDEN")
                }
                val unameKey = existingUser.username.trim().lowercase()
                val shiftSnap = db.collection("shifts")
                    .whereEqualTo("cashierUsername", unameKey)
                    .getSmart(true)
                val openShift = shiftSnap.documents
                    .filterNot { it.isSoftDeleted() }
                    .map(FirestoreMappers::toShift)
                    .firstOrNull { it.status.equals("OPEN", ignoreCase = true) }
                if (openShift != null) {
                    val oldBranchLabel = existingUser.branchName.ifBlank { existingUser.branchId }
                    throw ApiException(
                        "Staf \"${existingUser.fullName.ifBlank { existingUser.username }}\" masih memiliki shift OPEN (${openShift.id}) di cabang $oldBranchLabel. Tutup shift terlebih dahulu sebelum pindah cabang.",
                        code = "VALIDATION"
                    )
                }
            }

            if (cleanPin.isNotBlank()) {
                if (isSelf) {
                    try {
                        auth.currentUser?.updatePassword(cleanPin)?.await()
                    } catch (e: Throwable) {
                        throw ApiException(e.message ?: "Gagal memperbarui PIN pada Firebase Auth.", code = "VALIDATION")
                    }
                } else {
                    throw ApiException(
                        "Perubahan PIN akun lain tidak didukung langsung dari aplikasi Spark Plan. Gunakan menu 'Ganti PIN Saya' pada akun terkait atau Firebase Console.",
                        code = "VALIDATION"
                    )
                }
            }

            val updates = mapOf(
                "username" to cleanUsername,
                "fullName" to cleanFullName,
                "role" to normalizedRole,
                "branchId" to resolvedBranchId,
                "branchName" to resolvedBranchName,
                "isActive" to FirestoreMappers.boolToFlag(isActive),
                "updatedAt" to now
            )
            existingDoc.reference.update(updates).await()
            return existingUser.copy(
                username = cleanUsername,
                fullName = cleanFullName,
                role = normalizedRole,
                branchId = resolvedBranchId,
                branchName = resolvedBranchName,
                isActive = isActive
            )
        } else {
            // Create Firebase Auth user via secondary FirebaseApp so the logged-in admin stays signed in
            val virtualEmail = "$usernameLower@${ApiConfig.VIRTUAL_EMAIL_DOMAIN}"
            val mainApp = FirebaseBackend.getApp(appContext, localStore.getCustomFirebaseConfig())
            val secondaryAppName = "KasirProSecondaryAuth_${FirebaseBackend.currentKey()}"
            val secondaryApp = FirebaseApp.getApps(appContext).firstOrNull { it.name == secondaryAppName }
                ?: FirebaseApp.initializeApp(appContext, mainApp.options, secondaryAppName)
            val secondaryAuth = FirebaseAuth.getInstance(secondaryApp)
            try {
                secondaryAuth.createUserWithEmailAndPassword(virtualEmail, cleanPin).await()
                secondaryAuth.signOut()
            } catch (e: Throwable) {
                val msg = when (e) {
                    is FirebaseAuthUserCollisionException ->
                        "Akun Firebase Auth untuk \"$cleanUsername\" sudah terdaftar."
                    is FirebaseNetworkException ->
                        "Koneksi internet dibutuhkan untuk membuat akun baru."
                    else -> e.message ?: "Gagal membuat akun di Firebase Auth."
                }
                throw ApiException(message = msg, code = "VALIDATION")
            }

            val docData = mapOf(
                "id" to usernameLower,
                "username" to cleanUsername,
                "fullName" to cleanFullName,
                "role" to normalizedRole,
                "branchId" to resolvedBranchId,
                "branchName" to resolvedBranchName,
                "isActive" to FirestoreMappers.boolToFlag(isActive),
                "createdAt" to now,
                "updatedAt" to now,
                "isDeleted" to "FALSE"
            )
            db.collection("users").document(usernameLower).set(docData).await()
            return User(
                id = usernameLower,
                username = cleanUsername,
                fullName = cleanFullName,
                role = normalizedRole,
                branchId = resolvedBranchId,
                branchName = resolvedBranchName,
                isActive = isActive
            )
        }
    }

    suspend fun deleteUser(id: String) {
        requireAdmin()
        val current = localStore.getUser()
        val snap = db.collection("users").getSmart(true)
        val targetDoc = snap.documents.firstOrNull {
            !it.isSoftDeleted() && (it.id == id || it.data?.str("id") == id)
        } ?: throw ApiException("Pengguna tidak ditemukan.", code = "VALIDATION")

        val targetUser = FirestoreMappers.toUser(targetDoc)
        if (targetUser.id == current?.id || targetUser.username.equals(current?.username, ignoreCase = true)) {
            throw ApiException("Tidak dapat menghapus akun sendiri.", code = "VALIDATION")
        }
        if (targetUser.isOwner && !isCurrentOwner()) {
            throw ApiException("Admin tidak dapat menghapus akun Owner.", code = "FORBIDDEN")
        }
        if (targetUser.isAdminDc && !isCurrentOwner()) {
            throw ApiException("Hanya Owner yang dapat menghapus akun Admin DC.", code = "FORBIDDEN")
        }

        targetDoc.reference.update(
            mapOf(
                "isDeleted" to "TRUE",
                "isActive" to "FALSE",
                "updatedAt" to FormatUtils.nowJakartaTimestamp()
            )
        ).await()
    }

    // ==================== STORE SETTINGS ====================

    suspend fun getStoreSettings(isOnline: Boolean = true): StoreSettings {
        val localRedeem = localStore.getRedeemPointValue()
        val defaultDoc = db.collection("store_settings").document("SET-DEFAULT").getSmart(isOnline)
        val doc = if (defaultDoc.exists() && !defaultDoc.isSoftDeleted()) {
            defaultDoc
        } else {
            db.collection("store_settings")
                .limit(10)
                .getSmart(isOnline)
                .documents
                .firstOrNull { !it.isSoftDeleted() }
        }
        val baseSettings = FirestoreMappers.toStoreSettings(doc, localRedeem)
        val branch = activeBranch()
        val settings = if (branch != null) {
            baseSettings.copy(
                storeName = branch.name.ifBlank { baseSettings.storeName },
                storeAddress = branch.address.ifBlank { baseSettings.storeAddress },
                storePhone = branch.phone.ifBlank { baseSettings.storePhone },
                receiptFooter = branch.receiptFooter.ifBlank { baseSettings.receiptFooter },
                taxPercent = branch.taxPercent
            )
        } else {
            baseSettings
        }
        localStore.saveRedeemPointValue(settings.redeemPointValue)
        localStore.saveStoreSettings(settings, activeBranchId())
        return settings
    }

    suspend fun saveStoreSettings(settings: StoreSettings, isOnline: Boolean = true): StoreSettings {
        requireAdmin()
        val cleanName = settings.storeName.trim()
        if (cleanName.isBlank() || cleanName.length > 120) {
            throw ApiException("Nama toko wajib diisi (maksimal 120 karakter).", code = "VALIDATION")
        }
        val cleanRedeemValue = settings.redeemPointValue.coerceAtLeast(1.0)
        val cleanPointsPerAmt = settings.pointsPerAmount.coerceAtLeast(0.0)
        val cleanTax = settings.taxPercent.coerceIn(0.0, 100.0)
        val normalized = settings.copy(
            storeName = cleanName,
            storeAddress = settings.storeAddress.trim(),
            storePhone = settings.storePhone.trim(),
            receiptFooter = settings.receiptFooter.trim(),
            taxPercent = cleanTax,
            pointsPerAmount = cleanPointsPerAmt,
            redeemPointValue = cleanRedeemValue
        )

        val now = FormatUtils.nowJakartaTimestamp()
        val currentBranch = activeBranch()
        if (currentBranch != null) {
            val branchUpdates = mapOf(
                "name" to normalized.storeName,
                "address" to normalized.storeAddress,
                "phone" to normalized.storePhone,
                "receiptFooter" to normalized.receiptFooter,
                "taxPercent" to normalized.taxPercent,
                "updatedAt" to now
            )
            val brTask = db.collection("branches").document(currentBranch.id).set(branchUpdates, SetOptions.merge())
            if (isOnline) {
                try {
                    withTimeoutOrNull(8000L) { brTask.await() }
                } catch (t: Throwable) {
                    val mapped = mapFirestoreException(t)
                    if (!mapped.isNetworkError) throw mapped
                }
            }
            val updatedBranch = currentBranch.copy(
                name = normalized.storeName,
                address = normalized.storeAddress,
                phone = normalized.storePhone,
                receiptFooter = normalized.receiptFooter,
                taxPercent = normalized.taxPercent,
                updatedAt = now
            )
            val nextBranches = localStore.getCachedBranches().map { b ->
                if (b.id == updatedBranch.id) updatedBranch else b
            }
            localStore.saveCachedBranches(nextBranches)
        }

        val existingList = runCatching {
            db.collection("store_settings").limit(10).getSmart(isOnline).documents
        }.getOrDefault(emptyList())
        val existingDoc = existingList.firstOrNull { it.id == "SET-DEFAULT" && !it.isSoftDeleted() }
            ?: existingList.firstOrNull { !it.isSoftDeleted() }
        val docId = existingDoc?.id ?: "SET-DEFAULT"
        val createdAt = existingDoc?.data?.str("createdAt").orEmpty().ifBlank { now }

        if (isCurrentOwner() || currentBranch == null) {
            val data = mapOf(
                "id" to docId,
                "storeName" to normalized.storeName,
                "storeAddress" to normalized.storeAddress,
                "storePhone" to normalized.storePhone,
                "receiptFooter" to normalized.receiptFooter,
                "taxPercent" to normalized.taxPercent,
                "pointsPerAmount" to normalized.pointsPerAmount,
                "redeemPointValue" to cleanRedeemValue,
                "createdAt" to createdAt,
                "updatedAt" to now,
                "isDeleted" to "FALSE"
            )
            val task = db.collection("store_settings").document(docId).set(data, SetOptions.merge())
            if (isOnline) {
                try {
                    withTimeoutOrNull(8000L) { task.await() }
                } catch (t: Throwable) {
                    val mapped = mapFirestoreException(t)
                    if (!mapped.isNetworkError) throw mapped
                }
            }
            localStore.saveRedeemPointValue(cleanRedeemValue)
        }
        val finalSettings = if (isCurrentOwner() || currentBranch == null) {
            normalized
        } else {
            val base = FirestoreMappers.toStoreSettings(existingDoc, localStore.getRedeemPointValue())
            normalized.copy(
                pointsPerAmount = base.pointsPerAmount,
                redeemPointValue = base.redeemPointValue
            )
        }
        localStore.saveStoreSettings(finalSettings, activeBranchId())
        return finalSettings
    }

    // ==================== PRODUCTS & STOCK ====================

    suspend fun getProducts(
        limit: Int = 50,
        offset: Int = 0,
        keyword: String = "",
        category: String = "",
        lowStockOnly: Boolean = false,
        sort: String = "name_asc",
        branchFilterId: String = activeBranchId(),
        includeInactiveAtBranch: Boolean = false,
        isOnline: Boolean = true
    ): PagedResult<Product> {
        val currentActiveBid = activeBranchId()
        val effectiveBranch = resolveEffectiveBranchFilter(branchFilterId)
        val isAllBranches = effectiveBranch.equals("ALL", ignoreCase = true)
        val snap = db.collection("products").getSmart(isOnline)

        val allActive: List<Product> = if (isAllBranches) {
            val allBranchStocks = runCatching {
                db.collection("branch_stocks").getSmart(isOnline).documents
                    .filterNot { it.isSoftDeleted() }
                    .map(FirestoreMappers::toBranchStock)
            }.getOrDefault(emptyList())
            val stocksByProd = allBranchStocks.groupBy { it.productId }
            snap.documents
                .filterNot { it.isSoftDeleted() }
                .map(FirestoreMappers::toProduct)
                .map { master ->
                    val bsList = stocksByProd[master.id].orEmpty()
                    val totalStock = if (bsList.isNotEmpty()) bsList.sumOf { it.stock } else 0
                    val totalInTransit = bsList.sumOf { it.inTransitQty }
                    val totalReserved = bsList.sumOf { it.reservedQty }
                    val totalBad = bsList.sumOf { it.badStockQty }
                    val totalPkm = bsList.sumOf { it.pkmQty }
                    val minSum = if (bsList.isNotEmpty()) bsList.sumOf { it.minStock } else master.minStock
                    master.copy(
                        stock = totalStock,
                        minStock = minSum,
                        pkmQty = totalPkm,
                        inTransitQty = totalInTransit,
                        reservedQty = totalReserved,
                        badStockQty = totalBad,
                        masterSellPrice = master.sellPrice
                    )
                }
        } else {
            val targetBranchId = effectiveBranch.ifBlank { currentActiveBid }
            val branchStocksMap = resolveBranchStocksMap(targetBranchId, isOnline)
            val targetBranchObj = if (targetBranchId == currentActiveBid) {
                activeBranch()
            } else {
                localStore.getCachedBranches().firstOrNull { it.id == targetBranchId }
                    ?: runCatching { getBranches(isOnline).firstOrNull { it.id == targetBranchId } }.getOrNull()
            }
            val isHeadOfficeTarget = targetBranchObj == null || targetBranchObj.isHeadOffice
            val targetCluster = resolveClusterForBranch(targetBranchObj, isOnline)
            snap.documents
                .filterNot { it.isSoftDeleted() }
                .map(FirestoreMappers::toProduct)
                .filter { master ->
                    // Non-HO retail branches start with 0 active SKUs unless explicitly activated in branch_stocks
                    includeInactiveAtBranch ||
                        isHeadOfficeTarget ||
                        (branchStocksMap[master.id]?.isActiveAtBranch == true)
                }
                .map { master ->
                    applyBranchStockAndCluster(
                        master = master,
                        branchId = targetBranchId,
                        branchStock = branchStocksMap[master.id],
                        cluster = targetCluster
                    )
                }
        }

        val categories = allActive
            .map { it.category.trim() }
            .filter { it.isNotBlank() }
            .distinct()
            .sorted()

        val kw = keyword.trim().lowercase()
        val cat = category.trim().lowercase()

        val filtered = allActive.filter { p ->
            val matchCat = cat.isBlank() || p.category.trim().lowercase() == cat
            val matchLow = !lowStockOnly || p.stock <= p.minStock
            val matchKw = kw.isBlank() ||
                p.name.lowercase().contains(kw) ||
                p.sku.lowercase().contains(kw) ||
                p.category.lowercase().contains(kw)
            matchCat && matchLow && matchKw
        }.let { list ->
            when (sort) {
                "name_desc" -> list.sortedByDescending { it.name.lowercase() }
                "stock_asc" -> list.sortedBy { it.stock }
                "stock_desc" -> list.sortedByDescending { it.stock }
                "price_asc" -> list.sortedBy { it.sellPrice }
                "price_desc" -> list.sortedByDescending { it.sellPrice }
                else -> list.sortedBy { it.name.lowercase() }
            }
        }

        if (!isAllBranches &&
            effectiveBranch == currentActiveBid &&
            offset == 0 && keyword.isBlank() && category.isBlank() && !lowStockOnly
        ) {
            localStore.saveCachedProducts(allActive.sortedBy { it.name.lowercase() })
            if (categories.isNotEmpty()) {
                localStore.saveCachedCategories(categories)
            }
        }

        val safeOffset = offset.coerceAtLeast(0)
        val pagedItems = if (safeOffset >= filtered.size) {
            emptyList()
        } else {
            filtered.subList(safeOffset, (safeOffset + limit).coerceAtMost(filtered.size))
        }
        return PagedResult(
            items = pagedItems,
            total = filtered.size,
            hasMore = safeOffset + pagedItems.size < filtered.size,
            categories = categories
        )
    }

    suspend fun saveProduct(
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
        minorQty: Int = 1,
        isOnline: Boolean = true
    ): Product {
        requireAdmin()
        val activeProdDay = requireActiveOpenStoreDay(activeBranchId(), isOnline)
        val prodBusinessDate = activeProdDay.businessDate
        val cleanName = name.trim()
        val cleanSku = sku.trim()
        val cleanCategory = category.trim().ifBlank { "Umum" }
        val cleanUnit = unit.trim().ifBlank { "pcs" }
        val cleanMinor = minorQty.coerceAtLeast(1)
        if (cleanName.isBlank() || sellPrice < 0.0 || costPrice < 0.0 || stock < 0 || minStock < 0) {
            throw ApiException("Data produk tidak valid.", code = "VALIDATION")
        }

        val cleanedUnits = additionalUnits
            .mapNotNull { u ->
                val uName = u.unitName.trim()
                if (uName.isBlank() || u.conversionFactor < 2) null
                else u.copy(
                    unitName = uName,
                    conversionFactor = u.conversionFactor,
                    sellPrice = u.sellPrice.coerceAtLeast(0.0),
                    barcode = u.barcode.trim()
                )
            }
            .filterNot { it.unitName.equals(cleanUnit, ignoreCase = true) }
            .distinctBy { it.unitName.lowercase() }

        val cleanedTiers = wholesaleTiers
            .filter { it.minQty >= 2 && it.unitPrice > 0.0 }
            .distinctBy { it.minQty }
            .sortedBy { it.minQty }

        val localBarcodes = buildList {
            if (cleanSku.isNotBlank()) add(cleanSku.lowercase())
            cleanedUnits.forEach { if (it.barcode.isNotBlank()) add(it.barcode.lowercase()) }
        }
        if (localBarcodes.size != localBarcodes.distinct().size) {
            throw ApiException("Barcode antar satuan dalam satu produk tidak boleh sama.", code = "VALIDATION")
        }

        val allSnap = db.collection("products").getSmart(isOnline)
        val otherProducts = allSnap.documents
            .filterNot { it.isSoftDeleted() }
            .filter { doc -> doc.id != id && doc.data?.str("id") != id }
            .map(FirestoreMappers::toProduct)

        if (cleanSku.isNotBlank()) {
            val duplicate = otherProducts.firstOrNull { it.matchesBarcode(cleanSku) }
            if (duplicate != null) {
                throw ApiException("SKU/Barcode \"$cleanSku\" sudah digunakan produk \"${duplicate.name}\".", code = "VALIDATION")
            }
        }
        cleanedUnits.forEach { opt ->
            if (opt.barcode.isNotBlank()) {
                val duplicate = otherProducts.firstOrNull { it.matchesBarcode(opt.barcode) }
                if (duplicate != null) {
                    throw ApiException("Barcode satuan \"${opt.barcode}\" sudah digunakan produk \"${duplicate.name}\".", code = "VALIDATION")
                }
            }
        }

        val clientId = FormatUtils.generateClientId()
        val now = FormatUtils.nowJakartaTimestamp()
        val targetId = id.ifBlank { generateMasterId("PRD") }
        val existingDoc = if (id.isNotBlank()) {
            allSnap.documents.firstOrNull { !it.isSoftDeleted() && (it.id == id || it.data?.str("id") == id) }
                ?: throw ApiException("Produk tidak ditemukan.", code = "VALIDATION")
        } else null

        val docId = existingDoc?.id ?: targetId
        val createdAt = existingDoc?.data?.str("createdAt").orEmpty().ifBlank { now }
        val resolvedClientId = existingDoc?.data?.str("clientId").orEmpty().ifBlank { clientId }

        val existingProd = existingDoc?.let(FirestoreMappers::toProduct)
        val dcAllowed = isCurrentDcManager()
        val effectiveIsBkl = if (dcAllowed) isBkl else (existingProd?.isBkl ?: false)
        val effectiveMinor = if (dcAllowed) cleanMinor else (existingProd?.minorQty?.coerceAtLeast(1) ?: 1)

        val branchId = activeBranchId()
        val branchName = activeBranchName()

        val data = mapOf(
            "id" to docId,
            "clientId" to resolvedClientId,
            "sku" to cleanSku,
            "name" to cleanName,
            "category" to cleanCategory,
            "costPrice" to costPrice,
            "sellPrice" to sellPrice,
            "stock" to stock,
            "minStock" to minStock,
            "unit" to cleanUnit,
            "additionalUnitsJson" to FirestoreMappers.encodeAdditionalUnitsToJson(cleanedUnits),
            "wholesaleTiersJson" to FirestoreMappers.encodeWholesaleTiersToJson(cleanedTiers),
            "isBkl" to FirestoreMappers.boolToFlag(effectiveIsBkl),
            "minorQty" to effectiveMinor,
            "displayMinCapacity" to (existingProd?.displayMinCapacity ?: 0),
            "maxStockCapacity" to (existingProd?.maxStockCapacity ?: 0),
            "leadTimeDays" to (existingProd?.leadTimeDays ?: 2),
            "safetyStockDays" to (existingProd?.safetyStockDays ?: 1),
            "shelfLifeDays" to (existingProd?.shelfLifeDays ?: 0),
            "pkmWindowDays" to (existingProd?.pkmWindowDays ?: 28),
            "minItemOrderQty" to (existingProd?.minItemOrderQty ?: 1),
            "skipBelowMinor" to FirestoreMappers.boolToFlag(existingProd?.skipBelowMinor ?: false),
            "isActive" to FirestoreMappers.boolToFlag(isActive),
            "createdAt" to createdAt,
            "updatedAt" to now,
            "isDeleted" to "FALSE"
        )
        val prodTask = db.collection("products").document(docId).set(data, SetOptions.merge())
        if (isOnline) {
            withTimeoutOrNull(8000L) { prodTask.await() }
        }

        var savedBranchStock: BranchStock? = null
        if (branchId.isNotBlank()) {
            val bsDocId = branchStockDocId(branchId, docId)
            val bsRef = db.collection("branch_stocks").document(bsDocId)
            val existingBsSnap = runCatching { bsRef.getSmart(isOnline) }.getOrNull()
            val existingBs = if (existingBsSnap != null && existingBsSnap.exists() && !existingBsSnap.isSoftDeleted()) {
                FirestoreMappers.toBranchStock(existingBsSnap)
            } else null

            val bsData = mapOf(
                "id" to bsDocId,
                "branchId" to branchId,
                "branchName" to branchName,
                "productId" to docId,
                "stock" to stock,
                "minStock" to minStock,
                "displayMinCapacity" to (existingBs?.displayMinCapacity ?: 0),
                "maxStockCapacity" to (existingBs?.maxStockCapacity ?: 0),
                "pkmQty" to (existingBs?.pkmQty ?: 0),
                "inTransitQty" to (existingBs?.inTransitQty ?: 0),
                "leadTimeDays" to (existingBs?.leadTimeDays ?: 2),
                "safetyStockDays" to (existingBs?.safetyStockDays ?: 1),
                "shelfLifeDays" to (existingBs?.shelfLifeDays ?: 0),
                "pkmWindowDays" to (existingBs?.pkmWindowDays ?: 28),
                "minItemOrderQty" to (existingBs?.minItemOrderQty ?: 1),
                "skipBelowMinor" to FirestoreMappers.boolToFlag(existingBs?.skipBelowMinor ?: false),
                "avgDailySales" to (existingBs?.avgDailySales ?: 0.0),
                "pkmUpdatedAt" to (existingBs?.pkmUpdatedAt ?: ""),
                "isActiveAtBranch" to FirestoreMappers.boolToFlag(existingBs?.isActiveAtBranch ?: true),
                "updatedAt" to now,
                "isDeleted" to "FALSE"
            )
            val bsTask = bsRef.set(bsData, SetOptions.merge())
            if (isOnline) {
                withTimeoutOrNull(8000L) { bsTask.await() }
            }
            // Record stock_logs if product stock was created (>0) or modified directly via Edit Product
            val prevStockVal = existingBs?.stock ?: 0
            val stockDelta = stock - prevStockVal
            if (stockDelta != 0) {
                val stkDateKey = businessDateKey(prodBusinessDate)
                val stkClientId = FormatUtils.generateClientId()
                val stkLogId = scopedOfflineId("STK", branchId, stkDateKey, stkClientId)
                val logType = if (existingBs == null && stockDelta > 0) "IN" else "OPNAME"
                val logNote = if (existingBs == null) {
                    "Stok awal produk baru ($cleanName)"
                } else {
                    "Edit stok langsung via Master Produk ($prevStockVal -> $stock)"
                }
                val logTask = db.collection("stock_logs").document(stkLogId).set(
                    mapOf(
                        "id" to stkLogId,
                        "clientId" to stkClientId,
                        "branchId" to branchId,
                        "branchName" to branchName,
                        "businessDate" to prodBusinessDate,
                        "productId" to docId,
                        "productName" to cleanName,
                        "sku" to cleanSku,
                        "type" to logType,
                        "qtyChange" to stockDelta,
                        "stockBefore" to prevStockVal,
                        "stockAfter" to stock,
                        "referenceId" to docId,
                        "notes" to logNote,
                        "createdBy" to currentUsername(),
                        "createdAt" to now,
                        "updatedAt" to now,
                        "isDeleted" to "FALSE",
                        "_dk" to stkDateKey
                    )
                )
                if (isOnline) {
                    withTimeoutOrNull(5000L) { logTask.await() }
                }
            }
            savedBranchStock = BranchStock(
                id = bsDocId,
                branchId = branchId,
                branchName = branchName,
                productId = docId,
                stock = stock,
                minStock = minStock,
                displayMinCapacity = existingBs?.displayMinCapacity ?: 0,
                maxStockCapacity = existingBs?.maxStockCapacity ?: 0,
                pkmQty = existingBs?.pkmQty ?: 0,
                inTransitQty = existingBs?.inTransitQty ?: 0,
                leadTimeDays = existingBs?.leadTimeDays ?: 2,
                safetyStockDays = existingBs?.safetyStockDays ?: 1,
                shelfLifeDays = existingBs?.shelfLifeDays ?: 0,
                pkmWindowDays = existingBs?.pkmWindowDays ?: 28,
                minItemOrderQty = existingBs?.minItemOrderQty ?: 1,
                skipBelowMinor = existingBs?.skipBelowMinor ?: false,
                avgDailySales = existingBs?.avgDailySales ?: 0.0,
                pkmUpdatedAt = existingBs?.pkmUpdatedAt ?: "",
                reservedQty = existingBs?.reservedQty ?: 0,
                badStockQty = existingBs?.badStockQty ?: 0,
                isActiveAtBranch = existingBs?.isActiveAtBranch ?: true,
                updatedAt = now
            )
        }

        val masterProduct = Product(
            id = docId,
            clientId = resolvedClientId,
            sku = cleanSku,
            name = cleanName,
            category = cleanCategory,
            costPrice = costPrice,
            sellPrice = sellPrice,
            stock = stock,
            minStock = minStock,
            unit = cleanUnit,
            isActive = isActive,
            additionalUnits = cleanedUnits,
            wholesaleTiers = cleanedTiers,
            masterSellPrice = sellPrice,
            masterAdditionalUnits = cleanedUnits,
            masterWholesaleTiers = cleanedTiers,
            isBkl = effectiveIsBkl,
            minorQty = effectiveMinor
        )
        val activeCluster = resolveClusterForBranch(activeBranch(), isOnline)
        return applyBranchStockAndCluster(
            master = masterProduct,
            branchId = branchId,
            branchStock = savedBranchStock,
            cluster = activeCluster
        )
    }

    suspend fun deleteProduct(id: String, isOnline: Boolean = true) {
        requireAdmin()
        requireActiveOpenStoreDay(activeBranchId(), isOnline)
        val task = db.collection("products").document(id).update(
            mapOf(
                "isDeleted" to "TRUE",
                "isActive" to "FALSE",
                "updatedAt" to FormatUtils.nowJakartaTimestamp()
            )
        )
        if (isOnline) {
            withTimeoutOrNull(8000L) { task.await() }
        }
    }

    suspend fun adjustStock(
        productId: String,
        type: String,
        qtyChange: Int,
        notes: String,
        isOnline: Boolean = true
    ): Pair<Product?, StockLog?> {
        requireAdmin()
        val normalizedType = type.trim().uppercase()
        if (normalizedType !in setOf("IN", "OUT", "OPNAME")) {
            throw ApiException("Tipe mutasi stok harus IN, OUT, atau OPNAME.", code = "VALIDATION")
        }
        val delta = when (normalizedType) {
            "IN" -> {
                if (qtyChange <= 0) throw ApiException("Jumlah stok masuk harus lebih dari 0.", code = "VALIDATION")
                qtyChange
            }
            "OUT" -> {
                if (qtyChange == 0) throw ApiException("Jumlah stok keluar tidak boleh 0.", code = "VALIDATION")
                -abs(qtyChange)
            }
            else -> qtyChange
        }

        val now = FormatUtils.nowJakartaTimestamp()
        val clientId = FormatUtils.generateClientId()
        val actor = currentUsername()
        val branch = activeBranch()
        val branchId = activeBranchId()
        val branchName = activeBranchName()
        val activeDay = requireActiveOpenStoreDay(branchId, isOnline)
        val activeBusinessDate = activeDay.businessDate
        val dateKey = businessDateKey(activeBusinessDate)
        val clusterId = branch?.clusterId?.trim().orEmpty()
        val cachedCluster = localStore.getCachedPriceClusters().firstOrNull { it.id == clusterId && it.isActive }

        if (isOnline) {
            try {
                return db.runTransaction { tx ->
                    val prodRef = db.collection("products").document(productId)
                    val bsDocId = branchStockDocId(branchId, productId)
                    val bsRef = if (branchId.isNotBlank()) db.collection("branch_stocks").document(bsDocId) else null
                    val clusterRef = clusterId.takeIf { it.isNotBlank() }?.let {
                        db.collection("price_clusters").document(it)
                    }
                    val counterRef = db.collection("_counters").document(scopedCounterDocId("STK", branchId, dateKey))

                    // ALL READS FIRST
                    val prodSnap = tx.get(prodRef)
                    val bsSnap = bsRef?.let { tx.get(it) }
                    val clusterSnap = clusterRef?.let { tx.get(it) }
                    val counterSnap = tx.get(counterRef)

                    if (!prodSnap.exists() || prodSnap.isSoftDeleted()) {
                        throw ApiException("Produk tidak ditemukan.", code = "VALIDATION")
                    }
                    val masterProduct = FirestoreMappers.toProduct(prodSnap)
                    val parsedBs = if (bsSnap != null && bsSnap.exists() && !bsSnap.isSoftDeleted()) {
                        FirestoreMappers.toBranchStock(bsSnap)
                    } else null
                    val txCluster = if (clusterSnap != null && clusterSnap.exists() && !clusterSnap.isSoftDeleted()) {
                        FirestoreMappers.toPriceCluster(clusterSnap).takeIf { it.isActive }
                    } else cachedCluster

                    val stockBefore = when {
                        parsedBs != null -> parsedBs.stock
                        branchId.isNotBlank() -> 0
                        else -> masterProduct.stock
                    }
                    val stockAfter = stockBefore + delta
                    if (stockAfter < 0) {
                        throw ApiException("Stok tidak mencukupi (tersedia: $stockBefore).", code = "VALIDATION")
                    }
                    val reservedLock = parsedBs?.reservedQty ?: 0
                    if (delta < 0 && stockAfter < reservedLock) {
                        val freeQty = (stockBefore - reservedLock).coerceAtLeast(0)
                        throw ApiException(
                            "Stok siap pakai tidak cukup ($freeQty). Ada $reservedLock unit sedang terkunci untuk draft kiriman IN_TRANSIT.",
                            code = "VALIDATION"
                        )
                    }

                    val nextSeq = readCounterSeq(counterSnap) + 1L
                    val logId = scopedDocId("STK", branchId, dateKey, nextSeq)
                    val logRef = db.collection("stock_logs").document(logId)

                    // ALL WRITES AFTER READS
                    tx.set(counterRef, mapOf("count" to nextSeq, "seq" to nextSeq, "updatedAt" to now), SetOptions.merge())
                    if (bsRef != null) {
                        tx.set(
                            bsRef,
                            mapOf(
                                "id" to bsDocId,
                                "branchId" to branchId,
                                "branchName" to branchName,
                                "productId" to masterProduct.id,
                                "stock" to stockAfter,
                                "minStock" to (parsedBs?.minStock ?: masterProduct.minStock),
                                "displayMinCapacity" to (parsedBs?.displayMinCapacity ?: 0),
                                "maxStockCapacity" to (parsedBs?.maxStockCapacity ?: 0),
                                "pkmQty" to (parsedBs?.pkmQty ?: 0),
                                "inTransitQty" to (parsedBs?.inTransitQty ?: 0),
                                "isActiveAtBranch" to FirestoreMappers.boolToFlag(parsedBs?.isActiveAtBranch ?: true),
                                "updatedAt" to now,
                                "isDeleted" to "FALSE"
                            ),
                            SetOptions.merge()
                        )
                        tx.update(prodRef, mapOf("updatedAt" to now))
                    } else {
                        tx.update(prodRef, mapOf("stock" to stockAfter, "updatedAt" to now))
                    }
                    tx.set(
                        logRef,
                        mapOf(
                            "id" to logId,
                            "clientId" to clientId,
                            "branchId" to branchId,
                            "branchName" to branchName,
                            "businessDate" to activeBusinessDate,
                            "productId" to masterProduct.id,
                            "productName" to masterProduct.name,
                            "sku" to masterProduct.sku,
                            "type" to normalizedType,
                            "qtyChange" to delta,
                            "stockBefore" to stockBefore,
                            "stockAfter" to stockAfter,
                            "referenceId" to "",
                            "notes" to notes.trim(),
                            "createdBy" to actor,
                            "createdAt" to now,
                            "updatedAt" to now,
                            "isDeleted" to "FALSE",
                            "_dk" to dateKey
                        )
                    )

                    val updatedBs = (parsedBs ?: BranchStock(
                        id = bsDocId,
                        branchId = branchId,
                        branchName = branchName,
                        productId = masterProduct.id,
                        minStock = masterProduct.minStock
                    )).copy(stock = stockAfter, updatedAt = now)
                    val updatedProd = applyBranchStockAndCluster(
                        master = masterProduct,
                        branchId = branchId,
                        branchStock = updatedBs,
                        cluster = txCluster
                    )
                    val log = StockLog(
                        id = logId,
                        branchId = branchId,
                        branchName = branchName,
                        productId = masterProduct.id,
                        productName = masterProduct.name,
                        sku = masterProduct.sku,
                        type = normalizedType,
                        qtyChange = delta,
                        stockBefore = stockBefore,
                        stockAfter = stockAfter,
                        notes = notes.trim(),
                        createdBy = actor,
                        createdAt = now
                    )
                    updatedProd to log
                }.await()
            } catch (t: Throwable) {
                val mapped = mapFirestoreException(t)
                if (!mapped.isNetworkError) throw mapped
                // Fall through to offline batch write below if network failed
            }
        }

        // Offline fallback using Firestore persistent cache + WriteBatch
        val prodRef = db.collection("products").document(productId)
        val cachedSnap = runCatching { prodRef.get(Source.CACHE).await() }.getOrNull()
        val bsDocId = branchStockDocId(branchId, productId)
        val bsRef = if (branchId.isNotBlank()) db.collection("branch_stocks").document(bsDocId) else null
        val cachedBsSnap = bsRef?.let { runCatching { it.get(Source.CACHE).await() }.getOrNull() }
        val localProd = localStore.getCachedProducts().firstOrNull { it.id == productId }
        val masterProduct = if (cachedSnap != null && cachedSnap.exists()) {
            FirestoreMappers.toProduct(cachedSnap)
        } else {
            localProd ?: throw ApiException("Produk tidak ditemukan di cache offline.", code = "VALIDATION")
        }
        val parsedBs = if (cachedBsSnap != null && cachedBsSnap.exists() && !cachedBsSnap.isSoftDeleted()) {
            FirestoreMappers.toBranchStock(cachedBsSnap)
        } else null
        val stockBefore = when {
            parsedBs != null -> parsedBs.stock
            localProd != null -> localProd.stock
            branchId.isNotBlank() -> 0
            else -> masterProduct.stock
        }
        val stockAfter = stockBefore + delta
        if (stockAfter < 0) {
            throw ApiException("Stok tidak mencukupi (tersedia: $stockBefore).", code = "VALIDATION")
        }
        val logId = scopedOfflineId("STK", branchId, dateKey, clientId)
        val batch = db.batch()
        if (bsRef != null) {
            batch.set(
                bsRef,
                mapOf(
                    "id" to bsDocId,
                    "branchId" to branchId,
                    "branchName" to branchName,
                    "productId" to masterProduct.id,
                    "stock" to stockAfter,
                    "minStock" to (parsedBs?.minStock ?: masterProduct.minStock),
                    "updatedAt" to now,
                    "isDeleted" to "FALSE"
                ),
                SetOptions.merge()
            )
            batch.update(prodRef, mapOf("updatedAt" to now))
        } else {
            batch.update(prodRef, mapOf("stock" to stockAfter, "updatedAt" to now))
        }
        batch.set(
            db.collection("stock_logs").document(logId),
            mapOf(
                "id" to logId,
                "clientId" to clientId,
                "branchId" to branchId,
                "branchName" to branchName,
                "businessDate" to activeBusinessDate,
                "productId" to masterProduct.id,
                "productName" to masterProduct.name,
                "sku" to masterProduct.sku,
                "type" to normalizedType,
                "qtyChange" to delta,
                "stockBefore" to stockBefore,
                "stockAfter" to stockAfter,
                "referenceId" to "",
                "notes" to notes.trim(),
                "createdBy" to actor,
                "createdAt" to now,
                "updatedAt" to now,
                "isDeleted" to "FALSE",
                "_dk" to dateKey
            )
        )
        batch.commit()

        val updatedBs = (parsedBs ?: BranchStock(
            id = bsDocId,
            branchId = branchId,
            branchName = branchName,
            productId = masterProduct.id,
            minStock = masterProduct.minStock
        )).copy(stock = stockAfter, updatedAt = now)
        val updatedProd = applyBranchStockAndCluster(
            master = masterProduct,
            branchId = branchId,
            branchStock = updatedBs,
            cluster = cachedCluster
        )
        val log = StockLog(
            id = logId,
            branchId = branchId,
            branchName = branchName,
            productId = masterProduct.id,
            productName = masterProduct.name,
            sku = masterProduct.sku,
            type = normalizedType,
            qtyChange = delta,
            stockBefore = stockBefore,
            stockAfter = stockAfter,
            notes = notes.trim(),
            createdBy = actor,
            createdAt = now
        )
        return updatedProd to log
    }

    suspend fun getStockLogs(
        limit: Int = 30,
        offset: Int = 0,
        productId: String = "",
        type: String = "",
        dateFrom: String = "",
        dateTo: String = "",
        branchFilterId: String = activeBranchId(),
        isOnline: Boolean = true
    ): PagedResult<StockLog> {
        val effectiveBranch = resolveEffectiveBranchFilter(branchFilterId)
        val fromComp = FormatUtils.toComparableDateKey(dateFrom)
        val toComp = FormatUtils.toComparableDateKey(dateTo)

        val baseQuery: Query = when {
            fromComp.isNotBlank() || toComp.isNotBlank() -> {
                var q: Query = db.collection("stock_logs")
                if (fromComp.isNotBlank()) q = q.whereGreaterThanOrEqualTo("_dk", fromComp)
                if (toComp.isNotBlank()) q = q.whereLessThanOrEqualTo("_dk", toComp)
                q
            }
            productId.isNotBlank() -> db.collection("stock_logs").whereEqualTo("productId", productId)
            else -> db.collection("stock_logs")
        }

        val docs = baseQuery.getSmart(isOnline).documents
        val typeFilter = type.trim().uppercase()

        val filtered = docs
            .filterNot { it.isSoftDeleted() }
            .map(FirestoreMappers::toStockLog)
            .filter { log ->
                val matchBranch = matchesBranchFilter(log.branchId, effectiveBranch)
                val matchProd = productId.isBlank() || log.productId == productId
                val matchType = typeFilter.isBlank() || log.type.equals(typeFilter, ignoreCase = true)
                val logComp = FormatUtils.toComparableDateKey(log.businessDate.ifBlank { log.createdAt })
                val matchFrom = fromComp.isBlank() || logComp.isBlank() || logComp >= fromComp
                val matchTo = toComp.isBlank() || logComp.isBlank() || logComp <= toComp
                matchBranch && matchProd && matchType && matchFrom && matchTo
            }
            .sortedWith(compareByDescending<StockLog> { it.createdAt }.thenByDescending { it.id })

        val safeOffset = offset.coerceAtLeast(0)
        val pagedItems = if (safeOffset >= filtered.size) {
            emptyList()
        } else {
            filtered.subList(safeOffset, (safeOffset + limit).coerceAtMost(filtered.size))
        }
        return PagedResult(
            items = pagedItems,
            total = filtered.size,
            hasMore = safeOffset + pagedItems.size < filtered.size
        )
    }

    // ==================== CUSTOMERS ====================

    suspend fun getCustomers(
        limit: Int = 50,
        offset: Int = 0,
        keyword: String = "",
        isOnline: Boolean = true
    ): PagedResult<Customer> {
        val docs = db.collection("customers").getSmart(isOnline).documents
        val kw = keyword.trim().lowercase()

        val allActive = docs
            .filterNot { it.isSoftDeleted() }
            .map(FirestoreMappers::toCustomer)
            .sortedBy { it.name.lowercase() }

        val filtered = if (kw.isBlank()) {
            allActive
        } else {
            allActive.filter { c ->
                c.name.lowercase().contains(kw) ||
                    c.phone.lowercase().contains(kw) ||
                    c.notes.lowercase().contains(kw) ||
                    c.id.lowercase().contains(kw)
            }
        }

        if (offset == 0 && keyword.isBlank()) {
            localStore.saveCachedCustomers(allActive)
        }

        val safeOffset = offset.coerceAtLeast(0)
        val pagedItems = if (safeOffset >= filtered.size) {
            emptyList()
        } else {
            filtered.subList(safeOffset, (safeOffset + limit).coerceAtMost(filtered.size))
        }
        return PagedResult(
            items = pagedItems,
            total = filtered.size,
            hasMore = safeOffset + pagedItems.size < filtered.size
        )
    }

    suspend fun saveCustomer(
        id: String,
        name: String,
        phone: String,
        notes: String,
        isOnline: Boolean
    ): Pair<Customer, Boolean> {
        requireActiveOpenStoreDay(activeBranchId(), isOnline)
        val cleanName = name.trim()
        val cleanPhone = phone.trim()
        val cleanNotes = notes.trim()
        if (cleanName.isBlank() || cleanName.length > 120) {
            throw ApiException("Nama pelanggan wajib diisi (maksimal 120 karakter).", code = "VALIDATION")
        }

        val clientId = FormatUtils.generateClientId()
        val now = FormatUtils.nowJakartaTimestamp()
        val isNew = id.isBlank()
        val docId = if (isNew) generateMasterId("CST") else id
        val existingDoc = if (!isNew) {
            runCatching { db.collection("customers").document(docId).getSmart(isOnline) }.getOrNull()
        } else null

        val existing = if (existingDoc != null && existingDoc.exists() && !existingDoc.isSoftDeleted()) {
            FirestoreMappers.toCustomer(existingDoc)
        } else null

        val originBranchId = activeBranchId()
        val originBranchName = activeBranchName()
        val data = if (existing != null) {
            mapOf(
                "name" to cleanName,
                "phone" to cleanPhone,
                "notes" to cleanNotes,
                "updatedAt" to now
            )
        } else {
            mapOf(
                "id" to docId,
                "clientId" to clientId,
                "name" to cleanName,
                "phone" to cleanPhone,
                "points" to 0,
                "totalSpent" to 0.0,
                "transactionCount" to 0,
                "notes" to cleanNotes,
                "registeredBranchId" to originBranchId,
                "registeredBranchName" to originBranchName,
                "createdAt" to now,
                "updatedAt" to now,
                "isDeleted" to "FALSE"
            )
        }

        val ref = db.collection("customers").document(docId)
        val task = if (existing != null) ref.set(data, SetOptions.merge()) else ref.set(data)
        var pendingOffline = !isOnline
        if (isOnline) {
            val completed = withTimeoutOrNull(8000L) { task.await() }
            if (completed == null) pendingOffline = true
        }

        val resultCustomer = existing?.copy(
            name = cleanName,
            phone = cleanPhone,
            notes = cleanNotes
        ) ?: Customer(
            id = docId,
            clientId = clientId,
            name = cleanName,
            phone = cleanPhone,
            notes = cleanNotes,
            totalSpent = 0.0,
            loyaltyPoints = 0,
            transactionCount = 0,
            registeredBranchId = originBranchId,
            registeredBranchName = originBranchName
        )
        return resultCustomer to pendingOffline
    }

    suspend fun deleteCustomer(id: String, isOnline: Boolean = true) {
        requireAdmin()
        requireActiveOpenStoreDay(activeBranchId(), isOnline)
        val task = db.collection("customers").document(id).update(
            mapOf(
                "isDeleted" to "TRUE",
                "updatedAt" to FormatUtils.nowJakartaTimestamp()
            )
        )
        if (isOnline) {
            withTimeoutOrNull(8000L) { task.await() }
        }
    }

    // ==================== SHIFTS ====================

    suspend fun getActiveShift(isOnline: Boolean = true): Shift? {
        val uname = currentUsername()
        val bid = activeBranchId()
        val snap = db.collection("shifts")
            .whereEqualTo("cashierUsername", uname)
            .getSmart(isOnline)

        val activeDoc = snap.documents
            .filterNot { it.isSoftDeleted() }
            .firstOrNull { doc ->
                val isOpen = doc.data?.str("status").equals("OPEN", ignoreCase = true)
                if (!isOpen) return@firstOrNull false
                val docBranch = doc.data?.str("branchId").orEmpty()
                bid.isBlank() || docBranch.isBlank() || docBranch == bid
            }
            ?: return null.also { localStore.saveActiveShift(null) }

        val shift = FirestoreMappers.toShift(activeDoc)
        val txs = loadTransactionsForShifts(listOf(shift), isOnline)
        val enriched = enrichShiftWithSales(shift, txs)
        localStore.saveActiveShift(enriched)
        return enriched
    }

    suspend fun openShift(
        openingCash: Double,
        notes: String,
        cashierName: String,
        userId: String,
        isOnline: Boolean
    ): Pair<Shift, Boolean> {
        if (isCurrentCashierBlocked()) {
            throw ApiException("Akun Owner dan Admin DC tidak diizinkan membuka shift kasir.", code = "FORBIDDEN")
        }
        if (openingCash < 0.0) {
            throw ApiException("Modal awal kas tidak boleh negatif.", code = "VALIDATION")
        }
        val uname = currentUsername()
        val branchId = activeBranchId()
        val branchName = activeBranchName()
        val activeDay = requireActiveOpenStoreDay(branchId, isOnline)
        val activeBusinessDate = activeDay.businessDate

        val existingSnap = db.collection("shifts")
            .whereEqualTo("cashierUsername", uname)
            .getSmart(isOnline)
        val alreadyOpen = existingSnap.documents
            .filterNot { it.isSoftDeleted() }
            .firstOrNull { it.data?.str("status").equals("OPEN", ignoreCase = true) }
        if (alreadyOpen != null) {
            val openShift = FirestoreMappers.toShift(alreadyOpen)
            if (branchId.isBlank() || openShift.branchId.isBlank() || openShift.branchId == branchId) {
                localStore.saveActiveShift(openShift)
            }
            val branchNote = if (openShift.branchId.isNotBlank() && openShift.branchId != branchId) {
                " di cabang ${openShift.branchName.ifBlank { openShift.branchId }}"
            } else ""
            throw ApiException("Anda masih memiliki shift berstatus OPEN (${openShift.id})$branchNote.", code = "VALIDATION")
        }

        val now = FormatUtils.nowJakartaTimestamp()
        val dateKey = businessDateKey(activeBusinessDate)
        val clientId = FormatUtils.generateClientId()
        val resolvedCashierName = cashierName.ifBlank { uname }

        if (isOnline) {
            try {
                val created = db.runTransaction { tx ->
                    val counterRef = db.collection("_counters").document(scopedCounterDocId("SHF", branchId, dateKey))
                    val storeDayRef = db.collection("store_days").document(storeDayDocId(branchId, activeBusinessDate))
                    val counterSnap = tx.get(counterRef)
                    val storeDaySnap = tx.get(storeDayRef)
                    if (storeDaySnap.exists() && !storeDaySnap.isSoftDeleted()) {
                        val parsedDay = FirestoreMappers.toStoreDay(storeDaySnap)
                        if (parsedDay.isLocked) {
                            throw ApiException(
                                "Hari bisnis ${FormatUtils.apiDateToDisplay(activeBusinessDate)} sudah ditutup (EOD).",
                                code = "EOD_LOCKED"
                            )
                        }
                    }
                    val nextSeq = readCounterSeq(counterSnap) + 1L
                    val shiftId = scopedDocId("SHF", branchId, dateKey, nextSeq)
                    val shiftRef = db.collection("shifts").document(shiftId)

                    tx.set(counterRef, mapOf("count" to nextSeq, "seq" to nextSeq, "updatedAt" to now), SetOptions.merge())
                    tx.set(
                        shiftRef,
                        mapOf(
                            "id" to shiftId,
                            "clientId" to clientId,
                            "branchId" to branchId,
                            "branchName" to branchName,
                            "businessDate" to activeBusinessDate,
                            "userId" to userId.ifBlank { uname },
                            "cashierUsername" to uname,
                            "cashierName" to resolvedCashierName,
                            "openedAt" to now,
                            "closedAt" to "",
                            "openingCash" to openingCash,
                            "expectedCash" to openingCash,
                            "actualCash" to 0.0,
                            "cashDifference" to 0.0,
                            "totalSales" to 0.0,
                            "cashSales" to 0.0,
                            "nonCashSales" to 0.0,
                            "transactionCount" to 0,
                            "status" to "OPEN",
                            "notes" to notes.trim(),
                            "createdAt" to now,
                            "updatedAt" to now,
                            "isDeleted" to "FALSE"
                        )
                    )
                    Shift(
                        id = shiftId,
                        clientId = clientId,
                        branchId = branchId,
                        branchName = branchName,
                        businessDate = activeBusinessDate,
                        userId = userId.ifBlank { uname },
                        cashierName = resolvedCashierName,
                        status = "OPEN",
                        openingCash = openingCash,
                        expectedCash = openingCash,
                        openedAt = now,
                        notes = notes.trim()
                    )
                }.await()
                localStore.saveActiveShift(created)
                return created to false
            } catch (t: Throwable) {
                val mapped = mapFirestoreException(t)
                if (!mapped.isNetworkError) throw mapped
            }
        }

        val offlineShiftId = scopedOfflineId("SHF", branchId, dateKey, clientId)
        val data = mapOf(
            "id" to offlineShiftId,
            "clientId" to clientId,
            "branchId" to branchId,
            "branchName" to branchName,
            "businessDate" to activeBusinessDate,
            "userId" to userId.ifBlank { uname },
            "cashierUsername" to uname,
            "cashierName" to resolvedCashierName,
            "openedAt" to now,
            "closedAt" to "",
            "openingCash" to openingCash,
            "expectedCash" to openingCash,
            "actualCash" to 0.0,
            "cashDifference" to 0.0,
            "totalSales" to 0.0,
            "cashSales" to 0.0,
            "nonCashSales" to 0.0,
            "transactionCount" to 0,
            "status" to "OPEN",
            "notes" to notes.trim(),
            "createdAt" to now,
            "updatedAt" to now,
            "isDeleted" to "FALSE"
        )
        db.collection("shifts").document(offlineShiftId).set(data)
        val offlineShift = Shift(
            id = offlineShiftId,
            clientId = clientId,
            branchId = branchId,
            branchName = branchName,
            businessDate = activeBusinessDate,
            userId = userId.ifBlank { uname },
            cashierName = resolvedCashierName,
            status = "OPEN",
            openingCash = openingCash,
            expectedCash = openingCash,
            openedAt = now,
            notes = notes.trim()
        )
        localStore.saveActiveShift(offlineShift)
        return offlineShift to true
    }

    suspend fun closeShift(
        shift: Shift,
        actualCash: Double,
        notes: String,
        isOnline: Boolean
    ): Pair<Shift, Boolean> {
        if (actualCash < 0.0) {
            throw ApiException("Kas aktual tidak boleh negatif.", code = "VALIDATION")
        }
        val docRef = db.collection("shifts").document(shift.id)
        val docSnap = runCatching { docRef.getSmart(isOnline) }.getOrNull()
        val remoteShift = if (docSnap != null && docSnap.exists() && !docSnap.isSoftDeleted()) {
            FirestoreMappers.toShift(docSnap)
        } else shift

        if (remoteShift.status.equals("CLOSED", ignoreCase = true)) {
            throw ApiException("Shift ini sudah berstatus CLOSED.", code = "VALIDATION")
        }

        val txs = loadTransactionsForShifts(listOf(remoteShift), isOnline)
        var txCount = 0
        var cashSales = 0.0
        var nonCashSales = 0.0
        var totalSales = 0.0
        txs.forEach { t ->
            if (!isTransactionInShift(t, remoteShift)) return@forEach
            txCount++
            totalSales += t.grandTotal
            if (t.paymentMethod.equals("TUNAI", ignoreCase = true)) {
                cashSales += t.grandTotal
            } else {
                nonCashSales += t.grandTotal
            }
        }
        if (txCount == 0 && remoteShift.transactionCount > 0) {
            txCount = remoteShift.transactionCount
            cashSales = remoteShift.cashSales
            nonCashSales = remoteShift.nonCashSales
            totalSales = remoteShift.totalSales
        }

        val expectedCash = remoteShift.openingCash + cashSales
        val cashDiff = actualCash - expectedCash
        val now = FormatUtils.nowJakartaTimestamp()
        val resolvedNotes = notes.trim().ifBlank { remoteShift.notes }

        val updates = mapOf(
            "closedAt" to now,
            "expectedCash" to expectedCash,
            "actualCash" to actualCash,
            "cashDifference" to cashDiff,
            "totalSales" to totalSales,
            "cashSales" to cashSales,
            "nonCashSales" to nonCashSales,
            "transactionCount" to txCount,
            "status" to "CLOSED",
            "notes" to resolvedNotes,
            "updatedAt" to now
        )
        val task = docRef.set(updates, SetOptions.merge())
        var pendingOffline = !isOnline
        if (isOnline) {
            val done = withTimeoutOrNull(8000L) { task.await() }
            if (done == null) pendingOffline = true
        }
        localStore.saveActiveShift(null)

        val closedShift = remoteShift.copy(
            status = "CLOSED",
            closedAt = now,
            expectedCash = expectedCash,
            actualCash = actualCash,
            cashDifference = cashDiff,
            totalSales = totalSales,
            cashSales = cashSales,
            nonCashSales = nonCashSales,
            transactionCount = txCount,
            notes = resolvedNotes
        )
        return closedShift to pendingOffline
    }

    suspend fun getShifts(
        limit: Int = 20,
        offset: Int = 0,
        branchFilterId: String = activeBranchId(),
        isOnline: Boolean = true
    ): PagedResult<Shift> {
        val isAdmin = isCurrentAdmin()
        val uname = currentUsername()
        val effectiveBranch = resolveEffectiveBranchFilter(branchFilterId)
        val query: Query = if (isAdmin) {
            db.collection("shifts")
        } else {
            db.collection("shifts").whereEqualTo("cashierUsername", uname)
        }
        val docs = query.getSmart(isOnline).documents
        val filtered = docs
            .filterNot { it.isSoftDeleted() }
            .map(FirestoreMappers::toShift)
            .filter { matchesBranchFilter(it.branchId, effectiveBranch) }
            .sortedWith(compareByDescending<Shift> { it.openedAt }.thenByDescending { it.id })

        val safeOffset = offset.coerceAtLeast(0)
        val pagedRaw = if (safeOffset >= filtered.size) {
            emptyList()
        } else {
            filtered.subList(safeOffset, (safeOffset + limit).coerceAtMost(filtered.size))
        }

        val txs = if (pagedRaw.isNotEmpty()) loadTransactionsForShifts(pagedRaw, isOnline) else emptyList()
        val enriched = pagedRaw.map { enrichShiftWithSales(it, txs) }

        if (offset == 0 && !effectiveBranch.equals("ALL", ignoreCase = true)) {
            localStore.saveCachedShifts(enriched, effectiveBranch)
        }
        return PagedResult(
            items = enriched,
            total = filtered.size,
            hasMore = safeOffset + enriched.size < filtered.size
        )
    }

    private suspend fun loadTransactionsForShifts(shifts: List<Shift>, isOnline: Boolean): List<Transaction> {
        val ids = buildSet {
            shifts.forEach { s ->
                if (s.id.isNotBlank()) add(s.id)
                s.clientId?.takeIf { it.isNotBlank() }?.let { cid ->
                    add(cid)
                    add("SHIFT-$cid")
                }
            }
        }.toList()
        if (ids.isEmpty()) return emptyList()

        val resultMap = linkedMapOf<String, Transaction>()
        ids.chunked(10).forEach { chunk ->
            val snap = db.collection("transactions")
                .whereIn("shiftId", chunk)
                .getSmart(isOnline)
            snap.documents
                .filterNot { it.isSoftDeleted() }
                .map(FirestoreMappers::toTransaction)
                .forEach { resultMap[it.id] = it }
        }
        return resultMap.values.toList()
    }

    private fun isTransactionInShift(t: Transaction, shift: Shift): Boolean {
        if (!t.status.equals("COMPLETED", ignoreCase = true)) return false
        val txShiftId = t.shiftId.trim()
        val sId = shift.id.trim()
        val sClientId = shift.clientId.orEmpty().trim()
        val matchesId = (txShiftId.isNotBlank() && sId.isNotBlank() && txShiftId == sId) ||
            (txShiftId.isNotBlank() && sClientId.isNotBlank() &&
                (txShiftId == sClientId || txShiftId == "SHIFT-$sClientId"))
        if (!matchesId) return false
        if (shift.openedAt.isNotBlank() && t.createdAt.isNotBlank() && txShiftId == sId && t.createdAt < shift.openedAt) {
            return false
        }
        return true
    }

    private fun enrichShiftWithSales(shift: Shift, txs: List<Transaction>): Shift {
        var txCount = 0
        var totalSales = 0.0
        var cashSales = 0.0
        var nonCashSales = 0.0
        txs.forEach { t ->
            if (!isTransactionInShift(t, shift)) return@forEach
            txCount++
            totalSales += t.grandTotal
            if (t.paymentMethod.equals("TUNAI", ignoreCase = true)) {
                cashSales += t.grandTotal
            } else {
                nonCashSales += t.grandTotal
            }
        }
        if (txCount == 0 && shift.transactionCount > 0) {
            return shift
        }
        val useComputedTotals = shift.status.equals("OPEN", ignoreCase = true) ||
            (txCount > 0 && shift.totalSales == 0.0)
        val resolvedTotal = if (useComputedTotals) totalSales else shift.totalSales
        val resolvedExpected = if (useComputedTotals) shift.openingCash + cashSales else shift.expectedCash
        return shift.copy(
            transactionCount = txCount,
            cashSales = cashSales,
            nonCashSales = nonCashSales,
            totalSales = resolvedTotal,
            expectedCash = resolvedExpected
        )
    }

    // ==================== TRANSACTIONS ====================

    suspend fun createTransaction(
        shiftId: String,
        customerId: String,
        customerName: String,
        cartItems: List<CartItem>,
        discountAmount: Double,
        redeemPoints: Int = 0,
        redeemDiscountAmount: Double = 0.0,
        redeemPointValue: Double = 100.0,
        taxAmount: Double,
        paymentMethod: String,
        amountPaid: Double,
        notes: String,
        cashierId: String,
        cashierName: String,
        isOnline: Boolean
    ): CreateTxResult {
        if (isCurrentCashierBlocked()) {
            throw ApiException("Akun Owner dan Admin DC tidak diizinkan melakukan transaksi penjualan kasir.", code = "FORBIDDEN")
        }
        if (cartItems.isEmpty()) {
            throw ApiException("Keranjang transaksi masih kosong.", code = "VALIDATION")
        }
        if (cartItems.any { it.qty <= 0 }) {
            throw ApiException("Jumlah (qty) setiap produk harus lebih dari 0.", code = "VALIDATION")
        }
        val cleanPaymentMethod = paymentMethod.trim().uppercase()
        if (cleanPaymentMethod !in setOf("TUNAI", "QRIS", "TRANSFER", "DEBIT")) {
            throw ApiException("Metode pembayaran tidak valid.", code = "VALIDATION")
        }
        if (redeemPoints > 0 && customerId.isBlank()) {
            throw ApiException("Redeem poin hanya berlaku untuk pelanggan terdaftar.", code = "VALIDATION")
        }

        val clientId = FormatUtils.generateClientId()
        val now = FormatUtils.nowJakartaTimestamp()
        val cashierUsername = currentUsername()
        val resolvedCashierName = cashierName.ifBlank { cashierUsername }
        val cleanNotes = notes.trim()
        val branch = activeBranch()
        val branchId = activeBranchId()
        val branchName = activeBranchName()
        val activeDay = requireActiveOpenStoreDay(branchId, isOnline)
        val activeBusinessDate = activeDay.businessDate
        val dateKey = businessDateKey(activeBusinessDate)
        val trxDate = FormatUtils.apiDateToDisplay(activeBusinessDate).ifBlank { FormatUtils.todayJakartaBusinessDate() }
        val clusterId = branch?.clusterId?.trim().orEmpty()
        val cachedCluster = localStore.getCachedPriceClusters().firstOrNull { it.id == clusterId && it.isActive }

        // Aggregate requested base qty per productId (handles multi-unit conversions)
        val requestedQtyMap = linkedMapOf<String, Int>()
        cartItems.forEach { item ->
            requestedQtyMap[item.product.id] = (requestedQtyMap[item.product.id] ?: 0) + item.baseQty
        }

        if (isOnline) {
            try {
                val settingsRef = db.collection("store_settings").document("SET-DEFAULT")
                val storeDayRef = db.collection("store_days").document(storeDayDocId(branchId, activeBusinessDate))
                val productRefs = requestedQtyMap.keys.associateWith { pid ->
                    db.collection("products").document(pid)
                }
                val branchStockDocIds = if (branchId.isNotBlank()) {
                    requestedQtyMap.keys.associateWith { pid -> branchStockDocId(branchId, pid) }
                } else emptyMap()
                val branchStockRefs = branchStockDocIds.mapValues { (_, docId) ->
                    db.collection("branch_stocks").document(docId)
                }
                val clusterRef = clusterId.takeIf { it.isNotBlank() }?.let { cid ->
                    db.collection("price_clusters").document(cid)
                }
                val customerRef = customerId.takeIf { it.isNotBlank() }?.let {
                    db.collection("customers").document(it)
                }

                // 1. PARALLEL PRE-READS (Opsi A: ~2-3 concurrent RPCs instead of 2*N sequential tx.get)
                val (storeDaySnap, settingsSnap, productSnaps, branchStockSnapsByDocId, clusterSnap, customerSnap) = coroutineScope {
                    val sdDeferred = async { storeDayRef.getSmart(true) }
                    val setDeferred = async { settingsRef.getSmart(true) }
                    val prodDeferred = async { fetchDocumentsByIdsParallel("products", requestedQtyMap.keys, isOnline = true) }
                    val bsDeferred = async {
                        if (branchStockDocIds.isNotEmpty()) {
                            fetchDocumentsByIdsParallel("branch_stocks", branchStockDocIds.values, isOnline = true)
                        } else emptyMap()
                    }
                    val clDeferred = async { clusterRef?.getSmart(true) }
                    val custDeferred = async { customerRef?.getSmart(true) }
                    CheckoutPreReads(
                        storeDay = sdDeferred.await(),
                        settings = setDeferred.await(),
                        products = prodDeferred.await(),
                        branchStocks = bsDeferred.await(),
                        cluster = clDeferred.await(),
                        customer = custDeferred.await()
                    )
                }

                if (storeDaySnap.exists() && !storeDaySnap.isSoftDeleted()) {
                    val sd = FirestoreMappers.toStoreDay(storeDaySnap)
                    if (sd.isLocked) {
                        throw ApiException(
                            "Hari bisnis ${FormatUtils.apiDateToDisplay(activeBusinessDate)} sudah ditutup (EOD Lock). Jalankan SOD baru untuk transaksi.",
                            code = "EOD_LOCKED"
                        )
                    }
                }

                val txCluster = if (clusterSnap != null && clusterSnap.exists() && !clusterSnap.isSoftDeleted()) {
                    FirestoreMappers.toPriceCluster(clusterSnap).takeIf { it.isActive }
                } else cachedCluster

                // 2. VALIDATE STOCK & CUSTOMER POINTS
                val productsMap = mutableMapOf<String, Product>()
                requestedQtyMap.forEach { (pid, reqQty) ->
                    val pSnap = productSnaps[pid]
                    if (pSnap == null || !pSnap.exists() || pSnap.isSoftDeleted()) {
                        throw ApiException("Produk dengan ID $pid tidak ditemukan.", code = "VALIDATION")
                    }
                    val masterProd = FirestoreMappers.toProduct(pSnap)
                    val bsDocId = branchStockDocIds[pid]
                    val bsSnap = bsDocId?.let { branchStockSnapsByDocId[it] }
                    val branchStock = if (bsSnap != null && bsSnap.exists() && !bsSnap.isSoftDeleted()) {
                        FirestoreMappers.toBranchStock(bsSnap)
                    } else null
                    val prod = applyBranchStockAndCluster(masterProd, branchId, branchStock, txCluster)
                    val reservedLock = (branchStock?.reservedQty ?: 0).coerceAtLeast(0)
                    val availableStock = (prod.stock - reservedLock).coerceAtLeast(0)
                    if (availableStock < reqQty) {
                        val detail = if (reservedLock > 0) {
                            "tersedia: $availableStock (fisik ${prod.stock}, terkunci transfer IN_TRANSIT: $reservedLock)"
                        } else {
                            "tersedia: ${prod.stock}"
                        }
                        throw ApiException(
                            "Stok produk \"${prod.name}\" tidak mencukupi ($detail).",
                            code = "VALIDATION"
                        )
                    }
                    productsMap[pid] = prod
                }

                val targetCustomer = if (customerRef != null) {
                    if (customerSnap == null || !customerSnap.exists() || customerSnap.isSoftDeleted()) {
                        throw ApiException("Pelanggan dengan ID $customerId tidak ditemukan.", code = "VALIDATION")
                    }
                    val cust = FirestoreMappers.toCustomer(customerSnap)
                    if (redeemPoints > 0 && cust.loyaltyPoints < redeemPoints) {
                        throw ApiException(
                            "Poin pelanggan tidak mencukupi (tersedia: ${cust.loyaltyPoints} poin).",
                            code = "VALIDATION"
                        )
                    }
                    cust
                } else null

                val storeSettings = if (settingsSnap.exists() && !settingsSnap.isSoftDeleted()) {
                    FirestoreMappers.toStoreSettings(settingsSnap, localStore.getRedeemPointValue())
                } else {
                    localStore.getStoreSettings()
                }

                // 3. COMPUTE TOTALS, TIME+UNIQUE IDS, STOCK LOGS & POINTS (no `_counters` contention)
                val trxId = fastTimeUniqueDocId("TRX", branchId, dateKey, clientId)

                var subtotal = 0.0
                var totalCost = 0.0
                val normalizedItems = mutableListOf<TransactionItem>()
                val stockLogWrites = mutableListOf<Pair<DocumentReference, Map<String, Any>>>()

                cartItems.forEachIndexed { idx, cartItem ->
                    val prod = productsMap[cartItem.product.id]!!
                    val qty = cartItem.qty
                    val factor = cartItem.resolvedConversionFactor
                    val baseQty = qty * factor
                    val unitName = cartItem.resolvedUnitName
                    val unitSellPrice = when {
                        factor == 1 && cartItem.customUnitSellPrice == null ->
                            prod.effectiveBaseUnitPrice(qty).takeIf { it >= 0.0 } ?: cartItem.effectiveUnitPrice
                        cartItem.customUnitSellPrice != null && cartItem.customUnitSellPrice > 0.0 ->
                            cartItem.customUnitSellPrice
                        else ->
                            prod.additionalUnits
                                .firstOrNull { it.unitName.equals(unitName, ignoreCase = true) && it.conversionFactor == factor }
                                ?.sellPrice?.takeIf { it > 0.0 }
                                ?: (prod.sellPrice * factor)
                    }
                    val unitCostPrice = prod.costPrice
                    val lineSub = unitSellPrice * qty
                    subtotal += lineSub
                    totalCost += unitCostPrice * baseQty

                    val stockBefore = prod.stock
                    val stockAfter = stockBefore - baseQty
                    productsMap[prod.id] = prod.copy(stock = stockAfter)

                    normalizedItems.add(
                        TransactionItem(
                            productId = prod.id,
                            sku = prod.sku,
                            productName = prod.name,
                            unit = unitName,
                            qty = qty,
                            price = unitSellPrice,
                            costPrice = unitCostPrice,
                            subtotal = lineSub,
                            conversionFactor = factor,
                            baseQty = baseQty
                        )
                    )

                    val stkId = fastTimeUniqueDocId("STK", branchId, dateKey, clientId, (idx + 1).toString().padStart(2, '0'))
                    val saleNote = if (factor > 1) {
                        "Penjualan $trxId ($qty $unitName = $baseQty ${prod.unit})"
                    } else {
                        "Penjualan $trxId"
                    }
                    stockLogWrites.add(
                        db.collection("stock_logs").document(stkId) to mapOf(
                            "id" to stkId,
                            "clientId" to "$clientId-${prod.id}-${idx + 1}",
                            "branchId" to branchId,
                            "branchName" to branchName,
                            "businessDate" to activeBusinessDate,
                            "productId" to prod.id,
                            "productName" to prod.name,
                            "sku" to prod.sku,
                            "type" to "SALE",
                            "qtyChange" to -baseQty,
                            "stockBefore" to stockBefore,
                            "stockAfter" to stockAfter,
                            "referenceId" to trxId,
                            "notes" to saleNote,
                            "createdBy" to cashierUsername,
                            "createdAt" to now,
                            "updatedAt" to now,
                            "isDeleted" to "FALSE",
                            "_dk" to dateKey
                        )
                    )
                }

                val combinedDiscount = discountAmount + redeemDiscountAmount
                val grandTotal = (subtotal - combinedDiscount + taxAmount).coerceAtLeast(0.0)
                if (cleanPaymentMethod == "TUNAI" && amountPaid < grandTotal) {
                    throw ApiException("Jumlah bayar tunai kurang dari total transaksi.", code = "VALIDATION")
                }
                val changeAmount = if (cleanPaymentMethod == "TUNAI") {
                    (amountPaid - grandTotal).coerceAtLeast(0.0)
                } else 0.0

                val pointsPerAmount = storeSettings.pointsPerAmount
                val pointsBefore = targetCustomer?.loyaltyPoints ?: 0
                val earnedPoints = if (targetCustomer != null && pointsPerAmount > 0.0) {
                    floor(grandTotal / pointsPerAmount).toInt().coerceAtLeast(0)
                } else 0
                val pointsAfter = if (targetCustomer != null) {
                    (pointsBefore - redeemPoints).coerceAtLeast(0) + earnedPoints
                } else 0
                val hasPointSnap = targetCustomer != null

                val resolvedCustomerName = targetCustomer?.name ?: customerName
                val itemsJson = FirestoreMappers.encodeItemsToJson(normalizedItems)

                val trxData = mapOf(
                    "id" to trxId,
                    "clientId" to clientId,
                    "branchId" to branchId,
                    "branchName" to branchName,
                    "businessDate" to activeBusinessDate,
                    "invoiceNumber" to trxId,
                    "trxDate" to trxDate,
                    "shiftId" to shiftId,
                    "cashierId" to cashierId.ifBlank { cashierUsername },
                    "cashierUsername" to cashierUsername,
                    "cashierName" to resolvedCashierName,
                    "customerId" to customerId,
                    "customerName" to resolvedCustomerName,
                    "itemsJson" to itemsJson,
                    "subtotal" to subtotal,
                    "discountAmount" to combinedDiscount,
                    "manualDiscountAmount" to discountAmount,
                    "redeemPoints" to if (hasPointSnap) redeemPoints else 0,
                    "redeemDiscountAmount" to if (hasPointSnap) redeemDiscountAmount else 0.0,
                    "pointValue" to redeemPointValue,
                    "pointsBefore" to pointsBefore,
                    "pointsEarned" to earnedPoints,
                    "pointsAfter" to pointsAfter,
                    "hasPointSnapshot" to FirestoreMappers.boolToFlag(hasPointSnap),
                    "taxAmount" to taxAmount,
                    "grandTotal" to grandTotal,
                    "totalCost" to totalCost,
                    "paymentMethod" to cleanPaymentMethod,
                    "amountPaid" to amountPaid,
                    "changeAmount" to changeAmount,
                    "status" to "COMPLETED",
                    "voidReason" to "",
                    "notes" to cleanNotes,
                    "createdAt" to now,
                    "updatedAt" to now,
                    "isDeleted" to "FALSE",
                    "_dk" to dateKey
                )

                // 4. SINGLE ATOMIC WRITEBATCH WITH SERVER-SIDE FieldValue.increment (safe for concurrent cashiers)
                val ops = mutableListOf<(WriteBatch) -> Unit>()
                requestedQtyMap.forEach { (pid, reqQty) ->
                    val targetRef = if (branchId.isNotBlank()) branchStockRefs[pid]!! else productRefs[pid]!!
                    ops.add { b ->
                        b.update(
                            targetRef,
                            mapOf(
                                "stock" to FieldValue.increment(-reqQty.toLong()),
                                "updatedAt" to now
                            )
                        )
                    }
                }
                stockLogWrites.forEach { (ref, data) ->
                    ops.add { b -> b.set(ref, data) }
                }
                val updatedCustomer = if (targetCustomer != null && customerRef != null) {
                    val pointsDelta = (earnedPoints - redeemPoints).toLong()
                    val nextSpent = targetCustomer.totalSpent + grandTotal
                    val nextTxCount = targetCustomer.transactionCount + 1
                    ops.add { b ->
                        b.update(
                            customerRef,
                            mapOf(
                                "points" to FieldValue.increment(pointsDelta),
                                "totalSpent" to FieldValue.increment(grandTotal),
                                "transactionCount" to FieldValue.increment(1L),
                                "updatedAt" to now
                            )
                        )
                    }
                    targetCustomer.copy(
                        loyaltyPoints = pointsAfter,
                        totalSpent = nextSpent,
                        transactionCount = nextTxCount
                    )
                } else null

                val trxDocRef = db.collection("transactions").document(trxId)
                ops.add { b -> b.set(trxDocRef, trxData) }

                commitBatchOperations(ops)

                val createdTx = Transaction(
                    id = trxId,
                    clientId = clientId,
                    branchId = branchId,
                    branchName = branchName,
                    businessDate = activeBusinessDate,
                    invoiceNumber = trxId,
                    shiftId = shiftId,
                    cashierId = cashierId.ifBlank { cashierUsername },
                    cashierName = resolvedCashierName,
                    customerId = customerId,
                    customerName = resolvedCustomerName,
                    items = normalizedItems,
                    subtotal = subtotal,
                    discountAmount = discountAmount,
                    taxAmount = taxAmount,
                    grandTotal = grandTotal,
                    paymentMethod = cleanPaymentMethod,
                    amountPaid = amountPaid,
                    changeAmount = changeAmount,
                    status = "COMPLETED",
                    notes = cleanNotes,
                    createdAt = now,
                    isPendingSync = false,
                    customerPointsBefore = if (hasPointSnap) pointsBefore else null,
                    customerPointsRedeemed = if (hasPointSnap) redeemPoints else null,
                    redeemDiscountAmount = if (hasPointSnap) redeemDiscountAmount else 0.0,
                    customerPointsEarned = if (hasPointSnap) earnedPoints else null,
                    customerPointsAfter = if (hasPointSnap) pointsAfter else null
                )

                return CreateTxResult(
                    transaction = createdTx,
                    updatedProducts = productsMap.values.toList(),
                    updatedCustomer = updatedCustomer,
                    queuedOffline = false
                )
            } catch (t: Throwable) {
                val mapped = mapFirestoreException(t)
                if (!mapped.isNetworkError) throw mapped
                // Network lost -> fall through to offline WriteBatch persistence
            }
        }

        // OFFLINE PATH: Firestore PersistentCacheSettings WriteBatch (auto-syncs when online)
        return createTransactionOfflineBatch(
            clientId = clientId,
            dateKey = dateKey,
            trxDate = trxDate,
            now = now,
            branchId = branchId,
            branchName = branchName,
            businessDate = activeBusinessDate,
            shiftId = shiftId,
            customerId = customerId,
            customerName = customerName,
            cartItems = cartItems,
            requestedQtyMap = requestedQtyMap,
            discountAmount = discountAmount,
            redeemPoints = redeemPoints,
            redeemDiscountAmount = redeemDiscountAmount,
            redeemPointValue = redeemPointValue,
            taxAmount = taxAmount,
            cleanPaymentMethod = cleanPaymentMethod,
            amountPaid = amountPaid,
            cleanNotes = cleanNotes,
            cashierId = cashierId,
            cashierUsername = cashierUsername,
            resolvedCashierName = resolvedCashierName
        )
    }

    private suspend fun createTransactionOfflineBatch(
        clientId: String,
        dateKey: String,
        trxDate: String,
        now: String,
        branchId: String,
        branchName: String,
        businessDate: String,
        shiftId: String,
        customerId: String,
        customerName: String,
        cartItems: List<CartItem>,
        requestedQtyMap: Map<String, Int>,
        discountAmount: Double,
        redeemPoints: Int,
        redeemDiscountAmount: Double,
        redeemPointValue: Double,
        taxAmount: Double,
        cleanPaymentMethod: String,
        amountPaid: Double,
        cleanNotes: String,
        cashierId: String,
        cashierUsername: String,
        resolvedCashierName: String
    ): CreateTxResult {
        val cachedProductsById = localStore.getCachedProducts().associateBy { it.id }
        val branchClusterId = activeBranch()?.clusterId?.trim().orEmpty()
        val offlineCluster = if (branchClusterId.isNotBlank()) {
            val clusterSnap = runCatching {
                db.collection("price_clusters").document(branchClusterId).get(Source.CACHE).await()
            }.getOrNull()
            if (clusterSnap != null && clusterSnap.exists() && !clusterSnap.isSoftDeleted()) {
                FirestoreMappers.toPriceCluster(clusterSnap).takeIf { it.isActive }
            } else {
                localStore.getCachedPriceClusters().firstOrNull { it.id == branchClusterId && it.isActive }
            }
        } else null

        val productsMap = mutableMapOf<String, Product>()
        for ((pid, reqQty) in requestedQtyMap) {
            val cacheSnap = runCatching { db.collection("products").document(pid).get(Source.CACHE).await() }.getOrNull()
            val prod = if (cacheSnap != null && cacheSnap.exists()) {
                val masterProd = FirestoreMappers.toProduct(cacheSnap)
                if (branchId.isNotBlank()) {
                    val bsDocId = branchStockDocId(branchId, pid)
                    val bsCacheSnap = runCatching {
                        db.collection("branch_stocks").document(bsDocId).get(Source.CACHE).await()
                    }.getOrNull()
                    if (bsCacheSnap != null && bsCacheSnap.exists() && !bsCacheSnap.isSoftDeleted()) {
                        val bs = FirestoreMappers.toBranchStock(bsCacheSnap)
                        applyBranchStockAndCluster(masterProd, branchId, bs, offlineCluster)
                    } else if (bsCacheSnap != null && !bsCacheSnap.exists()) {
                        applyBranchStockAndCluster(masterProd, branchId, null, offlineCluster)
                    } else {
                        val cachedProd = cachedProductsById[pid] ?: cartItems.firstOrNull { it.product.id == pid }?.product
                        if (cachedProd != null) {
                            masterProd.copy(
                                stock = cachedProd.stock,
                                minStock = cachedProd.minStock,
                                sellPrice = cachedProd.sellPrice,
                                additionalUnits = cachedProd.additionalUnits,
                                wholesaleTiers = cachedProd.wholesaleTiers,
                                masterSellPrice = cachedProd.masterSellPrice,
                                masterAdditionalUnits = cachedProd.masterAdditionalUnits,
                                masterWholesaleTiers = cachedProd.masterWholesaleTiers,
                                appliedClusterId = cachedProd.appliedClusterId,
                                appliedClusterName = cachedProd.appliedClusterName,
                                appliedMarginPercent = cachedProd.appliedMarginPercent
                            )
                        } else {
                            applyBranchStockAndCluster(masterProd, branchId, null, offlineCluster)
                        }
                    }
                } else {
                    masterProd
                }
            } else {
                cachedProductsById[pid] ?: cartItems.firstOrNull { it.product.id == pid }?.product
            }
            if (prod == null) {
                throw ApiException("Produk tidak ditemukan di data offline.", code = "VALIDATION")
            }
            if (prod.stock < reqQty) {
                throw ApiException("Stok produk \"${prod.name}\" tidak mencukupi (tersedia: ${prod.stock}).", code = "VALIDATION")
            }
            productsMap[pid] = prod
        }

        val targetCustomer = if (customerId.isNotBlank()) {
            val cacheSnap = runCatching { db.collection("customers").document(customerId).get(Source.CACHE).await() }.getOrNull()
            val cust = if (cacheSnap != null && cacheSnap.exists()) {
                FirestoreMappers.toCustomer(cacheSnap)
            } else {
                localStore.getCachedCustomers().firstOrNull { it.id == customerId }
            }
            if (cust != null && redeemPoints > 0 && cust.loyaltyPoints < redeemPoints) {
                throw ApiException("Poin pelanggan tidak mencukupi (tersedia: ${cust.loyaltyPoints} poin).", code = "VALIDATION")
            }
            cust
        } else null

        val trxId = scopedOfflineId("TRX", branchId, dateKey, clientId)
        val batch = db.batch()

        var subtotal = 0.0
        var totalCost = 0.0
        val normalizedItems = mutableListOf<TransactionItem>()

        cartItems.forEachIndexed { idx, cartItem ->
            val prod = productsMap[cartItem.product.id]!!
            val qty = cartItem.qty
            val factor = cartItem.resolvedConversionFactor
            val baseQty = qty * factor
            val unitName = cartItem.resolvedUnitName
            val unitSellPrice = when {
                factor == 1 && cartItem.customUnitSellPrice == null ->
                    prod.effectiveBaseUnitPrice(qty).takeIf { it >= 0.0 } ?: cartItem.effectiveUnitPrice
                cartItem.customUnitSellPrice != null && cartItem.customUnitSellPrice > 0.0 ->
                    cartItem.customUnitSellPrice
                else ->
                    prod.additionalUnits
                        .firstOrNull { it.unitName.equals(unitName, ignoreCase = true) && it.conversionFactor == factor }
                        ?.sellPrice?.takeIf { it > 0.0 }
                        ?: (prod.sellPrice * factor)
            }
            val unitCostPrice = prod.costPrice
            val lineSub = unitSellPrice * qty
            subtotal += lineSub
            totalCost += unitCostPrice * baseQty

            val stockBefore = prod.stock
            val stockAfter = stockBefore - baseQty
            productsMap[prod.id] = prod.copy(stock = stockAfter)

            normalizedItems.add(
                TransactionItem(
                    productId = prod.id,
                    sku = prod.sku,
                    productName = prod.name,
                    unit = unitName,
                    qty = qty,
                    price = unitSellPrice,
                    costPrice = unitCostPrice,
                    subtotal = lineSub,
                    conversionFactor = factor,
                    baseQty = baseQty
                )
            )

            val stkId = "${scopedOfflineId("STK", branchId, dateKey, clientId)}-${idx + 1}"
            val saleNote = if (factor > 1) {
                "Penjualan $trxId ($qty $unitName = $baseQty ${prod.unit})"
            } else {
                "Penjualan $trxId"
            }
            batch.set(
                db.collection("stock_logs").document(stkId),
                mapOf(
                    "id" to stkId,
                    "clientId" to "$clientId-${prod.id}",
                    "branchId" to branchId,
                    "branchName" to branchName,
                    "businessDate" to businessDate,
                    "productId" to prod.id,
                    "productName" to prod.name,
                    "sku" to prod.sku,
                    "type" to "SALE",
                    "qtyChange" to -baseQty,
                    "stockBefore" to stockBefore,
                    "stockAfter" to stockAfter,
                    "referenceId" to trxId,
                    "notes" to saleNote,
                    "createdBy" to cashierUsername,
                    "createdAt" to now,
                    "updatedAt" to now,
                    "isDeleted" to "FALSE",
                    "_dk" to dateKey
                )
            )
        }

        requestedQtyMap.forEach { (pid, reqQty) ->
            if (branchId.isNotBlank()) {
                batch.update(
                    db.collection("branch_stocks").document(branchStockDocId(branchId, pid)),
                    mapOf(
                        "stock" to FieldValue.increment(-reqQty.toLong()),
                        "updatedAt" to now
                    )
                )
            } else {
                batch.update(
                    db.collection("products").document(pid),
                    mapOf(
                        "stock" to FieldValue.increment(-reqQty.toLong()),
                        "updatedAt" to now
                    )
                )
            }
        }

        val combinedDiscount = discountAmount + redeemDiscountAmount
        val grandTotal = (subtotal - combinedDiscount + taxAmount).coerceAtLeast(0.0)
        if (cleanPaymentMethod == "TUNAI" && amountPaid < grandTotal) {
            throw ApiException("Jumlah bayar tunai kurang dari total transaksi.", code = "VALIDATION")
        }
        val changeAmount = if (cleanPaymentMethod == "TUNAI") (amountPaid - grandTotal).coerceAtLeast(0.0) else 0.0

        val perAmount = localStore.getStoreSettings().pointsPerAmount
        val pointsBefore = targetCustomer?.loyaltyPoints ?: 0
        val earnedPoints = if (targetCustomer != null && perAmount > 0.0) {
            floor(grandTotal / perAmount).toInt().coerceAtLeast(0)
        } else 0
        val pointsAfter = if (targetCustomer != null) {
            (pointsBefore - redeemPoints).coerceAtLeast(0) + earnedPoints
        } else 0
        val hasPointSnap = targetCustomer != null
        val resolvedCustomerName = targetCustomer?.name ?: customerName

        val updatedCustomer = if (targetCustomer != null) {
            val nextSpent = targetCustomer.totalSpent + grandTotal
            val nextTxCount = targetCustomer.transactionCount + 1
            val netPointDelta = (earnedPoints - redeemPoints).toLong()
            batch.update(
                db.collection("customers").document(targetCustomer.id),
                mapOf(
                    "points" to FieldValue.increment(netPointDelta),
                    "totalSpent" to FieldValue.increment(grandTotal),
                    "transactionCount" to FieldValue.increment(1L),
                    "updatedAt" to now
                )
            )
            targetCustomer.copy(
                loyaltyPoints = pointsAfter,
                totalSpent = nextSpent,
                transactionCount = nextTxCount
            )
        } else null

        batch.set(
            db.collection("transactions").document(trxId),
            mapOf(
                "id" to trxId,
                "clientId" to clientId,
                "branchId" to branchId,
                "branchName" to branchName,
                "businessDate" to businessDate,
                "invoiceNumber" to trxId,
                "trxDate" to trxDate,
                "shiftId" to shiftId,
                "cashierId" to cashierId.ifBlank { cashierUsername },
                "cashierUsername" to cashierUsername,
                "cashierName" to resolvedCashierName,
                "customerId" to customerId,
                "customerName" to resolvedCustomerName,
                "itemsJson" to FirestoreMappers.encodeItemsToJson(normalizedItems),
                "subtotal" to subtotal,
                "discountAmount" to combinedDiscount,
                "manualDiscountAmount" to discountAmount,
                "redeemPoints" to if (hasPointSnap) redeemPoints else 0,
                "redeemDiscountAmount" to if (hasPointSnap) redeemDiscountAmount else 0.0,
                "pointValue" to redeemPointValue,
                "pointsBefore" to pointsBefore,
                "pointsEarned" to earnedPoints,
                "pointsAfter" to pointsAfter,
                "hasPointSnapshot" to FirestoreMappers.boolToFlag(hasPointSnap),
                "taxAmount" to taxAmount,
                "grandTotal" to grandTotal,
                "totalCost" to totalCost,
                "paymentMethod" to cleanPaymentMethod,
                "amountPaid" to amountPaid,
                "changeAmount" to changeAmount,
                "status" to "COMPLETED",
                "voidReason" to "",
                "notes" to cleanNotes,
                "createdAt" to now,
                "updatedAt" to now,
                "isDeleted" to "FALSE",
                "_dk" to dateKey
            )
        )
        // Fire-and-forget into Firestore persistent cache queue
        batch.commit()

        val allCachedProducts = localStore.getCachedProducts().map { p -> productsMap[p.id] ?: p }
        localStore.saveCachedProducts(allCachedProducts)
        if (updatedCustomer != null) {
            localStore.saveCachedCustomers(
                localStore.getCachedCustomers().map { c -> if (c.id == updatedCustomer.id) updatedCustomer else c }
            )
        }

        val offlineTx = Transaction(
            id = trxId,
            clientId = clientId,
            branchId = branchId,
            branchName = branchName,
            businessDate = businessDate,
            invoiceNumber = trxId,
            shiftId = shiftId,
            cashierId = cashierId.ifBlank { cashierUsername },
            cashierName = resolvedCashierName,
            customerId = customerId,
            customerName = resolvedCustomerName,
            items = normalizedItems,
            subtotal = subtotal,
            discountAmount = discountAmount,
            taxAmount = taxAmount,
            grandTotal = grandTotal,
            paymentMethod = cleanPaymentMethod,
            amountPaid = amountPaid,
            changeAmount = changeAmount,
            status = "COMPLETED",
            notes = cleanNotes,
            createdAt = now,
            isPendingSync = true,
            customerPointsBefore = if (hasPointSnap) pointsBefore else null,
            customerPointsRedeemed = if (hasPointSnap) redeemPoints else null,
            redeemDiscountAmount = if (hasPointSnap) redeemDiscountAmount else 0.0,
            customerPointsEarned = if (hasPointSnap) earnedPoints else null,
            customerPointsAfter = if (hasPointSnap) pointsAfter else null
        )

        localStore.getActiveShift()?.let { active ->
            val cashDelta = if (cleanPaymentMethod == "TUNAI") grandTotal else 0.0
            val nonCashDelta = if (cleanPaymentMethod != "TUNAI") grandTotal else 0.0
            localStore.saveActiveShift(
                active.copy(
                    totalSales = active.totalSales + grandTotal,
                    cashSales = active.cashSales + cashDelta,
                    nonCashSales = active.nonCashSales + nonCashDelta,
                    expectedCash = active.expectedCash + cashDelta,
                    transactionCount = active.transactionCount + 1
                )
            )
        }

        return CreateTxResult(
            transaction = offlineTx,
            updatedProducts = productsMap.values.toList(),
            updatedCustomer = updatedCustomer,
            queuedOffline = true
        )
    }

    suspend fun getTransactions(
        limit: Int = 30,
        offset: Int = 0,
        keyword: String = "",
        status: String = "",
        dateFrom: String = "",
        dateTo: String = "",
        shiftId: String = "",
        shiftClientId: String = "",
        branchFilterId: String = activeBranchId(),
        isOnline: Boolean = true
    ): PagedResult<Transaction> {
        val effectiveBranch = resolveEffectiveBranchFilter(branchFilterId)
        val fromComp = FormatUtils.toComparableDateKey(dateFrom)
        val toComp = FormatUtils.toComparableDateKey(dateTo)
        val shiftValues = buildList {
            if (shiftId.isNotBlank()) add(shiftId)
            if (shiftClientId.isNotBlank()) {
                add(shiftClientId)
                add("SHIFT-$shiftClientId")
            }
        }.distinct()

        val query: Query = when {
            fromComp.isNotBlank() || toComp.isNotBlank() -> {
                var q: Query = db.collection("transactions")
                if (fromComp.isNotBlank()) q = q.whereGreaterThanOrEqualTo("_dk", fromComp)
                if (toComp.isNotBlank()) q = q.whereLessThanOrEqualTo("_dk", toComp)
                q
            }
            shiftValues.isNotEmpty() -> db.collection("transactions").whereIn("shiftId", shiftValues.take(10))
            else -> db.collection("transactions")
        }

        val docs = query.getSmart(isOnline).documents
        val kw = keyword.trim().lowercase()
        val st = status.trim().uppercase()

        val filtered = docs
            .filterNot { it.isSoftDeleted() }
            .map(FirestoreMappers::toTransaction)
            .filter { t ->
                val matchBranch = matchesBranchFilter(t.branchId, effectiveBranch)
                val matchStatus = st.isBlank() || t.status.equals(st, ignoreCase = true)
                val matchShift = if (shiftValues.isEmpty()) true else t.shiftId in shiftValues
                val tComp = FormatUtils.toComparableDateKey(t.businessDate.ifBlank { t.createdAt })
                val matchFrom = fromComp.isBlank() || tComp.isBlank() || tComp >= fromComp
                val matchTo = toComp.isBlank() || tComp.isBlank() || tComp <= toComp
                val matchKw = kw.isBlank() ||
                    t.id.lowercase().contains(kw) ||
                    t.invoiceNumber.lowercase().contains(kw) ||
                    t.customerName.lowercase().contains(kw) ||
                    t.cashierName.lowercase().contains(kw) ||
                    t.paymentMethod.lowercase().contains(kw) ||
                    t.notes.lowercase().contains(kw)
                matchBranch && matchStatus && matchShift && matchFrom && matchTo && matchKw
            }
            .sortedWith(compareByDescending<Transaction> { it.createdAt }.thenByDescending { it.id })

        if (offset == 0 && keyword.isBlank() && status.isBlank() &&
            dateFrom.isBlank() && dateTo.isBlank() && shiftId.isBlank() && shiftClientId.isBlank() &&
            !effectiveBranch.equals("ALL", ignoreCase = true)
        ) {
            localStore.saveCachedTransactions(filtered, effectiveBranch)
        }

        val safeOffset = offset.coerceAtLeast(0)
        val pagedItems = if (safeOffset >= filtered.size) {
            emptyList()
        } else {
            filtered.subList(safeOffset, (safeOffset + limit).coerceAtMost(filtered.size))
        }
        return PagedResult(
            items = pagedItems,
            total = filtered.size,
            hasMore = safeOffset + pagedItems.size < filtered.size
        )
    }

    suspend fun voidTransaction(id: String, voidReason: String, isOnline: Boolean = true): Transaction {
        requireAdmin()
        val cleanReason = voidReason.trim()
        if (cleanReason.isBlank() || cleanReason.length > 300) {
            throw ApiException("Alasan void wajib diisi (maksimal 300 karakter).", code = "VALIDATION")
        }
        if (!isOnline) {
            throw ApiException("Pembatalan transaksi (VOID) membutuhkan koneksi internet.", code = "OFFLINE", isNetworkError = true)
        }

        val now = FormatUtils.nowJakartaTimestamp()
        val actor = currentUsername()
        val fallbackBranchId = activeBranchId()
        val fallbackBranchName = activeBranchName()
        val preTrxSnap = runCatching { db.collection("transactions").document(id).getSmart(true) }.getOrNull()
        val preTrxBranchId = preTrxSnap?.data?.str("branchId").orEmpty().ifBlank { fallbackBranchId }
        val activeDayForVoid = requireActiveOpenStoreDay(preTrxBranchId, true)
        val voidBusinessDate = activeDayForVoid.businessDate
        val dateKey = businessDateKey(voidBusinessDate)

        try {
            return db.runTransaction { tx ->
                val trxRef = db.collection("transactions").document(id)
                val settingsRef = db.collection("store_settings").document("SET-DEFAULT")

                // Read transaction first so we know branch, product IDs, and customerId
                val trxSnap = tx.get(trxRef)
                if (!trxSnap.exists() || trxSnap.isSoftDeleted()) {
                    throw ApiException("Transaksi tidak ditemukan.", code = "VALIDATION")
                }
                val parsedTrx = FirestoreMappers.toTransaction(trxSnap)
                if (parsedTrx.status.equals("VOID", ignoreCase = true)) {
                    throw ApiException("Transaksi ini sudah dibatalkan (VOID).", code = "VALIDATION")
                }

                val targetBranchId = parsedTrx.branchId.ifBlank { fallbackBranchId }
                val targetBranchName = parsedTrx.branchName.ifBlank { fallbackBranchName }
                val trxBizDate = parsedTrx.businessDate.ifBlank { FormatUtils.toApiDateKey(parsedTrx.createdAt) }
                val storeDayRef = if (trxBizDate.isNotBlank()) {
                    db.collection("store_days").document(storeDayDocId(targetBranchId, trxBizDate))
                } else null
                val stkCounterRef = db.collection("_counters").document(scopedCounterDocId("STK", targetBranchId, dateKey))

                val productRefs = parsedTrx.items
                    .map { it.productId }
                    .filter { it.isNotBlank() }
                    .distinct()
                    .associateWith { pid -> db.collection("products").document(pid) }
                val branchStockRefs = if (targetBranchId.isNotBlank()) {
                    productRefs.keys.associateWith { pid ->
                        db.collection("branch_stocks").document(branchStockDocId(targetBranchId, pid))
                    }
                } else emptyMap()
                val customerRef = parsedTrx.customerId.takeIf { it.isNotBlank() }?.let {
                    db.collection("customers").document(it)
                }

                // Remaining reads BEFORE any writes
                val storeDaySnap = storeDayRef?.let { tx.get(it) }
                val parsedStoreDay = if (storeDaySnap != null && storeDaySnap.exists() && !storeDaySnap.isSoftDeleted()) {
                    FirestoreMappers.toStoreDay(storeDaySnap)
                } else null
                if (parsedStoreDay != null && parsedStoreDay.isLocked && !isCurrentOwner()) {
                    throw ApiException(
                        "Hari bisnis ${FormatUtils.apiDateToDisplay(trxBizDate)} sudah ditutup (EOD Lock). Pembatalan transaksi setelah EOD memerlukan otorisasi Owner.",
                        code = "EOD_LOCKED"
                    )
                }

                val stkCounterSnap = tx.get(stkCounterRef)
                val settingsSnap = tx.get(settingsRef)
                val prodSnaps = productRefs.mapValues { (_, ref) -> tx.get(ref) }
                val branchStockSnaps = branchStockRefs.mapValues { (_, ref) -> tx.get(ref) }
                val custSnap = customerRef?.let { tx.get(it) }

                val parsedBranchStocksMap = mutableMapOf<String, BranchStock?>()
                val productsMap = mutableMapOf<String, Product>()
                prodSnaps.forEach { (pid, pSnap) ->
                    if (pSnap.exists() && !pSnap.isSoftDeleted()) {
                        val masterProd = FirestoreMappers.toProduct(pSnap)
                        val bsSnap = branchStockSnaps[pid]
                        val bs = if (bsSnap != null && bsSnap.exists() && !bsSnap.isSoftDeleted()) {
                            FirestoreMappers.toBranchStock(bsSnap)
                        } else null
                        parsedBranchStocksMap[pid] = bs
                        productsMap[pid] = if (targetBranchId.isNotBlank()) {
                            masterProd.copy(
                                stock = bs?.stock ?: 0,
                                minStock = bs?.minStock ?: masterProd.minStock
                            )
                        } else masterProd
                    }
                }

                val baseStkSeq = readCounterSeq(stkCounterSnap)
                var stkCounterBump = 0L
                val voidLogWrites = mutableListOf<Pair<DocumentReference, Map<String, Any>>>()

                parsedTrx.items.forEach { item ->
                    val prod = productsMap[item.productId] ?: return@forEach
                    val restoreQty = item.resolvedBaseQty
                    if (restoreQty <= 0) return@forEach
                    val stockBefore = prod.stock
                    val stockAfter = stockBefore + restoreQty
                    productsMap[prod.id] = prod.copy(stock = stockAfter)

                    stkCounterBump++
                    val stkId = scopedDocId("STK", targetBranchId, dateKey, baseStkSeq + stkCounterBump)
                    voidLogWrites.add(
                        db.collection("stock_logs").document(stkId) to mapOf(
                            "id" to stkId,
                            "clientId" to "",
                            "branchId" to targetBranchId,
                            "branchName" to targetBranchName,
                            "businessDate" to voidBusinessDate,
                            "productId" to prod.id,
                            "productName" to prod.name,
                            "sku" to prod.sku,
                            "type" to "VOID",
                            "qtyChange" to restoreQty,
                            "stockBefore" to stockBefore,
                            "stockAfter" to stockAfter,
                            "referenceId" to parsedTrx.id,
                            "notes" to "Void transaksi ${parsedTrx.id}: $cleanReason",
                            "createdBy" to actor,
                            "createdAt" to now,
                            "updatedAt" to now,
                            "isDeleted" to "FALSE",
                            "_dk" to dateKey
                        )
                    )
                }

                // ALL WRITES AFTER READS
                if (stkCounterBump > 0L) {
                    tx.set(
                        stkCounterRef,
                        mapOf(
                            "count" to (baseStkSeq + stkCounterBump),
                            "seq" to (baseStkSeq + stkCounterBump),
                            "updatedAt" to now
                        ),
                        SetOptions.merge()
                    )
                }
                productsMap.forEach { (pid, updatedProd) ->
                    if (targetBranchId.isNotBlank()) {
                        val bsDocId = branchStockDocId(targetBranchId, pid)
                        val existingBs = parsedBranchStocksMap[pid]
                        tx.set(
                            branchStockRefs[pid]!!,
                            mapOf(
                                "id" to bsDocId,
                                "branchId" to targetBranchId,
                                "branchName" to targetBranchName,
                                "productId" to pid,
                                "stock" to updatedProd.stock,
                                "minStock" to updatedProd.minStock,
                                "displayMinCapacity" to (existingBs?.displayMinCapacity ?: 0),
                                "maxStockCapacity" to (existingBs?.maxStockCapacity ?: 0),
                                "pkmQty" to (existingBs?.pkmQty ?: 0),
                                "inTransitQty" to (existingBs?.inTransitQty ?: 0),
                                "isActiveAtBranch" to FirestoreMappers.boolToFlag(existingBs?.isActiveAtBranch ?: true),
                                "updatedAt" to now,
                                "isDeleted" to "FALSE"
                            ),
                            SetOptions.merge()
                        )
                    } else {
                        tx.update(productRefs[pid]!!, mapOf("stock" to updatedProd.stock, "updatedAt" to now))
                    }
                }
                voidLogWrites.forEach { (ref, data) ->
                    tx.set(ref, data)
                }

                if (customerRef != null && custSnap != null && custSnap.exists() && !custSnap.isSoftDeleted()) {
                    val customer = FirestoreMappers.toCustomer(custSnap)
                    val settings = if (settingsSnap.exists() && !settingsSnap.isSoftDeleted()) {
                        FirestoreMappers.toStoreSettings(settingsSnap, localStore.getRedeemPointValue())
                    } else {
                        localStore.getStoreSettings()
                    }
                    val earnedPts = parsedTrx.customerPointsEarned ?: if (settings.pointsPerAmount > 0.0) {
                        floor(parsedTrx.grandTotal / settings.pointsPerAmount).toInt().coerceAtLeast(0)
                    } else 0
                    val restoredRedeem = (parsedTrx.customerPointsRedeemed ?: 0).coerceAtLeast(0)
                    val nextPoints = (customer.loyaltyPoints - earnedPts + restoredRedeem).coerceAtLeast(0)
                    val nextSpent = (customer.totalSpent - parsedTrx.grandTotal).coerceAtLeast(0.0)
                    val nextTxCount = (customer.transactionCount - 1).coerceAtLeast(0)
                    tx.update(
                        customerRef,
                        mapOf(
                            "points" to nextPoints,
                            "totalSpent" to nextSpent,
                            "transactionCount" to nextTxCount,
                            "updatedAt" to now
                        )
                    )
                }

                tx.update(
                    trxRef,
                    mapOf(
                        "status" to "VOID",
                        "voidReason" to cleanReason,
                        "updatedAt" to now
                    )
                )

                if (parsedStoreDay != null && parsedStoreDay.isLocked && storeDayRef != null) {
                    val updatedAudit = parsedStoreDay.auditTrail + StoreDayAuditEntry(
                        timestamp = now,
                        actor = actor,
                        action = "VOID_AFTER_EOD",
                        notes = "Owner void nota ${parsedTrx.id} (${FormatUtils.formatRupiah(parsedTrx.grandTotal)}): $cleanReason"
                    )
                    tx.update(
                        storeDayRef,
                        mapOf(
                            "auditTrailJson" to FirestoreMappers.encodeAuditTrailToJson(updatedAudit),
                            "updatedAt" to now
                        )
                    )
                }

                parsedTrx.copy(status = "VOID", voidReason = cleanReason)
            }.await()
        } catch (t: Throwable) {
            throw mapFirestoreException(t)
        }
    }

    // ==================== EXPENSES ====================

    suspend fun getExpenses(
        limit: Int = 30,
        offset: Int = 0,
        keyword: String = "",
        dateFrom: String = "",
        dateTo: String = "",
        branchFilterId: String = activeBranchId(),
        isOnline: Boolean = true
    ): PagedResult<Expense> {
        val effectiveBranch = resolveEffectiveBranchFilter(branchFilterId)
        val fromComp = FormatUtils.toComparableDateKey(dateFrom)
        val toComp = FormatUtils.toComparableDateKey(dateTo)

        val query: Query = if (fromComp.isNotBlank() || toComp.isNotBlank()) {
            var q: Query = db.collection("expenses")
            if (fromComp.isNotBlank()) q = q.whereGreaterThanOrEqualTo("_dk", fromComp)
            if (toComp.isNotBlank()) q = q.whereLessThanOrEqualTo("_dk", toComp)
            q
        } else {
            db.collection("expenses")
        }

        val docs = query.getSmart(isOnline).documents
        val kw = keyword.trim().lowercase()

        val filtered = docs
            .filterNot { it.isSoftDeleted() }
            .map(FirestoreMappers::toExpense)
            .filter { exp ->
                val matchBranch = matchesBranchFilter(exp.branchId, effectiveBranch)
                val expComp = FormatUtils.toComparableDateKey(exp.expenseDate.ifBlank { exp.createdAt })
                val matchFrom = fromComp.isBlank() || expComp.isBlank() || expComp >= fromComp
                val matchTo = toComp.isBlank() || expComp.isBlank() || expComp <= toComp
                val matchKw = kw.isBlank() ||
                    exp.id.lowercase().contains(kw) ||
                    exp.category.lowercase().contains(kw) ||
                    exp.description.lowercase().contains(kw) ||
                    exp.createdBy.lowercase().contains(kw)
                matchBranch && matchFrom && matchTo && matchKw
            }
            .sortedWith(
                compareByDescending<Expense> {
                    FormatUtils.toComparableDateKey(it.expenseDate.ifBlank { it.createdAt })
                }.thenByDescending { it.createdAt }
            )

        if (offset == 0 && keyword.isBlank() && dateFrom.isBlank() && dateTo.isBlank() &&
            !effectiveBranch.equals("ALL", ignoreCase = true)
        ) {
            localStore.saveCachedExpenses(filtered, effectiveBranch)
        }

        val safeOffset = offset.coerceAtLeast(0)
        val pagedItems = if (safeOffset >= filtered.size) {
            emptyList()
        } else {
            filtered.subList(safeOffset, (safeOffset + limit).coerceAtMost(filtered.size))
        }
        return PagedResult(
            items = pagedItems,
            total = filtered.size,
            hasMore = safeOffset + pagedItems.size < filtered.size
        )
    }

    suspend fun saveExpense(
        id: String,
        expenseDate: String,
        category: String,
        description: String,
        amount: Double,
        isOnline: Boolean
    ): Pair<Expense, Boolean> {
        val cleanCat = category.trim()
        val cleanDesc = description.trim()
        if (cleanCat.isBlank() || amount <= 0.0) {
            throw ApiException("Kategori dan nominal pengeluaran wajib valid.", code = "VALIDATION")
        }
        val normalizedDate = FormatUtils.normalizeBusinessDate(expenseDate)
        val dk = FormatUtils.toComparableDateKey(normalizedDate).ifBlank { FormatUtils.todayDateKey() }
        val now = FormatUtils.nowJakartaTimestamp()
        val clientId = FormatUtils.generateClientId()
        val actor = currentUsername()
        val branchId = activeBranchId()
        val branchName = activeBranchName()
        val tag = branchCodeTag(branchId)

        val isNew = id.isBlank()
        val docId = if (isNew) {
            if (isOnline) {
                if (tag.isNotBlank()) "EXP-$tag-$dk-${Random.nextInt(1000, 9999)}"
                else "EXP-$dk-${Random.nextInt(1000, 9999)}"
            } else {
                scopedOfflineId("EXP", branchId, dk, clientId)
            }
        } else id

        val existingDoc = if (!isNew) {
            runCatching { db.collection("expenses").document(docId).getSmart(isOnline) }.getOrNull()
        } else null
        val createdAt = existingDoc?.data?.str("createdAt").orEmpty().ifBlank { now }
        val createdBy = existingDoc?.data?.str("createdBy").orEmpty().ifBlank { actor }
        val resolvedBranchId = existingDoc?.data?.str("branchId").orEmpty().ifBlank { branchId }
        val resolvedBranchName = existingDoc?.data?.str("branchName").orEmpty().ifBlank { branchName }
        val activeOpenDay = requireActiveOpenStoreDay(resolvedBranchId, isOnline)
        val existingBizDate = existingDoc?.data?.str("businessDate").orEmpty()
        val resolvedBusinessDate = existingBizDate.ifBlank { activeOpenDay.businessDate }
        val resolvedDk = businessDateKey(resolvedBusinessDate)
        val lockedDay = resolveLockedStoreDayByDate(resolvedBranchId, resolvedBusinessDate, isOnline)
        if (lockedDay != null && !isCurrentOwner()) {
            throw ApiException(
                "Hari bisnis ${FormatUtils.apiDateToDisplay(resolvedBusinessDate)} sudah ditutup (EOD Lock). Catat pengeluaran hari terkunci memerlukan otorisasi Owner.",
                code = "EOD_LOCKED"
            )
        }

        val data = mapOf(
            "id" to docId,
            "clientId" to clientId,
            "branchId" to resolvedBranchId,
            "branchName" to resolvedBranchName,
            "businessDate" to resolvedBusinessDate,
            "expenseDate" to normalizedDate,
            "category" to cleanCat,
            "description" to cleanDesc,
            "amount" to amount,
            "createdBy" to createdBy,
            "createdAt" to createdAt,
            "updatedAt" to now,
            "isDeleted" to "FALSE",
            "_dk" to resolvedDk
        )
        val ref = db.collection("expenses").document(docId)
        val task = ref.set(data, SetOptions.merge())
        var pendingOffline = !isOnline
        if (isOnline) {
            val done = withTimeoutOrNull(8000L) { task.await() }
            if (done == null) pendingOffline = true
        }

        val expense = Expense(
            id = docId,
            clientId = clientId,
            branchId = resolvedBranchId,
            branchName = resolvedBranchName,
            businessDate = resolvedBusinessDate,
            expenseDate = normalizedDate,
            category = cleanCat,
            description = cleanDesc,
            amount = amount,
            createdBy = createdBy,
            createdAt = createdAt,
            isPendingSync = pendingOffline
        )
        return expense to pendingOffline
    }

    suspend fun deleteExpense(id: String, isOnline: Boolean = true) {
        requireAdmin()
        val existingForSod = runCatching { db.collection("expenses").document(id).getSmart(isOnline) }.getOrNull()
        val expBranchId = existingForSod?.data?.str("branchId").orEmpty().ifBlank { activeBranchId() }
        requireActiveOpenStoreDay(expBranchId, isOnline)
        if (!isCurrentOwner()) {
            val existing = runCatching { db.collection("expenses").document(id).getSmart(isOnline) }.getOrNull()
            if (existing != null && existing.exists()) {
                val exp = FirestoreMappers.toExpense(existing)
                val targetBranch = exp.branchId.ifBlank { activeBranchId() }
                val targetBizDate = exp.businessDate.ifBlank {
                    FormatUtils.toApiDateKey(exp.expenseDate.ifBlank { exp.createdAt })
                }
                if (targetBizDate.isNotBlank()) {
                    val lockedDay = resolveLockedStoreDayByDate(targetBranch, targetBizDate, isOnline)
                    if (lockedDay != null) {
                        throw ApiException(
                            "Hari bisnis ${FormatUtils.apiDateToDisplay(targetBizDate)} sudah ditutup (EOD Lock). Hapus pengeluaran hari terkunci memerlukan otorisasi Owner.",
                            code = "EOD_LOCKED"
                        )
                    }
                }
            }
        }
        val task = db.collection("expenses").document(id).update(
            mapOf(
                "isDeleted" to "TRUE",
                "updatedAt" to FormatUtils.nowJakartaTimestamp()
            )
        )
        if (isOnline) {
            withTimeoutOrNull(8000L) { task.await() }
        }
    }

    // ==================== DASHBOARD SUMMARY ====================

    suspend fun getDashboardSummary(
        dateFrom: String,
        dateTo: String,
        branchFilterId: String = activeBranchId(),
        isOnline: Boolean = true
    ): DashboardSummary {
        val effectiveBranch = resolveEffectiveBranchFilter(branchFilterId)
        val fromComp = FormatUtils.toComparableDateKey(dateFrom)
        val toComp = FormatUtils.toComparableDateKey(dateTo)

        val trxQuery: Query = if (fromComp.isNotBlank() || toComp.isNotBlank()) {
            var q: Query = db.collection("transactions")
            if (fromComp.isNotBlank()) q = q.whereGreaterThanOrEqualTo("_dk", fromComp)
            if (toComp.isNotBlank()) q = q.whereLessThanOrEqualTo("_dk", toComp)
            q
        } else db.collection("transactions")

        val expQuery: Query = if (fromComp.isNotBlank() || toComp.isNotBlank()) {
            var q: Query = db.collection("expenses")
            if (fromComp.isNotBlank()) q = q.whereGreaterThanOrEqualTo("_dk", fromComp)
            if (toComp.isNotBlank()) q = q.whereLessThanOrEqualTo("_dk", toComp)
            q
        } else db.collection("expenses")

        val trxDocs = trxQuery.getSmart(isOnline).documents
        val expDocs = expQuery.getSmart(isOnline).documents
        val prodDocs = db.collection("products").getSmart(isOnline).documents
        val branchStockDocs = when {
            effectiveBranch.isNotBlank() && !effectiveBranch.equals("ALL", ignoreCase = true) -> {
                db.collection("branch_stocks")
                    .whereEqualTo("branchId", effectiveBranch)
                    .getSmart(isOnline)
                    .documents
            }
            effectiveBranch.equals("ALL", ignoreCase = true) -> {
                db.collection("branch_stocks").getSmart(isOnline).documents
            }
            else -> emptyList()
        }

        val productCostMap = HashMap<String, Double>(prodDocs.size)
        prodDocs.forEach { pDoc ->
            val pData = pDoc.data ?: return@forEach
            val pid = pData.str("id").ifBlank { pDoc.id }
            val cost = pData.dbl("costPrice", 0.0)
            if (pid.isNotBlank() && cost > 0.0 && (!pDoc.isSoftDeleted() || !productCostMap.containsKey(pid))) {
                productCostMap[pid] = cost
            }
        }

        var totalRevenue = 0.0
        var totalCost = 0.0
        var totalCollected = 0.0
        var totalDiscount = 0.0
        var totalTax = 0.0
        var txCount = 0

        val paymentTotals = linkedMapOf(
            "TUNAI" to 0.0,
            "QRIS" to 0.0,
            "TRANSFER" to 0.0,
            "DEBIT" to 0.0
        )
        val paymentCounts = linkedMapOf(
            "TUNAI" to 0,
            "QRIS" to 0,
            "TRANSFER" to 0,
            "DEBIT" to 0
        )

        data class TopAgg(
            val productId: String,
            val name: String,
            var qtySold: Int = 0,
            var revenue: Double = 0.0,
            var txCount: Int = 0
        )
        val productSalesMap = linkedMapOf<String, TopAgg>()

        trxDocs.forEach { doc ->
            val d = doc.data ?: return@forEach
            if (d.flag("isDeleted", false)) return@forEach
            if (!d.str("status", "COMPLETED").equals("COMPLETED", ignoreCase = true)) return@forEach
            if (!matchesBranchFilter(d.str("branchId"), effectiveBranch)) return@forEach

            if (fromComp.isNotBlank() || toComp.isNotBlank()) {
                val trxComp = FormatUtils.toComparableDateKey(
                    d.str("businessDate").ifBlank { d.str("trxDate").ifBlank { d.str("createdAt") } }
                )
                if (fromComp.isNotBlank() && trxComp.isNotBlank() && trxComp < fromComp) return@forEach
                if (toComp.isNotBlank() && trxComp.isNotBlank() && trxComp > toComp) return@forEach
            }

            val gt = d.dbl("grandTotal", 0.0)
            val parsedItems = FirestoreMappers.parseItemsFromMap(d)
            val txOmset = if (parsedItems.isNotEmpty()) {
                parsedItems.sumOf { item ->
                    if (item.subtotal > 0.0 || item.price <= 0.0) item.subtotal else (item.qty * item.price)
                }
            } else {
                d.dbl("subtotal", gt).let { if (it > 0.0) it else gt }
            }
            val tc = if (parsedItems.isNotEmpty()) {
                parsedItems.sumOf { item ->
                    val unitCost = if (item.costPrice > 0.0) item.costPrice else (productCostMap[item.productId] ?: 0.0)
                    unitCost * item.resolvedBaseQty
                }
            } else {
                d.dbl("totalCost", 0.0)
            }
            val disc = d.dbl("discountAmount", 0.0)
            val txTax = d.dbl("taxAmount", 0.0)

            totalRevenue += txOmset
            totalCost += tc
            totalCollected += gt
            totalDiscount += disc
            totalTax += txTax
            txCount++

            val pm = d.str("paymentMethod", "TUNAI").uppercase().ifBlank { "TUNAI" }
            paymentTotals[pm] = (paymentTotals[pm] ?: 0.0) + gt
            paymentCounts[pm] = (paymentCounts[pm] ?: 0) + 1

            val seenKeys = hashSetOf<String>()
            parsedItems.forEach { it ->
                val key = it.productId.ifBlank { it.productName.ifBlank { "UNKNOWN" } }
                val agg = productSalesMap.getOrPut(key) {
                    TopAgg(productId = it.productId, name = it.productName)
                }
                agg.qtySold += it.resolvedBaseQty
                agg.revenue += it.subtotal
                if (seenKeys.add(key)) agg.txCount++
            }
        }

        var totalExpenses = 0.0
        var totalStockSpend = 0.0
        expDocs.forEach { doc ->
            val d = doc.data ?: return@forEach
            if (d.flag("isDeleted", false)) return@forEach
            if (!matchesBranchFilter(d.str("branchId"), effectiveBranch)) return@forEach
            if (fromComp.isNotBlank() || toComp.isNotBlank()) {
                val expComp = FormatUtils.toComparableDateKey(d.str("expenseDate").ifBlank { d.str("createdAt") })
                if (fromComp.isNotBlank() && expComp.isNotBlank() && expComp < fromComp) return@forEach
                if (toComp.isNotBlank() && expComp.isNotBlank() && expComp > toComp) return@forEach
            }
            val amt = d.dbl("amount", 0.0)
            val cat = d.str("category")
            if (Expense.isStockCapitalCategory(cat)) {
                totalStockSpend += amt
            } else {
                totalExpenses += amt
            }
        }

        var grossProfit = totalRevenue - totalCost
        var netProfit = grossProfit - totalExpenses
        val avgBasketSize = if (txCount > 0) (totalRevenue / txCount).roundToInt().toDouble() else 0.0

        if (!isCurrentAdmin()) {
            totalCost = 0.0
            grossProfit = 0.0
            totalStockSpend = 0.0
            netProfit = 0.0
        }

        val breakdown = paymentTotals.entries
            .filter { it.value > 0.0 || it.key in setOf("TUNAI", "QRIS", "TRANSFER", "DEBIT") }
            .map { (method, amt) ->
                PaymentBreakdownItem(method = method, amount = amt, count = paymentCounts[method] ?: 0)
            }

        val topProducts = productSalesMap.values
            .sortedWith(compareByDescending<TopAgg> { it.qtySold }.thenByDescending { it.revenue })
            .take(10)
            .map {
                TopProductItem(
                    productId = it.productId,
                    name = it.name,
                    qtySold = it.qtySold,
                    revenue = it.revenue,
                    transactionCount = it.txCount
                )
            }

        val parsedBranchStocks = branchStockDocs
            .filterNot { it.isSoftDeleted() }
            .map(FirestoreMappers::toBranchStock)
            .filter { it.productId.isNotBlank() }

        val activeMasterProducts = prodDocs
            .filterNot { it.isSoftDeleted() }
            .map(FirestoreMappers::toProduct)
            .filter { it.isActive }

        val lowStockProducts = activeMasterProducts
            .map { prod ->
                when {
                    effectiveBranch.equals("ALL", ignoreCase = true) -> {
                        val entries = parsedBranchStocks.filter { it.productId == prod.id }
                        if (entries.isNotEmpty()) {
                            prod.copy(stock = entries.sumOf { it.stock })
                        } else {
                            prod.copy(stock = 0)
                        }
                    }
                    effectiveBranch.isNotBlank() -> {
                        val bs = parsedBranchStocks.firstOrNull { it.productId == prod.id }
                        prod.copy(
                            stock = bs?.stock ?: 0,
                            minStock = bs?.minStock ?: prod.minStock
                        )
                    }
                    else -> prod
                }
            }
            .filter { it.stock <= it.minStock }
            .sortedBy { it.stock }

        val branchBreakdown = if (isCurrentOwner() && effectiveBranch.equals("ALL", ignoreCase = true)) {
            buildBranchPerformanceBreakdown(
                trxDocs = trxDocs,
                expDocs = expDocs,
                activeMasterProducts = activeMasterProducts,
                parsedBranchStocks = parsedBranchStocks,
                fromComp = fromComp,
                toComp = toComp,
                isOnline = isOnline
            )
        } else {
            emptyList()
        }

        return DashboardSummary(
            totalRevenue = totalRevenue,
            totalCost = totalCost,
            grossProfit = grossProfit,
            totalExpenses = totalExpenses,
            totalStockSpend = totalStockSpend,
            netProfit = netProfit,
            totalCollected = totalCollected,
            totalDiscount = totalDiscount,
            totalTax = totalTax,
            transactionCount = txCount,
            avgBasketSize = avgBasketSize,
            paymentBreakdown = breakdown,
            topProducts = topProducts,
            lowStockProducts = lowStockProducts,
            branchBreakdown = branchBreakdown
        )
    }

    suspend fun getBranchConsolidatedReport(
        dateFrom: String,
        dateTo: String,
        isOnline: Boolean = true
    ): List<BranchPerformanceItem> {
        requireOwner()
        val fromComp = FormatUtils.toComparableDateKey(dateFrom)
        val toComp = FormatUtils.toComparableDateKey(dateTo)

        val trxQuery: Query = if (fromComp.isNotBlank() || toComp.isNotBlank()) {
            var q: Query = db.collection("transactions")
            if (fromComp.isNotBlank()) q = q.whereGreaterThanOrEqualTo("_dk", fromComp)
            if (toComp.isNotBlank()) q = q.whereLessThanOrEqualTo("_dk", toComp)
            q
        } else db.collection("transactions")

        val expQuery: Query = if (fromComp.isNotBlank() || toComp.isNotBlank()) {
            var q: Query = db.collection("expenses")
            if (fromComp.isNotBlank()) q = q.whereGreaterThanOrEqualTo("_dk", fromComp)
            if (toComp.isNotBlank()) q = q.whereLessThanOrEqualTo("_dk", toComp)
            q
        } else db.collection("expenses")

        val trxDocs = trxQuery.getSmart(isOnline).documents
        val expDocs = expQuery.getSmart(isOnline).documents
        val activeMasterProducts = db.collection("products").getSmart(isOnline).documents
            .filterNot { it.isSoftDeleted() }
            .map(FirestoreMappers::toProduct)
            .filter { it.isActive }
        val parsedBranchStocks = db.collection("branch_stocks").getSmart(isOnline).documents
            .filterNot { it.isSoftDeleted() }
            .map(FirestoreMappers::toBranchStock)
            .filter { it.productId.isNotBlank() }

        return buildBranchPerformanceBreakdown(
            trxDocs = trxDocs,
            expDocs = expDocs,
            activeMasterProducts = activeMasterProducts,
            parsedBranchStocks = parsedBranchStocks,
            fromComp = fromComp,
            toComp = toComp,
            isOnline = isOnline
        )
    }

    private suspend fun buildBranchPerformanceBreakdown(
        trxDocs: List<DocumentSnapshot>,
        expDocs: List<DocumentSnapshot>,
        activeMasterProducts: List<Product>,
        parsedBranchStocks: List<BranchStock>,
        fromComp: String,
        toComp: String,
        isOnline: Boolean
    ): List<BranchPerformanceItem> {
        val branches = runCatching { getBranches(isOnline) }
            .getOrElse { localStore.getCachedBranches() }
            .filter { it.isActive }
        if (branches.isEmpty()) return emptyList()

        val clustersById = runCatching { getPriceClusters(isOnline) }
            .getOrElse { localStore.getCachedPriceClusters() }
            .associateBy { it.id }

        val todayApi = FormatUtils.todayApiDate()
        val storeDayByBranch = runCatching {
            db.collection("store_days")
                .whereEqualTo("businessDate", todayApi)
                .getSmart(isOnline)
                .documents
                .filterNot { it.isSoftDeleted() }
                .map(FirestoreMappers::toStoreDay)
                .associateBy { it.branchId }
        }.getOrDefault(emptyMap())

        val defaultBranchId = branches.firstOrNull { it.isHeadOffice }?.id ?: branches.first().id

        data class BranchAgg(
            var txCount: Int = 0,
            var revenue: Double = 0.0,
            var cost: Double = 0.0,
            var opex: Double = 0.0
        )
        val aggByBranch = branches.associate { it.id to BranchAgg() }.toMutableMap()

        val masterCostMap = activeMasterProducts.associate { it.id to it.costPrice }

        trxDocs.forEach { doc ->
            val d = doc.data ?: return@forEach
            if (d.flag("isDeleted", false)) return@forEach
            if (!d.str("status", "COMPLETED").equals("COMPLETED", ignoreCase = true)) return@forEach
            if (fromComp.isNotBlank() || toComp.isNotBlank()) {
                val trxComp = FormatUtils.toComparableDateKey(
                    d.str("businessDate").ifBlank { d.str("trxDate").ifBlank { d.str("createdAt") } }
                )
                if (fromComp.isNotBlank() && trxComp.isNotBlank() && trxComp < fromComp) return@forEach
                if (toComp.isNotBlank() && trxComp.isNotBlank() && trxComp > toComp) return@forEach
            }
            val bid = d.str("branchId").ifBlank { defaultBranchId }
            val agg = aggByBranch[bid] ?: return@forEach
            val parsedItems = FirestoreMappers.parseItemsFromMap(d)
            val gt = d.dbl("grandTotal", 0.0)
            val txOmset = if (parsedItems.isNotEmpty()) {
                parsedItems.sumOf { item ->
                    if (item.subtotal > 0.0 || item.price <= 0.0) item.subtotal else (item.qty * item.price)
                }
            } else {
                d.dbl("subtotal", gt).let { if (it > 0.0) it else gt }
            }
            val tc = if (parsedItems.isNotEmpty()) {
                parsedItems.sumOf { item ->
                    val unitCost = if (item.costPrice > 0.0) item.costPrice else (masterCostMap[item.productId] ?: 0.0)
                    unitCost * item.resolvedBaseQty
                }
            } else {
                d.dbl("totalCost", 0.0)
            }
            agg.txCount++
            agg.revenue += txOmset
            agg.cost += tc
        }

        expDocs.forEach { doc ->
            val d = doc.data ?: return@forEach
            if (d.flag("isDeleted", false)) return@forEach
            if (fromComp.isNotBlank() || toComp.isNotBlank()) {
                val expComp = FormatUtils.toComparableDateKey(d.str("expenseDate").ifBlank { d.str("createdAt") })
                if (fromComp.isNotBlank() && expComp.isNotBlank() && expComp < fromComp) return@forEach
                if (toComp.isNotBlank() && expComp.isNotBlank() && expComp > toComp) return@forEach
            }
            val cat = d.str("category")
            if (Expense.isStockCapitalCategory(cat)) return@forEach
            val bid = d.str("branchId").ifBlank { defaultBranchId }
            val agg = aggByBranch[bid] ?: return@forEach
            agg.opex += d.dbl("amount", 0.0)
        }

        val stocksByBranch = parsedBranchStocks.groupBy { it.branchId }

        return branches.map { br ->
            val agg = aggByBranch[br.id] ?: BranchAgg()
            val grossProfit = agg.revenue - agg.cost
            val netProfit = grossProfit - agg.opex
            val cluster = br.clusterId.takeIf { it.isNotBlank() }?.let { clustersById[it] }
            val branchStocks = stocksByBranch[br.id].orEmpty().associateBy { it.productId }

            var lowCount = 0
            var assetVal = 0.0
            activeMasterProducts.forEach { prod ->
                val bs = branchStocks[prod.id]
                val stk = bs?.stock ?: 0
                val minStk = bs?.minStock ?: prod.minStock
                if (stk <= minStk) lowCount++
                assetVal += stk * prod.costPrice
            }

            val day = storeDayByBranch[br.id]
            val dayStatus = when {
                day == null -> "BELUM SOD"
                day.eodStatus.equals("CLOSED", ignoreCase = true) -> "EOD CLOSED"
                day.isOpenForBusiness -> "SOD OPEN"
                else -> day.sodStatus.ifBlank { "BELUM SOD" }
            }

            BranchPerformanceItem(
                branchId = br.id,
                branchCode = br.code.ifBlank { br.id },
                branchName = br.name,
                clusterName = cluster?.name ?: "Master",
                targetGrossMarginPercent = cluster?.grossMarginPercent ?: 0.0,
                transactionCount = agg.txCount,
                totalRevenue = agg.revenue,
                totalCost = agg.cost,
                grossProfit = grossProfit,
                totalExpenses = agg.opex,
                netProfit = netProfit,
                lowStockCount = lowCount,
                stockAssetValue = assetVal,
                sodEodStatus = dayStatus
            )
        }.sortedWith(compareByDescending<BranchPerformanceItem> { it.totalRevenue }.thenBy { it.branchName.lowercase() })
    }

    suspend fun fetchAllDatabaseTables(isOnline: Boolean): List<DatabaseTableDump> {
        val tableSpecs = listOf(
            "branches" to listOf(
                "_docId", "id", "code", "name", "address", "phone", "receiptFooter",
                "taxPercent", "clusterId", "isHeadOffice", "cashToleranceAmount",
                "activeBusinessDate", "isActive", "createdAt", "updatedAt", "isDeleted"
            ),
            "store_days" to listOf(
                "_docId", "id", "branchId", "branchName", "businessDate", "sodStatus", "eodStatus",
                "openedBy", "openedAt", "openingSafeCash", "deviceChecked", "stockValidated",
                "syncMode", "overrideReason", "briefingNotes",
                "activeSkuCount", "lowStockSkuCount", "inTransitSkuCount",
                "closedBy", "closedAt", "totalTxCount", "voidTxCount", "voidTxAmount",
                "grossSales", "totalDiscount", "totalRedeemDiscount", "totalTax",
                "netSales", "totalCost", "grossProfit",
                "cashSales", "qrisSales", "transferSales", "debitSales", "nonCashSales",
                "totalShiftOpeningCash", "safeDropsTotal", "cashExpensesTotal", "stockMutationCount",
                "expectedCash", "actualCash", "cashVariance", "cashToleranceAmount",
                "varianceReason", "varianceApproved", "varianceApprovedBy",
                "actualQrisSettlement", "actualTransferSettlement", "actualDebitSettlement",
                "nonCashVariance", "isLocked", "unlockedBy", "unlockedAt", "unlockReason",
                "notes", "autoPoId", "autoPoNumber", "autoPoItemCount",
                "auditTrailJson", "updatedAt", "isDeleted"
            ),
            "safe_drops" to listOf(
                "_docId", "id", "clientId", "branchId", "branchName", "businessDate",
                "storeDayId", "type", "amount", "referenceNo", "notes",
                "createdBy", "createdAt", "updatedAt", "isDeleted"
            ),
            "transactions" to listOf(
                "_docId", "id", "branchId", "branchName", "businessDate", "invoiceNumber", "trxDate", "createdAt", "status",
                "shiftId", "cashierId", "cashierUsername", "cashierName",
                "customerId", "customerName", "itemsSummary", "subtotal",
                "manualDiscountAmount", "redeemPoints", "redeemDiscountAmount",
                "discountAmount", "taxAmount", "grandTotal", "totalCost",
                "paymentMethod", "amountPaid", "changeAmount",
                "pointsBefore", "pointsEarned", "pointsAfter", "pointValue",
                "hasPointSnapshot", "voidReason", "voidedBy", "voidedAt",
                "notes", "itemsJson", "clientId", "updatedAt", "isDeleted", "_dk"
            ),
            "price_clusters" to listOf(
                "_docId", "id", "name", "grossMarginPercent", "roundingStep",
                "description", "isActive", "createdAt", "updatedAt", "isDeleted"
            ),
            "products" to listOf(
                "_docId", "id", "sku", "name", "category", "unit",
                "costPrice", "sellPrice", "stock", "minStock",
                "isBkl", "minorQty", "displayMinCapacity", "maxStockCapacity",
                "leadTimeDays", "safetyStockDays", "shelfLifeDays", "pkmWindowDays",
                "minItemOrderQty", "skipBelowMinor",
                "additionalUnitsJson", "wholesaleTiersJson", "isActive",
                "clientId", "createdAt", "updatedAt", "isDeleted"
            ),
            "branch_stocks" to listOf(
                "_docId", "id", "branchId", "branchName", "productId",
                "stock", "minStock", "reservedQty", "badStockQty", "displayMinCapacity", "maxStockCapacity",
                "pkmQty", "inTransitQty", "leadTimeDays", "safetyStockDays",
                "shelfLifeDays", "pkmWindowDays", "minItemOrderQty", "skipBelowMinor",
                "avgDailySales", "pkmUpdatedAt", "isActiveAtBranch", "updatedAt", "isDeleted"
            ),
            "stock_transfers" to listOf(
                "_docId", "id", "transferNumber", "transferDate",
                "sourceBranchId", "sourceBranchName", "targetBranchId", "targetBranchName",
                "status", "transferMode", "transferType", "sourcePoId", "sourcePoNumber",
                "receiptTimestampMillis", "totalQty", "totalValue", "notes",
                "dispatchedBy", "dispatchedAt", "receivedBy", "receivedAt",
                "cancelledBy", "cancelledAt", "cancelReason", "itemsJson",
                "updatedAt", "isDeleted"
            ),
            "purchase_orders" to listOf(
                "_docId", "id", "poNumber", "poDate", "businessDate", "storeDayId",
                "branchId", "branchName", "supplierId", "supplierName",
                "poType", "status", "masterPoId", "masterPoNumber", "transferId", "transferNumber",
                "totalOrderedQty", "totalEstimatedAmount",
                "minOrderAmountRequired", "minOrderQtyRequired", "belowMinNoteWarning",
                "notes", "createdBy", "createdAt", "approvedBy", "approvedAt",
                "receivedBy", "receivedAt", "rejectedBy", "rejectedAt", "rejectReason",
                "itemsJson", "skippedItemsJson", "updatedAt", "isDeleted"
            ),
            "dc_master_pos" to listOf(
                "_docId", "id", "masterPoNumber", "poDate", "dcBranchId", "dcBranchName",
                "supplierId", "supplierName", "poType", "status",
                "linkedBranchPoIdsJson", "linkedBranchPoNumbersJson",
                "totalRequestedQty", "totalReceivedQty", "totalAmount",
                "supplierInvoiceId", "supplierInvoiceNumber", "notes",
                "createdBy", "createdAt", "sentAt", "receivedBy", "receivedAt", "itemsJson",
                "updatedAt", "isDeleted"
            ),
            "branch_returns" to listOf(
                "_docId", "id", "returnNumber", "returnDate", "branchId", "branchName",
                "dcBranchId", "dcBranchName", "returnCode", "blCondition",
                "refTransferId", "refTransferNumber", "refReceiptTimestampMillis", "isOver24h",
                "status", "totalQty", "totalCostValue", "notes",
                "btaAuthorizedBy", "btaAuthorizedAt", "dcDecisionBy", "dcDecisionAt", "dcRejectReason",
                "storeDisputeReason", "storeAcceptedAt", "ownerResolvedBy", "ownerResolvedAt", "ownerResolveNote",
                "itemsJson", "createdBy", "createdAt", "updatedAt", "isDeleted"
            ),
            "dc_bad_stocks" to listOf(
                "_docId", "id", "dcBranchId", "sourceBranchId", "sourceBranchName",
                "sourceReturnId", "sourceReturnNumber", "returnCode", "refTransferNumber",
                "productId", "sku", "productName", "unit", "qty", "unitCostPrice", "totalLossCost",
                "reason", "status", "dispositionNotes", "createdBy", "createdAt",
                "resolvedBy", "resolvedAt", "isDeleted"
            ),
            "stock_logs" to listOf(
                "_docId", "id", "branchId", "branchName", "productId", "productName", "sku", "type",
                "qtyChange", "stockBefore", "stockAfter", "referenceId",
                "notes", "createdBy", "createdAt", "updatedAt", "clientId",
                "isDeleted", "_dk"
            ),
            "customers" to listOf(
                "_docId", "id", "name", "phone", "points", "totalSpent",
                "transactionCount", "registeredBranchId", "registeredBranchName",
                "notes", "clientId", "createdAt", "updatedAt", "isDeleted"
            ),
            "shifts" to listOf(
                "_docId", "id", "branchId", "branchName", "businessDate", "cashierUsername", "cashierName", "userId", "status",
                "openedAt", "closedAt", "openingCash", "cashSales", "nonCashSales",
                "totalSales", "expectedCash", "actualCash", "cashDifference",
                "transactionCount", "notes", "clientId", "updatedAt", "isDeleted"
            ),
            "expenses" to listOf(
                "_docId", "id", "branchId", "branchName", "businessDate", "expenseDate", "category", "description", "amount",
                "notes", "createdBy", "createdAt", "updatedAt", "clientId",
                "isDeleted", "_dk"
            ),
            "suppliers" to listOf(
                "_docId", "id", "name", "phone", "address", "productIds",
                "minOrderAmount", "minOrderQty", "leadTimeDays",
                "isActive", "notes", "clientId", "createdAt", "updatedAt", "isDeleted"
            ),
            "supplier_invoices" to listOf(
                "_docId", "id", "invoiceNumber", "invoiceDate", "supplierId", "supplierName",
                "branchId", "branchName", "isBklInvoice",
                "itemsSummary", "totalQty", "totalAmount", "paymentStatus", "paidAmount",
                "remainingDebt", "dueDate", "recordAsExpense", "expenseId",
                "notes", "itemsJson", "createdBy", "createdAt", "updatedAt", "clientId",
                "isDeleted", "_dk"
            ),
            "supplier_debt_payments" to listOf(
                "_docId", "id", "paymentNumber", "paymentDate", "supplierId", "supplierName",
                "invoiceId", "invoiceNumber", "amount", "paymentMethod",
                "recordAsExpense", "expenseId", "notes", "createdBy", "createdAt",
                "updatedAt", "clientId", "isDeleted", "_dk"
            ),
            "supplier_returns" to listOf(
                "_docId", "id", "returnNumber", "returnDate", "supplierId", "supplierName",
                "invoiceId", "invoiceNumber", "itemsSummary", "totalQty", "totalAmount",
                "reason", "settlementType", "debtDeductionAmount", "recordAsExpenseRefund",
                "expenseId", "notes", "itemsJson",
                "createdBy", "createdAt", "updatedAt", "clientId", "isDeleted", "_dk"
            ),
            "users" to listOf(
                "_docId", "id", "username", "fullName", "role", "branchId", "branchName", "isActive",
                "createdAt", "updatedAt", "isDeleted"
            ),
            "store_settings" to listOf(
                "_docId", "storeName", "storeAddress", "storePhone", "receiptFooter",
                "taxPercent", "pointsPerAmount", "redeemPointValue",
                "updatedAt", "isDeleted"
            ),
            "_counters" to listOf(
                "_docId", "count", "seq", "updatedAt"
            )
        )

        val dateFormat = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.US).apply {
            timeZone = FormatUtils.jakartaTimeZone
        }

        fun normalizeValue(v: Any?): Any? {
            return when (v) {
                null -> ""
                is com.google.firebase.Timestamp -> dateFormat.format(v.toDate())
                is java.util.Date -> dateFormat.format(v)
                is Number, is Boolean, is String -> v
                is com.google.firebase.firestore.DocumentReference -> v.path
                is com.google.firebase.firestore.GeoPoint -> "${v.latitude},${v.longitude}"
                is List<*> -> org.json.JSONArray(v.map { normalizeValue(it) }).toString()
                is Map<*, *> -> org.json.JSONObject(
                    v.entries.associate { (k, valItem) -> k.toString() to normalizeValue(valItem) }
                ).toString()
                else -> v.toString()
            }
        }

        fun docToRowMap(tableName: String, doc: DocumentSnapshot): Map<String, Any?> {
            val raw = doc.data.orEmpty()
            val row = linkedMapOf<String, Any?>()
            row["_docId"] = doc.id
            raw.forEach { (k, v) ->
                row[k] = normalizeValue(v)
            }
            if (tableName == "transactions" && !row.containsKey("itemsSummary")) {
                val items = FirestoreMappers.parseItemsFromMap(raw)
                row["itemsSummary"] = items.joinToString("; ") { item ->
                    "${item.productName} x${item.qty}"
                }
            }
            if (tableName == "supplier_invoices" && !row.containsKey("itemsSummary")) {
                val items = FirestoreMappers.parseSupplierInvoiceItemsFromMap(raw)
                row["itemsSummary"] = items.joinToString("; ") { item ->
                    "${item.productName} x${item.qty}"
                }
            }
            if (tableName == "supplier_returns" && !row.containsKey("itemsSummary")) {
                val items = FirestoreMappers.parseSupplierReturnItemsFromMap(raw)
                row["itemsSummary"] = items.joinToString("; ") { item ->
                    "${item.productName} x${item.qty}"
                }
            }
            return row
        }

        return tableSpecs.map { (tableName, defaultCols) ->
            val docs: List<DocumentSnapshot> = when {
                tableName == "users" && !isCurrentAdmin() -> {
                    val ownSnap = runCatching {
                        db.collection("users").document(currentUsername()).getSmart(isOnline)
                    }.getOrNull()
                    if (ownSnap != null && ownSnap.exists()) listOf(ownSnap) else emptyList()
                }
                (tableName == "suppliers" || tableName == "supplier_invoices" || tableName == "supplier_debt_payments" || tableName == "supplier_returns" || tableName == "stock_transfers" || tableName == "purchase_orders" || tableName == "dc_master_pos" || tableName == "branch_returns" || tableName == "dc_bad_stocks") && !isCurrentAdmin() -> {
                    emptyList()
                }
                else -> {
                    try {
                        db.collection(tableName).getSmart(isOnline).documents
                    } catch (t: Throwable) {
                        val mapped = mapFirestoreException(t)
                        when {
                            tableName == "users" && mapped.code == "PERMISSION_DENIED" -> {
                                val ownSnap = runCatching {
                                    db.collection("users").document(currentUsername()).getSmart(isOnline)
                                }.getOrNull()
                                if (ownSnap != null && ownSnap.exists()) listOf(ownSnap) else emptyList()
                            }
                            (tableName == "suppliers" || tableName == "supplier_invoices" || tableName == "supplier_debt_payments" || tableName == "supplier_returns" || tableName == "stock_transfers" || tableName == "purchase_orders" || tableName == "dc_master_pos" || tableName == "branch_returns" || tableName == "dc_bad_stocks") &&
                                mapped.code == "PERMISSION_DENIED" -> emptyList()
                            else -> throw mapped
                        }
                    }
                }
            }

            val rows = docs
                .map { doc -> docToRowMap(tableName, doc) }
                .sortedWith(
                    compareByDescending<Map<String, Any?>> {
                        it["createdAt"]?.toString()
                            ?: it["openedAt"]?.toString()
                            ?: it["updatedAt"]?.toString()
                            ?: ""
                    }.thenBy { it["_docId"]?.toString().orEmpty() }
                )

            DatabaseTableDump(
                tableName = tableName,
                defaultColumns = defaultCols,
                documents = rows
            )
        }
    }

    // ==================== SUPPLIERS & PURCHASE INVOICES ====================

    suspend fun getSuppliers(keyword: String = "", isOnline: Boolean = true): List<Supplier> {
        requireAdmin()
        val snap = try {
            db.collection("suppliers").getSmart(isOnline)
        } catch (t: Throwable) {
            throw mapFirestoreException(t)
        }
        val kw = keyword.trim().lowercase()
        return snap.documents
            .filterNot { it.isSoftDeleted() }
            .map(FirestoreMappers::toSupplier)
            .filter { s ->
                kw.isBlank() ||
                    s.name.lowercase().contains(kw) ||
                    s.phone.lowercase().contains(kw) ||
                    s.address.lowercase().contains(kw)
            }
            .sortedBy { it.name.lowercase() }
    }

    suspend fun saveSupplier(
        id: String,
        name: String,
        phone: String,
        address: String,
        notes: String,
        productIds: List<String>,
        minOrderAmount: Double = 0.0,
        minOrderQty: Int = 0,
        leadTimeDays: Int = 2,
        isActive: Boolean,
        isOnline: Boolean
    ): Supplier {
        requireOwner()
        requireActiveOpenStoreDay(activeBranchId(), isOnline)
        val cleanName = name.trim()
        val cleanPhone = phone.trim()
        val cleanAddress = address.trim()
        val cleanNotes = notes.trim()
        if (cleanName.isBlank() || cleanName.length > 120) {
            throw ApiException("Nama supplier wajib diisi (maksimal 120 karakter).", code = "VALIDATION")
        }
        val cleanMinOrderAmt = minOrderAmount.coerceAtLeast(0.0)
        val cleanMinOrderQty = minOrderQty.coerceAtLeast(0)
        val cleanLeadTime = leadTimeDays.coerceIn(1, 60)
        val cleanProductIds = productIds.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        val now = FormatUtils.nowJakartaTimestamp()
        val isNew = id.isBlank()
        val docId = if (isNew) generateMasterId("SUP") else id
        val clientId = FormatUtils.generateClientId()
        val existingDoc = if (!isNew) {
            runCatching { db.collection("suppliers").document(docId).getSmart(isOnline) }.getOrNull()
        } else null
        val existingCreatedAt = existingDoc?.data?.str("createdAt").orEmpty().ifBlank { now }
        val existingClientId = existingDoc?.data?.str("clientId").orEmpty().ifBlank { clientId }

        val data = mutableMapOf<String, Any>(
            "id" to docId,
            "clientId" to existingClientId,
            "name" to cleanName,
            "phone" to cleanPhone,
            "address" to cleanAddress,
            "notes" to cleanNotes,
            "productIds" to cleanProductIds,
            "minOrderAmount" to cleanMinOrderAmt,
            "minOrderQty" to cleanMinOrderQty,
            "leadTimeDays" to cleanLeadTime,
            "isActive" to FirestoreMappers.boolToFlag(isActive),
            "updatedAt" to now,
            "isDeleted" to "FALSE"
        )
        if (isNew || existingDoc == null || !existingDoc.exists()) {
            data["createdAt"] = now
        }

        val ref = db.collection("suppliers").document(docId)
        try {
            val task = if (!isNew && existingDoc != null && existingDoc.exists()) {
                ref.set(data, SetOptions.merge())
            } else {
                ref.set(data)
            }
            if (isOnline) {
                withTimeoutOrNull(8000L) { task.await() }
            }
        } catch (t: Throwable) {
            throw mapFirestoreException(t)
        }

        return Supplier(
            id = docId,
            clientId = existingClientId,
            name = cleanName,
            phone = cleanPhone,
            address = cleanAddress,
            notes = cleanNotes,
            productIds = cleanProductIds,
            minOrderAmount = cleanMinOrderAmt,
            minOrderQty = cleanMinOrderQty,
            leadTimeDays = cleanLeadTime,
            isActive = isActive,
            createdAt = existingCreatedAt,
            updatedAt = now
        )
    }

    suspend fun updateSupplierProducts(
        supplierId: String,
        productIds: List<String>,
        isOnline: Boolean
    ): Supplier {
        requireOwner()
        requireActiveOpenStoreDay(activeBranchId(), isOnline)
        if (supplierId.isBlank()) {
            throw ApiException("ID supplier tidak valid.", code = "VALIDATION")
        }
        val cleanProductIds = productIds.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        val now = FormatUtils.nowJakartaTimestamp()
        val ref = db.collection("suppliers").document(supplierId)
        try {
            val snap = ref.getSmart(isOnline)
            if (!snap.exists() || snap.isSoftDeleted()) {
                throw ApiException("Supplier tidak ditemukan.", code = "VALIDATION")
            }
            val current = FirestoreMappers.toSupplier(snap)
            val task = ref.update(
                mapOf(
                    "productIds" to cleanProductIds,
                    "updatedAt" to now
                )
            )
            if (isOnline) {
                withTimeoutOrNull(8000L) { task.await() }
            }
            return current.copy(productIds = cleanProductIds, updatedAt = now)
        } catch (t: Throwable) {
            throw mapFirestoreException(t)
        }
    }

    suspend fun deleteSupplier(id: String, isOnline: Boolean) {
        requireOwner()
        requireActiveOpenStoreDay(activeBranchId(), isOnline)
        try {
            val task = db.collection("suppliers").document(id).update(
                mapOf(
                    "isDeleted" to "TRUE",
                    "updatedAt" to FormatUtils.nowJakartaTimestamp()
                )
            )
            if (isOnline) {
                withTimeoutOrNull(8000L) { task.await() }
            }
        } catch (t: Throwable) {
            throw mapFirestoreException(t)
        }
    }

    suspend fun getSupplierInvoices(
        keyword: String = "",
        supplierId: String = "",
        isOnline: Boolean = true
    ): List<SupplierInvoice> {
        requireAdmin()
        val snap = try {
            db.collection("supplier_invoices").getSmart(isOnline)
        } catch (t: Throwable) {
            throw mapFirestoreException(t)
        }
        val kw = keyword.trim().lowercase()
        val isOwnerUser = isCurrentOwner()
        val currentBid = activeBranchId()
        return snap.documents
            .filterNot { it.isSoftDeleted() }
            .map(FirestoreMappers::toSupplierInvoice)
            .filter { inv ->
                val matchScope = isOwnerUser ||
                    (inv.isBklInvoice && (inv.branchId.isBlank() || currentBid.isBlank() || inv.branchId == currentBid))
                val matchSupplier = supplierId.isBlank() || inv.supplierId == supplierId
                val matchKw = kw.isBlank() ||
                    inv.invoiceNumber.lowercase().contains(kw) ||
                    inv.id.lowercase().contains(kw) ||
                    inv.supplierName.lowercase().contains(kw) ||
                    inv.notes.lowercase().contains(kw)
                matchScope && matchSupplier && matchKw
            }
            .sortedWith(
                compareByDescending<SupplierInvoice> { it.invoiceDate.ifBlank { it.createdAt } }
                    .thenByDescending { it.createdAt }
                    .thenByDescending { it.id }
            )
    }

    suspend fun receiveSupplierInvoice(
        supplierId: String,
        invoiceNumber: String,
        invoiceDate: String,
        notes: String,
        items: List<SupplierInvoiceItemInput>,
        recordAsExpense: Boolean,
        paymentStatusInput: String = "PAID",
        paidAmountInput: Double = 0.0,
        dueDate: String = "",
        isOnline: Boolean = true
    ): ReceiveSupplierInvoiceResult {
        requireAdmin()
        if (!isOnline) {
            throw ApiException(
                "Penerimaan faktur supplier membutuhkan koneksi internet agar stok & HPP sinkron dengan server.",
                code = "OFFLINE",
                isNetworkError = true
            )
        }
        val cleanSupplierId = supplierId.trim()
        val cleanInvoiceNumber = invoiceNumber.trim()
        val rawInvoiceDate = invoiceDate.trim()
        val cleanNotes = notes.trim()
        val isTempo = paymentStatusInput.equals("TEMPO", ignoreCase = true) ||
            paymentStatusInput.equals("UNPAID", ignoreCase = true) ||
            paymentStatusInput.equals("PARTIAL", ignoreCase = true)
        val cleanDueDate = if (isTempo) dueDate.trim() else ""

        if (cleanSupplierId.isBlank()) {
            throw ApiException("Pilih supplier terlebih dahulu.", code = "VALIDATION")
        }
        if (cleanInvoiceNumber.isBlank() || cleanInvoiceNumber.length > 80) {
            throw ApiException("Nomor faktur wajib diisi (maksimal 80 karakter).", code = "VALIDATION")
        }
        val validInputs = items.filter { it.qty > 0 }
        if (validInputs.isEmpty()) {
            throw ApiException("Isi minimal 1 produk dengan Qty Masuk lebih dari 0.", code = "VALIDATION")
        }
        if (validInputs.any { it.unitCostPrice < 0.0 }) {
            throw ApiException("Harga modal (HPP) tidak boleh bernilai negatif.", code = "VALIDATION")
        }

        // Aggregate duplicate (productId, unitName, conversionFactor) entries if any
        val aggregatedList = mutableListOf<SupplierInvoiceItemInput>()
        val aggregatedByKey = linkedMapOf<Pair<String, Int>, SupplierInvoiceItemInput>()
        validInputs.forEach { entry ->
            val factor = entry.conversionFactor.coerceAtLeast(1)
            val key = entry.productId to factor
            val prev = aggregatedByKey[key]
            aggregatedByKey[key] = if (prev == null) {
                entry.copy(conversionFactor = factor)
            } else {
                prev.copy(
                    qty = prev.qty + entry.qty,
                    unitCostPrice = entry.unitCostPrice
                )
            }
        }
        aggregatedList.addAll(aggregatedByKey.values)

        val estimatedTotal = aggregatedList.sumOf { it.qty * it.unitCostPrice }
        if (isTempo) {
            if (paidAmountInput < 0.0 || paidAmountInput > estimatedTotal + 0.01) {
                throw ApiException("Nominal DP tidak boleh negatif atau melebihi total faktur.", code = "VALIDATION")
            }
            if (cleanDueDate.isBlank() && paidAmountInput < estimatedTotal - 0.01) {
                throw ApiException("Tanggal jatuh tempo wajib diisi untuk faktur Tempo.", code = "VALIDATION")
            }
        }

        val now = FormatUtils.nowJakartaTimestamp()
        val clientId = FormatUtils.generateClientId()
        val actor = currentUsername()
        val branch = activeBranch()
        val branchId = activeBranchId()
        val branchName = activeBranchName()
        val activeDay = requireActiveOpenStoreDay(branchId, true)
        val activeBusinessDate = activeDay.businessDate
        val cleanInvoiceDate = rawInvoiceDate.ifBlank { activeBusinessDate }
        val dateKey = businessDateKey(activeBusinessDate)
        val invCompDate = FormatUtils.toComparableDateKey(cleanInvoiceDate).ifBlank { dateKey }
        val clusterId = branch?.clusterId?.trim().orEmpty()
        val cachedCluster = localStore.getCachedPriceClusters().firstOrNull { it.id == clusterId && it.isActive }

        val distinctProductIds = aggregatedList.map { it.productId }.distinct()

        val result = try {
            db.runTransaction { tx ->
                val supplierRef = db.collection("suppliers").document(cleanSupplierId)
                val fktCounterRef = db.collection("_counters").document("FKT_$dateKey")
                val stkCounterRef = db.collection("_counters").document(scopedCounterDocId("STK", branchId, dateKey))
                val productRefs = distinctProductIds.associateWith { pid ->
                    db.collection("products").document(pid)
                }
                val branchStockRefs = if (branchId.isNotBlank()) {
                    distinctProductIds.associateWith { pid ->
                        db.collection("branch_stocks").document(branchStockDocId(branchId, pid))
                    }
                } else emptyMap()
                val clusterRef = clusterId.takeIf { it.isNotBlank() }?.let { cid ->
                    db.collection("price_clusters").document(cid)
                }

                // ALL READS FIRST
                val supplierSnap = tx.get(supplierRef)
                val fktCounterSnap = tx.get(fktCounterRef)
                val stkCounterSnap = tx.get(stkCounterRef)
                val prodSnaps = productRefs.mapValues { (_, ref) -> tx.get(ref) }
                val branchStockSnaps = branchStockRefs.mapValues { (_, ref) -> tx.get(ref) }
                val clusterSnap = clusterRef?.let { tx.get(it) }

                val txCluster = if (clusterSnap != null && clusterSnap.exists() && !clusterSnap.isSoftDeleted()) {
                    FirestoreMappers.toPriceCluster(clusterSnap).takeIf { it.isActive }
                } else cachedCluster

                if (!supplierSnap.exists() || supplierSnap.isSoftDeleted()) {
                    throw ApiException("Supplier tidak ditemukan.", code = "VALIDATION")
                }
                val supplier = FirestoreMappers.toSupplier(supplierSnap)
                if (!supplier.isActive) {
                    throw ApiException("Supplier \"${supplier.name}\" sedang nonaktif.", code = "VALIDATION")
                }

                val nextFktSeq = readCounterSeq(fktCounterSnap) + 1L
                val invoiceDocId = "FKT-$dateKey-${nextFktSeq.toString().padStart(4, '0')}"
                val baseStkSeq = readCounterSeq(stkCounterSnap)

                val parsedBranchStocksMap = mutableMapOf<String, BranchStock?>()
                val productsWorkMap = mutableMapOf<String, Product>()
                distinctProductIds.forEach { pid ->
                    val pSnap = prodSnaps[pid]
                    if (pSnap == null || !pSnap.exists() || pSnap.isSoftDeleted()) {
                        throw ApiException("Produk dengan ID $pid tidak ditemukan.", code = "VALIDATION")
                    }
                    val masterProd = FirestoreMappers.toProduct(pSnap)
                    val bsSnap = branchStockSnaps[pid]
                    val bs = if (bsSnap != null && bsSnap.exists() && !bsSnap.isSoftDeleted()) {
                        FirestoreMappers.toBranchStock(bsSnap)
                    } else null
                    parsedBranchStocksMap[pid] = bs
                    productsWorkMap[pid] = applyBranchStockAndCluster(masterProd, branchId, bs, txCluster)
                }

                val allItemsAreBkl = productsWorkMap.values.all { it.isBkl }
                if (!isCurrentDcManager()) {
                    val nonBklProd = productsWorkMap.values.firstOrNull { !it.isBkl }
                    if (nonBklProd != null) {
                        throw ApiException(
                            "Produk \"${nonBklProd.name}\" bukan BKL (Barang Kirim Langsung). Pembelian non-BKL dilakukan terpusat di Distributor Center (DC) oleh Owner/Admin DC.",
                            code = "FORBIDDEN"
                        )
                    }
                }
                if (!allItemsAreBkl && branch != null && !branch.isHeadOffice) {
                    throw ApiException(
                        "Faktur Supplier non-BKL harus diterima di gudang Distributor Center (Pusat / HO), bukan di cabang retail (${branch.name}). Pindah ke cabang DC atau gunakan Penerimaan PO Induk DC.",
                        code = "FORBIDDEN"
                    )
                }

                val invoiceItems = mutableListOf<SupplierInvoiceItem>()
                val newStockLogs = mutableListOf<StockLog>()
                val stockLogWrites = mutableListOf<Pair<DocumentReference, Map<String, Any>>>()

                var idx = 0
                aggregatedList.forEach { input ->
                    val prod = productsWorkMap[input.productId]!!
                    val factor = input.conversionFactor.coerceAtLeast(1)
                    val resolvedUnit = input.unitName.trim().ifBlank { prod.unit }
                    val baseQty = input.qty * factor
                    val stockBefore = prod.stock
                    val stockAfter = stockBefore + baseQty
                    val prevCostBase = prod.costPrice
                    val nextCostBase = input.unitCostPrice / factor.toDouble()
                    val lineSubtotal = input.qty * input.unitCostPrice

                    val updatedBs = parsedBranchStocksMap[prod.id]?.copy(stock = stockAfter)
                    if (updatedBs != null) {
                        parsedBranchStocksMap[prod.id] = updatedBs
                    }
                    val updatedBaseMaster = prod.copy(
                        stock = stockAfter,
                        costPrice = nextCostBase,
                        sellPrice = prod.masterSellPrice.takeIf { it > 0.0 } ?: prod.sellPrice,
                        additionalUnits = prod.masterAdditionalUnits.ifEmpty { prod.additionalUnits },
                        wholesaleTiers = prod.masterWholesaleTiers.ifEmpty { prod.wholesaleTiers }
                    )
                    productsWorkMap[prod.id] = applyBranchStockAndCluster(
                        master = updatedBaseMaster,
                        branchId = branchId,
                        branchStock = updatedBs ?: BranchStock(
                            id = branchStockDocId(branchId, prod.id),
                            branchId = branchId,
                            branchName = branchName,
                            productId = prod.id,
                            stock = stockAfter,
                            minStock = prod.minStock
                        ),
                        cluster = txCluster
                    )

                    invoiceItems.add(
                        SupplierInvoiceItem(
                            productId = prod.id,
                            sku = prod.sku,
                            productName = prod.name,
                            unit = resolvedUnit,
                            qty = input.qty,
                            costPrice = input.unitCostPrice,
                            previousCostPrice = prevCostBase * factor,
                            subtotal = lineSubtotal,
                            conversionFactor = factor,
                            baseQty = baseQty
                        )
                    )

                    idx++
                    val stkId = scopedDocId("STK", branchId, dateKey, baseStkSeq + idx)
                    val unitDetail = if (factor > 1) " [${input.qty} $resolvedUnit = $baseQty ${prod.unit}]" else ""
                    val logNotes = buildString {
                        append("Faktur ${supplier.name} ($cleanInvoiceNumber)$unitDetail")
                        if (cleanNotes.isNotBlank()) append(" - $cleanNotes")
                    }
                    stockLogWrites.add(
                        db.collection("stock_logs").document(stkId) to mapOf(
                            "id" to stkId,
                            "clientId" to "$clientId-${prod.id}-$idx",
                            "branchId" to branchId,
                            "branchName" to branchName,
                            "businessDate" to activeBusinessDate,
                            "productId" to prod.id,
                            "productName" to prod.name,
                            "sku" to prod.sku,
                            "type" to "IN",
                            "qtyChange" to baseQty,
                            "stockBefore" to stockBefore,
                            "stockAfter" to stockAfter,
                            "referenceId" to invoiceDocId,
                            "notes" to logNotes,
                            "createdBy" to actor,
                            "createdAt" to now,
                            "updatedAt" to now,
                            "isDeleted" to "FALSE",
                            "_dk" to dateKey
                        )
                    )
                    newStockLogs.add(
                        StockLog(
                            id = stkId,
                            branchId = branchId,
                            branchName = branchName,
                            businessDate = activeBusinessDate,
                            productId = prod.id,
                            productName = prod.name,
                            sku = prod.sku,
                            type = "IN",
                            qtyChange = baseQty,
                            stockBefore = stockBefore,
                            stockAfter = stockAfter,
                            notes = logNotes,
                            createdBy = actor,
                            createdAt = now
                        )
                    )
                }

                val updatedProducts = productsWorkMap.values.toList()
                val totalAmount = invoiceItems.sumOf { it.subtotal }
                val totalQty = invoiceItems.sumOf { it.qty }

                val finalPaidAmount = if (!isTempo) {
                    totalAmount
                } else {
                    paidAmountInput.coerceIn(0.0, totalAmount)
                }
                val finalRemainingDebt = (totalAmount - finalPaidAmount).coerceAtLeast(0.0)
                val finalPaymentStatus = when {
                    finalRemainingDebt <= 0.01 -> "PAID"
                    finalPaidAmount > 0.01 -> "PARTIAL"
                    else -> "UNPAID"
                }
                val finalDueDate = if (finalPaymentStatus == "PAID") "" else cleanDueDate

                val cashOutAmount = if (!isTempo) totalAmount else finalPaidAmount
                val shouldWriteExpense = recordAsExpense && cashOutAmount > 0.0
                val expTag = branchCodeTag(branchId)
                val expenseId = if (shouldWriteExpense) {
                    if (expTag.isNotBlank()) "EXP-$expTag-$dateKey-${Random.nextInt(1000, 9999)}"
                    else "EXP-$dateKey-${Random.nextInt(1000, 9999)}"
                } else ""

                // ALL WRITES AFTER READS
                tx.set(
                    fktCounterRef,
                    mapOf("count" to nextFktSeq, "seq" to nextFktSeq, "updatedAt" to now),
                    SetOptions.merge()
                )
                tx.set(
                    stkCounterRef,
                    mapOf("count" to (baseStkSeq + idx), "seq" to (baseStkSeq + idx), "updatedAt" to now),
                    SetOptions.merge()
                )
                updatedProducts.forEach { updProd ->
                    if (branchId.isNotBlank()) {
                        val bsDocId = branchStockDocId(branchId, updProd.id)
                        val existingBs = parsedBranchStocksMap[updProd.id]
                        tx.set(
                            branchStockRefs[updProd.id]!!,
                            mapOf(
                                "id" to bsDocId,
                                "branchId" to branchId,
                                "branchName" to branchName,
                                "productId" to updProd.id,
                                "stock" to updProd.stock,
                                "minStock" to (existingBs?.minStock ?: updProd.minStock),
                                "displayMinCapacity" to (existingBs?.displayMinCapacity ?: 0),
                                "maxStockCapacity" to (existingBs?.maxStockCapacity ?: 0),
                                "pkmQty" to (existingBs?.pkmQty ?: 0),
                                "inTransitQty" to (existingBs?.inTransitQty ?: 0),
                                "isActiveAtBranch" to FirestoreMappers.boolToFlag(existingBs?.isActiveAtBranch ?: true),
                                "updatedAt" to now,
                                "isDeleted" to "FALSE"
                            ),
                            SetOptions.merge()
                        )
                        tx.update(
                            productRefs[updProd.id]!!,
                            mapOf(
                                "costPrice" to updProd.costPrice,
                                "updatedAt" to now
                            )
                        )
                    } else {
                        tx.update(
                            productRefs[updProd.id]!!,
                            mapOf(
                                "stock" to updProd.stock,
                                "costPrice" to updProd.costPrice,
                                "updatedAt" to now
                            )
                        )
                    }
                }
                stockLogWrites.forEach { (ref, mapData) ->
                    tx.set(ref, mapData)
                }

                val invoiceData = mapOf(
                    "id" to invoiceDocId,
                    "clientId" to clientId,
                    "invoiceNumber" to cleanInvoiceNumber,
                    "invoiceDate" to cleanInvoiceDate,
                    "supplierId" to supplier.id,
                    "supplierName" to supplier.name,
                    "branchId" to branchId,
                    "branchName" to branchName,
                    "isBklInvoice" to FirestoreMappers.boolToFlag(allItemsAreBkl),
                    "itemsJson" to FirestoreMappers.encodeSupplierInvoiceItemsToJson(invoiceItems),
                    "totalAmount" to totalAmount,
                    "totalQty" to totalQty,
                    "recordAsExpense" to FirestoreMappers.boolToFlag(shouldWriteExpense),
                    "expenseId" to expenseId,
                    "paymentStatus" to finalPaymentStatus,
                    "paidAmount" to finalPaidAmount,
                    "remainingDebt" to finalRemainingDebt,
                    "dueDate" to finalDueDate,
                    "notes" to cleanNotes,
                    "createdBy" to actor,
                    "createdAt" to now,
                    "updatedAt" to now,
                    "isDeleted" to "FALSE",
                    "_dk" to invCompDate
                )
                tx.set(db.collection("supplier_invoices").document(invoiceDocId), invoiceData)

                val createdExpense = if (shouldWriteExpense) {
                    val dpTag = if (isTempo && finalRemainingDebt > 0.01) " (DP Tempo)" else ""
                    val expDesc = "Faktur ${supplier.name} ($cleanInvoiceNumber)$dpTag" +
                        if (cleanNotes.isNotBlank()) " - $cleanNotes" else ""
                    tx.set(
                        db.collection("expenses").document(expenseId),
                        mapOf(
                            "id" to expenseId,
                            "clientId" to "$clientId-EXP",
                            "branchId" to branchId,
                            "branchName" to branchName,
                            "expenseDate" to cleanInvoiceDate,
                            "category" to "Pembelian Stok",
                            "description" to expDesc,
                            "amount" to cashOutAmount,
                            "notes" to "Faktur Supplier $invoiceDocId",
                            "referenceId" to invoiceDocId,
                            "createdBy" to actor,
                            "createdAt" to now,
                            "updatedAt" to now,
                            "isDeleted" to "FALSE",
                            "_dk" to invCompDate
                        )
                    )
                    Expense(
                        id = expenseId,
                        clientId = "$clientId-EXP",
                        branchId = branchId,
                        branchName = branchName,
                        expenseDate = cleanInvoiceDate,
                        category = "Pembelian Stok",
                        description = expDesc,
                        amount = cashOutAmount,
                        createdBy = actor,
                        createdAt = now
                    )
                } else null

                val createdInvoice = SupplierInvoice(
                    id = invoiceDocId,
                    clientId = clientId,
                    invoiceNumber = cleanInvoiceNumber,
                    invoiceDate = cleanInvoiceDate,
                    supplierId = supplier.id,
                    supplierName = supplier.name,
                    items = invoiceItems,
                    totalAmount = totalAmount,
                    totalQty = totalQty,
                    recordAsExpense = shouldWriteExpense,
                    expenseId = expenseId,
                    paymentStatus = finalPaymentStatus,
                    paidAmount = finalPaidAmount,
                    remainingDebt = finalRemainingDebt,
                    dueDate = finalDueDate,
                    notes = cleanNotes,
                    branchId = branchId,
                    branchName = branchName,
                    isBklInvoice = allItemsAreBkl,
                    createdBy = actor,
                    createdAt = now
                )

                ReceiveSupplierInvoiceResult(
                    invoice = createdInvoice,
                    updatedProducts = updatedProducts,
                    newStockLogs = newStockLogs,
                    createdExpense = createdExpense
                )
            }.await()
        } catch (t: Throwable) {
            throw mapFirestoreException(t)
        }

        // Update local cached products so offline cache reflects new stock & HPP immediately
        val updatedById = result.updatedProducts.associateBy { it.id }
        val refreshedCache = localStore.getCachedProducts().map { p -> updatedById[p.id] ?: p }
        if (refreshedCache.isNotEmpty()) {
            localStore.saveCachedProducts(refreshedCache)
        }
        return result
    }

    suspend fun getSupplierDebtPayments(
        invoiceId: String = "",
        supplierId: String = "",
        isOnline: Boolean = true
    ): List<SupplierDebtPayment> {
        requireAdmin()
        val snap = try {
            db.collection("supplier_debt_payments").getSmart(isOnline)
        } catch (t: Throwable) {
            throw mapFirestoreException(t)
        }
        return snap.documents
            .filterNot { it.isSoftDeleted() }
            .map(FirestoreMappers::toSupplierDebtPayment)
            .filter { pay ->
                val matchInv = invoiceId.isBlank() || pay.invoiceId == invoiceId
                val matchSup = supplierId.isBlank() || pay.supplierId == supplierId
                matchInv && matchSup
            }
            .sortedWith(
                compareByDescending<SupplierDebtPayment> { it.paymentDate.ifBlank { it.createdAt } }
                    .thenByDescending { it.createdAt }
                    .thenByDescending { it.id }
            )
    }

    suspend fun paySupplierInvoiceDebt(
        invoiceId: String,
        amount: Double,
        paymentDate: String,
        paymentMethod: String,
        notes: String,
        recordAsExpense: Boolean,
        isOnline: Boolean = true
    ): PaySupplierDebtResult {
        requireOwner()
        val activePayDay = requireActiveOpenStoreDay(activeBranchId(), isOnline)
        if (!isOnline) {
            throw ApiException(
                "Pelunasan hutang supplier membutuhkan koneksi internet agar status faktur sinkron dengan server.",
                code = "OFFLINE",
                isNetworkError = true
            )
        }
        val activePayBusinessDate = activePayDay.businessDate
        val cleanInvoiceId = invoiceId.trim()
        val cleanPaymentDate = paymentDate.trim().ifBlank { activePayBusinessDate }
        val cleanMethod = paymentMethod.trim().uppercase().ifBlank { "TUNAI" }
        val cleanNotes = notes.trim()

        if (cleanInvoiceId.isBlank()) {
            throw ApiException("Faktur tidak valid.", code = "VALIDATION")
        }
        if (amount <= 0.0) {
            throw ApiException("Nominal pembayaran harus lebih dari Rp 0.", code = "VALIDATION")
        }

        val now = FormatUtils.nowJakartaTimestamp()
        val dateKey = businessDateKey(activePayBusinessDate)
        val payCompDate = FormatUtils.toComparableDateKey(cleanPaymentDate).ifBlank { dateKey }
        val actor = currentUsername()
        val clientId = FormatUtils.generateClientId()
        val branchId = activeBranchId()
        val branchName = activeBranchName()
        val expTag = branchCodeTag(branchId)

        return try {
            db.runTransaction { tx ->
                val invoiceRef = db.collection("supplier_invoices").document(cleanInvoiceId)
                val hutCounterRef = db.collection("_counters").document("HUT_$dateKey")

                val invoiceSnap = tx.get(invoiceRef)
                val hutCounterSnap = tx.get(hutCounterRef)

                if (!invoiceSnap.exists() || invoiceSnap.isSoftDeleted()) {
                    throw ApiException("Faktur supplier tidak ditemukan.", code = "VALIDATION")
                }
                val invoice = FirestoreMappers.toSupplierInvoice(invoiceSnap)
                if (invoice.isPaid) {
                    throw ApiException("Faktur ${invoice.invoiceNumber} sudah berstatus LUNAS.", code = "VALIDATION")
                }
                if (amount > invoice.remainingDebt + 1.0) {
                    throw ApiException(
                        "Nominal bayar melebihi sisa hutang (${FormatUtils.formatRupiah(invoice.remainingDebt)}).",
                        code = "VALIDATION"
                    )
                }

                val appliedAmount = amount.coerceAtMost(invoice.remainingDebt)
                val newPaid = (invoice.paidAmount + appliedAmount).coerceAtMost(invoice.totalAmount)
                val newRemaining = (invoice.remainingDebt - appliedAmount).coerceAtLeast(0.0)
                val newStatus = if (newRemaining <= 0.01) "PAID" else "PARTIAL"

                val nextHutSeq = readCounterSeq(hutCounterSnap) + 1L
                val payDocId = "HUT-$dateKey-${nextHutSeq.toString().padStart(4, '0')}"
                val shouldWriteExpense = recordAsExpense && appliedAmount > 0.0
                val expenseId = if (shouldWriteExpense) {
                    if (expTag.isNotBlank()) "EXP-$expTag-$dateKey-${Random.nextInt(1000, 9999)}"
                    else "EXP-$dateKey-${Random.nextInt(1000, 9999)}"
                } else ""

                // ALL WRITES AFTER READS
                tx.set(
                    hutCounterRef,
                    mapOf("count" to nextHutSeq, "seq" to nextHutSeq, "updatedAt" to now),
                    SetOptions.merge()
                )
                tx.update(
                    invoiceRef,
                    mapOf(
                        "paidAmount" to newPaid,
                        "remainingDebt" to if (newStatus == "PAID") 0.0 else newRemaining,
                        "paymentStatus" to newStatus,
                        "updatedAt" to now
                    )
                )

                val payData = mapOf(
                    "id" to payDocId,
                    "clientId" to clientId,
                    "paymentNumber" to payDocId,
                    "paymentDate" to cleanPaymentDate,
                    "supplierId" to invoice.supplierId,
                    "supplierName" to invoice.supplierName,
                    "invoiceId" to invoice.id,
                    "invoiceNumber" to invoice.invoiceNumber,
                    "amount" to appliedAmount,
                    "paymentMethod" to cleanMethod,
                    "recordAsExpense" to FirestoreMappers.boolToFlag(shouldWriteExpense),
                    "expenseId" to expenseId,
                    "notes" to cleanNotes,
                    "createdBy" to actor,
                    "createdAt" to now,
                    "updatedAt" to now,
                    "isDeleted" to "FALSE",
                    "_dk" to payCompDate
                )
                tx.set(db.collection("supplier_debt_payments").document(payDocId), payData)

                val createdExpense = if (shouldWriteExpense) {
                    val statusTag = if (newStatus == "PAID") "Pelunasan" else "Cicilan"
                    val expDesc = "$statusTag Hutang ${invoice.supplierName} (${invoice.invoiceNumber}) via $cleanMethod" +
                        if (cleanNotes.isNotBlank()) " - $cleanNotes" else ""
                    tx.set(
                        db.collection("expenses").document(expenseId),
                        mapOf(
                            "id" to expenseId,
                            "clientId" to "$clientId-EXP",
                            "branchId" to branchId,
                            "branchName" to branchName,
                            "expenseDate" to cleanPaymentDate,
                            "category" to "Pembayaran Hutang Supplier",
                            "description" to expDesc,
                            "amount" to appliedAmount,
                            "notes" to "Pembayaran Hutang $payDocId / Faktur ${invoice.id}",
                            "referenceId" to payDocId,
                            "createdBy" to actor,
                            "createdAt" to now,
                            "updatedAt" to now,
                            "isDeleted" to "FALSE",
                            "_dk" to payCompDate
                        )
                    )
                    Expense(
                        id = expenseId,
                        clientId = "$clientId-EXP",
                        branchId = branchId,
                        branchName = branchName,
                        expenseDate = cleanPaymentDate,
                        category = "Pembayaran Hutang Supplier",
                        description = expDesc,
                        amount = appliedAmount,
                        createdBy = actor,
                        createdAt = now
                    )
                } else null

                val payment = SupplierDebtPayment(
                    id = payDocId,
                    clientId = clientId,
                    paymentNumber = payDocId,
                    paymentDate = cleanPaymentDate,
                    supplierId = invoice.supplierId,
                    supplierName = invoice.supplierName,
                    invoiceId = invoice.id,
                    invoiceNumber = invoice.invoiceNumber,
                    amount = appliedAmount,
                    paymentMethod = cleanMethod,
                    recordAsExpense = shouldWriteExpense,
                    expenseId = expenseId,
                    notes = cleanNotes,
                    createdBy = actor,
                    createdAt = now
                )

                val updatedInvoice = invoice.copy(
                    paidAmount = newPaid,
                    remainingDebt = if (newStatus == "PAID") 0.0 else newRemaining,
                    paymentStatus = newStatus
                )

                PaySupplierDebtResult(
                    payment = payment,
                    updatedInvoice = updatedInvoice,
                    createdExpense = createdExpense
                )
            }.await()
        } catch (t: Throwable) {
            throw mapFirestoreException(t)
        }
    }

    suspend fun getSupplierReturns(
        keyword: String = "",
        supplierId: String = "",
        isOnline: Boolean = true
    ): List<SupplierReturn> {
        requireAdmin()
        val snap = try {
            db.collection("supplier_returns").getSmart(isOnline)
        } catch (t: Throwable) {
            throw mapFirestoreException(t)
        }
        val kw = keyword.trim().lowercase()
        return snap.documents
            .filterNot { it.isSoftDeleted() }
            .map(FirestoreMappers::toSupplierReturn)
            .filter { ret ->
                val matchSupplier = supplierId.isBlank() || ret.supplierId == supplierId
                val matchKw = kw.isBlank() ||
                    ret.returnNumber.lowercase().contains(kw) ||
                    ret.id.lowercase().contains(kw) ||
                    ret.invoiceNumber.lowercase().contains(kw) ||
                    ret.supplierName.lowercase().contains(kw) ||
                    ret.reason.lowercase().contains(kw) ||
                    ret.notes.lowercase().contains(kw)
                matchSupplier && matchKw
            }
            .sortedWith(
                compareByDescending<SupplierReturn> { it.returnDate.ifBlank { it.createdAt } }
                    .thenByDescending { it.createdAt }
                    .thenByDescending { it.id }
            )
    }

    suspend fun createSupplierReturn(
        supplierId: String,
        invoiceId: String,
        returnDate: String,
        reason: String,
        notes: String,
        items: List<SupplierReturnItemInput>,
        recordAsExpenseRefund: Boolean,
        reduceInvoiceDebt: Boolean = false,
        isOnline: Boolean = true
    ): ReceiveSupplierReturnResult {
        requireAdmin()
        if (!isOnline) {
            throw ApiException(
                "Retur supplier membutuhkan koneksi internet agar stok & riwayat faktur sinkron dengan server.",
                code = "OFFLINE",
                isNetworkError = true
            )
        }
        val cleanSupplierId = supplierId.trim()
        val cleanInvoiceId = invoiceId.trim()
        val rawReturnDate = returnDate.trim()
        val cleanReason = reason.trim()
        val cleanNotes = notes.trim()
        if (cleanSupplierId.isBlank()) {
            throw ApiException("Pilih supplier terlebih dahulu.", code = "VALIDATION")
        }
        if (cleanReason.isBlank() || cleanReason.length > 120) {
            throw ApiException("Alasan retur wajib diisi (maksimal 120 karakter).", code = "VALIDATION")
        }
        val validInputs = items.filter { it.qty > 0 }
        if (validInputs.isEmpty()) {
            throw ApiException("Isi minimal 1 produk dengan Qty Retur lebih dari 0.", code = "VALIDATION")
        }
        if (validInputs.any { it.unitCostPrice < 0.0 }) {
            throw ApiException("Harga retur satuan tidak boleh bernilai negatif.", code = "VALIDATION")
        }

        val aggregatedByKey = linkedMapOf<Pair<String, Int>, SupplierReturnItemInput>()
        validInputs.forEach { entry ->
            val factor = entry.conversionFactor.coerceAtLeast(1)
            val key = entry.productId to factor
            val prev = aggregatedByKey[key]
            aggregatedByKey[key] = if (prev == null) {
                entry.copy(conversionFactor = factor)
            } else {
                prev.copy(qty = prev.qty + entry.qty, unitCostPrice = entry.unitCostPrice)
            }
        }
        val aggregatedList = aggregatedByKey.values.toList()
        val distinctProductIds = aggregatedList.map { it.productId }.distinct()

        // Pre-calculate already returned base qty per product for referenced invoice (queries cannot run inside Firestore transaction)
        val alreadyReturnedByProduct = if (cleanInvoiceId.isNotBlank()) {
            val prevReturnsSnap = try {
                db.collection("supplier_returns")
                    .whereEqualTo("invoiceId", cleanInvoiceId)
                    .get()
                    .await()
            } catch (t: Throwable) {
                throw mapFirestoreException(t)
            }
            val map = mutableMapOf<String, Int>()
            prevReturnsSnap.documents
                .filterNot { it.isSoftDeleted() }
                .map(FirestoreMappers::toSupplierReturn)
                .forEach { ret ->
                    ret.items.forEach { item ->
                        map[item.productId] = (map[item.productId] ?: 0) + item.resolvedBaseQty
                    }
                }
            map.toMap()
        } else {
            emptyMap()
        }

        val now = FormatUtils.nowJakartaTimestamp()
        val actor = currentUsername()
        val clientId = FormatUtils.generateClientId()
        val branch = activeBranch()
        val branchId = activeBranchId()
        val branchName = activeBranchName()
        val activeDay = requireActiveOpenStoreDay(branchId, true)
        val activeBusinessDate = activeDay.businessDate
        val cleanReturnDate = rawReturnDate.ifBlank { activeBusinessDate }
        val dateKey = businessDateKey(activeBusinessDate)
        val retCompDate = FormatUtils.toComparableDateKey(cleanReturnDate).ifBlank { dateKey }
        val clusterId = branch?.clusterId?.trim().orEmpty()
        val cachedCluster = localStore.getCachedPriceClusters().firstOrNull { it.id == clusterId && it.isActive }
        val expTag = branchCodeTag(branchId)

        val supplierRef = db.collection("suppliers").document(cleanSupplierId)
        val invoiceRef = if (cleanInvoiceId.isNotBlank()) {
            db.collection("supplier_invoices").document(cleanInvoiceId)
        } else null
        val rtrCounterRef = db.collection("_counters").document("RTR_$dateKey")
        val stkCounterRef = db.collection("_counters").document(scopedCounterDocId("STK", branchId, dateKey))
        val productRefs = distinctProductIds.associateWith { pid ->
            db.collection("products").document(pid)
        }
        val branchStockRefs = if (branchId.isNotBlank()) {
            distinctProductIds.associateWith { pid ->
                db.collection("branch_stocks").document(branchStockDocId(branchId, pid))
            }
        } else emptyMap()
        val clusterRef = clusterId.takeIf { it.isNotBlank() }?.let { cid ->
            db.collection("price_clusters").document(cid)
        }

        val result = try {
            db.runTransaction { tx ->
                // ALL READS FIRST
                val supplierSnap = tx.get(supplierRef)
                val invoiceSnap = invoiceRef?.let { tx.get(it) }
                val rtrCounterSnap = tx.get(rtrCounterRef)
                val stkCounterSnap = tx.get(stkCounterRef)
                val prodSnaps = productRefs.mapValues { (_, ref) -> tx.get(ref) }
                val branchStockSnaps = branchStockRefs.mapValues { (_, ref) -> tx.get(ref) }
                val clusterSnap = clusterRef?.let { tx.get(it) }

                val txCluster = if (clusterSnap != null && clusterSnap.exists() && !clusterSnap.isSoftDeleted()) {
                    FirestoreMappers.toPriceCluster(clusterSnap).takeIf { it.isActive }
                } else cachedCluster

                if (!supplierSnap.exists() || supplierSnap.isSoftDeleted()) {
                    throw ApiException("Supplier tidak ditemukan.", code = "VALIDATION")
                }
                val supplier = FirestoreMappers.toSupplier(supplierSnap)
                if (!supplier.isActive) {
                    throw ApiException("Supplier \"${supplier.name}\" sedang nonaktif.", code = "VALIDATION")
                }

                val referencedInvoice = if (invoiceSnap != null) {
                    if (!invoiceSnap.exists() || invoiceSnap.isSoftDeleted()) {
                        throw ApiException("Faktur referensi tidak ditemukan.", code = "VALIDATION")
                    }
                    val parsedInv = FirestoreMappers.toSupplierInvoice(invoiceSnap)
                    if (parsedInv.supplierId != supplier.id) {
                        throw ApiException("Faktur tidak sesuai dengan supplier yang dipilih.", code = "VALIDATION")
                    }
                    parsedInv
                } else null

                val invoiceBaseQtyByProduct = referencedInvoice?.items
                    ?.groupBy { it.productId }
                    ?.mapValues { (_, list) -> list.sumOf { it.resolvedBaseQty } }
                    ?: emptyMap()

                val nextRtrSeq = readCounterSeq(rtrCounterSnap) + 1L
                val returnDocId = "RTR-$dateKey-${nextRtrSeq.toString().padStart(4, '0')}"
                val baseStkSeq = readCounterSeq(stkCounterSnap)

                val parsedBranchStocksMap = mutableMapOf<String, BranchStock?>()
                val productsWorkMap = mutableMapOf<String, Product>()
                distinctProductIds.forEach { pid ->
                    val pSnap = prodSnaps[pid]
                    if (pSnap == null || !pSnap.exists() || pSnap.isSoftDeleted()) {
                        throw ApiException("Produk dengan ID $pid tidak ditemukan.", code = "VALIDATION")
                    }
                    val masterProd = FirestoreMappers.toProduct(pSnap)
                    val bsSnap = branchStockSnaps[pid]
                    val bs = if (bsSnap != null && bsSnap.exists() && !bsSnap.isSoftDeleted()) {
                        FirestoreMappers.toBranchStock(bsSnap)
                    } else null
                    parsedBranchStocksMap[pid] = bs
                    productsWorkMap[pid] = applyBranchStockAndCluster(masterProd, branchId, bs, txCluster)
                }

                val requestedBaseByProduct = mutableMapOf<String, Int>()
                aggregatedList.forEach { input ->
                    val factor = input.conversionFactor.coerceAtLeast(1)
                    requestedBaseByProduct[input.productId] =
                        (requestedBaseByProduct[input.productId] ?: 0) + (input.qty * factor)
                }

                requestedBaseByProduct.forEach { (pid, totalReturnBaseQty) ->
                    val prod = productsWorkMap[pid]!!
                    if (referencedInvoice != null) {
                        val invBaseQty = invoiceBaseQtyByProduct[pid] ?: 0
                        if (invBaseQty <= 0) {
                            throw ApiException(
                                "Produk \"${prod.name}\" tidak terdapat pada faktur ${referencedInvoice.invoiceNumber}.",
                                code = "VALIDATION"
                            )
                        }
                        val alreadyReturnedBase = alreadyReturnedByProduct[pid] ?: 0
                        val remainingOnInvoice = (invBaseQty - alreadyReturnedBase).coerceAtLeast(0)
                        if (totalReturnBaseQty > remainingOnInvoice) {
                            throw ApiException(
                                "Qty retur \"${prod.name}\" ($totalReturnBaseQty ${prod.unit}) melebihi sisa faktur ($remainingOnInvoice ${prod.unit}).",
                                code = "VALIDATION"
                            )
                        }
                    }
                    if (totalReturnBaseQty > prod.stock) {
                        throw ApiException(
                            "Stok \"${prod.name}\" tidak cukup untuk retur (tersedia ${prod.stock} ${prod.unit}, diminta $totalReturnBaseQty ${prod.unit}).",
                            code = "VALIDATION"
                        )
                    }
                }

                val returnItems = mutableListOf<SupplierReturnItem>()
                val newStockLogs = mutableListOf<StockLog>()
                val stockLogWrites = mutableListOf<Pair<DocumentReference, Map<String, Any>>>()

                var idx = 0
                aggregatedList.forEach { input ->
                    val prod = productsWorkMap[input.productId]!!
                    val factor = input.conversionFactor.coerceAtLeast(1)
                    val resolvedUnit = input.unitName.trim().ifBlank { prod.unit }
                    val baseQty = input.qty * factor
                    val stockBefore = prod.stock
                    val stockAfter = stockBefore - baseQty
                    val lineSubtotal = input.qty * input.unitCostPrice

                    productsWorkMap[prod.id] = prod.copy(stock = stockAfter)

                    returnItems.add(
                        SupplierReturnItem(
                            productId = prod.id,
                            sku = prod.sku,
                            productName = prod.name,
                            unit = resolvedUnit,
                            qty = input.qty,
                            costPrice = input.unitCostPrice,
                            subtotal = lineSubtotal,
                            conversionFactor = factor,
                            baseQty = baseQty
                        )
                    )

                    idx++
                    val stkId = scopedDocId("STK", branchId, dateKey, baseStkSeq + idx)
                    val invRefPart = if (referencedInvoice != null) {
                        " / ${referencedInvoice.invoiceNumber.ifBlank { referencedInvoice.id }}"
                    } else ""
                    val unitDetail = if (factor > 1) " [${input.qty} $resolvedUnit = $baseQty ${prod.unit}]" else ""
                    val logNotes = buildString {
                        append("Retur ke ${supplier.name} ($returnDocId$invRefPart)$unitDetail - $cleanReason")
                        if (cleanNotes.isNotBlank()) append(" ($cleanNotes)")
                    }
                    stockLogWrites.add(
                        db.collection("stock_logs").document(stkId) to mapOf(
                            "id" to stkId,
                            "clientId" to "$clientId-${prod.id}-$idx",
                            "branchId" to branchId,
                            "branchName" to branchName,
                            "businessDate" to activeBusinessDate,
                            "productId" to prod.id,
                            "productName" to prod.name,
                            "sku" to prod.sku,
                            "type" to "OUT",
                            "qtyChange" to -baseQty,
                            "stockBefore" to stockBefore,
                            "stockAfter" to stockAfter,
                            "referenceId" to returnDocId,
                            "notes" to logNotes,
                            "createdBy" to actor,
                            "createdAt" to now,
                            "updatedAt" to now,
                            "isDeleted" to "FALSE",
                            "_dk" to dateKey
                        )
                    )
                    newStockLogs.add(
                        StockLog(
                            id = stkId,
                            branchId = branchId,
                            branchName = branchName,
                            businessDate = activeBusinessDate,
                            productId = prod.id,
                            productName = prod.name,
                            sku = prod.sku,
                            type = "OUT",
                            qtyChange = -baseQty,
                            stockBefore = stockBefore,
                            stockAfter = stockAfter,
                            notes = logNotes,
                            createdBy = actor,
                            createdAt = now
                        )
                    )
                }

                val updatedProducts = productsWorkMap.values.toList()
                val totalAmount = returnItems.sumOf { it.subtotal }
                val totalQty = returnItems.sumOf { it.qty }

                val debtDeductionAmount = if (
                    referencedInvoice != null &&
                    reduceInvoiceDebt &&
                    referencedInvoice.remainingDebt > 0.01 &&
                    totalAmount > 0.0
                ) {
                    totalAmount.coerceAtMost(referencedInvoice.remainingDebt)
                } else 0.0

                val updatedInvoice = if (referencedInvoice != null && debtDeductionAmount > 0.0 && invoiceRef != null) {
                    val newDebt = (referencedInvoice.remainingDebt - debtDeductionAmount).coerceAtLeast(0.0)
                    val newStatus = when {
                        newDebt <= 0.01 -> "PAID"
                        referencedInvoice.paidAmount > 0.01 -> "PARTIAL"
                        else -> "UNPAID"
                    }
                    referencedInvoice.copy(
                        remainingDebt = if (newStatus == "PAID") 0.0 else newDebt,
                        paymentStatus = newStatus
                    )
                } else null

                val cashRefundAmount = if (debtDeductionAmount > 0.0) {
                    (totalAmount - debtDeductionAmount).coerceAtLeast(0.0)
                } else {
                    totalAmount
                }
                val shouldWriteExpenseRefund = recordAsExpenseRefund && cashRefundAmount > 0.01
                val settlementType = when {
                    debtDeductionAmount > 0.0 && shouldWriteExpenseRefund -> "DEBT_AND_CASH"
                    debtDeductionAmount > 0.0 -> "DEBT_DEDUCTION"
                    shouldWriteExpenseRefund -> "CASH_REFUND"
                    else -> "STOCK_ONLY"
                }
                val expenseId = if (shouldWriteExpenseRefund) {
                    if (expTag.isNotBlank()) "EXP-$expTag-$dateKey-${Random.nextInt(1000, 9999)}"
                    else "EXP-$dateKey-${Random.nextInt(1000, 9999)}"
                } else ""

                // ALL WRITES AFTER READS
                tx.set(
                    rtrCounterRef,
                    mapOf("count" to nextRtrSeq, "seq" to nextRtrSeq, "updatedAt" to now),
                    SetOptions.merge()
                )
                tx.set(
                    stkCounterRef,
                    mapOf("count" to (baseStkSeq + idx), "seq" to (baseStkSeq + idx), "updatedAt" to now),
                    SetOptions.merge()
                )
                updatedProducts.forEach { updProd ->
                    if (branchId.isNotBlank()) {
                        val bsDocId = branchStockDocId(branchId, updProd.id)
                        val existingBs = parsedBranchStocksMap[updProd.id]
                        tx.set(
                            branchStockRefs[updProd.id]!!,
                            mapOf(
                                "id" to bsDocId,
                                "branchId" to branchId,
                                "branchName" to branchName,
                                "productId" to updProd.id,
                                "stock" to updProd.stock,
                                "minStock" to (existingBs?.minStock ?: updProd.minStock),
                                "displayMinCapacity" to (existingBs?.displayMinCapacity ?: 0),
                                "maxStockCapacity" to (existingBs?.maxStockCapacity ?: 0),
                                "pkmQty" to (existingBs?.pkmQty ?: 0),
                                "inTransitQty" to (existingBs?.inTransitQty ?: 0),
                                "isActiveAtBranch" to FirestoreMappers.boolToFlag(existingBs?.isActiveAtBranch ?: true),
                                "updatedAt" to now,
                                "isDeleted" to "FALSE"
                            ),
                            SetOptions.merge()
                        )
                    } else {
                        tx.update(
                            productRefs[updProd.id]!!,
                            mapOf(
                                "stock" to updProd.stock,
                                "updatedAt" to now
                            )
                        )
                    }
                }
                stockLogWrites.forEach { (ref, mapData) ->
                    tx.set(ref, mapData)
                }
                if (updatedInvoice != null && invoiceRef != null) {
                    tx.update(
                        invoiceRef,
                        mapOf(
                            "remainingDebt" to updatedInvoice.remainingDebt,
                            "paymentStatus" to updatedInvoice.paymentStatus,
                            "updatedAt" to now
                        )
                    )
                }

                val invoiceIdVal = referencedInvoice?.id.orEmpty()
                val invoiceNumberVal = referencedInvoice?.invoiceNumber?.ifBlank { referencedInvoice.id }.orEmpty()
                val returnData = mapOf(
                    "id" to returnDocId,
                    "clientId" to clientId,
                    "returnNumber" to returnDocId,
                    "returnDate" to cleanReturnDate,
                    "supplierId" to supplier.id,
                    "supplierName" to supplier.name,
                    "invoiceId" to invoiceIdVal,
                    "invoiceNumber" to invoiceNumberVal,
                    "itemsJson" to FirestoreMappers.encodeSupplierReturnItemsToJson(returnItems),
                    "totalAmount" to totalAmount,
                    "totalQty" to totalQty,
                    "reason" to cleanReason,
                    "notes" to cleanNotes,
                    "recordAsExpenseRefund" to FirestoreMappers.boolToFlag(shouldWriteExpenseRefund),
                    "settlementType" to settlementType,
                    "debtDeductionAmount" to debtDeductionAmount,
                    "expenseId" to expenseId,
                    "createdBy" to actor,
                    "createdAt" to now,
                    "updatedAt" to now,
                    "isDeleted" to "FALSE",
                    "_dk" to retCompDate
                )
                tx.set(db.collection("supplier_returns").document(returnDocId), returnData)

                val createdExpense = if (shouldWriteExpenseRefund) {
                    val invPart = if (invoiceNumberVal.isNotBlank()) " / $invoiceNumberVal" else ""
                    val expDesc = "Refund Retur ${supplier.name} ($returnDocId$invPart) - $cleanReason"
                    tx.set(
                        db.collection("expenses").document(expenseId),
                        mapOf(
                            "id" to expenseId,
                            "clientId" to "$clientId-EXP",
                            "branchId" to branchId,
                            "branchName" to branchName,
                            "expenseDate" to cleanReturnDate,
                            "category" to "Retur Pembelian Stok",
                            "description" to expDesc,
                            "amount" to -cashRefundAmount,
                            "notes" to "Retur Supplier $returnDocId",
                            "referenceId" to returnDocId,
                            "createdBy" to actor,
                            "createdAt" to now,
                            "updatedAt" to now,
                            "isDeleted" to "FALSE",
                            "_dk" to retCompDate
                        )
                    )
                    Expense(
                        id = expenseId,
                        clientId = "$clientId-EXP",
                        branchId = branchId,
                        branchName = branchName,
                        expenseDate = cleanReturnDate,
                        category = "Retur Pembelian Stok",
                        description = expDesc,
                        amount = -cashRefundAmount,
                        createdBy = actor,
                        createdAt = now
                    )
                } else null

                val createdReturn = SupplierReturn(
                    id = returnDocId,
                    clientId = clientId,
                    returnNumber = returnDocId,
                    returnDate = cleanReturnDate,
                    supplierId = supplier.id,
                    supplierName = supplier.name,
                    invoiceId = invoiceIdVal,
                    invoiceNumber = invoiceNumberVal,
                    items = returnItems,
                    totalAmount = totalAmount,
                    totalQty = totalQty,
                    reason = cleanReason,
                    notes = cleanNotes,
                    recordAsExpenseRefund = shouldWriteExpenseRefund,
                    settlementType = settlementType,
                    debtDeductionAmount = debtDeductionAmount,
                    expenseId = expenseId,
                    createdBy = actor,
                    createdAt = now
                )

                ReceiveSupplierReturnResult(
                    supplierReturn = createdReturn,
                    updatedProducts = updatedProducts,
                    newStockLogs = newStockLogs,
                    createdExpense = createdExpense,
                    updatedInvoice = updatedInvoice
                )
            }.await()
        } catch (t: Throwable) {
            throw mapFirestoreException(t)
        }

        val updatedById = result.updatedProducts.associateBy { it.id }
        val refreshedCache = localStore.getCachedProducts().map { p -> updatedById[p.id] ?: p }
        if (refreshedCache.isNotEmpty()) {
            localStore.saveCachedProducts(refreshedCache)
        }
        return result
    }

    suspend fun importProductsAndSuppliers(
        productPayloads: List<ImportProductPayload>,
        supplierPayloads: List<ImportSupplierPayload>,
        duplicateMode: ImportDuplicateMode,
        isOnline: Boolean
    ): BulkImportResult {
        requireDcManager()
        if (!isOnline) {
            throw ApiException(
                "Impor Excel/CSV membutuhkan koneksi internet agar data produk & supplier tersimpan ke server.",
                code = "OFFLINE",
                isNetworkError = true
            )
        }
        if (productPayloads.isEmpty() && supplierPayloads.isEmpty()) {
            throw ApiException("Tidak ada data valid untuk diimpor.", code = "VALIDATION")
        }

        val now = FormatUtils.nowJakartaTimestamp()
        val dateKey = FormatUtils.todayDateKey()
        val actor = currentUsername()
        val dcBranch = resolveHeadOfficeBranch(true)
            ?: throw ApiException(
                "Buat cabang Pusat / Distributor Center (Head Office) terlebih dahulu sebelum mengimpor katalog produk.",
                code = "VALIDATION"
            )
        val currentActiveBranch = activeBranch()
        if (currentActiveBranch != null && currentActiveBranch.id != dcBranch.id && !currentActiveBranch.isHeadOffice) {
            throw ApiException(
                "Impor katalog & stok awal hanya dapat dilakukan di cabang Pusat / DC (${dcBranch.name}) agar cabang retail tetap mulai dari 0 SKU. Silakan ganti cabang aktif ke ${dcBranch.name} terlebih dahulu.",
                code = "VALIDATION"
            )
        }
        val branch = currentActiveBranch ?: dcBranch
        val branchId = dcBranch.id
        val branchName = dcBranch.name
        val activeImportDay = requireActiveOpenStoreDay(branchId, true)
        val activeBusinessDate = activeImportDay.businessDate
        val importDateKey = businessDateKey(activeBusinessDate)

        try {
            val prodSnap = db.collection("products").getSmart(true)
            val supSnap = db.collection("suppliers").getSmart(true)
            val existingBranchStocks = if (branchId.isNotBlank()) {
                resolveBranchStocksMap(branchId, isOnline = true)
            } else emptyMap()

            val existingProducts = prodSnap.documents
                .filterNot { it.isSoftDeleted() }
                .map(FirestoreMappers::toProduct)
            val existingBySku = existingProducts
                .filter { it.sku.isNotBlank() }
                .associateBy { it.sku.trim().lowercase() }
                .toMutableMap()

            val existingSuppliers = supSnap.documents
                .filterNot { it.isSoftDeleted() }
                .map(FirestoreMappers::toSupplier)
            val existingSupplierByName = existingSuppliers
                .filter { it.name.isNotBlank() }
                .associateBy { it.name.trim().lowercase() }
                .toMutableMap()

            val operations = mutableListOf<Pair<DocumentReference, Map<String, Any>>>()
            val skuToProductId = mutableMapOf<String, String>()
            existingProducts.forEach { p ->
                if (p.sku.isNotBlank()) skuToProductId[p.sku.trim().lowercase()] = p.id
            }

            // Collect supplier -> linked SKU strings from both product rows and supplier rows
            val supplierLinkedSkusMap = linkedMapOf<String, MutableSet<String>>()
            supplierPayloads.forEach { sup ->
                val key = sup.name.trim().lowercase()
                if (key.isNotBlank()) {
                    val set = supplierLinkedSkusMap.getOrPut(key) { linkedSetOf() }
                    sup.linkedSkus.forEach { sku ->
                        if (sku.isNotBlank()) set.add(sku.trim().lowercase())
                    }
                }
            }
            productPayloads.forEach { prod ->
                val supKey = prod.supplierName.trim().lowercase()
                val skuKey = prod.sku.trim().lowercase()
                if (supKey.isNotBlank() && skuKey.isNotBlank()) {
                    supplierLinkedSkusMap.getOrPut(supKey) { linkedSetOf() }.add(skuKey)
                }
            }

            var createdProducts = 0
            var updatedProducts = 0
            val stockLogEntries = mutableListOf<Pair<Product, Int>>() // (product, initialStock)

            productPayloads.forEach { input ->
                val skuKey = input.sku.trim().lowercase()
                val existing = if (skuKey.isNotBlank()) existingBySku[skuKey] else null
                val cleanedUnits = input.additionalUnits
                    .filter { it.unitName.isNotBlank() && it.conversionFactor >= 2 }
                    .distinctBy { it.unitName.trim().lowercase() }
                val cleanedTiers = input.wholesaleTiers
                    .filter { it.minQty >= 2 && it.unitPrice > 0.0 }
                    .distinctBy { it.minQty }
                    .sortedBy { it.minQty }

                if (existing == null) {
                    val newId = generateMasterId("PRD")
                    val clientId = FormatUtils.generateClientId()
                    val cleanUnit = input.unit.trim().ifBlank { "pcs" }
                    val cleanCat = input.category.trim().ifBlank { "Umum" }
                    val safeStock = input.stock.coerceAtLeast(0)
                    val safeMinStock = input.minStock.coerceAtLeast(0)
                    val safeMinor = input.minorQty.coerceAtLeast(1)
                    val safeDisplayMin = input.displayMinCapacity.coerceAtLeast(0)
                    val safeMaxCap = input.maxStockCapacity.coerceAtLeast(0)
                    val safePkm = input.pkmQty.coerceAtLeast(0)
                    val safeLead = input.leadTimeDays.coerceIn(1, 60)
                    val safeSafety = input.safetyStockDays.coerceIn(0, 30)
                    val safeShelf = input.shelfLifeDays.coerceAtLeast(0)
                    val safeWindow = input.pkmWindowDays.coerceIn(7, 90)
                    val safeMinItemOrder = input.minItemOrderQty.coerceAtLeast(1)
                    val data = mapOf(
                        "id" to newId,
                        "clientId" to clientId,
                        "sku" to input.sku.trim(),
                        "name" to input.name.trim(),
                        "category" to cleanCat,
                        "costPrice" to input.costPrice.coerceAtLeast(0.0),
                        "sellPrice" to input.sellPrice.coerceAtLeast(0.0),
                        "stock" to safeStock,
                        "minStock" to safeMinStock,
                        "unit" to cleanUnit,
                        "isBkl" to FirestoreMappers.boolToFlag(input.isBkl),
                        "minorQty" to safeMinor,
                        "displayMinCapacity" to safeDisplayMin,
                        "maxStockCapacity" to safeMaxCap,
                        "leadTimeDays" to safeLead,
                        "safetyStockDays" to safeSafety,
                        "shelfLifeDays" to safeShelf,
                        "pkmWindowDays" to safeWindow,
                        "minItemOrderQty" to safeMinItemOrder,
                        "skipBelowMinor" to FirestoreMappers.boolToFlag(input.skipBelowMinor),
                        "additionalUnitsJson" to FirestoreMappers.encodeAdditionalUnitsToJson(cleanedUnits),
                        "wholesaleTiersJson" to FirestoreMappers.encodeWholesaleTiersToJson(cleanedTiers),
                        "isActive" to FirestoreMappers.boolToFlag(input.isActive),
                        "createdAt" to now,
                        "updatedAt" to now,
                        "isDeleted" to "FALSE"
                    )
                    operations.add(db.collection("products").document(newId) to data)
                    if (branchId.isNotBlank()) {
                        val bsDocId = branchStockDocId(branchId, newId)
                        operations.add(
                            db.collection("branch_stocks").document(bsDocId) to mapOf(
                                "id" to bsDocId,
                                "branchId" to branchId,
                                "branchName" to branchName,
                                "productId" to newId,
                                "stock" to safeStock,
                                "reservedQty" to 0,
                                "badStockQty" to 0,
                                "minStock" to safeMinStock,
                                "displayMinCapacity" to safeDisplayMin,
                                "maxStockCapacity" to safeMaxCap,
                                "pkmQty" to safePkm,
                                "leadTimeDays" to safeLead,
                                "safetyStockDays" to safeSafety,
                                "shelfLifeDays" to safeShelf,
                                "pkmWindowDays" to safeWindow,
                                "minItemOrderQty" to safeMinItemOrder,
                                "skipBelowMinor" to FirestoreMappers.boolToFlag(input.skipBelowMinor),
                                "avgDailySales" to 0.0,
                                "pkmUpdatedAt" to now,
                                "inTransitQty" to 0,
                                "isActiveAtBranch" to "TRUE",
                                "updatedAt" to now,
                                "isDeleted" to "FALSE"
                            )
                        )
                    }
                    val newProd = Product(
                        id = newId,
                        clientId = clientId,
                        sku = input.sku.trim(),
                        name = input.name.trim(),
                        category = cleanCat,
                        costPrice = input.costPrice.coerceAtLeast(0.0),
                        sellPrice = input.sellPrice.coerceAtLeast(0.0),
                        stock = safeStock,
                        minStock = safeMinStock,
                        unit = cleanUnit,
                        isActive = input.isActive,
                        additionalUnits = cleanedUnits,
                        wholesaleTiers = cleanedTiers,
                        isBkl = input.isBkl,
                        minorQty = safeMinor,
                        displayMinCapacity = safeDisplayMin,
                        maxStockCapacity = safeMaxCap,
                        pkmQty = safePkm,
                        leadTimeDays = safeLead,
                        safetyStockDays = safeSafety,
                        shelfLifeDays = safeShelf,
                        pkmWindowDays = safeWindow,
                        minItemOrderQty = safeMinItemOrder,
                        skipBelowMinor = input.skipBelowMinor
                    )
                    if (skuKey.isNotBlank()) {
                        skuToProductId[skuKey] = newId
                        existingBySku[skuKey] = newProd
                    }
                    if (safeStock > 0) {
                        stockLogEntries.add(newProd to safeStock)
                    }
                    createdProducts++
                } else {
                    if (skuKey.isNotBlank()) skuToProductId[skuKey] = existing.id
                    if (duplicateMode != ImportDuplicateMode.SKIP_EXISTING) {
                        val prevBs = existingBranchStocks[existing.id]
                        val currentBranchStock = prevBs?.stock ?: existing.stock
                        val finalStock = if (duplicateMode == ImportDuplicateMode.UPDATE_WITH_STOCK) {
                            input.stock.coerceAtLeast(0)
                        } else {
                            currentBranchStock
                        }
                        val safeMinStock = input.minStock.coerceAtLeast(0)
                        val safeMinor = input.minorQty.coerceAtLeast(1)
                        val safeDisplayMin = input.displayMinCapacity.coerceAtLeast(0)
                        val safeMaxCap = input.maxStockCapacity.coerceAtLeast(0)
                        val safePkm = input.pkmQty.coerceAtLeast(0)
                        val safeLead = input.leadTimeDays.coerceIn(1, 60)
                        val safeSafety = input.safetyStockDays.coerceIn(0, 30)
                        val safeShelf = input.shelfLifeDays.coerceAtLeast(0)
                        val safeWindow = input.pkmWindowDays.coerceIn(7, 90)
                        val safeMinItemOrder = input.minItemOrderQty.coerceAtLeast(1)
                        val cleanUnit = input.unit.trim().ifBlank { existing.unit }
                        val cleanCat = input.category.trim().ifBlank { existing.category }
                        val finalUnits = if (cleanedUnits.isNotEmpty()) cleanedUnits else existing.additionalUnits
                        val finalTiers = if (cleanedTiers.isNotEmpty()) cleanedTiers else existing.wholesaleTiers
                        val data = mutableMapOf<String, Any>(
                            "name" to input.name.trim().ifBlank { existing.name },
                            "category" to cleanCat,
                            "costPrice" to input.costPrice.coerceAtLeast(0.0),
                            "sellPrice" to input.sellPrice.coerceAtLeast(0.0),
                            "minStock" to safeMinStock,
                            "unit" to cleanUnit,
                            "isBkl" to FirestoreMappers.boolToFlag(input.isBkl),
                            "minorQty" to safeMinor,
                            "displayMinCapacity" to safeDisplayMin,
                            "maxStockCapacity" to safeMaxCap,
                            "leadTimeDays" to safeLead,
                            "safetyStockDays" to safeSafety,
                            "shelfLifeDays" to safeShelf,
                            "pkmWindowDays" to safeWindow,
                            "minItemOrderQty" to safeMinItemOrder,
                            "skipBelowMinor" to FirestoreMappers.boolToFlag(input.skipBelowMinor),
                            "additionalUnitsJson" to FirestoreMappers.encodeAdditionalUnitsToJson(finalUnits),
                            "wholesaleTiersJson" to FirestoreMappers.encodeWholesaleTiersToJson(finalTiers),
                            "isActive" to FirestoreMappers.boolToFlag(input.isActive),
                            "updatedAt" to now,
                            "isDeleted" to "FALSE"
                        )
                        if (branchId.isBlank()) {
                            data["stock"] = finalStock
                        } else {
                            val bsDocId = branchStockDocId(branchId, existing.id)
                            operations.add(
                                db.collection("branch_stocks").document(bsDocId) to mapOf(
                                    "id" to bsDocId,
                                    "branchId" to branchId,
                                    "branchName" to branchName,
                                    "productId" to existing.id,
                                    "stock" to finalStock,
                                    "reservedQty" to (prevBs?.reservedQty ?: 0),
                                    "badStockQty" to (prevBs?.badStockQty ?: 0),
                                    "minStock" to safeMinStock,
                                    "displayMinCapacity" to safeDisplayMin,
                                    "maxStockCapacity" to safeMaxCap,
                                    "pkmQty" to safePkm,
                                    "leadTimeDays" to safeLead,
                                    "safetyStockDays" to safeSafety,
                                    "shelfLifeDays" to safeShelf,
                                    "pkmWindowDays" to safeWindow,
                                    "minItemOrderQty" to safeMinItemOrder,
                                    "skipBelowMinor" to FirestoreMappers.boolToFlag(input.skipBelowMinor),
                                    "avgDailySales" to (prevBs?.avgDailySales ?: 0.0),
                                    "pkmUpdatedAt" to now,
                                    "inTransitQty" to (prevBs?.inTransitQty ?: 0),
                                    "isActiveAtBranch" to FirestoreMappers.boolToFlag(prevBs?.isActiveAtBranch ?: true),
                                    "updatedAt" to now,
                                    "isDeleted" to "FALSE"
                                )
                            )
                        }
                        operations.add(db.collection("products").document(existing.id) to data)
                        updatedProducts++
                    }
                }
            }

            if (stockLogEntries.isNotEmpty()) {
                val stkCounterRef = db.collection("_counters").document(scopedCounterDocId("STK", branchId, importDateKey))
                val stkSnap = stkCounterRef.get().await()
                val baseStkSeq = readCounterSeq(stkSnap)
                stockLogEntries.forEachIndexed { idx, (prod, qty) ->
                    val stkId = scopedDocId("STK", branchId, importDateKey, baseStkSeq + idx + 1L)
                    operations.add(
                        db.collection("stock_logs").document(stkId) to mapOf(
                            "id" to stkId,
                            "clientId" to FormatUtils.generateClientId(),
                            "branchId" to branchId,
                            "branchName" to branchName,
                            "businessDate" to activeBusinessDate,
                            "productId" to prod.id,
                            "productName" to prod.name,
                            "sku" to prod.sku,
                            "type" to "IN",
                            "qtyChange" to qty,
                            "stockBefore" to 0,
                            "stockAfter" to qty,
                            "referenceId" to "IMPORT",
                            "notes" to "Impor awal produk (${prod.sku})",
                            "createdBy" to actor,
                            "createdAt" to now,
                            "updatedAt" to now,
                            "isDeleted" to "FALSE",
                            "_dk" to importDateKey
                        )
                    )
                }
                operations.add(
                    stkCounterRef to mapOf(
                        "count" to (baseStkSeq + stockLogEntries.size),
                        "seq" to (baseStkSeq + stockLogEntries.size),
                        "updatedAt" to now
                    )
                )
            }

            // Build merged supplier list (explicit supplier payloads + supplier names found on product rows)
            val supplierInputsByKey = linkedMapOf<String, ImportSupplierPayload>()
            supplierPayloads.forEach { sup ->
                val key = sup.name.trim().lowercase()
                if (key.isNotBlank()) supplierInputsByKey[key] = sup
            }
            supplierLinkedSkusMap.keys.forEach { supKey ->
                if (!supplierInputsByKey.containsKey(supKey)) {
                    val originalName = productPayloads
                        .firstOrNull { it.supplierName.trim().lowercase() == supKey }
                        ?.supplierName?.trim().orEmpty()
                    if (originalName.isNotBlank()) {
                        supplierInputsByKey[supKey] = ImportSupplierPayload(name = originalName)
                    }
                }
            }

            var createdSuppliers = 0
            var updatedSuppliers = 0

            supplierInputsByKey.forEach { (supKey, supInput) ->
                val resolvedLinkedIds = supplierLinkedSkusMap[supKey]
                    .orEmpty()
                    .mapNotNull { skuKey -> skuToProductId[skuKey] }
                    .distinct()
                val existingSup = existingSupplierByName[supKey]
                if (existingSup == null) {
                    val newSupId = generateMasterId("SUP")
                    val data = mapOf(
                        "id" to newSupId,
                        "clientId" to FormatUtils.generateClientId(),
                        "name" to supInput.name.trim(),
                        "phone" to supInput.phone.trim(),
                        "address" to supInput.address.trim(),
                        "notes" to supInput.notes.trim(),
                        "productIds" to resolvedLinkedIds,
                        "isActive" to "TRUE",
                        "createdAt" to now,
                        "updatedAt" to now,
                        "isDeleted" to "FALSE"
                    )
                    operations.add(db.collection("suppliers").document(newSupId) to data)
                    createdSuppliers++
                } else {
                    val mergedIds = (existingSup.productIds + resolvedLinkedIds).distinct()
                    val data = mutableMapOf<String, Any>(
                        "productIds" to mergedIds,
                        "updatedAt" to now,
                        "isDeleted" to "FALSE"
                    )
                    if (supInput.phone.isNotBlank()) data["phone"] = supInput.phone.trim()
                    if (supInput.address.isNotBlank()) data["address"] = supInput.address.trim()
                    if (supInput.notes.isNotBlank()) data["notes"] = supInput.notes.trim()
                    operations.add(db.collection("suppliers").document(existingSup.id) to data)
                    updatedSuppliers++
                }
            }

            // Execute in safe WriteBatch chunks (max 400 ops per batch)
            operations.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { (ref, data) ->
                    batch.set(ref, data, SetOptions.merge())
                }
                batch.commit().await()
            }

            // Refresh local product cache merged with active branch stocks & cluster pricing
            val refreshedSnap = db.collection("products").getSmart(true)
            val refreshedBranchStocks = if (branchId.isNotBlank()) {
                resolveBranchStocksMap(branchId, isOnline = true)
            } else emptyMap()
            val refreshedCluster = resolveClusterForBranch(branch, isOnline = true)
            val refreshedList = refreshedSnap.documents
                .filterNot { it.isSoftDeleted() }
                .map { doc ->
                    val master = FirestoreMappers.toProduct(doc)
                    applyBranchStockAndCluster(
                        master = master,
                        branchId = branchId,
                        branchStock = refreshedBranchStocks[master.id],
                        cluster = refreshedCluster
                    )
                }
                .sortedBy { it.name.lowercase() }
            localStore.saveCachedProducts(refreshedList)

            return BulkImportResult(
                createdProducts = createdProducts,
                updatedProducts = updatedProducts,
                createdSuppliers = createdSuppliers,
                updatedSuppliers = updatedSuppliers
            )
        } catch (t: Throwable) {
            throw mapFirestoreException(t)
        }
    }

    // ==================== STORE DAY (SOD / EOD / SAFE DROP) ====================

    private fun storeDayDocId(branchId: String, businessDate: String): String {
        val cleanBranch = branchId.trim().ifBlank { "DEFAULT" }
        val cleanDate = businessDate.trim().ifBlank { FormatUtils.todayApiDate() }
        return "${cleanBranch}__$cleanDate"
    }

    private fun storeDayToMap(day: StoreDay): Map<String, Any> {
        return mapOf(
            "id" to day.id,
            "branchId" to day.branchId,
            "branchName" to day.branchName,
            "businessDate" to day.businessDate,
            "sodStatus" to day.sodStatus,
            "eodStatus" to day.eodStatus,
            "openedBy" to day.openedBy,
            "openedAt" to day.openedAt,
            "openingSafeCash" to day.openingSafeCash,
            "deviceChecked" to FirestoreMappers.boolToFlag(day.deviceChecked),
            "stockValidated" to FirestoreMappers.boolToFlag(day.stockValidated),
            "syncMode" to day.syncMode,
            "overrideReason" to day.overrideReason,
            "briefingNotes" to day.briefingNotes,
            "activeSkuCount" to day.activeSkuCount,
            "lowStockSkuCount" to day.lowStockSkuCount,
            "inTransitSkuCount" to day.inTransitSkuCount,
            "closedBy" to day.closedBy,
            "closedAt" to day.closedAt,
            "totalTxCount" to day.totalTxCount,
            "voidTxCount" to day.voidTxCount,
            "voidTxAmount" to day.voidTxAmount,
            "grossSales" to day.grossSales,
            "totalDiscount" to day.totalDiscount,
            "totalRedeemDiscount" to day.totalRedeemDiscount,
            "totalTax" to day.totalTax,
            "netSales" to day.netSales,
            "totalCost" to day.totalCost,
            "grossProfit" to day.grossProfit,
            "cashSales" to day.cashSales,
            "qrisSales" to day.qrisSales,
            "transferSales" to day.transferSales,
            "debitSales" to day.debitSales,
            "nonCashSales" to day.nonCashSales,
            "totalShiftOpeningCash" to day.totalShiftOpeningCash,
            "safeDropsTotal" to day.safeDropsTotal,
            "cashExpensesTotal" to day.cashExpensesTotal,
            "stockMutationCount" to day.stockMutationCount,
            "expectedCash" to day.expectedCash,
            "actualCash" to day.actualCash,
            "cashVariance" to day.cashVariance,
            "cashToleranceAmount" to day.cashToleranceAmount,
            "varianceReason" to day.varianceReason,
            "varianceApproved" to FirestoreMappers.boolToFlag(day.varianceApproved),
            "varianceApprovedBy" to day.varianceApprovedBy,
            "actualQrisSettlement" to day.actualQrisSettlement,
            "actualTransferSettlement" to day.actualTransferSettlement,
            "actualDebitSettlement" to day.actualDebitSettlement,
            "nonCashVariance" to day.nonCashVariance,
            "isLocked" to FirestoreMappers.boolToFlag(day.isLocked),
            "unlockedBy" to day.unlockedBy,
            "unlockedAt" to day.unlockedAt,
            "unlockReason" to day.unlockReason,
            "notes" to day.notes,
            "autoPoId" to day.autoPoId,
            "autoPoNumber" to day.autoPoNumber,
            "autoPoItemCount" to day.autoPoItemCount,
            "auditTrailJson" to FirestoreMappers.encodeAuditTrailToJson(day.auditTrail),
            "updatedAt" to day.updatedAt,
            "isDeleted" to "FALSE"
        )
    }

    private suspend fun updateBranchBusinessDateSafe(branchId: String, businessDate: String, now: String) {
        if (branchId.isBlank()) return
        val cached = localStore.getCachedBranches()
        if (cached.isNotEmpty()) {
            localStore.saveCachedBranches(
                cached.map { b ->
                    if (b.id == branchId) b.copy(activeBusinessDate = businessDate, updatedAt = now) else b
                }
            )
        }
        runCatching {
            withTimeoutOrNull(5000L) {
                db.collection("branches").document(branchId)
                    .update(mapOf("activeBusinessDate" to businessDate, "updatedAt" to now))
                    .await()
            }
        }
    }

    private suspend fun resolveActiveOpenStoreDay(
        branchId: String = activeBranchId(),
        isOnline: Boolean = true
    ): StoreDay? {
        // Fast path: check single cached active store_day doc first (1 doc read instead of branch history scan)
        val cachedDay = localStore.getActiveStoreDay(branchId)
        val cachedDate = cachedDay?.businessDate?.trim().orEmpty()
        if (branchId.isNotBlank() && cachedDate.isNotBlank()) {
            val fastSnap = runCatching {
                db.collection("store_days")
                    .document(storeDayDocId(branchId, cachedDate))
                    .getSmart(isOnline)
            }.getOrNull()
            if (fastSnap != null && fastSnap.exists() && !fastSnap.isSoftDeleted()) {
                val sd = FirestoreMappers.toStoreDay(fastSnap)
                if (sd.branchId == branchId &&
                    sd.sodStatus.equals("OPEN", ignoreCase = true) &&
                    !sd.isLocked
                ) {
                    localStore.saveActiveStoreDay(sd, branchId)
                    return sd
                }
            }
        }

        val docs = runCatching {
            if (branchId.isNotBlank()) {
                db.collection("store_days").whereEqualTo("branchId", branchId).getSmart(isOnline).documents
            } else {
                db.collection("store_days").getSmart(isOnline).documents
            }
        }.getOrNull()

        val remoteOpen = docs
            ?.filterNot { it.isSoftDeleted() }
            ?.map(FirestoreMappers::toStoreDay)
            ?.filter { d ->
                (branchId.isBlank() || d.branchId == branchId) &&
                    d.sodStatus.equals("OPEN", ignoreCase = true) &&
                    !d.isLocked
            }
            ?.sortedByDescending { it.businessDate }
            ?.firstOrNull()

        if (remoteOpen != null) {
            localStore.saveActiveStoreDay(remoteOpen, branchId)
            return remoteOpen
        }

        if (docs != null) {
            // Query succeeded cleanly and found no open store day
            val cachedActive = localStore.getActiveStoreDay(branchId)
            if (cachedActive != null && cachedActive.isPendingSync && cachedActive.isOpenForBusiness) {
                return cachedActive
            }
            localStore.saveActiveStoreDay(null, branchId)
            return null
        }

        return localStore.getActiveStoreDay(branchId)?.takeIf { it.isOpenForBusiness }
    }

    private suspend fun resolveLockedStoreDayByDate(
        branchId: String,
        businessDate: String,
        isOnline: Boolean
    ): StoreDay? {
        if (businessDate.isBlank()) return null
        val docId = storeDayDocId(branchId, businessDate)
        val snap = runCatching { db.collection("store_days").document(docId).getSmart(isOnline) }.getOrNull()
        if (snap != null && snap.exists() && !snap.isSoftDeleted()) {
            val sd = FirestoreMappers.toStoreDay(snap)
            if (sd.isLocked) return sd
        }
        return localStore.getCachedStoreDays(branchId)
            .firstOrNull { it.businessDate == businessDate && it.isLocked }
    }

    private fun businessDateKey(businessDate: String): String =
        FormatUtils.toComparableDateKey(businessDate).ifBlank { FormatUtils.todayDateKey() }

    private suspend fun resolveBranchBusinessDateOrFallback(
        branchId: String,
        fallbackBusinessDate: String,
        isOnline: Boolean
    ): String {
        val openDay = if (branchId.isNotBlank()) resolveActiveOpenStoreDay(branchId, isOnline) else null
        return openDay?.businessDate?.takeIf { it.isNotBlank() }
            ?: fallbackBusinessDate.ifBlank { FormatUtils.todayApiDate() }
    }

    private suspend fun requireActiveOpenStoreDay(branchId: String, isOnline: Boolean): StoreDay {
        val activeDay = resolveActiveOpenStoreDay(branchId, isOnline)
        if (activeDay != null && activeDay.isOpenForBusiness) {
            return activeDay
        }
        val today = FormatUtils.todayApiDate()
        val lockedToday = resolveLockedStoreDayByDate(branchId, today, isOnline)
        if (lockedToday != null) {
            throw ApiException(
                "Hari bisnis ${FormatUtils.apiDateToDisplay(today)} sudah ditutup (EOD Lock). Semua transaksi & aktivitas toko terkunci sampai SOD hari berikutnya dibuka (hanya preview & ekspor laporan yang dapat diakses).",
                code = "EOD_LOCKED"
            )
        }
        throw ApiException(
            "Toko belum dibuka (Start of Day / SOD) untuk cabang ini. Semua aktivitas operasional terkunci — jalankan SOD terlebih dahulu (hanya preview & ekspor laporan yang dapat diakses).",
            code = "SOD_REQUIRED"
        )
    }

    suspend fun getActiveStoreDay(
        branchId: String = activeBranchId(),
        isOnline: Boolean = true
    ): StoreDay? = resolveActiveOpenStoreDay(branchId, isOnline)

    suspend fun getStoreDays(
        branchFilterId: String = activeBranchId(),
        limit: Int = 60,
        isOnline: Boolean = true
    ): List<StoreDay> {
        val effectiveBranch = resolveEffectiveBranchFilter(branchFilterId)
        val docs = runCatching {
            if (!effectiveBranch.equals("ALL", ignoreCase = true) && effectiveBranch.isNotBlank()) {
                db.collection("store_days").whereEqualTo("branchId", effectiveBranch).getSmart(isOnline).documents
            } else {
                db.collection("store_days").getSmart(isOnline).documents
            }
        }.getOrNull()

        if (docs == null) {
            return if (!effectiveBranch.equals("ALL", ignoreCase = true)) {
                localStore.getCachedStoreDays(effectiveBranch).take(limit)
            } else emptyList()
        }

        val list = docs
            .filterNot { it.isSoftDeleted() }
            .map(FirestoreMappers::toStoreDay)
            .filter { matchesBranchFilter(it.branchId, effectiveBranch) }
            .sortedWith(compareByDescending<StoreDay> { it.businessDate }.thenByDescending { it.updatedAt })
            .take(limit)

        if (!effectiveBranch.equals("ALL", ignoreCase = true)) {
            localStore.saveCachedStoreDays(list, effectiveBranch)
        }
        return list
    }

    suspend fun getSafeDrops(
        branchId: String = activeBranchId(),
        businessDate: String = "",
        isOnline: Boolean = true
    ): List<SafeDrop> {
        val effectiveBranch = resolveEffectiveBranchFilter(branchId)
        val docs = runCatching {
            if (!effectiveBranch.equals("ALL", ignoreCase = true) && effectiveBranch.isNotBlank()) {
                db.collection("safe_drops").whereEqualTo("branchId", effectiveBranch).getSmart(isOnline).documents
            } else {
                db.collection("safe_drops").getSmart(isOnline).documents
            }
        }.getOrNull()

        if (docs == null) {
            return localStore.getCachedSafeDrops(effectiveBranch)
                .filter { businessDate.isBlank() || it.businessDate == businessDate }
        }

        val allForBranch = docs
            .filterNot { it.isSoftDeleted() }
            .map(FirestoreMappers::toSafeDrop)
            .filter { matchesBranchFilter(it.branchId, effectiveBranch) }
            .sortedByDescending { it.createdAt }

        if (businessDate.isBlank() && !effectiveBranch.equals("ALL", ignoreCase = true)) {
            localStore.saveCachedSafeDrops(allForBranch, effectiveBranch)
        }
        return allForBranch.filter { businessDate.isBlank() || it.businessDate == businessDate }
    }

    suspend fun createSafeDrop(
        type: String,
        amount: Double,
        referenceNo: String,
        notes: String,
        isOnline: Boolean
    ): Pair<SafeDrop, Boolean> {
        requireAdmin()
        if (amount <= 0.0) {
            throw ApiException("Nominal setoran harus lebih dari Rp 0.", code = "VALIDATION")
        }
        val cleanType = type.trim().uppercase().let {
            if (it == "BANK_DEPOSIT") "BANK_DEPOSIT" else "SAFE_DROP"
        }
        val branchId = activeBranchId()
        val branchName = activeBranchName()
        val openDay = requireActiveOpenStoreDay(branchId, isOnline)
        val actor = currentUsername()
        val now = FormatUtils.nowJakartaTimestamp()
        val dateKey = businessDateKey(openDay.businessDate)
        val clientId = FormatUtils.generateClientId()
        val cleanRef = referenceNo.trim()
        val cleanNotes = notes.trim()
        val actionLabel = if (cleanType == "BANK_DEPOSIT") "BANK_DEPOSIT" else "SAFE_DROP"

        var docId = scopedOfflineId("SDP", branchId, dateKey, clientId)
        var pendingOffline = !isOnline

        if (isOnline) {
            try {
                val onlineDrop = db.runTransaction { tx ->
                    val counterRef = db.collection("_counters").document(scopedCounterDocId("SDP", branchId, dateKey))
                    val storeDayRef = db.collection("store_days").document(openDay.id)
                    val counterSnap = tx.get(counterRef)
                    val storeDaySnap = tx.get(storeDayRef)
                    val latestDay = if (storeDaySnap.exists() && !storeDaySnap.isSoftDeleted()) {
                        FirestoreMappers.toStoreDay(storeDaySnap)
                    } else openDay
                    if (latestDay.isLocked) {
                        throw ApiException("Hari bisnis sudah dikunci (EOD).", code = "EOD_LOCKED")
                    }
                    val nextSeq = readCounterSeq(counterSnap) + 1L
                    val generatedId = scopedDocId("SDP", branchId, dateKey, nextSeq)
                    val dropRef = db.collection("safe_drops").document(generatedId)

                    tx.set(counterRef, mapOf("count" to nextSeq, "seq" to nextSeq, "updatedAt" to now), SetOptions.merge())
                    tx.set(
                        dropRef,
                        mapOf(
                            "id" to generatedId,
                            "clientId" to clientId,
                            "branchId" to branchId,
                            "branchName" to branchName,
                            "businessDate" to openDay.businessDate,
                            "storeDayId" to openDay.id,
                            "type" to cleanType,
                            "amount" to amount,
                            "referenceNo" to cleanRef,
                            "notes" to cleanNotes,
                            "createdBy" to actor,
                            "createdAt" to now,
                            "updatedAt" to now,
                            "isDeleted" to "FALSE"
                        )
                    )
                    val updatedAudit = latestDay.auditTrail + StoreDayAuditEntry(
                        timestamp = now,
                        actor = actor,
                        action = actionLabel,
                        notes = "${if (cleanType == "BANK_DEPOSIT") "Setor Bank" else "Safe Drop Brankas"} ${FormatUtils.formatRupiah(amount)}" +
                            (cleanRef.takeIf { it.isNotBlank() }?.let { " • Ref: $it" } ?: "") +
                            (cleanNotes.takeIf { it.isNotBlank() }?.let { " ($it)" } ?: "")
                    )
                    tx.set(
                        storeDayRef,
                        mapOf(
                            "auditTrailJson" to FirestoreMappers.encodeAuditTrailToJson(updatedAudit),
                            "updatedAt" to now
                        ),
                        SetOptions.merge()
                    )
                    SafeDrop(
                        id = generatedId,
                        clientId = clientId,
                        branchId = branchId,
                        branchName = branchName,
                        businessDate = openDay.businessDate,
                        storeDayId = openDay.id,
                        type = cleanType,
                        amount = amount,
                        referenceNo = cleanRef,
                        notes = cleanNotes,
                        createdBy = actor,
                        createdAt = now,
                        isPendingSync = false
                    )
                }.await()
                val updatedDrops = (listOf(onlineDrop) + localStore.getCachedSafeDrops(branchId))
                    .distinctBy { it.id }
                localStore.saveCachedSafeDrops(updatedDrops, branchId)
                return onlineDrop to false
            } catch (t: Throwable) {
                val mapped = mapFirestoreException(t)
                if (!mapped.isNetworkError) throw mapped
                pendingOffline = true
            }
        }

        val batch = db.batch()
        batch.set(
            db.collection("safe_drops").document(docId),
            mapOf(
                "id" to docId,
                "clientId" to clientId,
                "branchId" to branchId,
                "branchName" to branchName,
                "businessDate" to openDay.businessDate,
                "storeDayId" to openDay.id,
                "type" to cleanType,
                "amount" to amount,
                "referenceNo" to cleanRef,
                "notes" to cleanNotes,
                "createdBy" to actor,
                "createdAt" to now,
                "updatedAt" to now,
                "isDeleted" to "FALSE"
            )
        )
        val updatedAudit = openDay.auditTrail + StoreDayAuditEntry(
            timestamp = now,
            actor = actor,
            action = actionLabel,
            notes = "${if (cleanType == "BANK_DEPOSIT") "Setor Bank" else "Safe Drop Brankas"} ${FormatUtils.formatRupiah(amount)} (offline)"
        )
        batch.set(
            db.collection("store_days").document(openDay.id),
            mapOf(
                "auditTrailJson" to FirestoreMappers.encodeAuditTrailToJson(updatedAudit),
                "updatedAt" to now
            ),
            SetOptions.merge()
        )
        batch.commit()

        val offlineDrop = SafeDrop(
            id = docId,
            clientId = clientId,
            branchId = branchId,
            branchName = branchName,
            businessDate = openDay.businessDate,
            storeDayId = openDay.id,
            type = cleanType,
            amount = amount,
            referenceNo = cleanRef,
            notes = cleanNotes,
            createdBy = actor,
            createdAt = now,
            isPendingSync = true
        )
        val updatedDay = openDay.copy(auditTrail = updatedAudit, updatedAt = now, isPendingSync = true)
        localStore.saveActiveStoreDay(updatedDay, branchId)
        localStore.saveCachedSafeDrops(
            (listOf(offlineDrop) + localStore.getCachedSafeDrops(branchId)).distinctBy { it.id },
            branchId
        )
        return offlineDrop to pendingOffline
    }

    suspend fun previewStartOfDay(
        branchId: String = activeBranchId(),
        isOnline: Boolean = true
    ): SodPrecheckSummary {
        requireAdmin()
        val targetDate = FormatUtils.todayApiDate()
        val days = getStoreDays(branchFilterId = branchId, limit = 60, isOnline = isOnline)
        val previousOpen = days
            .filter { it.sodStatus.equals("OPEN", ignoreCase = true) && !it.isLocked && it.businessDate != targetDate }
            .maxByOrNull { it.businessDate }
        val todayDoc = days.firstOrNull { it.businessDate == targetDate }

        val products = runCatching {
            getProducts(limit = 1000, offset = 0, isOnline = isOnline).items.filter { it.isActive }
        }.getOrElse { localStore.getCachedProducts(branchId).filter { p -> p.isActive } }

        val lastClosed = days
            .filter { it.isLocked }
            .maxByOrNull { it.businessDate }

        return SodPrecheckSummary(
            targetBusinessDate = targetDate,
            hasUnclosedPreviousDay = previousOpen != null,
            previousOpenStoreDay = previousOpen,
            alreadyOpenedToday = todayDoc,
            activeSkuCount = products.size,
            lowStockSkuCount = products.count { it.isLowStock },
            inTransitSkuCount = products.count { it.inTransitQty > 0 },
            suggestedOpeningSafeCash = lastClosed?.openingSafeCash ?: 0.0
        )
    }

    suspend fun openStartOfDay(
        openingSafeCash: Double,
        deviceChecked: Boolean,
        stockValidated: Boolean,
        overrideReason: String,
        briefingNotes: String,
        isOnline: Boolean
    ): Pair<StoreDay, Boolean> {
        requireAdmin()
        if (openingSafeCash < 0.0) {
            throw ApiException("Modal awal brankas toko tidak boleh negatif.", code = "VALIDATION")
        }
        if (!deviceChecked) {
            throw ApiException("Centang verifikasi kesiapan perangkat (printer/scanner/koneksi) terlebih dahulu.", code = "VALIDATION")
        }
        if (!stockValidated) {
            throw ApiException("Centang validasi stok awal & item masuk cabang terlebih dahulu.", code = "VALIDATION")
        }

        val branchId = activeBranchId()
        val branchName = activeBranchName()
        val branch = activeBranch()
        val actor = currentUsername()
        val now = FormatUtils.nowJakartaTimestamp()
        val precheck = previewStartOfDay(branchId, isOnline)
        val targetDate = precheck.targetBusinessDate

        val existingToday = precheck.alreadyOpenedToday
        if (existingToday != null) {
            if (!existingToday.isLocked) {
                localStore.saveActiveStoreDay(existingToday, branchId)
                throw ApiException(
                    "SOD untuk tanggal ${FormatUtils.apiDateToDisplay(targetDate)} sudah aktif.",
                    code = "VALIDATION"
                )
            } else {
                throw ApiException(
                    "Tanggal bisnis ${FormatUtils.apiDateToDisplay(targetDate)} sudah EOD & dikunci. Gunakan fitur Buka Ulang EOD (Owner) jika perlu membuka kembali.",
                    code = "EOD_LOCKED"
                )
            }
        }

        val cleanOverride = overrideReason.trim()
        if (precheck.hasUnclosedPreviousDay && cleanOverride.isBlank()) {
            val prevDate = precheck.previousOpenStoreDay?.businessDate.orEmpty()
            throw ApiException(
                "Masih ada hari bisnis sebelumnya (${FormatUtils.apiDateToDisplay(prevDate)}) yang belum EOD. Selesaikan EOD sebelumnya atau isi alasan override supervisor.",
                code = "PREVIOUS_DAY_OPEN"
            )
        }

        val auditList = mutableListOf(
            StoreDayAuditEntry(
                timestamp = now,
                actor = actor,
                action = "SOD_OPEN",
                notes = "Buka toko $targetDate • Modal brankas ${FormatUtils.formatRupiah(openingSafeCash)} • Mode ${if (isOnline) "Online" else "Offline Cache"}"
            )
        )
        if (precheck.hasUnclosedPreviousDay && cleanOverride.isNotBlank()) {
            auditList.add(
                StoreDayAuditEntry(
                    timestamp = now,
                    actor = actor,
                    action = "SOD_OVERRIDE_PREV",
                    notes = "Override hari sebelumnya (${precheck.previousOpenStoreDay?.businessDate}): $cleanOverride"
                )
            )
        }

        val docId = storeDayDocId(branchId, targetDate)
        val createdDay = StoreDay(
            id = docId,
            branchId = branchId,
            branchName = branchName,
            businessDate = targetDate,
            sodStatus = "OPEN",
            eodStatus = "NOT_STARTED",
            openedBy = actor,
            openedAt = now,
            openingSafeCash = openingSafeCash,
            deviceChecked = deviceChecked,
            stockValidated = stockValidated,
            syncMode = if (isOnline) "ONLINE" else "OFFLINE_CACHE",
            overrideReason = cleanOverride,
            briefingNotes = briefingNotes.trim(),
            activeSkuCount = precheck.activeSkuCount,
            lowStockSkuCount = precheck.lowStockSkuCount,
            inTransitSkuCount = precheck.inTransitSkuCount,
            cashToleranceAmount = branch?.cashToleranceAmount ?: 0.0,
            isLocked = false,
            auditTrail = auditList,
            isPendingSync = !isOnline,
            updatedAt = now
        )

        val ref = db.collection("store_days").document(docId)
        val payload = storeDayToMap(createdDay)
        var pendingOffline = !isOnline
        if (isOnline) {
            try {
                val done = withTimeoutOrNull(8000L) { ref.set(payload, SetOptions.merge()).await(); true }
                if (done == null) pendingOffline = true
            } catch (t: Throwable) {
                val mapped = mapFirestoreException(t)
                if (!mapped.isNetworkError) throw mapped
                pendingOffline = true
            }
        } else {
            ref.set(payload, SetOptions.merge())
        }

        val finalDay = createdDay.copy(isPendingSync = pendingOffline)
        updateBranchBusinessDateSafe(branchId, targetDate, now)
        localStore.saveActiveStoreDay(finalDay, branchId)
        val updatedDays = (listOf(finalDay) + localStore.getCachedStoreDays(branchId)).distinctBy { it.id }
        localStore.saveCachedStoreDays(updatedDays, branchId)
        return finalDay to pendingOffline
    }

    suspend fun previewEndOfDay(
        storeDayId: String = "",
        holdBillCountOverride: Int? = null,
        isOnline: Boolean = true
    ): EodPreviewSummary {
        requireAdmin()
        val branchId = activeBranchId()
        val branch = activeBranch()
        val targetDay = if (storeDayId.isNotBlank()) {
            val snap = runCatching { db.collection("store_days").document(storeDayId).getSmart(isOnline) }.getOrNull()
            if (snap != null && snap.exists() && !snap.isSoftDeleted()) {
                FirestoreMappers.toStoreDay(snap)
            } else {
                localStore.getCachedStoreDays(branchId).firstOrNull { it.id == storeDayId }
                    ?: localStore.getActiveStoreDay(branchId)?.takeIf { it.id == storeDayId }
            }
        } else {
            resolveActiveOpenStoreDay(branchId, isOnline)
        } ?: throw ApiException("Tidak ada hari operasional (SOD) yang aktif untuk ditutup.", code = "VALIDATION")

        val resolvedBranchId = targetDay.branchId.ifBlank { branchId }
        val bizDate = targetDay.businessDate
        val bizDateDk = bizDate.replace("-", "")

        // Shifts for this business date + any currently OPEN shifts in branch
        val shiftDocs = runCatching {
            if (resolvedBranchId.isNotBlank()) {
                db.collection("shifts").whereEqualTo("branchId", resolvedBranchId).getSmart(isOnline).documents
            } else {
                db.collection("shifts").getSmart(isOnline).documents
            }
        }.getOrNull()
        val allBranchShifts = if (shiftDocs != null) {
            shiftDocs.filterNot { it.isSoftDeleted() }.map(FirestoreMappers::toShift)
        } else {
            localStore.getCachedShifts(resolvedBranchId)
        }
        val dayShifts = allBranchShifts.filter { sh ->
            sh.businessDate == bizDate ||
                (sh.businessDate.isBlank() && FormatUtils.toApiDateKey(sh.openedAt) == bizDate) ||
                sh.status.equals("OPEN", ignoreCase = true)
        }
        val openShifts = dayShifts.filter { it.status.equals("OPEN", ignoreCase = true) }
        val dayShiftIds = dayShifts.map { it.id }.toSet()

        // Transactions for this business date
        val trxDocs = runCatching {
            if (resolvedBranchId.isNotBlank()) {
                db.collection("transactions").whereEqualTo("branchId", resolvedBranchId).getSmart(isOnline).documents
            } else {
                db.collection("transactions").getSmart(isOnline).documents
            }
        }.getOrNull()
        val allBranchTxDocs = trxDocs
            ?.filterNot { it.isSoftDeleted() }
            ?: emptyList()

        val matchedDayTxs: List<Pair<Transaction, Double>> = if (trxDocs != null) {
            allBranchTxDocs.mapNotNull { doc ->
                val txObj = FirestoreMappers.toTransaction(doc)
                val matchesBizDate = txObj.businessDate == bizDate ||
                    (txObj.businessDate.isBlank() && FormatUtils.toApiDateKey(txObj.createdAt) == bizDate) ||
                    (txObj.shiftId.isNotBlank() && txObj.shiftId in dayShiftIds)
                if (!matchesBizDate) return@mapNotNull null
                val storedCost = doc.data?.dbl("totalCost", 0.0) ?: 0.0
                txObj to storedCost
            }
        } else {
            localStore.getCachedTransactions(resolvedBranchId)
                .filter { txObj ->
                    txObj.businessDate == bizDate ||
                        (txObj.businessDate.isBlank() && FormatUtils.toApiDateKey(txObj.createdAt) == bizDate) ||
                        (txObj.shiftId.isNotBlank() && txObj.shiftId in dayShiftIds)
                }
                .map { txObj -> txObj to 0.0 }
        }

        // Build master product cost map only if any item has costPrice == 0 (parallel batch read for missing IDs)
        val eodCostMap = localStore.getCachedProducts()
            .filter { it.costPrice > 0.0 }
            .associate { it.id to it.costPrice }
            .toMutableMap()
        val missingCostProductIds = matchedDayTxs
            .asSequence()
            .flatMap { it.first.items.asSequence() }
            .filter { it.costPrice <= 0.0 && it.productId.isNotBlank() }
            .map { it.productId }
            .distinct()
            .toList()
        if (missingCostProductIds.isNotEmpty() && isOnline) {
            runCatching {
                fetchDocumentsByIdsParallel("products", missingCostProductIds, isOnline = true)
            }.getOrNull()?.forEach { (pid, pSnap) ->
                val c = pSnap.data?.dbl("costPrice", 0.0) ?: 0.0
                if (c > 0.0) eodCostMap[pid] = c
            }
        }

        val dayTxRecords: List<Pair<Transaction, Double>> = matchedDayTxs.map { (txObj, storedCost) ->
            val resolvedCost = if (txObj.items.isNotEmpty()) {
                txObj.items.sumOf { item ->
                    val unitCost = if (item.costPrice > 0.0) item.costPrice else (eodCostMap[item.productId] ?: 0.0)
                    unitCost * item.resolvedBaseQty
                }
            } else storedCost
            txObj to resolvedCost
        }

        val completedTxs = dayTxRecords.filter { it.first.status.equals("COMPLETED", ignoreCase = true) }
        val voidTxs = dayTxRecords.filter { it.first.status.equals("VOID", ignoreCase = true) }

        val grossSales = completedTxs.sumOf { (txObj, _) ->
            if (txObj.items.isNotEmpty()) {
                txObj.items.sumOf { item ->
                    if (item.subtotal > 0.0 || item.price <= 0.0) item.subtotal else (item.qty * item.price)
                }
            } else txObj.subtotal
        }
        val totalDiscount = completedTxs.sumOf { it.first.discountAmount }
        val totalRedeemDiscount = completedTxs.sumOf { it.first.redeemDiscountAmount }
        val totalTax = completedTxs.sumOf { it.first.taxAmount }
        val netSales = completedTxs.sumOf { it.first.grandTotal }
        val totalCost = completedTxs.sumOf { it.second }
        val grossProfit = grossSales - totalCost

        var cashSales = 0.0
        var qrisSales = 0.0
        var transferSales = 0.0
        var debitSales = 0.0
        completedTxs.forEach { (t, _) ->
            when (t.paymentMethod.uppercase()) {
                "TUNAI" -> cashSales += t.grandTotal
                "QRIS" -> qrisSales += t.grandTotal
                "TRANSFER" -> transferSales += t.grandTotal
                "DEBIT" -> debitSales += t.grandTotal
                else -> cashSales += t.grandTotal
            }
        }
        val nonCashSales = qrisSales + transferSales + debitSales

        // Safe Drops / Bank Deposits
        val safeDrops = getSafeDrops(resolvedBranchId, bizDate, isOnline)
        val safeDropsTotal = safeDrops.sumOf { it.amount }

        // OPEX Expenses (non-stock-capital) on businessDate
        val expDocs = runCatching {
            if (resolvedBranchId.isNotBlank()) {
                db.collection("expenses").whereEqualTo("branchId", resolvedBranchId).getSmart(isOnline).documents
            } else {
                db.collection("expenses").getSmart(isOnline).documents
            }
        }.getOrNull()
        val allExpenses = if (expDocs != null) {
            expDocs.filterNot { it.isSoftDeleted() }.map(FirestoreMappers::toExpense)
        } else {
            localStore.getCachedExpenses(resolvedBranchId)
        }
        val dayOpex = allExpenses.filter { exp ->
            val matchesDate = exp.businessDate == bizDate ||
                (exp.businessDate.isBlank() && FormatUtils.toApiDateKey(exp.expenseDate.ifBlank { exp.createdAt }) == bizDate)
            matchesDate && !exp.isStockCapitalFlow
        }
        val cashExpensesTotal = dayOpex.sumOf { it.amount }

        // Stock mutations count on businessDate
        val stockLogsCount = runCatching {
            val logsSnap = if (resolvedBranchId.isNotBlank()) {
                db.collection("stock_logs").whereEqualTo("branchId", resolvedBranchId).getSmart(isOnline).documents
            } else {
                db.collection("stock_logs").whereEqualTo("_dk", bizDateDk).getSmart(isOnline).documents
            }
            logsSnap.count { doc ->
                if (doc.isSoftDeleted()) return@count false
                val logBiz = doc.data?.str("businessDate").orEmpty().trim()
                if (logBiz.isNotBlank()) {
                    logBiz == bizDate
                } else {
                    FormatUtils.toApiDateKey(doc.data?.str("createdAt")) == bizDate ||
                        doc.data?.str("_dk") == bizDateDk
                }
            }
        }.getOrDefault(0)

        val totalShiftOpeningCash = dayShifts
            .filter { sh ->
                sh.businessDate == bizDate ||
                    (sh.businessDate.isBlank() && FormatUtils.toApiDateKey(sh.openedAt) == bizDate)
            }
            .sumOf { it.openingCash }

        val expectedCash = (targetDay.openingSafeCash + totalShiftOpeningCash + cashSales - safeDropsTotal - cashExpensesTotal)
            .coerceAtLeast(0.0)
        val tolerance = (branch?.cashToleranceAmount ?: targetDay.cashToleranceAmount).coerceAtLeast(0.0)
        val resolvedHoldBills = holdBillCountOverride ?: localStore.getHoldBills(resolvedBranchId).size
        val autoPoPreview = runCatching {
            previewAutoPoForBranch(resolvedBranchId, isOnline = isOnline)
        }.getOrNull()

        return EodPreviewSummary(
            storeDay = targetDay,
            openShiftCount = openShifts.size,
            openShiftCashiers = openShifts.map { it.cashierName.ifBlank { it.userId }.ifBlank { it.id } },
            totalShiftCount = dayShifts.size,
            holdBillCount = resolvedHoldBills,
            totalTxCount = completedTxs.size,
            voidTxCount = voidTxs.size,
            voidTxAmount = voidTxs.sumOf { it.first.grandTotal },
            grossSales = grossSales,
            totalDiscount = totalDiscount,
            totalRedeemDiscount = totalRedeemDiscount,
            totalTax = totalTax,
            netSales = netSales,
            totalCost = totalCost,
            grossProfit = grossProfit,
            cashSales = cashSales,
            qrisSales = qrisSales,
            transferSales = transferSales,
            debitSales = debitSales,
            nonCashSales = nonCashSales,
            totalShiftOpeningCash = totalShiftOpeningCash,
            safeDropsTotal = safeDropsTotal,
            safeDropsCount = safeDrops.size,
            cashExpensesTotal = cashExpensesTotal,
            stockMutationCount = stockLogsCount,
            expectedCash = expectedCash,
            cashToleranceAmount = tolerance,
            safeDrops = safeDrops,
            autoPoPreview = autoPoPreview
        )
    }

    suspend fun closeEndOfDay(
        storeDayId: String,
        actualCash: Double,
        actualQrisSettlement: Double,
        actualTransferSettlement: Double,
        actualDebitSettlement: Double,
        varianceReason: String,
        varianceApproved: Boolean,
        notes: String,
        holdBillCount: Int,
        generateAutoPo: Boolean = true,
        isOnline: Boolean
    ): CloseEndOfDayResult {
        requireAdmin()
        if (actualCash < 0.0 || actualQrisSettlement < 0.0 || actualTransferSettlement < 0.0 || actualDebitSettlement < 0.0) {
            throw ApiException("Nominal kas & settlement non-tunai tidak boleh negatif.", code = "VALIDATION")
        }

        val preview = previewEndOfDay(storeDayId, holdBillCount, isOnline)
        if (preview.openShiftCount > 0) {
            throw ApiException(
                "Masih ada ${preview.openShiftCount} shift kasir berstatus OPEN (${preview.openShiftCashiers.joinToString(", ")}). Tutup semua shift kasir terlebih dahulu.",
                code = "OPEN_SHIFTS"
            )
        }
        if (preview.holdBillCount > 0) {
            throw ApiException(
                "Masih ada ${preview.holdBillCount} Hold Bill yang tertunda. Selesaikan atau batalkan sebelum EOD.",
                code = "HOLD_BILLS_PENDING"
            )
        }

        val cashVariance = actualCash - preview.expectedCash
        val tolerance = preview.cashToleranceAmount
        val exceedsTolerance = abs(cashVariance) > tolerance
        val cleanVarianceReason = varianceReason.trim()
        if (exceedsTolerance) {
            if (cleanVarianceReason.isBlank()) {
                throw ApiException(
                    "Selisih kas (${FormatUtils.formatRupiah(cashVariance)}) melebihi batas toleransi (${FormatUtils.formatRupiah(tolerance)}). Alasan selisih wajib diisi.",
                    code = "VARIANCE_EXCEEDED"
                )
            }
            if (!varianceApproved) {
                throw ApiException(
                    "Selisih kas melebihi toleransi. Centang persetujuan Supervisor / Owner untuk melanjutkan EOD.",
                    code = "APPROVAL_REQUIRED"
                )
            }
        }

        val actualNonCashTotal = actualQrisSettlement + actualTransferSettlement + actualDebitSettlement
        val nonCashVariance = actualNonCashTotal - preview.nonCashSales
        val actor = currentUsername()
        val now = FormatUtils.nowJakartaTimestamp()
        val branchId = preview.storeDay.branchId.ifBlank { activeBranchId() }

        val createdAutoPos = if (generateAutoPo && preview.autoPoPreview != null && preview.autoPoPreview.eligibleItems.isNotEmpty()) {
            runCatching {
                createAutoPurchaseOrdersFromEodPreview(
                    preview = preview.autoPoPreview,
                    storeDay = preview.storeDay,
                    isOnline = isOnline
                )
            }.getOrDefault(emptyList())
        } else emptyList()

        val eodAuditNote = buildString {
            append("EOD ditutup • Omzet ${FormatUtils.formatRupiah(preview.netSales)}")
            append(" • Selisih kas ${FormatUtils.formatRupiah(cashVariance)}")
            if (exceedsTolerance) append(" [Disetujui: $cleanVarianceReason]")
        }
        val auditWithClose = preview.storeDay.auditTrail + StoreDayAuditEntry(
            timestamp = now,
            actor = actor,
            action = "EOD_CLOSE",
            notes = eodAuditNote
        )
        val updatedAudit = if (createdAutoPos.isNotEmpty()) {
            auditWithClose + StoreDayAuditEntry(
                timestamp = now,
                actor = actor,
                action = "AUTO_EOD_PO",
                notes = "PO Otomatis EOD (PKM): ${createdAutoPos.joinToString(", ") { it.poNumber }} (${createdAutoPos.sumOf { it.items.size }} SKU)"
            )
        } else auditWithClose

        var pendingOffline = !isOnline
        val initialEodStatus = if (isOnline) "SENT_TO_HO" else "PENDING_SYNC"

        val closedDay = preview.storeDay.copy(
            sodStatus = "CLOSED",
            eodStatus = initialEodStatus,
            closedBy = actor,
            closedAt = now,
            totalTxCount = preview.totalTxCount,
            voidTxCount = preview.voidTxCount,
            voidTxAmount = preview.voidTxAmount,
            grossSales = preview.grossSales,
            totalDiscount = preview.totalDiscount,
            totalRedeemDiscount = preview.totalRedeemDiscount,
            totalTax = preview.totalTax,
            netSales = preview.netSales,
            totalCost = preview.totalCost,
            grossProfit = preview.grossProfit,
            cashSales = preview.cashSales,
            qrisSales = preview.qrisSales,
            transferSales = preview.transferSales,
            debitSales = preview.debitSales,
            nonCashSales = preview.nonCashSales,
            totalShiftOpeningCash = preview.totalShiftOpeningCash,
            safeDropsTotal = preview.safeDropsTotal,
            cashExpensesTotal = preview.cashExpensesTotal,
            stockMutationCount = preview.stockMutationCount,
            expectedCash = preview.expectedCash,
            actualCash = actualCash,
            cashVariance = cashVariance,
            cashToleranceAmount = tolerance,
            varianceReason = cleanVarianceReason,
            varianceApproved = if (exceedsTolerance) varianceApproved else true,
            varianceApprovedBy = if (exceedsTolerance && varianceApproved) actor else "",
            actualQrisSettlement = actualQrisSettlement,
            actualTransferSettlement = actualTransferSettlement,
            actualDebitSettlement = actualDebitSettlement,
            nonCashVariance = nonCashVariance,
            isLocked = true,
            notes = notes.trim().ifBlank { preview.storeDay.notes },
            autoPoId = createdAutoPos.firstOrNull()?.id.orEmpty(),
            autoPoNumber = createdAutoPos.joinToString(", ") { it.poNumber },
            autoPoItemCount = createdAutoPos.sumOf { it.items.size },
            auditTrail = updatedAudit,
            isPendingSync = pendingOffline,
            updatedAt = now
        )

        val ref = db.collection("store_days").document(closedDay.id)
        if (isOnline) {
            try {
                val done = withTimeoutOrNull(8000L) {
                    ref.set(storeDayToMap(closedDay), SetOptions.merge()).await()
                    true
                }
                if (done == null) pendingOffline = true
            } catch (t: Throwable) {
                val mapped = mapFirestoreException(t)
                if (!mapped.isNetworkError) throw mapped
                pendingOffline = true
            }
        } else {
            ref.set(storeDayToMap(closedDay), SetOptions.merge())
        }

        val finalDay = if (pendingOffline) {
            val adjusted = closedDay.copy(eodStatus = "PENDING_SYNC", isPendingSync = true)
            ref.set(storeDayToMap(adjusted), SetOptions.merge())
            adjusted
        } else {
            closedDay
        }

        updateBranchBusinessDateSafe(branchId, "", now)
        localStore.saveActiveStoreDay(null, branchId)
        val updatedDays = (listOf(finalDay) + localStore.getCachedStoreDays(branchId)).distinctBy { it.id }
        localStore.saveCachedStoreDays(updatedDays, branchId)
        return CloseEndOfDayResult(
            storeDay = finalDay,
            queuedOffline = pendingOffline,
            createdAutoPos = createdAutoPos
        )
    }

    suspend fun reopenEndOfDay(
        storeDayId: String,
        reason: String,
        isOnline: Boolean = true
    ): StoreDay {
        requireOwner()
        if (!isOnline) {
            throw ApiException("Buka Ulang EOD membutuhkan koneksi internet.", code = "OFFLINE", isNetworkError = true)
        }
        val cleanReason = reason.trim()
        if (cleanReason.isBlank() || cleanReason.length > 300) {
            throw ApiException("Alasan buka ulang EOD wajib diisi (maksimal 300 karakter).", code = "VALIDATION")
        }

        val docRef = db.collection("store_days").document(storeDayId)
        val snap = docRef.getSmart(true)
        if (!snap.exists() || snap.isSoftDeleted()) {
            throw ApiException("Data EOD tidak ditemukan.", code = "VALIDATION")
        }
        val day = FirestoreMappers.toStoreDay(snap)
        if (!day.isLocked) {
            throw ApiException("Hari bisnis ini sudah berstatus terbuka (tidak terkunci).", code = "VALIDATION")
        }

        // Prevent having two open store_days simultaneously for the same branch
        val otherOpen = resolveActiveOpenStoreDay(day.branchId, true)
        if (otherOpen != null && otherOpen.id != day.id) {
            throw ApiException(
                "Cabang ${day.branchName.ifBlank { day.branchId }} masih memiliki hari bisnis aktif (${FormatUtils.apiDateToDisplay(otherOpen.businessDate)}). Tutup terlebih dahulu sebelum membuka ulang tanggal lama.",
                code = "VALIDATION"
            )
        }

        val now = FormatUtils.nowJakartaTimestamp()
        val actor = currentUsername()
        val updatedAudit = day.auditTrail + StoreDayAuditEntry(
            timestamp = now,
            actor = actor,
            action = "EOD_UNLOCK",
            notes = "Owner membuka ulang EOD: $cleanReason"
        )
        val reopened = day.copy(
            sodStatus = "OPEN",
            eodStatus = "REOPENED",
            isLocked = false,
            unlockedBy = actor,
            unlockedAt = now,
            unlockReason = cleanReason,
            auditTrail = updatedAudit,
            isPendingSync = false,
            updatedAt = now
        )
        docRef.set(storeDayToMap(reopened), SetOptions.merge()).await()
        updateBranchBusinessDateSafe(day.branchId, day.businessDate, now)
        if (day.branchId == activeBranchId()) {
            localStore.saveActiveStoreDay(reopened, day.branchId)
        }
        val updatedDays = (listOf(reopened) + localStore.getCachedStoreDays(day.branchId)).distinctBy { it.id }
        localStore.saveCachedStoreDays(updatedDays, day.branchId)
        return reopened
    }

    suspend fun retrySyncStoreDay(storeDayId: String, isOnline: Boolean): StoreDay {
        requireAdmin()
        if (!isOnline) {
            throw ApiException("Koneksi internet dibutuhkan untuk mengirim ulang laporan EOD ke pusat.", code = "OFFLINE", isNetworkError = true)
        }
        db.waitForPendingWrites().await()
        val docRef = db.collection("store_days").document(storeDayId)
        val snap = docRef.getSmart(true)
        if (!snap.exists() || snap.isSoftDeleted()) {
            val cached = localStore.getCachedStoreDays(activeBranchId()).firstOrNull { it.id == storeDayId }
                ?: throw ApiException("Data hari toko tidak ditemukan.", code = "VALIDATION")
            val now = FormatUtils.nowJakartaTimestamp()
            val syncedAudit = cached.auditTrail + StoreDayAuditEntry(
                timestamp = now,
                actor = currentUsername(),
                action = "EOD_SYNC",
                notes = "Sinkronisasi ulang laporan EOD ke pusat berhasil"
            )
            val synced = cached.copy(
                eodStatus = if (cached.isLocked) "SENT_TO_HO" else cached.eodStatus,
                auditTrail = syncedAudit,
                isPendingSync = false,
                updatedAt = now
            )
            docRef.set(storeDayToMap(synced), SetOptions.merge()).await()
            return synced
        }
        val current = FirestoreMappers.toStoreDay(snap)
        val now = FormatUtils.nowJakartaTimestamp()
        val nextAudit = current.auditTrail + StoreDayAuditEntry(
            timestamp = now,
            actor = currentUsername(),
            action = "EOD_SYNC",
            notes = "Sinkronisasi laporan EOD ke pusat terkonfirmasi"
        )
        val synced = current.copy(
            eodStatus = if (current.isLocked) "SENT_TO_HO" else current.eodStatus,
            auditTrail = nextAudit,
            isPendingSync = false,
            updatedAt = now
        )
        docRef.set(storeDayToMap(synced), SetOptions.merge()).await()
        localStore.saveCachedStoreDays(
            (listOf(synced) + localStore.getCachedStoreDays(synced.branchId)).distinctBy { it.id },
            synced.branchId
        )
        return synced
    }

    suspend fun getBranchDayMonitors(isOnline: Boolean = true): List<BranchDayMonitorItem> {
        requireOwner()
        val targetDate = FormatUtils.todayApiDate()
        val branches = runCatching { getBranches(isOnline) }
            .getOrElse { localStore.getCachedBranches() }
            .filter { it.isActive }
        val allDays = getStoreDays(branchFilterId = "ALL", limit = 300, isOnline = isOnline)
        val openShifts = runCatching {
            db.collection("shifts").whereEqualTo("status", "OPEN").getSmart(isOnline).documents
                .filterNot { it.isSoftDeleted() }
                .map(FirestoreMappers::toShift)
        }.getOrDefault(emptyList())

        return branches.map { branch ->
            val bDays = allDays.filter { it.branchId == branch.id }
            val todayDay = bDays.firstOrNull { it.businessDate == targetDate }
            val unclosedPrev = bDays
                .filter { it.sodStatus.equals("OPEN", ignoreCase = true) && !it.isLocked && it.businessDate != targetDate }
                .maxByOrNull { it.businessDate }
            val latestDay = bDays.maxByOrNull { it.businessDate }
            val branchOpenShifts = openShifts.count { it.branchId == branch.id }

            val alerts = mutableListOf<String>()
            if (unclosedPrev != null) {
                alerts.add("Belum EOD tgl ${FormatUtils.apiDateToDisplay(unclosedPrev.businessDate)}")
            }
            if (todayDay == null && unclosedPrev == null) {
                alerts.add("Belum membuka SOD hari ini")
            }
            if (todayDay?.eodStatus.equals("PENDING_SYNC", ignoreCase = true) ||
                latestDay?.eodStatus.equals("PENDING_SYNC", ignoreCase = true)
            ) {
                alerts.add("Laporan EOD menunggu sinkronisasi (Offline)")
            }
            val checkVarDay = todayDay ?: latestDay
            if (checkVarDay != null && checkVarDay.isLocked && !checkVarDay.isWithinTolerance) {
                alerts.add("Selisih kas di atas toleransi (${FormatUtils.formatRupiah(checkVarDay.cashVariance)})")
            }
            if (branchOpenShifts > 0) {
                alerts.add("$branchOpenShifts shift kasir masih OPEN")
            }

            val statusLabel = when {
                todayDay?.eodStatus.equals("SENT_TO_HO", ignoreCase = true) -> "EOD Terkirim"
                todayDay?.eodStatus.equals("PENDING_SYNC", ignoreCase = true) -> "EOD Pending Sync"
                todayDay?.isOpenForBusiness == true -> "Toko Buka (SOD)"
                unclosedPrev != null -> "EOD Tertunda (${FormatUtils.apiDateToDisplay(unclosedPrev.businessDate)})"
                else -> "Belum Buka SOD"
            }

            BranchDayMonitorItem(
                branch = branch,
                targetDate = targetDate,
                latestStoreDay = latestDay,
                todayStoreDay = todayDay,
                unclosedPreviousDay = unclosedPrev,
                openShiftCount = branchOpenShifts,
                statusLabel = statusLabel,
                alerts = alerts,
                hasAlert = alerts.isNotEmpty()
            )
        }
    }

    // ==================== TRANSFER STOK ANTAR CABANG ====================

    suspend fun getStockTransfers(
        branchFilterId: String = "ALL",
        statusFilter: String = "",
        isOnline: Boolean = true
    ): List<StockTransfer> {
        requireAdmin()
        val effectiveFilter = resolveLogisticsBranchFilter(branchFilterId)
        val snap = runCatching {
            db.collection("stock_transfers").getSmart(isOnline)
        }.getOrElse {
            return localStore.getCachedStockTransfers(effectiveFilter.ifBlank { "ALL" })
        }
        val list = snap.documents
            .filterNot { it.isSoftDeleted() }
            .map(FirestoreMappers::toStockTransfer)
            .filter { trf ->
                val matchBranch = effectiveFilter.isBlank() ||
                    effectiveFilter == "ALL" ||
                    trf.sourceBranchId == effectiveFilter ||
                    trf.targetBranchId == effectiveFilter
                val matchStatus = statusFilter.isBlank() ||
                    trf.status.equals(statusFilter, ignoreCase = true)
                matchBranch && matchStatus
            }
            .sortedWith(
                compareByDescending<StockTransfer> { it.transferDate.ifBlank { it.dispatchedAt } }
                    .thenByDescending { it.dispatchedAt }
                    .thenByDescending { it.id }
            )
        localStore.saveCachedStockTransfers(list, effectiveFilter.ifBlank { "ALL" })
        return list
    }

    suspend fun createAndDispatchStockTransfer(
        sourceBranchId: String,
        targetBranchId: String,
        items: List<StockTransferItemInput>,
        notes: String,
        transferType: String = "STANDARD",
        sourcePoId: String = "",
        sourcePoNumber: String = "",
        isOnline: Boolean = true
    ): StockTransfer {
        requireAdmin()
        if (!isOnline) {
            throw ApiException(
                "Transfer stok antar cabang membutuhkan koneksi internet agar stok kedua cabang sinkron.",
                code = "OFFLINE",
                isNetworkError = true
            )
        }
        val srcId = sourceBranchId.trim()
        val dstId = targetBranchId.trim()
        if (srcId.isBlank() || dstId.isBlank()) {
            throw ApiException("Cabang asal dan cabang tujuan wajib dipilih.", code = "VALIDATION")
        }
        if (srcId == dstId) {
            throw ApiException("Cabang asal dan cabang tujuan tidak boleh sama.", code = "VALIDATION")
        }
        if (!isCurrentDcManager() && srcId != activeBranchId()) {
            throw ApiException("Admin cabang hanya dapat mengirim transfer stok dari cabangnya sendiri.", code = "FORBIDDEN")
        }
        val srcActiveDay = requireActiveOpenStoreDay(srcId, true)
        val validInputs = items.filter { it.qty > 0 }
        if (validInputs.isEmpty()) {
            throw ApiException("Pilih minimal 1 produk dengan jumlah transfer > 0.", code = "VALIDATION")
        }
        val mergedInputs = validInputs
            .groupBy { it.productId }
            .map { (pid, list) -> StockTransferItemInput(productId = pid, qty = list.sumOf { it.qty }) }

        val now = FormatUtils.nowJakartaTimestamp()
        val apiDate = srcActiveDay.businessDate
        val dateKey = businessDateKey(apiDate)
        val actor = currentUsername()
        val cleanNotes = notes.trim()
        val cleanType = transferType.trim().uppercase().ifBlank { "STANDARD" }
        val cleanSourcePoId = sourcePoId.trim()
        val cleanSourcePoNum = sourcePoNumber.trim()
        val distinctIds = mergedInputs.map { it.productId }

        val clientId = FormatUtils.generateClientId()
        return try {
            val srcBranchRef = db.collection("branches").document(srcId)
            val dstBranchRef = db.collection("branches").document(dstId)
            val srcBsDocIds = distinctIds.associateWith { branchStockDocId(srcId, it) }
            val dstBsDocIds = distinctIds.associateWith { branchStockDocId(dstId, it) }
            val srcBsRefs = srcBsDocIds.mapValues { (_, docId) -> db.collection("branch_stocks").document(docId) }
            val dstBsRefs = dstBsDocIds.mapValues { (_, docId) -> db.collection("branch_stocks").document(docId) }
            val sourcePoRef = cleanSourcePoId.takeIf { it.isNotBlank() }?.let {
                db.collection("purchase_orders").document(it)
            }

            // PARALLEL PRE-READS (reduces 3*N sequential tx.get down to ~3 concurrent batch queries)
            val pre = coroutineScope {
                val srcBrDef = async { srcBranchRef.getSmart(true) }
                val dstBrDef = async { dstBranchRef.getSmart(true) }
                val prodDef = async { fetchDocumentsByIdsParallel("products", distinctIds, isOnline = true) }
                val srcBsDef = async { fetchDocumentsByIdsParallel("branch_stocks", srcBsDocIds.values, isOnline = true) }
                val dstBsDef = async { fetchDocumentsByIdsParallel("branch_stocks", dstBsDocIds.values, isOnline = true) }
                val poDef = async { sourcePoRef?.getSmart(true) }
                arrayOf(srcBrDef.await(), dstBrDef.await(), prodDef.await(), srcBsDef.await(), dstBsDef.await(), poDef.await())
            }
            val srcBranchSnap = pre[0] as DocumentSnapshot
            val dstBranchSnap = pre[1] as DocumentSnapshot
            @Suppress("UNCHECKED_CAST")
            val prodSnaps = pre[2] as Map<String, DocumentSnapshot>
            @Suppress("UNCHECKED_CAST")
            val srcBsSnapsByDoc = pre[3] as Map<String, DocumentSnapshot>
            @Suppress("UNCHECKED_CAST")
            val dstBsSnapsByDoc = pre[4] as Map<String, DocumentSnapshot>
            val sourcePoSnap = pre[5] as DocumentSnapshot?

            if (!srcBranchSnap.exists() || srcBranchSnap.isSoftDeleted()) {
                throw ApiException("Cabang asal tidak ditemukan.", code = "VALIDATION")
            }
            if (!dstBranchSnap.exists() || dstBranchSnap.isSoftDeleted()) {
                throw ApiException("Cabang tujuan tidak ditemukan.", code = "VALIDATION")
            }
            val srcBranch = FirestoreMappers.toBranch(srcBranchSnap)
            val dstBranch = FirestoreMappers.toBranch(dstBranchSnap)

            val trfId = fastTimeUniqueDocId("TRF", "", dateKey, clientId)

            val transferItems = mutableListOf<StockTransferItem>()
            val ops = mutableListOf<(WriteBatch) -> Unit>()

            mergedInputs.forEach { entry ->
                val pSnap = prodSnaps[entry.productId]
                if (pSnap == null || !pSnap.exists() || pSnap.isSoftDeleted()) {
                    throw ApiException("Produk ${entry.productId} tidak ditemukan.", code = "VALIDATION")
                }
                val prod = FirestoreMappers.toProduct(pSnap)
                val srcBsSnap = srcBsSnapsByDoc[srcBsDocIds[entry.productId]]
                val srcBs = if (srcBsSnap != null && srcBsSnap.exists() && !srcBsSnap.isSoftDeleted()) {
                    FirestoreMappers.toBranchStock(srcBsSnap)
                } else null
                val dstBsSnap = dstBsSnapsByDoc[dstBsDocIds[entry.productId]]
                val dstBs = if (dstBsSnap != null && dstBsSnap.exists() && !dstBsSnap.isSoftDeleted()) {
                    FirestoreMappers.toBranchStock(dstBsSnap)
                } else null

                val srcStockBefore = srcBs?.stock ?: 0
                val srcReservedBefore = srcBs?.reservedQty ?: 0
                val srcAvailable = (srcStockBefore - srcReservedBefore).coerceAtLeast(0)
                if (srcAvailable < entry.qty) {
                    throw ApiException(
                        "Stok tersedia \"${prod.name}\" di ${srcBranch.name} tidak cukup (fisik: $srcStockBefore, dikunci draft: $srcReservedBefore, siap kirim: $srcAvailable, diminta: ${entry.qty}).",
                        code = "VALIDATION"
                    )
                }

                // Lock reservedQty via atomic increment without overwriting live `stock`
                val srcRef = srcBsRefs[entry.productId]!!
                if (srcBs != null) {
                    val srcMap = mapOf<String, Any>(
                        "reservedQty" to FieldValue.increment(entry.qty.toLong()),
                        "branchName" to srcBranch.name,
                        "updatedAt" to now,
                        "isDeleted" to "FALSE"
                    )
                    ops.add { b -> b.set(srcRef, srcMap, SetOptions.merge()) }
                } else {
                    val srcMap = mapOf<String, Any>(
                        "id" to branchStockDocId(srcId, entry.productId),
                        "branchId" to srcId,
                        "branchName" to srcBranch.name,
                        "productId" to prod.id,
                        "stock" to srcStockBefore,
                        "reservedQty" to entry.qty,
                        "minStock" to prod.minStock,
                        "isActiveAtBranch" to FirestoreMappers.boolToFlag(true),
                        "updatedAt" to now,
                        "isDeleted" to "FALSE"
                    )
                    ops.add { b -> b.set(srcRef, srcMap, SetOptions.merge()) }
                }

                val dstRef = dstBsRefs[entry.productId]!!
                if (dstBs != null) {
                    val dstMap = mapOf<String, Any>(
                        "branchName" to dstBranch.name,
                        "inTransitQty" to FieldValue.increment(entry.qty.toLong()),
                        "isActiveAtBranch" to FirestoreMappers.boolToFlag(true),
                        "updatedAt" to now,
                        "isDeleted" to "FALSE"
                    )
                    ops.add { b -> b.set(dstRef, dstMap, SetOptions.merge()) }
                } else {
                    val dstMap = linkedMapOf<String, Any>(
                        "id" to branchStockDocId(dstId, entry.productId),
                        "branchId" to dstId,
                        "branchName" to dstBranch.name,
                        "productId" to prod.id,
                        "stock" to 0,
                        "minStock" to prod.minStock,
                        "inTransitQty" to entry.qty,
                        "isActiveAtBranch" to FirestoreMappers.boolToFlag(true),
                        "updatedAt" to now,
                        "isDeleted" to "FALSE",
                        "displayMinCapacity" to (srcBs?.displayMinCapacity ?: prod.displayMinCapacity),
                        "maxStockCapacity" to (srcBs?.maxStockCapacity ?: prod.maxStockCapacity),
                        "pkmQty" to (srcBs?.pkmQty ?: prod.pkmQty),
                        "leadTimeDays" to (srcBs?.leadTimeDays ?: prod.leadTimeDays),
                        "safetyStockDays" to (srcBs?.safetyStockDays ?: prod.safetyStockDays),
                        "shelfLifeDays" to (srcBs?.shelfLifeDays ?: prod.shelfLifeDays),
                        "pkmWindowDays" to (srcBs?.pkmWindowDays ?: prod.pkmWindowDays),
                        "minItemOrderQty" to (srcBs?.minItemOrderQty ?: prod.minItemOrderQty),
                        "skipBelowMinor" to FirestoreMappers.boolToFlag(srcBs?.skipBelowMinor ?: prod.skipBelowMinor)
                    )
                    ops.add { b -> b.set(dstRef, dstMap, SetOptions.merge()) }
                }

                transferItems.add(
                    StockTransferItem(
                        productId = prod.id,
                        sku = prod.sku,
                        productName = prod.name,
                        unit = prod.unit,
                        qty = entry.qty,
                        costPrice = prod.costPrice,
                        subtotal = prod.costPrice * entry.qty
                    )
                )
            }

            val totalQty = transferItems.sumOf { it.qty }
            val totalValue = transferItems.sumOf { it.subtotal }

            if (sourcePoRef != null && sourcePoSnap != null && sourcePoSnap.exists() && !sourcePoSnap.isSoftDeleted()) {
                val poUpdate = mapOf<String, Any>(
                    "status" to "APPROVED_IN_TRANSIT",
                    "approvedBy" to actor,
                    "approvedAt" to now,
                    "transferId" to trfId,
                    "transferNumber" to trfId,
                    "updatedAt" to now
                )
                ops.add { b -> b.update(sourcePoRef, poUpdate) }
            }

            val trfData = mapOf(
                "id" to trfId,
                "transferNumber" to trfId,
                "transferDate" to apiDate,
                "sourceBranchId" to srcId,
                "sourceBranchName" to srcBranch.name,
                "targetBranchId" to dstId,
                "targetBranchName" to dstBranch.name,
                "status" to "IN_TRANSIT",
                "transferMode" to "DRAFT_RESERVE",
                "transferType" to cleanType,
                "sourcePoId" to cleanSourcePoId,
                "sourcePoNumber" to cleanSourcePoNum,
                "receiptTimestampMillis" to 0L,
                "itemsJson" to FirestoreMappers.encodeStockTransferItemsToJson(transferItems),
                "totalQty" to totalQty,
                "totalValue" to totalValue,
                "notes" to cleanNotes,
                "dispatchedBy" to actor,
                "dispatchedAt" to now,
                "receivedBy" to "",
                "receivedAt" to "",
                "cancelledBy" to "",
                "cancelledAt" to "",
                "cancelReason" to "",
                "updatedAt" to now,
                "isDeleted" to "FALSE"
            )
            val trfDocRef = db.collection("stock_transfers").document(trfId)
            ops.add { b -> b.set(trfDocRef, trfData) }

            commitBatchOperations(ops)

            val created = StockTransfer(
                id = trfId,
                transferNumber = trfId,
                transferDate = apiDate,
                sourceBranchId = srcId,
                sourceBranchName = srcBranch.name,
                targetBranchId = dstId,
                targetBranchName = dstBranch.name,
                status = "IN_TRANSIT",
                items = transferItems,
                totalQty = totalQty,
                totalValue = totalValue,
                notes = cleanNotes,
                dispatchedBy = actor,
                dispatchedAt = now,
                transferMode = "DRAFT_RESERVE",
                transferType = cleanType,
                sourcePoId = cleanSourcePoId,
                sourcePoNumber = cleanSourcePoNum,
                receiptTimestampMillis = 0L,
                updatedAt = now
            )
            val nextCached = (listOf(created) + localStore.getCachedStockTransfers("ALL")).distinctBy { it.id }
            localStore.saveCachedStockTransfers(nextCached, "ALL")
            created
        } catch (t: Throwable) {
            throw mapFirestoreException(t)
        }
    }

    suspend fun receiveStockTransfer(transferId: String, isOnline: Boolean = true): StockTransfer {
        requireAdmin()
        if (!isOnline) {
            throw ApiException("Penerimaan transfer stok membutuhkan koneksi internet.", code = "OFFLINE", isNetworkError = true)
        }
        val cleanId = transferId.trim()
        if (cleanId.isBlank()) throw ApiException("ID transfer tidak valid.", code = "VALIDATION")

        val now = FormatUtils.nowJakartaTimestamp()
        val receiptTs = System.currentTimeMillis()
        val actor = currentUsername()
        val clientId = FormatUtils.generateClientId()
        val currentBid = activeBranchId()
        val isOwner = isCurrentOwner()
        val preTrfSnap = db.collection("stock_transfers").document(cleanId).getSmart(true)
        if (!preTrfSnap.exists() || preTrfSnap.isSoftDeleted()) {
            throw ApiException("Dokumen transfer stok tidak ditemukan.", code = "VALIDATION")
        }
        val preTrf = FirestoreMappers.toStockTransfer(preTrfSnap)
        if (!isOwner && preTrf.targetBranchId != currentBid) {
            throw ApiException(
                "Hanya cabang tujuan (${preTrf.targetBranchName}) atau Owner yang dapat menyimpan Receipt draft ini.",
                code = "FORBIDDEN"
            )
        }
        val dstActiveDay = requireActiveOpenStoreDay(preTrf.targetBranchId.ifBlank { currentBid }, true)
        val dstBusinessDate = dstActiveDay.businessDate
        val dstDateKey = businessDateKey(dstBusinessDate)
        val srcBusinessDate = resolveBranchBusinessDateOrFallback(preTrf.sourceBranchId, dstBusinessDate, true)
        val srcDateKey = businessDateKey(srcBusinessDate)
        val dateKey = dstDateKey

        return try {
            val trfRef = db.collection("stock_transfers").document(cleanId)
            val trfSnap = trfRef.getFreshServerFirst()
            if (!trfSnap.exists() || trfSnap.isSoftDeleted()) {
                throw ApiException("Dokumen transfer stok tidak ditemukan.", code = "VALIDATION")
            }
            val trf = FirestoreMappers.toStockTransfer(trfSnap)
            if (!trf.status.equals("IN_TRANSIT", ignoreCase = true)) {
                throw ApiException("Transfer ${trf.transferNumber} sudah berstatus ${trf.status}.", code = "VALIDATION")
            }
            if (!isOwner && trf.targetBranchId != currentBid) {
                throw ApiException(
                    "Hanya cabang tujuan (${trf.targetBranchName}) atau Owner yang dapat menyimpan Receipt draft ini.",
                    code = "FORBIDDEN"
                )
            }

            val srcId = trf.sourceBranchId
            val dstId = trf.targetBranchId
            val isReserveMode = trf.transferMode.equals("DRAFT_RESERVE", ignoreCase = true)
            val prodIds = trf.items.map { it.productId }.distinct()
            val srcBsDocIds = prodIds.associateWith { branchStockDocId(srcId, it) }
            val dstBsDocIds = prodIds.associateWith { branchStockDocId(dstId, it) }
            val srcBsRefs = srcBsDocIds.mapValues { (_, docId) -> db.collection("branch_stocks").document(docId) }
            val dstBsRefs = dstBsDocIds.mapValues { (_, docId) -> db.collection("branch_stocks").document(docId) }
            val sourcePoRef = trf.sourcePoId.takeIf { it.isNotBlank() }?.let {
                db.collection("purchase_orders").document(it)
            }

            // PARALLEL PRE-READS
            val pre = coroutineScope {
                val prodDef = async { fetchDocumentsByIdsParallel("products", prodIds, isOnline = true) }
                val srcBsDef = async {
                    if (isReserveMode) fetchDocumentsByIdsParallel("branch_stocks", srcBsDocIds.values, isOnline = true) else emptyMap()
                }
                val dstBsDef = async { fetchDocumentsByIdsParallel("branch_stocks", dstBsDocIds.values, isOnline = true) }
                val poDef = async { sourcePoRef?.getSmart(true) }
                arrayOf(prodDef.await(), srcBsDef.await(), dstBsDef.await(), poDef.await())
            }
            @Suppress("UNCHECKED_CAST")
            val prodSnaps = pre[0] as Map<String, DocumentSnapshot>
            @Suppress("UNCHECKED_CAST")
            val srcBsSnapsByDoc = pre[1] as Map<String, DocumentSnapshot>
            @Suppress("UNCHECKED_CAST")
            val dstBsSnapsByDoc = pre[2] as Map<String, DocumentSnapshot>
            val sourcePoSnap = pre[3] as DocumentSnapshot?

            val ops = mutableListOf<(WriteBatch) -> Unit>()
            var srcIdx = 0
            var dstIdx = 0

            trf.items.forEach { item ->
                val pSnap = prodSnaps[item.productId]
                val prod = if (pSnap != null && pSnap.exists()) FirestoreMappers.toProduct(pSnap) else null
                val srcSnap = srcBsSnapsByDoc[srcBsDocIds[item.productId]]
                val srcBs = if (srcSnap != null && srcSnap.exists() && !srcSnap.isSoftDeleted()) {
                    FirestoreMappers.toBranchStock(srcSnap)
                } else null
                val dstSnap = dstBsSnapsByDoc[dstBsDocIds[item.productId]]
                val dstBs = if (dstSnap != null && dstSnap.exists() && !dstSnap.isSoftDeleted()) {
                    FirestoreMappers.toBranchStock(dstSnap)
                } else null

                if (isReserveMode) {
                    val srcBefore = srcBs?.stock ?: 0
                    if (srcBefore < item.qty) {
                        throw ApiException(
                            "Stok pengirim (${trf.sourceBranchName}) untuk \"${item.productName}\" tersisa $srcBefore, kurang dari draft (${item.qty}).",
                            code = "VALIDATION"
                        )
                    }
                    val srcAfter = srcBefore - item.qty
                    val resDec = minOf(item.qty, (srcBs?.reservedQty ?: 0).coerceAtLeast(0))
                    val srcRef = srcBsRefs[item.productId]!!
                    val srcMap = linkedMapOf<String, Any>(
                        "branchName" to trf.sourceBranchName,
                        "stock" to FieldValue.increment(-item.qty.toLong()),
                        "updatedAt" to now,
                        "isDeleted" to "FALSE"
                    )
                    if (resDec > 0) {
                        srcMap["reservedQty"] = FieldValue.increment(-resDec.toLong())
                    } else {
                        srcMap["reservedQty"] = 0
                    }
                    ops.add { b -> b.set(srcRef, srcMap, SetOptions.merge()) }

                    srcIdx++
                    val srcStkId = fastTimeUniqueDocId("STK", srcId, srcDateKey, clientId, "TO${srcIdx.toString().padStart(2, '0')}")
                    val srcLogRef = db.collection("stock_logs").document(srcStkId)
                    val srcLogData = mapOf<String, Any>(
                        "id" to srcStkId,
                        "clientId" to "$clientId-TO-$srcIdx",
                        "branchId" to srcId,
                        "branchName" to trf.sourceBranchName,
                        "businessDate" to srcBusinessDate,
                        "productId" to item.productId,
                        "productName" to (prod?.name ?: item.productName),
                        "sku" to (prod?.sku ?: item.sku),
                        "type" to "TRANSFER_OUT",
                        "qtyChange" to -item.qty,
                        "stockBefore" to srcBefore,
                        "stockAfter" to srcAfter,
                        "referenceId" to trf.id,
                        "notes" to "Kirim draft ${trf.transferNumber} diterima ${trf.targetBranchName}",
                        "createdBy" to actor,
                        "createdAt" to now,
                        "updatedAt" to now,
                        "isDeleted" to "FALSE",
                        "_dk" to srcDateKey
                    )
                    ops.add { b -> b.set(srcLogRef, srcLogData) }
                }

                val dstBefore = dstBs?.stock ?: 0
                val dstAfter = dstBefore + item.qty
                val dstRef = dstBsRefs[item.productId]!!
                if (dstBs != null) {
                    val transitDec = minOf(item.qty, dstBs.inTransitQty.coerceAtLeast(0))
                    val dstMap = linkedMapOf<String, Any>(
                        "branchName" to trf.targetBranchName,
                        "stock" to FieldValue.increment(item.qty.toLong()),
                        "isActiveAtBranch" to FirestoreMappers.boolToFlag(true),
                        "updatedAt" to now,
                        "isDeleted" to "FALSE"
                    )
                    if (transitDec > 0) {
                        dstMap["inTransitQty"] = FieldValue.increment(-transitDec.toLong())
                    } else {
                        dstMap["inTransitQty"] = 0
                    }
                    ops.add { b -> b.set(dstRef, dstMap, SetOptions.merge()) }
                } else {
                    val dstMap = linkedMapOf<String, Any>(
                        "id" to branchStockDocId(dstId, item.productId),
                        "branchId" to dstId,
                        "branchName" to trf.targetBranchName,
                        "productId" to item.productId,
                        "stock" to item.qty,
                        "minStock" to (prod?.minStock ?: 5),
                        "inTransitQty" to 0,
                        "isActiveAtBranch" to FirestoreMappers.boolToFlag(true),
                        "updatedAt" to now,
                        "isDeleted" to "FALSE"
                    )
                    if (prod != null) {
                        dstMap["displayMinCapacity"] = prod.displayMinCapacity
                        dstMap["maxStockCapacity"] = prod.maxStockCapacity
                        dstMap["pkmQty"] = prod.pkmQty
                        dstMap["leadTimeDays"] = prod.leadTimeDays
                        dstMap["safetyStockDays"] = prod.safetyStockDays
                        dstMap["shelfLifeDays"] = prod.shelfLifeDays
                        dstMap["pkmWindowDays"] = prod.pkmWindowDays
                        dstMap["minItemOrderQty"] = prod.minItemOrderQty
                        dstMap["skipBelowMinor"] = FirestoreMappers.boolToFlag(prod.skipBelowMinor)
                    }
                    ops.add { b -> b.set(dstRef, dstMap, SetOptions.merge()) }
                }

                dstIdx++
                val dstStkId = fastTimeUniqueDocId("STK", dstId, dstDateKey, clientId, "TI${dstIdx.toString().padStart(2, '0')}")
                val dstLogRef = db.collection("stock_logs").document(dstStkId)
                val dstLogData = mapOf<String, Any>(
                    "id" to dstStkId,
                    "clientId" to "$clientId-TI-$dstIdx",
                    "branchId" to dstId,
                    "branchName" to trf.targetBranchName,
                    "businessDate" to dstBusinessDate,
                    "productId" to item.productId,
                    "productName" to (prod?.name ?: item.productName),
                    "sku" to (prod?.sku ?: item.sku),
                    "type" to "TRANSFER_IN",
                    "qtyChange" to item.qty,
                    "stockBefore" to dstBefore,
                    "stockAfter" to dstAfter,
                    "referenceId" to trf.id,
                    "notes" to "Receipt draft ${trf.transferNumber} dari ${trf.sourceBranchName}",
                    "createdBy" to actor,
                    "createdAt" to now,
                    "updatedAt" to now,
                    "isDeleted" to "FALSE",
                    "_dk" to dstDateKey
                )
                ops.add { b -> b.set(dstLogRef, dstLogData) }
            }

            // Re-verify status on server right before commit to guard against double-receipt
            val recheckSnap = trfRef.getFreshServerFirst()
            if (recheckSnap.exists() && !recheckSnap.isSoftDeleted()) {
                val recheckStatus = FirestoreMappers.toStockTransfer(recheckSnap).status
                if (!recheckStatus.equals("IN_TRANSIT", ignoreCase = true)) {
                    throw ApiException("Transfer ${trf.transferNumber} sudah berstatus $recheckStatus.", code = "VALIDATION")
                }
            }

            ops.add { b ->
                b.update(
                    trfRef,
                    mapOf(
                        "status" to "RECEIVED",
                        "receivedBy" to actor,
                        "receivedAt" to now,
                        "receiptTimestampMillis" to receiptTs,
                        "updatedAt" to now
                    )
                )
            }
            if (sourcePoRef != null && sourcePoSnap != null && sourcePoSnap.exists() && !sourcePoSnap.isSoftDeleted()) {
                ops.add { b ->
                    b.update(
                        sourcePoRef,
                        mapOf(
                            "status" to "RECEIVED",
                            "receivedBy" to actor,
                            "receivedAt" to now,
                            "updatedAt" to now
                        )
                    )
                }
            }

            commitBatchOperations(ops)

            trf.copy(
                status = "RECEIVED",
                receivedBy = actor,
                receivedAt = now,
                receiptTimestampMillis = receiptTs,
                updatedAt = now
            )
        } catch (t: Throwable) {
            throw mapFirestoreException(t)
        }
    }

    suspend fun cancelStockTransfer(transferId: String, reason: String, isOnline: Boolean = true): StockTransfer {
        requireAdmin()
        if (!isOnline) {
            throw ApiException("Pembatalan transfer stok membutuhkan koneksi internet.", code = "OFFLINE", isNetworkError = true)
        }
        val cleanId = transferId.trim()
        val cleanReason = reason.trim().ifBlank { "Dibatalkan" }
        val now = FormatUtils.nowJakartaTimestamp()
        val actor = currentUsername()
        val clientId = FormatUtils.generateClientId()
        val currentBid = activeBranchId()
        val isDcMgr = isCurrentDcManager()
        val preCancelSnap = db.collection("stock_transfers").document(cleanId).getSmart(true)
        if (!preCancelSnap.exists() || preCancelSnap.isSoftDeleted()) {
            throw ApiException("Dokumen transfer stok tidak ditemukan.", code = "VALIDATION")
        }
        val preCancelTrf = FirestoreMappers.toStockTransfer(preCancelSnap)
        val cancelActiveDay = requireActiveOpenStoreDay(preCancelTrf.sourceBranchId.ifBlank { currentBid }, true)
        val cancelBusinessDate = cancelActiveDay.businessDate
        val dateKey = businessDateKey(cancelBusinessDate)

        return try {
            db.runTransaction { tx ->
                val trfRef = db.collection("stock_transfers").document(cleanId)
                val trfSnap = tx.get(trfRef)
                if (!trfSnap.exists() || trfSnap.isSoftDeleted()) {
                    throw ApiException("Dokumen transfer stok tidak ditemukan.", code = "VALIDATION")
                }
                val trf = FirestoreMappers.toStockTransfer(trfSnap)
                if (!trf.status.equals("IN_TRANSIT", ignoreCase = true)) {
                    throw ApiException("Hanya transfer berstatus IN_TRANSIT yang dapat dibatalkan.", code = "VALIDATION")
                }
                if (!isDcMgr && trf.sourceBranchId != currentBid) {
                    throw ApiException("Hanya pengirim atau DC/Owner yang dapat membatalkan draft kiriman ini.", code = "FORBIDDEN")
                }

                val srcId = trf.sourceBranchId
                val dstId = trf.targetBranchId
                val isReserveMode = trf.transferMode.equals("DRAFT_RESERVE", ignoreCase = true)
                val stkCounterRef = db.collection("_counters").document(scopedCounterDocId("STK", srcId, dateKey))
                val prodIds = trf.items.map { it.productId }.distinct()
                val srcBsRefs = prodIds.associateWith { db.collection("branch_stocks").document(branchStockDocId(srcId, it)) }
                val dstBsRefs = prodIds.associateWith { db.collection("branch_stocks").document(branchStockDocId(dstId, it)) }
                val sourcePoRef = trf.sourcePoId.takeIf { it.isNotBlank() }?.let {
                    db.collection("purchase_orders").document(it)
                }

                val stkCounterSnap = if (!isReserveMode) tx.get(stkCounterRef) else null
                val srcBsSnaps = srcBsRefs.mapValues { (_, r) -> tx.get(r) }
                val dstBsSnaps = dstBsRefs.mapValues { (_, r) -> tx.get(r) }
                val sourcePoSnap = sourcePoRef?.let { tx.get(it) }
                val baseStkSeq = readCounterSeq(stkCounterSnap)

                val bsWrites = mutableListOf<Pair<DocumentReference, Map<String, Any>>>()
                val logWrites = mutableListOf<Pair<DocumentReference, Map<String, Any>>>()
                var idx = 0

                trf.items.forEach { item ->
                    val srcSnap = srcBsSnaps[item.productId]
                    val srcBs = if (srcSnap != null && srcSnap.exists() && !srcSnap.isSoftDeleted()) FirestoreMappers.toBranchStock(srcSnap) else null
                    val dstSnap = dstBsSnaps[item.productId]
                    val dstBs = if (dstSnap != null && dstSnap.exists() && !dstSnap.isSoftDeleted()) FirestoreMappers.toBranchStock(dstSnap) else null

                    val dstInTransitAfter = ((dstBs?.inTransitQty ?: 0) - item.qty).coerceAtLeast(0)
                    if (isReserveMode) {
                        val srcReservedAfter = ((srcBs?.reservedQty ?: 0) - item.qty).coerceAtLeast(0)
                        bsWrites.add(
                            srcBsRefs[item.productId]!! to mapOf(
                                "reservedQty" to srcReservedAfter,
                                "updatedAt" to now
                            )
                        )
                    } else {
                        val srcBefore = srcBs?.stock ?: 0
                        val srcAfter = srcBefore + item.qty
                        bsWrites.add(
                            srcBsRefs[item.productId]!! to mapOf(
                                "stock" to srcAfter,
                                "updatedAt" to now
                            )
                        )
                        idx++
                        val stkId = scopedDocId("STK", srcId, dateKey, baseStkSeq + idx)
                        logWrites.add(
                            db.collection("stock_logs").document(stkId) to mapOf(
                                "id" to stkId,
                                "clientId" to "$clientId-TC-$idx",
                                "branchId" to srcId,
                                "branchName" to trf.sourceBranchName,
                                "businessDate" to cancelBusinessDate,
                                "productId" to item.productId,
                                "productName" to item.productName,
                                "sku" to item.sku,
                                "type" to "TRANSFER_CANCEL",
                                "qtyChange" to item.qty,
                                "stockBefore" to srcBefore,
                                "stockAfter" to srcAfter,
                                "referenceId" to trf.id,
                                "notes" to "Batal transfer ${trf.transferNumber}: $cleanReason",
                                "createdBy" to actor,
                                "createdAt" to now,
                                "updatedAt" to now,
                                "isDeleted" to "FALSE",
                                "_dk" to dateKey
                            )
                        )
                    }

                    bsWrites.add(
                        dstBsRefs[item.productId]!! to mapOf(
                            "inTransitQty" to dstInTransitAfter,
                            "updatedAt" to now
                        )
                    )
                }

                if (!isReserveMode && idx > 0) {
                    tx.set(stkCounterRef, mapOf("count" to (baseStkSeq + idx), "seq" to (baseStkSeq + idx), "updatedAt" to now), SetOptions.merge())
                }
                bsWrites.forEach { (r, d) -> tx.set(r, d, SetOptions.merge()) }
                logWrites.forEach { (r, d) -> tx.set(r, d) }
                if (sourcePoRef != null && sourcePoSnap != null && sourcePoSnap.exists() && !sourcePoSnap.isSoftDeleted()) {
                    val linkedPo = FirestoreMappers.toPurchaseOrder(sourcePoSnap)
                    val revertStatus = if (linkedPo.masterPoId.isNotBlank()) "READY_TO_DISPATCH" else "SUBMITTED"
                    tx.update(
                        sourcePoRef,
                        mapOf(
                            "status" to revertStatus,
                            "transferId" to "",
                            "transferNumber" to "",
                            "updatedAt" to now
                        )
                    )
                }
                tx.update(
                    trfRef,
                    mapOf(
                        "status" to "CANCELLED",
                        "cancelledBy" to actor,
                        "cancelledAt" to now,
                        "cancelReason" to cleanReason,
                        "updatedAt" to now
                    )
                )

                trf.copy(
                    status = "CANCELLED",
                    cancelledBy = actor,
                    cancelledAt = now,
                    cancelReason = cleanReason,
                    updatedAt = now
                )
            }.await()
        } catch (t: Throwable) {
            throw mapFirestoreException(t)
        }
    }

    // ==================== PKM, ATURAN MINOR & PURCHASE ORDERS ====================

    private fun computeSuggestedOrderQty(
        needQty: Int,
        minorQty: Int,
        minItemOrderQty: Int,
        skipBelowMinor: Boolean
    ): Triple<Int, Boolean, String> {
        if (needQty <= 0) return Triple(0, false, "")
        val m = minorQty.coerceAtLeast(1)
        val minItem = minItemOrderQty.coerceAtLeast(1)
        if (skipBelowMinor && needQty < m) {
            return Triple(0, true, "Kebutuhan ($needQty) di bawah kelipatan Minor ($m)")
        }
        val effectiveBase = maxOf(needQty, minItem)
        val rounded = ((effectiveBase + m - 1) / m) * m
        return Triple(rounded, false, "")
    }

    private fun buildPkmCalculationsInternal(
        branchId: String,
        masterProducts: List<Product>,
        branchStocksMap: Map<String, BranchStock>,
        branchTxs: List<Transaction>,
        windowDaysOverride: Int? = null
    ): List<PkmCalculationItem> {
        val todayCal = java.util.Calendar.getInstance(FormatUtils.jakartaTimeZone)
        val sdf = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).apply {
            timeZone = FormatUtils.jakartaTimeZone
        }
        val todayStr = sdf.format(todayCal.time)

        val maxWindow = (windowDaysOverride ?: 56).coerceIn(7, 90)
        val minCal = (todayCal.clone() as java.util.Calendar).apply { add(java.util.Calendar.DAY_OF_YEAR, -maxWindow) }
        val minCutoffStr = sdf.format(minCal.time)

        // Daily sales map: productId -> (dateStr -> baseQty)
        val dailySalesByProduct = mutableMapOf<String, MutableMap<String, Int>>()
        branchTxs.filter { it.status.equals("COMPLETED", ignoreCase = true) }.forEach { tx ->
            val dStr = tx.businessDate.ifBlank { FormatUtils.toApiDateKey(tx.createdAt) }
            if (dStr.length == 10 && dStr >= minCutoffStr && dStr <= todayStr) {
                tx.items.forEach { item ->
                    val perDay = dailySalesByProduct.getOrPut(item.productId) { mutableMapOf() }
                    perDay[dStr] = (perDay[dStr] ?: 0) + item.resolvedBaseQty
                }
            }
        }

        return masterProducts.filter { it.isActive }.map { master ->
            val bs = branchStocksMap[master.id]
            val currentStock = bs?.stock ?: if (branchId.isBlank()) master.stock else 0
            val inTransit = bs?.inTransitQty ?: 0
            val minor = master.minorQty.coerceAtLeast(1)
            val leadTime = (bs?.leadTimeDays ?: master.leadTimeDays).coerceAtLeast(1)
            val safetyDays = (bs?.safetyStockDays ?: master.safetyStockDays).coerceAtLeast(0)
            val displayMin = (bs?.displayMinCapacity ?: master.displayMinCapacity).coerceAtLeast(0)
            val maxCap = (bs?.maxStockCapacity ?: master.maxStockCapacity).coerceAtLeast(0)
            val shelfLife = (bs?.shelfLifeDays ?: master.shelfLifeDays).coerceAtLeast(0)
            val windowDays = (windowDaysOverride ?: bs?.pkmWindowDays ?: master.pkmWindowDays).coerceIn(7, 90)
            val minItemOrder = (bs?.minItemOrderQty ?: master.minItemOrderQty).coerceAtLeast(1)
            val skipBelowMinor = bs?.skipBelowMinor ?: master.skipBelowMinor
            val minStockBase = bs?.minStock ?: master.minStock

            val cutoffCal = (todayCal.clone() as java.util.Calendar).apply { add(java.util.Calendar.DAY_OF_YEAR, -windowDays) }
            val cutoffStr = sdf.format(cutoffCal.time)

            val productDayMap = dailySalesByProduct[master.id].orEmpty()
                .filterKeys { it >= cutoffStr && it <= todayStr }
            val dayQtys = productDayMap.values.filter { it > 0 }.sorted()

            // Exclude promo/extreme spike days when sufficient observations exist
            var excludedSpikes = 0
            val cleanSum: Int
            if (dayQtys.size >= 4) {
                val mean = dayQtys.average()
                val variance = dayQtys.map { (it - mean) * (it - mean) }.average()
                val stddev = kotlin.math.sqrt(variance)
                val median = if (dayQtys.size % 2 == 1) {
                    dayQtys[dayQtys.size / 2].toDouble()
                } else {
                    (dayQtys[dayQtys.size / 2 - 1] + dayQtys[dayQtys.size / 2]) / 2.0
                }
                val spikeThreshold = maxOf(mean + 2.0 * stddev, median * 2.5)
                val filtered = dayQtys.filter { q ->
                    if (spikeThreshold > 0.0 && q.toDouble() > spikeThreshold) {
                        excludedSpikes++
                        false
                    } else true
                }
                cleanSum = filtered.sum()
            } else {
                cleanSum = dayQtys.sum()
            }

            val avgDaily = if (dayQtys.isNotEmpty()) {
                kotlin.math.round((cleanSum.toDouble() / windowDays.toDouble()) * 100.0) / 100.0
            } else {
                (bs?.avgDailySales ?: 0.0)
            }

            val leadDemand = kotlin.math.ceil(avgDaily * leadTime.toDouble()).toInt()
            val safetyQty = kotlin.math.ceil(avgDaily * safetyDays.toDouble()).toInt()
            val rawPkm = leadDemand + safetyQty

            val floorMin = maxOf(displayMin, minStockBase)
            val expiryCap = if (shelfLife > 0 && avgDaily > 0.0) {
                kotlin.math.floor(avgDaily * shelfLife.toDouble()).toInt().coerceAtLeast(1)
            } else Int.MAX_VALUE
            val upperCap = if (maxCap > 0) minOf(maxCap, expiryCap) else expiryCap
            val recommendedPkm = when {
                upperCap < Int.MAX_VALUE && upperCap < floorMin -> upperCap.coerceAtLeast(0)
                upperCap < Int.MAX_VALUE -> rawPkm.coerceAtLeast(floorMin).coerceAtMost(upperCap)
                else -> rawPkm.coerceAtLeast(floorMin)
            }

            val prevPkm = bs?.pkmQty ?: 0
            val evalPkm = if (prevPkm > 0) prevPkm else recommendedPkm
            val needQty = (evalPkm - (currentStock + inTransit)).coerceAtLeast(0)
            val (suggestedOrder, skipped, skipReason) = computeSuggestedOrderQty(
                needQty = needQty,
                minorQty = minor,
                minItemOrderQty = minItemOrder,
                skipBelowMinor = skipBelowMinor
            )

            PkmCalculationItem(
                productId = master.id,
                sku = master.sku,
                productName = master.name,
                unit = master.unit,
                currentStock = currentStock,
                inTransitQty = inTransit,
                minorQty = minor,
                leadTimeDays = leadTime,
                safetyStockDays = safetyDays,
                displayMinCapacity = displayMin,
                maxStockCapacity = maxCap,
                shelfLifeDays = shelfLife,
                windowDays = windowDays,
                activeSalesDays = dayQtys.size,
                excludedSpikeDays = excludedSpikes,
                avgDailySales = avgDaily,
                safetyStockQty = safetyQty,
                rawPkmQty = rawPkm,
                previousPkmQty = prevPkm,
                recommendedPkmQty = recommendedPkm,
                minItemOrderQty = minItemOrder,
                skipBelowMinor = skipBelowMinor,
                needQty = needQty,
                suggestedOrderQty = suggestedOrder,
                isSkippedBelowMinor = skipped,
                skipReason = skipReason
            )
        }.sortedWith(compareByDescending<PkmCalculationItem> { it.suggestedOrderQty }.thenBy { it.productName.lowercase() })
    }

    suspend fun calculateBranchPkmSuggestions(
        branchId: String = activeBranchId(),
        windowDaysOverride: Int? = null,
        isOnline: Boolean = true
    ): List<PkmCalculationItem> {
        requireAdmin()
        val resolvedBranchId = branchId.ifBlank { activeBranchId() }
        val masterDocs = runCatching { db.collection("products").getSmart(isOnline).documents }.getOrNull()
        val masters = masterDocs?.filterNot { it.isSoftDeleted() }?.map(FirestoreMappers::toProduct)
            ?: localStore.getCachedProducts(resolvedBranchId)

        val bsDocs = runCatching {
            if (resolvedBranchId.isNotBlank()) {
                db.collection("branch_stocks").whereEqualTo("branchId", resolvedBranchId).getSmart(isOnline).documents
            } else emptyList()
        }.getOrNull()
        val bsMap = bsDocs?.filterNot { it.isSoftDeleted() }?.map(FirestoreMappers::toBranchStock)?.associateBy { it.productId }
            ?: emptyMap()

        val txDocs = runCatching {
            if (resolvedBranchId.isNotBlank()) {
                db.collection("transactions").whereEqualTo("branchId", resolvedBranchId).getSmart(isOnline).documents
            } else {
                db.collection("transactions").getSmart(isOnline).documents
            }
        }.getOrNull()
        val txs = txDocs?.filterNot { it.isSoftDeleted() }?.map(FirestoreMappers::toTransaction)
            ?: localStore.getCachedTransactions(resolvedBranchId)

        return buildPkmCalculationsInternal(resolvedBranchId, masters, bsMap, txs, windowDaysOverride)
    }

    suspend fun saveProductPkmConfig(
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
        skipBelowMinor: Boolean,
        isOnline: Boolean = true
    ): BranchStock {
        requireDcManager()
        val cleanBid = branchId.ifBlank { activeBranchId() }
        if (cleanBid.isBlank() || productId.isBlank()) {
            throw ApiException("Cabang dan produk wajib valid untuk mengatur PKM.", code = "VALIDATION")
        }
        requireActiveOpenStoreDay(cleanBid, isOnline)
        val cleanPkm = pkmQty.coerceAtLeast(0)
        val cleanDisplayMin = displayMinCapacity.coerceAtLeast(0)
        val cleanMaxCap = maxStockCapacity.coerceAtLeast(0)
        val cleanLead = leadTimeDays.coerceIn(1, 60)
        val cleanSafety = safetyStockDays.coerceIn(0, 30)
        val cleanShelf = shelfLifeDays.coerceAtLeast(0)
        val cleanWindow = pkmWindowDays.coerceIn(7, 90)
        val cleanMinItem = minItemOrderQty.coerceAtLeast(1)
        val now = FormatUtils.nowJakartaTimestamp()

        val bsDocId = branchStockDocId(cleanBid, productId)
        val bsRef = db.collection("branch_stocks").document(bsDocId)
        val existingSnap = runCatching { bsRef.getSmart(isOnline) }.getOrNull()
        val existingBs = if (existingSnap != null && existingSnap.exists() && !existingSnap.isSoftDeleted()) {
            FirestoreMappers.toBranchStock(existingSnap)
        } else null
        val branchName = branchesCacheNameOrFallback(cleanBid)
        val prodSnap = runCatching { db.collection("products").document(productId).getSmart(isOnline) }.getOrNull()
        val prodMinStock = if (prodSnap != null && prodSnap.exists()) FirestoreMappers.toProduct(prodSnap).minStock else 5

        val data = mapOf(
            "id" to bsDocId,
            "branchId" to cleanBid,
            "branchName" to branchName,
            "productId" to productId,
            "stock" to (existingBs?.stock ?: 0),
            "minStock" to (existingBs?.minStock ?: prodMinStock),
            "displayMinCapacity" to cleanDisplayMin,
            "maxStockCapacity" to cleanMaxCap,
            "pkmQty" to cleanPkm,
            "inTransitQty" to (existingBs?.inTransitQty ?: 0),
            "leadTimeDays" to cleanLead,
            "safetyStockDays" to cleanSafety,
            "shelfLifeDays" to cleanShelf,
            "pkmWindowDays" to cleanWindow,
            "minItemOrderQty" to cleanMinItem,
            "skipBelowMinor" to FirestoreMappers.boolToFlag(skipBelowMinor),
            "avgDailySales" to (existingBs?.avgDailySales ?: 0.0),
            "pkmUpdatedAt" to now,
            "isActiveAtBranch" to FirestoreMappers.boolToFlag(existingBs?.isActiveAtBranch ?: true),
            "updatedAt" to now,
            "isDeleted" to "FALSE"
        )
        val task = bsRef.set(data, SetOptions.merge())
        if (isOnline) {
            withTimeoutOrNull(8000L) { task.await() }
        }
        val dcId = resolveHeadOfficeBranchIdFallback()
        if (cleanBid == dcId) {
            runCatching {
                val masterTask = db.collection("products").document(productId).set(
                    mapOf(
                        "displayMinCapacity" to cleanDisplayMin,
                        "maxStockCapacity" to cleanMaxCap,
                        "leadTimeDays" to cleanLead,
                        "safetyStockDays" to cleanSafety,
                        "shelfLifeDays" to cleanShelf,
                        "pkmWindowDays" to cleanWindow,
                        "minItemOrderQty" to cleanMinItem,
                        "skipBelowMinor" to FirestoreMappers.boolToFlag(skipBelowMinor),
                        "updatedAt" to now
                    ),
                    SetOptions.merge()
                )
                if (isOnline) withTimeoutOrNull(5000L) { masterTask.await() }
            }
        }
        return BranchStock(
            id = bsDocId,
            branchId = cleanBid,
            branchName = branchName,
            productId = productId,
            stock = existingBs?.stock ?: 0,
            minStock = existingBs?.minStock ?: prodMinStock,
            displayMinCapacity = cleanDisplayMin,
            maxStockCapacity = cleanMaxCap,
            pkmQty = cleanPkm,
            inTransitQty = existingBs?.inTransitQty ?: 0,
            leadTimeDays = cleanLead,
            safetyStockDays = cleanSafety,
            shelfLifeDays = cleanShelf,
            pkmWindowDays = cleanWindow,
            minItemOrderQty = cleanMinItem,
            skipBelowMinor = skipBelowMinor,
            avgDailySales = existingBs?.avgDailySales ?: 0.0,
            pkmUpdatedAt = now,
            reservedQty = existingBs?.reservedQty ?: 0,
            badStockQty = existingBs?.badStockQty ?: 0,
            isActiveAtBranch = existingBs?.isActiveAtBranch ?: true,
            updatedAt = now
        )
    }

    suspend fun applyRecalculatedPkmForBranch(
        branchId: String,
        windowDaysOverride: Int? = null,
        isOnline: Boolean = true
    ): List<PkmCalculationItem> {
        requireDcManager()
        val resolvedBranchId = branchId.ifBlank { activeBranchId() }
        requireActiveOpenStoreDay(resolvedBranchId, isOnline)
        val items = calculateBranchPkmSuggestions(resolvedBranchId, windowDaysOverride, isOnline)
        if (items.isEmpty()) return emptyList()
        val branchName = branchesCacheNameOrFallback(resolvedBranchId)
        val now = FormatUtils.nowJakartaTimestamp()

        for (chunk in items.chunked(350)) {
            val batch = db.batch()
            chunk.forEach { calc ->
                val bsDocId = branchStockDocId(resolvedBranchId, calc.productId)
                val ref = db.collection("branch_stocks").document(bsDocId)
                batch.set(
                    ref,
                    mapOf(
                        "id" to bsDocId,
                        "branchId" to resolvedBranchId,
                        "branchName" to branchName,
                        "productId" to calc.productId,
                        "stock" to calc.currentStock,
                        "pkmQty" to calc.recommendedPkmQty,
                        "avgDailySales" to calc.avgDailySales,
                        "pkmWindowDays" to calc.windowDays,
                        "pkmUpdatedAt" to now,
                        "updatedAt" to now,
                        "isDeleted" to "FALSE"
                    ),
                    SetOptions.merge()
                )
            }
            val commitTask = batch.commit()
            if (isOnline) {
                withTimeoutOrNull(10000L) { commitTask.await() }
            }
        }
        return items.map { calc ->
            val need = (calc.recommendedPkmQty - (calc.currentStock + calc.inTransitQty)).coerceAtLeast(0)
            val (sugg, skipped, reason) = computeSuggestedOrderQty(need, calc.minorQty, calc.minItemOrderQty, calc.skipBelowMinor)
            calc.copy(
                previousPkmQty = calc.recommendedPkmQty,
                needQty = need,
                suggestedOrderQty = sugg,
                isSkippedBelowMinor = skipped,
                skipReason = reason
            )
        }
    }

    private fun branchesCacheNameOrFallback(branchId: String): String {
        return localStore.getCachedBranches().firstOrNull { it.id == branchId }?.name.orEmpty()
    }

    suspend fun previewAutoPoForBranch(
        branchId: String = activeBranchId(),
        isOnline: Boolean = true
    ): AutoPoPreviewSummary {
        val resolvedBranchId = branchId.ifBlank { activeBranchId() }
        val branchName = branchesCacheNameOrFallback(resolvedBranchId)
        val targetBranchObj = localStore.getCachedBranches().firstOrNull { it.id == resolvedBranchId }
            ?: resolveHeadOfficeBranch(isOnline)?.takeIf { it.id == resolvedBranchId }
        if (targetBranchObj?.isHeadOffice == true) {
            return AutoPoPreviewSummary(
                branchId = resolvedBranchId,
                branchName = branchName.ifBlank { targetBranchObj.name }
            )
        }
        val masterDocs = runCatching { db.collection("products").getSmart(isOnline).documents }.getOrNull()
        val masters = (masterDocs?.filterNot { it.isSoftDeleted() }?.map(FirestoreMappers::toProduct)
            ?: localStore.getCachedProducts(resolvedBranchId)).filter { it.isActive }
        val masterById = masters.associateBy { it.id }

        val bsDocs = runCatching {
            if (resolvedBranchId.isNotBlank()) {
                db.collection("branch_stocks").whereEqualTo("branchId", resolvedBranchId).getSmart(isOnline).documents
            } else emptyList()
        }.getOrNull()
        val bsMap = bsDocs?.filterNot { it.isSoftDeleted() }?.map(FirestoreMappers::toBranchStock)?.associateBy { it.productId }
            ?: emptyMap()

        val txDocs = runCatching {
            if (resolvedBranchId.isNotBlank()) {
                db.collection("transactions").whereEqualTo("branchId", resolvedBranchId).getSmart(isOnline).documents
            } else emptyList()
        }.getOrNull()
        val txs = txDocs?.filterNot { it.isSoftDeleted() }?.map(FirestoreMappers::toTransaction)
            ?: localStore.getCachedTransactions(resolvedBranchId)

        val suppliers = runCatching {
            db.collection("suppliers").getSmart(isOnline).documents
                .filterNot { it.isSoftDeleted() }
                .map(FirestoreMappers::toSupplier)
                .filter { it.isActive }
        }.getOrDefault(emptyList())

        val calcs = buildPkmCalculationsInternal(resolvedBranchId, masters, bsMap, txs)
        val eligibleItems = mutableListOf<PurchaseOrderItem>()
        val skippedItems = mutableListOf<PurchaseOrderItem>()

        calcs.forEach { calc ->
            val master = masterById[calc.productId] ?: return@forEach
            val linkedSupplier = suppliers.firstOrNull { calc.productId in it.productIds }
            val evalPkm = if (calc.previousPkmQty > 0) calc.previousPkmQty else calc.recommendedPkmQty
            if (calc.needQty <= 0) return@forEach

            val poItem = PurchaseOrderItem(
                productId = calc.productId,
                sku = calc.sku,
                productName = calc.productName,
                unit = calc.unit,
                supplierId = linkedSupplier?.id.orEmpty(),
                supplierName = linkedSupplier?.name.orEmpty(),
                pkmQty = evalPkm,
                currentStock = calc.currentStock,
                inTransitQty = calc.inTransitQty,
                needQty = calc.needQty,
                minorQty = calc.minorQty,
                minItemOrderQty = calc.minItemOrderQty,
                suggestedQty = calc.suggestedOrderQty,
                orderedQty = calc.suggestedOrderQty,
                unitCostPrice = master.costPrice,
                estimatedSubtotal = calc.suggestedOrderQty * master.costPrice,
                isBkl = master.isBkl,
                isSkippedBelowMinor = calc.isSkippedBelowMinor,
                skipReason = calc.skipReason
            )
            if (calc.isSkippedBelowMinor || calc.suggestedOrderQty <= 0) {
                skippedItems.add(poItem)
            } else {
                eligibleItems.add(poItem)
            }
        }

        val warnings = mutableListOf<String>()
        eligibleItems.groupBy { it.supplierId }.forEach { (supId, list) ->
            if (supId.isBlank()) return@forEach
            val sup = suppliers.firstOrNull { it.id == supId } ?: return@forEach
            val sumAmt = list.sumOf { it.estimatedSubtotal }
            val sumQty = list.sumOf { it.orderedQty }
            if (sup.minOrderAmount > 0.0 && sumAmt < sup.minOrderAmount) {
                warnings.add("${sup.name}: Total Rp ${sumAmt.toInt()} di bawah min. nota Rp ${sup.minOrderAmount.toInt()}")
            }
            if (sup.minOrderQty > 0 && sumQty < sup.minOrderQty) {
                warnings.add("${sup.name}: Total $sumQty unit di bawah min. order ${sup.minOrderQty} unit")
            }
        }

        return AutoPoPreviewSummary(
            branchId = resolvedBranchId,
            branchName = branchName,
            eligibleItems = eligibleItems,
            skippedItems = skippedItems,
            totalOrderQty = eligibleItems.sumOf { it.orderedQty },
            totalEstimatedAmount = eligibleItems.sumOf { it.estimatedSubtotal },
            supplierMinNoteWarnings = warnings
        )
    }

    private suspend fun createAutoPurchaseOrdersFromEodPreview(
        preview: AutoPoPreviewSummary,
        storeDay: StoreDay,
        isOnline: Boolean
    ): List<PurchaseOrder> {
        if (preview.eligibleItems.isEmpty()) return emptyList()
        val now = FormatUtils.nowJakartaTimestamp()
        val apiDate = storeDay.businessDate.ifBlank { FormatUtils.todayApiDate() }
        val dateKey = businessDateKey(apiDate)
        val actor = currentUsername()
        val branchId = preview.branchId.ifBlank { storeDay.branchId }
        val branchName = preview.branchName.ifBlank { storeDay.branchName }

        val suppliersById = runCatching {
            db.collection("suppliers").getSmart(isOnline).documents
                .filterNot { it.isSoftDeleted() }
                .map(FirestoreMappers::toSupplier)
                .associateBy { it.id }
        }.getOrDefault(emptyMap())

        val grouped = preview.eligibleItems.groupBy { it.supplierId to it.isBkl }
        val createdPos = mutableListOf<PurchaseOrder>()

        for ((idx, entry) in grouped.entries.withIndex()) {
            val (supId, isBklGroup) = entry.key
            val groupItems = entry.value
            val sup = suppliersById[supId]
            val supName = sup?.name ?: groupItems.firstOrNull()?.supplierName?.ifBlank { "Supplier Umum / Belum Ditentukan" }.orEmpty()
            val skippedForSup = preview.skippedItems.filter { it.supplierId == supId && it.isBkl == isBklGroup }
            val totalQty = groupItems.sumOf { it.orderedQty }
            val totalAmt = groupItems.sumOf { it.estimatedSubtotal }
            val minAmtReq = sup?.minOrderAmount ?: 0.0
            val minQtyReq = sup?.minOrderQty ?: 0
            val belowWarn = buildString {
                if (minAmtReq > 0.0 && totalAmt < minAmtReq) {
                    append("Nilai PO (${FormatUtils.formatRupiah(totalAmt)}) di bawah minimal nota supplier (${FormatUtils.formatRupiah(minAmtReq)}). ")
                }
                if (minQtyReq > 0 && totalQty < minQtyReq) {
                    append("Total Qty PO ($totalQty) di bawah minimal qty supplier ($minQtyReq).")
                }
            }.trim()

            val tag = branchCodeTag(branchId).ifBlank { "HO" }
            val suffix = "${Random.nextInt(100, 999)}${idx + 1}"
            val poId = if (isBklGroup) "PO-BKL-$tag-$dateKey-$suffix" else "PO-$tag-$dateKey-$suffix"
            val resolvedPoType = if (isBklGroup) "AUTO_EOD_BKL" else "AUTO_EOD"
            val resolvedStatus = if (isBklGroup) "BKL_DRAFT_SUPPLIER" else "SUBMITTED"
            val resolvedNotes = if (isBklGroup) {
                "Draft PO BKL Otomatis EOD tgl ${FormatUtils.apiDateToDisplay(storeDay.businessDate)} -> Supplier $supName (Langsung ke Toko)"
            } else {
                "PO Otomatis EOD PKM tgl ${FormatUtils.apiDateToDisplay(storeDay.businessDate)} (Ke DC)"
            }
            val poData = mapOf(
                "id" to poId,
                "poNumber" to poId,
                "poDate" to apiDate,
                "businessDate" to storeDay.businessDate,
                "storeDayId" to storeDay.id,
                "branchId" to branchId,
                "branchName" to branchName,
                "supplierId" to supId,
                "supplierName" to supName,
                "poType" to resolvedPoType,
                "status" to resolvedStatus,
                "isBklPo" to FirestoreMappers.boolToFlag(isBklGroup),
                "itemsJson" to FirestoreMappers.encodePurchaseOrderItemsToJson(groupItems),
                "skippedItemsJson" to FirestoreMappers.encodePurchaseOrderItemsToJson(skippedForSup),
                "totalOrderedQty" to totalQty,
                "totalEstimatedAmount" to totalAmt,
                "minOrderAmountRequired" to minAmtReq,
                "minOrderQtyRequired" to minQtyReq,
                "belowMinNoteWarning" to belowWarn,
                "notes" to resolvedNotes,
                "createdBy" to actor,
                "createdAt" to now,
                "approvedBy" to "",
                "approvedAt" to "",
                "receivedBy" to "",
                "receivedAt" to "",
                "rejectedBy" to "",
                "rejectedAt" to "",
                "rejectReason" to "",
                "updatedAt" to now,
                "isDeleted" to "FALSE"
            )
            val ref = db.collection("purchase_orders").document(poId)
            if (isOnline) {
                runCatching { withTimeoutOrNull(8000L) { ref.set(poData, SetOptions.merge()).await() } }
            } else {
                ref.set(poData, SetOptions.merge())
            }
            createdPos.add(
                PurchaseOrder(
                    id = poId,
                    poNumber = poId,
                    poDate = apiDate,
                    businessDate = storeDay.businessDate,
                    storeDayId = storeDay.id,
                    branchId = branchId,
                    branchName = branchName,
                    supplierId = supId,
                    supplierName = supName,
                    poType = resolvedPoType,
                    status = resolvedStatus,
                    isBklPo = isBklGroup,
                    items = groupItems,
                    skippedItems = skippedForSup,
                    totalOrderedQty = totalQty,
                    totalEstimatedAmount = totalAmt,
                    minOrderAmountRequired = minAmtReq,
                    minOrderQtyRequired = minQtyReq,
                    belowMinNoteWarning = belowWarn,
                    notes = resolvedNotes,
                    createdBy = actor,
                    createdAt = now,
                    updatedAt = now,
                    isPendingSync = !isOnline
                )
            )
        }
        val cachedPos = (createdPos + localStore.getCachedPurchaseOrders(branchId)).distinctBy { it.id }
        localStore.saveCachedPurchaseOrders(cachedPos, branchId)
        return createdPos
    }

    suspend fun getPurchaseOrders(
        branchFilterId: String = "ALL",
        statusFilter: String = "",
        isOnline: Boolean = true
    ): List<PurchaseOrder> {
        requireAdmin()
        val effectiveFilter = resolveLogisticsBranchFilter(branchFilterId)
        val snap = runCatching {
            db.collection("purchase_orders").getSmart(isOnline)
        }.getOrElse {
            return localStore.getCachedPurchaseOrders(effectiveFilter.ifBlank { "ALL" })
        }
        val list = snap.documents
            .filterNot { it.isSoftDeleted() }
            .map(FirestoreMappers::toPurchaseOrder)
            .filter { po ->
                val matchBranch = effectiveFilter.isBlank() ||
                    effectiveFilter == "ALL" ||
                    po.branchId == effectiveFilter
                val matchStatus = statusFilter.isBlank() ||
                    po.status.equals(statusFilter, ignoreCase = true)
                matchBranch && matchStatus
            }
            .sortedWith(
                compareByDescending<PurchaseOrder> { it.poDate.ifBlank { it.createdAt } }
                    .thenByDescending { it.createdAt }
                    .thenByDescending { it.id }
            )
        localStore.saveCachedPurchaseOrders(list, effectiveFilter.ifBlank { "ALL" })
        return list
    }

    suspend fun createPurchaseOrder(
        branchId: String,
        supplierId: String,
        items: List<PurchaseOrderItemInput>,
        notes: String,
        isOnline: Boolean = true
    ): PurchaseOrder {
        requireAdmin()
        val resolvedBranchId = if (isCurrentDcManager()) branchId.ifBlank { activeBranchId() } else activeBranchId()
        if (resolvedBranchId.isBlank()) {
            throw ApiException("Cabang tujuan PO wajib dipilih.", code = "VALIDATION")
        }
        val dcBranch = resolveHeadOfficeBranch(isOnline)
        val targetBranchMeta = localStore.getCachedBranches().firstOrNull { it.id == resolvedBranchId }
        if (targetBranchMeta?.isHeadOffice == true || (dcBranch != null && dcBranch.id == resolvedBranchId)) {
            throw ApiException(
                "Gudang DC / Head Office tidak dapat membuat PO Cabang untuk dirinya sendiri. Gunakan menu PO Induk / PO Buffer DC ke Supplier.",
                code = "VALIDATION"
            )
        }
        val validInputs = items.filter { it.orderedQty > 0 }
        if (validInputs.isEmpty()) {
            throw ApiException("Isi minimal 1 barang dengan jumlah PO > 0.", code = "VALIDATION")
        }
        val mergedInputs = validInputs.groupBy { it.productId }.map { (pid, list) ->
            PurchaseOrderItemInput(
                productId = pid,
                orderedQty = list.sumOf { it.orderedQty },
                unitCostPrice = list.last().unitCostPrice
            )
        }

        val now = FormatUtils.nowJakartaTimestamp()
        val actor = currentUsername()
        val branchName = branchesCacheNameOrFallback(resolvedBranchId).ifBlank { activeBranchName() }
        val activeDay = requireActiveOpenStoreDay(resolvedBranchId, isOnline)
        val apiDate = activeDay.businessDate
        val dateKey = businessDateKey(apiDate)
        val cleanNotes = notes.trim()

        val sup = supplierId.takeIf { it.isNotBlank() }?.let { sid ->
            runCatching { db.collection("suppliers").document(sid).getSmart(isOnline) }
                .getOrNull()?.takeIf { it.exists() && !it.isSoftDeleted() }
                ?.let(FirestoreMappers::toSupplier)
        }

        val calcs = runCatching {
            calculateBranchPkmSuggestions(resolvedBranchId, null, isOnline).associateBy { it.productId }
        }.getOrDefault(emptyMap())

        val prodSnaps = mergedInputs.associate { entry ->
            entry.productId to runCatching {
                db.collection("products").document(entry.productId).getSmart(isOnline)
            }.getOrNull()
        }

        val poItems = mergedInputs.map { entry ->
            val pSnap = prodSnaps[entry.productId]
            val prod = if (pSnap != null && pSnap.exists()) FirestoreMappers.toProduct(pSnap)
            else localStore.getCachedProducts().firstOrNull { it.id == entry.productId }
                ?: throw ApiException("Produk ${entry.productId} tidak ditemukan.", code = "VALIDATION")
            val calc = calcs[prod.id]
            val minor = prod.minorQty.coerceAtLeast(1)
            val mQty = entry.orderedQty
            val cost = if (entry.unitCostPrice > 0.0) entry.unitCostPrice else prod.costPrice
            PurchaseOrderItem(
                productId = prod.id,
                sku = prod.sku,
                productName = prod.name,
                unit = prod.unit,
                supplierId = sup?.id.orEmpty(),
                supplierName = sup?.name.orEmpty(),
                pkmQty = calc?.recommendedPkmQty ?: prod.pkmQty,
                currentStock = calc?.currentStock ?: prod.stock,
                inTransitQty = calc?.inTransitQty ?: prod.inTransitQty,
                needQty = calc?.needQty ?: 0,
                minorQty = minor,
                minItemOrderQty = calc?.minItemOrderQty ?: prod.minItemOrderQty,
                suggestedQty = calc?.suggestedOrderQty ?: mQty,
                orderedQty = mQty,
                unitCostPrice = cost,
                estimatedSubtotal = mQty * cost,
                isBkl = prod.isBkl
            )
        }

        val groupedByBkl = poItems.groupBy { it.isBkl }
        val tag = branchCodeTag(resolvedBranchId).ifBlank { "HO" }
        val createdList = mutableListOf<PurchaseOrder>()

        groupedByBkl.entries.forEachIndexed { idx, (isBklGroup, groupItems) ->
            val totalQty = groupItems.sumOf { it.orderedQty }
            val totalAmt = groupItems.sumOf { it.estimatedSubtotal }
            val minAmtReq = sup?.minOrderAmount ?: 0.0
            val minQtyReq = sup?.minOrderQty ?: 0
            val belowWarn = buildString {
                if (minAmtReq > 0.0 && totalAmt < minAmtReq) {
                    append("Total (${FormatUtils.formatRupiah(totalAmt)}) < Min. Nota (${FormatUtils.formatRupiah(minAmtReq)}). ")
                }
                if (minQtyReq > 0 && totalQty < minQtyReq) {
                    append("Total Qty ($totalQty) < Min. Order ($minQtyReq).")
                }
            }.trim()

            val poId = if (isBklGroup) {
                "PO-BKL-$tag-$dateKey-${Random.nextInt(100, 999)}${idx + 1}"
            } else {
                "PO-$tag-$dateKey-${Random.nextInt(100, 999)}${idx + 1}"
            }
            val resolvedPoType = if (isBklGroup) "MANUAL_BKL" else "MANUAL"
            val resolvedStatus = if (isBklGroup) "BKL_DRAFT_SUPPLIER" else "SUBMITTED"
            val resolvedNote = if (isBklGroup) {
                if (cleanNotes.isNotBlank()) "PO BKL Supplier • $cleanNotes" else "Draft PO BKL langsung ke Supplier"
            } else cleanNotes
            val poData = mapOf(
                "id" to poId,
                "poNumber" to poId,
                "poDate" to apiDate,
                "businessDate" to (activeDay?.businessDate ?: apiDate),
                "storeDayId" to (activeDay?.id.orEmpty()),
                "branchId" to resolvedBranchId,
                "branchName" to branchName,
                "supplierId" to (sup?.id.orEmpty()),
                "supplierName" to (sup?.name ?: "Supplier Umum"),
                "poType" to resolvedPoType,
                "status" to resolvedStatus,
                "isBklPo" to FirestoreMappers.boolToFlag(isBklGroup),
                "itemsJson" to FirestoreMappers.encodePurchaseOrderItemsToJson(groupItems),
                "skippedItemsJson" to "[]",
                "totalOrderedQty" to totalQty,
                "totalEstimatedAmount" to totalAmt,
                "minOrderAmountRequired" to minAmtReq,
                "minOrderQtyRequired" to minQtyReq,
                "belowMinNoteWarning" to belowWarn,
                "notes" to resolvedNote,
                "createdBy" to actor,
                "createdAt" to now,
                "approvedBy" to "",
                "approvedAt" to "",
                "receivedBy" to "",
                "receivedAt" to "",
                "rejectedBy" to "",
                "rejectedAt" to "",
                "rejectReason" to "",
                "masterPoId" to "",
                "masterPoNumber" to "",
                "transferId" to "",
                "transferNumber" to "",
                "updatedAt" to now,
                "isDeleted" to "FALSE"
            )
            val ref = db.collection("purchase_orders").document(poId)
            if (isOnline) {
                withTimeoutOrNull(8000L) { ref.set(poData, SetOptions.merge()).await() }
            } else {
                ref.set(poData, SetOptions.merge())
            }
            createdList.add(
                PurchaseOrder(
                    id = poId,
                    poNumber = poId,
                    poDate = apiDate,
                    businessDate = activeDay?.businessDate ?: apiDate,
                    storeDayId = activeDay?.id.orEmpty(),
                    branchId = resolvedBranchId,
                    branchName = branchName,
                    supplierId = sup?.id.orEmpty(),
                    supplierName = sup?.name ?: "Supplier Umum",
                    poType = resolvedPoType,
                    status = resolvedStatus,
                    isBklPo = isBklGroup,
                    items = groupItems,
                    totalOrderedQty = totalQty,
                    totalEstimatedAmount = totalAmt,
                    minOrderAmountRequired = minAmtReq,
                    minOrderQtyRequired = minQtyReq,
                    belowMinNoteWarning = belowWarn,
                    notes = resolvedNote,
                    createdBy = actor,
                    createdAt = now,
                    updatedAt = now,
                    isPendingSync = !isOnline
                )
            )
        }
        return createdList.first()
    }

    suspend fun createPurchaseOrdersSplit(
        branchId: String,
        supplierId: String,
        items: List<PurchaseOrderItemInput>,
        notes: String,
        isOnline: Boolean = true
    ): List<PurchaseOrder> {
        requireAdmin()
        val resolvedBranchId = if (isCurrentDcManager()) branchId.ifBlank { activeBranchId() } else activeBranchId()
        if (resolvedBranchId.isBlank()) throw ApiException("Cabang tujuan PO wajib dipilih.", code = "VALIDATION")
        val validInputs = items.filter { it.orderedQty > 0 }
        if (validInputs.isEmpty()) throw ApiException("Isi minimal 1 barang dengan jumlah PO > 0.", code = "VALIDATION")
        val prodSnaps = validInputs.map { it.productId }.distinct().associateWith { pid ->
            runCatching { db.collection("products").document(pid).getSmart(isOnline) }.getOrNull()
        }
        val bklInputs = mutableListOf<PurchaseOrderItemInput>()
        val dcInputs = mutableListOf<PurchaseOrderItemInput>()
        validInputs.forEach { inp ->
            val snap = prodSnaps[inp.productId]
            val prod = if (snap != null && snap.exists()) FirestoreMappers.toProduct(snap)
            else localStore.getCachedProducts().firstOrNull { it.id == inp.productId }
            if (prod?.isBkl == true) bklInputs.add(inp) else dcInputs.add(inp)
        }
        val created = mutableListOf<PurchaseOrder>()
        if (dcInputs.isNotEmpty()) {
            created.add(createPurchaseOrder(resolvedBranchId, supplierId, dcInputs, notes, isOnline))
        }
        if (bklInputs.isNotEmpty()) {
            created.add(createPurchaseOrder(resolvedBranchId, supplierId, bklInputs, notes, isOnline))
        }
        return created
    }

    suspend fun dispatchBranchPoFromDcStock(
        poId: String,
        notes: String = "",
        isOnline: Boolean = true
    ): Pair<PurchaseOrder, StockTransfer> {
        requireDcManager()
        if (!isOnline) {
            throw ApiException("Pengiriman PO cabang dari stok DC membutuhkan koneksi internet.", code = "OFFLINE", isNetworkError = true)
        }
        val cleanId = poId.trim()
        val poSnap = db.collection("purchase_orders").document(cleanId).getSmart(true)
        if (!poSnap.exists() || poSnap.isSoftDeleted()) {
            throw ApiException("Purchase Order tidak ditemukan.", code = "VALIDATION")
        }
        val po = FirestoreMappers.toPurchaseOrder(poSnap)
        if (po.isBklPo || po.status.equals("BKL_DRAFT_SUPPLIER", ignoreCase = true) || po.poType.contains("BKL")) {
            throw ApiException("PO ${po.poNumber} bertipe BKL (Kirim Langsung Supplier ke Cabang), tidak dipenuhi dari gudang DC.", code = "VALIDATION")
        }
        val allowedStatuses = setOf("SUBMITTED", "READY_TO_DISPATCH", "CONSOLIDATED_TO_DC")
        if (po.status.uppercase() !in allowedStatuses) {
            throw ApiException("PO ${po.poNumber} berstatus ${po.status} dan tidak dapat dikirim dari stok DC.", code = "VALIDATION")
        }
        if (po.transferId.isNotBlank()) {
            throw ApiException("PO ${po.poNumber} sudah memiliki Draft Kiriman DC (${po.transferNumber}).", code = "VALIDATION")
        }
        val dcBranch = resolveHeadOfficeBranch(true)
            ?: throw ApiException("Cabang Pusat / Distributor Center (HO) belum ditemukan.", code = "VALIDATION")
        if (dcBranch.id == po.branchId) {
            throw ApiException("PO ini milik gudang DC sendiri; gunakan PO Induk / Buffer DC ke Supplier.", code = "VALIDATION")
        }
        val transferInputs = po.items.filter { it.orderedQty > 0 }.map {
            StockTransferItemInput(productId = it.productId, qty = it.orderedQty)
        }
        if (transferInputs.isEmpty()) {
            throw ApiException("PO tidak memiliki item dengan Qty > 0.", code = "VALIDATION")
        }
        val noteText = buildString {
            append("Penuhi PO ${po.poNumber}")
            if (po.masterPoNumber.isNotBlank()) append(" (Induk ${po.masterPoNumber})")
            if (notes.isNotBlank()) append(" - ${notes.trim()}")
        }
        val trf = createAndDispatchStockTransfer(
            sourceBranchId = dcBranch.id,
            targetBranchId = po.branchId,
            items = transferInputs,
            notes = noteText,
            transferType = "PO_FULFILLMENT",
            sourcePoId = po.id,
            sourcePoNumber = po.poNumber,
            isOnline = true
        )
        val refreshedPoSnap = db.collection("purchase_orders").document(cleanId).getSmart(true)
        val updatedPo = if (refreshedPoSnap.exists()) FirestoreMappers.toPurchaseOrder(refreshedPoSnap) else po.copy(
            status = "APPROVED_IN_TRANSIT",
            transferId = trf.id,
            transferNumber = trf.transferNumber
        )
        return updatedPo to trf
    }

    suspend fun approvePurchaseOrder(poId: String, isOnline: Boolean = true): PurchaseOrder {
        val (updatedPo, _) = dispatchBranchPoFromDcStock(poId, notes = "Disetujui & dikirim dari stok DC", isOnline = isOnline)
        return updatedPo
    }

    suspend fun rejectPurchaseOrder(poId: String, reason: String, isOnline: Boolean = true): PurchaseOrder {
        requireDcManager()
        if (!isOnline) {
            throw ApiException("Penolakan PO membutuhkan koneksi internet.", code = "OFFLINE", isNetworkError = true)
        }
        val dcId = resolveHeadOfficeBranch(true)?.id?.takeIf { it.isNotBlank() } ?: activeBranchId()
        requireActiveOpenStoreDay(dcId, true)
        val cleanId = poId.trim()
        val cleanReason = reason.trim().ifBlank { "Ditolak oleh DC / Owner" }
        val now = FormatUtils.nowJakartaTimestamp()
        val actor = currentUsername()
        val poRef = db.collection("purchase_orders").document(cleanId)
        val snap = poRef.getSmart(true)
        if (!snap.exists() || snap.isSoftDeleted()) {
            throw ApiException("Purchase Order tidak ditemukan.", code = "VALIDATION")
        }
        val po = FirestoreMappers.toPurchaseOrder(snap)
        if (!po.status.equals("SUBMITTED", ignoreCase = true) && !po.status.equals("READY_TO_DISPATCH", ignoreCase = true)) {
            throw ApiException("Hanya PO berstatus SUBMITTED atau READY_TO_DISPATCH yang dapat ditolak.", code = "VALIDATION")
        }
        poRef.update(
            mapOf(
                "status" to "REJECTED",
                "rejectedBy" to actor,
                "rejectedAt" to now,
                "rejectReason" to cleanReason,
                "updatedAt" to now
            )
        ).await()
        return po.copy(
            status = "REJECTED",
            rejectedBy = actor,
            rejectedAt = now,
            rejectReason = cleanReason,
            updatedAt = now
        )
    }

    suspend fun receivePurchaseOrder(
        poId: String,
        isOnline: Boolean = true,
        receivedQtyByProduct: Map<String, Int>? = null,
        bklInvoiceNumber: String = "",
        paymentStatusInput: String = "PAID",
        paidAmountInput: Double = 0.0,
        dueDate: String = "",
        receiptNotes: String = "",
        closePoNow: Boolean = false
    ): PurchaseOrder {
        requireAdmin()
        if (!isOnline) {
            throw ApiException("Penerimaan barang PO membutuhkan koneksi internet.", code = "OFFLINE", isNetworkError = true)
        }
        val cleanId = poId.trim()
        val preSnap = db.collection("purchase_orders").document(cleanId).getSmart(true)
        if (preSnap.exists() && !preSnap.isSoftDeleted()) {
            val prePo = FirestoreMappers.toPurchaseOrder(preSnap)
            if (prePo.transferId.isNotBlank()) {
                receiveStockTransfer(prePo.transferId, isOnline)
                val postSnap = db.collection("purchase_orders").document(cleanId).getSmart(true)
                return if (postSnap.exists()) FirestoreMappers.toPurchaseOrder(postSnap) else prePo.copy(status = "RECEIVED")
            }
        }
        val prePoBranchId = if (preSnap.exists() && !preSnap.isSoftDeleted()) {
            FirestoreMappers.toPurchaseOrder(preSnap).branchId
        } else ""
        val now = FormatUtils.nowJakartaTimestamp()
        val actor = currentUsername()
        val clientId = FormatUtils.generateClientId()
        val currentBid = activeBranchId()
        val isOwner = isCurrentOwner()
        if (prePoBranchId.isNotBlank() && !isOwner && prePoBranchId != currentBid) {
            throw ApiException("Hanya cabang tujuan atau Owner yang dapat menerima PO ini.", code = "FORBIDDEN")
        }
        val activePoDay = requireActiveOpenStoreDay(prePoBranchId.ifBlank { currentBid }, true)
        val poBusinessDate = activePoDay.businessDate
        val dateKey = businessDateKey(poBusinessDate)
        val isTempoMode = paymentStatusInput.equals("TEMPO", ignoreCase = true) ||
            paymentStatusInput.equals("UNPAID", ignoreCase = true) ||
            paymentStatusInput.equals("PARTIAL", ignoreCase = true)
        val cleanDueDate = if (isTempoMode) dueDate.trim() else ""
        val cleanBklInvNo = bklInvoiceNumber.trim()
        val cleanReceiptNotes = receiptNotes.trim()

        return try {
            val poRef = db.collection("purchase_orders").document(cleanId)
            val poSnap = poRef.getFreshServerFirst()
            if (!poSnap.exists() || poSnap.isSoftDeleted()) {
                throw ApiException("Purchase Order tidak ditemukan.", code = "VALIDATION")
            }
            val po = FirestoreMappers.toPurchaseOrder(poSnap)
            val isBklPo = po.isBklPo ||
                po.status.equals("BKL_DRAFT_SUPPLIER", ignoreCase = true) ||
                po.poType.contains("BKL", ignoreCase = true)
            val isBklDraft = po.status.equals("BKL_DRAFT_SUPPLIER", ignoreCase = true) ||
                (isBklPo && po.status.uppercase() in setOf("SUBMITTED", "PARTIAL_RECEIVED"))
            if (!po.status.equals("APPROVED_IN_TRANSIT", ignoreCase = true) && !isBklDraft) {
                throw ApiException("Hanya PO berstatus Dalam Perjalanan DC, Draft PO BKL, atau Terima Parsial BKL yang bisa diterima cabang.", code = "VALIDATION")
            }
            if (!isOwner && po.branchId != currentBid) {
                throw ApiException("Hanya cabang tujuan (${po.branchName}) atau Owner yang dapat menerima PO ini.", code = "FORBIDDEN")
            }

            val targetBranchId = po.branchId
            val prodIds = po.items.map { it.productId }.distinct()
            val bsDocIds = prodIds.associateWith { branchStockDocId(targetBranchId, it) }
            val bsRefs = bsDocIds.mapValues { (_, docId) -> db.collection("branch_stocks").document(docId) }

            // PARALLEL BATCH PRE-READ
            val bsSnapsByDoc = fetchDocumentsByIdsParallel("branch_stocks", bsDocIds.values, isOnline = true)

            val ops = mutableListOf<(WriteBatch) -> Unit>()
            val invoiceItems = mutableListOf<SupplierInvoiceItem>()
            val updatedItems = mutableListOf<PurchaseOrderItem>()
            var idx = 0

            po.items.forEach { item ->
                val prevReceived = item.receivedQty.coerceAtLeast(0)
                val remaining = (item.orderedQty - prevReceived).coerceAtLeast(0)
                val qtyNow = if (isBklDraft && receivedQtyByProduct != null) {
                    (receivedQtyByProduct[item.productId] ?: 0).coerceAtLeast(0)
                } else if (isBklDraft) {
                    remaining.takeIf { it > 0 } ?: item.orderedQty
                } else {
                    item.orderedQty
                }

                updatedItems.add(item.copy(receivedQty = prevReceived + qtyNow))
                if (qtyNow <= 0) return@forEach

                val snap = bsSnapsByDoc[bsDocIds[item.productId]]
                val bs = if (snap != null && snap.exists() && !snap.isSoftDeleted()) FirestoreMappers.toBranchStock(snap) else null
                val stockBefore = bs?.stock ?: 0
                val stockAfter = stockBefore + qtyNow
                val bsRef = bsRefs[item.productId]!!

                if (bs != null) {
                    val bsMap = linkedMapOf<String, Any>(
                        "branchName" to po.branchName,
                        "stock" to FieldValue.increment(qtyNow.toLong()),
                        "isActiveAtBranch" to FirestoreMappers.boolToFlag(bs.isActiveAtBranch),
                        "updatedAt" to now,
                        "isDeleted" to "FALSE"
                    )
                    if (!isBklDraft) {
                        val transitDec = minOf(qtyNow, bs.inTransitQty.coerceAtLeast(0))
                        if (transitDec > 0) {
                            bsMap["inTransitQty"] = FieldValue.increment(-transitDec.toLong())
                        } else {
                            bsMap["inTransitQty"] = 0
                        }
                    }
                    ops.add { b -> b.set(bsRef, bsMap, SetOptions.merge()) }
                } else {
                    val bsMap = mapOf<String, Any>(
                        "id" to branchStockDocId(targetBranchId, item.productId),
                        "branchId" to targetBranchId,
                        "branchName" to po.branchName,
                        "productId" to item.productId,
                        "stock" to qtyNow,
                        "inTransitQty" to 0,
                        "isActiveAtBranch" to FirestoreMappers.boolToFlag(true),
                        "updatedAt" to now,
                        "isDeleted" to "FALSE"
                    )
                    ops.add { b -> b.set(bsRef, bsMap, SetOptions.merge()) }
                }

                idx++
                val stkId = fastTimeUniqueDocId("STK", targetBranchId, dateKey, clientId, "PO${idx.toString().padStart(2, '0')}")
                val logRef = db.collection("stock_logs").document(stkId)
                val logData = mapOf<String, Any>(
                    "id" to stkId,
                    "clientId" to "$clientId-PO-$idx",
                    "branchId" to targetBranchId,
                    "branchName" to po.branchName,
                    "businessDate" to poBusinessDate,
                    "productId" to item.productId,
                    "productName" to item.productName,
                    "sku" to item.sku,
                    "type" to "IN",
                    "qtyChange" to qtyNow,
                    "stockBefore" to stockBefore,
                    "stockAfter" to stockAfter,
                    "referenceId" to po.id,
                    "notes" to if (isBklDraft) {
                        buildString {
                            append("Receipt PO BKL ${po.poNumber} langsung dari ${po.supplierName.ifBlank { "Supplier" }}")
                            if (cleanBklInvNo.isNotBlank()) append(" (Faktur: $cleanBklInvNo)")
                            if (qtyNow < item.orderedQty) append(" [Parsial: +$qtyNow/${item.orderedQty}]")
                        }
                    } else {
                        "Terima PO ${po.poNumber} (${po.supplierName.ifBlank { "Pusat" }})"
                    },
                    "createdBy" to actor,
                    "createdAt" to now,
                    "updatedAt" to now,
                    "isDeleted" to "FALSE",
                    "_dk" to dateKey
                )
                ops.add { b -> b.set(logRef, logData) }

                if (isBklDraft) {
                    invoiceItems.add(
                        SupplierInvoiceItem(
                            productId = item.productId,
                            sku = item.sku,
                            productName = item.productName,
                            unit = item.unit,
                            qty = qtyNow,
                            costPrice = item.unitCostPrice,
                            previousCostPrice = item.unitCostPrice,
                            subtotal = qtyNow * item.unitCostPrice,
                            conversionFactor = 1,
                            baseQty = qtyNow
                        )
                    )
                }
            }

            if (idx == 0) {
                throw ApiException("Isi minimal 1 produk dengan Qty diterima > 0.", code = "VALIDATION")
            }

            val allFullyReceived = updatedItems.all { it.receivedQty >= it.orderedQty }
            val nextStatus = if (!isBklDraft || allFullyReceived || closePoNow) "RECEIVED" else "PARTIAL_RECEIVED"

            if (isBklDraft) {
                val invTotalAmt = invoiceItems.sumOf { it.subtotal }
                val invTotalQty = invoiceItems.sumOf { it.qty }
                if (isTempoMode) {
                    if (paidAmountInput < 0.0 || paidAmountInput > invTotalAmt + 0.01) {
                        throw ApiException("Nominal DP tidak boleh negatif atau melebihi total penerimaan (${FormatUtils.formatRupiah(invTotalAmt)}).", code = "VALIDATION")
                    }
                    if (cleanDueDate.isBlank() && paidAmountInput < invTotalAmt - 0.01) {
                        throw ApiException("Tanggal jatuh tempo wajib diisi untuk faktur BKL Tempo.", code = "VALIDATION")
                    }
                }
                val actualPaid = if (isTempoMode) paidAmountInput.coerceIn(0.0, invTotalAmt) else invTotalAmt
                val actualRemaining = (invTotalAmt - actualPaid).coerceAtLeast(0.0)
                val resolvedPayStatus = when {
                    actualRemaining <= 0.01 -> "PAID"
                    actualPaid > 0.01 -> "PARTIAL"
                    else -> "UNPAID"
                }
                val invoiceDocId = fastTimeUniqueDocId("FKT", "", dateKey, clientId)
                val shortCode = clientId.replace("-", "").takeLast(4).uppercase()
                val resolvedInvNo = cleanBklInvNo.ifBlank {
                    if (nextStatus == "PARTIAL_RECEIVED" || po.status.equals("PARTIAL_RECEIVED", ignoreCase = true)) {
                        "BKL-${po.poNumber}-$shortCode"
                    } else {
                        "BKL-${po.poNumber}"
                    }
                }
                val invNotes = buildString {
                    append("Faktur Receipt PO BKL ${po.poNumber}")
                    if (nextStatus == "PARTIAL_RECEIVED") append(" (Parsial)")
                    else if (closePoNow && !allFullyReceived) append(" (Parsial - PO Ditutup)")
                    if (cleanReceiptNotes.isNotBlank()) append(" • $cleanReceiptNotes")
                }
                val invRef = db.collection("supplier_invoices").document(invoiceDocId)
                val invData = mapOf<String, Any>(
                    "id" to invoiceDocId,
                    "clientId" to "$clientId-BKL",
                    "invoiceNumber" to resolvedInvNo,
                    "invoiceDate" to poBusinessDate,
                    "supplierId" to po.supplierId,
                    "supplierName" to po.supplierName,
                    "branchId" to targetBranchId,
                    "branchName" to po.branchName,
                    "isBklInvoice" to "TRUE",
                    "itemsJson" to FirestoreMappers.encodeSupplierInvoiceItemsToJson(invoiceItems),
                    "totalAmount" to invTotalAmt,
                    "totalQty" to invTotalQty,
                    "recordAsExpense" to "FALSE",
                    "expenseId" to "",
                    "paymentStatus" to resolvedPayStatus,
                    "paidAmount" to actualPaid,
                    "remainingDebt" to if (resolvedPayStatus == "PAID") 0.0 else actualRemaining,
                    "dueDate" to if (resolvedPayStatus == "PAID") "" else cleanDueDate,
                    "notes" to invNotes,
                    "createdBy" to actor,
                    "createdAt" to now,
                    "updatedAt" to now,
                    "isDeleted" to "FALSE",
                    "_dk" to dateKey
                )
                ops.add { b -> b.set(invRef, invData) }
            }

            // Re-verify PO status on server before commit to avoid double receipt
            val recheckSnap = poRef.getFreshServerFirst()
            if (recheckSnap.exists() && !recheckSnap.isSoftDeleted()) {
                val recheckPo = FirestoreMappers.toPurchaseOrder(recheckSnap)
                if (recheckPo.status.equals("RECEIVED", ignoreCase = true)) {
                    throw ApiException("PO ${po.poNumber} sudah selesai diterima (RECEIVED).", code = "VALIDATION")
                }
            }

            val mergedPoNotes = if (cleanReceiptNotes.isNotBlank()) {
                listOf(po.notes.trim(), "Receipt ($poBusinessDate): $cleanReceiptNotes")
                    .filter { it.isNotBlank() }
                    .joinToString(" | ")
            } else po.notes
            ops.add { b ->
                b.update(
                    poRef,
                    mapOf(
                        "status" to nextStatus,
                        "itemsJson" to FirestoreMappers.encodePurchaseOrderItemsToJson(updatedItems),
                        "notes" to mergedPoNotes,
                        "receivedBy" to actor,
                        "receivedAt" to now,
                        "updatedAt" to now
                    )
                )
            }

            commitBatchOperations(ops)

            po.copy(
                status = nextStatus,
                items = updatedItems,
                notes = mergedPoNotes,
                receivedBy = actor,
                receivedAt = now,
                updatedAt = now
            )
        } catch (t: Throwable) {
            throw mapFirestoreException(t)
        }
    }

    // ==================== AKTIVASI SKU CABANG (0 SKU AWAL -> INHERIT ATURAN MASTER) ====================

    suspend fun getBranchSkuActivationCatalog(
        branchId: String,
        isOnline: Boolean = true
    ): List<BranchSkuActivationItem> {
        requireDcManager()
        val targetId = branchId.trim()
        if (targetId.isBlank()) throw ApiException("Cabang tujuan belum dipilih.", code = "VALIDATION")
        val masterSnap = db.collection("products").getSmart(isOnline)
        val masters = masterSnap.documents
            .filterNot { it.isSoftDeleted() }
            .map(FirestoreMappers::toProduct)
            .filter { it.isActive }
            .sortedBy { it.name.lowercase() }
        val bsMap = resolveBranchStocksMap(targetId, isOnline)
        return masters.map { master ->
            val bs = bsMap[master.id]
            BranchSkuActivationItem(
                product = master,
                isActiveAtBranch = bs?.isActiveAtBranch == true,
                branchStock = bs?.stock ?: 0,
                pkmQty = bs?.pkmQty ?: master.pkmQty
            )
        }
    }

    suspend fun activateBranchSkus(
        branchId: String,
        productIdsToActivate: List<String>,
        productIdsToDeactivate: List<String> = emptyList(),
        isOnline: Boolean = true
    ): Int {
        requireDcManager()
        if (!isOnline) {
            throw ApiException("Aktivasi SKU cabang membutuhkan koneksi internet.", code = "OFFLINE", isNetworkError = true)
        }
        val targetId = branchId.trim()
        if (targetId.isBlank()) throw ApiException("Cabang tujuan belum dipilih.", code = "VALIDATION")
        requireActiveOpenStoreDay(targetId, isOnline)

        val branchSnap = db.collection("branches").document(targetId).getSmart(true)
        if (!branchSnap.exists() || branchSnap.isSoftDeleted()) {
            throw ApiException("Cabang tidak ditemukan.", code = "VALIDATION")
        }
        val targetBranch = FirestoreMappers.toBranch(branchSnap)
        val dcBranch = resolveHeadOfficeBranch(true)
        val dcStocksMap = if (dcBranch != null && dcBranch.id != targetId) {
            resolveBranchStocksMap(dcBranch.id, true)
        } else emptyMap()
        val existingTargetMap = resolveBranchStocksMap(targetId, true)
        val mastersById = db.collection("products").getSmart(true).documents
            .filterNot { it.isSoftDeleted() }
            .map(FirestoreMappers::toProduct)
            .associateBy { it.id }

        val now = FormatUtils.nowJakartaTimestamp()
        val ops = mutableListOf<Pair<DocumentReference, Map<String, Any>>>()

        productIdsToActivate.distinct().forEach { pid ->
            val master = mastersById[pid] ?: return@forEach
            val existing = existingTargetMap[pid]
            val dcBs = dcStocksMap[pid]
            val bsDocId = branchStockDocId(targetId, pid)
            val data = if (existing == null) {
                mapOf(
                    "id" to bsDocId,
                    "branchId" to targetId,
                    "branchName" to targetBranch.name,
                    "productId" to pid,
                    "stock" to 0,
                    "reservedQty" to 0,
                    "badStockQty" to 0,
                    "inTransitQty" to 0,
                    "minStock" to master.minStock,
                    "displayMinCapacity" to (dcBs?.displayMinCapacity ?: master.displayMinCapacity),
                    "maxStockCapacity" to (dcBs?.maxStockCapacity ?: master.maxStockCapacity),
                    "pkmQty" to (dcBs?.pkmQty ?: master.pkmQty),
                    "leadTimeDays" to (dcBs?.leadTimeDays ?: master.leadTimeDays),
                    "safetyStockDays" to (dcBs?.safetyStockDays ?: master.safetyStockDays),
                    "shelfLifeDays" to (dcBs?.shelfLifeDays ?: master.shelfLifeDays),
                    "pkmWindowDays" to (dcBs?.pkmWindowDays ?: master.pkmWindowDays),
                    "minItemOrderQty" to (dcBs?.minItemOrderQty ?: master.minItemOrderQty),
                    "skipBelowMinor" to FirestoreMappers.boolToFlag(dcBs?.skipBelowMinor ?: master.skipBelowMinor),
                    "avgDailySales" to 0.0,
                    "pkmUpdatedAt" to now,
                    "isActiveAtBranch" to "TRUE",
                    "updatedAt" to now,
                    "isDeleted" to "FALSE"
                )
            } else {
                mapOf(
                    "id" to bsDocId,
                    "branchId" to targetId,
                    "branchName" to targetBranch.name,
                    "productId" to pid,
                    "isActiveAtBranch" to "TRUE",
                    "updatedAt" to now,
                    "isDeleted" to "FALSE"
                )
            }
            ops.add(db.collection("branch_stocks").document(bsDocId) to data)
        }

        productIdsToDeactivate.distinct().forEach { pid ->
            val existing = existingTargetMap[pid] ?: return@forEach
            if (existing.stock > 0 || existing.inTransitQty > 0) {
                throw ApiException(
                    "SKU masih memiliki stok (${existing.stock}) atau dalam pengiriman (${existing.inTransitQty}), tidak dapat dinonaktifkan.",
                    code = "VALIDATION"
                )
            }
            val bsDocId = branchStockDocId(targetId, pid)
            ops.add(
                db.collection("branch_stocks").document(bsDocId) to mapOf(
                    "isActiveAtBranch" to "FALSE",
                    "updatedAt" to now
                )
            )
        }

        ops.chunked(350).forEach { chunk ->
            val batch = db.batch()
            chunk.forEach { (ref, map) -> batch.set(ref, map, SetOptions.merge()) }
            batch.commit().await()
        }
        return productIdsToActivate.distinct().size
    }

    suspend fun copyActiveSkusFromBranch(
        sourceBranchId: String,
        targetBranchId: String,
        isOnline: Boolean = true
    ): Int {
        requireDcManager()
        val srcId = sourceBranchId.trim()
        val dstId = targetBranchId.trim()
        if (srcId.isBlank() || dstId.isBlank() || srcId == dstId) {
            throw ApiException("Pilih cabang sumber dan cabang tujuan yang berbeda.", code = "VALIDATION")
        }
        requireActiveOpenStoreDay(dstId, isOnline)
        val srcMap = resolveBranchStocksMap(srcId, isOnline)
        val activeIds = srcMap.values.filter { it.isActiveAtBranch }.map { it.productId }.distinct()
        if (activeIds.isEmpty()) {
            throw ApiException("Cabang sumber belum memiliki SKU aktif untuk disalin.", code = "VALIDATION")
        }
        return activateBranchSkus(
            branchId = dstId,
            productIdsToActivate = activeIds,
            productIdsToDeactivate = emptyList(),
            isOnline = isOnline
        )
    }

    // ==================== PO INDUK DC & PO BUFFER DC -> SUPPLIER RECEIPT ====================

    suspend fun getDcMasterPos(
        supplierId: String = "",
        statusFilter: String = "",
        isOnline: Boolean = true
    ): List<DcMasterPo> {
        requireDcManager()
        val snap = runCatching {
            db.collection("dc_master_pos").getSmart(isOnline)
        }.getOrElse {
            return localStore.getCachedDcMasterPos(resolveHeadOfficeBranchIdFallback())
        }
        val list = snap.documents
            .filterNot { it.isSoftDeleted() }
            .map(FirestoreMappers::toDcMasterPo)
            .filter { po ->
                val matchSup = supplierId.isBlank() || po.supplierId == supplierId
                val matchStatus = statusFilter.isBlank() || po.status.equals(statusFilter, ignoreCase = true)
                matchSup && matchStatus
            }
            .sortedWith(
                compareByDescending<DcMasterPo> { it.poDate.ifBlank { it.createdAt } }
                    .thenByDescending { it.createdAt }
                    .thenByDescending { it.id }
            )
        localStore.saveCachedDcMasterPos(list, resolveHeadOfficeBranchIdFallback())
        return list
    }

    suspend fun consolidateBranchPosToMasterPo(
        branchPoIds: List<String>,
        notes: String = "",
        isOnline: Boolean = true
    ): List<DcMasterPo> {
        requireDcManager()
        if (!isOnline) {
            throw ApiException("Konsolidasi PO cabang membutuhkan koneksi internet.", code = "OFFLINE", isNetworkError = true)
        }
        val cleanIds = branchPoIds.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        if (cleanIds.isEmpty()) {
            throw ApiException("Pilih minimal 1 PO cabang yang berstatus SUBMITTED.", code = "VALIDATION")
        }
        val dcBranch = resolveHeadOfficeBranch(true)
            ?: throw ApiException("Cabang Pusat / Distributor Center (HO) belum tersedia.", code = "VALIDATION")
        val dcActiveDay = requireActiveOpenStoreDay(dcBranch.id, true)
        val now = FormatUtils.nowJakartaTimestamp()
        val apiDate = dcActiveDay.businessDate
        val dateKey = businessDateKey(apiDate)
        val actor = currentUsername()
        val cleanNotes = notes.trim()

        val selectedPos = cleanIds.mapNotNull { pid ->
            val snap = db.collection("purchase_orders").document(pid).getSmart(true)
            if (snap.exists() && !snap.isSoftDeleted()) FirestoreMappers.toPurchaseOrder(snap) else null
        }
        val eligiblePos = selectedPos.filter { it.status.equals("SUBMITTED", ignoreCase = true) }
        if (eligiblePos.isEmpty()) {
            throw ApiException("Tidak ada PO cabang berstatus SUBMITTED yang siap digabung ke PO Induk DC.", code = "VALIDATION")
        }

        val masterProds = db.collection("products").getSmart(true).documents
            .filterNot { it.isSoftDeleted() }
            .map(FirestoreMappers::toProduct)
            .associateBy { it.id }

        // Group non-BKL items by supplierId (split BKL warnings out)
        val nonBklGroups = linkedMapOf<String, MutableList<Pair<PurchaseOrder, PurchaseOrderItem>>>()
        eligiblePos.forEach { po ->
            if (po.isBklPo || po.status.equals("BKL_DRAFT_SUPPLIER", ignoreCase = true) || po.poType.contains("BKL", ignoreCase = true)) {
                throw ApiException(
                    "PO ${po.poNumber} bertipe BKL (Kirim Langsung Supplier ke Cabang), tidak dapat digabung ke PO Induk DC.",
                    code = "VALIDATION"
                )
            }
            po.items.filter { it.orderedQty > 0 }.forEach { item ->
                val master = masterProds[item.productId]
                if (item.isBkl || master?.isBkl == true) {
                    throw ApiException(
                        "Item \"${item.productName}\" pada PO ${po.poNumber} bertipe BKL (Kirim Langsung Supplier ke Cabang), tidak digabung ke PO Induk DC.",
                        code = "VALIDATION"
                    )
                }
                val supKey = item.supplierId.ifBlank { po.supplierId }
                nonBklGroups.getOrPut(supKey) { mutableListOf() }.add(po to item)
            }
        }
        if (nonBklGroups.isEmpty()) {
            throw ApiException("Tidak ada item non-BKL valid pada PO cabang terpilih.", code = "VALIDATION")
        }

        val createdMasters = mutableListOf<DcMasterPo>()
        val batch = db.batch()

        nonBklGroups.entries.forEachIndexed { idx, (supId, entries) ->
            val firstPair = entries.first()
            val supName = firstPair.second.supplierName.ifBlank { firstPair.first.supplierName }.ifBlank { "Supplier Umum" }
            val mergedItems = entries.groupBy { it.second.productId }.map { (prodId, prodEntries) ->
                val sample = prodEntries.first().second
                val master = masterProds[prodId]
                val totalReq = prodEntries.sumOf { it.second.orderedQty }
                val cost = sample.unitCostPrice.takeIf { it > 0.0 } ?: (master?.costPrice ?: 0.0)
                DcMasterPoItem(
                    productId = prodId,
                    sku = sample.sku.ifBlank { master?.sku.orEmpty() },
                    productName = sample.productName.ifBlank { master?.name.orEmpty() },
                    unit = sample.unit.ifBlank { master?.unit ?: "pcs" },
                    requestedQty = totalReq,
                    receivedQty = totalReq,
                    unitCostPrice = cost,
                    subtotal = totalReq * cost,
                    notes = "Gabungan ${prodEntries.map { it.first.branchName }.distinct().joinToString(", ")}"
                )
            }
            val linkedPos = entries.map { it.first }.distinctBy { it.id }
            val linkedPoIds = linkedPos.map { it.id }
            val linkedPoNums = linkedPos.map { it.poNumber }
            val masterPoId = "POI-$dateKey-${Random.nextInt(100, 999)}${idx + 1}"
            val totalReqQty = mergedItems.sumOf { it.requestedQty }
            val totalAmt = mergedItems.sumOf { it.subtotal }
            val finalNotes = cleanNotes.ifBlank {
                "Konsolidasi ${linkedPoNums.size} PO cabang: ${linkedPoNums.joinToString(", ")}"
            }

            val masterDoc = mapOf(
                "id" to masterPoId,
                "masterPoNumber" to masterPoId,
                "poDate" to apiDate,
                "dcBranchId" to dcBranch.id,
                "dcBranchName" to dcBranch.name,
                "supplierId" to supId,
                "supplierName" to supName,
                "poType" to "CONSOLIDATED",
                "status" to "DRAFT",
                "linkedBranchPoIdsJson" to FirestoreMappers.encodeStringListToJson(linkedPoIds),
                "linkedBranchPoNumbersJson" to FirestoreMappers.encodeStringListToJson(linkedPoNums),
                "itemsJson" to FirestoreMappers.encodeDcMasterPoItemsToJson(mergedItems),
                "totalRequestedQty" to totalReqQty,
                "totalReceivedQty" to totalReqQty,
                "totalAmount" to totalAmt,
                "supplierInvoiceId" to "",
                "supplierInvoiceNumber" to "",
                "notes" to finalNotes,
                "createdBy" to actor,
                "createdAt" to now,
                "sentAt" to "",
                "receivedBy" to "",
                "receivedAt" to "",
                "updatedAt" to now,
                "isDeleted" to "FALSE"
            )
            batch.set(db.collection("dc_master_pos").document(masterPoId), masterDoc, SetOptions.merge())

            linkedPoIds.forEach { poId ->
                batch.update(
                    db.collection("purchase_orders").document(poId),
                    mapOf(
                        "status" to "CONSOLIDATED_TO_DC",
                        "masterPoId" to masterPoId,
                        "masterPoNumber" to masterPoId,
                        "updatedAt" to now
                    )
                )
            }

            createdMasters.add(
                DcMasterPo(
                    id = masterPoId,
                    masterPoNumber = masterPoId,
                    poDate = apiDate,
                    dcBranchId = dcBranch.id,
                    dcBranchName = dcBranch.name,
                    supplierId = supId,
                    supplierName = supName,
                    poType = "CONSOLIDATED",
                    status = "DRAFT",
                    linkedBranchPoIds = linkedPoIds,
                    linkedBranchPoNumbers = linkedPoNums,
                    items = mergedItems,
                    totalRequestedQty = totalReqQty,
                    totalReceivedQty = totalReqQty,
                    totalAmount = totalAmt,
                    notes = finalNotes,
                    createdBy = actor,
                    createdAt = now,
                    updatedAt = now
                )
            )
        }
        batch.commit().await()
        return createdMasters
    }

    suspend fun createDcBufferPo(
        supplierId: String,
        items: List<PurchaseOrderItemInput>,
        notes: String = "",
        isOnline: Boolean = true
    ): DcMasterPo {
        requireDcManager()
        if (!isOnline) {
            throw ApiException("Pembuatan PO Buffer DC membutuhkan koneksi internet.", code = "OFFLINE", isNetworkError = true)
        }
        val cleanSupId = supplierId.trim()
        if (cleanSupId.isBlank()) throw ApiException("Pilih supplier terlebih dahulu.", code = "VALIDATION")
        val validInputs = items.filter { it.orderedQty > 0 }
        if (validInputs.isEmpty()) throw ApiException("Isi minimal 1 item dengan Qty > 0.", code = "VALIDATION")

        val dcBranch = resolveHeadOfficeBranch(true)
            ?: throw ApiException("Cabang Pusat / Distributor Center (HO) belum ditemukan.", code = "VALIDATION")
        requireActiveOpenStoreDay(dcBranch.id, true)
        val supSnap = db.collection("suppliers").document(cleanSupId).getSmart(true)
        if (!supSnap.exists() || supSnap.isSoftDeleted()) {
            throw ApiException("Supplier tidak ditemukan.", code = "VALIDATION")
        }
        val supplier = FirestoreMappers.toSupplier(supSnap)
        val masterProds = db.collection("products").getSmart(true).documents
            .filterNot { it.isSoftDeleted() }
            .map(FirestoreMappers::toProduct)
            .associateBy { it.id }

        val merged = validInputs.groupBy { it.productId }.map { (pid, list) ->
            val prod = masterProds[pid] ?: throw ApiException("Produk $pid tidak ditemukan.", code = "VALIDATION")
            if (prod.isBkl) {
                throw ApiException("Produk \"${prod.name}\" bertipe BKL (langsung ke cabang), bukan stok gudang DC.", code = "VALIDATION")
            }
            val qty = list.sumOf { it.orderedQty }
            val cost = list.last().unitCostPrice.takeIf { it > 0.0 } ?: prod.costPrice
            DcMasterPoItem(
                productId = prod.id,
                sku = prod.sku,
                productName = prod.name,
                unit = prod.unit,
                requestedQty = qty,
                receivedQty = qty,
                unitCostPrice = cost,
                subtotal = qty * cost
            )
        }

        val dcBufferDay = requireActiveOpenStoreDay(dcBranch.id, true)
        val now = FormatUtils.nowJakartaTimestamp()
        val apiDate = dcBufferDay.businessDate
        val dateKey = businessDateKey(apiDate)
        val actor = currentUsername()
        val poId = "POB-$dateKey-${Random.nextInt(1000, 9999)}"
        val totalReq = merged.sumOf { it.requestedQty }
        val totalAmt = merged.sumOf { it.subtotal }
        val cleanNotes = notes.trim().ifBlank { "PO Buffer Stok Gudang DC (${dcBranch.name})" }

        val data = mapOf(
            "id" to poId,
            "masterPoNumber" to poId,
            "poDate" to apiDate,
            "dcBranchId" to dcBranch.id,
            "dcBranchName" to dcBranch.name,
            "supplierId" to supplier.id,
            "supplierName" to supplier.name,
            "poType" to "BUFFER",
            "status" to "DRAFT",
            "linkedBranchPoIdsJson" to "[]",
            "linkedBranchPoNumbersJson" to "[]",
            "itemsJson" to FirestoreMappers.encodeDcMasterPoItemsToJson(merged),
            "totalRequestedQty" to totalReq,
            "totalReceivedQty" to totalReq,
            "totalAmount" to totalAmt,
            "supplierInvoiceId" to "",
            "supplierInvoiceNumber" to "",
            "notes" to cleanNotes,
            "createdBy" to actor,
            "createdAt" to now,
            "sentAt" to "",
            "receivedBy" to "",
            "receivedAt" to "",
            "updatedAt" to now,
            "isDeleted" to "FALSE"
        )
        db.collection("dc_master_pos").document(poId).set(data, SetOptions.merge()).await()
        return DcMasterPo(
            id = poId,
            masterPoNumber = poId,
            poDate = apiDate,
            dcBranchId = dcBranch.id,
            dcBranchName = dcBranch.name,
            supplierId = supplier.id,
            supplierName = supplier.name,
            poType = "BUFFER",
            status = "DRAFT",
            items = merged,
            totalRequestedQty = totalReq,
            totalReceivedQty = totalReq,
            totalAmount = totalAmt,
            notes = cleanNotes,
            createdBy = actor,
            createdAt = now,
            updatedAt = now
        )
    }

    suspend fun sendDcMasterPoToSupplier(masterPoId: String, isOnline: Boolean = true): DcMasterPo {
        requireDcManager()
        requireActiveOpenStoreDay(activeBranchId(), isOnline)
        if (!isOnline) {
            throw ApiException("Mengirim Draft PO ke Supplier membutuhkan koneksi internet.", code = "OFFLINE", isNetworkError = true)
        }
        val cleanId = masterPoId.trim()
        val ref = db.collection("dc_master_pos").document(cleanId)
        val snap = ref.getSmart(true)
        if (!snap.exists() || snap.isSoftDeleted()) {
            throw ApiException("Draft PO Induk / Buffer DC tidak ditemukan.", code = "VALIDATION")
        }
        val po = FirestoreMappers.toDcMasterPo(snap)
        if (!po.status.equals("DRAFT", ignoreCase = true)) {
            throw ApiException("PO ${po.masterPoNumber} sudah berstatus ${po.status}.", code = "VALIDATION")
        }
        val now = FormatUtils.nowJakartaTimestamp()
        ref.update(
            mapOf(
                "status" to "SENT_TO_SUPPLIER",
                "sentAt" to now,
                "updatedAt" to now
            )
        ).await()
        return po.copy(status = "SENT_TO_SUPPLIER", sentAt = now, updatedAt = now)
    }

    suspend fun receiptDcMasterPoToStock(
        masterPoId: String,
        invoiceNumber: String,
        invoiceDate: String,
        adjustedItems: List<DcReceiptItemInput>,
        recordAsExpense: Boolean,
        paymentStatusInput: String,
        paidAmountInput: Double,
        dueDate: String,
        notes: String,
        isOnline: Boolean = true
    ): DcMasterPo {
        requireDcManager()
        if (!isOnline) {
            throw ApiException("Simpan Receipt PO Induk ke stok DC membutuhkan koneksi internet.", code = "OFFLINE", isNetworkError = true)
        }
        val cleanMasterId = masterPoId.trim()
        val cleanInvoiceNo = invoiceNumber.trim()
        val rawInvoiceDate = invoiceDate.trim()
        val cleanNotes = notes.trim()
        if (cleanInvoiceNo.isBlank()) {
            throw ApiException("Nomor faktur supplier wajib diisi agar sesuai fisik barang.", code = "VALIDATION")
        }
        val mergedInputs = adjustedItems
            .groupBy { it.productId }
            .map { (pid, list) ->
                DcReceiptItemInput(
                    productId = pid,
                    receivedQty = list.sumOf { it.receivedQty.coerceAtLeast(0) },
                    unitCostPrice = list.last().unitCostPrice.coerceAtLeast(0.0),
                    notes = list.last().notes
                )
            }
            .filter { it.receivedQty > 0 }
        if (mergedInputs.isEmpty()) {
            throw ApiException("Isi minimal 1 SKU dengan Qty fisik diterima > 0 sebelum simpan Receipt.", code = "VALIDATION")
        }

        val preMasterSnap = db.collection("dc_master_pos").document(cleanMasterId).getSmart(true)
        val preDcBranchId = if (preMasterSnap.exists() && !preMasterSnap.isSoftDeleted()) {
            FirestoreMappers.toDcMasterPo(preMasterSnap).dcBranchId.ifBlank { resolveHeadOfficeBranchIdFallback() }
        } else {
            resolveHeadOfficeBranchIdFallback()
        }
        val dcReceiptDay = requireActiveOpenStoreDay(preDcBranchId.ifBlank { activeBranchId() }, true)
        val dcBusinessDate = dcReceiptDay.businessDate
        val cleanInvoiceDate = rawInvoiceDate.ifBlank { dcBusinessDate }
        val now = FormatUtils.nowJakartaTimestamp()
        val dateKey = businessDateKey(dcBusinessDate)
        val invCompDate = FormatUtils.toComparableDateKey(cleanInvoiceDate).ifBlank { dateKey }
        val actor = currentUsername()
        val clientId = FormatUtils.generateClientId()
        val isTempo = paymentStatusInput.equals("TEMPO", ignoreCase = true) ||
            paymentStatusInput.equals("UNPAID", ignoreCase = true) ||
            paymentStatusInput.equals("PARTIAL", ignoreCase = true)
        val cleanDueDate = if (isTempo) dueDate.trim() else ""

        return try {
            db.runTransaction { tx ->
                val masterRef = db.collection("dc_master_pos").document(cleanMasterId)
                val masterSnap = tx.get(masterRef)
                if (!masterSnap.exists() || masterSnap.isSoftDeleted()) {
                    throw ApiException("Dokumen PO Induk / Buffer DC tidak ditemukan.", code = "VALIDATION")
                }
                val masterPo = FirestoreMappers.toDcMasterPo(masterSnap)
                if (masterPo.status.equals("RECEIVED", ignoreCase = true) || masterPo.status.equals("CANCELLED", ignoreCase = true)) {
                    throw ApiException("PO ${masterPo.masterPoNumber} sudah berstatus ${masterPo.status}.", code = "VALIDATION")
                }

                val dcBranchId = masterPo.dcBranchId.ifBlank { resolveHeadOfficeBranchIdFallback() }
                val dcBranchName = masterPo.dcBranchName.ifBlank { branchesCacheNameOrFallback(dcBranchId).ifBlank { "Distributor Center" } }
                val fktCounterRef = db.collection("_counters").document("FKT_$dateKey")
                val stkCounterRef = db.collection("_counters").document(scopedCounterDocId("STK", dcBranchId, dateKey))
                val distinctIds = mergedInputs.map { it.productId }.distinct()
                val prodRefs = distinctIds.associateWith { db.collection("products").document(it) }
                val bsRefs = distinctIds.associateWith { db.collection("branch_stocks").document(branchStockDocId(dcBranchId, it)) }
                val linkedPoRefs = masterPo.linkedBranchPoIds.distinct().associateWith { db.collection("purchase_orders").document(it) }

                // ALL READS BEFORE WRITES
                val fktCounterSnap = tx.get(fktCounterRef)
                val stkCounterSnap = tx.get(stkCounterRef)
                val prodSnaps = prodRefs.mapValues { (_, r) -> tx.get(r) }
                val bsSnaps = bsRefs.mapValues { (_, r) -> tx.get(r) }
                val linkedPoSnaps = linkedPoRefs.mapValues { (_, r) -> tx.get(r) }

                val nextFktSeq = readCounterSeq(fktCounterSnap) + 1L
                val invoiceDocId = "FKT-$dateKey-${nextFktSeq.toString().padStart(4, '0')}"
                val baseStkSeq = readCounterSeq(stkCounterSnap)
                val origItemsByProdId = masterPo.items.associateBy { it.productId }

                val finalMasterItems = mutableListOf<DcMasterPoItem>()
                val invoiceItems = mutableListOf<SupplierInvoiceItem>()
                val bsWrites = mutableListOf<Pair<DocumentReference, Map<String, Any>>>()
                val prodCostWrites = mutableListOf<Pair<DocumentReference, Map<String, Any>>>()
                val logWrites = mutableListOf<Pair<DocumentReference, Map<String, Any>>>()
                var idx = 0

                mergedInputs.forEach { input ->
                    val pSnap = prodSnaps[input.productId]
                    if (pSnap == null || !pSnap.exists() || pSnap.isSoftDeleted()) {
                        throw ApiException("Produk ${input.productId} tidak ditemukan.", code = "VALIDATION")
                    }
                    val prod = FirestoreMappers.toProduct(pSnap)
                    if (prod.isBkl) {
                        throw ApiException("Produk \"${prod.name}\" bertipe BKL, tidak masuk stok DC.", code = "VALIDATION")
                    }
                    val bsSnap = bsSnaps[input.productId]
                    val bs = if (bsSnap != null && bsSnap.exists() && !bsSnap.isSoftDeleted()) {
                        FirestoreMappers.toBranchStock(bsSnap)
                    } else null

                    val stockBefore = bs?.stock ?: 0
                    val stockAfter = stockBefore + input.receivedQty
                    val orig = origItemsByProdId[prod.id]
                    val lineSubtotal = input.receivedQty * input.unitCostPrice

                    finalMasterItems.add(
                        DcMasterPoItem(
                            productId = prod.id,
                            sku = prod.sku,
                            productName = prod.name,
                            unit = prod.unit,
                            requestedQty = orig?.requestedQty ?: 0,
                            receivedQty = input.receivedQty,
                            unitCostPrice = input.unitCostPrice,
                            subtotal = lineSubtotal,
                            isAddedOnReceipt = orig == null,
                            notes = input.notes.ifBlank { orig?.notes.orEmpty() }
                        )
                    )
                    invoiceItems.add(
                        SupplierInvoiceItem(
                            productId = prod.id,
                            sku = prod.sku,
                            productName = prod.name,
                            unit = prod.unit,
                            qty = input.receivedQty,
                            costPrice = input.unitCostPrice,
                            previousCostPrice = prod.costPrice,
                            subtotal = lineSubtotal,
                            conversionFactor = 1,
                            baseQty = input.receivedQty
                        )
                    )

                    bsWrites.add(
                        bsRefs[prod.id]!! to mapOf(
                            "id" to branchStockDocId(dcBranchId, prod.id),
                            "branchId" to dcBranchId,
                            "branchName" to dcBranchName,
                            "productId" to prod.id,
                            "stock" to stockAfter,
                            "minStock" to (bs?.minStock ?: prod.minStock),
                            "isActiveAtBranch" to "TRUE",
                            "updatedAt" to now,
                            "isDeleted" to "FALSE"
                        )
                    )
                    prodCostWrites.add(
                        prodRefs[prod.id]!! to mapOf(
                            "costPrice" to input.unitCostPrice,
                            "updatedAt" to now
                        )
                    )

                    idx++
                    val stkId = scopedDocId("STK", dcBranchId, dateKey, baseStkSeq + idx)
                    logWrites.add(
                        db.collection("stock_logs").document(stkId) to mapOf(
                            "id" to stkId,
                            "clientId" to "$clientId-${prod.id}-$idx",
                            "branchId" to dcBranchId,
                            "branchName" to dcBranchName,
                            "businessDate" to dcBusinessDate,
                            "productId" to prod.id,
                            "productName" to prod.name,
                            "sku" to prod.sku,
                            "type" to "IN",
                            "qtyChange" to input.receivedQty,
                            "stockBefore" to stockBefore,
                            "stockAfter" to stockAfter,
                            "referenceId" to masterPo.id,
                            "notes" to "Receipt ${masterPo.masterPoNumber} / Faktur $cleanInvoiceNo (${masterPo.supplierName})",
                            "createdBy" to actor,
                            "createdAt" to now,
                            "updatedAt" to now,
                            "isDeleted" to "FALSE",
                            "_dk" to dateKey
                        )
                    )
                }

                // Include zero-received original requested items in MasterPo record for audit comparison
                masterPo.items.filter { orig -> mergedInputs.none { it.productId == orig.productId } }.forEach { zeroed ->
                    finalMasterItems.add(zeroed.copy(receivedQty = 0, subtotal = 0.0, notes = "Tidak datang / kosong pada faktur"))
                }

                val totalAmount = invoiceItems.sumOf { it.subtotal }
                val totalQty = invoiceItems.sumOf { it.qty }
                val finalPaidAmount = if (!isTempo) totalAmount else paidAmountInput.coerceIn(0.0, totalAmount)
                val finalRemainingDebt = (totalAmount - finalPaidAmount).coerceAtLeast(0.0)
                val finalPaymentStatus = when {
                    finalRemainingDebt <= 0.01 -> "PAID"
                    finalPaidAmount > 0.01 -> "PARTIAL"
                    else -> "UNPAID"
                }
                val finalDueDate = if (finalPaymentStatus == "PAID") "" else cleanDueDate
                val cashOutAmount = if (!isTempo) totalAmount else finalPaidAmount
                val shouldWriteExpense = recordAsExpense && cashOutAmount > 0.0
                val expTag = branchCodeTag(dcBranchId)
                val expenseId = if (shouldWriteExpense) {
                    if (expTag.isNotBlank()) "EXP-$expTag-$dateKey-${Random.nextInt(1000, 9999)}"
                    else "EXP-$dateKey-${Random.nextInt(1000, 9999)}"
                } else ""

                // ALL WRITES
                tx.set(fktCounterRef, mapOf("count" to nextFktSeq, "seq" to nextFktSeq, "updatedAt" to now), SetOptions.merge())
                tx.set(stkCounterRef, mapOf("count" to (baseStkSeq + idx), "seq" to (baseStkSeq + idx), "updatedAt" to now), SetOptions.merge())
                bsWrites.forEach { (r, d) -> tx.set(r, d, SetOptions.merge()) }
                prodCostWrites.forEach { (r, d) -> tx.update(r, d) }
                logWrites.forEach { (r, d) -> tx.set(r, d) }

                tx.set(
                    db.collection("supplier_invoices").document(invoiceDocId),
                    mapOf(
                        "id" to invoiceDocId,
                        "clientId" to clientId,
                        "invoiceNumber" to cleanInvoiceNo,
                        "invoiceDate" to cleanInvoiceDate,
                        "supplierId" to masterPo.supplierId,
                        "supplierName" to masterPo.supplierName,
                        "branchId" to dcBranchId,
                        "branchName" to dcBranchName,
                        "isBklInvoice" to "FALSE",
                        "itemsJson" to FirestoreMappers.encodeSupplierInvoiceItemsToJson(invoiceItems),
                        "totalAmount" to totalAmount,
                        "totalQty" to totalQty,
                        "recordAsExpense" to FirestoreMappers.boolToFlag(shouldWriteExpense),
                        "expenseId" to expenseId,
                        "paymentStatus" to finalPaymentStatus,
                        "paidAmount" to finalPaidAmount,
                        "remainingDebt" to finalRemainingDebt,
                        "dueDate" to finalDueDate,
                        "notes" to ("PO Induk DC ${masterPo.masterPoNumber}" + if (cleanNotes.isNotBlank()) " - $cleanNotes" else ""),
                        "createdBy" to actor,
                        "createdAt" to now,
                        "updatedAt" to now,
                        "isDeleted" to "FALSE",
                        "_dk" to invCompDate
                    )
                )

                if (shouldWriteExpense) {
                    tx.set(
                        db.collection("expenses").document(expenseId),
                        mapOf(
                            "id" to expenseId,
                            "clientId" to "$clientId-EXP",
                            "branchId" to dcBranchId,
                            "branchName" to dcBranchName,
                            "expenseDate" to cleanInvoiceDate,
                            "category" to "Pembelian Stok",
                            "description" to "Faktur ${masterPo.supplierName} ($cleanInvoiceNo / ${masterPo.masterPoNumber})",
                            "amount" to cashOutAmount,
                            "notes" to "Faktur Supplier $invoiceDocId",
                            "referenceId" to invoiceDocId,
                            "createdBy" to actor,
                            "createdAt" to now,
                            "updatedAt" to now,
                            "isDeleted" to "FALSE",
                            "_dk" to invCompDate
                        )
                    )
                }

                // Promote consolidated branch POs -> READY_TO_DISPATCH
                linkedPoSnaps.forEach { (poId, pSnap) ->
                    if (pSnap.exists() && !pSnap.isSoftDeleted()) {
                        val bPo = FirestoreMappers.toPurchaseOrder(pSnap)
                        if (bPo.status.equals("CONSOLIDATED_TO_DC", ignoreCase = true)) {
                            tx.update(
                                linkedPoRefs[poId]!!,
                                mapOf("status" to "READY_TO_DISPATCH", "updatedAt" to now)
                            )
                        }
                    }
                }

                tx.update(
                    masterRef,
                    mapOf(
                        "status" to "RECEIVED",
                        "itemsJson" to FirestoreMappers.encodeDcMasterPoItemsToJson(finalMasterItems),
                        "totalReceivedQty" to totalQty,
                        "totalAmount" to totalAmount,
                        "supplierInvoiceId" to invoiceDocId,
                        "supplierInvoiceNumber" to cleanInvoiceNo,
                        "notes" to cleanNotes.ifBlank { masterPo.notes },
                        "receivedBy" to actor,
                        "receivedAt" to now,
                        "updatedAt" to now
                    )
                )

                masterPo.copy(
                    status = "RECEIVED",
                    items = finalMasterItems,
                    totalReceivedQty = totalQty,
                    totalAmount = totalAmount,
                    supplierInvoiceId = invoiceDocId,
                    supplierInvoiceNumber = cleanInvoiceNo,
                    notes = cleanNotes.ifBlank { masterPo.notes },
                    receivedBy = actor,
                    receivedAt = now,
                    updatedAt = now
                )
            }.await()
        } catch (t: Throwable) {
            throw mapFirestoreException(t)
        }
    }

    // ==================== RETUR CABANG KE DC (2 ARAH: BTA, BRP, BL, BKE) & BAD STOCK DC ====================

    suspend fun getBranchReturns(
        branchFilterId: String = "ALL",
        statusFilter: String = "",
        isOnline: Boolean = true
    ): List<BranchReturn> {
        requireAdmin()
        val effectiveFilter = resolveLogisticsBranchFilter(branchFilterId)
        val snap = runCatching {
            db.collection("branch_returns").getSmart(isOnline)
        }.getOrElse {
            return localStore.getCachedBranchReturns(effectiveFilter.ifBlank { "ALL" })
        }
        val list = snap.documents
            .filterNot { it.isSoftDeleted() }
            .map(FirestoreMappers::toBranchReturn)
            .filter { ret ->
                val matchBranch = effectiveFilter.isBlank() ||
                    effectiveFilter == "ALL" ||
                    ret.branchId == effectiveFilter ||
                    ret.dcBranchId == effectiveFilter
                val matchStatus = statusFilter.isBlank() || ret.status.equals(statusFilter, ignoreCase = true)
                matchBranch && matchStatus
            }
            .sortedWith(
                compareByDescending<BranchReturn> { it.returnDate.ifBlank { it.createdAt } }
                    .thenByDescending { it.createdAt }
                    .thenByDescending { it.id }
            )
        localStore.saveCachedBranchReturns(list, effectiveFilter.ifBlank { "ALL" })
        return list
    }

    suspend fun createBranchReturn(
        branchId: String,
        returnCode: String,
        blCondition: String = "",
        refTransferId: String = "",
        items: List<BranchReturnInputItem>,
        notes: String = "",
        isOnline: Boolean = true
    ): BranchReturn {
        requireAdmin()
        if (!isOnline) {
            throw ApiException("Pembuatan Retur Cabang ke DC membutuhkan koneksi internet.", code = "OFFLINE", isNetworkError = true)
        }
        val cleanCode = returnCode.trim().uppercase()
        if (cleanCode !in setOf("BTA", "BRP", "BL", "BKE")) {
            throw ApiException("Kode retur wajib BTA, BRP, BL, atau BKE.", code = "VALIDATION")
        }
        val resolvedBranchId = if (isCurrentDcManager()) branchId.ifBlank { activeBranchId() } else activeBranchId()
        if (resolvedBranchId.isBlank()) {
            throw ApiException("Cabang pengirim retur tidak valid.", code = "VALIDATION")
        }
        val cleanBlCond = if (cleanCode == "BL") blCondition.trim().uppercase() else ""
        if (cleanCode == "BL" && cleanBlCond !in setOf("SAVE_AT_BRANCH", "RETURN_TO_DC")) {
            throw ApiException("Pilih perlakuan BL: Simpan di Cabang atau Retur ke DC.", code = "VALIDATION")
        }
        val validInputs = items.filter { it.qty > 0 }
        if (validInputs.isEmpty()) {
            throw ApiException("Isi minimal 1 produk dengan jumlah retur > 0.", code = "VALIDATION")
        }
        val mergedInputs = validInputs.groupBy { it.productId }.map { (pid, list) ->
            BranchReturnInputItem(
                productId = pid,
                qty = list.sumOf { it.qty },
                unitCostPrice = list.last().unitCostPrice,
                reason = list.last().reason.ifBlank { list.first().reason }
            )
        }
        val cleanRefId = refTransferId.trim()
        if (cleanCode in setOf("BTA", "BRP", "BL") && cleanRefId.isBlank()) {
            throw ApiException("Retur $cleanCode wajib memilih No. Referensi Faktur Draft Kiriman DC.", code = "VALIDATION")
        }

        val dcBranch = resolveHeadOfficeBranch(true)
            ?: throw ApiException("Cabang Distributor Center (Pusat / HO) belum terdaftar.", code = "VALIDATION")
        if (resolvedBranchId == dcBranch.id) {
            throw ApiException("Retur Cabang ke DC dibuat oleh toko cabang retail, bukan gudang DC.", code = "VALIDATION")
        }

        val brActiveDay = requireActiveOpenStoreDay(resolvedBranchId, true)
        val brBusinessDate = brActiveDay.businessDate
        val dcBusinessDate = if (cleanCode == "BL" && cleanBlCond == "SAVE_AT_BRANCH") {
            requireActiveOpenStoreDay(dcBranch.id, true).businessDate
        } else {
            resolveBranchBusinessDateOrFallback(dcBranch.id, brBusinessDate, true)
        }
        val dcDateKey = businessDateKey(dcBusinessDate)
        val now = FormatUtils.nowJakartaTimestamp()
        val apiDate = brBusinessDate
        val dateKey = businessDateKey(brBusinessDate)
        val actor = currentUsername()
        val clientId = FormatUtils.generateClientId()
        val cleanNotes = notes.trim()
        val distinctIds = mergedInputs.map { it.productId }.distinct()

        return try {
            val branchRef = db.collection("branches").document(resolvedBranchId)
            val trfRef = cleanRefId.takeIf { it.isNotBlank() }?.let { db.collection("stock_transfers").document(it) }
            val brBsDocIds = distinctIds.associateWith { branchStockDocId(resolvedBranchId, it) }
            val dcBsDocIds = distinctIds.associateWith { branchStockDocId(dcBranch.id, it) }
            val brBsRefs = brBsDocIds.mapValues { (_, docId) -> db.collection("branch_stocks").document(docId) }
            val dcBsRefs = dcBsDocIds.mapValues { (_, docId) -> db.collection("branch_stocks").document(docId) }

            // PARALLEL PRE-READS
            val pre = coroutineScope {
                val brDef = async { branchRef.getSmart(true) }
                val trfDef = async { trfRef?.getSmart(true) }
                val prodDef = async { fetchDocumentsByIdsParallel("products", distinctIds, isOnline = true) }
                val brBsDef = async { fetchDocumentsByIdsParallel("branch_stocks", brBsDocIds.values, isOnline = true) }
                val dcBsDef = async {
                    if (cleanCode == "BL" && cleanBlCond == "SAVE_AT_BRANCH") {
                        fetchDocumentsByIdsParallel("branch_stocks", dcBsDocIds.values, isOnline = true)
                    } else emptyMap()
                }
                arrayOf(brDef.await(), trfDef.await(), prodDef.await(), brBsDef.await(), dcBsDef.await())
            }
            val branchSnap = pre[0] as DocumentSnapshot
            val trfSnap = pre[1] as DocumentSnapshot?
            @Suppress("UNCHECKED_CAST")
            val prodSnaps = pre[2] as Map<String, DocumentSnapshot>
            @Suppress("UNCHECKED_CAST")
            val brBsSnapsByDoc = pre[3] as Map<String, DocumentSnapshot>
            @Suppress("UNCHECKED_CAST")
            val dcBsSnapsByDoc = pre[4] as Map<String, DocumentSnapshot>

            if (!branchSnap.exists() || branchSnap.isSoftDeleted()) {
                throw ApiException("Cabang tidak ditemukan.", code = "VALIDATION")
            }
            val storeBranch = FirestoreMappers.toBranch(branchSnap)
            val refTransfer = if (trfSnap != null) {
                if (!trfSnap.exists() || trfSnap.isSoftDeleted()) {
                    throw ApiException("Faktur Draft Kiriman DC referensi tidak ditemukan.", code = "VALIDATION")
                }
                val parsed = FirestoreMappers.toStockTransfer(trfSnap)
                if (!parsed.status.equals("RECEIVED", ignoreCase = true)) {
                    throw ApiException("Simpan Receipt draft kiriman ${parsed.transferNumber} di cabang terlebih dahulu sebelum membuat retur $cleanCode.", code = "VALIDATION")
                }
                if (parsed.targetBranchId != resolvedBranchId) {
                    throw ApiException("Faktur Draft ${parsed.transferNumber} bukan kiriman ke cabang ${storeBranch.name}.", code = "VALIDATION")
                }
                parsed
            } else null

            val receiptTs = when {
                refTransfer == null -> 0L
                refTransfer.receiptTimestampMillis > 0L -> refTransfer.receiptTimestampMillis
                else -> FormatUtils.parseTimestampMillis(refTransfer.receivedAt)
            }
            val isOver24h = if (cleanCode == "BTA" && receiptTs > 0L) {
                (System.currentTimeMillis() - receiptTs) > 24L * 60L * 60L * 1000L
            } else false

            val initialStatus = when {
                cleanCode == "BTA" && isOver24h -> "PENDING_BTA_AUTH"
                cleanCode == "BL" && cleanBlCond == "SAVE_AT_BRANCH" -> "BL_SAVED_AT_BRANCH"
                else -> "DRAFT_AT_DC"
            }

            val retId = fastTimeUniqueDocId("RDC", "", dateKey, clientId)
            val returnItems = mutableListOf<BranchReturnItem>()
            val ops = mutableListOf<(WriteBatch) -> Unit>()
            var brIdx = 0
            var dcIdx = 0

            mergedInputs.forEach { input ->
                val pSnap = prodSnaps[input.productId]
                if (pSnap == null || !pSnap.exists() || pSnap.isSoftDeleted()) {
                    throw ApiException("Produk ${input.productId} tidak ditemukan.", code = "VALIDATION")
                }
                val prod = FirestoreMappers.toProduct(pSnap)
                val brSnap = brBsSnapsByDoc[brBsDocIds[prod.id]]
                val brBs = if (brSnap != null && brSnap.exists() && !brSnap.isSoftDeleted()) FirestoreMappers.toBranchStock(brSnap) else null
                val dcSnap = dcBsSnapsByDoc[dcBsDocIds[prod.id]]
                val dcBs = if (dcSnap != null && dcSnap.exists() && !dcSnap.isSoftDeleted()) FirestoreMappers.toBranchStock(dcSnap) else null
                val cost = if (input.unitCostPrice > 0.0) input.unitCostPrice else prod.costPrice

                returnItems.add(
                    BranchReturnItem(
                        productId = prod.id,
                        sku = prod.sku,
                        productName = prod.name,
                        unit = prod.unit,
                        qty = input.qty,
                        unitCostPrice = cost,
                        subtotal = input.qty * cost,
                        reason = input.reason.trim().ifBlank { cleanNotes }
                    )
                )

                when (initialStatus) {
                    "DRAFT_AT_DC" -> {
                        // BTA <= 24h, BRP, BKE deduct store stock immediately (BL RETURN_TO_DC wasn't in store stock yet)
                        if (cleanCode in setOf("BTA", "BRP", "BKE")) {
                            val brBefore = brBs?.stock ?: 0
                            if (brBefore < input.qty) {
                                throw ApiException(
                                    "Stok cabang \"${prod.name}\" ($brBefore) tidak mencukupi untuk retur $cleanCode (${input.qty}).",
                                    code = "VALIDATION"
                                )
                            }
                            val brAfter = brBefore - input.qty
                            val brRef = brBsRefs[prod.id]!!
                            ops.add { b ->
                                b.set(
                                    brRef,
                                    mapOf(
                                        "branchName" to storeBranch.name,
                                        "stock" to FieldValue.increment(-input.qty.toLong()),
                                        "isActiveAtBranch" to "TRUE",
                                        "updatedAt" to now,
                                        "isDeleted" to "FALSE"
                                    ),
                                    SetOptions.merge()
                                )
                            }
                            brIdx++
                            val brStkId = fastTimeUniqueDocId("STK", resolvedBranchId, dateKey, clientId, "BR${brIdx.toString().padStart(2, '0')}")
                            val logType = "RETURN_$cleanCode"
                            val refPart = if (refTransfer != null) " (Ref ${refTransfer.transferNumber})" else " (Tanpa Ref)"
                            val brLogRef = db.collection("stock_logs").document(brStkId)
                            val brLogData = mapOf<String, Any>(
                                "id" to brStkId,
                                "clientId" to "$clientId-BR-$brIdx",
                                "branchId" to resolvedBranchId,
                                "branchName" to storeBranch.name,
                                "businessDate" to brBusinessDate,
                                "productId" to prod.id,
                                "productName" to prod.name,
                                "sku" to prod.sku,
                                "type" to logType,
                                "qtyChange" to -input.qty,
                                "stockBefore" to brBefore,
                                "stockAfter" to brAfter,
                                "referenceId" to retId,
                                "notes" to "Retur $cleanCode ke DC $retId$refPart",
                                "createdBy" to actor,
                                "createdAt" to now,
                                "updatedAt" to now,
                                "isDeleted" to "FALSE",
                                "_dk" to dateKey
                            )
                            ops.add { b -> b.set(brLogRef, brLogData) }
                        }
                    }
                    "BL_SAVED_AT_BRANCH" -> {
                        // BL condition 1: Branch keeps excess (+BL_IN), DC deducts (-BL_DC_OUT)
                        val brBefore = brBs?.stock ?: 0
                        val brAfter = brBefore + input.qty
                        val dcBefore = dcBs?.stock ?: 0
                        val dcReserved = dcBs?.reservedQty ?: 0
                        val dcAvail = (dcBefore - dcReserved).coerceAtLeast(0)
                        if (dcAvail < input.qty) {
                            throw ApiException(
                                "Stok DC siap pakai \"${prod.name}\" ($dcAvail) tidak cukup untuk potong saldo BL (${input.qty}).",
                                code = "VALIDATION"
                            )
                        }
                        val dcAfter = dcBefore - input.qty

                        val brRef = brBsRefs[prod.id]!!
                        if (brBs != null) {
                            ops.add { b ->
                                b.set(
                                    brRef,
                                    mapOf(
                                        "branchName" to storeBranch.name,
                                        "stock" to FieldValue.increment(input.qty.toLong()),
                                        "isActiveAtBranch" to "TRUE",
                                        "updatedAt" to now,
                                        "isDeleted" to "FALSE"
                                    ),
                                    SetOptions.merge()
                                )
                            }
                        } else {
                            ops.add { b ->
                                b.set(
                                    brRef,
                                    mapOf(
                                        "id" to branchStockDocId(resolvedBranchId, prod.id),
                                        "branchId" to resolvedBranchId,
                                        "branchName" to storeBranch.name,
                                        "productId" to prod.id,
                                        "stock" to input.qty,
                                        "isActiveAtBranch" to "TRUE",
                                        "updatedAt" to now,
                                        "isDeleted" to "FALSE"
                                    ),
                                    SetOptions.merge()
                                )
                            }
                        }
                        val dcRef = dcBsRefs[prod.id]!!
                        ops.add { b ->
                            b.update(
                                dcRef,
                                mapOf(
                                    "stock" to FieldValue.increment(-input.qty.toLong()),
                                    "updatedAt" to now
                                )
                            )
                        }
                        brIdx++
                        val brStkId = fastTimeUniqueDocId("STK", resolvedBranchId, dateKey, clientId, "BI${brIdx.toString().padStart(2, '0')}")
                        val brLogRef = db.collection("stock_logs").document(brStkId)
                        val brLogData = mapOf<String, Any>(
                            "id" to brStkId,
                            "clientId" to "$clientId-BLIN-$brIdx",
                            "branchId" to resolvedBranchId,
                            "branchName" to storeBranch.name,
                            "businessDate" to brBusinessDate,
                            "productId" to prod.id,
                            "productName" to prod.name,
                            "sku" to prod.sku,
                            "type" to "BL_IN",
                            "qtyChange" to input.qty,
                            "stockBefore" to brBefore,
                            "stockAfter" to brAfter,
                            "referenceId" to retId,
                            "notes" to "Simpan Barang Lebih BL $retId (Ref ${refTransfer?.transferNumber.orEmpty()})",
                            "createdBy" to actor,
                            "createdAt" to now,
                            "updatedAt" to now,
                            "isDeleted" to "FALSE",
                            "_dk" to dateKey
                        )
                        ops.add { b -> b.set(brLogRef, brLogData) }

                        dcIdx++
                        val dcStkId = fastTimeUniqueDocId("STK", dcBranch.id, dcDateKey, clientId, "BO${dcIdx.toString().padStart(2, '0')}")
                        val dcLogRef = db.collection("stock_logs").document(dcStkId)
                        val dcLogData = mapOf<String, Any>(
                            "id" to dcStkId,
                            "clientId" to "$clientId-BLDC-$dcIdx",
                            "branchId" to dcBranch.id,
                            "branchName" to dcBranch.name,
                            "businessDate" to dcBusinessDate,
                            "productId" to prod.id,
                            "productName" to prod.name,
                            "sku" to prod.sku,
                            "type" to "BL_DC_OUT",
                            "qtyChange" to -input.qty,
                            "stockBefore" to dcBefore,
                            "stockAfter" to dcAfter,
                            "referenceId" to retId,
                            "notes" to "Potong stok DC (BL disimpan ${storeBranch.name}) $retId (Ref ${refTransfer?.transferNumber.orEmpty()})",
                            "createdBy" to actor,
                            "createdAt" to now,
                            "updatedAt" to now,
                            "isDeleted" to "FALSE",
                            "_dk" to dcDateKey
                        )
                        ops.add { b -> b.set(dcLogRef, dcLogData) }
                    }
                }
            }

            val totalQty = returnItems.sumOf { it.qty }
            val totalCost = returnItems.sumOf { it.subtotal }

            val retData = mapOf(
                "id" to retId,
                "returnNumber" to retId,
                "returnDate" to apiDate,
                "branchId" to resolvedBranchId,
                "branchName" to storeBranch.name,
                "dcBranchId" to dcBranch.id,
                "dcBranchName" to dcBranch.name,
                "returnCode" to cleanCode,
                "blCondition" to cleanBlCond,
                "refTransferId" to (refTransfer?.id.orEmpty()),
                "refTransferNumber" to (refTransfer?.transferNumber.orEmpty()),
                "refReceiptTimestampMillis" to receiptTs,
                "isOver24h" to FirestoreMappers.boolToFlag(isOver24h),
                "status" to initialStatus,
                "itemsJson" to FirestoreMappers.encodeBranchReturnItemsToJson(returnItems),
                "totalQty" to totalQty,
                "totalCostValue" to totalCost,
                "notes" to cleanNotes,
                "btaAuthorizedBy" to "",
                "btaAuthorizedAt" to "",
                "dcDecisionBy" to "",
                "dcDecisionAt" to "",
                "dcRejectReason" to "",
                "storeDisputeReason" to "",
                "storeAcceptedAt" to "",
                "ownerResolvedBy" to "",
                "ownerResolvedAt" to "",
                "ownerResolveNote" to "",
                "createdBy" to actor,
                "createdAt" to now,
                "updatedAt" to now,
                "isDeleted" to "FALSE"
            )
            val retDocRef = db.collection("branch_returns").document(retId)
            ops.add { b -> b.set(retDocRef, retData) }

            commitBatchOperations(ops)

            BranchReturn(
                id = retId,
                returnNumber = retId,
                returnDate = apiDate,
                branchId = resolvedBranchId,
                branchName = storeBranch.name,
                dcBranchId = dcBranch.id,
                dcBranchName = dcBranch.name,
                returnCode = cleanCode,
                blCondition = cleanBlCond,
                refTransferId = refTransfer?.id.orEmpty(),
                refTransferNumber = refTransfer?.transferNumber.orEmpty(),
                refReceiptTimestampMillis = receiptTs,
                isOver24h = isOver24h,
                status = initialStatus,
                items = returnItems,
                totalQty = totalQty,
                totalCostValue = totalCost,
                notes = cleanNotes,
                createdBy = actor,
                createdAt = now,
                updatedAt = now
            )
        } catch (t: Throwable) {
            throw mapFirestoreException(t)
        }
    }

    suspend fun authorizeBtaOver24h(returnId: String, isOnline: Boolean = true): BranchReturn {
        requireDcManager()
        if (!isOnline) throw ApiException("Otorisasi BTA > 24 jam membutuhkan koneksi internet.", code = "OFFLINE", isNetworkError = true)
        val cleanId = returnId.trim()
        val preAuthSnap = db.collection("branch_returns").document(cleanId).getSmart(true)
        if (!preAuthSnap.exists() || preAuthSnap.isSoftDeleted()) throw ApiException("Retur tidak ditemukan.", code = "VALIDATION")
        val preAuthRet = FirestoreMappers.toBranchReturn(preAuthSnap)
        val authActiveDay = requireActiveOpenStoreDay(preAuthRet.branchId.ifBlank { activeBranchId() }, true)
        val authBusinessDate = authActiveDay.businessDate
        val now = FormatUtils.nowJakartaTimestamp()
        val dateKey = businessDateKey(authBusinessDate)
        val actor = currentUsername()
        val clientId = FormatUtils.generateClientId()

        return try {
            db.runTransaction { tx ->
                val retRef = db.collection("branch_returns").document(cleanId)
                val retSnap = tx.get(retRef)
                if (!retSnap.exists() || retSnap.isSoftDeleted()) throw ApiException("Retur tidak ditemukan.", code = "VALIDATION")
                val ret = FirestoreMappers.toBranchReturn(retSnap)
                if (!ret.status.equals("PENDING_BTA_AUTH", ignoreCase = true)) {
                    throw ApiException("Retur ${ret.returnNumber} bukan berstatus tunggu otorisasi BTA > 24 jam.", code = "VALIDATION")
                }

                val brStkCounterRef = db.collection("_counters").document(scopedCounterDocId("STK", ret.branchId, dateKey))
                val prodIds = ret.items.map { it.productId }.distinct()
                val brBsRefs = prodIds.associateWith { db.collection("branch_stocks").document(branchStockDocId(ret.branchId, it)) }

                val stkCounterSnap = tx.get(brStkCounterRef)
                val brBsSnaps = brBsRefs.mapValues { (_, r) -> tx.get(r) }
                val baseSeq = readCounterSeq(stkCounterSnap)

                val bsWrites = mutableListOf<Pair<DocumentReference, Map<String, Any>>>()
                val logWrites = mutableListOf<Pair<DocumentReference, Map<String, Any>>>()
                var idx = 0

                ret.items.forEach { item ->
                    val bsSnap = brBsSnaps[item.productId]
                    val bs = if (bsSnap != null && bsSnap.exists() && !bsSnap.isSoftDeleted()) FirestoreMappers.toBranchStock(bsSnap) else null
                    val before = bs?.stock ?: 0
                    if (before < item.qty) {
                        throw ApiException("Stok cabang \"${item.productName}\" ($before) kurang untuk retur BTA (${item.qty}).", code = "VALIDATION")
                    }
                    val after = before - item.qty
                    bsWrites.add(brBsRefs[item.productId]!! to mapOf("stock" to after, "updatedAt" to now))
                    idx++
                    val stkId = scopedDocId("STK", ret.branchId, dateKey, baseSeq + idx)
                    logWrites.add(
                        db.collection("stock_logs").document(stkId) to mapOf(
                            "id" to stkId,
                            "clientId" to "$clientId-BTAA-$idx",
                            "branchId" to ret.branchId,
                            "branchName" to ret.branchName,
                            "businessDate" to authBusinessDate,
                            "productId" to item.productId,
                            "productName" to item.productName,
                            "sku" to item.sku,
                            "type" to "RETURN_BTA",
                            "qtyChange" to -item.qty,
                            "stockBefore" to before,
                            "stockAfter" to after,
                            "referenceId" to ret.id,
                            "notes" to "Retur BTA >24j diotorisasi $actor (Ref ${ret.refTransferNumber})",
                            "createdBy" to actor,
                            "createdAt" to now,
                            "updatedAt" to now,
                            "isDeleted" to "FALSE",
                            "_dk" to dateKey
                        )
                    )
                }

                tx.set(brStkCounterRef, mapOf("count" to (baseSeq + idx), "seq" to (baseSeq + idx), "updatedAt" to now), SetOptions.merge())
                bsWrites.forEach { (r, d) -> tx.set(r, d, SetOptions.merge()) }
                logWrites.forEach { (r, d) -> tx.set(r, d) }
                tx.update(
                    retRef,
                    mapOf(
                        "status" to "DRAFT_AT_DC",
                        "btaAuthorizedBy" to actor,
                        "btaAuthorizedAt" to now,
                        "updatedAt" to now
                    )
                )
                ret.copy(status = "DRAFT_AT_DC", btaAuthorizedBy = actor, btaAuthorizedAt = now, updatedAt = now)
            }.await()
        } catch (t: Throwable) {
            throw mapFirestoreException(t)
        }
    }

    suspend fun receiptBranchReturnByDc(
        returnId: String,
        resolvedByOwnerNote: String = "",
        isOnline: Boolean = true
    ): BranchReturn {
        requireDcManager()
        if (!isOnline) throw ApiException("Receipt retur di DC membutuhkan koneksi internet.", code = "OFFLINE", isNetworkError = true)
        val cleanId = returnId.trim()
        val preDcRetSnap = db.collection("branch_returns").document(cleanId).getSmart(true)
        if (!preDcRetSnap.exists() || preDcRetSnap.isSoftDeleted()) throw ApiException("Dokumen retur tidak ditemukan.", code = "VALIDATION")
        val preDcRet = FirestoreMappers.toBranchReturn(preDcRetSnap)
        val preDcId = preDcRet.dcBranchId.ifBlank { resolveHeadOfficeBranchIdFallback() }.ifBlank { activeBranchId() }
        val dcRetActiveDay = requireActiveOpenStoreDay(preDcId, true)
        val dcRetBusinessDate = dcRetActiveDay.businessDate
        val now = FormatUtils.nowJakartaTimestamp()
        val dateKey = businessDateKey(dcRetBusinessDate)
        val actor = currentUsername()
        val clientId = FormatUtils.generateClientId()
        val isOwnerResolve = resolvedByOwnerNote.isNotBlank()

        return try {
            val retRef = db.collection("branch_returns").document(cleanId)
            val retSnap = retRef.getFreshServerFirst()
            if (!retSnap.exists() || retSnap.isSoftDeleted()) throw ApiException("Dokumen retur tidak ditemukan.", code = "VALIDATION")
            val ret = FirestoreMappers.toBranchReturn(retSnap)
            val allowed = setOf("DRAFT_AT_DC", "DISPUTED_BACK_TO_DC", "REJECTED_DRAFT_TO_STORE")
            if (ret.status.uppercase() !in allowed) {
                throw ApiException("Retur ${ret.returnNumber} berstatus ${ret.status} dan tidak dapat di-Receipt DC.", code = "VALIDATION")
            }

            val dcId = ret.dcBranchId.ifBlank { resolveHeadOfficeBranchIdFallback() }
            val dcName = ret.dcBranchName.ifBlank { branchesCacheNameOrFallback(dcId).ifBlank { "Distributor Center" } }
            val prodIds = ret.items.map { it.productId }.distinct()
            val dcBsDocIds = prodIds.associateWith { branchStockDocId(dcId, it) }
            val dcBsRefs = dcBsDocIds.mapValues { (_, docId) -> db.collection("branch_stocks").document(docId) }

            // PARALLEL BATCH PRE-READ
            val dcBsSnapsByDoc = fetchDocumentsByIdsParallel("branch_stocks", dcBsDocIds.values, isOnline = true)

            val ops = mutableListOf<(WriteBatch) -> Unit>()
            var idx = 0

            val isBadStockType = ret.returnCode in setOf("BRP", "BKE")
            ret.items.forEachIndexed { itemIdx, item ->
                val bsSnap = dcBsSnapsByDoc[dcBsDocIds[item.productId]]
                val bs = if (bsSnap != null && bsSnap.exists() && !bsSnap.isSoftDeleted()) FirestoreMappers.toBranchStock(bsSnap) else null
                val dcRef = dcBsRefs[item.productId]!!
                if (isBadStockType) {
                    val prevBad = bs?.badStockQty ?: 0
                    val nextBad = prevBad + item.qty
                    if (bs != null) {
                        ops.add { b ->
                            b.set(
                                dcRef,
                                mapOf(
                                    "branchName" to dcName,
                                    "badStockQty" to FieldValue.increment(item.qty.toLong()),
                                    "isActiveAtBranch" to "TRUE",
                                    "updatedAt" to now,
                                    "isDeleted" to "FALSE"
                                ),
                                SetOptions.merge()
                            )
                        }
                    } else {
                        ops.add { b ->
                            b.set(
                                dcRef,
                                mapOf(
                                    "id" to branchStockDocId(dcId, item.productId),
                                    "branchId" to dcId,
                                    "branchName" to dcName,
                                    "productId" to item.productId,
                                    "stock" to 0,
                                    "badStockQty" to item.qty,
                                    "isActiveAtBranch" to "TRUE",
                                    "updatedAt" to now,
                                    "isDeleted" to "FALSE"
                                ),
                                SetOptions.merge()
                            )
                        }
                    }
                    val badId = "BS-${ret.id}-${itemIdx + 1}"
                    val badRef = db.collection("dc_bad_stocks").document(badId)
                    val badData = mapOf<String, Any>(
                        "id" to badId,
                        "dcBranchId" to dcId,
                        "sourceBranchId" to ret.branchId,
                        "sourceBranchName" to ret.branchName,
                        "sourceReturnId" to ret.id,
                        "sourceReturnNumber" to ret.returnNumber,
                        "returnCode" to ret.returnCode,
                        "refTransferNumber" to ret.refTransferNumber,
                        "productId" to item.productId,
                        "sku" to item.sku,
                        "productName" to item.productName,
                        "unit" to item.unit,
                        "qty" to item.qty,
                        "unitCostPrice" to item.unitCostPrice,
                        "totalLossCost" to (item.qty * item.unitCostPrice),
                        "reason" to item.reason.ifBlank { ret.notes },
                        "status" to "ACTIVE",
                        "dispositionNotes" to "",
                        "createdBy" to actor,
                        "createdAt" to now,
                        "resolvedBy" to "",
                        "resolvedAt" to "",
                        "isDeleted" to "FALSE"
                    )
                    ops.add { b -> b.set(badRef, badData, SetOptions.merge()) }

                    val badLogId = "BSL-$dateKey-${ret.id}-${itemIdx + 1}"
                    val badLogRef = db.collection("dc_bad_stock_logs").document(badLogId)
                    val badLogData = mapOf<String, Any>(
                        "id" to badLogId,
                        "dcBranchId" to dcId,
                        "businessDate" to dcRetBusinessDate,
                        "badStockId" to badId,
                        "sourceBranchId" to ret.branchId,
                        "sourceBranchName" to ret.branchName,
                        "sourceReturnNumber" to ret.returnNumber,
                        "returnCode" to ret.returnCode,
                        "productId" to item.productId,
                        "sku" to item.sku,
                        "productName" to item.productName,
                        "unit" to item.unit,
                        "type" to "BAD_IN",
                        "qtyChange" to item.qty,
                        "badStockBefore" to prevBad,
                        "badStockAfter" to nextBad,
                        "unitCostPrice" to item.unitCostPrice,
                        "totalLossCost" to (item.qty * item.unitCostPrice),
                        "notes" to "Masuk Bad Stock dari ${ret.branchName} (${ret.returnNumber} / ${ret.returnCode})${if (item.reason.isNotBlank()) " - ${item.reason}" else ""}",
                        "createdBy" to actor,
                        "createdAt" to now,
                        "_dk" to dateKey,
                        "isDeleted" to "FALSE"
                    )
                    ops.add { b -> b.set(badLogRef, badLogData, SetOptions.merge()) }
                } else {
                    // BTA or BL(RETURN_TO_DC) -> restore sellable DC stock
                    val dcBefore = bs?.stock ?: 0
                    val dcAfter = dcBefore + item.qty
                    if (bs != null) {
                        ops.add { b ->
                            b.set(
                                dcRef,
                                mapOf(
                                    "branchName" to dcName,
                                    "stock" to FieldValue.increment(item.qty.toLong()),
                                    "isActiveAtBranch" to "TRUE",
                                    "updatedAt" to now,
                                    "isDeleted" to "FALSE"
                                ),
                                SetOptions.merge()
                            )
                        }
                    } else {
                        ops.add { b ->
                            b.set(
                                dcRef,
                                mapOf(
                                    "id" to branchStockDocId(dcId, item.productId),
                                    "branchId" to dcId,
                                    "branchName" to dcName,
                                    "productId" to item.productId,
                                    "stock" to item.qty,
                                    "isActiveAtBranch" to "TRUE",
                                    "updatedAt" to now,
                                    "isDeleted" to "FALSE"
                                ),
                                SetOptions.merge()
                            )
                        }
                    }
                    idx++
                    val stkId = fastTimeUniqueDocId("STK", dcId, dateKey, clientId, "DC${idx.toString().padStart(2, '0')}")
                    val logType = if (ret.returnCode == "BL") "RETURN_BL_IN" else "RETURN_BTA_IN"
                    val logRef = db.collection("stock_logs").document(stkId)
                    val logData = mapOf<String, Any>(
                        "id" to stkId,
                        "clientId" to "$clientId-DCIN-$idx",
                        "branchId" to dcId,
                        "branchName" to dcName,
                        "businessDate" to dcRetBusinessDate,
                        "productId" to item.productId,
                        "productName" to item.productName,
                        "sku" to item.sku,
                        "type" to logType,
                        "qtyChange" to item.qty,
                        "stockBefore" to dcBefore,
                        "stockAfter" to dcAfter,
                        "referenceId" to ret.id,
                        "notes" to "Receipt Retur ${ret.returnCode} dari ${ret.branchName} (${ret.returnNumber})",
                        "createdBy" to actor,
                        "createdAt" to now,
                        "updatedAt" to now,
                        "isDeleted" to "FALSE",
                        "_dk" to dateKey
                    )
                    ops.add { b -> b.set(logRef, logData) }
                }
            }

            // Re-verify status on server right before commit to prevent double DC receipt
            val recheckSnap = retRef.getFreshServerFirst()
            if (recheckSnap.exists() && !recheckSnap.isSoftDeleted()) {
                val recheckStatus = FirestoreMappers.toBranchReturn(recheckSnap).status
                if (recheckStatus.uppercase() !in allowed) {
                    throw ApiException("Retur ${ret.returnNumber} sudah berstatus $recheckStatus.", code = "VALIDATION")
                }
            }

            val finalStatus = if (isOwnerResolve) "RESOLVED_OWNER_DC" else "RECEIVED_BY_DC"
            val updates = linkedMapOf<String, Any>(
                "status" to finalStatus,
                "dcDecisionBy" to actor,
                "dcDecisionAt" to now,
                "updatedAt" to now
            )
            if (isOwnerResolve) {
                updates["ownerResolvedBy"] = actor
                updates["ownerResolvedAt"] = now
                updates["ownerResolveNote"] = resolvedByOwnerNote.trim()
            }
            ops.add { b -> b.update(retRef, updates) }

            commitBatchOperations(ops)

            ret.copy(
                status = finalStatus,
                dcDecisionBy = actor,
                dcDecisionAt = now,
                ownerResolvedBy = if (isOwnerResolve) actor else ret.ownerResolvedBy,
                ownerResolvedAt = if (isOwnerResolve) now else ret.ownerResolvedAt,
                ownerResolveNote = if (isOwnerResolve) resolvedByOwnerNote.trim() else ret.ownerResolveNote,
                updatedAt = now
            )
        } catch (t: Throwable) {
            throw mapFirestoreException(t)
        }
    }

    suspend fun rejectBranchReturnByDc(
        returnId: String,
        reason: String,
        isOnline: Boolean = true
    ): BranchReturn {
        requireDcManager()
        if (!isOnline) throw ApiException("Menolak draft retur membutuhkan koneksi internet.", code = "OFFLINE", isNetworkError = true)
        val cleanReason = reason.trim()
        if (cleanReason.isBlank()) throw ApiException("Alasan penolakan retur wajib diisi.", code = "VALIDATION")

        val ref = db.collection("branch_returns").document(returnId.trim())
        val snap = ref.getSmart(true)
        if (!snap.exists() || snap.isSoftDeleted()) throw ApiException("Dokumen retur tidak ditemukan.", code = "VALIDATION")
        val ret = FirestoreMappers.toBranchReturn(snap)
        val dcId = ret.dcBranchId.ifBlank { resolveHeadOfficeBranchIdFallback().ifBlank { activeBranchId() } }
        requireActiveOpenStoreDay(dcId, true)
        if (ret.status !in setOf("DRAFT_AT_DC", "DISPUTED_BACK_TO_DC")) {
            throw ApiException("Hanya draft retur di DC yang dapat ditolak ke cabang.", code = "VALIDATION")
        }
        val now = FormatUtils.nowJakartaTimestamp()
        val actor = currentUsername()
        ref.update(
            mapOf(
                "status" to "REJECTED_DRAFT_TO_STORE",
                "dcRejectReason" to cleanReason,
                "dcDecisionBy" to actor,
                "dcDecisionAt" to now,
                "updatedAt" to now
            )
        ).await()
        return ret.copy(
            status = "REJECTED_DRAFT_TO_STORE",
            dcRejectReason = cleanReason,
            dcDecisionBy = actor,
            dcDecisionAt = now,
            updatedAt = now
        )
    }

    suspend fun acceptRejectedReturnByStore(
        returnId: String,
        resolvedByOwnerNote: String = "",
        isOnline: Boolean = true
    ): BranchReturn {
        requireAdmin()
        if (!isOnline) throw ApiException("Konfirmasi terima tolak retur membutuhkan koneksi internet.", code = "OFFLINE", isNetworkError = true)
        val cleanId = returnId.trim()
        val preAcceptSnap = db.collection("branch_returns").document(cleanId).getSmart(true)
        if (!preAcceptSnap.exists() || preAcceptSnap.isSoftDeleted()) throw ApiException("Dokumen retur tidak ditemukan.", code = "VALIDATION")
        val preAcceptRet = FirestoreMappers.toBranchReturn(preAcceptSnap)
        val acceptActiveDay = requireActiveOpenStoreDay(preAcceptRet.branchId.ifBlank { activeBranchId() }, true)
        val acceptBusinessDate = acceptActiveDay.businessDate
        val preAcceptDcId = preAcceptRet.dcBranchId.ifBlank { resolveHeadOfficeBranchIdFallback() }
        val acceptDcBusinessDate = resolveBranchBusinessDateOrFallback(preAcceptDcId, acceptBusinessDate, true)
        val acceptDcDateKey = businessDateKey(acceptDcBusinessDate)
        val now = FormatUtils.nowJakartaTimestamp()
        val dateKey = businessDateKey(acceptBusinessDate)
        val actor = currentUsername()
        val clientId = FormatUtils.generateClientId()
        val currentBid = activeBranchId()
        val isOwnerUser = isCurrentOwner()
        val isOwnerResolve = resolvedByOwnerNote.isNotBlank()

        return try {
            db.runTransaction { tx ->
                val retRef = db.collection("branch_returns").document(cleanId)
                val retSnap = tx.get(retRef)
                if (!retSnap.exists() || retSnap.isSoftDeleted()) throw ApiException("Dokumen retur tidak ditemukan.", code = "VALIDATION")
                val ret = FirestoreMappers.toBranchReturn(retSnap)
                val allowed = if (isOwnerResolve) {
                    setOf("REJECTED_DRAFT_TO_STORE", "DISPUTED_BACK_TO_DC")
                } else {
                    setOf("REJECTED_DRAFT_TO_STORE")
                }
                if (ret.status.uppercase() !in allowed) {
                    throw ApiException("Retur ${ret.returnNumber} berstatus ${ret.status} tidak dapat dikonfirmasi toko.", code = "VALIDATION")
                }
                if (!isOwnerUser && ret.branchId != currentBid) {
                    throw ApiException("Hanya cabang ${ret.branchName} atau Owner yang dapat menyetujui pengembalian stok ini.", code = "FORBIDDEN")
                }

                val dcId = ret.dcBranchId.ifBlank { resolveHeadOfficeBranchIdFallback() }
                val dcName = ret.dcBranchName.ifBlank { branchesCacheNameOrFallback(dcId).ifBlank { "Distributor Center" } }
                val brStkCounterRef = db.collection("_counters").document(scopedCounterDocId("STK", ret.branchId, dateKey))
                val dcStkCounterRef = db.collection("_counters").document(scopedCounterDocId("STK", dcId, dateKey))
                val prodIds = ret.items.map { it.productId }.distinct()
                val brBsRefs = prodIds.associateWith { db.collection("branch_stocks").document(branchStockDocId(ret.branchId, it)) }
                val dcBsRefs = prodIds.associateWith { db.collection("branch_stocks").document(branchStockDocId(dcId, it)) }

                val brCounterSnap = tx.get(brStkCounterRef)
                val dcCounterSnap = if (ret.returnCode == "BL") tx.get(dcStkCounterRef) else null
                val brBsSnaps = brBsRefs.mapValues { (_, r) -> tx.get(r) }
                val dcBsSnaps = if (ret.returnCode == "BL") dcBsRefs.mapValues { (_, r) -> tx.get(r) } else emptyMap()
                val baseBrSeq = readCounterSeq(brCounterSnap)
                val baseDcSeq = readCounterSeq(dcCounterSnap)

                val bsWrites = mutableListOf<Pair<DocumentReference, Map<String, Any>>>()
                val logWrites = mutableListOf<Pair<DocumentReference, Map<String, Any>>>()
                var brIdx = 0
                var dcIdx = 0

                ret.items.forEach { item ->
                    val brSnap = brBsSnaps[item.productId]
                    val brBs = if (brSnap != null && brSnap.exists() && !brSnap.isSoftDeleted()) FirestoreMappers.toBranchStock(brSnap) else null
                    val brBefore = brBs?.stock ?: 0
                    val brAfter = brBefore + item.qty

                    bsWrites.add(
                        brBsRefs[item.productId]!! to mapOf(
                            "id" to branchStockDocId(ret.branchId, item.productId),
                            "branchId" to ret.branchId,
                            "branchName" to ret.branchName,
                            "productId" to item.productId,
                            "stock" to brAfter,
                            "isActiveAtBranch" to "TRUE",
                            "updatedAt" to now,
                            "isDeleted" to "FALSE"
                        )
                    )
                    brIdx++
                    val brStkId = scopedDocId("STK", ret.branchId, dateKey, baseBrSeq + brIdx)
                    val brLogType = if (ret.returnCode == "BL") "BL_IN" else "RETURN_REJECT_ACCEPT"
                    val labelNote = if (ret.returnCode == "BL") {
                        "Terima Tolak Retur BL (disimpan cabang) ${ret.returnNumber}: ${ret.dcRejectReason}"
                    } else {
                        "Terima Tolak Retur ${ret.returnCode} DC ${ret.returnNumber}: ${ret.dcRejectReason}"
                    }
                    logWrites.add(
                        db.collection("stock_logs").document(brStkId) to mapOf(
                            "id" to brStkId,
                            "clientId" to "$clientId-RRA-$brIdx",
                            "branchId" to ret.branchId,
                            "branchName" to ret.branchName,
                            "businessDate" to acceptBusinessDate,
                            "productId" to item.productId,
                            "productName" to item.productName,
                            "sku" to item.sku,
                            "type" to brLogType,
                            "qtyChange" to item.qty,
                            "stockBefore" to brBefore,
                            "stockAfter" to brAfter,
                            "referenceId" to ret.id,
                            "notes" to labelNote,
                            "createdBy" to actor,
                            "createdAt" to now,
                            "updatedAt" to now,
                            "isDeleted" to "FALSE",
                            "_dk" to dateKey
                        )
                    )

                    if (ret.returnCode == "BL") {
                        val dcSnap = dcBsSnaps[item.productId]
                        val dcBs = if (dcSnap != null && dcSnap.exists() && !dcSnap.isSoftDeleted()) FirestoreMappers.toBranchStock(dcSnap) else null
                        val dcBefore = dcBs?.stock ?: 0
                        val dcAfter = (dcBefore - item.qty).coerceAtLeast(0)
                        bsWrites.add(
                            dcBsRefs[item.productId]!! to mapOf(
                                "stock" to dcAfter,
                                "updatedAt" to now
                            )
                        )
                        dcIdx++
                        val dcStkId = scopedDocId("STK", dcId, dateKey, baseDcSeq + dcIdx)
                        logWrites.add(
                            db.collection("stock_logs").document(dcStkId) to mapOf(
                                "id" to dcStkId,
                                "clientId" to "$clientId-BLDCR-$dcIdx",
                                "branchId" to dcId,
                                "branchName" to dcName,
                                "businessDate" to acceptDcBusinessDate,
                                "productId" to item.productId,
                                "productName" to item.productName,
                                "sku" to item.sku,
                                "type" to "BL_DC_OUT",
                                "qtyChange" to -(dcBefore - dcAfter),
                                "stockBefore" to dcBefore,
                                "stockAfter" to dcAfter,
                                "referenceId" to ret.id,
                                "notes" to "Tolak Retur BL diterima cabang ${ret.branchName} (${ret.returnNumber})",
                                "createdBy" to actor,
                                "createdAt" to now,
                                "updatedAt" to now,
                                "isDeleted" to "FALSE",
                                "_dk" to acceptDcDateKey
                            )
                        )
                    }
                }

                tx.set(brStkCounterRef, mapOf("count" to (baseBrSeq + brIdx), "seq" to (baseBrSeq + brIdx), "updatedAt" to now), SetOptions.merge())
                if (dcIdx > 0) tx.set(dcStkCounterRef, mapOf("count" to (baseDcSeq + dcIdx), "seq" to (baseDcSeq + dcIdx), "updatedAt" to now), SetOptions.merge())
                bsWrites.forEach { (r, d) -> tx.set(r, d, SetOptions.merge()) }
                logWrites.forEach { (r, d) -> tx.set(r, d) }

                val finalStatus = if (isOwnerResolve) "RESOLVED_OWNER_STORE" else "RESOLVED_STORE_ACCEPTED"
                val updates = linkedMapOf<String, Any>(
                    "status" to finalStatus,
                    "storeAcceptedAt" to now,
                    "updatedAt" to now
                )
                if (isOwnerResolve) {
                    updates["ownerResolvedBy"] = actor
                    updates["ownerResolvedAt"] = now
                    updates["ownerResolveNote"] = resolvedByOwnerNote.trim()
                }
                tx.update(retRef, updates)

                ret.copy(
                    status = finalStatus,
                    storeAcceptedAt = now,
                    ownerResolvedBy = if (isOwnerResolve) actor else ret.ownerResolvedBy,
                    ownerResolvedAt = if (isOwnerResolve) now else ret.ownerResolvedAt,
                    ownerResolveNote = if (isOwnerResolve) resolvedByOwnerNote.trim() else ret.ownerResolveNote,
                    updatedAt = now
                )
            }.await()
        } catch (t: Throwable) {
            throw mapFirestoreException(t)
        }
    }

    suspend fun disputeRejectedReturnByStore(
        returnId: String,
        reason: String,
        isOnline: Boolean = true
    ): BranchReturn {
        requireAdmin()
        if (!isOnline) throw ApiException("Mengajukan sanggah retur membutuhkan koneksi internet.", code = "OFFLINE", isNetworkError = true)
        val cleanReason = reason.trim()
        if (cleanReason.isBlank()) throw ApiException("Alasan sanggah/tolak balik ke DC wajib diisi.", code = "VALIDATION")

        val ref = db.collection("branch_returns").document(returnId.trim())
        val snap = ref.getSmart(true)
        if (!snap.exists() || snap.isSoftDeleted()) throw ApiException("Dokumen retur tidak ditemukan.", code = "VALIDATION")
        val ret = FirestoreMappers.toBranchReturn(snap)
        if (!ret.status.equals("REJECTED_DRAFT_TO_STORE", ignoreCase = true)) {
            throw ApiException("Hanya draft Tolak Retur dari DC yang dapat disanggah kembali.", code = "VALIDATION")
        }
        if (!isCurrentDcManager() && ret.branchId != activeBranchId()) {
            throw ApiException("Hanya cabang ${ret.branchName} yang dapat menyanggah retur ini.", code = "FORBIDDEN")
        }
        requireActiveOpenStoreDay(ret.branchId.ifBlank { activeBranchId() }, true)
        val now = FormatUtils.nowJakartaTimestamp()
        ref.update(
            mapOf(
                "status" to "DISPUTED_BACK_TO_DC",
                "storeDisputeReason" to cleanReason,
                "updatedAt" to now
            )
        ).await()
        return ret.copy(status = "DISPUTED_BACK_TO_DC", storeDisputeReason = cleanReason, updatedAt = now)
    }

    suspend fun ownerResolveBranchReturnDispute(
        returnId: String,
        winnerSide: String, // "STORE" -> DC Receipt; "DC" -> Store Accepts Back
        note: String,
        isOnline: Boolean = true
    ): BranchReturn {
        requireOwner()
        val side = winnerSide.trim().uppercase()
        val finalNote = note.trim().ifBlank { "Keputusan final Owner ($side)" }
        return if (side == "STORE") {
            receiptBranchReturnByDc(returnId = returnId, resolvedByOwnerNote = finalNote, isOnline = isOnline)
        } else {
            acceptRejectedReturnByStore(returnId = returnId, resolvedByOwnerNote = finalNote, isOnline = isOnline)
        }
    }

    suspend fun getDcBadStocks(
        statusFilter: String = "",
        isOnline: Boolean = true
    ): List<DcBadStockEntry> {
        requireDcManager()
        val snap = runCatching {
            db.collection("dc_bad_stocks").getSmart(isOnline)
        }.getOrElse {
            return localStore.getCachedDcBadStocks(resolveHeadOfficeBranchIdFallback())
        }
        val list = snap.documents
            .filterNot { it.isSoftDeleted() }
            .map(FirestoreMappers::toDcBadStockEntry)
            .filter { statusFilter.isBlank() || it.status.equals(statusFilter, ignoreCase = true) }
            .sortedByDescending { it.createdAt }
        localStore.saveCachedDcBadStocks(list, resolveHeadOfficeBranchIdFallback())
        return list
    }

    suspend fun getDcBadStockLogs(
        isOnline: Boolean = true
    ): List<DcBadStockLog> {
        requireDcManager()
        val snap = runCatching {
            db.collection("dc_bad_stock_logs").getSmart(isOnline)
        }.getOrNull() ?: return emptyList()
        return snap.documents
            .filterNot { it.isSoftDeleted() }
            .map(FirestoreMappers::toDcBadStockLog)
            .sortedWith(compareByDescending<DcBadStockLog> { it.createdAt }.thenByDescending { it.id })
    }

    suspend fun disposeDcBadStock(
        badStockId: String,
        actionStatus: String, // WRITTEN_OFF | CLAIMED_SUPPLIER
        notes: String,
        isOnline: Boolean = true
    ): DcBadStockEntry {
        requireDcManager()
        if (!isOnline) throw ApiException("Penyelesaian Bad Stock DC membutuhkan koneksi internet.", code = "OFFLINE", isNetworkError = true)
        val cleanAction = actionStatus.trim().uppercase()
        if (cleanAction !in setOf("WRITTEN_OFF", "CLAIMED_SUPPLIER")) {
            throw ApiException("Aksi disposisi wajib WRITTEN_OFF atau CLAIMED_SUPPLIER.", code = "VALIDATION")
        }
        val preBadSnap = db.collection("dc_bad_stocks").document(badStockId.trim()).getSmart(true)
        val targetDcId = if (preBadSnap.exists() && !preBadSnap.isSoftDeleted()) {
            FirestoreMappers.toDcBadStockEntry(preBadSnap).dcBranchId
        } else ""
        val resolvedDcId = targetDcId.ifBlank { resolveHeadOfficeBranchIdFallback().ifBlank { activeBranchId() } }
        val activeDispDay = requireActiveOpenStoreDay(resolvedDcId, true)
        val dispBusinessDate = activeDispDay.businessDate
        val dispDateKey = businessDateKey(dispBusinessDate)
        val now = FormatUtils.nowJakartaTimestamp()
        val actor = currentUsername()
        val cleanNotes = notes.trim()
        val logType = if (cleanAction == "CLAIMED_SUPPLIER") "BAD_CLAIM_SUPPLIER" else "BAD_WRITE_OFF"
        val logLabel = if (cleanAction == "CLAIMED_SUPPLIER") "Klaim Supplier" else "Pemusnahan"

        return try {
            db.runTransaction { tx ->
                val ref = db.collection("dc_bad_stocks").document(badStockId.trim())
                val snap = tx.get(ref)
                if (!snap.exists() || snap.isSoftDeleted()) throw ApiException("Data Bad Stock DC tidak ditemukan.", code = "VALIDATION")
                val entry = FirestoreMappers.toDcBadStockEntry(snap)
                if (!entry.status.equals("ACTIVE", ignoreCase = true)) {
                    throw ApiException("Bad Stock ini sudah berstatus ${entry.status}.", code = "VALIDATION")
                }
                val bsRef = db.collection("branch_stocks").document(branchStockDocId(entry.dcBranchId, entry.productId))
                val bsSnap = tx.get(bsRef)
                val bs = if (bsSnap.exists() && !bsSnap.isSoftDeleted()) FirestoreMappers.toBranchStock(bsSnap) else null
                val prevBad = bs?.badStockQty ?: 0
                val nextBad = (prevBad - entry.qty).coerceAtLeast(0)

                if (bsSnap.exists()) {
                    tx.update(bsRef, mapOf("badStockQty" to nextBad, "updatedAt" to now))
                }
                tx.update(
                    ref,
                    mapOf(
                        "status" to cleanAction,
                        "dispositionNotes" to cleanNotes,
                        "resolvedBy" to actor,
                        "resolvedAt" to now
                    )
                )
                val badLogId = "BSL-$dispDateKey-${entry.id}-${cleanAction.take(3)}"
                tx.set(
                    db.collection("dc_bad_stock_logs").document(badLogId),
                    mapOf(
                        "id" to badLogId,
                        "dcBranchId" to entry.dcBranchId,
                        "businessDate" to dispBusinessDate,
                        "badStockId" to entry.id,
                        "sourceBranchId" to entry.sourceBranchId,
                        "sourceBranchName" to entry.sourceBranchName,
                        "sourceReturnNumber" to entry.sourceReturnNumber,
                        "returnCode" to entry.returnCode,
                        "productId" to entry.productId,
                        "sku" to entry.sku,
                        "productName" to entry.productName,
                        "unit" to entry.unit,
                        "type" to logType,
                        "qtyChange" to -entry.qty,
                        "badStockBefore" to prevBad,
                        "badStockAfter" to nextBad,
                        "unitCostPrice" to entry.unitCostPrice,
                        "totalLossCost" to entry.totalLossCost,
                        "notes" to buildString {
                            append("$logLabel Bad Stock (${entry.sourceReturnNumber} / ${entry.sourceBranchName})")
                            if (cleanNotes.isNotBlank()) append(" - $cleanNotes")
                        },
                        "createdBy" to actor,
                        "createdAt" to now,
                        "_dk" to dispDateKey,
                        "isDeleted" to "FALSE"
                    )
                )
                entry.copy(
                    status = cleanAction,
                    dispositionNotes = cleanNotes,
                    resolvedBy = actor,
                    resolvedAt = now
                )
            }.await()
        } catch (t: Throwable) {
            throw mapFirestoreException(t)
        }
    }

    // ==================== FIRESTORE SYNC ====================

    suspend fun waitForPendingSync(isOnline: Boolean): SyncResult {
        if (!isOnline) {
            return SyncResult(
                syncedPendingWrites = false,
                message = "Sedang offline. Perubahan lokal akan otomatis disinkronkan saat online."
            )
        }
        return try {
            val completed = withTimeoutOrNull(10000L) {
                db.waitForPendingWrites().await()
                true
            } ?: false
            if (completed) {
                // Promote any locally queued PENDING_SYNC EOD records now that writes flushed
                val activeBid = activeBranchId()
                val pendingEods = localStore.getCachedStoreDays(activeBid)
                    .filter { it.isLocked && it.eodStatus.equals("PENDING_SYNC", ignoreCase = true) }
                pendingEods.forEach { day ->
                    runCatching { retrySyncStoreDay(day.id, isOnline = true) }
                }
                SyncResult(true, "Data Firestore tersinkronisasi.")
            } else {
                SyncResult(false, "Sinkronisasi berjalan di latar belakang.")
            }
        } catch (t: Throwable) {
            throw mapFirestoreException(t)
        }
    }

    private fun readCounterSeq(snap: DocumentSnapshot?): Long {
        if (snap == null || !snap.exists()) return 0L
        val d = snap.data ?: return 0L
        val raw = d["count"] ?: d["seq"] ?: d["value"] ?: d["current"]
        return when (raw) {
            is Number -> raw.toLong()
            is String -> raw.trim().toLongOrNull() ?: 0L
            else -> 0L
        }.coerceAtLeast(0L)
    }

    private fun generateMasterId(prefix: String): String {
        val ts = FormatUtils.nowJakartaTimestamp()
            .replace("-", "")
            .replace(":", "")
            .replace(" ", "")
        val rand = Random.nextInt(1000, 9999)
        return "$prefix-$ts$rand"
    }
}
