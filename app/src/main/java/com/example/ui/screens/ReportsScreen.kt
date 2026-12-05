package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FactCheck
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Receipt
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Store
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.BranchPerformanceItem
import com.example.data.model.DateRangeFilter
import com.example.data.model.Expense
import com.example.data.model.ExportReportType
import com.example.data.model.OpnameLossItem
import com.example.data.model.OpnameLossSummary
import com.example.data.model.Product
import com.example.data.model.StockLog
import com.example.ui.PosOverlay
import com.example.ui.PosUiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassSecondaryButton
import com.example.ui.components.KasirModalDialog
import com.example.ui.components.KasirTextField
import com.example.ui.components.NeonPrimaryButton
import com.example.ui.components.safeSystemBarsWithImePadding
import com.example.ui.components.SkeletonBox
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
import com.example.ui.theme.PurpleAccent
import com.example.ui.theme.SurfaceGlassBright
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningAmberBg
import com.example.util.FormatUtils

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportsScreen(
    state: PosUiState,
    onUpdateDateFilter: (DateRangeFilter, String, String) -> Unit,
    onSelectBranchFilter: (String) -> Unit = {},
    onRefresh: () -> Unit,
    onLoadMoreExpenses: () -> Unit,
    onOpenOverlay: (PosOverlay) -> Unit
) {
    val isAdmin = state.currentUser?.isAdmin == true
    var showDatePicker by remember { mutableStateOf(false) }
    var showAllOpname by remember { mutableStateOf(false) }
    val allKnownProducts = remember(state.catalogProducts, state.posProducts) {
        (state.catalogProducts + state.posProducts).distinctBy { it.id }
    }
    val opnameSummary = remember(state.reportOpnameLogs, allKnownProducts) {
        buildOpnameLossSummary(state.reportOpnameLogs, allKnownProducts)
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (state.isAdminDc) "Laporan Stok & Operasional" else "Laporan & Keuangan",
                        style = MaterialTheme.typography.headlineMedium,
                        color = TextPrimary
                    )
                    val branchScopeLabel = if (state.isOwner && state.effectiveReportBranchId.equals("ALL", ignoreCase = true)) {
                        "Konsolidasi Semua Cabang (${state.branches.count { it.isActive }} cabang aktif)"
                    } else {
                        val br = state.branches.firstOrNull { it.id == state.effectiveReportBranchId }
                        br?.let { "Cabang: ${it.name}" } ?: state.activeBranchLabel
                    }
                    if (state.branches.isNotEmpty()) {
                        Text(
                            text = branchScopeLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = NeonGreen
                        )
                    }
                    if (state.reportDateFilter == DateRangeFilter.CUSTOM && state.reportCustomFrom.isNotBlank()) {
                        Text(
                            text = "${FormatUtils.apiDateToDisplay(state.reportCustomFrom)} - ${FormatUtils.apiDateToDisplay(state.reportCustomTo)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = InfoBlue
                        )
                    }
                }
                IconButton(onClick = onRefresh, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Segarkan laporan", tint = NeonGreen)
                }
            }
        }

        if (state.isOwner && state.branches.isNotEmpty()) {
            item {
                BranchFilterStrip(
                    branches = state.branches,
                    selectedBranchId = state.effectiveReportBranchId,
                    onSelectBranch = onSelectBranchFilter
                )
            }
        }

        item {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
            ) {
                DateRangeFilter.entries.forEach { df ->
                    CategoryChip(
                        label = if (df == DateRangeFilter.CUSTOM) "Custom" else df.label,
                        selected = state.reportDateFilter == df,
                        onClick = {
                            if (df == DateRangeFilter.CUSTOM) showDatePicker = true
                            else onUpdateDateFilter(df, state.reportCustomFrom, state.reportCustomTo)
                        }
                    )
                }
            }
        }

        if (state.isLoadingReports && state.dashboardSummary == null) {
            items(3) {
                SkeletonBox(modifier = Modifier.fillMaxWidth().height(92.dp))
            }
        } else {
            val summary = state.dashboardSummary
            if (summary == null) {
                item {
                    EmptyStateCard(
                        icon = Icons.Rounded.Analytics,
                        title = "Ringkasan Belum Tersedia",
                        subtitle = "Pastikan koneksi internet aktif untuk memuat laporan dari Cloud Firestore.",
                        actionLabel = "Muat Ulang",
                        onAction = onRefresh
                    )
                }
            } else {
                // Main metrics grid
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        MetricCard(
                            label = "Total Omzet",
                            value = FormatUtils.formatRupiah(summary.totalRevenue),
                            accent = NeonGreen,
                            modifier = Modifier.weight(1f)
                        )
                        MetricCard(
                            label = "Jumlah Transaksi",
                            value = "${summary.transactionCount}",
                            accent = InfoBlue,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        MetricCard(
                            label = "Rata-rata Belanja",
                            value = FormatUtils.formatRupiah(summary.avgBasketSize),
                            accent = PurpleAccent,
                            modifier = Modifier.weight(1f)
                        )
                        MetricCard(
                            label = "Biaya Operasional (OPEX)",
                            value = FormatUtils.formatRupiah(summary.totalExpenses),
                            accent = WarningAmber,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                if (isAdmin && !state.isAdminDc) {
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            MetricCard(
                                label = "Total HPP",
                                value = FormatUtils.formatRupiah(summary.totalCost),
                                accent = TextSecondary,
                                modifier = Modifier.weight(1f)
                            )
                            MetricCard(
                                label = "Laba Kotor",
                                value = FormatUtils.formatRupiah(summary.grossProfit),
                                accent = InfoBlue,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    item {
                        val marginLabel = String.format(FormatUtils.localeId, "%.2f%%", summary.grossMarginPercent)
                        GlassCard(highlighted = true, modifier = Modifier.fillMaxWidth()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Laba Bersih",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = TextSecondary
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = FormatUtils.formatRupiah(summary.netProfit),
                                        style = MaterialTheme.typography.headlineMedium,
                                        fontFamily = JetBrainsMono,
                                        color = if (summary.netProfit >= 0) NeonGreen else DangerRed,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = InfoBlue.copy(alpha = 0.14f),
                                    border = androidx.compose.foundation.BorderStroke(1.dp, InfoBlue.copy(alpha = 0.4f))
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.End,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                    ) {
                                        Text(
                                            text = "Margin (%)",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TextSecondary
                                        )
                                        Text(
                                            text = marginLabel,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontFamily = JetBrainsMono,
                                            color = InfoBlue,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }
                    if (summary.totalStockSpend > 0.0) {
                        item {
                            GlassCard(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Arus Kas Modal Stok (Non-OPEX)",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = InfoBlue,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = "Pembelian stok & bayar hutang supplier tidak mengurangi laba bersih (dihitung via HPP saat terjual).",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TextSecondary
                                        )
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = FormatUtils.formatRupiah(summary.totalStockSpend),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontFamily = JetBrainsMono,
                                        color = InfoBlue,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }

                // Payment Breakdown Visualization (local Canvas bar + breakdown rows)
                if (summary.paymentBreakdown.isNotEmpty()) {
                    item {
                        val totalAmt = summary.paymentBreakdown.sumOf { it.amount }.coerceAtLeast(1.0)
                        val palette = listOf(NeonGreen, InfoBlue, PurpleAccent, WarningAmber)

                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = "Komposisi Metode Pembayaran",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                            Spacer(Modifier.height(12.dp))

                            // Stacked segmented Canvas bar
                            Canvas(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(16.dp)
                                    .clip(RoundedCornerShape(50))
                            ) {
                                var startX = 0f
                                summary.paymentBreakdown.forEachIndexed { idx, item ->
                                    val fraction = (item.amount / totalAmt).toFloat().coerceIn(0f, 1f)
                                    val segWidth = size.width * fraction
                                    if (segWidth > 0f) {
                                        drawRoundRect(
                                            color = palette[idx % palette.size],
                                            topLeft = Offset(startX, 0f),
                                            size = Size(segWidth, size.height),
                                            cornerRadius = CornerRadius(4f, 4f)
                                        )
                                        startX += segWidth
                                    }
                                }
                            }

                            Spacer(Modifier.height(12.dp))
                            summary.paymentBreakdown.forEachIndexed { idx, item ->
                                val pct = ((item.amount / totalAmt) * 100).toInt()
                                val barColor = palette[idx % palette.size]
                                Column(modifier = Modifier.padding(vertical = 4.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Box(
                                                modifier = Modifier
                                                    .size(10.dp)
                                                    .clip(CircleShape)
                                                    .background(barColor)
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            Text(
                                                text = "${item.method} (${item.count} trx • $pct%)",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = TextPrimary
                                            )
                                        }
                                        Text(
                                            text = FormatUtils.formatRupiah(item.amount),
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontFamily = JetBrainsMono,
                                            color = barColor,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }
                            val collectedSum = summary.paymentBreakdown.sumOf { it.amount }
                            val showPayDiff = kotlin.math.abs(collectedSum - summary.totalRevenue) > 0.5 ||
                                summary.totalDiscount > 0.5 || summary.totalTax > 0.5
                            if (showPayDiff) {
                                Spacer(Modifier.height(8.dp))
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                                Spacer(Modifier.height(6.dp))
                                val detailParts = buildList {
                                    add("Uang Masuk: ${FormatUtils.formatRupiah(collectedSum)}")
                                    if (summary.totalDiscount > 0.5) add("Diskon/Poin: -${FormatUtils.formatRupiah(summary.totalDiscount)}")
                                    if (summary.totalTax > 0.5) add("PPN: +${FormatUtils.formatRupiah(summary.totalTax)}")
                                }.joinToString(" • ")
                                Text(
                                    text = detailParts,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary
                                )
                            }
                        }
                    }
                }

                // Branch Comparison Section (Owner Consolidated View)
                if (state.isOwner && summary.branchBreakdown.isNotEmpty()) {
                    item {
                        BranchComparisonCard(
                            branches = summary.branchBreakdown,
                            totalConsolidatedRevenue = summary.totalRevenue,
                            onSelectBranch = onSelectBranchFilter,
                            onExportConsolidated = {
                                onOpenOverlay(PosOverlay.ExportReportsModal(ExportReportType.BRANCH_CONSOLIDATED))
                            }
                        )
                    }
                }

                // Top 10 Products
                if (summary.topProducts.isNotEmpty()) {
                    item {
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = "Produk Terlaris (Top 10)",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                            Spacer(Modifier.height(8.dp))
                            summary.topProducts.take(10).forEachIndexed { idx, top ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 6.dp)
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${idx + 1}. ${top.name}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = TextPrimary
                                        )
                                        Text(
                                            text = "${top.qtySold} qty terjual • ${top.transactionCount} struk",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextSecondary
                                        )
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = FormatUtils.formatRupiah(top.revenue),
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontFamily = JetBrainsMono,
                                        color = NeonGreen,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                }

                // Low Stock Warning
                if (summary.lowStockProducts.isNotEmpty()) {
                    item {
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Warning, contentDescription = null, tint = DangerRed, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "Peringatan Stok Menipis (${summary.lowStockProducts.size})",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = DangerRed
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            summary.lowStockProducts.forEach { p ->
                                Row(
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 4.dp)
                                ) {
                                    Text(
                                        text = p.name,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextPrimary,
                                        modifier = Modifier.weight(1f)
                                    )
                                    StatusChip(
                                        text = "Sisa ${p.stock} ${p.unit}",
                                        color = DangerRed,
                                        bgColor = DangerRedBg
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Opname & Potensi Kerugian Section
        item {
            OpnameLossReportCard(
                summary = opnameSummary,
                isLoading = state.isLoadingReportOpname,
                showAll = showAllOpname,
                onToggleShowAll = { showAllOpname = !showAllOpname },
                onOpenExport = { onOpenOverlay(PosOverlay.ExportReportsModal()) }
            )
        }

        // Expenses Section
        item {
            Spacer(Modifier.height(4.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Catatan Pengeluaran Toko",
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary
                )
                NeonPrimaryButton(
                    text = "Catat",
                    icon = Icons.Rounded.Add,
                    onClick = { onOpenOverlay(PosOverlay.ExpenseFormModal(null)) },
                    testTag = "add_expense_button"
                )
            }
        }

        if (state.expenses.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.Receipt,
                    title = "Belum Ada Pengeluaran",
                    subtitle = "Catat biaya operasional harian toko seperti listrik, plastik, atau transportasi."
                )
            }
        } else {
            items(state.expenses, key = { it.clientId ?: it.id }) { exp ->
                GlassCard(
                    onClick = if (isAdmin) {
                        { onOpenOverlay(PosOverlay.ExpenseFormModal(exp)) }
                    } else null,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.horizontalScroll(rememberScrollState())
                            ) {
                                Text(
                                    text = exp.category,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TextPrimary
                                )
                                if (state.isOwner && state.effectiveReportBranchId.equals("ALL", ignoreCase = true) && exp.branchName.isNotBlank()) {
                                    StatusChip(exp.branchName, PurpleAccent, PurpleAccent.copy(alpha = 0.16f))
                                }
                                if (exp.isStockCapitalFlow) {
                                    StatusChip("Modal Stok (Non-OPEX)", InfoBlue, InfoBlueBg)
                                }
                                if (exp.isPendingSync) {
                                    StatusChip("Offline", WarningAmber, WarningAmberBg)
                                }
                            }
                            if (exp.description.isNotBlank()) {
                                Text(
                                    text = exp.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                            Text(
                                text = FormatUtils.formatDateDisplay(exp.expenseDate.ifBlank { exp.createdAt }),
                                style = MaterialTheme.typography.labelSmall,
                                color = TextMuted
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = FormatUtils.formatRupiah(exp.amount),
                                style = MaterialTheme.typography.titleMedium,
                                fontFamily = JetBrainsMono,
                                color = WarningAmber,
                                fontWeight = FontWeight.Bold
                            )
                            if (isAdmin && !exp.isPendingSync) {
                                IconButton(
                                    onClick = { onOpenOverlay(PosOverlay.DeleteExpenseConfirm(exp)) },
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Hapus pengeluaran", tint = DangerRed)
                                }
                            }
                        }
                    }
                }
            }
            if (state.expensesHasMore) {
                item {
                    GlassSecondaryButton(
                        text = "Muat Pengeluaran Lainnya",
                        onClick = onLoadMoreExpenses,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }

    if (showDatePicker) {
        val pickerState = rememberDateRangePickerState()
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
                    val start = pickerState.selectedStartDateMillis?.let(FormatUtils::millisToApiDate)
                        ?: FormatUtils.todayApiDate()
                    val end = pickerState.selectedEndDateMillis?.let(FormatUtils::millisToApiDate)
                        ?: start
                    showDatePicker = false
                    onUpdateDateFilter(DateRangeFilter.CUSTOM, start, end)
                }) {
                    Text("Terapkan", color = NeonGreen)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Batal", color = TextSecondary)
                }
            }
        ) {
            DateRangePicker(
                state = pickerState,
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Icon(Icons.Rounded.DateRange, contentDescription = null, tint = NeonGreen)
                        Text(" Rentang Tanggal Laporan", style = MaterialTheme.typography.titleMedium)
                    }
                }
            )
        }
    }
}

@Composable
private fun BranchComparisonCard(
    branches: List<BranchPerformanceItem>,
    totalConsolidatedRevenue: Double,
    onSelectBranch: (String) -> Unit,
    onExportConsolidated: () -> Unit
) {
    val maxBranchRevenue = remember(branches) {
        (branches.maxOfOrNull { it.totalRevenue } ?: 1.0).coerceAtLeast(1.0)
    }
    val palette = listOf(NeonGreen, InfoBlue, PurpleAccent, WarningAmber)

    GlassCard(
        highlighted = true,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("branch_comparison_card")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Icon(
                    imageVector = Icons.Rounded.Store,
                    contentDescription = null,
                    tint = InfoBlue,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(8.dp))
                Column {
                    Text(
                        text = "Perbandingan Performa Cabang",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                    Text(
                        text = "Ketuk cabang untuk melihat detail laporan per cabang",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(NeonGreenDim)
                    .border(1.dp, NeonGreenBorder, RoundedCornerShape(10.dp))
                    .clickable(onClick = onExportConsolidated)
                    .padding(horizontal = 10.dp, vertical = 8.dp)
                    .testTag("branch_consolidated_export_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.FileDownload,
                    contentDescription = "Export konsolidasi cabang",
                    tint = NeonGreen,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = "Export",
                    style = MaterialTheme.typography.labelSmall,
                    color = NeonGreen,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        branches.forEachIndexed { idx, item ->
            val accent = palette[idx % palette.size]
            val ratio = (item.totalRevenue / maxBranchRevenue).toFloat().coerceIn(0f, 1f)
            val revSharePct = if (totalConsolidatedRevenue > 0.0) {
                ((item.totalRevenue / totalConsolidatedRevenue) * 100.0).toInt()
            } else 0
            val actualMarginPct = if (item.totalRevenue > 0.0) {
                (item.grossProfit / item.totalRevenue) * 100.0
            } else 0.0

            val dayColor = when (item.sodEodStatus) {
                "SOD OPEN" -> NeonGreen
                "EOD CLOSED" -> InfoBlue
                else -> WarningAmber
            }
            val dayBg = when (item.sodEodStatus) {
                "SOD OPEN" -> NeonGreenDim
                "EOD CLOSED" -> InfoBlueBg
                else -> WarningAmberBg
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(BgElevated)
                    .border(1.dp, BorderGlass, RoundedCornerShape(12.dp))
                    .clickable { onSelectBranch(item.branchId) }
                    .padding(10.dp)
                    .testTag("branch_comparison_row_${item.branchId}")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${item.branchCode} • ${item.branchName}",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${item.clusterName} • ${item.transactionCount} struk ($revSharePct%)",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    StatusChip(
                        text = item.sodEodStatus,
                        color = dayColor,
                        bgColor = dayBg
                    )
                }

                Spacer(Modifier.height(6.dp))
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(50))
                ) {
                    drawRoundRect(
                        color = SurfaceGlassBright,
                        size = size,
                        cornerRadius = CornerRadius(4f, 4f)
                    )
                    if (ratio > 0f) {
                        drawRoundRect(
                            color = accent,
                            size = Size(size.width * ratio, size.height),
                            cornerRadius = CornerRadius(4f, 4f)
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Omzet", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                        Text(
                            text = FormatUtils.formatRupiah(item.totalRevenue),
                            style = MaterialTheme.typography.labelMedium,
                            fontFamily = JetBrainsMono,
                            color = accent,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Laba Bersih", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                        Text(
                            text = FormatUtils.formatRupiah(item.netProfit),
                            style = MaterialTheme.typography.labelMedium,
                            fontFamily = JetBrainsMono,
                            color = if (item.netProfit >= 0.0) NeonGreen else DangerRed,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("Margin / Stok", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                        Text(
                            text = "${String.format(FormatUtils.localeId, "%.1f", actualMarginPct)}% • ${item.lowStockCount} min",
                            style = MaterialTheme.typography.labelMedium,
                            fontFamily = JetBrainsMono,
                            color = if (item.lowStockCount > 0) WarningAmber else TextSecondary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricCard(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    GlassCard(modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = TextSecondary
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            fontFamily = JetBrainsMono,
            color = accent,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
fun ExpenseFormModal(
    existing: Expense?,
    isSubmitting: Boolean,
    onSave: (id: String, expenseDate: String, category: String, description: String, amount: Double) -> Unit,
    onDismiss: () -> Unit
) {
    var expenseDate by remember {
        mutableStateOf(existing?.expenseDate?.ifBlank { FormatUtils.todayApiDate() } ?: FormatUtils.todayApiDate())
    }
    var category by remember { mutableStateOf(existing?.category.orEmpty()) }
    var description by remember { mutableStateOf(existing?.description.orEmpty()) }
    var amount by remember { mutableStateOf(existing?.amount?.toLong()?.toString().orEmpty()) }

    KasirModalDialog(
        title = if (existing == null) "Catat Pengeluaran" else "Edit Pengeluaran",
        onDismiss = onDismiss
    ) {
        KasirTextField(
            value = expenseDate,
            onValueChange = { expenseDate = it },
            label = "Tanggal (YYYY-MM-DD)",
            placeholder = FormatUtils.todayApiDate()
        )
        Spacer(Modifier.height(10.dp))
        KasirTextField(
            value = category,
            onValueChange = { category = it },
            label = "Kategori Biaya*",
            placeholder = "Contoh: Listrik, Kemasan, Transport"
        )
        Spacer(Modifier.height(10.dp))
        KasirTextField(
            value = description,
            onValueChange = { description = it },
            label = "Keterangan",
            placeholder = "Detail pengeluaran"
        )
        Spacer(Modifier.height(10.dp))
        KasirTextField(
            value = amount,
            onValueChange = { amount = it.filter { c -> c.isDigit() } },
            label = "Nominal (Rp)*",
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
        )
        Spacer(Modifier.height(16.dp))
        NeonPrimaryButton(
            text = "Simpan Pengeluaran",
            isLoading = isSubmitting,
            onClick = {
                onSave(
                    existing?.id.orEmpty(),
                    expenseDate,
                    category,
                    description,
                    amount.toDoubleOrNull() ?: 0.0
                )
            },
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun OpnameLossReportCard(
    summary: OpnameLossSummary,
    isLoading: Boolean,
    showAll: Boolean,
    onToggleShowAll: () -> Unit,
    onOpenExport: () -> Unit
) {
    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Rounded.FactCheck,
                    contentDescription = null,
                    tint = WarningAmber,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(8.dp))
                Column {
                    Text(
                        text = "Laporan Opname & Potensi Kerugian",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                    Text(
                        text = "Selisih stok opname & estimasi kerugian barang",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(NeonGreenDim)
                    .border(1.dp, NeonGreenBorder, RoundedCornerShape(10.dp))
                    .clickable(onClick = onOpenExport)
                    .padding(horizontal = 10.dp, vertical = 7.dp)
                    .testTag("opname_export_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.FileDownload,
                    contentDescription = "Export laporan opname",
                    tint = NeonGreen,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = "Export",
                    style = MaterialTheme.typography.labelSmall,
                    color = NeonGreen,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        when {
            isLoading && summary.items.isEmpty() -> {
                SkeletonBox(modifier = Modifier.fillMaxWidth().height(84.dp))
            }

            summary.items.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(BgElevated)
                        .border(1.dp, BorderGlass, RoundedCornerShape(12.dp))
                        .padding(12.dp)
                ) {
                    Text(
                        text = "Tidak ada aktivitas stok opname pada periode tanggal ini.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted
                    )
                }
            }

            else -> {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(DangerRedBg)
                            .border(1.dp, DangerRed.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                            .padding(10.dp)
                    ) {
                        Column {
                            Text(
                                text = "Potensi Kerugian (HPP)",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = FormatUtils.formatRupiah(summary.totalPotentialLossCost),
                                style = MaterialTheme.typography.titleSmall,
                                fontFamily = JetBrainsMono,
                                fontWeight = FontWeight.Bold,
                                color = DangerRed
                            )
                            Text(
                                text = "-${summary.totalShortageUnits} unit (${summary.shortageRecords} kurang)",
                                style = MaterialTheme.typography.labelSmall,
                                color = DangerRed.copy(alpha = 0.9f)
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(WarningAmberBg)
                            .border(1.dp, WarningAmber.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                            .padding(10.dp)
                    ) {
                        Column {
                            Text(
                                text = "Potensi Hilang Omzet",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = FormatUtils.formatRupiah(summary.totalPotentialLossRevenue),
                                style = MaterialTheme.typography.titleSmall,
                                fontFamily = JetBrainsMono,
                                fontWeight = FontWeight.Bold,
                                color = WarningAmber
                            )
                            Text(
                                text = "Nilai harga jual barang hilang",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))
                OpnameSummaryRow("Total Catatan Opname", "${summary.totalRecords} kali", TextPrimary)
                if (summary.totalSurplusUnits > 0) {
                    OpnameSummaryRow(
                        label = "Kelebihan Stok (+${summary.totalSurplusUnits} unit)",
                        value = "+${FormatUtils.formatRupiah(summary.totalSurplusCost)}",
                        valueColor = NeonGreen
                    )
                }
                val netColor = when {
                    summary.netCostImpact < 0 -> DangerRed
                    summary.netCostImpact > 0 -> NeonGreen
                    else -> TextSecondary
                }
                OpnameSummaryRow(
                    label = "Dampak Bersih Nilai (HPP)",
                    value = FormatUtils.formatRupiah(summary.netCostImpact),
                    valueColor = netColor,
                    bold = true
                )

                HorizontalDivider(color = BorderGlass, modifier = Modifier.padding(vertical = 10.dp))

                Text(
                    text = "Rincian Barang Opname (${summary.items.size})",
                    style = MaterialTheme.typography.labelLarge,
                    color = TextPrimary,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(6.dp))

                val displayedItems = if (showAll) summary.items else summary.items.take(5)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    displayedItems.forEach { item ->
                        OpnameLossEntryRow(item = item)
                    }
                }

                if (summary.items.size > 5) {
                    Spacer(Modifier.height(8.dp))
                    Row(
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(SurfaceGlassBright)
                            .border(1.dp, BorderGlass, RoundedCornerShape(10.dp))
                            .clickable(onClick = onToggleShowAll)
                            .padding(vertical = 8.dp)
                            .testTag("opname_toggle_show_all")
                    ) {
                        Text(
                            text = if (showAll) "Tampilkan Lebih Sedikit" else "Lihat Semua (${summary.items.size} Catatan)",
                            style = MaterialTheme.typography.labelMedium,
                            color = NeonGreen,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(Modifier.width(4.dp))
                        Icon(
                            imageVector = if (showAll) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                            contentDescription = null,
                            tint = NeonGreen,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OpnameSummaryRow(
    label: String,
    value: String,
    valueColor: Color,
    bold: Boolean = false
) {
    Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontFamily = JetBrainsMono,
            color = valueColor,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium
        )
    }
}

@Composable
private fun OpnameLossEntryRow(item: OpnameLossItem) {
    val log = item.log
    val diff = log.qtyChange
    val isShortage = diff < 0
    val isSurplus = diff > 0
    val chipColor = when {
        isShortage -> DangerRed
        isSurplus -> NeonGreen
        else -> TextMuted
    }
    val chipBg = when {
        isShortage -> DangerRedBg
        isSurplus -> NeonGreenDim
        else -> SurfaceGlassBright
    }
    val prefix = if (diff > 0) "+" else ""

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(BgElevated)
            .border(1.dp, BorderGlass, RoundedCornerShape(12.dp))
            .padding(10.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = log.productName.ifBlank { log.productId },
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = buildString {
                        append(FormatUtils.formatDateTimeDisplay(log.createdAt))
                        if (log.createdBy.isNotBlank()) append(" • ${log.createdBy}")
                        append(" • Stok ${log.stockBefore} → ${log.stockAfter}")
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(8.dp))
            StatusChip(
                text = "$prefix$diff ${item.unit}",
                color = chipColor,
                bgColor = chipBg
            )
        }

        if (isShortage) {
            Spacer(Modifier.height(6.dp))
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Rugi HPP: ${FormatUtils.formatRupiah(item.potentialLossCost)}",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = JetBrainsMono,
                    fontWeight = FontWeight.Bold,
                    color = DangerRed
                )
                Text(
                    text = "Omzet: ${FormatUtils.formatRupiah(item.potentialLossRevenue)}",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = JetBrainsMono,
                    color = WarningAmber
                )
            }
        } else if (isSurplus) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Nilai Surplus HPP: +${FormatUtils.formatRupiah(item.surplusCostValue)}",
                style = MaterialTheme.typography.labelSmall,
                fontFamily = JetBrainsMono,
                fontWeight = FontWeight.SemiBold,
                color = NeonGreen
            )
        }

        if (log.notes.isNotBlank()) {
            Spacer(Modifier.height(3.dp))
            Text(
                text = "Catatan: ${log.notes}",
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

internal fun buildOpnameLossSummary(
    logs: List<StockLog>,
    products: List<Product>
): OpnameLossSummary {
    val opnameLogs = logs
        .filter { it.type.uppercase().startsWith("OPNA") }
        .sortedWith(
            compareByDescending<StockLog> { FormatUtils.parseTimestampMillis(it.createdAt) }
                .thenByDescending { it.createdAt }
                .thenByDescending { it.id }
        )

    if (opnameLogs.isEmpty()) return OpnameLossSummary()

    val byId = products.filter { it.id.isNotBlank() }.associateBy { it.id }
    val bySku = products.filter { it.sku.isNotBlank() }.associateBy { it.sku.lowercase() }
    val byName = products.filter { it.name.isNotBlank() }.associateBy { it.name.lowercase() }

    val items = opnameLogs.map { log ->
        val prod = byId[log.productId]
            ?: log.sku.takeIf { it.isNotBlank() }?.let { bySku[it.lowercase()] }
            ?: log.productName.takeIf { it.isNotBlank() }?.let { byName[it.lowercase()] }
        val unitCost = prod?.costPrice ?: 0.0
        val unitSell = prod?.sellPrice ?: 0.0
        val shortageUnits = if (log.qtyChange < 0) -log.qtyChange else 0
        val surplusUnits = if (log.qtyChange > 0) log.qtyChange else 0

        OpnameLossItem(
            log = log,
            sku = log.sku.ifBlank { prod?.sku.orEmpty() },
            unit = prod?.unit?.ifBlank { "pcs" } ?: "pcs",
            unitCost = unitCost,
            unitSellPrice = unitSell,
            potentialLossCost = shortageUnits * unitCost,
            potentialLossRevenue = shortageUnits * unitSell,
            surplusCostValue = surplusUnits * unitCost
        )
    }

    val totalLossCost = items.sumOf { it.potentialLossCost }
    val totalLossRevenue = items.sumOf { it.potentialLossRevenue }
    val totalSurplusCost = items.sumOf { it.surplusCostValue }

    return OpnameLossSummary(
        items = items,
        totalRecords = items.size,
        shortageRecords = items.count { it.log.qtyChange < 0 },
        surplusRecords = items.count { it.log.qtyChange > 0 },
        totalShortageUnits = items.sumOf { if (it.log.qtyChange < 0) -it.log.qtyChange else 0 },
        totalSurplusUnits = items.sumOf { if (it.log.qtyChange > 0) it.log.qtyChange else 0 },
        totalPotentialLossCost = totalLossCost,
        totalPotentialLossRevenue = totalLossRevenue,
        totalSurplusCost = totalSurplusCost,
        netCostImpact = totalSurplusCost - totalLossCost
    )
}

