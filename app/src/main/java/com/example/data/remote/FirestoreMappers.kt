package com.example.data.remote

import com.example.data.model.Branch
import com.example.data.model.BranchReturn
import com.example.data.model.BranchReturnItem
import com.example.data.model.BranchStock
import com.example.data.model.Customer
import com.example.data.model.DcBadStockEntry
import com.example.data.model.DcBadStockLog
import com.example.data.model.DcMasterPo
import com.example.data.model.DcMasterPoItem
import com.example.data.model.Expense
import com.example.data.model.PriceCluster
import com.example.data.model.Product
import com.example.data.model.ProductUnitOption
import com.example.data.model.PurchaseOrder
import com.example.data.model.PurchaseOrderItem
import com.example.data.model.SafeDrop
import com.example.data.model.Shift
import com.example.data.model.StockLog
import com.example.data.model.StockTransfer
import com.example.data.model.StockTransferItem
import com.example.data.model.StoreDay
import com.example.data.model.StoreDayAuditEntry
import com.example.data.model.StoreSettings
import com.example.data.model.Supplier
import com.example.data.model.SupplierDebtPayment
import com.example.data.model.SupplierInvoice
import com.example.data.model.SupplierInvoiceItem
import com.example.data.model.SupplierReturn
import com.example.data.model.SupplierReturnItem
import com.example.data.model.Transaction
import com.example.data.model.TransactionItem
import com.example.data.model.User
import com.example.data.model.WholesaleTier
import com.example.util.FormatUtils
import com.google.firebase.firestore.DocumentSnapshot
import org.json.JSONArray
import org.json.JSONObject

class ApiException(
    override val message: String,
    val code: String? = null,
    val isNetworkError: Boolean = false
) : Exception(message)

object FirestoreMappers {

    fun Map<String, Any?>.str(key: String, default: String = ""): String {
        val v = this[key] ?: return default
        return v.toString()
    }

    fun Map<String, Any?>.dbl(key: String, default: Double = 0.0): Double {
        if (!containsKey(key) || this[key] == null) return default
        return FormatUtils.parseNumber(this[key])
    }

    fun Map<String, Any?>.intVal(key: String, default: Int = 0): Int {
        if (!containsKey(key) || this[key] == null) return default
        return FormatUtils.parseIntSafe(this[key])
    }

    fun Map<String, Any?>.flag(key: String, default: Boolean = false): Boolean {
        if (!containsKey(key) || this[key] == null) return default
        return when (val v = this[key]) {
            is Boolean -> v
            is String -> v.trim().equals("TRUE", ignoreCase = true) || v.trim() == "1"
            is Number -> v.toInt() != 0
            else -> default
        }
    }

    fun boolToFlag(value: Boolean): String = if (value) "TRUE" else "FALSE"

    fun DocumentSnapshot.isSoftDeleted(): Boolean {
        val data = data ?: return true
        return data.flag("isDeleted", false)
    }

    fun toBranch(doc: DocumentSnapshot): Branch {
        val d = doc.data ?: emptyMap()
        val id = d.str("id").ifBlank { doc.id }
        return Branch(
            id = id,
            code = d.str("code").ifBlank { id },
            name = d.str("name"),
            address = d.str("address"),
            phone = d.str("phone"),
            receiptFooter = d.str("receiptFooter", "Terima kasih atas kunjungan Anda!")
                .ifBlank { "Terima kasih atas kunjungan Anda!" },
            taxPercent = d.dbl("taxPercent", 0.0),
            clusterId = d.str("clusterId"),
            isHeadOffice = d.flag("isHeadOffice", false),
            cashToleranceAmount = d.dbl("cashToleranceAmount", 0.0),
            activeBusinessDate = d.str("activeBusinessDate"),
            isActive = d.flag("isActive", true),
            createdAt = d.str("createdAt"),
            updatedAt = d.str("updatedAt")
        )
    }

    fun toPriceCluster(doc: DocumentSnapshot): PriceCluster {
        val d = doc.data ?: emptyMap()
        val id = d.str("id").ifBlank { doc.id }
        return PriceCluster(
            id = id,
            name = d.str("name"),
            grossMarginPercent = d.dbl("grossMarginPercent", 0.0),
            roundingStep = d.intVal("roundingStep", 0).coerceAtLeast(0),
            description = d.str("description"),
            isActive = d.flag("isActive", true),
            createdAt = d.str("createdAt"),
            updatedAt = d.str("updatedAt")
        )
    }

    fun toBranchStock(doc: DocumentSnapshot): BranchStock {
        val d = doc.data ?: emptyMap()
        val id = d.str("id").ifBlank { doc.id }
        return BranchStock(
            id = id,
            branchId = d.str("branchId"),
            branchName = d.str("branchName"),
            productId = d.str("productId"),
            stock = d.intVal("stock", 0),
            minStock = d.intVal("minStock", 5).coerceAtLeast(0),
            displayMinCapacity = d.intVal("displayMinCapacity", 0).coerceAtLeast(0),
            maxStockCapacity = d.intVal("maxStockCapacity", 0).coerceAtLeast(0),
            pkmQty = d.intVal("pkmQty", 0).coerceAtLeast(0),
            inTransitQty = d.intVal("inTransitQty", 0).coerceAtLeast(0),
            leadTimeDays = d.intVal("leadTimeDays", 2).coerceAtLeast(1),
            safetyStockDays = d.intVal("safetyStockDays", 1).coerceAtLeast(0),
            shelfLifeDays = d.intVal("shelfLifeDays", 0).coerceAtLeast(0),
            pkmWindowDays = d.intVal("pkmWindowDays", 28).coerceIn(7, 90),
            minItemOrderQty = d.intVal("minItemOrderQty", 1).coerceAtLeast(1),
            skipBelowMinor = d.flag("skipBelowMinor", false),
            avgDailySales = d.dbl("avgDailySales", 0.0).coerceAtLeast(0.0),
            pkmUpdatedAt = d.str("pkmUpdatedAt"),
            reservedQty = d.intVal("reservedQty", 0).coerceAtLeast(0),
            badStockQty = d.intVal("badStockQty", 0).coerceAtLeast(0),
            isActiveAtBranch = d.flag("isActiveAtBranch", true),
            updatedAt = d.str("updatedAt")
        )
    }

    fun toUser(doc: DocumentSnapshot): User {
        val d = doc.data ?: emptyMap()
        val id = d.str("id").ifBlank { doc.id }
        return User(
            id = id,
            username = d.str("username").ifBlank { doc.id },
            fullName = d.str("fullName").ifBlank { d.str("name") },
            role = d.str("role", "kasir").lowercase().ifBlank { "kasir" },
            branchId = d.str("branchId"),
            branchName = d.str("branchName"),
            isActive = d.flag("isActive", true)
        )
    }

    fun toStoreSettings(
        doc: DocumentSnapshot?,
        fallbackRedeemPointValue: Double = 100.0
    ): StoreSettings {
        val d = doc?.data ?: emptyMap()
        val parsedRedeem = d.dbl("redeemPointValue", 0.0)
        val resolvedRedeem = if (parsedRedeem > 0.0) {
            parsedRedeem
        } else {
            fallbackRedeemPointValue.takeIf { it > 0.0 } ?: 100.0
        }
        val ptsPerAmt = d.dbl("pointsPerAmount", 10000.0).let {
            if (it <= 0.0) 10000.0 else it
        }
        return StoreSettings(
            storeName = d.str("storeName", "KasirPro POS").ifBlank { "KasirPro POS" },
            storeAddress = d.str("storeAddress"),
            storePhone = d.str("storePhone"),
            receiptFooter = d.str("receiptFooter", "Terima kasih atas kunjungan Anda!")
                .ifBlank { "Terima kasih atas kunjungan Anda!" },
            taxPercent = d.dbl("taxPercent", 0.0),
            pointsPerAmount = ptsPerAmt,
            redeemPointValue = resolvedRedeem
        )
    }

