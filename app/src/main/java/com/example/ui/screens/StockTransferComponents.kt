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
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import com.example.data.model.Product
import com.example.data.model.StockTransfer
import com.example.data.model.StockTransferItemInput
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
import com.example.ui.theme.SurfaceGlassBright
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningAmberBg
import com.example.util.FormatUtils

@Composable
fun StockTransferListModal(
    transfers: List<StockTransfer>,
    activeBranchId: String,
    isOwner: Boolean,
    isLoading: Boolean,
    onRefresh: () -> Unit,
    onCreateClick: () -> Unit,
    onSelectTransfer: (StockTransfer) -> Unit,
    onDismiss: () -> Unit
) {
    var statusFilter by remember { mutableStateOf("ALL") }
    val filtered = remember(transfers, statusFilter) {
        if (statusFilter == "ALL") transfers
        else transfers.filter { it.status.equals(statusFilter, ignoreCase = true) }
    }

    KasirModalDialog(
        title = "Draft Kiriman DC & Transfer Stok",
        subtitle = if (isOwner) "Kirim stok mengunci Reserved Qty di pengirim hingga cabang Simpan Draft (Receipt)" else "Konfirmasi Simpan Draft (Receipt) & pengiriman stok cabang aktif",
        onDismiss = onDismiss
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            NeonPrimaryButton(
                text = "Buat Transfer",
                icon = Icons.Rounded.Add,
                onClick = onCreateClick,
                modifier = Modifier.weight(1f),
                testTag = "transfer_create_button"
            )
            GlassSecondaryButton(
                text = "Muat Ulang",
                icon = Icons.Rounded.Refresh,
                onClick = onRefresh,
                testTag = "transfer_refresh_button"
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
                "ALL" to "Semua (${transfers.size})",
                "IN_TRANSIT" to "Dikirim (${transfers.count { it.status == "IN_TRANSIT" }})",
                "RECEIVED" to "Diterima (${transfers.count { it.status == "RECEIVED" }})",
                "CANCELLED" to "Dibatalkan"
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
                        color = if (selected) NeonGreen else TextSecondary,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        if (isLoading && transfers.isEmpty()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 24.dp)
            ) {
                CircularProgressIndicator(color = NeonGreen, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(10.dp))
                Text("Memuat daftar transfer stok...", color = TextSecondary)
            }
        } else if (filtered.isEmpty()) {
            EmptyStateCard(
                icon = Icons.Rounded.SwapHoriz,
                title = "Belum Ada Transfer Stok",
                subtitle = "Buat surat jalan transfer stok untuk memindahkan barang antar cabang."
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                filtered.forEach { trf ->
                    val (statusText, statusColor, statusBg) = when (trf.status.uppercase()) {
                        "IN_TRANSIT" -> Triple("DRAFT • RESERVED", WarningAmber, WarningAmberBg)
                        "RECEIVED" -> Triple("SUDAH RECEIPT", NeonGreen, NeonGreenDim)
                        else -> Triple("DIBATALKAN", DangerRed, DangerRedBg)
                    }
                    val needsReceiveHere = trf.status == "IN_TRANSIT" && trf.targetBranchId == activeBranchId
                    GlassCard(
                        highlighted = needsReceiveHere,
                        onClick = { onSelectTransfer(trf) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("transfer_card_${trf.id}")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = trf.transferNumber,
                                style = MaterialTheme.typography.titleSmall,
                                fontFamily = JetBrainsMono,
                                color = TextPrimary
                            )
                            StatusChip(text = statusText, color = statusColor, bgColor = statusBg)
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "${trf.sourceBranchName} -> ${trf.targetBranchName}",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = InfoBlue
                        )
                        Spacer(Modifier.height(4.dp))
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "${trf.items.size} SKU • ${trf.totalQty} unit" +
                                    if (trf.sourcePoNumber.isNotBlank()) " • PO ${trf.sourcePoNumber}" else "",
                                style = MaterialTheme.typography.labelMedium,
                                color = TextSecondary
                            )
                            Text(
                                text = FormatUtils.formatRupiah(trf.totalValue),
                                style = MaterialTheme.typography.labelMedium,
                                fontFamily = JetBrainsMono,
                                color = NeonGreen
                            )
                        }
                        if (needsReceiveHere) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "Cocokkan fisik lalu Simpan Draft (Receipt) di cabang ini",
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
fun CreateStockTransferModal(
    branches: List<Branch>,
    activeBranchId: String,
    isOwner: Boolean,
    products: List<Product>,
    isSubmitting: Boolean,
    onSubmit: (sourceBranchId: String, targetBranchId: String, items: List<StockTransferItemInput>, notes: String) -> Unit,
    onDismiss: () -> Unit
) {
    val activeBranches = remember(branches) { branches.filter { it.isActive } }
    var sourceBranchId by remember(activeBranchId, activeBranches) {
        mutableStateOf(activeBranchId.ifBlank { activeBranches.firstOrNull()?.id.orEmpty() })
    }
    var targetBranchId by remember(sourceBranchId, activeBranches) {
        mutableStateOf(activeBranches.firstOrNull { it.id != sourceBranchId }?.id.orEmpty())
    }
    var searchQuery by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    val qtyMap = remember { mutableStateMapOf<String, Int>() }

    val filteredProducts = remember(products, searchQuery) {
        val q = searchQuery.trim().lowercase()
        products.filter { p ->
            p.isActive && (q.isBlank() || p.name.lowercase().contains(q) || p.sku.lowercase().contains(q))
        }.take(60)
    }
    val selectedItems = qtyMap.entries
        .filter { it.value > 0 }
        .map { StockTransferItemInput(productId = it.key, qty = it.value) }

    KasirModalDialog(
        title = "Buat Draft Kiriman / Transfer Stok",
        subtitle = "Stok pengirim dikunci (Reserved Qty) hingga cabang tujuan Simpan Draft (Receipt)",
        onDismiss = onDismiss
    ) {
        Text("Cabang Asal (Pengirim)", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
        Spacer(Modifier.height(4.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
        ) {
            val selectableSources = if (isOwner) activeBranches else activeBranches.filter { it.id == activeBranchId }
            selectableSources.forEach { b ->
                val selected = sourceBranchId == b.id
                Box(
                    modifier = Modifier
                        .heightIn(min = 38.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (selected) NeonGreenDim else BgElevated)
                        .border(1.dp, if (selected) NeonGreenBorder else BorderGlass, RoundedCornerShape(10.dp))
                        .clickable {
                            sourceBranchId = b.id
                            if (targetBranchId == b.id) {
                                targetBranchId = activeBranches.firstOrNull { it.id != b.id }?.id.orEmpty()
                            }
                        }
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = "${b.code} • ${b.name}",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (selected) NeonGreen else TextPrimary
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        Text("Cabang Tujuan (Penerima)", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
        Spacer(Modifier.height(4.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
        ) {
            activeBranches.filter { it.id != sourceBranchId }.forEach { b ->
                val selected = targetBranchId == b.id
                Box(
                    modifier = Modifier
                        .heightIn(min = 38.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (selected) InfoBlueBg else BgElevated)
                        .border(1.dp, if (selected) InfoBlue else BorderGlass, RoundedCornerShape(10.dp))
                        .clickable { targetBranchId = b.id }
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = "${b.code} • ${b.name}",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (selected) InfoBlue else TextPrimary
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        KasirTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            label = "Cari Produk / SKU",
            leadingIcon = Icons.Rounded.Search,
            testTag = "transfer_product_search"
        )
        Spacer(Modifier.height(8.dp))

        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 120.dp, max = 260.dp)
        ) {
            items(filteredProducts, key = { it.id }) { prod ->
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
                        Text(
                            text = prod.name,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val stockLabel = if (sourceBranchId == activeBranchId) {
                            "Stok: ${prod.stock} • Siap Kirim: ${prod.availableToDispatch} ${prod.unit}" +
                                if (prod.reservedQty > 0) " (Reserved ${prod.reservedQty})" else ""
                        } else {
                            "Satuan: ${prod.unit}"
                        }
                        Text(
                            text = "${prod.sku.ifBlank { prod.id }} • $stockLabel",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    KasirTextField(
                        value = if (qty == 0) "" else qty.toString(),
                        onValueChange = { raw ->
                            val parsed = raw.filter { it.isDigit() }.toIntOrNull() ?: 0
                            if (parsed <= 0) qtyMap.remove(prod.id) else qtyMap[prod.id] = parsed
                        },
                        label = "Qty",
                        placeholder = "0",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.width(88.dp),
                        testTag = "transfer_qty_${prod.id}"
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        KasirTextField(
            value = notes,
            onValueChange = { notes = it.take(200) },
            label = "Catatan Pengiriman (Opsional)",
            placeholder = "Mis. stok rak display menipis / via kurir internal",
            testTag = "transfer_notes_input"
        )
        Spacer(Modifier.height(12.dp))

        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            GlassSecondaryButton(
                text = "Batal",
                onClick = onDismiss,
                modifier = Modifier.weight(1f)
            )
            NeonPrimaryButton(
                text = "Kirim (${selectedItems.sumOf { it.qty }} Unit)",
                icon = Icons.Rounded.LocalShipping,
                enabled = sourceBranchId.isNotBlank() && targetBranchId.isNotBlank() && selectedItems.isNotEmpty() && !isSubmitting,
                isLoading = isSubmitting,
                onClick = { onSubmit(sourceBranchId, targetBranchId, selectedItems, notes) },
                modifier = Modifier.weight(1.5f),
                testTag = "transfer_submit_button"
            )
        }
    }
}

@Composable
fun StockTransferDetailModal(
    transfer: StockTransfer,
    activeBranchId: String,
    isOwner: Boolean,
    canOverrideReceive: Boolean = isOwner,
    isSubmitting: Boolean,
    storeSettings: StoreSettings = StoreSettings(),
    onFeedbackToast: (String, Boolean) -> Unit = { _, _ -> },
    onReceive: (String) -> Unit,
    onCancel: (String, String) -> Unit,
    onDismiss: () -> Unit
) {
    var cancelReason by remember { mutableStateOf("") }
    val (statusText, statusColor, statusBg) = when (transfer.status.uppercase()) {
        "IN_TRANSIT" -> Triple("DRAFT • STOK RESERVED", WarningAmber, WarningAmberBg)
        "RECEIVED" -> Triple("SUDAH RECEIPT", NeonGreen, NeonGreenDim)
        else -> Triple("DIBATALKAN", DangerRed, DangerRedBg)
    }
    val canReceive = transfer.status == "IN_TRANSIT" && (canOverrideReceive || transfer.targetBranchId == activeBranchId)
    val canCancel = transfer.status == "IN_TRANSIT" && (isOwner || transfer.sourceBranchId == activeBranchId)

    KasirModalDialog(
        title = transfer.transferNumber,
        subtitle = "${transfer.sourceBranchName} -> ${transfer.targetBranchName}",
        onDismiss = onDismiss
    ) {
        StatusChip(text = statusText, color = statusColor, bgColor = statusBg)
        Spacer(Modifier.height(10.dp))

        GlassCard(modifier = Modifier.fillMaxWidth()) {
            StoreDayMetricRow("Tanggal Draft Kiriman", FormatUtils.apiDateToDisplay(transfer.transferDate))
            if (transfer.sourcePoNumber.isNotBlank()) {
                StoreDayMetricRow("Referensi PO Cabang", transfer.sourcePoNumber, valueColor = InfoBlue)
            }
            StoreDayMetricRow("Mode Stok", if (transfer.transferMode == "DRAFT_RESERVE") "Kunci Reserved Qty -> Receipt Cabang" else transfer.transferMode)
            StoreDayMetricRow("Dikirim Oleh", "${transfer.dispatchedBy} (${transfer.dispatchedAt})")
            if (transfer.receivedAt.isNotBlank()) {
                StoreDayMetricRow("Simpan Draft (Receipt)", "${transfer.receivedBy} (${transfer.receivedAt})", valueColor = NeonGreen)
            }
            if (transfer.cancelledAt.isNotBlank()) {
                StoreDayMetricRow("Dibatalkan Oleh", "${transfer.cancelledBy}: ${transfer.cancelReason}", valueColor = DangerRed)
            }
            if (transfer.notes.isNotBlank()) {
                StoreDayMetricRow("Catatan", transfer.notes)
            }
            HorizontalDivider(color = BorderGlass, modifier = Modifier.padding(vertical = 6.dp))
            StoreDayMetricRow("Total Qty / Nilai HPP", "${transfer.totalQty} unit • ${FormatUtils.formatRupiah(transfer.totalValue)}", valueColor = NeonGreen, bold = true)
        }

        Spacer(Modifier.height(10.dp))
        Text("Daftar Barang (${transfer.items.size} SKU)", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
        Spacer(Modifier.height(6.dp))
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            transfer.items.forEach { item ->
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.productName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = TextPrimary)
                            Text("SKU: ${item.sku.ifBlank { item.productId }}", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("${item.qty} ${item.unit}", style = MaterialTheme.typography.titleSmall, fontFamily = JetBrainsMono, color = NeonGreen)
                            Text(FormatUtils.formatRupiah(item.subtotal), style = MaterialTheme.typography.labelSmall, fontFamily = JetBrainsMono, color = TextSecondary)
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        Text(
            text = if (transfer.status.equals("RECEIVED", ignoreCase = true)) "Cetak Faktur Receipt Kiriman DC" else "Cetak Draft Kiriman DC / Surat Jalan",
            style = MaterialTheme.typography.titleSmall,
            color = TextPrimary
        )
        Spacer(Modifier.height(6.dp))
        LogisticsPrintActionRow(
            target = DocumentPrintTarget.StockTransferDoc(transfer),
            storeSettings = storeSettings,
            onFeedbackToast = onFeedbackToast,
            testTagPrefix = "transfer_detail_print"
        )

        if (canReceive) {
            Spacer(Modifier.height(12.dp))
            NeonPrimaryButton(
                text = "Simpan Draft (Receipt) ke Stok ${transfer.targetBranchName}",
                icon = Icons.Rounded.CheckCircle,
                isLoading = isSubmitting,
                onClick = { onReceive(transfer.id) },
                modifier = Modifier.fillMaxWidth(),
                testTag = "transfer_receive_button"
            )
        }

        if (canCancel) {
            Spacer(Modifier.height(10.dp))
            KasirTextField(
                value = cancelReason,
                onValueChange = { cancelReason = it.take(160) },
                label = "Alasan Pembatalan",
                placeholder = "Isi alasan jika transfer dibatalkan...",
                testTag = "transfer_cancel_reason_input"
            )
            Spacer(Modifier.height(8.dp))
            DangerButton(
                text = "Batalkan Transfer & Kembalikan Stok",
                icon = Icons.Rounded.Cancel,
                isLoading = isSubmitting,
                onClick = { onCancel(transfer.id, cancelReason) },
                modifier = Modifier.fillMaxWidth(),
                testTag = "transfer_cancel_button"
            )
        }
    }
}
