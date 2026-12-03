package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.Branch
import com.example.data.model.PkmCalculationItem
import com.example.data.model.Product
import com.example.data.model.PurchaseOrder
import com.example.data.model.PurchaseOrderItemInput
import com.example.data.model.StoreSettings
import com.example.data.model.Supplier
import com.example.util.DocumentPrintTarget
import com.example.ui.components.DangerButton
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassSecondaryButton
import com.example.ui.components.KasirModalDialog
import com.example.ui.components.KasirTextField
import com.example.ui.components.NeonPrimaryButton
import com.example.ui.components.StatusChip
import com.example.ui.theme.BgElevated
import com.example.ui.theme.BorderGlass
import com.example.ui.theme.DangerRed
import com.example.ui.theme.DangerRedBg
import com.example.ui.theme.InfoBlue
import com.example.ui.theme.InfoBlueBg
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.NeonGreen
import com.example.ui.theme.NeonGreenBorder
import com.example.ui.theme.NeonGreenDim
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningAmberBg
import com.example.util.FormatUtils

@Composable
fun PurchaseOrderListModal(
    purchaseOrders: List<PurchaseOrder>,
    activeBranchId: String,
    isOwner: Boolean,
    isLoading: Boolean,
    onRefresh: () -> Unit,
    onCreateClick: () -> Unit,
    onOpenConsolidate: () -> Unit = {},
    onSelectPo: (PurchaseOrder) -> Unit,
    onDismiss: () -> Unit
) {
    var statusFilter by remember { mutableStateOf("ALL") }
    val filtered = remember(purchaseOrders, statusFilter) {
        when (statusFilter) {
            "ALL" -> purchaseOrders
            "BKL_DRAFT_SUPPLIER" -> purchaseOrders.filter {
                it.isBklPo || it.status.equals("BKL_DRAFT_SUPPLIER", ignoreCase = true) || it.poType.contains("BKL", ignoreCase = true)
            }
            else -> purchaseOrders.filter { it.status.equals(statusFilter, ignoreCase = true) }
        }
    }

    KasirModalDialog(
        title = "Purchase Order (PO) Cabang",
        subtitle = if (isOwner) "Persetujuan DC, gabung PO Induk & kirim stok ke cabang" else "Daftar pengajuan PO & penerimaan barang cabang",
        onDismiss = onDismiss
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            NeonPrimaryButton(
                text = "Buat PO Manual",
                icon = Icons.Rounded.Add,
                onClick = onCreateClick,
                modifier = Modifier.weight(1f),
                testTag = "po_create_button"
            )
            GlassSecondaryButton(
                text = "Muat Ulang",
                icon = Icons.Rounded.Refresh,
                onClick = onRefresh,
                testTag = "po_refresh_button"
            )
        }
        if (isOwner) {
            Spacer(Modifier.height(8.dp))
            GlassSecondaryButton(
                text = "Gabung PO Cabang -> Draft PO Induk",
                icon = Icons.Rounded.LocalShipping,
                contentColor = InfoBlue,
                borderColor = InfoBlue.copy(alpha = 0.45f),
                onClick = onOpenConsolidate,
                modifier = Modifier.fillMaxWidth(),
                testTag = "po_consolidate_button"
            )
        }

        Spacer(Modifier.height(10.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
        ) {
            listOf(
                "ALL" to "Semua (${purchaseOrders.size})",
                "BKL_DRAFT_SUPPLIER" to "BKL Supplier (${purchaseOrders.count { it.isBklPo || it.status == "BKL_DRAFT_SUPPLIER" }})",
                "SUBMITTED" to "Menunggu DC (${purchaseOrders.count { it.status == "SUBMITTED" }})",
                "CONSOLIDATED_TO_DC" to "PO Induk (${purchaseOrders.count { it.status == "CONSOLIDATED_TO_DC" }})",
                "READY_TO_DISPATCH" to "Siap Kirim (${purchaseOrders.count { it.status == "READY_TO_DISPATCH" }})",
                "APPROVED_IN_TRANSIT" to "Dikirim (${purchaseOrders.count { it.status == "APPROVED_IN_TRANSIT" }})",
                "RECEIVED" to "Diterima",
                "REJECTED" to "Ditolak"
            ).forEach { (key, label) ->
                val selected = statusFilter == key
                Box(
                    modifier = Modifier
                        .heightIn(min = 38.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (selected) NeonGreenDim else BgElevated)
                        .border(1.dp, if (selected) NeonGreenBorder else BorderGlass, RoundedCornerShape(10.dp))
                        .clickable { statusFilter = key }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (selected) NeonGreen else TextSecondary
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        if (isLoading && purchaseOrders.isEmpty()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp)
            ) {
                CircularProgressIndicator(color = NeonGreen, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(10.dp))
                Text("Memuat daftar PO...", color = TextSecondary)
            }
        } else if (filtered.isEmpty()) {
            EmptyStateCard(
                icon = Icons.Rounded.ReceiptLong,
                title = "Belum Ada Purchase Order",
                subtitle = "PO otomatis dibuat saat tutup toko (EOD) sesuai PKM, atau buat PO manual di atas."
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                filtered.forEach { po ->
                    val isBkl = po.isBklPo || po.status.equals("BKL_DRAFT_SUPPLIER", ignoreCase = true) || po.poType.contains("BKL", ignoreCase = true)
                    val (stLabel, stColor, stBg) = when (po.status.uppercase()) {
                        "BKL_DRAFT_SUPPLIER" -> Triple("DRAFT BKL -> SUPPLIER", WarningAmber, WarningAmberBg)
                        "SUBMITTED" -> Triple("MENUNGGU DC", WarningAmber, WarningAmberBg)
                        "CONSOLIDATED_TO_DC" -> Triple("GABUNG PO INDUK", InfoBlue, InfoBlueBg)
                        "READY_TO_DISPATCH" -> Triple("SIAP KIRIM DC", NeonGreen, NeonGreenDim)
                        "APPROVED_IN_TRANSIT" -> Triple("DIKIRIM • DRAFT DC", InfoBlue, InfoBlueBg)
                        "RECEIVED" -> Triple("DITERIMA", NeonGreen, NeonGreenDim)
                        else -> Triple("DITOLAK", DangerRed, DangerRedBg)
                    }
                    val typeLabel = when (po.poType.uppercase()) {
                        "AUTO_EOD_BKL" -> "AUTO BKL"
                        "MANUAL_BKL" -> "MANUAL BKL"
                        "AUTO_EOD" -> "AUTO EOD"
                        else -> "MANUAL"
                    }
                    val actionNeeded = (isOwner && po.status in setOf("SUBMITTED", "READY_TO_DISPATCH")) ||
                        ((isOwner || po.branchId == activeBranchId) && po.status in setOf("APPROVED_IN_TRANSIT", "BKL_DRAFT_SUPPLIER"))
                    GlassCard(
                        highlighted = actionNeeded,
                        onClick = { onSelectPo(po) },
                        modifier = Modifier.fillMaxWidth().testTag("po_card_${po.id}")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(po.poNumber, style = MaterialTheme.typography.titleSmall, fontFamily = JetBrainsMono, color = TextPrimary)
                                StatusChip(
                                    text = typeLabel,
                                    color = if (isBkl) WarningAmber else if (po.poType == "AUTO_EOD") NeonGreen else InfoBlue,
                                    bgColor = if (isBkl) WarningAmberBg else if (po.poType == "AUTO_EOD") NeonGreenDim else InfoBlueBg
                                )
                            }
                            StatusChip(text = stLabel, color = stColor, bgColor = stBg)
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "${po.branchName.ifBlank { po.branchId }} • ${po.supplierName.ifBlank { "Supplier Umum" }}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextPrimary,
                            fontWeight = FontWeight.Medium
                        )
                        Spacer(Modifier.height(4.dp))
                        Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Text("${po.items.size} SKU • ${po.totalOrderedQty} unit", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                            Text(FormatUtils.formatRupiah(po.totalEstimatedAmount), style = MaterialTheme.typography.labelMedium, fontFamily = JetBrainsMono, color = NeonGreen)
                        }
                        if (po.masterPoNumber.isNotBlank() || po.transferNumber.isNotBlank()) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = listOfNotNull(
                                    po.masterPoNumber.takeIf { it.isNotBlank() }?.let { "Induk: $it" },
                                    po.transferNumber.takeIf { it.isNotBlank() }?.let { "Draft Kiriman: $it" }
                                ).joinToString(" • "),
                                style = MaterialTheme.typography.labelSmall,
                                color = InfoBlue
                            )
                        }
                        if (po.belowMinNoteWarning.isNotBlank()) {
                            Spacer(Modifier.height(4.dp))
                            Text(po.belowMinNoteWarning, style = MaterialTheme.typography.labelSmall, color = WarningAmber)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CreatePurchaseOrderModal(
    branches: List<Branch>,
    activeBranchId: String,
    isOwner: Boolean,
    suppliers: List<Supplier>,
    products: List<Product>,
    pkmSuggestions: List<PkmCalculationItem>,
    isSubmitting: Boolean,
    onSubmit: (branchId: String, supplierId: String, items: List<PurchaseOrderItemInput>, notes: String) -> Unit,
    onDismiss: () -> Unit
) {
    val activeBranches = remember(branches) { branches.filter { it.isActive } }
    var branchId by remember(activeBranchId) { mutableStateOf(activeBranchId.ifBlank { activeBranches.firstOrNull()?.id.orEmpty() }) }
    var supplierId by remember(suppliers) { mutableStateOf(suppliers.firstOrNull { it.isActive }?.id.orEmpty()) }
    var searchQuery by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    val qtyMap = remember { mutableStateMapOf<String, Int>() }

    val selectedSupplier = suppliers.firstOrNull { it.id == supplierId }
    val suggMap = remember(pkmSuggestions) { pkmSuggestions.associateBy { it.productId } }
    val filteredProducts = remember(products, searchQuery, selectedSupplier) {
        val q = searchQuery.trim().lowercase()
        val supProdIds = selectedSupplier?.productIds?.toSet().orEmpty()
        products.filter { p ->
            val matchQ = q.isBlank() || p.name.lowercase().contains(q) || p.sku.lowercase().contains(q)
            val matchSup = supProdIds.isEmpty() || p.id in supProdIds
            p.isActive && matchQ && matchSup
        }.take(60)
    }
    val prodById = remember(products) { products.associateBy { it.id } }
    val poInputs = qtyMap.entries.filter { it.value > 0 }.map { (pid, q) ->
        PurchaseOrderItemInput(productId = pid, orderedQty = q, unitCostPrice = prodById[pid]?.costPrice ?: 0.0)
    }
    val estTotalAmt = poInputs.sumOf { it.orderedQty * it.unitCostPrice }
    val estTotalQty = poInputs.sumOf { it.orderedQty }

    KasirModalDialog(
        title = "Buat Purchase Order (PO)",
        subtitle = "Pesanan akan dikirim ke Owner untuk persetujuan & alokasi pengiriman",
        onDismiss = onDismiss
    ) {
        if (isOwner && activeBranches.isNotEmpty()) {
            Text("Cabang Tujuan PO", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
            Spacer(Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
                activeBranches.forEach { b ->
                    val selected = branchId == b.id
                    Box(
                        modifier = Modifier
                            .heightIn(min = 38.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (selected) NeonGreenDim else BgElevated)
                            .border(1.dp, if (selected) NeonGreenBorder else BorderGlass, RoundedCornerShape(10.dp))
                            .clickable { branchId = b.id }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Text("${b.code} • ${b.name}", style = MaterialTheme.typography.labelMedium, color = if (selected) NeonGreen else TextPrimary)
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }

        Text("Pilih Supplier", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
        Spacer(Modifier.height(4.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
            suppliers.filter { it.isActive }.forEach { sup ->
                val selected = supplierId == sup.id
                Box(
                    modifier = Modifier
                        .heightIn(min = 38.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (selected) InfoBlueBg else BgElevated)
                        .border(1.dp, if (selected) InfoBlue else BorderGlass, RoundedCornerShape(10.dp))
                        .clickable { supplierId = sup.id }
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Text(sup.name, style = MaterialTheme.typography.labelMedium, color = if (selected) InfoBlue else TextPrimary)
                }
            }
        }
        if (selectedSupplier != null && (selectedSupplier.minOrderAmount > 0.0 || selectedSupplier.minOrderQty > 0)) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Min. Nota Supplier: Rp ${selectedSupplier.minOrderAmount.toInt()} • Min. Qty: ${selectedSupplier.minOrderQty} • Lead Time: ${selectedSupplier.leadTimeDays}h",
                style = MaterialTheme.typography.labelSmall,
                color = WarningAmber
            )
        }

        if (pkmSuggestions.any { it.suggestedOrderQty > 0 }) {
            Spacer(Modifier.height(8.dp))
            GlassSecondaryButton(
                text = "Isi Otomatis dari Saran PKM",
                icon = Icons.Rounded.AutoAwesome,
                onClick = {
                    val allowedIds = selectedSupplier?.productIds?.toSet().orEmpty()
                    pkmSuggestions.filter {
                        it.suggestedOrderQty > 0 && (allowedIds.isEmpty() || it.productId in allowedIds)
                    }.forEach { qtyMap[it.productId] = it.suggestedOrderQty }
                },
                modifier = Modifier.fillMaxWidth(),
                testTag = "po_autofill_pkm_button"
            )
        }

        Spacer(Modifier.height(8.dp))
        KasirTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            label = "Cari Produk / SKU",
            leadingIcon = Icons.Rounded.Search
        )
        Spacer(Modifier.height(8.dp))
        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth().heightIn(min = 120.dp, max = 240.dp)
        ) {
            items(filteredProducts, key = { it.id }) { prod ->
                val sugg = suggMap[prod.id]
                val qty = qtyMap[prod.id] ?: 0
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (qty > 0) NeonGreenDim.copy(alpha = 0.4f) else BgElevated)
                        .border(1.dp, if (qty > 0) NeonGreenBorder else BorderGlass, RoundedCornerShape(12.dp))
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(prod.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                            StatusChip(
                                text = if (prod.isBkl) "BKL" else "DC",
                                color = if (prod.isBkl) WarningAmber else InfoBlue,
                                bgColor = if (prod.isBkl) WarningAmberBg else InfoBlueBg
                            )
                        }
                        Text(
                            text = "Stok ${prod.stock} • PKM ${sugg?.recommendedPkmQty ?: prod.pkmQty} • Minor ${prod.minorQty}" +
                                if ((sugg?.suggestedOrderQty ?: 0) > 0) " • Saran ${sugg?.suggestedOrderQty}" else "",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    KasirTextField(
                        value = if (qty == 0) "" else qty.toString(),
                        onValueChange = { raw ->
                            val v = raw.filter { it.isDigit() }.toIntOrNull() ?: 0
                            if (v <= 0) qtyMap.remove(prod.id) else qtyMap[prod.id] = v
                        },
                        label = "PO",
                        placeholder = "0",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.width(86.dp)
                    )
                }
            }
        }

        val hasDcPicked = poInputs.any { prodById[it.productId]?.isBkl != true }
        val hasBklPicked = poInputs.any { prodById[it.productId]?.isBkl == true }
        if (hasDcPicked && hasBklPicked) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Item DC & BKL otomatis dipisah menjadi 2 Draft PO (PO ke DC + Draft PO BKL Cabang ke Supplier).",
                style = MaterialTheme.typography.labelSmall,
                color = InfoBlue
            )
        } else if (hasBklPicked) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Item BKL akan membuat Draft PO BKL Cabang langsung ke Supplier (tidak dikirim ke DC).",
                style = MaterialTheme.typography.labelSmall,
                color = WarningAmber
            )
        }

        if (selectedSupplier != null && ((selectedSupplier.minOrderAmount > 0.0 && estTotalAmt < selectedSupplier.minOrderAmount) ||
                (selectedSupplier.minOrderQty > 0 && estTotalQty < selectedSupplier.minOrderQty)) && poInputs.isNotEmpty()
        ) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Peringatan: Total PO ($estTotalQty unit, ${FormatUtils.formatRupiah(estTotalAmt)}) masih di bawah minimal nota supplier.",
                style = MaterialTheme.typography.labelSmall,
                color = WarningAmber
            )
        }

        Spacer(Modifier.height(8.dp))
        KasirTextField(
            value = notes,
            onValueChange = { notes = it.take(200) },
            label = "Catatan PO (Opsional)"
        )
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            GlassSecondaryButton(text = "Batal", onClick = onDismiss, modifier = Modifier.weight(1f))
            NeonPrimaryButton(
                text = "Ajukan PO (${FormatUtils.formatRupiah(estTotalAmt)})",
                enabled = branchId.isNotBlank() && poInputs.isNotEmpty() && !isSubmitting,
                isLoading = isSubmitting,
                onClick = { onSubmit(branchId, supplierId, poInputs, notes) },
                modifier = Modifier.weight(1.5f),
                testTag = "po_submit_button"
            )
        }
    }
}

