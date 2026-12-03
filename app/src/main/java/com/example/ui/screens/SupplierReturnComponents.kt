package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.AssignmentReturn
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BluetoothConnected
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.BluetoothPrinterConfig
import com.example.data.model.Product
import com.example.data.model.ProductUnitOption
import com.example.data.model.StoreSettings
import com.example.data.model.Supplier
import com.example.data.model.SupplierInvoice
import com.example.data.model.SupplierReturn
import com.example.data.model.SupplierReturnItemInput
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassSecondaryButton
import com.example.ui.components.KasirModalDialog
import com.example.ui.components.KasirTextField
import com.example.ui.components.NeonPrimaryButton
import com.example.ui.components.StatusChip
import com.example.ui.components.safeSystemBarsWithImePadding
import com.example.ui.theme.BorderGlass
import com.example.ui.theme.BorderGlassStrong
import com.example.ui.theme.DangerRed
import com.example.ui.theme.DangerRedBg
import com.example.ui.theme.InfoBlue
import com.example.ui.theme.InfoBlueBg
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.NeonGreen
import com.example.ui.theme.NeonGreenBorder
import com.example.ui.theme.NeonGreenDim
import com.example.ui.theme.SurfaceGlass
import com.example.ui.theme.SurfaceGlassBright
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningAmberBg
import com.example.util.FormatUtils
import com.example.util.ReceiptPrinter
import kotlin.math.roundToLong

@Composable
fun SupplierReturnCard(
    supplierReturn: SupplierReturn,
    onClick: () -> Unit
) {
    GlassCard(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("supplier_return_card_${supplierReturn.id}")
    ) {
        Row(
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = supplierReturn.returnNumber.ifBlank { supplierReturn.id },
                    style = MaterialTheme.typography.titleMedium,
                    fontFamily = JetBrainsMono,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = supplierReturn.supplierName.ifBlank { supplierReturn.supplierId },
                    style = MaterialTheme.typography.bodyMedium,
                    color = WarningAmber,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val refText = if (supplierReturn.invoiceNumber.isNotBlank()) {
                    "Ref: ${supplierReturn.invoiceNumber}"
                } else {
                    "Tanpa Faktur"
                }
                Text(
                    text = "${FormatUtils.apiDateToDisplay(supplierReturn.returnDate.ifBlank { supplierReturn.createdAt })} • $refText",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (supplierReturn.reason.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "Alasan: ${supplierReturn.reason}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = FormatUtils.formatRupiah(supplierReturn.totalAmount),
                    style = MaterialTheme.typography.titleMedium,
                    fontFamily = JetBrainsMono,
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    StatusChip(
                        text = "${supplierReturn.items.size} SKU • -${supplierReturn.totalQty}",
                        color = DangerRed,
                        bgColor = DangerRedBg
                    )
                    when {
                        supplierReturn.settlementType.equals("DEBT_DEDUCTION", ignoreCase = true) -> {
                            StatusChip(
                                text = "Potong Hutang",
                                color = InfoBlue,
                                bgColor = InfoBlueBg
                            )
                        }
                        supplierReturn.recordAsExpenseRefund -> {
                            StatusChip(
                                text = "Refund",
                                color = NeonGreen,
                                bgColor = NeonGreenDim
                            )
                        }
                    }
                }
            }
        }
    }
}