    fun encodeAdditionalUnitsToJson(units: List<ProductUnitOption>): String {
        val arr = JSONArray()
        units.filter { it.unitName.isNotBlank() && it.conversionFactor >= 2 }.forEach { u ->
            arr.put(JSONObject().apply {
                put("unitName", u.unitName.trim())
                put("conversionFactor", u.conversionFactor)
                put("sellPrice", u.sellPrice)
                put("barcode", u.barcode.trim())
            })
        }
        return arr.toString()
    }

    fun parseAdditionalUnitsFromMap(d: Map<String, Any?>): List<ProductUnitOption> {
        val rawJson = d.str("additionalUnitsJson").trim()
        if (rawJson.startsWith("[")) {
            return try {
                val arr = JSONArray(rawJson)
                buildList {
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val name = obj.optString("unitName", "").trim()
                        val factor = FormatUtils.parseIntSafe(obj.opt("conversionFactor")).coerceAtLeast(1)
                        val price = FormatUtils.parseNumber(obj.opt("sellPrice"))
                        val barcode = obj.optString("barcode", "").trim()
                        if (name.isNotBlank() && factor >= 2) {
                            add(
                                ProductUnitOption(
                                    unitName = name,
                                    conversionFactor = factor,
                                    sellPrice = price,
                                    barcode = barcode
                                )
                            )
                        }
                    }
                }
            } catch (_: Throwable) {
                emptyList()
            }
        }
        return emptyList()
    }

    fun encodeWholesaleTiersToJson(tiers: List<WholesaleTier>): String {
        val arr = JSONArray()
        tiers.filter { it.minQty >= 2 && it.unitPrice > 0.0 }
            .sortedBy { it.minQty }
            .forEach { t ->
                arr.put(JSONObject().apply {
                    put("minQty", t.minQty)
                    put("unitPrice", t.unitPrice)
                })
            }
        return arr.toString()
    }

    fun parseWholesaleTiersFromMap(d: Map<String, Any?>): List<WholesaleTier> {
        val rawJson = d.str("wholesaleTiersJson").trim()
        if (rawJson.startsWith("[")) {
            return try {
                val arr = JSONArray(rawJson)
                buildList {
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val minQty = FormatUtils.parseIntSafe(obj.opt("minQty"))
                        val unitPrice = FormatUtils.parseNumber(obj.opt("unitPrice"))
                        if (minQty >= 2 && unitPrice > 0.0) {
                            add(WholesaleTier(minQty = minQty, unitPrice = unitPrice))
                        }
                    }
                }.sortedBy { it.minQty }
            } catch (_: Throwable) {
                emptyList()
            }
        }
        return emptyList()
    }

    fun toProduct(doc: DocumentSnapshot): Product {
        val d = doc.data ?: emptyMap()
        val masterSell = d.dbl("sellPrice", 0.0)
        val masterUnits = parseAdditionalUnitsFromMap(d)
        val masterTiers = parseWholesaleTiersFromMap(d)
        return Product(
            id = d.str("id").ifBlank { doc.id },
            clientId = d.str("clientId").takeIf { it.isNotBlank() },
            sku = d.str("sku"),
            name = d.str("name"),
            category = d.str("category"),
            costPrice = d.dbl("costPrice", 0.0),
            sellPrice = masterSell,
            stock = d.intVal("stock", 0),
            minStock = d.intVal("minStock", 5),
            unit = d.str("unit", "pcs").ifBlank { "pcs" },
            isActive = d.flag("isActive", true),
            additionalUnits = masterUnits,
            wholesaleTiers = masterTiers,
            masterSellPrice = masterSell,
            masterAdditionalUnits = masterUnits,
            masterWholesaleTiers = masterTiers,
            isBkl = d.flag("isBkl", false),
            minorQty = d.intVal("minorQty", 1).coerceAtLeast(1),
            displayMinCapacity = d.intVal("displayMinCapacity", 0).coerceAtLeast(0),
            maxStockCapacity = d.intVal("maxStockCapacity", 0).coerceAtLeast(0),
            leadTimeDays = d.intVal("leadTimeDays", 2).coerceAtLeast(1),
            safetyStockDays = d.intVal("safetyStockDays", 1).coerceAtLeast(0),
            shelfLifeDays = d.intVal("shelfLifeDays", 0).coerceAtLeast(0),
            pkmWindowDays = d.intVal("pkmWindowDays", 28).coerceIn(7, 90),
            minItemOrderQty = d.intVal("minItemOrderQty", 1).coerceAtLeast(1),
            skipBelowMinor = d.flag("skipBelowMinor", false)
        )
    }

    fun toStockLog(doc: DocumentSnapshot): StockLog {
        val d = doc.data ?: emptyMap()
        return StockLog(
            id = d.str("id").ifBlank { doc.id },
            branchId = d.str("branchId"),
            branchName = d.str("branchName"),
            businessDate = d.str("businessDate"),
            productId = d.str("productId"),
            productName = d.str("productName"),
            sku = d.str("sku"),
            type = d.str("type"),
            qtyChange = d.intVal("qtyChange", 0),
            stockBefore = d.intVal("stockBefore", 0),
            stockAfter = d.intVal("stockAfter", 0),
            notes = d.str("notes"),
            createdBy = d.str("createdBy"),
            createdAt = d.str("createdAt")
        )
    }

    fun toCustomer(doc: DocumentSnapshot): Customer {
        val d = doc.data ?: emptyMap()
        val parsedPoints = when {
            d.containsKey("points") && d["points"] != null -> d.intVal("points", 0)
            d.containsKey("loyaltyPoints") && d["loyaltyPoints"] != null -> d.intVal("loyaltyPoints", 0)
            else -> d.intVal("poin", 0)
        }
        return Customer(
            id = d.str("id").ifBlank { doc.id },
            clientId = d.str("clientId").takeIf { it.isNotBlank() },
            name = d.str("name"),
            phone = d.str("phone"),
            notes = d.str("notes"),
            totalSpent = d.dbl("totalSpent", 0.0),
            loyaltyPoints = parsedPoints,
            transactionCount = d.intVal("transactionCount", 0),
            registeredBranchId = d.str("registeredBranchId"),
            registeredBranchName = d.str("registeredBranchName")
        )
    }

    fun toShift(doc: DocumentSnapshot): Shift {
        val d = doc.data ?: emptyMap()
        return Shift(
            id = d.str("id").ifBlank { doc.id },
            clientId = d.str("clientId").takeIf { it.isNotBlank() },
            branchId = d.str("branchId"),
            branchName = d.str("branchName"),
            businessDate = d.str("businessDate"),
            userId = d.str("userId").ifBlank { d.str("cashierUsername") },
            cashierName = d.str("cashierName")
                .ifBlank { d.str("cashierUsername") }
                .ifBlank { d.str("fullName") },
            status = d.str("status", "OPEN").uppercase().ifBlank { "OPEN" },
            openingCash = d.dbl("openingCash", 0.0),
            expectedCash = d.dbl("expectedCash", 0.0),
            actualCash = d.dbl("actualCash", 0.0),
            cashDifference = d.dbl("cashDifference", 0.0),
            totalSales = d.dbl("totalSales", 0.0),
            cashSales = d.dbl("cashSales", 0.0),
            nonCashSales = d.dbl("nonCashSales", 0.0),
            transactionCount = d.intVal("transactionCount", 0),
            openedAt = d.str("openedAt"),
            closedAt = d.str("closedAt"),
            notes = d.str("notes")
        )
    }

    fun parseItemsFromMap(d: Map<String, Any?>): List<TransactionItem> {
        val rawItemsList = d["items"] as? List<*>
        if (!rawItemsList.isNullOrEmpty()) {
            return rawItemsList.mapNotNull { entry ->
                val map = entry as? Map<*, *> ?: return@mapNotNull null
                val qty = FormatUtils.parseIntSafe(map["qty"]).let { if (it <= 0) 1 else it }
                val factor = FormatUtils.parseIntSafe(map["conversionFactor"]).coerceAtLeast(1)
                val baseQty = FormatUtils.parseIntSafe(map["baseQty"]).let { if (it > 0) it else qty * factor }
                val price = FormatUtils.parseNumber(map["price"] ?: map["sellPrice"])
                val sub = FormatUtils.parseNumber(map["subtotal"]).let { if (it > 0.0) it else price * qty }
                TransactionItem(
                    productId = map["productId"]?.toString().orEmpty(),
                    sku = map["sku"]?.toString().orEmpty(),
                    productName = (map["productName"] ?: map["name"])?.toString().orEmpty(),
                    unit = map["unit"]?.toString().orEmpty().ifBlank { "pcs" },
                    qty = qty,
                    price = price,
                    costPrice = FormatUtils.parseNumber(map["costPrice"]),
                    subtotal = sub,
                    conversionFactor = factor,
                    baseQty = baseQty
                )
            }
        }
        val itemsJson = d.str("itemsJson").trim()
        if (!itemsJson.startsWith("[")) return emptyList()
        return try {
            val arr = JSONArray(itemsJson)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val qty = FormatUtils.parseIntSafe(obj.opt("qty")).let { if (it <= 0) 1 else it }
                    val factor = FormatUtils.parseIntSafe(obj.opt("conversionFactor")).coerceAtLeast(1)
                    val baseQty = FormatUtils.parseIntSafe(obj.opt("baseQty")).let { if (it > 0) it else qty * factor }
                    val price = FormatUtils.parseNumber(
                        if (obj.has("price") && !obj.isNull("price")) obj.opt("price") else obj.opt("sellPrice")
                    )
                    val sub = FormatUtils.parseNumber(obj.opt("subtotal")).let { if (it > 0.0) it else price * qty }
                    add(
                        TransactionItem(
                            productId = obj.optString("productId", ""),
                            sku = obj.optString("sku", ""),
                            productName = obj.optString("productName", obj.optString("name", "")),
                            unit = obj.optString("unit", "pcs").ifBlank { "pcs" },
                            qty = qty,
                            price = price,
                            costPrice = FormatUtils.parseNumber(obj.opt("costPrice")),
                            subtotal = sub,
                            conversionFactor = factor,
                            baseQty = baseQty
                        )
                    )
                }
            }
        } catch (_: Throwable) {
            emptyList()
        }
    }

    fun encodeItemsToJson(items: List<TransactionItem>): String {
        val arr = JSONArray()
        items.forEach { it ->
            arr.put(JSONObject().apply {
                put("productId", it.productId)
                put("sku", it.sku)
                put("name", it.productName)
                put("productName", it.productName)
                put("unit", it.unit)
                put("qty", it.qty)
                put("conversionFactor", it.resolvedConversionFactor)
                put("baseQty", it.resolvedBaseQty)
                put("costPrice", it.costPrice)
                put("sellPrice", it.price)
                put("price", it.price)
                put("subtotal", it.subtotal)
            })
        }
        return arr.toString()
    }

    fun toTransaction(doc: DocumentSnapshot): Transaction {
        val d = doc.data ?: emptyMap()
        val id = d.str("id").ifBlank { doc.id }
        val parsedItems = parseItemsFromMap(d)

        val hasSnapFlag = d.str("hasPointSnapshot").trim()
        val rawBefore = when {
            d.containsKey("customerPointsBefore") && d["customerPointsBefore"] != null -> d.intVal("customerPointsBefore", 0)
            d.containsKey("pointsBefore") && d["pointsBefore"] != null -> d.intVal("pointsBefore", 0)
            else -> null
        }
        val rawRedeemed = when {
            d.containsKey("customerPointsRedeemed") && d["customerPointsRedeemed"] != null -> d.intVal("customerPointsRedeemed", 0)
            d.containsKey("pointsRedeemed") && d["pointsRedeemed"] != null -> d.intVal("pointsRedeemed", 0)
            d.containsKey("redeemPoints") && d["redeemPoints"] != null -> d.intVal("redeemPoints", 0)
            else -> null
        }
        val rawEarned = when {
            d.containsKey("customerPointsEarned") && d["customerPointsEarned"] != null -> d.intVal("customerPointsEarned", 0)
            d.containsKey("pointsEarned") && d["pointsEarned"] != null -> d.intVal("pointsEarned", 0)
            else -> null
        }
        val rawAfter = when {
            d.containsKey("customerPointsAfter") && d["customerPointsAfter"] != null -> d.intVal("customerPointsAfter", 0)
            d.containsKey("pointsAfter") && d["pointsAfter"] != null -> d.intVal("pointsAfter", 0)
            else -> null
        }

        val hasSnapshotData = when {
            hasSnapFlag.equals("FALSE", ignoreCase = true) -> false
            hasSnapFlag.equals("TRUE", ignoreCase = true) -> true
            else -> (rawBefore != null || rawRedeemed != null || rawEarned != null || rawAfter != null) &&
                !((rawBefore ?: 0) == 0 && (rawRedeemed ?: 0) == 0 && (rawEarned ?: 0) == 0 && (rawAfter ?: 0) == 0 && d.containsKey("hasPointSnapshot"))
        }

        val redeemDiscount = d.dbl("redeemDiscountAmount", 0.0).coerceAtLeast(0.0)
        val rawDiscount = d.dbl("discountAmount", 0.0).coerceAtLeast(0.0)
        val manualDiscount = if (d.containsKey("manualDiscountAmount") && d["manualDiscountAmount"] != null) {
            d.dbl("manualDiscountAmount", 0.0).coerceAtLeast(0.0)
        } else {
            (rawDiscount - redeemDiscount).coerceAtLeast(0.0)
        }

        return Transaction(
            id = id,
            clientId = d.str("clientId").takeIf { it.isNotBlank() },
            branchId = d.str("branchId"),
            branchName = d.str("branchName"),
            businessDate = d.str("businessDate"),
            invoiceNumber = d.str("invoiceNumber").ifBlank { id },
            shiftId = d.str("shiftId"),
            cashierId = d.str("cashierId"),
            cashierName = d.str("cashierName").ifBlank { d.str("cashierUsername") },
            customerId = d.str("customerId"),
            customerName = d.str("customerName"),
            items = parsedItems,
            subtotal = d.dbl("subtotal", 0.0),
            discountAmount = manualDiscount,
            taxAmount = d.dbl("taxAmount", 0.0),
            grandTotal = d.dbl("grandTotal", 0.0),
            paymentMethod = d.str("paymentMethod", "TUNAI").uppercase().ifBlank { "TUNAI" },
            amountPaid = d.dbl("amountPaid", 0.0),
            changeAmount = d.dbl("changeAmount", 0.0),
            status = d.str("status", "COMPLETED").uppercase().ifBlank { "COMPLETED" },
            voidReason = d.str("voidReason"),
            notes = d.str("notes"),
            createdAt = d.str("createdAt"),
            isPendingSync = doc.metadata.hasPendingWrites(),
            customerPointsBefore = if (hasSnapshotData) rawBefore else null,
            customerPointsRedeemed = if (hasSnapshotData) rawRedeemed else null,
            redeemDiscountAmount = redeemDiscount,
            customerPointsEarned = if (hasSnapshotData) rawEarned else null,
            customerPointsAfter = if (hasSnapshotData) rawAfter else null
        )
    }

    fun toExpense(doc: DocumentSnapshot): Expense {
        val d = doc.data ?: emptyMap()
        return Expense(
            id = d.str("id").ifBlank { doc.id },
            clientId = d.str("clientId").takeIf { it.isNotBlank() },
            branchId = d.str("branchId"),
            branchName = d.str("branchName"),
            businessDate = d.str("businessDate"),
            expenseDate = d.str("expenseDate"),
            category = d.str("category"),
            description = d.str("description"),
            amount = d.dbl("amount", 0.0),
            createdBy = d.str("createdBy"),
            createdAt = d.str("createdAt"),
            isPendingSync = doc.metadata.hasPendingWrites()
        )
    }

    fun toSupplier(doc: DocumentSnapshot): Supplier {
        val d = doc.data ?: emptyMap()
        val rawIds = d["productIds"] as? List<*>
        val productIds = rawIds
            ?.mapNotNull { it?.toString()?.trim()?.takeIf { s -> s.isNotBlank() } }
            ?.distinct()
            ?: emptyList()
        return Supplier(
            id = d.str("id").ifBlank { doc.id },
            clientId = d.str("clientId").takeIf { it.isNotBlank() },
            name = d.str("name"),
            phone = d.str("phone"),
            address = d.str("address"),
            notes = d.str("notes"),
            productIds = productIds,
            minOrderAmount = d.dbl("minOrderAmount", 0.0).coerceAtLeast(0.0),
            minOrderQty = d.intVal("minOrderQty", 0).coerceAtLeast(0),
            leadTimeDays = d.intVal("leadTimeDays", 2).coerceAtLeast(1),
            isActive = d.flag("isActive", true),
            createdAt = d.str("createdAt"),
            updatedAt = d.str("updatedAt")
        )
    }

    fun encodeSupplierInvoiceItemsToJson(items: List<SupplierInvoiceItem>): String {
        val arr = JSONArray()
        items.forEach { item ->
            arr.put(JSONObject().apply {
                put("productId", item.productId)
                put("sku", item.sku)
                put("productName", item.productName)
                put("unit", item.unit)
                put("qty", item.qty)
                put("conversionFactor", item.resolvedConversionFactor)
                put("baseQty", item.resolvedBaseQty)
                put("costPrice", item.costPrice)
                put("previousCostPrice", item.previousCostPrice)
                put("subtotal", item.subtotal)
            })
        }
        return arr.toString()
    }

    fun parseSupplierInvoiceItemsFromMap(d: Map<String, Any?>): List<SupplierInvoiceItem> {
        val rawJson = d.str("itemsJson").trim()
        if (!rawJson.startsWith("[")) return emptyList()
        return try {
            val arr = JSONArray(rawJson)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val qty = FormatUtils.parseIntSafe(obj.opt("qty")).coerceAtLeast(0)
                    val factor = FormatUtils.parseIntSafe(obj.opt("conversionFactor")).coerceAtLeast(1)
                    val baseQty = FormatUtils.parseIntSafe(obj.opt("baseQty")).let { if (it > 0) it else qty * factor }
                    val costPrice = FormatUtils.parseNumber(obj.opt("costPrice"))
                    val prevCost = FormatUtils.parseNumber(obj.opt("previousCostPrice"))
                    val sub = FormatUtils.parseNumber(obj.opt("subtotal")).let {
                        if (it > 0.0) it else costPrice * qty
                    }
                    add(
                        SupplierInvoiceItem(
                            productId = obj.optString("productId", ""),
                            sku = obj.optString("sku", ""),
                            productName = obj.optString("productName", ""),
                            unit = obj.optString("unit", "pcs").ifBlank { "pcs" },
                            qty = qty,
                            costPrice = costPrice,
                            previousCostPrice = prevCost,
                            subtotal = sub,
                            conversionFactor = factor,
                            baseQty = baseQty
                        )
                    )
                }
            }
        } catch (_: Throwable) {
            emptyList()
        }
    }

    fun toSupplierInvoice(doc: DocumentSnapshot): SupplierInvoice {
        val d = doc.data ?: emptyMap()
        val parsedItems = parseSupplierInvoiceItemsFromMap(d)
        val totalAmount = d.dbl("totalAmount", parsedItems.sumOf { it.subtotal })
        val hasStatus = d.containsKey("paymentStatus") && d["paymentStatus"] != null
        val paymentStatus = if (hasStatus) {
            d.str("paymentStatus", "PAID").uppercase().ifBlank { "PAID" }
        } else {
            "PAID"
        }
        val paidAmount = if (d.containsKey("paidAmount") && d["paidAmount"] != null) {
            d.dbl("paidAmount", 0.0).coerceAtLeast(0.0)
        } else {
            if (paymentStatus == "PAID") totalAmount else 0.0
        }
        val remainingDebt = if (d.containsKey("remainingDebt") && d["remainingDebt"] != null) {
            d.dbl("remainingDebt", 0.0).coerceAtLeast(0.0)
        } else {
            if (paymentStatus == "PAID") 0.0 else (totalAmount - paidAmount).coerceAtLeast(0.0)
        }
        return SupplierInvoice(
            id = d.str("id").ifBlank { doc.id },
            clientId = d.str("clientId").takeIf { it.isNotBlank() },
            invoiceNumber = d.str("invoiceNumber").ifBlank { doc.id },
            invoiceDate = d.str("invoiceDate"),
            supplierId = d.str("supplierId"),
            supplierName = d.str("supplierName"),
            items = parsedItems,
            totalAmount = totalAmount,
            totalQty = d.intVal("totalQty", parsedItems.sumOf { it.qty }),
            recordAsExpense = d.flag("recordAsExpense", false),
            expenseId = d.str("expenseId"),
            paymentStatus = paymentStatus,
            paidAmount = paidAmount,
            remainingDebt = remainingDebt,
            dueDate = d.str("dueDate"),
            notes = d.str("notes"),
            branchId = d.str("branchId"),
            branchName = d.str("branchName"),
            isBklInvoice = d.flag("isBklInvoice", false),
            createdBy = d.str("createdBy"),
            createdAt = d.str("createdAt")
        )
    }

    fun toSupplierDebtPayment(doc: DocumentSnapshot): SupplierDebtPayment {
        val d = doc.data ?: emptyMap()
        return SupplierDebtPayment(
            id = d.str("id").ifBlank { doc.id },
            clientId = d.str("clientId").takeIf { it.isNotBlank() },
            paymentNumber = d.str("paymentNumber").ifBlank { doc.id },
            paymentDate = d.str("paymentDate"),
            supplierId = d.str("supplierId"),
            supplierName = d.str("supplierName"),
            invoiceId = d.str("invoiceId"),
            invoiceNumber = d.str("invoiceNumber"),
            amount = d.dbl("amount", 0.0),
            paymentMethod = d.str("paymentMethod", "TUNAI").uppercase().ifBlank { "TUNAI" },
            recordAsExpense = d.flag("recordAsExpense", true),
            expenseId = d.str("expenseId"),
            notes = d.str("notes"),
            createdBy = d.str("createdBy"),
            createdAt = d.str("createdAt")
        )
    }

    fun encodeSupplierReturnItemsToJson(items: List<SupplierReturnItem>): String {
        val arr = JSONArray()
        items.forEach { item ->
            arr.put(JSONObject().apply {
                put("productId", item.productId)
                put("sku", item.sku)
                put("productName", item.productName)
                put("unit", item.unit)
                put("qty", item.qty)
                put("conversionFactor", item.resolvedConversionFactor)
                put("baseQty", item.resolvedBaseQty)
                put("costPrice", item.costPrice)
                put("subtotal", item.subtotal)
            })
        }
        return arr.toString()
    }

    fun parseSupplierReturnItemsFromMap(d: Map<String, Any?>): List<SupplierReturnItem> {
        val rawJson = d.str("itemsJson").trim()
        if (!rawJson.startsWith("[")) return emptyList()
        return try {
            val arr = JSONArray(rawJson)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val qty = FormatUtils.parseIntSafe(obj.opt("qty")).coerceAtLeast(0)
                    val factor = FormatUtils.parseIntSafe(obj.opt("conversionFactor")).coerceAtLeast(1)
                    val baseQty = FormatUtils.parseIntSafe(obj.opt("baseQty")).let { if (it > 0) it else qty * factor }
                    val costPrice = FormatUtils.parseNumber(obj.opt("costPrice"))
                    val sub = FormatUtils.parseNumber(obj.opt("subtotal")).let {
                        if (it > 0.0) it else costPrice * qty
                    }
                    add(
                        SupplierReturnItem(
                            productId = obj.optString("productId", ""),
                            sku = obj.optString("sku", ""),
                            productName = obj.optString("productName", ""),
                            unit = obj.optString("unit", "pcs").ifBlank { "pcs" },
                            qty = qty,
                            costPrice = costPrice,
                            subtotal = sub,
                            conversionFactor = factor,
                            baseQty = baseQty
                        )
                    )
                }
            }
        } catch (_: Throwable) {
            emptyList()
        }
    }

    fun toSupplierReturn(doc: DocumentSnapshot): SupplierReturn {
        val d = doc.data ?: emptyMap()
        val parsedItems = parseSupplierReturnItemsFromMap(d)
        val recordRefund = d.flag("recordAsExpenseRefund", false)
        val defaultSettlement = if (recordRefund) "CASH_REFUND" else "STOCK_ONLY"
        return SupplierReturn(
            id = d.str("id").ifBlank { doc.id },
            clientId = d.str("clientId").takeIf { it.isNotBlank() },
            returnNumber = d.str("returnNumber").ifBlank { doc.id },
            returnDate = d.str("returnDate"),
            supplierId = d.str("supplierId"),
            supplierName = d.str("supplierName"),
            invoiceId = d.str("invoiceId"),
            invoiceNumber = d.str("invoiceNumber"),
            items = parsedItems,
            totalAmount = d.dbl("totalAmount", parsedItems.sumOf { it.subtotal }),
            totalQty = d.intVal("totalQty", parsedItems.sumOf { it.qty }),
            reason = d.str("reason"),
            notes = d.str("notes"),
            recordAsExpenseRefund = recordRefund,
            settlementType = d.str("settlementType", defaultSettlement).ifBlank { defaultSettlement },
            debtDeductionAmount = d.dbl("debtDeductionAmount", 0.0),
            expenseId = d.str("expenseId"),
            createdBy = d.str("createdBy"),
            createdAt = d.str("createdAt")
        )
    }

    fun encodeAuditTrailToJson(entries: List<StoreDayAuditEntry>): String {
        val arr = JSONArray()
        entries.forEach { entry ->
            arr.put(JSONObject().apply {
                put("timestamp", entry.timestamp)
                put("actor", entry.actor)
                put("action", entry.action)
                put("notes", entry.notes)
            })
        }
        return arr.toString()
    }

    fun parseAuditTrailFromMap(d: Map<String, Any?>): List<StoreDayAuditEntry> {
        val rawJson = d.str("auditTrailJson").trim()
        if (!rawJson.startsWith("[")) return emptyList()
        return try {
            val arr = JSONArray(rawJson)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    add(
                        StoreDayAuditEntry(
                            timestamp = obj.optString("timestamp", ""),
                            actor = obj.optString("actor", ""),
                            action = obj.optString("action", ""),
                            notes = obj.optString("notes", "")
                        )
                    )
                }
            }
        } catch (_: Throwable) {
            emptyList()
        }
    }

    fun toStoreDay(doc: DocumentSnapshot): StoreDay {
        val d = doc.data ?: emptyMap()
        return StoreDay(
            id = d.str("id").ifBlank { doc.id },
            branchId = d.str("branchId"),
            branchName = d.str("branchName"),
            businessDate = d.str("businessDate"),
            sodStatus = d.str("sodStatus", "OPEN").uppercase().ifBlank { "OPEN" },
            eodStatus = d.str("eodStatus", "NOT_STARTED").uppercase().ifBlank { "NOT_STARTED" },
            openedBy = d.str("openedBy"),
            openedAt = d.str("openedAt"),
            openingSafeCash = d.dbl("openingSafeCash", 0.0),
            deviceChecked = d.flag("deviceChecked", false),
            stockValidated = d.flag("stockValidated", false),
            syncMode = d.str("syncMode", "ONLINE").uppercase().ifBlank { "ONLINE" },
            overrideReason = d.str("overrideReason"),
            briefingNotes = d.str("briefingNotes"),
            activeSkuCount = d.intVal("activeSkuCount", 0),
            lowStockSkuCount = d.intVal("lowStockSkuCount", 0),
            inTransitSkuCount = d.intVal("inTransitSkuCount", 0),
            closedBy = d.str("closedBy"),
            closedAt = d.str("closedAt"),
            totalTxCount = d.intVal("totalTxCount", 0),
            voidTxCount = d.intVal("voidTxCount", 0),
            voidTxAmount = d.dbl("voidTxAmount", 0.0),
            grossSales = d.dbl("grossSales", 0.0),
            totalDiscount = d.dbl("totalDiscount", 0.0),
            totalRedeemDiscount = d.dbl("totalRedeemDiscount", 0.0),
            totalTax = d.dbl("totalTax", 0.0),
            netSales = d.dbl("netSales", 0.0),
            totalCost = d.dbl("totalCost", 0.0),
            grossProfit = d.dbl("grossProfit", 0.0),
            cashSales = d.dbl("cashSales", 0.0),
            qrisSales = d.dbl("qrisSales", 0.0),
            transferSales = d.dbl("transferSales", 0.0),
            debitSales = d.dbl("debitSales", 0.0),
            nonCashSales = d.dbl("nonCashSales", 0.0),
            totalShiftOpeningCash = d.dbl("totalShiftOpeningCash", 0.0),
            safeDropsTotal = d.dbl("safeDropsTotal", 0.0),
            cashExpensesTotal = d.dbl("cashExpensesTotal", 0.0),
            stockMutationCount = d.intVal("stockMutationCount", 0),
            expectedCash = d.dbl("expectedCash", 0.0),
            actualCash = d.dbl("actualCash", 0.0),
            cashVariance = d.dbl("cashVariance", 0.0),
            cashToleranceAmount = d.dbl("cashToleranceAmount", 0.0),
            varianceReason = d.str("varianceReason"),
            varianceApproved = d.flag("varianceApproved", false),
            varianceApprovedBy = d.str("varianceApprovedBy"),
            actualQrisSettlement = d.dbl("actualQrisSettlement", 0.0),
            actualTransferSettlement = d.dbl("actualTransferSettlement", 0.0),
            actualDebitSettlement = d.dbl("actualDebitSettlement", 0.0),
            nonCashVariance = d.dbl("nonCashVariance", 0.0),
            isLocked = d.flag("isLocked", false),
            unlockedBy = d.str("unlockedBy"),
            unlockedAt = d.str("unlockedAt"),
            unlockReason = d.str("unlockReason"),
            notes = d.str("notes"),
            autoPoId = d.str("autoPoId"),
            autoPoNumber = d.str("autoPoNumber"),
            autoPoItemCount = d.intVal("autoPoItemCount", 0),
            auditTrail = parseAuditTrailFromMap(d),
            isPendingSync = doc.metadata.hasPendingWrites(),
            updatedAt = d.str("updatedAt")
        )
    }

    fun toSafeDrop(doc: DocumentSnapshot): SafeDrop {
        val d = doc.data ?: emptyMap()
        return SafeDrop(
            id = d.str("id").ifBlank { doc.id },
            clientId = d.str("clientId").takeIf { it.isNotBlank() },
            branchId = d.str("branchId"),
            branchName = d.str("branchName"),
            businessDate = d.str("businessDate"),
            storeDayId = d.str("storeDayId"),
            type = d.str("type", "SAFE_DROP").uppercase().ifBlank { "SAFE_DROP" },
            amount = d.dbl("amount", 0.0),
            referenceNo = d.str("referenceNo"),
            notes = d.str("notes"),
            createdBy = d.str("createdBy"),
            createdAt = d.str("createdAt"),
            isPendingSync = doc.metadata.hasPendingWrites()
        )
    }

    fun encodeStockTransferItemsToJson(items: List<StockTransferItem>): String {
        val arr = JSONArray()
        items.forEach { item ->
            arr.put(JSONObject().apply {
                put("productId", item.productId)
                put("sku", item.sku)
                put("productName", item.productName)
                put("unit", item.unit)
                put("qty", item.qty)
                put("costPrice", item.costPrice)
                put("subtotal", item.subtotal)
            })
        }
        return arr.toString()
    }

    fun parseStockTransferItemsFromMap(d: Map<String, Any?>): List<StockTransferItem> {
        val rawJson = d.str("itemsJson").trim()
        if (!rawJson.startsWith("[")) return emptyList()
        return try {
            val arr = JSONArray(rawJson)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val qty = FormatUtils.parseIntSafe(obj.opt("qty")).coerceAtLeast(0)
                    val cost = FormatUtils.parseNumber(obj.opt("costPrice"))
                    val sub = FormatUtils.parseNumber(obj.opt("subtotal")).let { if (it > 0.0) it else cost * qty }
                    add(
                        StockTransferItem(
                            productId = obj.optString("productId", ""),
                            sku = obj.optString("sku", ""),
                            productName = obj.optString("productName", ""),
                            unit = obj.optString("unit", "pcs").ifBlank { "pcs" },
                            qty = qty,
                            costPrice = cost,
                            subtotal = sub
                        )
                    )
                }
            }
        } catch (_: Throwable) {
            emptyList()
        }
    }

    fun toStockTransfer(doc: DocumentSnapshot): StockTransfer {
        val d = doc.data ?: emptyMap()
        val parsedItems = parseStockTransferItemsFromMap(d)
        return StockTransfer(
            id = d.str("id").ifBlank { doc.id },
            transferNumber = d.str("transferNumber").ifBlank { doc.id },
            transferDate = d.str("transferDate"),
            sourceBranchId = d.str("sourceBranchId"),
            sourceBranchName = d.str("sourceBranchName"),
            targetBranchId = d.str("targetBranchId"),
            targetBranchName = d.str("targetBranchName"),
            status = d.str("status", "IN_TRANSIT").uppercase().ifBlank { "IN_TRANSIT" },
            items = parsedItems,
            totalQty = d.intVal("totalQty", parsedItems.sumOf { it.qty }),
            totalValue = d.dbl("totalValue", parsedItems.sumOf { it.subtotal }),
            notes = d.str("notes"),
            dispatchedBy = d.str("dispatchedBy"),
            dispatchedAt = d.str("dispatchedAt"),
            receivedBy = d.str("receivedBy"),
            receivedAt = d.str("receivedAt"),
            cancelledBy = d.str("cancelledBy"),
            cancelledAt = d.str("cancelledAt"),
            cancelReason = d.str("cancelReason"),
            transferMode = d.str("transferMode", "LEGACY").uppercase().ifBlank { "LEGACY" },
            transferType = d.str("transferType", "STANDARD").uppercase().ifBlank { "STANDARD" },
            sourcePoId = d.str("sourcePoId"),
            sourcePoNumber = d.str("sourcePoNumber"),
            receiptTimestampMillis = (d["receiptTimestampMillis"] as? Number)?.toLong()
                ?: d.str("receiptTimestampMillis").toLongOrNull()
                ?: FormatUtils.parseTimestampMillis(d.str("receivedAt")).coerceAtLeast(0L),
            updatedAt = d.str("updatedAt"),
            isPendingSync = doc.metadata.hasPendingWrites()
        )
    }

    fun encodePurchaseOrderItemsToJson(items: List<PurchaseOrderItem>): String {
        val arr = JSONArray()
        items.forEach { item ->
            arr.put(JSONObject().apply {
                put("productId", item.productId)
                put("sku", item.sku)
                put("productName", item.productName)
                put("unit", item.unit)
                put("supplierId", item.supplierId)
                put("supplierName", item.supplierName)
                put("pkmQty", item.pkmQty)
                put("currentStock", item.currentStock)
                put("inTransitQty", item.inTransitQty)
                put("needQty", item.needQty)
                put("minorQty", item.minorQty)
                put("minItemOrderQty", item.minItemOrderQty)
                put("suggestedQty", item.suggestedQty)
                put("orderedQty", item.orderedQty)
                put("receivedQty", item.receivedQty)
                put("unitCostPrice", item.unitCostPrice)
                put("estimatedSubtotal", item.estimatedSubtotal)
                put("isBkl", item.isBkl)
                put("isSkippedBelowMinor", item.isSkippedBelowMinor)
                put("skipReason", item.skipReason)
            })
        }
        return arr.toString()
    }

    fun parsePurchaseOrderItemsFromJson(rawJson: String): List<PurchaseOrderItem> {
        val clean = rawJson.trim()
        if (!clean.startsWith("[")) return emptyList()
        return try {
            val arr = JSONArray(clean)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val orderedQty = FormatUtils.parseIntSafe(obj.opt("orderedQty")).coerceAtLeast(0)
                    val unitCost = FormatUtils.parseNumber(obj.opt("unitCostPrice"))
                    val sub = FormatUtils.parseNumber(obj.opt("estimatedSubtotal")).let {
                        if (it > 0.0) it else orderedQty * unitCost
                    }
                    add(
                        PurchaseOrderItem(
                            productId = obj.optString("productId", ""),
                            sku = obj.optString("sku", ""),
                            productName = obj.optString("productName", ""),
                            unit = obj.optString("unit", "pcs").ifBlank { "pcs" },
                            supplierId = obj.optString("supplierId", ""),
                            supplierName = obj.optString("supplierName", ""),
                            pkmQty = FormatUtils.parseIntSafe(obj.opt("pkmQty")).coerceAtLeast(0),
                            currentStock = FormatUtils.parseIntSafe(obj.opt("currentStock")),
                            inTransitQty = FormatUtils.parseIntSafe(obj.opt("inTransitQty")).coerceAtLeast(0),
                            needQty = FormatUtils.parseIntSafe(obj.opt("needQty")).coerceAtLeast(0),
                            minorQty = FormatUtils.parseIntSafe(obj.opt("minorQty")).coerceAtLeast(1),
                            minItemOrderQty = FormatUtils.parseIntSafe(obj.opt("minItemOrderQty")).coerceAtLeast(1),
                            suggestedQty = FormatUtils.parseIntSafe(obj.opt("suggestedQty")).coerceAtLeast(0),
                            orderedQty = orderedQty,
                            receivedQty = FormatUtils.parseIntSafe(obj.opt("receivedQty")).coerceAtLeast(0),
                            unitCostPrice = unitCost,
                            estimatedSubtotal = sub,
                            isBkl = obj.optBoolean("isBkl", false),
                            isSkippedBelowMinor = obj.optBoolean("isSkippedBelowMinor", false),
                            skipReason = obj.optString("skipReason", "")
                        )
                    )
                }
            }
        } catch (_: Throwable) {
            emptyList()
        }
    }

    fun toPurchaseOrder(doc: DocumentSnapshot): PurchaseOrder {
        val d = doc.data ?: emptyMap()
        val parsedItems = parsePurchaseOrderItemsFromJson(d.str("itemsJson"))
        val parsedSkipped = parsePurchaseOrderItemsFromJson(d.str("skippedItemsJson"))
        val poType = d.str("poType", "AUTO_EOD").uppercase().ifBlank { "AUTO_EOD" }
        val status = d.str("status", "SUBMITTED").uppercase().ifBlank { "SUBMITTED" }
        val derivedBkl = d.flag("isBklPo", false) ||
            poType.contains("BKL") ||
            status == "BKL_DRAFT_SUPPLIER" ||
            (parsedItems.isNotEmpty() && parsedItems.all { it.isBkl })
        return PurchaseOrder(
            id = d.str("id").ifBlank { doc.id },
            poNumber = d.str("poNumber").ifBlank { doc.id },
            poDate = d.str("poDate"),
            businessDate = d.str("businessDate"),
            storeDayId = d.str("storeDayId"),
            branchId = d.str("branchId"),
            branchName = d.str("branchName"),
            supplierId = d.str("supplierId"),
            supplierName = d.str("supplierName"),
            poType = poType,
            status = status,
            isBklPo = derivedBkl,
            items = parsedItems,
            skippedItems = parsedSkipped,
            totalOrderedQty = d.intVal("totalOrderedQty", parsedItems.sumOf { it.orderedQty }),
            totalEstimatedAmount = d.dbl("totalEstimatedAmount", parsedItems.sumOf { it.estimatedSubtotal }),
            minOrderAmountRequired = d.dbl("minOrderAmountRequired", 0.0),
            minOrderQtyRequired = d.intVal("minOrderQtyRequired", 0),
            belowMinNoteWarning = d.str("belowMinNoteWarning"),
            notes = d.str("notes"),
            createdBy = d.str("createdBy"),
            createdAt = d.str("createdAt"),
            approvedBy = d.str("approvedBy"),
            approvedAt = d.str("approvedAt"),
            receivedBy = d.str("receivedBy"),
            receivedAt = d.str("receivedAt"),
            rejectedBy = d.str("rejectedBy"),
            rejectedAt = d.str("rejectedAt"),
            rejectReason = d.str("rejectReason"),
            masterPoId = d.str("masterPoId"),
            masterPoNumber = d.str("masterPoNumber"),
            transferId = d.str("transferId"),
            transferNumber = d.str("transferNumber"),
            updatedAt = d.str("updatedAt"),
            isPendingSync = doc.metadata.hasPendingWrites()
        )
    }

    fun encodeStringListToJson(values: List<String>): String {
        val arr = JSONArray()
        values.filter { it.isNotBlank() }.distinct().forEach { arr.put(it) }
        return arr.toString()
    }

    fun parseStringListFromJson(rawJson: String): List<String> {
        val clean = rawJson.trim()
        if (!clean.startsWith("[")) return emptyList()
        return try {
            val arr = JSONArray(clean)
            buildList {
                for (i in 0 until arr.length()) {
                    val v = arr.optString(i, "").trim()
                    if (v.isNotBlank()) add(v)
                }
            }
        } catch (_: Throwable) {
            emptyList()
        }
    }

    fun encodeDcMasterPoItemsToJson(items: List<DcMasterPoItem>): String {
        val arr = JSONArray()
        items.forEach { item ->
            arr.put(JSONObject().apply {
                put("productId", item.productId)
                put("sku", item.sku)
                put("productName", item.productName)
                put("unit", item.unit)
                put("requestedQty", item.requestedQty)
                put("receivedQty", item.receivedQty)
                put("unitCostPrice", item.unitCostPrice)
                put("subtotal", item.subtotal)
                put("isAddedOnReceipt", item.isAddedOnReceipt)
                put("notes", item.notes)
            })
        }
        return arr.toString()
    }

    fun parseDcMasterPoItemsFromJson(rawJson: String): List<DcMasterPoItem> {
        val clean = rawJson.trim()
        if (!clean.startsWith("[")) return emptyList()
        return try {
            val arr = JSONArray(clean)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val req = FormatUtils.parseIntSafe(obj.opt("requestedQty")).coerceAtLeast(0)
                    val rec = FormatUtils.parseIntSafe(obj.opt("receivedQty")).coerceAtLeast(0)
                    val cost = FormatUtils.parseNumber(obj.opt("unitCostPrice"))
                    val sub = FormatUtils.parseNumber(obj.opt("subtotal")).let {
                        if (it > 0.0) it else rec * cost
                    }
                    add(
                        DcMasterPoItem(
                            productId = obj.optString("productId", ""),
                            sku = obj.optString("sku", ""),
                            productName = obj.optString("productName", ""),
                            unit = obj.optString("unit", "pcs").ifBlank { "pcs" },
                            requestedQty = req,
                            receivedQty = rec,
                            unitCostPrice = cost,
                            subtotal = sub,
                            isAddedOnReceipt = obj.optBoolean("isAddedOnReceipt", false),
                            notes = obj.optString("notes", "")
                        )
                    )
                }
            }
        } catch (_: Throwable) {
            emptyList()
        }
    }

    fun toDcMasterPo(doc: DocumentSnapshot): DcMasterPo {
        val d = doc.data ?: emptyMap()
        val parsedItems = parseDcMasterPoItemsFromJson(d.str("itemsJson"))
        return DcMasterPo(
            id = d.str("id").ifBlank { doc.id },
            masterPoNumber = d.str("masterPoNumber").ifBlank { doc.id },
            poDate = d.str("poDate"),
            dcBranchId = d.str("dcBranchId"),
            dcBranchName = d.str("dcBranchName"),
            supplierId = d.str("supplierId"),
            supplierName = d.str("supplierName"),
            poType = d.str("poType", "CONSOLIDATED").uppercase().ifBlank { "CONSOLIDATED" },
            status = d.str("status", "DRAFT").uppercase().ifBlank { "DRAFT" },
            linkedBranchPoIds = parseStringListFromJson(d.str("linkedBranchPoIdsJson")),
            linkedBranchPoNumbers = parseStringListFromJson(d.str("linkedBranchPoNumbersJson")),
            items = parsedItems,
            totalRequestedQty = d.intVal("totalRequestedQty", parsedItems.sumOf { it.requestedQty }),
            totalReceivedQty = d.intVal("totalReceivedQty", parsedItems.sumOf { it.receivedQty }),
            totalAmount = d.dbl("totalAmount", parsedItems.sumOf { it.subtotal }),
            supplierInvoiceId = d.str("supplierInvoiceId"),
            supplierInvoiceNumber = d.str("supplierInvoiceNumber"),
            notes = d.str("notes"),
            createdBy = d.str("createdBy"),
            createdAt = d.str("createdAt"),
            sentAt = d.str("sentAt"),
            receivedBy = d.str("receivedBy"),
            receivedAt = d.str("receivedAt"),
            updatedAt = d.str("updatedAt"),
            isPendingSync = doc.metadata.hasPendingWrites()
        )
    }

    fun encodeBranchReturnItemsToJson(items: List<BranchReturnItem>): String {
        val arr = JSONArray()
        items.forEach { item ->
            arr.put(JSONObject().apply {
                put("productId", item.productId)
                put("sku", item.sku)
                put("productName", item.productName)
                put("unit", item.unit)
                put("qty", item.qty)
                put("unitCostPrice", item.unitCostPrice)
                put("subtotal", item.subtotal)
                put("reason", item.reason)
            })
        }
        return arr.toString()
    }

    fun parseBranchReturnItemsFromJson(rawJson: String): List<BranchReturnItem> {
        val clean = rawJson.trim()
        if (!clean.startsWith("[")) return emptyList()
        return try {
            val arr = JSONArray(clean)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val qty = FormatUtils.parseIntSafe(obj.opt("qty")).coerceAtLeast(0)
                    val cost = FormatUtils.parseNumber(obj.opt("unitCostPrice"))
                    val sub = FormatUtils.parseNumber(obj.opt("subtotal")).let {
                        if (it > 0.0) it else qty * cost
                    }
                    add(
                        BranchReturnItem(
                            productId = obj.optString("productId", ""),
                            sku = obj.optString("sku", ""),
                            productName = obj.optString("productName", ""),
                            unit = obj.optString("unit", "pcs").ifBlank { "pcs" },
                            qty = qty,
                            unitCostPrice = cost,
                            subtotal = sub,
                            reason = obj.optString("reason", "")
                        )
                    )
                }
            }
        } catch (_: Throwable) {
            emptyList()
        }
    }

    fun toBranchReturn(doc: DocumentSnapshot): BranchReturn {
        val d = doc.data ?: emptyMap()
        val parsedItems = parseBranchReturnItemsFromJson(d.str("itemsJson"))
        return BranchReturn(
            id = d.str("id").ifBlank { doc.id },
            returnNumber = d.str("returnNumber").ifBlank { doc.id },
            returnDate = d.str("returnDate"),
            branchId = d.str("branchId"),
            branchName = d.str("branchName"),
            dcBranchId = d.str("dcBranchId"),
            dcBranchName = d.str("dcBranchName"),
            returnCode = d.str("returnCode", "BTA").uppercase().ifBlank { "BTA" },
            blCondition = d.str("blCondition").uppercase(),
            refTransferId = d.str("refTransferId"),
            refTransferNumber = d.str("refTransferNumber"),
            refReceiptTimestampMillis = (d["refReceiptTimestampMillis"] as? Number)?.toLong()
                ?: d.str("refReceiptTimestampMillis").toLongOrNull()
                ?: 0L,
            isOver24h = d.flag("isOver24h", false),
            status = d.str("status", "DRAFT_AT_DC").uppercase().ifBlank { "DRAFT_AT_DC" },
            items = parsedItems,
            totalQty = d.intVal("totalQty", parsedItems.sumOf { it.qty }),
            totalCostValue = d.dbl("totalCostValue", parsedItems.sumOf { it.subtotal }),
            notes = d.str("notes"),
            btaAuthorizedBy = d.str("btaAuthorizedBy"),
            btaAuthorizedAt = d.str("btaAuthorizedAt"),
            dcDecisionBy = d.str("dcDecisionBy"),
            dcDecisionAt = d.str("dcDecisionAt"),
            dcRejectReason = d.str("dcRejectReason"),
            storeDisputeReason = d.str("storeDisputeReason"),
            storeAcceptedAt = d.str("storeAcceptedAt"),
            ownerResolvedBy = d.str("ownerResolvedBy"),
            ownerResolvedAt = d.str("ownerResolvedAt"),
            ownerResolveNote = d.str("ownerResolveNote"),
            createdBy = d.str("createdBy"),
            createdAt = d.str("createdAt"),
            updatedAt = d.str("updatedAt"),
            isPendingSync = doc.metadata.hasPendingWrites()
        )
    }

    fun toDcBadStockEntry(doc: DocumentSnapshot): DcBadStockEntry {
        val d = doc.data ?: emptyMap()
        val qty = d.intVal("qty", 0).coerceAtLeast(0)
        val unitCost = d.dbl("unitCostPrice", 0.0)
        val totalLoss = d.dbl("totalLossCost", qty * unitCost)
        return DcBadStockEntry(
            id = d.str("id").ifBlank { doc.id },
            dcBranchId = d.str("dcBranchId"),
            sourceBranchId = d.str("sourceBranchId"),
            sourceBranchName = d.str("sourceBranchName"),
            sourceReturnId = d.str("sourceReturnId"),
            sourceReturnNumber = d.str("sourceReturnNumber"),
            returnCode = d.str("returnCode", "BRP").uppercase().ifBlank { "BRP" },
            refTransferNumber = d.str("refTransferNumber"),
            productId = d.str("productId"),
            sku = d.str("sku"),
            productName = d.str("productName"),
            unit = d.str("unit", "pcs").ifBlank { "pcs" },
            qty = qty,
            unitCostPrice = unitCost,
            totalLossCost = totalLoss,
            reason = d.str("reason"),
            status = d.str("status", "ACTIVE").uppercase().ifBlank { "ACTIVE" },
            dispositionNotes = d.str("dispositionNotes"),
            createdBy = d.str("createdBy"),
            createdAt = d.str("createdAt"),
            resolvedBy = d.str("resolvedBy"),
            resolvedAt = d.str("resolvedAt")
        )
    }

    fun toDcBadStockLog(doc: DocumentSnapshot): DcBadStockLog {
        val d = doc.data ?: emptyMap()
        val qtyChange = d.intVal("qtyChange", 0)
        val unitCost = d.dbl("unitCostPrice", 0.0)
        val totalLoss = d.dbl("totalLossCost", kotlin.math.abs(qtyChange) * unitCost)
        return DcBadStockLog(
            id = d.str("id").ifBlank { doc.id },
            dcBranchId = d.str("dcBranchId"),
            businessDate = d.str("businessDate"),
            badStockId = d.str("badStockId"),
            sourceBranchId = d.str("sourceBranchId"),
            sourceBranchName = d.str("sourceBranchName"),
            sourceReturnNumber = d.str("sourceReturnNumber"),
            returnCode = d.str("returnCode").uppercase(),
            productId = d.str("productId"),
            sku = d.str("sku"),
            productName = d.str("productName"),
            unit = d.str("unit", "pcs").ifBlank { "pcs" },
            type = d.str("type", "BAD_IN").uppercase().ifBlank { "BAD_IN" },
            qtyChange = qtyChange,
            badStockBefore = d.intVal("badStockBefore", 0).coerceAtLeast(0),
            badStockAfter = d.intVal("badStockAfter", 0).coerceAtLeast(0),
            unitCostPrice = unitCost,
            totalLossCost = totalLoss,
            notes = d.str("notes"),
            createdBy = d.str("createdBy"),
            createdAt = d.str("createdAt")
        )
    }
}