@Composable
fun PurchaseOrderDetailModal(
    po: PurchaseOrder,
    activeBranchId: String,
    isOwner: Boolean,
    isSubmitting: Boolean,
    storeSettings: StoreSettings = StoreSettings(),
    onFeedbackToast: (String, Boolean) -> Unit = { _, _ -> },
    onApprove: (String) -> Unit,
    onDispatchFromDc: (String) -> Unit = {},
    onReject: (String, String) -> Unit,
    onReceive: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var rejectReason by remember { mutableStateOf("") }
    val isBklPo = po.isBklPo || po.status.equals("BKL_DRAFT_SUPPLIER", ignoreCase = true) || po.poType.contains("BKL", ignoreCase = true)
    val (stLabel, stColor, stBg) = when (po.status.uppercase()) {
        "BKL_DRAFT_SUPPLIER" -> Triple("DRAFT BKL -> SUPPLIER", WarningAmber, WarningAmberBg)
        "SUBMITTED" -> Triple("MENUNGGU PERSETUJUAN DC", WarningAmber, WarningAmberBg)
        "CONSOLIDATED_TO_DC" -> Triple("DIGABUNG KE PO INDUK DC", InfoBlue, InfoBlueBg)
        "READY_TO_DISPATCH" -> Triple("STOK DC READY • SIAP KIRIM", NeonGreen, NeonGreenDim)
        "APPROVED_IN_TRANSIT" -> Triple("DISETUJUI • DALAM PERJALANAN", InfoBlue, InfoBlueBg)
        "RECEIVED" -> Triple("BARANG DITERIMA", NeonGreen, NeonGreenDim)
        else -> Triple("DITOLAK", DangerRed, DangerRedBg)
    }
    val typeChipLabel = when (po.poType.uppercase()) {
        "AUTO_EOD_BKL" -> "AUTO EOD BKL"
        "MANUAL_BKL" -> "MANUAL BKL"
        "AUTO_EOD" -> "AUTO EOD"
        else -> "MANUAL"
    }

    KasirModalDialog(
        title = po.poNumber,
        subtitle = "${po.branchName} • ${po.supplierName.ifBlank { if (isBklPo) "Supplier BKL" else "Supplier Umum" }}",
        onDismiss = onDismiss
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            StatusChip(text = stLabel, color = stColor, bgColor = stBg)
            StatusChip(
                text = typeChipLabel,
                color = if (isBklPo) WarningAmber else if (po.poType == "AUTO_EOD") NeonGreen else InfoBlue,
                bgColor = if (isBklPo) WarningAmberBg else if (po.poType == "AUTO_EOD") NeonGreenDim else InfoBlueBg
            )
        }
        Spacer(Modifier.height(10.dp))

        if (po.belowMinNoteWarning.isNotBlank()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(WarningAmberBg)
                    .border(1.dp, WarningAmber.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                    .padding(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Warning, contentDescription = "Peringatan minimal order", tint = WarningAmber, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(po.belowMinNoteWarning, style = MaterialTheme.typography.bodySmall, color = WarningAmber)
                }
            }
            Spacer(Modifier.height(10.dp))
        }

        GlassCard(modifier = Modifier.fillMaxWidth()) {
            StoreDayMetricRow("Tanggal PO", FormatUtils.apiDateToDisplay(po.poDate))
            StoreDayMetricRow("Dibuat Oleh", "${po.createdBy} (${po.createdAt})")
            if (po.approvedAt.isNotBlank()) StoreDayMetricRow("Diproses DC / Owner", "${po.approvedBy} (${po.approvedAt})", valueColor = InfoBlue)
            if (po.masterPoNumber.isNotBlank()) StoreDayMetricRow("PO Induk DC", po.masterPoNumber, valueColor = InfoBlue)
            if (po.transferNumber.isNotBlank()) StoreDayMetricRow("No. Draft Kiriman DC", po.transferNumber, valueColor = NeonGreen)
            if (po.receivedAt.isNotBlank()) StoreDayMetricRow("Diterima Cabang", "${po.receivedBy} (${po.receivedAt})", valueColor = NeonGreen)
            if (po.rejectedAt.isNotBlank()) StoreDayMetricRow("Ditolak", "${po.rejectedBy}: ${po.rejectReason}", valueColor = DangerRed)
            if (po.notes.isNotBlank()) StoreDayMetricRow("Catatan", po.notes)
            HorizontalDivider(color = BorderGlass, modifier = Modifier.padding(vertical = 6.dp))
            StoreDayMetricRow("Total Order", "${po.totalOrderedQty} unit • ${FormatUtils.formatRupiah(po.totalEstimatedAmount)}", valueColor = NeonGreen, bold = true)
        }

        Spacer(Modifier.height(10.dp))
        Text("Item Pesanan (${po.items.size} SKU)", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
        Spacer(Modifier.height(6.dp))
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            po.items.forEach { item ->
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.productName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = TextPrimary)
                            Text(
                                text = "PKM ${item.pkmQty} • Stok+Transit ${item.currentStock + item.inTransitQty} • Butuhkan ${item.needQty} • Minor ${item.minorQty}",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("${item.orderedQty} ${item.unit}", style = MaterialTheme.typography.titleSmall, fontFamily = JetBrainsMono, color = NeonGreen)
                            Text(FormatUtils.formatRupiah(item.estimatedSubtotal), style = MaterialTheme.typography.labelSmall, fontFamily = JetBrainsMono, color = TextSecondary)
                        }
                    }
                }
            }
        }

        if (po.skippedItems.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Text("Dilewati Karena Di Bawah Minor (${po.skippedItems.size} SKU)", style = MaterialTheme.typography.labelMedium, color = WarningAmber)
            Spacer(Modifier.height(4.dp))
            po.skippedItems.forEach { sk ->
                Text("• ${sk.productName}: ${sk.skipReason}", style = MaterialTheme.typography.labelSmall, color = TextMuted)
            }
        }

        Spacer(Modifier.height(12.dp))
        Text("Cetak / Bagikan Dokumen PO", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
        Spacer(Modifier.height(6.dp))
        LogisticsPrintActionRow(
            target = DocumentPrintTarget.PurchaseOrderDoc(po),
            storeSettings = storeSettings,
            onFeedbackToast = onFeedbackToast,
            testTagPrefix = "po_detail_print"
        )

        val canDispatchFromDc = isOwner &&
            !isBklPo &&
            po.status.uppercase() in setOf("SUBMITTED", "READY_TO_DISPATCH", "CONSOLIDATED_TO_DC") &&
            po.transferId.isBlank()
        if (canDispatchFromDc) {
            Spacer(Modifier.height(12.dp))
            NeonPrimaryButton(
                text = "Kirim Draft dari Stok DC (Kunci Reserved)",
                icon = Icons.Rounded.LocalShipping,
                isLoading = isSubmitting,
                onClick = { onDispatchFromDc(po.id) },
                modifier = Modifier.fillMaxWidth(),
                testTag = "po_dispatch_dc_button"
            )
        }

        if (isOwner && !isBklPo && po.status in setOf("SUBMITTED", "READY_TO_DISPATCH")) {
            Spacer(Modifier.height(8.dp))
            KasirTextField(
                value = rejectReason,
                onValueChange = { rejectReason = it.take(160) },
                label = "Alasan Penolakan (Jika ditolak)",
                testTag = "po_reject_reason_input"
            )
            Spacer(Modifier.height(8.dp))
            DangerButton(
                text = "Tolak PO",
                icon = Icons.Rounded.Cancel,
                isLoading = isSubmitting,
                onClick = { onReject(po.id, rejectReason) },
                modifier = Modifier.fillMaxWidth(),
                testTag = "po_reject_button"
            )
        }

        val canReceivePo = (po.status == "APPROVED_IN_TRANSIT" || po.status == "BKL_DRAFT_SUPPLIER" || (isBklPo && po.status == "SUBMITTED")) &&
            (isOwner || po.branchId == activeBranchId)
        if (canReceivePo) {
            Spacer(Modifier.height(12.dp))
            NeonPrimaryButton(
                text = if (isBklPo) {
                    "Simpan Receipt PO BKL (Supplier -> Stok ${po.branchName})"
                } else {
                    "Simpan Draft (Receipt) PO ke Stok ${po.branchName}"
                },
                icon = Icons.Rounded.CheckCircle,
                isLoading = isSubmitting,
                onClick = { onReceive(po.id) },
                modifier = Modifier.fillMaxWidth(),
                testTag = "po_receive_button"
            )
        }
    }
}
