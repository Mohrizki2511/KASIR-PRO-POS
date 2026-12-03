package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.Store
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.BluetoothPrinterConfig
import com.example.data.model.BranchDayMonitorItem
import com.example.data.model.SafeDrop
import com.example.data.model.StoreDay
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
import kotlin.math.abs

@Composable
fun StoreDaySummaryModal(
    storeDay: StoreDay,
    isOwner: Boolean,
    bluetoothConfig: BluetoothPrinterConfig,
    isPrintingBluetooth: Boolean,
    isSubmitting: Boolean,
    storeSettings: StoreSettings = StoreSettings(),
    onFeedbackToast: (String, Boolean) -> Unit = { _, _ -> },
    onPrintBluetooth: () -> Unit,
    onRetrySync: () -> Unit,
    onRequestReopen: () -> Unit,
    onDismiss: () -> Unit
) {
    val isPendingSync = storeDay.eodStatus.equals("PENDING_SYNC", ignoreCase = true) || storeDay.isPendingSync

    KasirModalDialog(
        title = "Ringkasan Hari Toko (EOD)",
        subtitle = "${storeDay.branchName.ifBlank { "Cabang" }} • ${FormatUtils.apiDateToDisplay(storeDay.businessDate)}",
        onDismiss = onDismiss
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            StatusChip(
                text = when {
                    storeDay.isLocked -> "TERKUNCI"
                    storeDay.eodStatus.equals("REOPENED", ignoreCase = true) -> "DIBUKA ULANG"
                    else -> "TERBUKA"
                },
                color = if (storeDay.isLocked) InfoBlue else WarningAmber,
                bgColor = if (storeDay.isLocked) InfoBlueBg else WarningAmberBg
            )
            StatusChip(
                text = when {
                    isPendingSync -> "PENDING SYNC"
                    storeDay.eodStatus.equals("SENT_TO_HO", ignoreCase = true) -> "TERKIRIM KE PUSAT"
                    else -> storeDay.eodStatus
                },
                color = if (isPendingSync) WarningAmber else NeonGreen,
                bgColor = if (isPendingSync) WarningAmberBg else NeonGreenDim
            )
        }

        Spacer(Modifier.height(10.dp))

        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "Rekap Penjualan & Laba",
                style = MaterialTheme.typography.titleSmall,
                color = TextPrimary
            )
            Spacer(Modifier.height(6.dp))
            StoreDayMetricRow("Total Transaksi", "${storeDay.totalTxCount} nota")
            if (storeDay.voidTxCount > 0) {
                StoreDayMetricRow(
                    label = "Void Transaksi",
                    value = "${storeDay.voidTxCount}x (${FormatUtils.formatRupiah(storeDay.voidTxAmount)})",
                    valueColor = WarningAmber
                )
            }
            StoreDayMetricRow("Penjualan Kotor", FormatUtils.formatRupiah(storeDay.grossSales))
            if (storeDay.totalDiscount + storeDay.totalRedeemDiscount > 0.0) {
                StoreDayMetricRow(
                    "Diskon + Redeem Poin",
                    "-${FormatUtils.formatRupiah(storeDay.totalDiscount + storeDay.totalRedeemDiscount)}"
                )
            }
            if (storeDay.totalTax > 0.0) {
                StoreDayMetricRow("Pajak / PPN", FormatUtils.formatRupiah(storeDay.totalTax))
            }
            StoreDayMetricRow("Omzet Bersih", FormatUtils.formatRupiah(storeDay.netSales), valueColor = NeonGreen, bold = true)
            StoreDayMetricRow("Total HPP", FormatUtils.formatRupiah(storeDay.totalCost))
            StoreDayMetricRow("Laba Kotor", FormatUtils.formatRupiah(storeDay.grossProfit), valueColor = InfoBlue, bold = true)
        }

        Spacer(Modifier.height(8.dp))

        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "Rekonsiliasi Kas & Non-Tunai",
                style = MaterialTheme.typography.titleSmall,
                color = TextPrimary
            )
            Spacer(Modifier.height(6.dp))
            StoreDayMetricRow("Modal Brankas (SOD)", FormatUtils.formatRupiah(storeDay.openingSafeCash))
            StoreDayMetricRow("Modal Shift Kasir", FormatUtils.formatRupiah(storeDay.totalShiftOpeningCash))
            StoreDayMetricRow("Penjualan Tunai", FormatUtils.formatRupiah(storeDay.cashSales))
            StoreDayMetricRow("Safe Drop / Setor Bank", "-${FormatUtils.formatRupiah(storeDay.safeDropsTotal)}")
            StoreDayMetricRow("Pengeluaran / OPEX Kas", "-${FormatUtils.formatRupiah(storeDay.cashExpensesTotal)}")
            HorizontalDivider(color = BorderGlass, modifier = Modifier.padding(vertical = 6.dp))
            StoreDayMetricRow("Kas Sistem", FormatUtils.formatRupiah(storeDay.expectedCash))
            StoreDayMetricRow("Kas Aktual Fisik", FormatUtils.formatRupiah(storeDay.actualCash), bold = true)
            StoreDayMetricRow(
                label = "Selisih Kas",
                value = FormatUtils.formatRupiah(storeDay.cashVariance),
                valueColor = if (storeDay.isWithinTolerance) NeonGreen else DangerRed,
                bold = true
            )
            if (storeDay.varianceReason.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Alasan Selisih: ${storeDay.varianceReason}",
                    style = MaterialTheme.typography.bodySmall,
                    color = WarningAmber
                )
                if (storeDay.varianceApproved) {
                    Text(
                        text = "Disetujui oleh: ${storeDay.varianceApprovedBy.ifBlank { "-" }}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }
            }
            HorizontalDivider(color = BorderGlass, modifier = Modifier.padding(vertical = 6.dp))
            StoreDayMetricRow("QRIS (Sistem / Aktual)", "${FormatUtils.formatRupiah(storeDay.qrisSales)} / ${FormatUtils.formatRupiah(storeDay.actualQrisSettlement)}")
            StoreDayMetricRow("Transfer (Sistem / Aktual)", "${FormatUtils.formatRupiah(storeDay.transferSales)} / ${FormatUtils.formatRupiah(storeDay.actualTransferSettlement)}")
            StoreDayMetricRow("Debit (Sistem / Aktual)", "${FormatUtils.formatRupiah(storeDay.debitSales)} / ${FormatUtils.formatRupiah(storeDay.actualDebitSettlement)}")
            StoreDayMetricRow(
                label = "Selisih Non-Tunai",
                value = FormatUtils.formatRupiah(storeDay.nonCashVariance),
                valueColor = if (abs(storeDay.nonCashVariance) <= 0.5) NeonGreen else WarningAmber
            )
        }

        Spacer(Modifier.height(8.dp))

        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "Operasional & Audit Trail",
                style = MaterialTheme.typography.titleSmall,
                color = TextPrimary
            )
            Spacer(Modifier.height(6.dp))
            StoreDayMetricRow("SOD Dibuka", "${storeDay.openedBy.ifBlank { "-" }} • ${FormatUtils.formatDateTimeDisplay(storeDay.openedAt)}")
            if (storeDay.closedAt.isNotBlank()) {
                StoreDayMetricRow("EOD Ditutup", "${storeDay.closedBy.ifBlank { "-" }} • ${FormatUtils.formatDateTimeDisplay(storeDay.closedAt)}")
            }
            if (storeDay.unlockedAt.isNotBlank()) {
                StoreDayMetricRow("Dibuka Ulang", "${storeDay.unlockedBy.ifBlank { "-" }} • ${FormatUtils.formatDateTimeDisplay(storeDay.unlockedAt)}", valueColor = WarningAmber)
                if (storeDay.unlockReason.isNotBlank()) {
                    Text(
                        text = "Alasan Buka Ulang: ${storeDay.unlockReason}",
                        style = MaterialTheme.typography.labelSmall,
                        color = WarningAmber
                    )
                }
            }
            if (storeDay.autoPoNumber.isNotBlank()) {
                StoreDayMetricRow(
                    label = "PO Otomatis EOD",
                    value = "${storeDay.autoPoNumber} (${storeDay.autoPoItemCount} SKU)",
                    valueColor = InfoBlue,
                    bold = true
                )
            }
            if (storeDay.notes.isNotBlank()) {
                Text(
                    text = "Catatan: ${storeDay.notes}",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            if (storeDay.auditTrail.isNotEmpty()) {
                HorizontalDivider(color = BorderGlass, modifier = Modifier.padding(vertical = 8.dp))
                Text(
                    text = "Jejak Audit (${storeDay.auditTrail.size})",
                    style = MaterialTheme.typography.labelMedium,
                    color = InfoBlue
                )
                Spacer(Modifier.height(6.dp))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    storeDay.auditTrail.reversed().forEach { entry ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(SurfaceGlassBright.copy(alpha = 0.55f))
                                .padding(8.dp)
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                StatusChip(
                                    text = entry.action,
                                    color = if (entry.action.contains("REOPEN") || entry.action.contains("VOID")) WarningAmber else InfoBlue,
                                    bgColor = if (entry.action.contains("REOPEN") || entry.action.contains("VOID")) WarningAmberBg else InfoBlueBg
                                )
                                Text(
                                    text = FormatUtils.formatDateTimeDisplay(entry.timestamp),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = JetBrainsMono,
                                    color = TextMuted
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "Oleh: ${entry.actor.ifBlank { "-" }}",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                            if (entry.notes.isNotBlank()) {
                                Text(
                                    text = entry.notes,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        if (isPendingSync) {
            NeonPrimaryButton(
                text = "Kirim Ulang Laporan EOD (Sync)",
                icon = Icons.Rounded.Sync,
                isLoading = isSubmitting,
                onClick = onRetrySync,
                modifier = Modifier.fillMaxWidth(),
                testTag = "eod_retry_sync_button"
            )
            Spacer(Modifier.height(8.dp))
        }

        Text("Cetak / Bagikan Laporan EOD", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
        Spacer(Modifier.height(6.dp))
        LogisticsPrintActionRow(
            target = DocumentPrintTarget.StoreDayDoc(storeDay),
            storeSettings = storeSettings,
            onFeedbackToast = onFeedbackToast,
            testTagPrefix = "eod_summary_print"
        )
        Spacer(Modifier.height(8.dp))

        GlassSecondaryButton(
            text = if (bluetoothConfig.isConnected) "Cetak Laporan EOD (Bluetooth)" else "Hubungkan & Cetak EOD",
            icon = Icons.Rounded.Print,
            enabled = !isPrintingBluetooth,
            onClick = onPrintBluetooth,
            modifier = Modifier.fillMaxWidth(),
            testTag = "eod_print_bluetooth_button"
        )

        if (isOwner && storeDay.isLocked) {
            Spacer(Modifier.height(8.dp))
            DangerButton(
                text = "Buka Ulang EOD (Khusus Owner)",
                icon = Icons.Rounded.LockOpen,
                enabled = !isSubmitting,
                onClick = onRequestReopen,
                modifier = Modifier.fillMaxWidth(),
                testTag = "eod_reopen_button"
            )
        }
    }
}

@Composable
fun StoreDayHistoryModal(
    storeDays: List<StoreDay>,
    safeDrops: List<SafeDrop>,
    isLoading: Boolean,
    onSelectStoreDay: (StoreDay) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Hari Bisnis, 1 = Log Safe Drop

    KasirModalDialog(
        title = "Riwayat SOD, EOD & Brankas",
        subtitle = "Daftar hari operasional dan setoran kas cabang",
        onDismiss = onDismiss
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            HistoryTabPill(
                label = "Hari Bisnis (${storeDays.size})",
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                modifier = Modifier
                    .weight(1f)
                    .testTag("storeday_tab_days")
            )
            HistoryTabPill(
                label = "Safe Drop (${safeDrops.size})",
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                modifier = Modifier
                    .weight(1f)
                    .testTag("storeday_tab_drops")
            )
        }

        Spacer(Modifier.height(10.dp))

        if (isLoading && storeDays.isEmpty() && safeDrops.isEmpty()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 24.dp)
            ) {
                CircularProgressIndicator(color = NeonGreen, modifier = Modifier.size(24.dp))
                Spacer(Modifier.width(10.dp))
                Text("Memuat riwayat...", color = TextSecondary)
            }
            return@KasirModalDialog
        }

        if (selectedTab == 0) {
            if (storeDays.isEmpty()) {
                EmptyStateCard(
                    icon = Icons.Rounded.History,
                    title = "Belum Ada Riwayat SOD/EOD",
                    subtitle = "Jalankan Start of Day untuk memulai siklus operasional toko."
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    storeDays.forEach { day ->
                        val pending = day.eodStatus.equals("PENDING_SYNC", ignoreCase = true) || day.isPendingSync
                        GlassCard(
                            highlighted = day.isOpenForBusiness,
                            onClick = { onSelectStoreDay(day) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("store_day_card_${day.id}")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${FormatUtils.apiDateToDisplay(day.businessDate)} • ${day.branchName.ifBlank { "Cabang" }}",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "SOD: ${day.openedBy.ifBlank { "-" }} • EOD: ${day.closedBy.ifBlank { "Belum" }}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextSecondary
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                StatusChip(
                                    text = when {
                                        day.isOpenForBusiness -> "OPEN"
                                        pending -> "PENDING SYNC"
                                        day.isLocked -> "TERKUNCI"
                                        else -> day.eodStatus
                                    },
                                    color = when {
                                        day.isOpenForBusiness -> NeonGreen
                                        pending -> WarningAmber
                                        else -> InfoBlue
                                    },
                                    bgColor = when {
                                        day.isOpenForBusiness -> NeonGreenDim
                                        pending -> WarningAmberBg
                                        else -> InfoBlueBg
                                    }
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            Row(
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "Omzet: ${FormatUtils.formatRupiah(day.netSales)} (${day.totalTxCount} trx)",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = JetBrainsMono,
                                    color = NeonGreen
                                )
                                Text(
                                    text = "Selisih: ${FormatUtils.formatRupiah(day.cashVariance)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = JetBrainsMono,
                                    color = if (day.isWithinTolerance) TextSecondary else DangerRed
                                )
                            }
                        }
                    }
                }
            }
        } else {
            if (safeDrops.isEmpty()) {
                EmptyStateCard(
                    icon = Icons.Rounded.Savings,
                    title = "Belum Ada Catatan Safe Drop",
                    subtitle = "Pemindahan uang tunai ke brankas atau bank akan muncul di sini."
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    safeDrops.forEach { drop ->
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (drop.type == "BANK_DEPOSIT") "Setoran ke Bank" else "Safe Drop Brankas",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = TextPrimary
                                    )
                                    Text(
                                        text = "${FormatUtils.apiDateToDisplay(drop.businessDate)} • ${drop.branchName}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextSecondary
                                    )
                                    if (drop.referenceNo.isNotBlank() || drop.notes.isNotBlank()) {
                                        Text(
                                            text = listOfNotNull(
                                                drop.referenceNo.takeIf { it.isNotBlank() }?.let { "Ref: $it" },
                                                drop.notes.takeIf { it.isNotBlank() }
                                            ).joinToString(" • "),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TextMuted
                                        )
                                    }
                                }
                                Spacer(Modifier.width(8.dp))
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = FormatUtils.formatRupiah(drop.amount),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontFamily = JetBrainsMono,
                                        color = NeonGreen,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = drop.createdBy.ifBlank { "-" },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextMuted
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

@Composable
private fun HistoryTabPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) NeonGreenDim else SurfaceGlassBright.copy(alpha = 0.6f))
            .border(
                1.dp,
                if (selected) NeonGreenBorder else BorderGlass,
                RoundedCornerShape(12.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 10.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) NeonGreen else TextSecondary,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun BranchDayMonitorModal(
    monitors: List<BranchDayMonitorItem>,
    isLoading: Boolean,
    isSubmitting: Boolean,
    onRefresh: () -> Unit,
    onSelectStoreDay: (StoreDay) -> Unit,
    onRetrySync: (String) -> Unit,
    onRequestReopen: (StoreDay) -> Unit,
    onDismiss: () -> Unit
) {
    val totalBranches = monitors.size
    val openedToday = monitors.count { it.todayStoreDay != null }
    val sentToday = monitors.count { it.todayStoreDay?.eodStatus.equals("SENT_TO_HO", ignoreCase = true) }
    val alertCount = monitors.count { it.hasAlert }

    KasirModalDialog(
        title = "Pantau SOD & EOD Cabang",
        subtitle = "Pemantauan status operasional seluruh cabang hari ini",
        onDismiss = onDismiss
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            MonitorSummaryTile("Cabang", "$totalBranches", InfoBlue, Modifier.weight(1f))
            MonitorSummaryTile("Sudah SOD", "$openedToday", NeonGreen, Modifier.weight(1f))
            MonitorSummaryTile("EOD Kirim", "$sentToday", InfoBlue, Modifier.weight(1f))
            MonitorSummaryTile("Alert", "$alertCount", if (alertCount > 0) DangerRed else TextMuted, Modifier.weight(1f))
        }

        Spacer(Modifier.height(10.dp))

        GlassSecondaryButton(
            text = if (isLoading) "Memuat Status Cabang..." else "Refresh Status Cabang",
            icon = Icons.Rounded.Refresh,
            enabled = !isLoading,
            onClick = onRefresh,
            modifier = Modifier.fillMaxWidth(),
            testTag = "branch_monitor_refresh_button"
        )

        Spacer(Modifier.height(10.dp))

        if (isLoading && monitors.isEmpty()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 24.dp)
            ) {
                CircularProgressIndicator(color = NeonGreen, modifier = Modifier.size(24.dp))
                Spacer(Modifier.width(10.dp))
                Text("Mengambil status cabang...", color = TextSecondary)
            }
            return@KasirModalDialog
        }

        if (monitors.isEmpty()) {
            EmptyStateCard(
                icon = Icons.Rounded.Store,
                title = "Belum Ada Cabang Aktif",
                subtitle = "Tambahkan cabang terlebih dahulu di Manajemen Cabang."
            )
            return@KasirModalDialog
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            monitors.forEach { item ->
                val day = item.todayStoreDay ?: item.latestStoreDay
                val isPendingSync = day != null && (day.eodStatus.equals("PENDING_SYNC", ignoreCase = true) || day.isPendingSync)
                GlassCard(
                    highlighted = item.hasAlert,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("branch_monitor_card_${item.branch.id}")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${item.branch.code} • ${item.branch.name}",
                                style = MaterialTheme.typography.titleSmall,
                                color = TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (day != null) {
                                    "Hari Bisnis: ${FormatUtils.apiDateToDisplay(day.businessDate)} • Shift OPEN: ${item.openShiftCount}"
                                } else {
                                    "Belum ada SOD (${FormatUtils.apiDateToDisplay(item.targetDate)})"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        StatusChip(
                            text = item.statusLabel.ifBlank { "-" },
                            color = if (item.hasAlert) WarningAmber else NeonGreen,
                            bgColor = if (item.hasAlert) WarningAmberBg else NeonGreenDim
                        )
                    }

                    if (item.alerts.isNotEmpty()) {
                        Spacer(Modifier.height(6.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            item.alerts.forEach { alertMsg ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(DangerRedBg)
                                        .padding(horizontal = 8.dp, vertical = 5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Warning,
                                        contentDescription = null,
                                        tint = DangerRed,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = alertMsg,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = DangerRed
                                    )
                                }
                            }
                        }
                    }

                    if (day != null) {
                        Spacer(Modifier.height(6.dp))
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Omzet: ${FormatUtils.formatRupiah(day.netSales)}",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = JetBrainsMono,
                                color = NeonGreen
                            )
                            Text(
                                text = "Selisih: ${FormatUtils.formatRupiah(day.cashVariance)}",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = JetBrainsMono,
                                color = if (day.isWithinTolerance) TextSecondary else DangerRed
                            )
                        }

                        Spacer(Modifier.height(8.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            GlassSecondaryButton(
                                text = "Detail",
                                onClick = { onSelectStoreDay(day) },
                                modifier = Modifier.weight(1f),
                                testTag = "monitor_detail_${day.id}"
                            )
                            if (isPendingSync) {
                                NeonPrimaryButton(
                                    text = "Sync",
                                    icon = Icons.Rounded.Sync,
                                    enabled = !isSubmitting,
                                    onClick = { onRetrySync(day.id) },
                                    modifier = Modifier.weight(1f),
                                    testTag = "monitor_sync_${day.id}"
                                )
                            } else if (day.isLocked) {
                                GlassSecondaryButton(
                                    text = "Buka Ulang",
                                    icon = Icons.Rounded.LockOpen,
                                    contentColor = WarningAmber,
                                    enabled = !isSubmitting,
                                    onClick = { onRequestReopen(day) },
                                    modifier = Modifier.weight(1.2f),
                                    testTag = "monitor_reopen_${day.id}"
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
private fun MonitorSummaryTile(
    label: String,
    value: String,
    accent: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(SurfaceGlassBright.copy(alpha = 0.7f))
            .border(1.dp, BorderGlass, RoundedCornerShape(10.dp))
            .padding(vertical = 8.dp, horizontal = 4.dp)
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            fontFamily = JetBrainsMono,
            color = accent,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun ReopenEodModal(
    storeDay: StoreDay,
    isSubmitting: Boolean,
    onConfirmReopen: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var reason by remember { mutableStateOf("") }

    KasirModalDialog(
        title = "Buka Ulang EOD (Owner)",
        subtitle = "${storeDay.branchName} • Tanggal ${FormatUtils.apiDateToDisplay(storeDay.businessDate)}",
        onDismiss = onDismiss
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(WarningAmberBg)
                .border(1.dp, WarningAmber.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                .padding(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = null,
                    tint = WarningAmber,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Membuka ulang EOD akan melepas kunci transaksi & void cabang pada tanggal ini serta mencatat audit trail.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextPrimary
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        KasirTextField(
            value = reason,
            onValueChange = { reason = it.take(300) },
            label = "Alasan Buka Ulang EOD *",
            placeholder = "Contoh: Koreksi void transaksi atau input pengeluaran susulan",
            singleLine = false,
            maxLines = 3,
            testTag = "reopen_eod_reason_input"
        )

        Spacer(Modifier.height(14.dp))

        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            GlassSecondaryButton(
                text = "Batal",
                onClick = onDismiss,
                modifier = Modifier.weight(1f)
            )
            DangerButton(
                text = "Buka Ulang EOD",
                icon = Icons.Rounded.LockOpen,
                enabled = reason.trim().isNotEmpty() && !isSubmitting,
                isLoading = isSubmitting,
                onClick = { onConfirmReopen(reason.trim()) },
                modifier = Modifier.weight(1.3f),
                testTag = "reopen_eod_confirm_button"
            )
        }
    }
}
