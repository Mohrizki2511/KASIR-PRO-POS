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
import androidx.compose.material.icons.rounded.AssignmentReturn
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.VerifiedUser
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
import com.example.data.model.BranchReturn
import com.example.data.model.BranchReturnInputItem
import com.example.data.model.Product
import com.example.data.model.StockTransfer
import com.example.data.model.StoreSettings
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
fun BranchReturnListModal(
    returns: List<BranchReturn>,
    activeBranchId: String,
    isOwner: Boolean,
    isDcManager: Boolean,
    isHeadOfficeBranch: Boolean,
    isLoading: Boolean,
    onRefresh: () -> Unit,
    onCreateClick: () -> Unit,
    onSelectReturn: (BranchReturn) -> Unit,
    onDismiss: () -> Unit
) {
    var statusFilter by remember { mutableStateOf("ALL") }
    val filtered = remember(returns, statusFilter) {
        when (statusFilter) {
            "ALL" -> returns
            "NEED_ACTION" -> returns.filter {
                it.status in setOf("PENDING_BTA_AUTH", "DRAFT_AT_DC", "REJECTED_DRAFT_TO_STORE", "DISPUTED_BACK_TO_DC")
            }
            "RESOLVED" -> returns.filter {
                it.status in setOf(
                    "RECEIVED_AT_DC",
                    "BL_SAVED_AT_BRANCH",
                    "RESOLVED_STORE_ACCEPTED",
                    "OWNER_RESOLVED_DC_WIN",
                    "OWNER_RESOLVED_STORE_WIN"
                )
            }
            else -> returns.filter { it.status.equals(statusFilter, ignoreCase = true) }
        }
    }

    KasirModalDialog(
        title = "Retur Cabang ke DC (2 Arah)",
        subtitle = "BTA (1x24 jam), BRP (Rusak), BL (Lebih), BKE (Expired). Semua menjadi Draft dulu di DC sebelum di-Receipt atau Tolak Retur.",
        onDismiss = onDismiss
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            if (!isHeadOfficeBranch || isOwner) {
                NeonPrimaryButton(
                    text = "Buat Retur ke DC",
                    icon = Icons.Rounded.Add,
                    onClick = onCreateClick,
                    modifier = Modifier.weight(1f),
                    testTag = "branch_return_create_button"
                )
            }
            GlassSecondaryButton(
                text = "Muat Ulang",
                icon = Icons.Rounded.Refresh,
                onClick = onRefresh,
                modifier = if (!isHeadOfficeBranch || isOwner) Modifier else Modifier.fillMaxWidth(),
                testTag = "branch_return_refresh_button"
            )
        }

        Spacer(Modifier.height(10.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
        ) {
            listOf(
                "ALL" to "Semua (${returns.size})",
                "PENDING_BTA_AUTH" to "Izin BTA >24j (${returns.count { it.status == "PENDING_BTA_AUTH" }})",
                "DRAFT_AT_DC" to "Draft di DC (${returns.count { it.status == "DRAFT_AT_DC" }})",
                "REJECTED_DRAFT_TO_STORE" to "Tolak Retur (${returns.count { it.status == "REJECTED_DRAFT_TO_STORE" }})",
                "DISPUTED_BACK_TO_DC" to "Sengketa (${returns.count { it.status == "DISPUTED_BACK_TO_DC" }})",
                "RESOLVED" to "Selesai"
            ).forEach { (key, label) ->
                CategoryChip(
                    label = label,
                    selected = statusFilter == key,
                    onClick = { statusFilter = key }
                )
            }
        }
        Spacer(Modifier.height(10.dp))

        if (isLoading && returns.isEmpty()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp)
            ) {
                CircularProgressIndicator(color = NeonGreen, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(8.dp))
                Text("Memuat daftar retur cabang...", color = TextSecondary)
            }
        } else if (filtered.isEmpty()) {
            EmptyStateCard(
                icon = Icons.Rounded.AssignmentReturn,
                title = "Belum Ada Retur Cabang ke DC",
                subtitle = "Buat retur BTA, BRP, BL (memakai No. Referensi Faktur Draft DC) atau BKE (barang expired tanpa no. referensi)."
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                filtered.forEach { ret ->
                    val (stLabel, stColor, stBg) = branchReturnStatusStyle(ret.status)
                    val actionNeeded = (isDcManager && ret.status in setOf("PENDING_BTA_AUTH", "DRAFT_AT_DC", "DISPUTED_BACK_TO_DC")) ||
                        ((isOwner || ret.branchId == activeBranchId) && ret.status == "REJECTED_DRAFT_TO_STORE")
                    GlassCard(
                        highlighted = actionNeeded,
                        onClick = { onSelectReturn(ret) },
                        modifier = Modifier.fillMaxWidth().testTag("branch_return_card_${ret.id}")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(ret.returnNumber, style = MaterialTheme.typography.titleSmall, fontFamily = JetBrainsMono, color = TextPrimary)
                                StatusChip(
                                    text = ret.returnCode,
                                    color = if (ret.returnCode in setOf("BRP", "BKE")) DangerRed else InfoBlue,
                                    bgColor = if (ret.returnCode in setOf("BRP", "BKE")) DangerRedBg else InfoBlueBg
                                )
                            }
                            StatusChip(text = stLabel, color = stColor, bgColor = stBg)
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "${ret.branchName} -> ${ret.dcBranchName.ifBlank { "DC" }}" +
                                if (ret.refTransferNumber.isNotBlank()) " • Ref: ${ret.refTransferNumber}" else " • Tanpa Ref (Expired)",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextPrimary
                        )
                        Text(
                            text = "${ret.items.size} SKU • ${ret.totalQty} unit • HPP ${FormatUtils.formatRupiah(ret.totalCostValue)}",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = JetBrainsMono,
                            color = NeonGreen
                        )
                        if (ret.isOver24h && ret.status == "PENDING_BTA_AUTH") {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "BTA > 1x24 jam: menunggu otorisasi Owner / Admin DC",
                                style = MaterialTheme.typography.labelSmall,
                                color = WarningAmber
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CreateBranchReturnModal(
    branches: List<Branch>,
    activeBranchId: String,
    isDcManager: Boolean,
    transfers: List<StockTransfer>,
    products: List<Product>,
    isSubmitting: Boolean,
    onSubmit: (
        branchId: String,
        returnCode: String,
        blCondition: String,
        refTransferId: String,
        items: List<BranchReturnInputItem>,
        notes: String
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val retailBranches = remember(branches) { branches.filter { it.isActive && !it.isHeadOffice } }
    var branchId by remember(activeBranchId, retailBranches) {
        val defaultId = activeBranchId.takeIf { id -> retailBranches.any { it.id == id } }
            ?: retailBranches.firstOrNull()?.id
            ?: activeBranchId
        mutableStateOf(defaultId)
    }
    var returnCode by remember { mutableStateOf("BTA") }
    var blCondition by remember { mutableStateOf("RETURN_TO_DC") }
    var refTransferId by remember { mutableStateOf("") }
    var searchQuery by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    val qtyMap = remember { mutableStateMapOf<String, Int>() }
    val reasonMap = remember { mutableStateMapOf<String, String>() }

    val branchReceivedTransfers = remember(transfers, branchId) {
        transfers.filter {
            it.status.equals("RECEIVED", ignoreCase = true) && it.targetBranchId == branchId
        }
    }
    val selectedTransfer = remember(branchReceivedTransfers, refTransferId) {
        branchReceivedTransfers.firstOrNull { it.id == refTransferId }
            ?: branchReceivedTransfers.firstOrNull()?.also {
                if (refTransferId.isBlank() && returnCode != "BKE") refTransferId = it.id
            }
    }
    val isBtaOver24h = remember(returnCode, selectedTransfer) {
        if (returnCode != "BTA" || selectedTransfer == null) false
        else {
            val recMs = selectedTransfer.receiptTimestampMillis.takeIf { it > 0L }
                ?: FormatUtils.parseTimestampMillis(selectedTransfer.receivedAt)
            recMs > 0L && (System.currentTimeMillis() - recMs) > 86_400_000L
        }
    }

    val filteredProducts = remember(products, searchQuery, selectedTransfer, returnCode) {
        val q = searchQuery.trim().lowercase()
        val refProductIds = if (returnCode in setOf("BTA", "BRP", "BL") && selectedTransfer != null) {
            selectedTransfer.items.map { it.productId }.toSet()
        } else emptySet()
        products.filter { p ->
            val matchRef = refProductIds.isEmpty() || p.id in refProductIds
            val matchQ = q.isBlank() || p.name.lowercase().contains(q) || p.sku.lowercase().contains(q)
            p.isActive && matchRef && matchQ
        }.take(60)
    }
    val prodById = remember(products) { products.associateBy { it.id } }
    val inputs = qtyMap.entries.filter { it.value > 0 }.map { (pid, qty) ->
        BranchReturnInputItem(
            productId = pid,
            qty = qty,
            unitCostPrice = prodById[pid]?.costPrice ?: 0.0,
            reason = reasonMap[pid].orEmpty()
        )
    }

    KasirModalDialog(
        title = "Buat Retur Cabang ke DC",
        subtitle = "BTA/BRP/BL wajib pakai No. Referensi Faktur Draft; BKE tanpa referensi",
        onDismiss = onDismiss
    ) {
        if (isDcManager && retailBranches.isNotEmpty()) {
            Text("Cabang Pengirim Retur", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
            Spacer(Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
                retailBranches.forEach { b ->
                    CategoryChip("${b.code} • ${b.name}", branchId == b.id) {
                        branchId = b.id
                        refTransferId = ""
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }

        Text("Jenis / Kode Retur*", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
        Spacer(Modifier.height(4.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
            listOf(
                "BTA" to "BTA • Tidak Ada",
                "BRP" to "BRP • Rusak Kirim",
                "BL" to "BL • Barang Lebih",
                "BKE" to "BKE • Expired"
            ).forEach { (code, label) ->
                CategoryChip(label, returnCode == code) {
                    returnCode = code
                    qtyMap.clear()
                }
            }
        }

        val ruleNote = when (returnCode) {
            "BTA" -> "BTA: Simpan draft pengiriman ke stok cabang dulu, lalu retur dengan Ref Faktur Draft (maks 1x24 jam; >24 jam butuh otorisasi Owner/Admin DC)."
            "BRP" -> "BRP: Barang rusak saat pengiriman DC. Jika di-Receipt DC, masuk ke Bad Stock DC (bukan stok siap jual)."
            "BL" -> "BL: Barang Lebih dari kiriman DC. Pilih Simpan di Cabang (potong stok DC) atau Retur ke DC (tambah stok DC setelah Receipt)."
            else -> "BKE: Barang Expired dari toko. Tanpa No. Referensi Faktur. Jika di-Receipt DC, masuk ke Bad Stock DC."
        }
        Spacer(Modifier.height(6.dp))
        Text(ruleNote, style = MaterialTheme.typography.labelSmall, color = InfoBlue)

        if (returnCode == "BL") {
            Spacer(Modifier.height(8.dp))
            Text("Perlakuan Barang Lebih (BL)*", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
            Spacer(Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                CategoryChip("Retur ke DC (+Stok DC)", blCondition == "RETURN_TO_DC") { blCondition = "RETURN_TO_DC" }
                CategoryChip("Simpan Cabang (-Stok DC)", blCondition == "SAVE_AT_BRANCH") { blCondition = "SAVE_AT_BRANCH" }
            }
        }

        if (returnCode != "BKE") {
            Spacer(Modifier.height(8.dp))
            Text("No. Referensi Faktur Draft Kiriman DC (Sudah Receipt)*", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
            Spacer(Modifier.height(4.dp))
            if (branchReceivedTransfers.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(WarningAmberBg)
                        .border(1.dp, WarningAmber.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                        .padding(10.dp)
                ) {
                    Text(
                        text = "Cabang ini belum memiliki Faktur Draft Kiriman DC berstatus RECEIVED. Lakukan Simpan Draft (Receipt) kiriman DC terlebih dahulu.",
                        style = MaterialTheme.typography.labelSmall,
                        color = WarningAmber
                    )
                }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
                    branchReceivedTransfers.forEach { trf ->
                        CategoryChip(
                            label = "${trf.transferNumber} (${FormatUtils.apiDateToDisplay(trf.transferDate)})",
                            selected = selectedTransfer?.id == trf.id,
                            onClick = { refTransferId = trf.id }
                        )
                    }
                }
            }
            if (isBtaOver24h) {
                Spacer(Modifier.height(6.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(WarningAmberBg)
                        .border(1.dp, WarningAmber.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                        .padding(8.dp)
                ) {
                    Icon(Icons.Rounded.Warning, contentDescription = "Peringatan batas 24 jam", tint = WarningAmber, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Faktur ini sudah melewati 1x24 jam sejak Receipt. Retur BTA tetap dapat diajukan dengan status Menunggu Otorisasi Owner/Admin DC.",
                        style = MaterialTheme.typography.labelSmall,
                        color = WarningAmber
                    )
                }
            }
        }

        Spacer(Modifier.height(8.dp))
        KasirTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            label = "Cari Produk / SKU",
            leadingIcon = Icons.Rounded.Search
        )
        Spacer(Modifier.height(6.dp))
        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth().heightIn(min = 120.dp, max = 230.dp)
        ) {
            items(filteredProducts, key = { it.id }) { prod ->
                val qty = qtyMap[prod.id] ?: 0
                val refQty = selectedTransfer?.items?.firstOrNull { it.productId == prod.id }?.qty ?: 0
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (qty > 0) NeonGreenDim.copy(alpha = 0.35f) else BgElevated)
                        .border(1.dp, if (qty > 0) NeonGreenBorder else BorderGlass, RoundedCornerShape(12.dp))
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(prod.name, style = MaterialTheme.typography.bodyMedium, color = TextPrimary, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            text = "${prod.sku} • Stok Cabang ${prod.stock}" + if (refQty > 0) " • Qty Faktur: $refQty" else "",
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
                        label = "Qty",
                        placeholder = "0",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.width(84.dp)
                    )
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        KasirTextField(
            value = notes,
            onValueChange = { notes = it.take(200) },
            label = "Keterangan / Catatan Kondisi Barang"
        )
        Spacer(Modifier.height(12.dp))
        val canSubmit = branchId.isNotBlank() &&
            inputs.isNotEmpty() &&
            (returnCode == "BKE" || (selectedTransfer?.id?.isNotBlank() == true)) &&
            !isSubmitting
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            GlassSecondaryButton(text = "Batal", onClick = onDismiss, modifier = Modifier.weight(1f))
            NeonPrimaryButton(
                text = if (returnCode == "BL" && blCondition == "SAVE_AT_BRANCH") "Simpan BL Cabang" else "Kirim Draft Retur (${inputs.sumOf { it.qty }})",
                enabled = canSubmit,
                isLoading = isSubmitting,
                onClick = {
                    onSubmit(
                        branchId,
                        returnCode,
                        if (returnCode == "BL") blCondition else "",
                        if (returnCode == "BKE") "" else selectedTransfer?.id.orEmpty(),
                        inputs,
                        notes
                    )
                },
                modifier = Modifier.weight(1.5f),
                testTag = "branch_return_submit_button"
            )
        }
    }
}

@Composable
fun BranchReturnDetailModal(
    branchReturn: BranchReturn,
    activeBranchId: String,
    isOwner: Boolean,
    isDcManager: Boolean,
    isSubmitting: Boolean,
    storeSettings: StoreSettings = StoreSettings(),
    onFeedbackToast: (String, Boolean) -> Unit = { _, _ -> },
    onAuthorizeBta: (String) -> Unit,
    onReceiptByDc: (String) -> Unit,
    onRejectByDc: (String, String) -> Unit,
    onAcceptRejectedByStore: (String) -> Unit,
    onDisputeRejectedByStore: (String, String) -> Unit,
    onOwnerResolveDispute: (String, String, String) -> Unit,
    onDismiss: () -> Unit
) {
    var reasonInput by remember { mutableStateOf("") }
    var ownerNoteInput by remember { mutableStateOf("") }
    val (stLabel, stColor, stBg) = branchReturnStatusStyle(branchReturn.status)

    KasirModalDialog(
        title = "${branchReturn.returnNumber} (${branchReturn.returnCode})",
        subtitle = "${branchReturn.branchName} -> ${branchReturn.dcBranchName.ifBlank { "DC" }}",
        onDismiss = onDismiss
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            StatusChip(text = stLabel, color = stColor, bgColor = stBg)
            if (branchReturn.isOver24h) {
                StatusChip(text = "BTA > 24 JAM", color = WarningAmber, bgColor = WarningAmberBg)
            }
        }
        Spacer(Modifier.height(10.dp))

        GlassCard(modifier = Modifier.fillMaxWidth()) {
            StoreDayMetricRow("Tanggal Retur", FormatUtils.apiDateToDisplay(branchReturn.returnDate))
            StoreDayMetricRow("No. Ref Faktur Draft", branchReturn.refTransferNumber.ifBlank { "Tanpa Referensi (BKE Expired)" })
            if (branchReturn.blCondition.isNotBlank()) {
                StoreDayMetricRow(
                    "Perlakuan BL",
                    if (branchReturn.blCondition == "SAVE_AT_BRANCH") "Simpan di Cabang (-Stok DC)" else "Retur ke DC (+Stok DC)"
                )
            }
            StoreDayMetricRow("Dibuat Oleh", "${branchReturn.createdBy} (${branchReturn.createdAt})")
            if (branchReturn.btaAuthorizedBy.isNotBlank()) {
                StoreDayMetricRow("Otorisasi BTA >24j", "${branchReturn.btaAuthorizedBy} (${branchReturn.btaAuthorizedAt})", valueColor = InfoBlue)
            }
            if (branchReturn.dcDecisionBy.isNotBlank()) {
                StoreDayMetricRow("Keputusan DC", "${branchReturn.dcDecisionBy} (${branchReturn.dcDecisionAt})", valueColor = InfoBlue)
            }
            if (branchReturn.dcRejectReason.isNotBlank()) {
                StoreDayMetricRow("Alasan Tolak DC", branchReturn.dcRejectReason, valueColor = DangerRed)
            }
            if (branchReturn.storeDisputeReason.isNotBlank()) {
                StoreDayMetricRow("Sanggahan Toko", branchReturn.storeDisputeReason, valueColor = WarningAmber)
            }
            if (branchReturn.ownerResolvedBy.isNotBlank()) {
                StoreDayMetricRow("Putusan Owner", "${branchReturn.ownerResolvedBy}: ${branchReturn.ownerResolveNote}", valueColor = NeonGreen)
            }
            if (branchReturn.notes.isNotBlank()) {
                StoreDayMetricRow("Catatan", branchReturn.notes)
            }
            HorizontalDivider(color = BorderGlass, modifier = Modifier.padding(vertical = 6.dp))
            StoreDayMetricRow("Total Retur", "${branchReturn.totalQty} unit • ${FormatUtils.formatRupiah(branchReturn.totalCostValue)}", valueColor = NeonGreen, bold = true)
        }

        Spacer(Modifier.height(10.dp))
        Text("Item Retur (${branchReturn.items.size} SKU)", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
        Spacer(Modifier.height(6.dp))
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            branchReturn.items.forEach { item ->
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.productName, style = MaterialTheme.typography.bodyMedium, color = TextPrimary, fontWeight = FontWeight.SemiBold)
                            Text(
                                text = "SKU ${item.sku} • HPP ${FormatUtils.formatRupiah(item.unitCostPrice)}" +
                                    if (item.reason.isNotBlank()) " • ${item.reason}" else "",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                        }
                        Text("${item.qty} ${item.unit}", style = MaterialTheme.typography.titleSmall, fontFamily = JetBrainsMono, color = NeonGreen)
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        Text("Cetak / Bagikan Dokumen Retur Cabang", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
        Spacer(Modifier.height(6.dp))
        LogisticsPrintActionRow(
            target = DocumentPrintTarget.BranchReturnDoc(branchReturn),
            storeSettings = storeSettings,
            onFeedbackToast = onFeedbackToast,
            testTagPrefix = "branch_return_print"
        )

        // 1. Otorisasi BTA > 24 jam
        if (isDcManager && branchReturn.status == "PENDING_BTA_AUTH") {
            Spacer(Modifier.height(12.dp))
            NeonPrimaryButton(
                text = "Otorisasi BTA > 24 Jam (Lanjut ke Draft DC)",
                icon = Icons.Rounded.VerifiedUser,
                isLoading = isSubmitting,
                onClick = { onAuthorizeBta(branchReturn.id) },
                modifier = Modifier.fillMaxWidth(),
                testTag = "branch_return_authorize_bta"
            )
        }

        // 2. Aksi DC: Receipt atau Tolak Draft Retur
        if (isDcManager && branchReturn.status in setOf("DRAFT_AT_DC", "DISPUTED_BACK_TO_DC")) {
            Spacer(Modifier.height(12.dp))
            val receiptLabel = if (branchReturn.returnCode in setOf("BRP", "BKE")) {
                "Simpan Draft (Receipt) -> Masuk Bad Stock DC"
            } else {
                "Simpan Draft (Receipt) -> Masuk Stok DC"
            }
            NeonPrimaryButton(
                text = receiptLabel,
                icon = Icons.Rounded.CheckCircle,
                isLoading = isSubmitting,
                onClick = { onReceiptByDc(branchReturn.id) },
                modifier = Modifier.fillMaxWidth(),
                testTag = "branch_return_dc_receipt"
            )
            if (branchReturn.status == "DRAFT_AT_DC") {
                Spacer(Modifier.height(8.dp))
                KasirTextField(
                    value = reasonInput,
                    onValueChange = { reasonInput = it.take(160) },
                    label = "Alasan Tolak Retur ke Toko"
                )
                Spacer(Modifier.height(8.dp))
                DangerButton(
                    text = "Tolak Retur (Kirim Draft Balik ke ${branchReturn.branchName})",
                    icon = Icons.Rounded.Cancel,
                    isLoading = isSubmitting,
                    onClick = { onRejectByDc(branchReturn.id, reasonInput) },
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "branch_return_dc_reject"
                )
            }
        }

        // 3. Aksi Toko ketika Tolak Retur dari DC
        val isStoreActor = isOwner || branchReturn.branchId == activeBranchId
        if (isStoreActor && branchReturn.status == "REJECTED_DRAFT_TO_STORE") {
            Spacer(Modifier.height(12.dp))
            NeonPrimaryButton(
                text = "Setujui & Terima Kembali Stok ke ${branchReturn.branchName}",
                icon = Icons.Rounded.CheckCircle,
                isLoading = isSubmitting,
                onClick = { onAcceptRejectedByStore(branchReturn.id) },
                modifier = Modifier.fillMaxWidth(),
                testTag = "branch_return_store_accept"
            )
            Spacer(Modifier.height(8.dp))
            KasirTextField(
                value = reasonInput,
                onValueChange = { reasonInput = it.take(160) },
                label = "Alasan Sanggahan Toko ke DC"
            )
            Spacer(Modifier.height(8.dp))
            GlassSecondaryButton(
                text = "Sanggah & Kembalikan Draft ke DC",
                contentColor = WarningAmber,
                borderColor = WarningAmber.copy(alpha = 0.5f),
                enabled = !isSubmitting,
                onClick = { onDisputeRejectedByStore(branchReturn.id, reasonInput) },
                modifier = Modifier.fillMaxWidth(),
                testTag = "branch_return_store_dispute"
            )
        }

        // 4. Putusan Final Owner saat sengketa 2 arah
        if (isOwner && branchReturn.status in setOf("REJECTED_DRAFT_TO_STORE", "DISPUTED_BACK_TO_DC")) {
            Spacer(Modifier.height(12.dp))
            HorizontalDivider(color = BorderGlass)
            Spacer(Modifier.height(10.dp))
            Text("Putusan Final Owner (Sengketa 2 Arah)", style = MaterialTheme.typography.titleSmall, color = WarningAmber)
            Spacer(Modifier.height(6.dp))
            KasirTextField(
                value = ownerNoteInput,
                onValueChange = { ownerNoteInput = it.take(160) },
                label = "Catatan Putusan Owner"
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                NeonPrimaryButton(
                    text = "Menangkan Cabang (DC Terima)",
                    icon = Icons.Rounded.Gavel,
                    isLoading = isSubmitting,
                    onClick = { onOwnerResolveDispute(branchReturn.id, "STORE", ownerNoteInput) },
                    modifier = Modifier.weight(1f),
                    testTag = "branch_return_owner_win_store"
                )
                DangerButton(
                    text = "Menangkan DC (Toko Terima)",
                    isLoading = isSubmitting,
                    onClick = { onOwnerResolveDispute(branchReturn.id, "DC", ownerNoteInput) },
                    modifier = Modifier.weight(1f),
                    testTag = "branch_return_owner_win_dc"
                )
            }
        }
    }
}

private fun branchReturnStatusStyle(status: String): Triple<String, androidx.compose.ui.graphics.Color, androidx.compose.ui.graphics.Color> {
    return when (status.uppercase()) {
        "PENDING_BTA_AUTH" -> Triple("PERLU IZIN BTA >24J", WarningAmber, WarningAmberBg)
        "DRAFT_AT_DC" -> Triple("DRAFT DI DC", InfoBlue, InfoBlueBg)
        "REJECTED_DRAFT_TO_STORE" -> Triple("TOLAK RETUR KE TOKO", DangerRed, DangerRedBg)
        "DISPUTED_BACK_TO_DC" -> Triple("SENGKETA KE DC", WarningAmber, WarningAmberBg)
        "BL_SAVED_AT_BRANCH" -> Triple("BL DISIMPAN CABANG", NeonGreen, NeonGreenDim)
        "RECEIVED_AT_DC" -> Triple("RECEIPT DI DC", NeonGreen, NeonGreenDim)
        "RESOLVED_STORE_ACCEPTED" -> Triple("DITERIMA TOKO", NeonGreen, NeonGreenDim)
        "OWNER_RESOLVED_DC_WIN" -> Triple("PUTUSAN: DC MENANG", InfoBlue, InfoBlueBg)
        "OWNER_RESOLVED_STORE_WIN" -> Triple("PUTUSAN: TOKO MENANG", NeonGreen, NeonGreenDim)
        else -> Triple(status, TextSecondary, BgElevated)
    }
}