private data class ReturnableRowItem(
    val product: Product?,
    val productId: String,
    val sku: String,
    val productName: String,
    val unit: String,
    val baseUnitName: String,
    val currentStock: Int,
    val invoiceQty: Int?,
    val alreadyReturnedQty: Int,
    val remainingInvoiceQty: Int?,
    val maxReturnQty: Int,
    val defaultCostPrice: Double
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateSupplierReturnModal(
    preselectedSupplier: Supplier?,
    preselectedInvoice: SupplierInvoice?,
    suppliers: List<Supplier>,
    invoices: List<SupplierInvoice>,
    pastReturns: List<SupplierReturn>,
    allProducts: List<Product>,
    isSubmitting: Boolean,
    onSubmitReturn: (
        supplierId: String,
        invoiceId: String,
        returnDate: String,
        reason: String,
        notes: String,
        items: List<SupplierReturnItemInput>,
        recordAsExpenseRefund: Boolean,
        reduceInvoiceDebt: Boolean
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val activeSuppliers = remember(suppliers) {
        val active = suppliers.filter { it.isActive }
        if (active.isNotEmpty()) active else suppliers
    }
    var selectedSupplierId by remember(preselectedSupplier, preselectedInvoice, activeSuppliers) {
        mutableStateOf(
            preselectedInvoice?.supplierId?.takeIf { it.isNotBlank() }
                ?: preselectedSupplier?.id?.takeIf { it.isNotBlank() }
                ?: activeSuppliers.firstOrNull()?.id
                ?: suppliers.firstOrNull()?.id.orEmpty()
        )
    }
    val selectedSupplier = remember(selectedSupplierId, suppliers) {
        suppliers.firstOrNull { it.id == selectedSupplierId }
    }

    val supplierInvoices = remember(selectedSupplierId, invoices) {
        invoices.filter { it.supplierId == selectedSupplierId }
    }

    // useInvoiceMode: true = Mengacu Faktur, false = Tanpa Faktur (SKU Supplier)
    var useInvoiceMode by remember(preselectedInvoice) {
        mutableStateOf(preselectedInvoice != null)
    }
    var selectedInvoiceId by remember(preselectedInvoice) {
        mutableStateOf(preselectedInvoice?.id.orEmpty())
    }
    val selectedInvoice = remember(useInvoiceMode, selectedInvoiceId, supplierInvoices, preselectedInvoice) {
        if (!useInvoiceMode) {
            null
        } else {
            supplierInvoices.firstOrNull { it.id == selectedInvoiceId }
                ?: preselectedInvoice?.takeIf { it.id == selectedInvoiceId }
        }
    }

    var returnDate by remember { mutableStateOf(FormatUtils.todayApiDate()) }
    var reason by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var skuFilterQuery by remember { mutableStateOf("") }
    val invoiceHasOpenDebt = selectedInvoice != null && !selectedInvoice.isPaid && selectedInvoice.remainingDebt > 0.01
    var reduceInvoiceDebt by remember(selectedInvoice?.id) {
        mutableStateOf(selectedInvoice != null && !selectedInvoice.isPaid && selectedInvoice.remainingDebt > 0.01)
    }
    var recordAsExpenseRefund by remember(preselectedInvoice) {
        mutableStateOf(
            if (preselectedInvoice != null && !preselectedInvoice.isPaid && preselectedInvoice.remainingDebt > 0.01) false
            else preselectedInvoice?.recordAsExpense ?: false
        )
    }
    var showDatePicker by remember { mutableStateOf(false) }

    val qtyByProductId = remember(selectedSupplierId, selectedInvoice?.id) {
        mutableStateMapOf<String, String>()
    }
    val costByProductId = remember(selectedSupplierId, selectedInvoice?.id, allProducts) {
        mutableStateMapOf<String, String>()
    }
    val selectedUnitByProductId = remember(selectedSupplierId, selectedInvoice?.id) {
        mutableStateMapOf<String, ProductUnitOption>()
    }

    val productById = remember(allProducts) { allProducts.associateBy { it.id } }

    val alreadyReturnedByProductId = remember(selectedInvoice?.id, pastReturns) {
        if (selectedInvoice == null) {
            emptyMap()
        } else {
            pastReturns
                .filter { it.invoiceId == selectedInvoice.id }
                .flatMap { it.items }
                .groupBy { it.productId }
                .mapValues { (_, items) -> items.sumOf { it.resolvedBaseQty } }
        }
    }

    val candidateRows = remember(selectedInvoice, selectedSupplier, productById, alreadyReturnedByProductId) {
        if (selectedInvoice != null) {
            selectedInvoice.items.map { invItem ->
                val prod = productById[invItem.productId]
                val currentStock = prod?.stock ?: 0
                val alreadyRet = alreadyReturnedByProductId[invItem.productId] ?: 0
                val invBaseQty = invItem.resolvedBaseQty
                val remaining = (invBaseQty - alreadyRet).coerceAtLeast(0)
                val maxQty = minOf(remaining, currentStock).coerceAtLeast(0)
                val baseUnitCost = if (invItem.resolvedConversionFactor > 1) {
                    invItem.costPrice / invItem.resolvedConversionFactor.toDouble()
                } else {
                    invItem.costPrice
                }
                val baseName = prod?.unit?.ifBlank { "pcs" } ?: invItem.unit.ifBlank { "pcs" }
                ReturnableRowItem(
                    product = prod,
                    productId = invItem.productId,
                    sku = invItem.sku.ifBlank { prod?.sku.orEmpty() },
                    productName = invItem.productName.ifBlank { prod?.name ?: invItem.productId },
                    unit = invItem.unit.ifBlank { baseName },
                    baseUnitName = baseName,
                    currentStock = currentStock,
                    invoiceQty = invBaseQty,
                    alreadyReturnedQty = alreadyRet,
                    remainingInvoiceQty = remaining,
                    maxReturnQty = maxQty,
                    defaultCostPrice = baseUnitCost
                )
            }
        } else {
            selectedSupplier?.productIds
                ?.mapNotNull { productById[it] }
                ?.sortedBy { it.name.lowercase() }
                ?.map { prod ->
                    val baseName = prod.unit.ifBlank { "pcs" }
                    ReturnableRowItem(
                        product = prod,
                        productId = prod.id,
                        sku = prod.sku,
                        productName = prod.name,
                        unit = baseName,
                        baseUnitName = baseName,
                        currentStock = prod.stock,
                        invoiceQty = null,
                        alreadyReturnedQty = 0,
                        remainingInvoiceQty = null,
                        maxReturnQty = prod.stock.coerceAtLeast(0),
                        defaultCostPrice = prod.costPrice
                    )
                }.orEmpty()
        }
    }

    val visibleRows = remember(candidateRows, skuFilterQuery) {
        val kw = skuFilterQuery.trim()
        if (kw.isBlank()) candidateRows
        else candidateRows.filter {
            it.productName.contains(kw, ignoreCase = true) ||
                it.sku.contains(kw, ignoreCase = true)
        }
    }

    fun resolveChosenUnit(row: ReturnableRowItem): ProductUnitOption {
        val prod = row.product
        val options = prod?.allUnitOptions().orEmpty()
        val picked = selectedUnitByProductId[row.productId]
        return when {
            picked != null -> picked
            options.isNotEmpty() -> options.first()
            else -> ProductUnitOption(unitName = row.baseUnitName, conversionFactor = 1, sellPrice = 0.0, barcode = row.sku)
        }
    }

    val parsedLines = candidateRows.mapNotNull { row ->
        val qty = qtyByProductId[row.productId].orEmpty().toIntOrNull() ?: 0
        if (qty <= 0) {
            null
        } else {
            val chosenUnit = resolveChosenUnit(row)
            val factor = chosenUnit.conversionFactor.coerceAtLeast(1)
            val defaultUnitCost = row.defaultCostPrice * factor
            val defaultCostStr = defaultUnitCost.roundToLong().toString()
            val costText = costByProductId[row.productId] ?: defaultCostStr
            val unitCost = (costText.toDoubleOrNull() ?: defaultUnitCost).coerceAtLeast(0.0)
            SupplierReturnItemInput(
                productId = row.productId,
                qty = qty,
                unitCostPrice = unitCost,
                unitName = chosenUnit.unitName,
                conversionFactor = factor
            )
        }
    }

    val hasExceedingQty = candidateRows.any { row ->
        val qty = qtyByProductId[row.productId].orEmpty().toIntOrNull() ?: 0
        val factor = resolveChosenUnit(row).conversionFactor.coerceAtLeast(1)
        (qty * factor) > row.maxReturnQty
    }

    val totalSelectedSku = parsedLines.size
    val totalBaseQty = parsedLines.sumOf { it.qty * it.conversionFactor.coerceAtLeast(1) }
    val totalAmount = parsedLines.sumOf { it.qty * it.unitCostPrice }

    val quickReasons = remember {
        listOf("Barang Rusak", "Kadaluarsa", "Salah Kirim", "Stok Berlebih")
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(onDismiss) {
                    detectTapGestures { onDismiss() }
                }
                .safeSystemBarsWithImePadding()
                .padding(horizontal = 14.dp, vertical = 14.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = SurfaceGlass,
                border = BorderStroke(1.dp, BorderGlassStrong),
                shadowElevation = 16.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 560.dp)
                    .heightIn(max = 760.dp)
                    .pointerInput(Unit) { detectTapGestures { } }
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Retur Barang ke Supplier",
                                style = MaterialTheme.typography.titleLarge,
                                color = TextPrimary
                            )
                            Text(
                                text = "Stok gudang akan dikurangi otomatis untuk barang dengan Qty Retur > 0.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                        IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Rounded.Close, contentDescription = "Tutup", tint = TextSecondary)
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .fillMaxWidth()
                    ) {
                        item {
                            Text(
                                text = "1. Pilih Supplier",
                                style = MaterialTheme.typography.labelLarge,
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.height(6.dp))
                            if (activeSuppliers.isEmpty()) {
                                Text(
                                    text = "Belum ada supplier terdaftar.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = DangerRed
                                )
                            } else if (preselectedInvoice != null) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(SurfaceGlassBright)
                                        .border(1.dp, BorderGlass, RoundedCornerShape(12.dp))
                                        .padding(horizontal = 12.dp, vertical = 10.dp)
                                ) {
                                    Text(
                                        text = selectedSupplier?.name ?: preselectedInvoice.supplierName,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextPrimary,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    StatusChip(
                                        text = "Dari Faktur",
                                        color = InfoBlue,
                                        bgColor = InfoBlueBg
                                    )
                                }
                            } else {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState())
                                ) {
                                    activeSuppliers.forEach { sup ->
                                        CategoryChip(
                                            label = sup.name,
                                            selected = sup.id == selectedSupplierId,
                                            onClick = {
                                                if (selectedSupplierId != sup.id) {
                                                    selectedSupplierId = sup.id
                                                    selectedInvoiceId = ""
                                                    skuFilterQuery = ""
                                                    if (useInvoiceMode) {
                                                        val firstInv = invoices.firstOrNull { it.supplierId == sup.id }
                                                        if (firstInv != null) {
                                                            selectedInvoiceId = firstInv.id
                                                            recordAsExpenseRefund = firstInv.recordAsExpense
                                                        }
                                                    }
                                                }
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        item {
                            Text(
                                text = "2. Sumber Retur",
                                style = MaterialTheme.typography.labelLarge,
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.height(6.dp))
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                CategoryChip(
                                    label = "Mengacu Faktur (${supplierInvoices.size})",
                                    selected = useInvoiceMode,
                                    onClick = {
                                        useInvoiceMode = true
                                        if (selectedInvoiceId.isBlank()) {
                                            val firstInv = supplierInvoices.firstOrNull()
                                            if (firstInv != null) {
                                                selectedInvoiceId = firstInv.id
                                                recordAsExpenseRefund = firstInv.recordAsExpense
                                            }
                                        }
                                        skuFilterQuery = ""
                                    }
                                )
                                CategoryChip(
                                    label = "Tanpa Faktur (SKU Supplier)",
                                    selected = !useInvoiceMode,
                                    onClick = {
                                        useInvoiceMode = false
                                        selectedInvoiceId = ""
                                        skuFilterQuery = ""
                                    }
                                )
                            }

                            if (useInvoiceMode) {
                                Spacer(Modifier.height(8.dp))
                                if (supplierInvoices.isEmpty()) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(WarningAmberBg)
                                            .border(1.dp, WarningAmber.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                                            .padding(12.dp)
                                    ) {
                                        Text(
                                            text = "Supplier ini belum memiliki riwayat faktur. Pilih mode \"Tanpa Faktur (SKU Supplier)\" untuk retur langsung.",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = WarningAmber
                                        )
                                    }
                                } else {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState())
                                    ) {
                                        supplierInvoices.forEach { inv ->
                                            val label = "${inv.invoiceNumber.ifBlank { inv.id }} (${FormatUtils.apiDateToDisplay(inv.invoiceDate)})"
                                            CategoryChip(
                                                label = label,
                                                selected = inv.id == selectedInvoice?.id,
                                                onClick = {
                                                    selectedInvoiceId = inv.id
                                                    recordAsExpenseRefund = inv.recordAsExpense
                                                    skuFilterQuery = ""
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        item {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(56.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(SurfaceGlassBright)
                                        .border(1.dp, BorderGlassStrong, RoundedCornerShape(14.dp))
                                        .clickable { showDatePicker = true }
                                        .padding(horizontal = 12.dp),
                                    contentAlignment = Alignment.CenterStart
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.DateRange,
                                            contentDescription = "Pilih tanggal retur",
                                            tint = NeonGreen,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Column {
                                            Text(
                                                text = "Tgl Retur",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = TextSecondary
                                            )
                                            Text(
                                                text = FormatUtils.apiDateToDisplay(returnDate),
                                                style = MaterialTheme.typography.labelMedium,
                                                fontFamily = JetBrainsMono,
                                                color = TextPrimary
                                            )
                                        }
                                    }
                                }
                                KasirTextField(
                                    value = notes,
                                    onValueChange = { notes = it },
                                    label = "Catatan (opsional)",
                                    placeholder = "No. surat jalan retur",
                                    modifier = Modifier.weight(1.3f),
                                    testTag = "return_notes_input"
                                )
                            }
                        }

                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                KasirTextField(
                                    value = reason,
                                    onValueChange = { reason = it },
                                    label = "Alasan Retur *",
                                    placeholder = "Contoh: Kemasan rusak / kadaluarsa",
                                    testTag = "return_reason_input"
                                )
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState())
                                ) {
                                    quickReasons.forEach { preset ->
                                        CategoryChip(
                                            label = preset,
                                            selected = reason.equals(preset, ignoreCase = true),
                                            onClick = { reason = preset }
                                        )
                                    }
                                }
                            }
                        }

                        item {
                            Column {
                                Text(
                                    text = "3. Barang Diretur (${candidateRows.size} SKU)",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = TextPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (selectedInvoice != null) {
                                        "Qty Retur dibatasi maksimal sisa Qty faktur dan stok gudang saat ini."
                                    } else {
                                        "Isi Qty Retur > 0 (maksimal stok gudang saat ini). Harga retur mengikuti HPP dan bisa disesuaikan."
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary
                                )
                                if (candidateRows.size > 4) {
                                    Spacer(Modifier.height(8.dp))
                                    KasirTextField(
                                        value = skuFilterQuery,
                                        onValueChange = { skuFilterQuery = it },
                                        label = "Filter barang",
                                        leadingIcon = Icons.Rounded.Search
                                    )
                                }
                            }
                        }

                        if (useInvoiceMode && selectedInvoice == null) {
                            item {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(SurfaceGlassBright)
                                        .border(1.dp, BorderGlass, RoundedCornerShape(14.dp))
                                        .padding(14.dp)
                                ) {
                                    Text(
                                        text = "Pilih salah satu faktur di atas untuk memuat daftar barang yang pernah dibeli.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary
                                    )
                                }
                            }
                        } else if (candidateRows.isEmpty()) {
                            item {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(WarningAmberBg)
                                        .border(1.dp, WarningAmber.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                                        .padding(14.dp)
                                ) {
                                    Text(
                                        text = "Belum ada SKU yang terdaftar untuk supplier ini.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = WarningAmber
                                    )
                                }
                            }
                        } else {
                            items(visibleRows, key = { it.productId }) { row ->
                                val unitOptions = remember(row.product?.id, row.product?.additionalUnits) {
                                    row.product?.allUnitOptions().orEmpty()
                                }
                                val chosenUnit = resolveChosenUnit(row)
                                val factor = chosenUnit.conversionFactor.coerceAtLeast(1)
                                val qtyStr = qtyByProductId[row.productId].orEmpty()
                                val qtyVal = qtyStr.toIntOrNull() ?: 0
                                val baseQtyVal = qtyVal * factor
                                val maxReturnInUnit = row.maxReturnQty / factor
                                val defaultCostStr = remember(row.productId, row.defaultCostPrice, factor) {
                                    (row.defaultCostPrice * factor).roundToLong().toString()
                                }
                                val costStr = costByProductId[row.productId] ?: defaultCostStr
                                val costVal = (costStr.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0)
                                val lineSubtotal = qtyVal * costVal
                                val exceeds = baseQtyVal > row.maxReturnQty
                                val canReturn = row.maxReturnQty > 0

                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(
                                            when {
                                                exceeds -> DangerRedBg
                                                qtyVal > 0 -> WarningAmberBg
                                                else -> SurfaceGlassBright
                                            }
                                        )
                                        .border(
                                            1.dp,
                                            when {
                                                exceeds -> DangerRed
                                                qtyVal > 0 -> WarningAmber.copy(alpha = 0.65f)
                                                else -> BorderGlass
                                            },
                                            RoundedCornerShape(14.dp)
                                        )
                                        .padding(12.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = row.productName,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = TextPrimary,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            val metaText = if (row.invoiceQty != null) {
                                                "${row.sku.ifBlank { "-" }} • Beli: ${row.invoiceQty} ${row.baseUnitName} • Sisa Faktur: ${row.remainingInvoiceQty ?: 0} • Stok: ${row.currentStock}"
                                            } else {
                                                "${row.sku.ifBlank { "-" }} • Stok gudang: ${row.currentStock} ${row.baseUnitName}"
                                            }
                                            Text(
                                                text = metaText,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = TextSecondary
                                            )
                                        }
                                        Spacer(Modifier.width(8.dp))
                                        when {
                                            !canReturn -> StatusChip(
                                                text = "Tidak Tersedia",
                                                color = TextMuted,
                                                bgColor = SurfaceGlass
                                            )
                                            qtyVal > 0 -> StatusChip(
                                                text = if (factor > 1) "-$qtyVal ${chosenUnit.unitName} (-$baseQtyVal)" else "-$baseQtyVal ${row.baseUnitName}",
                                                color = if (exceeds) DangerRed else WarningAmber,
                                                bgColor = if (exceeds) DangerRedBg else WarningAmberBg
                                            )
                                        }
                                    }

                                    if (unitOptions.size > 1 && canReturn) {
                                        Spacer(Modifier.height(8.dp))
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .horizontalScroll(rememberScrollState())
                                        ) {
                                            unitOptions.forEach { opt ->
                                                val label = if (opt.conversionFactor > 1) {
                                                    "${opt.unitName} (=${opt.conversionFactor} ${row.baseUnitName})"
                                                } else {
                                                    opt.unitName
                                                }
                                                CategoryChip(
                                                    label = label,
                                                    selected = chosenUnit.unitName.equals(opt.unitName, ignoreCase = true),
                                                    onClick = {
                                                        selectedUnitByProductId[row.productId] = opt
                                                        costByProductId.remove(row.productId)
                                                    }
                                                )
                                            }
                                        }
                                    }

                                    Spacer(Modifier.height(8.dp))

                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        KasirTextField(
                                            value = qtyStr,
                                            onValueChange = { raw ->
                                                if (canReturn) {
                                                    qtyByProductId[row.productId] = raw.filter { it.isDigit() }
                                                }
                                            },
                                            label = "Qty (${chosenUnit.unitName}, maks $maxReturnInUnit)",
                                            placeholder = "0",
                                            enabled = canReturn,
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                            modifier = Modifier.weight(0.95f),
                                            testTag = "return_qty_${row.productId}"
                                        )
                                        KasirTextField(
                                            value = costStr,
                                            onValueChange = { raw ->
                                                costByProductId[row.productId] = raw.filter { it.isDigit() }
                                            },
                                            label = "Harga / ${chosenUnit.unitName} (Rp)",
                                            enabled = canReturn,
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                            modifier = Modifier.weight(1.05f),
                                            testTag = "return_cost_${row.productId}"
                                        )
                                    }

                                    if (exceeds) {
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = "Melebihi batas maksimal retur (${row.maxReturnQty} ${row.baseUnitName}).",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = DangerRed
                                        )
                                    } else if (qtyVal > 0) {
                                        Spacer(Modifier.height(6.dp))
                                        Row(
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(
                                                text = "Stok setelah retur: ${row.currentStock - baseQtyVal} ${row.baseUnitName}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = TextSecondary
                                            )
                                            Text(
                                                text = FormatUtils.formatRupiah(lineSubtotal),
                                                style = MaterialTheme.typography.labelMedium,
                                                fontFamily = JetBrainsMono,
                                                color = WarningAmber,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (invoiceHasOpenDebt && selectedInvoice != null) {
                            item {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(if (reduceInvoiceDebt) InfoBlueBg else SurfaceGlassBright)
                                        .border(
                                            1.dp,
                                            if (reduceInvoiceDebt) InfoBlue.copy(alpha = 0.6f) else BorderGlass,
                                            RoundedCornerShape(12.dp)
                                        )
                                        .clickable {
                                            val next = !reduceInvoiceDebt
                                            reduceInvoiceDebt = next
                                            if (next) recordAsExpenseRefund = false
                                        }
                                        .padding(horizontal = 8.dp, vertical = 6.dp)
                                        .testTag("return_reduce_debt_checkbox")
                                ) {
                                    Checkbox(
                                        checked = reduceInvoiceDebt,
                                        onCheckedChange = { next ->
                                            reduceInvoiceDebt = next
                                            if (next) recordAsExpenseRefund = false
                                        },
                                        colors = CheckboxDefaults.colors(checkedColor = InfoBlue)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Potong Sisa Hutang Faktur Ini",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = TextPrimary,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = "Sisa hutang faktur: ${FormatUtils.formatRupiah(selectedInvoice.remainingDebt)}. Nilai retur otomatis memotong hutang supplier.",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TextSecondary
                                        )
                                    }
                                }
                            }
                        }

                        if (!invoiceHasOpenDebt || !reduceInvoiceDebt || (selectedInvoice != null && totalAmount > selectedInvoice.remainingDebt + 0.01)) {
                            item {
                                val refundHint = when {
                                    invoiceHasOpenDebt && reduceInvoiceDebt && selectedInvoice != null && totalAmount > selectedInvoice.remainingDebt + 0.01 -> {
                                        val excess = (totalAmount - selectedInvoice.remainingDebt).coerceAtLeast(0.0)
                                        "Sisa lebih ${FormatUtils.formatRupiah(excess)} di atas hutang faktur dicatat sebagai pengembalian dana (Refund)."
                                    }
                                    selectedInvoice != null && !selectedInvoice.recordAsExpense ->
                                        "Faktur ini dulunya tidak dicatat ke Pengeluaran Toko. Centang hanya jika supplier mengembalikan dana ke kas/pengeluaran."
                                    else ->
                                        "Jika dicentang, nilai retur otomatis dicatat sebagai pengurang arsip transaksi Retur Pembelian Stok."
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(SurfaceGlassBright)
                                        .border(1.dp, BorderGlass, RoundedCornerShape(12.dp))
                                        .clickable { recordAsExpenseRefund = !recordAsExpenseRefund }
                                        .padding(horizontal = 8.dp, vertical = 6.dp)
                                        .testTag("return_record_refund_checkbox")
                                ) {
                                    Checkbox(
                                        checked = recordAsExpenseRefund,
                                        onCheckedChange = { recordAsExpenseRefund = it },
                                        colors = CheckboxDefaults.colors(checkedColor = NeonGreen)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Catat Pengembalian Biaya (Refund) ke Pengeluaran Toko",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = TextPrimary,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = refundHint,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TextSecondary
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(SurfaceGlassBright)
                            .border(1.dp, WarningAmber.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Column {
                            Text(
                                text = "$totalSelectedSku SKU diretur • -$totalBaseQty unit dasar",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                            Text(
                                text = "Total Nilai Retur",
                                style = MaterialTheme.typography.labelMedium,
                                color = TextPrimary
                            )
                        }
                        Text(
                            text = FormatUtils.formatRupiah(totalAmount),
                            style = MaterialTheme.typography.titleMedium,
                            fontFamily = JetBrainsMono,
                            color = WarningAmber,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Spacer(Modifier.height(10.dp))

                    NeonPrimaryButton(
                        text = "Simpan Retur & Potong Stok",
                        icon = Icons.AutoMirrored.Rounded.AssignmentReturn,
                        isLoading = isSubmitting,
                        enabled = !isSubmitting &&
                            selectedSupplier != null &&
                            reason.isNotBlank() &&
                            totalSelectedSku > 0 &&
                            !hasExceedingQty,
                        onClick = {
                            onSubmitReturn(
                                selectedSupplierId,
                                selectedInvoice?.id.orEmpty(),
                                returnDate,
                                reason,
                                notes,
                                parsedLines,
                                recordAsExpenseRefund,
                                if (invoiceHasOpenDebt) reduceInvoiceDebt else false
                            )
                        },
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "submit_supplier_return_button"
                    )
                }
            }
        }
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState()
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false
            ),
            modifier = Modifier
                .safeSystemBarsWithImePadding()
                .padding(16.dp),
            confirmButton = {
                TextButton(onClick = {
                    datePickerState.selectedDateMillis?.let { millis ->
                        returnDate = FormatUtils.millisToApiDate(millis)
                    }
                    showDatePicker = false
                }) {
                    Text("Pilih", color = NeonGreen)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Batal", color = TextSecondary)
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}

@Composable
fun SupplierReturnDetailModal(
    supplierReturn: SupplierReturn,
    supplier: Supplier? = null,
    storeSettings: StoreSettings = StoreSettings(),
    bluetoothConfig: BluetoothPrinterConfig = BluetoothPrinterConfig(),
    isPrintingBluetooth: Boolean = false,
    onPrintBluetooth: () -> Unit = {},
    onOpenBluetoothSettings: () -> Unit = {},
    onSharedToast: (String, Boolean) -> Unit = { _, _ -> },
    onDismiss: () -> Unit
) {
    val context = LocalContext.current

    KasirModalDialog(
        title = "Detail Retur Supplier",
        subtitle = "${supplierReturn.returnNumber} • ${supplierReturn.id}",
        onDismiss = onDismiss
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Supplier", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                Text(
                    text = supplierReturn.supplierName.ifBlank { supplierReturn.supplierId },
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextPrimary,
                    fontWeight = FontWeight.SemiBold
                )
            }
            if (supplier != null && supplier.phone.isNotBlank()) {
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Telp Supplier", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    Text(
                        text = supplier.phone,
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = JetBrainsMono,
                        color = TextPrimary
                    )
                }
            }
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Referensi Faktur", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                Text(
                    text = supplierReturn.invoiceNumber.ifBlank { "Tanpa Faktur (SKU Supplier)" },
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = JetBrainsMono,
                    color = if (supplierReturn.invoiceNumber.isNotBlank()) InfoBlue else TextSecondary
                )
            }
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Tanggal Retur", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                Text(
                    text = FormatUtils.apiDateToDisplay(supplierReturn.returnDate.ifBlank { supplierReturn.createdAt }),
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = JetBrainsMono,
                    color = TextPrimary
                )
            }
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Diinput Oleh", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                Text(
                    text = supplierReturn.createdBy.ifBlank { "-" },
                    style = MaterialTheme.typography.bodySmall,
                    color = TextPrimary
                )
            }
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Penyelesaian Retur", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                when {
                    supplierReturn.settlementType.equals("DEBT_DEDUCTION", ignoreCase = true) -> {
                        StatusChip(
                            text = "Potong Hutang (${FormatUtils.formatRupiah(supplierReturn.debtDeductionAmount)})",
                            color = InfoBlue,
                            bgColor = InfoBlueBg
                        )
                    }
                    supplierReturn.recordAsExpenseRefund -> {
                        StatusChip(
                            text = "Refund (${supplierReturn.expenseId})",
                            color = NeonGreen,
                            bgColor = NeonGreenDim
                        )
                    }
                    else -> {
                        Text(
                            text = "Arsip & Potong Stok Saja",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted
                        )
                    }
                }
            }
            if (supplierReturn.reason.isNotBlank()) {
                Text(
                    text = "Alasan: ${supplierReturn.reason}",
                    style = MaterialTheme.typography.bodySmall,
                    color = WarningAmber,
                    fontWeight = FontWeight.Medium
                )
            }
            if (supplierReturn.notes.isNotBlank()) {
                Text(
                    text = "Catatan: ${supplierReturn.notes}",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }

            HorizontalDivider(color = BorderGlass, modifier = Modifier.padding(vertical = 4.dp))

            Text(
                text = "Rincian Barang (${supplierReturn.items.size} SKU • -${supplierReturn.totalQty} unit)",
                style = MaterialTheme.typography.labelLarge,
                color = TextPrimary,
                fontWeight = FontWeight.Bold
            )

            supplierReturn.items.forEach { item ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(SurfaceGlassBright)
                        .border(1.dp, BorderGlass, RoundedCornerShape(10.dp))
                        .padding(10.dp)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.productName,
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                            val unitMeta = if (item.resolvedConversionFactor > 1) {
                                "${item.sku.ifBlank { "-" }} • -${item.qty} ${item.unit} (-${item.resolvedBaseQty} dasar) x ${FormatUtils.formatRupiah(item.costPrice)}"
                            } else {
                                "${item.sku.ifBlank { "-" }} • -${item.qty} ${item.unit} x ${FormatUtils.formatRupiah(item.costPrice)}"
                            }
                            Text(
                                text = unitMeta,
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                        }
                        Text(
                            text = FormatUtils.formatRupiah(item.subtotal),
                            style = MaterialTheme.typography.labelLarge,
                            fontFamily = JetBrainsMono,
                            color = WarningAmber,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            HorizontalDivider(color = BorderGlass, modifier = Modifier.padding(vertical = 4.dp))

            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "TOTAL NILAI RETUR",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = FormatUtils.formatRupiah(supplierReturn.totalAmount),
                    style = MaterialTheme.typography.titleLarge,
                    fontFamily = JetBrainsMono,
                    color = WarningAmber,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(Modifier.height(4.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (bluetoothConfig.isConnected) NeonGreenDim else SurfaceGlassBright)
                    .border(
                        1.dp,
                        if (bluetoothConfig.isConnected) NeonGreenBorder else BorderGlass,
                        RoundedCornerShape(12.dp)
                    )
                    .clickable { onOpenBluetoothSettings() }
                    .padding(horizontal = 12.dp, vertical = 9.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(
                        imageVector = if (bluetoothConfig.isConnected) Icons.Rounded.BluetoothConnected else Icons.Rounded.Bluetooth,
                        contentDescription = null,
                        tint = if (bluetoothConfig.isConnected) NeonGreen else TextSecondary
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (bluetoothConfig.isConnected) {
                            "Printer BT: ${bluetoothConfig.deviceName} (${bluetoothConfig.paperWidthMm}mm)"
                        } else {
                            "Printer BT belum terhubung"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (bluetoothConfig.isConnected) NeonGreen else TextSecondary
                    )
                }
                Text(
                    text = "Atur",
                    style = MaterialTheme.typography.labelMedium,
                    color = NeonGreen,
                    fontWeight = FontWeight.Bold
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                GlassSecondaryButton(
                    text = "Bagikan",
                    icon = Icons.Rounded.Share,
                    onClick = {
                        val shared = ReceiptPrinter.shareSupplierReturn(
                            context = context,
                            supplierReturn = supplierReturn,
                            settings = storeSettings,
                            supplier = supplier
                        )
                        onSharedToast(
                            if (shared) "Bukti retur siap dibagikan."
                            else "Gagal membuat gambar bukti retur.",
                            shared
                        )
                    },
                    modifier = Modifier.weight(1f),
                    testTag = "share_supplier_return_button"
                )
                NeonPrimaryButton(
                    text = if (isPrintingBluetooth) "Mencetak..." else "Cetak Termal",
                    icon = Icons.Rounded.Print,
                    isLoading = isPrintingBluetooth,
                    onClick = {
                        if (bluetoothConfig.isConnected) {
                            onPrintBluetooth()
                        } else {
                            ReceiptPrinter.printThermalSupplierReturn(
                                context = context,
                                supplierReturn = supplierReturn,
                                settings = storeSettings,
                                supplier = supplier
                            )
                        }
                    },
                    modifier = Modifier.weight(1f),
                    testTag = "print_thermal_supplier_return_button"
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                GlassSecondaryButton(
                    text = "Bagikan PDF A4",
                    icon = Icons.Rounded.PictureAsPdf,
                    contentColor = NeonGreen,
                    borderColor = NeonGreenBorder,
                    onClick = {
                        val shared = ReceiptPrinter.shareA4SupplierReturnPdf(
                            context = context,
                            supplierReturn = supplierReturn,
                            settings = storeSettings,
                            supplier = supplier
                        )
                        onSharedToast(
                            if (shared) "PDF A4 retur siap dibagikan."
                            else "Gagal membuat file PDF A4 retur.",
                            shared
                        )
                    },
                    modifier = Modifier.weight(1f),
                    testTag = "share_a4_pdf_supplier_return_button"
                )
                GlassSecondaryButton(
                    text = "Cetak A4",
                    icon = Icons.Rounded.Print,
                    contentColor = NeonGreen,
                    borderColor = NeonGreenBorder,
                    onClick = {
                        ReceiptPrinter.printA4SupplierReturn(
                            context = context,
                            supplierReturn = supplierReturn,
                            settings = storeSettings,
                            supplier = supplier
                        )
                    },
                    modifier = Modifier.weight(1f),
                    testTag = "print_a4_supplier_return_button"
                )
            }
        }
    }
}
