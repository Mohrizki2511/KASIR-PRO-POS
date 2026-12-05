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
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.FactCheck
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.PlaylistAddCheck
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Warehouse
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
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
import com.example.data.model.BranchSkuActivationItem
import com.example.data.model.DcBadStockEntry
import com.example.data.model.DcMasterPo
import com.example.data.model.DcReceiptItemInput
import com.example.data.model.Product
import com.example.data.model.PurchaseOrder
import com.example.data.model.PurchaseOrderItemInput
import com.example.data.model.StockTransfer
import com.example.data.model.StoreSettings
import com.example.data.model.Supplier
import com.example.util.DocumentPrintTarget
import com.example.ui.PosUiState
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
import com.example.ui.theme.OnNeonGreen
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningAmberBg
import com.example.util.FormatUtils
import kotlin.math.roundToLong

@Composable
fun DcHubModal(
    state: PosUiState,
    onRefreshAll: () -> Unit,
    onOpenBranchSkuActivation: () -> Unit,
    onOpenBranchReturns: () -> Unit,
    onOpenConsolidateMasterPo: () -> Unit,
    onOpenCreateBufferPo: () -> Unit,
    onSelectBranchPo: (PurchaseOrder) -> Unit,
    onDispatchBranchPoFromDc: (String) -> Unit,
    onSelectMasterPo: (DcMasterPo) -> Unit,
    onOpenCreateTransfer: () -> Unit,
    onSelectTransfer: (StockTransfer) -> Unit,
    onOpenBadStock: () -> Unit,
    onDismiss: () -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) } // 0=PO Cabang, 1=PO Induk & Buffer, 2=Draft Kiriman, 3=Bad Stock
    val eligibleConsolidationCount = remember(state.purchaseOrders) {
        state.purchaseOrders.count {
            !it.isBklPo &&
                !it.status.equals("BKL_DRAFT_SUPPLIER", ignoreCase = true) &&
                !it.poType.contains("BKL", ignoreCase = true) &&
                it.status.equals("SUBMITTED", ignoreCase = true)
        }
    }
    val readyToDispatchCount = remember(state.purchaseOrders) {
        state.purchaseOrders.count {
            !it.isBklPo &&
                !it.status.equals("BKL_DRAFT_SUPPLIER", ignoreCase = true) &&
                it.status.equals("READY_TO_DISPATCH", ignoreCase = true) &&
                it.transferId.isBlank()
        }
    }
    val inTransitTransferCount = remember(state.stockTransfers) {
        state.stockTransfers.count { it.status.equals("IN_TRANSIT", ignoreCase = true) }
    }
    val pendingReturnCount = remember(state.branchReturns) {
        state.branchReturns.count {
            it.status in setOf("PENDING_BTA_AUTH", "DRAFT_AT_DC", "DISPUTED_BACK_TO_DC")
        }
    }
    val activeBadStockCount = remember(state.dcBadStocks) {
        state.dcBadStocks.count { it.status.equals("ACTIVE", ignoreCase = true) }
    }

    KasirModalDialog(
        title = "Hub Distributor Center (DC)",
        subtitle = "Pusat penampung stok supplier, PO Induk, Buffer DC, Draft Kiriman & Retur cabang",
        onDismiss = onDismiss
    ) {
        // Quick Action Grid
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            NeonPrimaryButton(
                text = "Aktivasi SKU Cabang",
                icon = Icons.Rounded.PlaylistAddCheck,
                onClick = onOpenBranchSkuActivation,
                modifier = Modifier.weight(1f),
                testTag = "dc_hub_sku_activation_button"
            )
            GlassSecondaryButton(
                text = if (pendingReturnCount > 0) "Retur Cabang ($pendingReturnCount)" else "Retur Cabang",
                icon = Icons.Rounded.AssignmentReturn,
                contentColor = WarningAmber,
                borderColor = WarningAmber.copy(alpha = 0.45f),
                onClick = onOpenBranchReturns,
                modifier = Modifier.weight(1f),
                testTag = "dc_hub_branch_returns_button"
            )
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            GlassSecondaryButton(
                text = if (eligibleConsolidationCount > 0) {
                    "Buat PO Induk ($eligibleConsolidationCount)"
                } else {
                    "Buat PO Induk"
                },
                icon = Icons.Rounded.ReceiptLong,
                contentColor = InfoBlue,
                borderColor = InfoBlue.copy(alpha = 0.45f),
                onClick = onOpenConsolidateMasterPo,
                modifier = Modifier.weight(1f),
                testTag = "dc_hub_consolidate_po_button"
            )
            GlassSecondaryButton(
                text = "PO Buffer DC",
                icon = Icons.Rounded.Warehouse,
                contentColor = NeonGreen,
                borderColor = NeonGreenBorder,
                onClick = onOpenCreateBufferPo,
                modifier = Modifier.weight(1f),
                testTag = "dc_hub_buffer_po_button"
            )
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            GlassSecondaryButton(
                text = "Muat Ulang Data DC",
                icon = Icons.Rounded.Refresh,
                onClick = onRefreshAll,
                modifier = Modifier.weight(1f),
                testTag = "dc_hub_refresh_button"
            )
        }

        Spacer(Modifier.height(10.dp))

        // Tab Switcher
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
        ) {
            listOf(
                0 to "PO Cabang ($eligibleConsolidationCount/$readyToDispatchCount)",
                1 to "PO Induk & Buffer (${state.dcMasterPos.size})",
                2 to "Draft Kiriman ($inTransitTransferCount)",
                3 to "Bad Stock ($activeBadStockCount)"
            ).forEach { (idx, label) ->
                CategoryChip(
                    label = label,
                    selected = selectedTab == idx,
                    onClick = { selectedTab = idx }
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        when (selectedTab) {
            0 -> {
                val activePos = remember(state.purchaseOrders) {
                    state.purchaseOrders.filter {
                        !it.isBklPo &&
                            !it.status.equals("BKL_DRAFT_SUPPLIER", ignoreCase = true) &&
                            !it.poType.contains("BKL", ignoreCase = true) &&
                            it.status.uppercase() in setOf("SUBMITTED", "CONSOLIDATED_TO_DC", "READY_TO_DISPATCH", "APPROVED_IN_TRANSIT")
                    }
                }
                if (state.isLoadingPurchaseOrders && activePos.isEmpty()) {
                    CircularProgressIndicator(color = NeonGreen, modifier = Modifier.size(24.dp))
                } else if (activePos.isEmpty()) {
                    EmptyStateCard(
                        icon = Icons.Rounded.ReceiptLong,
                        title = "Tidak Ada PO Cabang Aktif",
                        subtitle = "PO otomatis EOD atau manual dari cabang akan muncul di sini."
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        activePos.forEach { po ->
                            val (stLabel, stColor, stBg) = when (po.status.uppercase()) {
                                "SUBMITTED" -> Triple("MENUNGGU DC", WarningAmber, WarningAmberBg)
                                "CONSOLIDATED_TO_DC" -> Triple("GABUNG PO INDUK", InfoBlue, InfoBlueBg)
                                "READY_TO_DISPATCH" -> Triple("SIAP KIRIM DC", NeonGreen, NeonGreenDim)
                                "APPROVED_IN_TRANSIT" -> Triple("DRAFT KIRIMAN", InfoBlue, InfoBlueBg)
                                else -> Triple(po.status, TextSecondary, BgElevated)
                            }
                            val canDispatchNow = po.status.uppercase() in setOf("SUBMITTED", "READY_TO_DISPATCH", "CONSOLIDATED_TO_DC") &&
                                po.transferId.isBlank()
                            GlassCard(
                                highlighted = po.status == "READY_TO_DISPATCH" || po.status == "SUBMITTED",
                                onClick = { onSelectBranchPo(po) },
                                modifier = Modifier.fillMaxWidth().testTag("dc_hub_po_card_${po.id}")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(po.poNumber, style = MaterialTheme.typography.titleSmall, fontFamily = JetBrainsMono, color = TextPrimary)
                                    StatusChip(text = stLabel, color = stColor, bgColor = stBg)
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "${po.branchName} • ${po.supplierName.ifBlank { "Supplier Umum" }}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextPrimary
                                )
                                Text(
                                    text = "${po.items.size} SKU • ${po.totalOrderedQty} unit • ${FormatUtils.formatRupiah(po.totalEstimatedAmount)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = JetBrainsMono,
                                    color = NeonGreen
                                )
                                if (po.masterPoNumber.isNotBlank()) {
                                    Text("PO Induk: ${po.masterPoNumber}", style = MaterialTheme.typography.labelSmall, color = InfoBlue)
                                }
                                if (canDispatchNow) {
                                    Spacer(Modifier.height(8.dp))
                                    NeonPrimaryButton(
                                        text = "Kirim Draft dari Stok DC",
                                        icon = Icons.Rounded.LocalShipping,
                                        isLoading = state.isSubmittingAction,
                                        onClick = { onDispatchBranchPoFromDc(po.id) },
                                        modifier = Modifier.fillMaxWidth(),
                                        testTag = "dc_hub_dispatch_po_${po.id}"
                                    )
                                }
                            }
                        }
                    }
                }
            }

            1 -> {
                if (state.isLoadingDcMasterPos && state.dcMasterPos.isEmpty()) {
                    CircularProgressIndicator(color = NeonGreen, modifier = Modifier.size(24.dp))
                } else if (state.dcMasterPos.isEmpty()) {
                    EmptyStateCard(
                        icon = Icons.Rounded.Warehouse,
                        title = "Belum Ada PO Induk / Buffer DC",
                        subtitle = "Gabungkan PO cabang atau buat PO Buffer DC untuk memesan ke Supplier."
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        state.dcMasterPos.forEach { mpo ->
                            val (stLabel, stColor, stBg) = when (mpo.status.uppercase()) {
                                "DRAFT" -> Triple("DRAFT DC", WarningAmber, WarningAmberBg)
                                "SENT_TO_SUPPLIER" -> Triple("DIKIRIM KE SUPPLIER", InfoBlue, InfoBlueBg)
                                "RECEIVED" -> Triple("RECEIPT STOK DC", NeonGreen, NeonGreenDim)
                                else -> Triple(mpo.status, DangerRed, DangerRedBg)
                            }
                            GlassCard(
                                highlighted = mpo.status != "RECEIVED",
                                onClick = { onSelectMasterPo(mpo) },
                                modifier = Modifier.fillMaxWidth().testTag("dc_hub_master_po_${mpo.id}")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(mpo.masterPoNumber, style = MaterialTheme.typography.titleSmall, fontFamily = JetBrainsMono, color = TextPrimary)
                                        StatusChip(
                                            text = if (mpo.poType == "BUFFER") "BUFFER DC" else "INDUK",
                                            color = if (mpo.poType == "BUFFER") NeonGreen else InfoBlue,
                                            bgColor = if (mpo.poType == "BUFFER") NeonGreenDim else InfoBlueBg
                                        )
                                    }
                                    StatusChip(text = stLabel, color = stColor, bgColor = stBg)
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(mpo.supplierName.ifBlank { "Supplier" }, style = MaterialTheme.typography.bodyMedium, color = TextPrimary, fontWeight = FontWeight.SemiBold)
                                Text(
                                    text = "${mpo.items.size} SKU • Req ${mpo.totalRequestedQty} unit" +
                                        (if (mpo.totalReceivedQty > 0) " • Receipt ${mpo.totalReceivedQty}" else "") +
                                        " • ${FormatUtils.formatRupiah(mpo.totalAmount)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = JetBrainsMono,
                                    color = NeonGreen
                                )
                                if (mpo.linkedBranchPoNumbers.isNotEmpty()) {
                                    Text(
                                        text = "Gabungan: ${mpo.linkedBranchPoNumbers.joinToString(", ")}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = InfoBlue,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }

            2 -> {
                GlassSecondaryButton(
                    text = "Buat Draft Kiriman DC Baru",
                    icon = Icons.Rounded.Add,
                    onClick = onOpenCreateTransfer,
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "dc_hub_new_transfer_button"
                )
                Spacer(Modifier.height(8.dp))
                if (state.stockTransfers.isEmpty()) {
                    EmptyStateCard(
                        icon = Icons.Rounded.SwapHoriz,
                        title = "Belum Ada Draft Kiriman",
                        subtitle = "Draft Kiriman akan mengunci stok (Reserved) sampai cabang Simpan Draft (Receipt)."
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        state.stockTransfers.take(30).forEach { trf ->
                            val (stLabel, stColor, stBg) = when (trf.status.uppercase()) {
                                "IN_TRANSIT" -> Triple("DRAFT • RESERVED", WarningAmber, WarningAmberBg)
                                "RECEIVED" -> Triple("SUDAH RECEIPT", NeonGreen, NeonGreenDim)
                                else -> Triple("DIBATALKAN", DangerRed, DangerRedBg)
                            }
                            GlassCard(
                                highlighted = trf.status == "IN_TRANSIT",
                                onClick = { onSelectTransfer(trf) },
                                modifier = Modifier.fillMaxWidth().testTag("dc_hub_transfer_${trf.id}")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(trf.transferNumber, style = MaterialTheme.typography.titleSmall, fontFamily = JetBrainsMono, color = TextPrimary)
                                    StatusChip(text = stLabel, color = stColor, bgColor = stBg)
                                }
                                Spacer(Modifier.height(4.dp))
                                Text("${trf.sourceBranchName} -> ${trf.targetBranchName}", style = MaterialTheme.typography.bodySmall, color = InfoBlue)
                                Text(
                                    text = "${trf.items.size} SKU • ${trf.totalQty} unit" +
                                        (if (trf.sourcePoNumber.isNotBlank()) " • PO ${trf.sourcePoNumber}" else ""),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary
                                )
                            }
                        }
                    }
                }
            }

            else -> {
                GlassSecondaryButton(
                    text = "Kelola Bad Stock DC (Musnahkan / Klaim)",
                    icon = Icons.Rounded.DeleteSweep,
                    contentColor = DangerRed,
                    borderColor = DangerRed.copy(alpha = 0.45f),
                    onClick = onOpenBadStock,
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "dc_hub_open_bad_stock_button"
                )
                Spacer(Modifier.height(8.dp))
                if (state.dcBadStocks.isEmpty()) {
                    EmptyStateCard(
                        icon = Icons.Rounded.Inventory2,
                        title = "Bad Stock DC Kosong",
                        subtitle = "Retur cabang berkode BRP (rusak pengiriman) & BKE (expired) yang di-Receipt DC masuk ke sini."
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        state.dcBadStocks.take(20).forEach { entry ->
                            val (stColor, stBg) = when (entry.status.uppercase()) {
                                "ACTIVE" -> DangerRed to DangerRedBg
                                "CLAIMED_SUPPLIER" -> InfoBlue to InfoBlueBg
                                else -> TextMuted to BgElevated
                            }
                            GlassCard(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(entry.productName, style = MaterialTheme.typography.bodyMedium, color = TextPrimary, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                                    StatusChip(text = "${entry.returnCode} • ${entry.status}", color = stColor, bgColor = stBg)
                                }
                                Text(
                                    text = "${entry.qty} ${entry.unit} • Cabang: ${entry.sourceBranchName} • Rugi HPP ${FormatUtils.formatRupiah(entry.totalLossCost)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ConsolidateMasterPoModal(
    purchaseOrders: List<PurchaseOrder>,
    isSubmitting: Boolean,
    onConsolidate: (branchPoIds: List<String>, notes: String) -> Unit,
    onDismiss: () -> Unit
) {
    val eligiblePos = remember(purchaseOrders) {
        purchaseOrders.filter {
            !it.isBklPo &&
                !it.status.equals("BKL_DRAFT_SUPPLIER", ignoreCase = true) &&
                !it.poType.contains("BKL", ignoreCase = true) &&
                it.status.equals("SUBMITTED", ignoreCase = true)
        }
    }
    val selectedIds = remember(eligiblePos) {
        mutableStateMapOf<String, Boolean>().apply {
            eligiblePos.forEach { put(it.id, true) }
        }
    }
    var notes by remember { mutableStateOf("") }
    val pickedIds = selectedIds.entries.filter { it.value }.map { it.key }
    val groupedPreview = remember(eligiblePos, pickedIds) {
        eligiblePos.filter { it.id in pickedIds }.groupBy { it.supplierName.ifBlank { "Supplier Umum" } }
    }

    KasirModalDialog(
        title = "Gabungkan PO Cabang -> PO Induk",
        subtitle = "PO cabang (non-BKL) digabung menjadi Draft PO Induk per Supplier",
        onDismiss = onDismiss
    ) {
        if (eligiblePos.isEmpty()) {
            EmptyStateCard(
                icon = Icons.Rounded.ReceiptLong,
                title = "Belum Ada PO Cabang Menunggu",
                subtitle = "Hanya PO berstatus SUBMITTED (non-BKL) yang dapat digabungkan menjadi PO Induk DC."
            )
            Spacer(Modifier.height(10.dp))
            GlassSecondaryButton(text = "Tutup", onClick = onDismiss, modifier = Modifier.fillMaxWidth())
        } else {
            Text(
                text = "Pilih PO Cabang (${pickedIds.size}/${eligiblePos.size} dipilih -> ${groupedPreview.size} PO Induk)",
                style = MaterialTheme.typography.labelMedium,
                color = InfoBlue
            )
            Spacer(Modifier.height(8.dp))
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth().heightIn(min = 120.dp, max = 280.dp)
            ) {
                items(eligiblePos, key = { it.id }) { po ->
                    val checked = selectedIds[po.id] == true
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (checked) NeonGreenDim.copy(alpha = 0.35f) else BgElevated)
                            .border(1.dp, if (checked) NeonGreenBorder else BorderGlass, RoundedCornerShape(12.dp))
                            .clickable { selectedIds[po.id] = !checked }
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                            .testTag("consolidate_po_item_${po.id}")
                    ) {
                        Checkbox(
                            checked = checked,
                            onCheckedChange = { selectedIds[po.id] = it },
                            colors = CheckboxDefaults.colors(checkedColor = NeonGreen, checkmarkColor = OnNeonGreen)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${po.poNumber} • ${po.branchName}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "${po.supplierName.ifBlank { "Supplier Umum" }} • ${po.items.size} SKU • ${po.totalOrderedQty} unit",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            KasirTextField(
                value = notes,
                onValueChange = { notes = it.take(200) },
                label = "Catatan PO Induk (Opsional)"
            )
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                GlassSecondaryButton(text = "Batal", onClick = onDismiss, modifier = Modifier.weight(1f))
                NeonPrimaryButton(
                    text = "Buat ${groupedPreview.size.coerceAtLeast(1)} Draft PO Induk",
                    icon = Icons.Rounded.FactCheck,
                    enabled = pickedIds.isNotEmpty() && !isSubmitting,
                    isLoading = isSubmitting,
                    onClick = { onConsolidate(pickedIds, notes) },
                    modifier = Modifier.weight(1.5f),
                    testTag = "consolidate_po_submit_button"
                )
            }
        }
    }
}

@Composable
fun CreateDcBufferPoModal(
    suppliers: List<Supplier>,
    products: List<Product>,
    isSubmitting: Boolean,
    onSubmit: (supplierId: String, items: List<PurchaseOrderItemInput>, notes: String) -> Unit,
    onDismiss: () -> Unit
) {
    val activeSuppliers = remember(suppliers) { suppliers.filter { it.isActive } }
    var supplierId by remember(activeSuppliers) { mutableStateOf(activeSuppliers.firstOrNull()?.id.orEmpty()) }
    var searchQuery by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    val qtyMap = remember { mutableStateMapOf<String, Int>() }
    val selectedSupplier = activeSuppliers.firstOrNull { it.id == supplierId }

    val filteredProducts = remember(products, searchQuery, selectedSupplier) {
        val q = searchQuery.trim().lowercase()
        val supIds = selectedSupplier?.productIds?.toSet().orEmpty()
        products.filter { p ->
            val matchSup = supIds.isEmpty() || p.id in supIds
            val matchQ = q.isBlank() || p.name.lowercase().contains(q) || p.sku.lowercase().contains(q)
            p.isActive && !p.isBkl && matchSup && matchQ
        }.take(60)
    }
    val prodById = remember(products) { products.associateBy { it.id } }
    val inputs = qtyMap.entries.filter { it.value > 0 }.map { (pid, qty) ->
        PurchaseOrderItemInput(
            productId = pid,
            orderedQty = qty,
            unitCostPrice = prodById[pid]?.costPrice ?: 0.0
        )
    }
    val totalEst = inputs.sumOf { it.orderedQty * it.unitCostPrice }

    KasirModalDialog(
        title = "Buat PO Buffer DC",
        subtitle = "Pesan stok cadangan gudang DC ke Supplier tanpa menunggu PO cabang",
        onDismiss = onDismiss
    ) {
        Text("Pilih Supplier", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
        Spacer(Modifier.height(4.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
        ) {
            activeSuppliers.forEach { sup ->
                CategoryChip(
                    label = sup.name,
                    selected = supplierId == sup.id,
                    onClick = { supplierId = sup.id }
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        KasirTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            label = "Cari Produk Non-BKL / SKU",
            leadingIcon = Icons.Rounded.Search
        )
        Spacer(Modifier.height(8.dp))
        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth().heightIn(min = 120.dp, max = 240.dp)
        ) {
            items(filteredProducts, key = { it.id }) { prod ->
                val qty = qtyMap[prod.id] ?: 0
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
                            text = "Stok DC: ${prod.stock} (Siap Kirim: ${prod.availableToDispatch}) • HPP ${FormatUtils.formatRupiah(prod.costPrice)}",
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
                        modifier = Modifier.width(84.dp)
                    )
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        KasirTextField(
            value = notes,
            onValueChange = { notes = it.take(200) },
            label = "Catatan Buffer DC (Opsional)"
        )
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            GlassSecondaryButton(text = "Batal", onClick = onDismiss, modifier = Modifier.weight(1f))
            NeonPrimaryButton(
                text = "Simpan Draft (${FormatUtils.formatRupiah(totalEst)})",
                enabled = supplierId.isNotBlank() && inputs.isNotEmpty() && !isSubmitting,
                isLoading = isSubmitting,
                onClick = { onSubmit(supplierId, inputs, notes) },
                modifier = Modifier.weight(1.5f),
                testTag = "buffer_po_submit_button"
            )
        }
    }
}

@Composable
fun DcMasterPoDetailModal(
    masterPo: DcMasterPo,
    isSubmitting: Boolean,
    storeSettings: StoreSettings = StoreSettings(),
    onFeedbackToast: (String, Boolean) -> Unit = { _, _ -> },
    onSendToSupplier: (String) -> Unit,
    onOpenReceipt: (DcMasterPo) -> Unit,
    onDismiss: () -> Unit
) {
    val (stLabel, stColor, stBg) = when (masterPo.status.uppercase()) {
        "DRAFT" -> Triple("DRAFT PO DC", WarningAmber, WarningAmberBg)
        "SENT_TO_SUPPLIER" -> Triple("DIKIRIM KE SUPPLIER", InfoBlue, InfoBlueBg)
        "RECEIVED" -> Triple("RECEIPT MASUK STOK DC", NeonGreen, NeonGreenDim)
        else -> Triple(masterPo.status, DangerRed, DangerRedBg)
    }

    KasirModalDialog(
        title = masterPo.masterPoNumber,
        subtitle = "${masterPo.supplierName.ifBlank { "Supplier" }} • ${if (masterPo.poType == "BUFFER") "PO Buffer DC" else "PO Induk Gabungan"}",
        onDismiss = onDismiss
    ) {
        StatusChip(text = stLabel, color = stColor, bgColor = stBg)
        Spacer(Modifier.height(10.dp))

        GlassCard(modifier = Modifier.fillMaxWidth()) {
            StoreDayMetricRow("Tanggal", FormatUtils.apiDateToDisplay(masterPo.poDate))
            StoreDayMetricRow("Gudang DC", masterPo.dcBranchName.ifBlank { "DC Pusat" })
            StoreDayMetricRow("Dibuat Oleh", "${masterPo.createdBy} (${masterPo.createdAt})")
            if (masterPo.sentAt.isNotBlank()) StoreDayMetricRow("Dikirim ke Supplier", masterPo.sentAt, valueColor = InfoBlue)
            if (masterPo.receivedAt.isNotBlank()) {
                StoreDayMetricRow("Receipt Faktur", "${masterPo.supplierInvoiceNumber} (${masterPo.receivedAt})", valueColor = NeonGreen)
            }
            if (masterPo.linkedBranchPoNumbers.isNotEmpty()) {
                StoreDayMetricRow("PO Cabang Terkait", masterPo.linkedBranchPoNumbers.joinToString(", "), valueColor = InfoBlue)
            }
            if (masterPo.notes.isNotBlank()) StoreDayMetricRow("Catatan", masterPo.notes)
            HorizontalDivider(color = BorderGlass, modifier = Modifier.padding(vertical = 6.dp))
            StoreDayMetricRow("Total Req / Receipt", "${masterPo.totalRequestedQty} / ${masterPo.totalReceivedQty} unit", bold = true)
            StoreDayMetricRow("Estimasi / Nilai Faktur", FormatUtils.formatRupiah(masterPo.totalAmount), valueColor = NeonGreen, bold = true)
        }

        Spacer(Modifier.height(10.dp))
        Text("Daftar SKU (${masterPo.items.size})", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
        Spacer(Modifier.height(6.dp))
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            masterPo.items.forEach { item ->
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.productName, style = MaterialTheme.typography.bodyMedium, color = TextPrimary, fontWeight = FontWeight.SemiBold)
                            Text(
                                text = "SKU: ${item.sku.ifBlank { item.productId }} • HPP ${FormatUtils.formatRupiah(item.unitCostPrice)}" +
                                    if (item.isAddedOnReceipt) " • Tambahan Receipt" else "",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (item.isAddedOnReceipt) InfoBlue else TextSecondary
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "Req ${item.requestedQty} | Rcv ${item.receivedQty}",
                                style = MaterialTheme.typography.labelMedium,
                                fontFamily = JetBrainsMono,
                                color = if (item.receivedQty > 0 && item.receivedQty != item.requestedQty) WarningAmber else NeonGreen
                            )
                            Text(FormatUtils.formatRupiah(item.subtotal), style = MaterialTheme.typography.labelSmall, fontFamily = JetBrainsMono, color = TextSecondary)
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        Text("Cetak / Bagikan Dokumen PO DC", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
        Spacer(Modifier.height(6.dp))
        LogisticsPrintActionRow(
            target = DocumentPrintTarget.DcMasterPoDoc(masterPo),
            storeSettings = storeSettings,
            onFeedbackToast = onFeedbackToast,
            testTagPrefix = "master_po_print"
        )

        if (masterPo.status.equals("DRAFT", ignoreCase = true)) {
            Spacer(Modifier.height(12.dp))
            GlassSecondaryButton(
                text = "Kirim Draft PO ke Supplier",
                icon = Icons.Rounded.Send,
                contentColor = InfoBlue,
                borderColor = InfoBlue.copy(alpha = 0.5f),
                enabled = !isSubmitting,
                onClick = { onSendToSupplier(masterPo.id) },
                modifier = Modifier.fillMaxWidth(),
                testTag = "master_po_send_supplier_button"
            )
        }

        if (masterPo.status.uppercase() in setOf("DRAFT", "SENT_TO_SUPPLIER")) {
            Spacer(Modifier.height(8.dp))
            NeonPrimaryButton(
                text = "Cocokkan Faktur & Receipt ke Stok DC",
                icon = Icons.Rounded.CheckCircle,
                isLoading = isSubmitting,
                onClick = { onOpenReceipt(masterPo) },
                modifier = Modifier.fillMaxWidth(),
                testTag = "master_po_open_receipt_button"
            )
        }
    }
}

@Composable
fun DcMasterPoReceiptModal(
    masterPo: DcMasterPo,
    allProducts: List<Product>,
    isSubmitting: Boolean,
    onSubmitReceipt: (
        masterPoId: String,
        invoiceNumber: String,
        invoiceDate: String,
        adjustedItems: List<DcReceiptItemInput>,
        recordAsExpense: Boolean,
        paymentStatus: String,
        paidAmount: Double,
        dueDate: String,
        notes: String
    ) -> Unit,
    onDismiss: () -> Unit
) {
    var invoiceNumber by remember { mutableStateOf("") }
    var invoiceDate by remember { mutableStateOf(FormatUtils.todayApiDate()) }
    var notes by remember { mutableStateOf(masterPo.notes) }
    var isTempo by remember { mutableStateOf(false) }
    var dpAmountText by remember { mutableStateOf("") }
    var dueDate by remember { mutableStateOf(FormatUtils.dateOffsetApiDate(-14)) }
    var recordAsExpense by remember { mutableStateOf(true) }
    var extraSearch by remember { mutableStateOf("") }

    val receiptQtyMap = remember(masterPo.id) {
        mutableStateMapOf<String, String>().apply {
            masterPo.items.forEach { put(it.productId, it.requestedQty.toString()) }
        }
    }
    val receiptCostMap = remember(masterPo.id) {
        mutableStateMapOf<String, String>().apply {
            masterPo.items.forEach { put(it.productId, it.unitCostPrice.roundToLong().toString()) }
        }
    }
    val addedExtraProducts = remember(masterPo.id) { mutableStateListOf<Product>() }

    val existingIds = remember(masterPo.items) { masterPo.items.map { it.productId }.toSet() }
    val allRowProducts = remember(masterPo.items, addedExtraProducts.toList(), allProducts) {
        val prodById = allProducts.associateBy { it.id }
        val base = masterPo.items.map { item ->
            prodById[item.productId] ?: Product(
                id = item.productId,
                sku = item.sku,
                name = item.productName,
                unit = item.unit,
                costPrice = item.unitCostPrice
            )
        }
        (base + addedExtraProducts).distinctBy { it.id }
    }
    val addableProducts = remember(allProducts, existingIds, addedExtraProducts.toList(), extraSearch) {
        val q = extraSearch.trim().lowercase()
        val already = existingIds + addedExtraProducts.map { it.id }.toSet()
        if (q.isBlank()) emptyList()
        else allProducts.filter {
            it.isActive && !it.isBkl && it.id !in already &&
                (it.name.lowercase().contains(q) || it.sku.lowercase().contains(q))
        }.take(10)
    }

    val parsedInputs = allRowProducts.mapNotNull { prod ->
        val qty = receiptQtyMap[prod.id].orEmpty().toIntOrNull() ?: 0
        if (qty <= 0) null
        else {
            val cost = receiptCostMap[prod.id].orEmpty().toDoubleOrNull() ?: prod.costPrice
            DcReceiptItemInput(
                productId = prod.id,
                receivedQty = qty,
                unitCostPrice = cost.coerceAtLeast(0.0)
            )
        }
    }
    val totalQty = parsedInputs.sumOf { it.receivedQty }
    val totalAmount = parsedInputs.sumOf { it.receivedQty * it.unitCostPrice }
    val dpAmt = if (isTempo) (dpAmountText.toDoubleOrNull() ?: 0.0).coerceIn(0.0, totalAmount) else totalAmount
    val paymentStatus = when {
        !isTempo || (totalAmount - dpAmt) <= 0.01 -> "PAID"
        dpAmt > 0.01 -> "PARTIAL"
        else -> "UNPAID"
    }

    KasirModalDialog(
        title = "Receipt & Penyesuaian Faktur DC",
        subtitle = "${masterPo.masterPoNumber} • Sesuaikan Qty & SKU sesuai fisik barang & faktur",
        onDismiss = onDismiss
    ) {
        KasirTextField(
            value = invoiceNumber,
            onValueChange = { invoiceNumber = it },
            label = "No. Faktur Supplier (Opsional)"
        )
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            KasirTextField(
                value = invoiceDate,
                onValueChange = { invoiceDate = it },
                label = "Tgl Faktur (YYYY-MM-DD)",
                modifier = Modifier.weight(1f)
            )
            if (isTempo) {
                KasirTextField(
                    value = dueDate,
                    onValueChange = { dueDate = it },
                    label = "Jatuh Tempo",
                    modifier = Modifier.weight(1f)
                )
            }
        }
        Spacer(Modifier.height(8.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Pembayaran Tempo / Hutang Supplier", style = MaterialTheme.typography.bodySmall, color = TextPrimary)
            Switch(
                checked = isTempo,
                onCheckedChange = { isTempo = it },
                colors = SwitchDefaults.colors(checkedThumbColor = OnNeonGreen, checkedTrackColor = NeonGreen)
            )
        }
        if (isTempo) {
            KasirTextField(
                value = dpAmountText,
                onValueChange = { dpAmountText = it.filter { c -> c.isDigit() } },
                label = "Uang Muka / DP (Rp)",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
            )
            Spacer(Modifier.height(6.dp))
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Catat Pengeluaran Modal Stok", style = MaterialTheme.typography.bodySmall, color = TextPrimary)
            Switch(
                checked = recordAsExpense,
                onCheckedChange = { recordAsExpense = it },
                colors = SwitchDefaults.colors(checkedThumbColor = OnNeonGreen, checkedTrackColor = NeonGreen)
            )
        }

        Spacer(Modifier.height(8.dp))
        Text("Penyesuaian Qty & HPP Fisik", style = MaterialTheme.typography.labelMedium, color = InfoBlue)
        Spacer(Modifier.height(6.dp))

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            allRowProducts.forEach { prod ->
                val reqQty = masterPo.items.firstOrNull { it.productId == prod.id }?.requestedQty ?: 0
                val qtyStr = receiptQtyMap[prod.id].orEmpty()
                val costStr = receiptCostMap[prod.id] ?: prod.costPrice.roundToLong().toString()
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text(prod.name, style = MaterialTheme.typography.bodyMedium, color = TextPrimary, fontWeight = FontWeight.SemiBold)
                    Text(
                        text = if (reqQty > 0) "SKU: ${prod.sku} • Draft PO: $reqQty ${prod.unit}" else "SKU: ${prod.sku} • SKU Tambahan di Faktur",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (reqQty > 0) TextSecondary else InfoBlue
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        KasirTextField(
                            value = qtyStr,
                            onValueChange = { raw -> receiptQtyMap[prod.id] = raw.filter { it.isDigit() } },
                            label = "Qty Fisik",
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(0.8f)
                        )
                        KasirTextField(
                            value = costStr,
                            onValueChange = { raw -> receiptCostMap[prod.id] = raw.filter { it.isDigit() } },
                            label = "Harga Beli / Unit",
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1.2f)
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        KasirTextField(
            value = extraSearch,
            onValueChange = { extraSearch = it },
            label = "Tambah SKU Lain Jika Ada di Faktur Supplier",
            placeholder = "Ketik nama / SKU untuk menambahkan...",
            leadingIcon = Icons.Rounded.Search
        )
        if (addableProducts.isNotEmpty()) {
            Spacer(Modifier.height(6.dp))
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                addableProducts.forEach { extra ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(InfoBlueBg)
                            .border(1.dp, InfoBlue.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                            .clickable {
                                addedExtraProducts.add(extra)
                                receiptQtyMap[extra.id] = "1"
                                receiptCostMap[extra.id] = extra.costPrice.roundToLong().toString()
                                extraSearch = ""
                            }
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        Text("${extra.name} (${extra.sku})", style = MaterialTheme.typography.bodySmall, color = TextPrimary, modifier = Modifier.weight(1f))
                        Text("+ Tambah", style = MaterialTheme.typography.labelSmall, color = InfoBlue, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        Spacer(Modifier.height(8.dp))
        KasirTextField(
            value = notes,
            onValueChange = { notes = it.take(200) },
            label = "Catatan Selisih / Receipt"
        )

        Spacer(Modifier.height(12.dp))
        StoreDayMetricRow("Total Masuk Stok DC", "$totalQty unit • ${FormatUtils.formatRupiah(totalAmount)}", valueColor = NeonGreen, bold = true)
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            GlassSecondaryButton(text = "Batal", onClick = onDismiss, modifier = Modifier.weight(1f))
            NeonPrimaryButton(
                text = "Simpan Receipt ke Stok DC",
                icon = Icons.Rounded.CheckCircle,
                enabled = parsedInputs.isNotEmpty() && !isSubmitting,
                isLoading = isSubmitting,
                onClick = {
                    onSubmitReceipt(
                        masterPo.id,
                        invoiceNumber,
                        invoiceDate,
                        parsedInputs,
                        recordAsExpense,
                        paymentStatus,
                        dpAmt,
                        dueDate,
                        notes
                    )
                },
                modifier = Modifier.weight(1.5f),
                testTag = "master_po_receipt_submit_button"
            )
        }
    }
}

@Composable
fun BranchSkuActivationModal(
    branches: List<Branch>,
    selectedBranchId: String,
    items: List<BranchSkuActivationItem>,
    isLoading: Boolean,
    isSubmitting: Boolean,
    onSelectBranch: (String) -> Unit,
    onSaveActivation: (branchId: String, toActivate: List<String>, toDeactivate: List<String>) -> Unit,
    onCopyFromBranch: (sourceBranchId: String, targetBranchId: String) -> Unit,
    onDismiss: () -> Unit
) {
    val retailBranches = remember(branches) { branches.filter { it.isActive && !it.isHeadOffice } }
    val targetBranchId = remember(selectedBranchId, retailBranches) {
        selectedBranchId.takeIf { id -> retailBranches.any { it.id == id } }
            ?: retailBranches.firstOrNull()?.id.orEmpty()
    }
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("") }
    var copySourceBranchId by remember { mutableStateOf("") }
    val checkedMap = remember(targetBranchId, items) {
        mutableStateMapOf<String, Boolean>().apply {
            items.forEach { put(it.product.id, it.isActiveAtBranch) }
        }
    }

    LaunchedEffect(targetBranchId) {
        if (targetBranchId.isNotBlank() && items.isEmpty() && !isLoading) {
            onSelectBranch(targetBranchId)
        }
    }

    val categories = remember(items) {
        items.mapNotNull { it.product.category.trim().takeIf { c -> c.isNotBlank() } }.distinct().sorted()
    }
    val filteredItems = remember(items, searchQuery, selectedCategory) {
        val q = searchQuery.trim().lowercase()
        items.filter { item ->
            val matchCat = selectedCategory.isBlank() || item.product.category.equals(selectedCategory, ignoreCase = true)
            val matchQ = q.isBlank() || item.product.name.lowercase().contains(q) || item.product.sku.lowercase().contains(q)
            matchCat && matchQ
        }
    }
    val activeCount = checkedMap.values.count { it }
    val toActivate = items.filter { !it.isActiveAtBranch && checkedMap[it.product.id] == true }.map { it.product.id }
    val toDeactivate = items.filter { it.isActiveAtBranch && checkedMap[it.product.id] == false }.map { it.product.id }

    KasirModalDialog(
        title = "Aktivasi SKU Cabang (0 SKU Awal)",
        subtitle = "Aktifkan SKU & salin otomatis PKM, Min Display, Max Gudang, Minor, Lead Time & Safety Stock dari DC",
        onDismiss = onDismiss
    ) {
        if (retailBranches.isEmpty()) {
            EmptyStateCard(
                icon = Icons.Rounded.Inventory2,
                title = "Belum Ada Cabang Retail",
                subtitle = "Tambahkan cabang non-Pusat di menu Manajemen Cabang terlebih dahulu."
            )
            Spacer(Modifier.height(10.dp))
            GlassSecondaryButton(text = "Tutup", onClick = onDismiss, modifier = Modifier.fillMaxWidth())
        } else {
            Text("Pilih Cabang Target", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
            Spacer(Modifier.height(4.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
            ) {
                retailBranches.forEach { b ->
                    CategoryChip(
                        label = "${b.code} • ${b.name}",
                        selected = targetBranchId == b.id,
                        onClick = { onSelectBranch(b.id) }
                    )
                }
            }

            val otherBranches = remember(branches, targetBranchId) {
                branches.filter { it.isActive && it.id != targetBranchId && !it.isHeadOffice }
            }
            if (otherBranches.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Text("Salin SKU Aktif dari Cabang Lain", style = MaterialTheme.typography.labelSmall, color = InfoBlue)
                Spacer(Modifier.height(4.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
                ) {
                    otherBranches.forEach { src ->
                        CategoryChip(
                            label = "Dari ${src.code}",
                            selected = copySourceBranchId == src.id,
                            onClick = { copySourceBranchId = src.id }
                        )
                    }
                    GlassSecondaryButton(
                        text = "Salin SKU",
                        icon = Icons.Rounded.ContentCopy,
                        enabled = copySourceBranchId.isNotBlank() && !isSubmitting,
                        onClick = {
                            if (copySourceBranchId.isNotBlank()) {
                                onCopyFromBranch(copySourceBranchId, targetBranchId)
                            }
                        },
                        testTag = "copy_branch_sku_button"
                    )
                }
            }

            Spacer(Modifier.height(8.dp))
            KasirTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                label = "Cari Produk / SKU Master DC",
                leadingIcon = Icons.Rounded.Search
            )
            Spacer(Modifier.height(6.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
            ) {
                CategoryChip("Semua (${items.size})", selectedCategory.isBlank()) { selectedCategory = "" }
                categories.forEach { cat ->
                    CategoryChip(cat, selectedCategory.equals(cat, ignoreCase = true)) { selectedCategory = cat }
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                GlassSecondaryButton(
                    text = "Pilih Semua (${filteredItems.size})",
                    onClick = { filteredItems.forEach { checkedMap[it.product.id] = true } },
                    modifier = Modifier.weight(1f),
                    testTag = "sku_activation_select_all"
                )
                GlassSecondaryButton(
                    text = "Nonaktifkan Tampil",
                    onClick = { filteredItems.forEach { checkedMap[it.product.id] = false } },
                    modifier = Modifier.weight(1f),
                    testTag = "sku_activation_deselect_all"
                )
            }
            Spacer(Modifier.height(8.dp))

            if (isLoading) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 20.dp)
                ) {
                    CircularProgressIndicator(color = NeonGreen, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Memuat katalog SKU cabang...", color = TextSecondary)
                }
            } else {
                Text(
                    text = "Aktif: $activeCount/${items.size} SKU • (+${toActivate.size} baru, -${toDeactivate.size} nonaktif)",
                    style = MaterialTheme.typography.labelSmall,
                    color = NeonGreen
                )
                Spacer(Modifier.height(6.dp))
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 140.dp, max = 260.dp)
                ) {
                    items(filteredItems, key = { it.product.id }) { item ->
                        val p = item.product
                        val checked = checkedMap[p.id] == true
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (checked) NeonGreenDim.copy(alpha = 0.35f) else BgElevated)
                                .border(1.dp, if (checked) NeonGreenBorder else BorderGlass, RoundedCornerShape(12.dp))
                                .clickable { checkedMap[p.id] = !checked }
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { checkedMap[p.id] = it },
                                colors = CheckboxDefaults.colors(checkedColor = NeonGreen, checkmarkColor = OnNeonGreen)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(p.name, style = MaterialTheme.typography.bodyMedium, color = TextPrimary, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    text = "${p.sku} • PKM ${p.pkmQty} • Display ${p.displayMinCapacity} • Max ${p.maxStockCapacity} • Minor ${p.minorQty}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary
                                )
                            }
                            if (item.isActiveAtBranch) {
                                Text("Stok ${item.branchStock}", style = MaterialTheme.typography.labelSmall, fontFamily = JetBrainsMono, color = InfoBlue)
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                GlassSecondaryButton(text = "Tutup", onClick = onDismiss, modifier = Modifier.weight(1f))
                NeonPrimaryButton(
                    text = "Simpan Aktivasi SKU",
                    enabled = targetBranchId.isNotBlank() && (toActivate.isNotEmpty() || toDeactivate.isNotEmpty()) && !isSubmitting,
                    isLoading = isSubmitting,
                    onClick = { onSaveActivation(targetBranchId, toActivate, toDeactivate) },
                    modifier = Modifier.weight(1.5f),
                    testTag = "sku_activation_save_button"
                )
            }
        }
    }
}

@Composable
fun DcBadStockModal(
    entries: List<DcBadStockEntry>,
    logs: List<com.example.data.model.DcBadStockLog> = emptyList(),
    storeSettings: StoreSettings = StoreSettings(),
    isLoading: Boolean,
    isSubmitting: Boolean,
    onRefresh: () -> Unit,
    onDispose: (badStockId: String, actionStatus: String, notes: String) -> Unit,
    onFeedbackToast: (String, Boolean) -> Unit = { _, _ -> },
    onDismiss: () -> Unit
) {
    var viewTab by remember { mutableStateOf("SUMMARY") } // SUMMARY | RETURNS | LOGS
    var statusFilter by remember { mutableStateOf("ACTIVE") }
    var noteText by remember { mutableStateOf("") }
    var expandedSkuId by remember { mutableStateOf<String?>(null) }

    val filtered = remember(entries, statusFilter) {
        if (statusFilter == "ALL") entries
        else entries.filter { it.status.equals(statusFilter, ignoreCase = true) }
    }
    val activeEntries = remember(entries) { entries.filter { it.status.equals("ACTIVE", ignoreCase = true) } }
    val activeTotalQty = activeEntries.sumOf { it.qty }
    val activeTotalLoss = activeEntries.sumOf { it.totalLossCost }
    val groupedActiveByProduct = remember(activeEntries) {
        activeEntries
            .groupBy { it.productId.ifBlank { it.sku.ifBlank { it.productName } } }
            .entries
            .map { (key, list) ->
                val first = list.first()
                Triple(key, first, list.sortedByDescending { it.createdAt })
            }
            .sortedByDescending { (_, _, list) -> list.sumOf { it.qty } }
    }

    KasirModalDialog(
        title = "Bad Stock DC (BRP & BKE)",
        subtitle = "Karantina barang rusak & expired (terpisah dari stok siap jual DC)",
        onDismiss = onDismiss
    ) {
        GlassCard(highlighted = activeTotalQty > 0, modifier = Modifier.fillMaxWidth()) {
            StoreDayMetricRow("Total Bad Stock Aktif", "$activeTotalQty unit (${groupedActiveByProduct.size} SKU • ${activeEntries.size} retur)", valueColor = DangerRed, bold = true)
            StoreDayMetricRow("Estimasi Nilai Kerugian HPP", FormatUtils.formatRupiah(activeTotalLoss), valueColor = WarningAmber, bold = true)
        }
        Spacer(Modifier.height(8.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
        ) {
            CategoryChip("Rekap Produk (${groupedActiveByProduct.size})", viewTab == "SUMMARY") { viewTab = "SUMMARY" }
            CategoryChip("Per Retur (${entries.size})", viewTab == "RETURNS") { viewTab = "RETURNS" }
            CategoryChip("Mutasi (${logs.size})", viewTab == "LOGS") { viewTab = "LOGS" }
        }
        Spacer(Modifier.height(8.dp))
        GlassSecondaryButton(
            text = "Muat Ulang Bad Stock & Mutasi",
            icon = Icons.Rounded.Refresh,
            onClick = onRefresh,
            modifier = Modifier.fillMaxWidth(),
            testTag = "dc_bad_stock_refresh"
        )
        Spacer(Modifier.height(8.dp))

        when (viewTab) {
            "SUMMARY" -> {
                if (isLoading && entries.isEmpty()) {
                    CircularProgressIndicator(color = NeonGreen, modifier = Modifier.size(24.dp))
                } else if (groupedActiveByProduct.isEmpty()) {
                    EmptyStateCard(
                        icon = Icons.Rounded.Warning,
                        title = "Bad Stock Aktif Kosong",
                        subtitle = "Tidak ada stok karantina BRP/BKE aktif di gudang DC."
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        groupedActiveByProduct.forEach { (key, sample, itemEntries) ->
                            val totalQty = itemEntries.sumOf { it.qty }
                            val totalLoss = itemEntries.sumOf { it.totalLossCost }
                            val isExpanded = expandedSkuId == key
                            val branchSummary = itemEntries
                                .groupBy { it.sourceBranchName.ifBlank { it.sourceBranchId } }
                                .entries
                                .joinToString(", ") { (bName, bList) -> "$bName (${bList.sumOf { it.qty }})" }

                            GlassCard(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { expandedSkuId = if (isExpanded) null else key }
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(sample.productName, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                                        Text(
                                            text = "SKU ${sample.sku} • ${itemEntries.size} retur cabang",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TextSecondary
                                        )
                                    }
                                    StatusChip(
                                        text = "$totalQty ${sample.unit}",
                                        color = DangerRed,
                                        bgColor = DangerRedBg
                                    )
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "Total HPP: ${FormatUtils.formatRupiah(totalLoss)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontFamily = JetBrainsMono,
                                    color = WarningAmber
                                )
                                Text(
                                    text = "Asal retur: $branchSummary",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextMuted
                                )
                                if (isExpanded) {
                                    Spacer(Modifier.height(6.dp))
                                    HorizontalDivider(color = BorderGlass)
                                    Spacer(Modifier.height(6.dp))
                                    itemEntries.forEach { e ->
                                        Row(
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)
                                        ) {
                                            Text(
                                                text = "• ${e.sourceBranchName} (${e.returnCode} • ${e.sourceReturnNumber})",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = TextSecondary,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Text(
                                                text = "${e.qty} ${e.unit}",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontFamily = JetBrainsMono,
                                                color = DangerRed
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            "LOGS" -> {
                if (isLoading && logs.isEmpty()) {
                    CircularProgressIndicator(color = NeonGreen, modifier = Modifier.size(24.dp))
                } else if (logs.isEmpty()) {
                    EmptyStateCard(
                        icon = Icons.Rounded.History,
                        title = "Belum Ada Mutasi Bad Stock",
                        subtitle = "Riwayat masuk (BRP/BKE), pemusnahan, dan klaim supplier akan muncul di sini."
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        logs.forEach { log ->
                            val (typeLabel, typeColor, typeBg) = when (log.type.uppercase()) {
                                "BAD_IN" -> Triple("MASUK (${log.returnCode.ifBlank { "RETUR" }})", DangerRed, DangerRedBg)
                                "BAD_CLAIM_SUPPLIER" -> Triple("KLAIM SUPPLIER", InfoBlue, InfoBlueBg)
                                else -> Triple("DIMUSNAHKAN", WarningAmber, WarningAmberBg)
                            }
                            val qtySign = if (log.qtyChange > 0) "+${log.qtyChange}" else "${log.qtyChange}"
                            GlassCard(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(log.productName, style = MaterialTheme.typography.titleSmall, color = TextPrimary, modifier = Modifier.weight(1f))
                                    StatusChip(text = typeLabel, color = typeColor, bgColor = typeBg)
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "$qtySign ${log.unit}  (${log.badStockBefore} → ${log.badStockAfter}) • HPP ${FormatUtils.formatRupiah(log.totalLossCost)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontFamily = JetBrainsMono,
                                    color = typeColor
                                )
                                Text(
                                    text = buildString {
                                        val biz = log.businessDate.ifBlank { FormatUtils.toApiDateKey(log.createdAt) }
                                        append(FormatUtils.apiDateToDisplay(biz))
                                        if (log.sourceBranchName.isNotBlank()) append(" • ${log.sourceBranchName}")
                                        if (log.createdBy.isNotBlank()) append(" • Oleh ${log.createdBy}")
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary
                                )
                                if (log.notes.isNotBlank()) {
                                    Text(log.notes, style = MaterialTheme.typography.labelSmall, color = TextMuted)
                                }
                            }
                        }
                    }
                }
            }

            else -> {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
                ) {
                    CategoryChip("Aktif (${activeEntries.size})", statusFilter == "ACTIVE") { statusFilter = "ACTIVE" }
                    CategoryChip("Dimusnahkan", statusFilter == "WRITTEN_OFF") { statusFilter = "WRITTEN_OFF" }
                    CategoryChip("Klaim Supplier", statusFilter == "CLAIMED_SUPPLIER") { statusFilter = "CLAIMED_SUPPLIER" }
                    CategoryChip("Semua", statusFilter == "ALL") { statusFilter = "ALL" }
                }
                Spacer(Modifier.height(8.dp))
                KasirTextField(
                    value = noteText,
                    onValueChange = { noteText = it.take(160) },
                    label = "Catatan Pemusnahan / Klaim (Opsional)"
                )
                Spacer(Modifier.height(8.dp))

                if (isLoading && entries.isEmpty()) {
                    CircularProgressIndicator(color = NeonGreen, modifier = Modifier.size(24.dp))
                } else if (filtered.isEmpty()) {
                    EmptyStateCard(
                        icon = Icons.Rounded.Warning,
                        title = "Tidak Ada Data Bad Stock",
                        subtitle = "Belum ada entri Bad Stock DC pada filter status ini."
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        filtered.forEach { entry ->
                            val (stColor, stBg) = when (entry.status.uppercase()) {
                                "ACTIVE" -> DangerRed to DangerRedBg
                                "CLAIMED_SUPPLIER" -> InfoBlue to InfoBlueBg
                                else -> TextMuted to BgElevated
                            }
                            GlassCard(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(entry.productName, style = MaterialTheme.typography.titleSmall, color = TextPrimary, modifier = Modifier.weight(1f))
                                    StatusChip(text = "${entry.returnCode} • ${entry.status}", color = stColor, bgColor = stBg)
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "SKU ${entry.sku} • ${entry.qty} ${entry.unit} • HPP ${FormatUtils.formatRupiah(entry.totalLossCost)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontFamily = JetBrainsMono,
                                    color = WarningAmber
                                )
                                Text(
                                    text = "Asal: ${entry.sourceBranchName} • Retur ${entry.sourceReturnNumber}" +
                                        if (entry.refTransferNumber.isNotBlank()) " • Ref ${entry.refTransferNumber}" else "",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary
                                )
                                if (entry.reason.isNotBlank()) {
                                    Text("Alasan: ${entry.reason}", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                                }
                                if (entry.status.equals("ACTIVE", ignoreCase = true)) {
                                    Spacer(Modifier.height(8.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                        GlassSecondaryButton(
                                            text = "Klaim Supplier",
                                            contentColor = InfoBlue,
                                            borderColor = InfoBlue.copy(alpha = 0.45f),
                                            enabled = !isSubmitting,
                                            onClick = { onDispose(entry.id, "CLAIMED_SUPPLIER", noteText) },
                                            modifier = Modifier.weight(1f),
                                            testTag = "bad_stock_claim_${entry.id}"
                                        )
                                        DangerButton(
                                            text = "Musnahkan",
                                            enabled = !isSubmitting,
                                            isLoading = isSubmitting,
                                            onClick = { onDispose(entry.id, "WRITTEN_OFF", noteText) },
                                            modifier = Modifier.weight(1f),
                                            testTag = "bad_stock_writeoff_${entry.id}"
                                        )
                                    }
                                } else {
                                    if (entry.dispositionNotes.isNotBlank()) {
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = "Tindak Lanjut (${entry.resolvedBy}): ${entry.dispositionNotes}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = InfoBlue
                                        )
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    LogisticsPrintActionRow(
                                        target = DocumentPrintTarget.BadStockDisposalDoc(entry),
                                        storeSettings = storeSettings,
                                        onFeedbackToast = onFeedbackToast,
                                        testTagPrefix = "bad_stock_print_${entry.id}"
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
