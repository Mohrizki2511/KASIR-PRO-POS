package com.example.ui.screens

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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AssignmentReturn
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BluetoothConnected
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.LocalOffer
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.ManageAccounts
import androidx.compose.foundation.Image
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.PlaylistAddCheck
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Store
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Warehouse
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.example.config.ApiConfig
import com.example.data.model.BluetoothPrinterConfig
import com.example.data.model.Branch
import com.example.data.model.Customer
import com.example.data.model.ExportReportType
import com.example.data.model.Shift
import com.example.data.model.ShiftDateFilter
import com.example.data.model.StoreSettings
import com.example.data.model.Transaction
import com.example.data.model.User
import com.example.ui.PosOverlay
import com.example.ui.PosUiState
import com.example.ui.components.DangerButton
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassSecondaryButton
import com.example.ui.components.KasirModalDialog
import com.example.ui.components.KasirTextField
import com.example.ui.components.NeonPrimaryButton
import com.example.ui.components.OnlineStatusBadge
import com.example.ui.components.StatusChip
import com.example.ui.components.safeSystemBarsWithImePadding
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
import com.example.ui.theme.SurfaceGlass
import com.example.ui.theme.SurfaceGlassBright
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningAmberBg
import com.example.util.BarcodeGenerator
import com.example.util.FormatUtils

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MoreScreen(
    state: PosUiState,
    onCustomerSearch: (String) -> Unit,
    onLoadMoreCustomers: () -> Unit,
    onLoadMoreShifts: () -> Unit,
    onUpdateShiftDateFilter: (ShiftDateFilter, String, String) -> Unit,
    onSyncNow: () -> Unit,
    onOpenUsersManager: () -> Unit,
    onOpenBranchesManager: () -> Unit = {},
    onOpenPriceClustersManager: () -> Unit = {},
    onPrepareSod: () -> Unit = {},
    onPrepareEod: () -> Unit = {},
    onOpenSafeDrop: () -> Unit = {},
    onOpenStoreDayHistory: () -> Unit = {},
    onOpenBranchDayMonitor: () -> Unit = {},
    onOpenStockTransfers: () -> Unit = {},
    onOpenPurchaseOrders: () -> Unit = {},
    onOpenPkmManager: () -> Unit = {},
    onOpenDcHub: () -> Unit = {},
    onOpenBranchSkuActivation: () -> Unit = {},
    onOpenBranchReturns: () -> Unit = {},
    onOpenDcBadStock: () -> Unit = {},
    onOpenShiftDetail: (Shift) -> Unit,
    onOpenOverlay: (PosOverlay) -> Unit
) {
    val isAdmin = state.currentUser?.isAdmin == true
    var showShiftDatePicker by remember { mutableStateOf(false) }
    val filteredShifts = remember(
        state.shifts,
        state.shiftDateFilter,
        state.shiftCustomFrom,
        state.shiftCustomTo
    ) {
        filterShiftsByDate(
            shifts = state.shifts,
            filter = state.shiftDateFilter,
            customFrom = state.shiftCustomFrom,
            customTo = state.shiftCustomTo
        )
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
                        text = "Lainnya",
                        style = MaterialTheme.typography.headlineMedium,
                        color = TextPrimary
                    )
                    Text(
                        text = "${state.currentUser?.fullName?.ifBlank { state.currentUser.username } ?: "-"} (${state.currentUser?.role?.uppercase() ?: "-"})",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    if (state.branches.isNotEmpty() || state.activeBranchId.isNotBlank()) {
                        Spacer(Modifier.height(6.dp))
                        ActiveBranchBadge(
                            branchName = state.activeBranchLabel,
                            branchCode = state.activeBranch?.code.orEmpty(),
                            isOwner = state.isOwner,
                            onClick = if (state.isOwner) {
                                { onOpenOverlay(PosOverlay.BranchSwitcherModal) }
                            } else null,
                            modifier = Modifier.testTag("more_active_branch_badge")
                        )
                    }
                }
                Spacer(Modifier.width(8.dp))
                OnlineStatusBadge(
                    isOnline = state.isOnline,
                    pendingCount = state.pendingSyncCount
                )
            }
        }

        // Siklus Toko (SOD / EOD) & Brankas (Admin / Owner)
        if (isAdmin) {
            item {
                val activeDay = state.activeStoreDay
                GlassCard(
                    highlighted = activeDay?.isOpenForBusiness == true,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Siklus Toko (SOD / EOD) & Brankas",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                            Text(
                                text = if (activeDay != null) {
                                    "Hari Bisnis: ${FormatUtils.apiDateToDisplay(activeDay.businessDate)} (${activeDay.syncMode})"
                                } else {
                                    "Belum ada hari bisnis aktif untuk cabang ini."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (activeDay != null) NeonGreen else WarningAmber
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        StatusChip(
                            text = if (activeDay?.isOpenForBusiness == true) "OPEN" else "BELUM SOD",
                            color = if (activeDay?.isOpenForBusiness == true) NeonGreen else WarningAmber,
                            bgColor = if (activeDay?.isOpenForBusiness == true) NeonGreenDim else WarningAmberBg
                        )
                    }

                    Spacer(Modifier.height(10.dp))

                    if (activeDay == null || !activeDay.isOpenForBusiness) {
                        NeonPrimaryButton(
                            text = "Mulai Hari (Start of Day)",
                            icon = Icons.Rounded.Storefront,
                            onClick = onPrepareSod,
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "more_run_sod_button"
                        )
                    } else {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            GlassSecondaryButton(
                                text = "Safe Drop / Bank",
                                icon = Icons.Rounded.Savings,
                                onClick = onOpenSafeDrop,
                                modifier = Modifier.weight(1f),
                                testTag = "more_safe_drop_button"
                            )
                            NeonPrimaryButton(
                                text = "Tutup Hari (EOD)",
                                icon = Icons.Rounded.Lock,
                                onClick = onPrepareEod,
                                modifier = Modifier.weight(1f),
                                testTag = "more_run_eod_button"
                            )
                        }
                    }

                    Spacer(Modifier.height(8.dp))

                    GlassSecondaryButton(
                        text = "Riwayat SOD, EOD & Audit Trail",
                        icon = Icons.Rounded.History,
                        onClick = onOpenStoreDayHistory,
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "more_store_day_history_button"
                    )

                    if (state.isOwner) {
                        Spacer(Modifier.height(8.dp))
                        GlassSecondaryButton(
                            text = "Pantau SOD & EOD Seluruh Cabang",
                            icon = Icons.Rounded.Store,
                            contentColor = InfoBlue,
                            onClick = onOpenBranchDayMonitor,
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "more_branch_day_monitor_button"
                        )
                    }
                }
            }

            item {
                val incomingTransfersCount = remember(state.stockTransfers, state.activeBranchId, state.isDcManager) {
                    state.stockTransfers.count {
                        it.status.equals("IN_TRANSIT", ignoreCase = true) &&
                            (state.isDcManager || it.targetBranchId == state.activeBranchId)
                    }
                }
                val pendingPoCount = remember(state.purchaseOrders, state.activeBranchId, state.isDcManager) {
                    state.purchaseOrders.count { po ->
                        if (state.isDcManager) {
                            po.status.uppercase() in setOf("SUBMITTED", "READY_TO_DISPATCH")
                        } else {
                            po.status.equals("APPROVED_IN_TRANSIT", ignoreCase = true) &&
                                po.branchId == state.activeBranchId
                        }
                    }
                }
                val pendingReturnCount = remember(state.branchReturns, state.activeBranchId, state.isDcManager) {
                    state.branchReturns.count { ret ->
                        if (state.isDcManager) {
                            ret.status in setOf("PENDING_BTA_AUTH", "DRAFT_AT_DC", "DISPUTED_BACK_TO_DC")
                        } else {
                            ret.branchId == state.activeBranchId && ret.status == "REJECTED_DRAFT_TO_STORE"
                        }
                    }
                }

                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Logistik, DC, Transfer & Retur",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                            Text(
                                text = if (state.isDcManager) {
                                    "Hub Distributor Center, PO Induk/Buffer, Draft Kiriman, Aktivasi SKU & Retur 2 Arah"
                                } else {
                                    "Draft Kiriman DC, pengajuan PO cabang & Retur ke DC (BTA/BRP/BL/BKE)"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                        if (incomingTransfersCount + pendingPoCount + pendingReturnCount > 0) {
                            Spacer(Modifier.width(8.dp))
                            StatusChip(
                                text = "${incomingTransfersCount + pendingPoCount + pendingReturnCount} Pending",
                                color = WarningAmber,
                                bgColor = WarningAmberBg
                            )
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    if (state.isDcManager) {
                        NeonPrimaryButton(
                            text = "Hub Distributor Center (DC)",
                            icon = Icons.Rounded.Warehouse,
                            onClick = onOpenDcHub,
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "more_dc_hub_button"
                        )
                        Spacer(Modifier.height(8.dp))
                        GlassSecondaryButton(
                            text = "Aktivasi SKU Cabang (0 SKU Awal)",
                            icon = Icons.Rounded.PlaylistAddCheck,
                            contentColor = NeonGreen,
                            borderColor = NeonGreenBorder,
                            onClick = onOpenBranchSkuActivation,
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "more_sku_activation_button"
                        )
                        Spacer(Modifier.height(8.dp))
                    }

                    GlassSecondaryButton(
                        text = if (incomingTransfersCount > 0) {
                            "Draft Kiriman & Transfer ($incomingTransfersCount)"
                        } else {
                            "Draft Kiriman & Transfer"
                        },
                        icon = Icons.Rounded.SwapHoriz,
                        contentColor = InfoBlue,
                        borderColor = InfoBlue.copy(alpha = 0.45f),
                        onClick = onOpenStockTransfers,
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "more_stock_transfers_button"
                    )

                    Spacer(Modifier.height(8.dp))

                    GlassSecondaryButton(
                        text = if (pendingPoCount > 0) {
                            "Purchase Order / PO Cabang ($pendingPoCount)"
                        } else {
                            "Purchase Order / PO Cabang"
                        },
                        icon = Icons.Rounded.ReceiptLong,
                        contentColor = NeonGreen,
                        borderColor = NeonGreenBorder,
                        onClick = onOpenPurchaseOrders,
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "more_purchase_orders_button"
                    )

                    if (isAdmin) {
                        Spacer(Modifier.height(8.dp))
                        GlassSecondaryButton(
                            text = if (pendingReturnCount > 0) {
                                "Retur Cabang ke DC ($pendingReturnCount)"
                            } else {
                                "Retur Cabang ke DC (BTA/BRP/BL/BKE)"
                            },
                            icon = Icons.Rounded.AssignmentReturn,
                            contentColor = WarningAmber,
                            borderColor = WarningAmber.copy(alpha = 0.45f),
                            onClick = onOpenBranchReturns,
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "more_branch_returns_button"
                        )
                    }

                    if (state.isDcManager) {
                        Spacer(Modifier.height(8.dp))
                        GlassSecondaryButton(
                            text = "Bad Stock DC (BRP & BKE)",
                            icon = Icons.Rounded.DeleteSweep,
                            contentColor = DangerRed,
                            borderColor = DangerRed.copy(alpha = 0.45f),
                            onClick = onOpenDcBadStock,
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "more_dc_bad_stock_button"
                        )
                        Spacer(Modifier.height(8.dp))
                        GlassSecondaryButton(
                            text = "Atur PKM & Batas Minor Stok",
                            icon = Icons.Rounded.Tune,
                            contentColor = WarningAmber,
                            borderColor = WarningAmber.copy(alpha = 0.45f),
                            onClick = onOpenPkmManager,
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "more_pkm_manager_button"
                        )
                    }
                }
            }
        }

        // Shift Management (Admin Cabang & Kasir; Owner/Admin DC cannot open cashier shifts)
        if (!state.isCashierBlocked || state.activeShift != null) {
            item {
                GlassCard(
                    highlighted = state.activeShift != null,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Manajemen Shift Kasir",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                    Spacer(Modifier.height(8.dp))

                    val active = state.activeShift
                    if (active == null) {
                        Text(
                            text = if (state.activeStoreDay == null) {
                                "Toko belum dibuka (SOD). Jalankan Start of Day sebelum membuka shift kasir."
                            } else {
                                "Tidak ada shift aktif saat ini."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (state.activeStoreDay == null) WarningAmber else TextSecondary
                        )
                        Spacer(Modifier.height(10.dp))
                        NeonPrimaryButton(
                            text = "Buka Shift Kasir",
                            icon = Icons.Rounded.LockOpen,
                            enabled = state.activeStoreDay != null,
                            onClick = { onOpenOverlay(PosOverlay.OpenShiftModal) },
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "more_open_shift_button"
                        )
                    } else {
                        if (state.isCashierBlocked) {
                            Text(
                                text = "Shift kasir lama masih terbuka — tutup shift agar tidak menghambat EOD.",
                                style = MaterialTheme.typography.bodySmall,
                                color = WarningAmber
                            )
                            Spacer(Modifier.height(8.dp))
                        }
                        ShiftStatRow("Kasir", active.cashierName.ifBlank { "-" })
                        ShiftStatRow("Dibuka", FormatUtils.formatDateTimeDisplay(active.openedAt))
                        ShiftStatRow("Modal Awal", FormatUtils.formatRupiah(active.openingCash))
                        ShiftStatRow("Total Transaksi", "${active.transactionCount}")
                        if (!active.status.equals("OPEN", ignoreCase = true)) {
                            ShiftStatRow("Penjualan Tunai", FormatUtils.formatRupiah(active.cashSales))
                            ShiftStatRow("Penjualan Non-Tunai", FormatUtils.formatRupiah(active.nonCashSales))
                            ShiftStatRow("Estimasi Kas Laci", FormatUtils.formatRupiah(active.expectedCash), highlight = true)
                        }
                        Spacer(Modifier.height(12.dp))
                        DangerButton(
                            text = "Tutup Shift Kasir",
                            icon = Icons.Rounded.Lock,
                            onClick = { onOpenOverlay(PosOverlay.CloseShiftModal(active)) },
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "close_shift_button"
                        )
                    }
                }
            }
        }

        // Past Shifts History (Compact Card + Date Filter)
        if (state.shifts.isNotEmpty() || state.shiftDateFilter != ShiftDateFilter.ALL) {
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Riwayat Shift Sebelumnya",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                            val filterDesc = if (state.shiftDateFilter == ShiftDateFilter.CUSTOM && state.shiftCustomFrom.isNotBlank()) {
                                val f = FormatUtils.apiDateToDisplay(state.shiftCustomFrom)
                                val t = FormatUtils.apiDateToDisplay(state.shiftCustomTo.ifBlank { state.shiftCustomFrom })
                                val datePart = if (f == t) f else "$f - $t"
                                "${filteredShifts.size} shift • $datePart"
                            } else {
                                "${filteredShifts.size}${if (state.shiftsHasMore) "+" else ""} shift (${state.shiftDateFilter.label})"
                            }
                            Text(
                                text = filterDesc,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (state.shiftDateFilter == ShiftDateFilter.CUSTOM) InfoBlue else TextSecondary
                            )
                        }
                        TextButton(
                            onClick = { onOpenOverlay(PosOverlay.ShiftHistoryModal) },
                            modifier = Modifier.testTag("shift_history_view_all_top")
                        ) {
                            Text(
                                text = "Lihat Semua",
                                style = MaterialTheme.typography.labelMedium,
                                color = NeonGreen,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Spacer(Modifier.height(6.dp))

                    ShiftDateFilterRow(
                        selectedFilter = state.shiftDateFilter,
                        customFrom = state.shiftCustomFrom,
                        customTo = state.shiftCustomTo,
                        onSelectFilter = { filter ->
                            if (filter == ShiftDateFilter.CUSTOM) {
                                showShiftDatePicker = true
                            } else {
                                onUpdateShiftDateFilter(filter, state.shiftCustomFrom, state.shiftCustomTo)
                            }
                        }
                    )

                    HorizontalDivider(color = BorderGlass, modifier = Modifier.padding(vertical = 8.dp))

                    if (filteredShifts.isEmpty()) {
                        Text(
                            text = "Tidak ada riwayat shift pada periode tanggal dipilih.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextMuted
                        )
                        if (state.shiftsHasMore) {
                            Spacer(Modifier.height(8.dp))
                            GlassSecondaryButton(
                                text = if (state.isLoadingShiftsList) "Memuat..." else "Muat Riwayat Lebih Lama",
                                enabled = !state.isLoadingShiftsList,
                                onClick = onLoadMoreShifts,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    } else {
                        val previewShifts = filteredShifts.take(3)
                        previewShifts.forEachIndexed { idx, shift ->
                            CompactShiftHistoryRow(
                                shift = shift,
                                onOpenShiftDetail = onOpenShiftDetail,
                                modifier = Modifier.testTag("shift_history_card_${shift.id}")
                            )
                            if (idx < previewShifts.lastIndex) {
                                HorizontalDivider(
                                    color = BorderGlass.copy(alpha = 0.6f),
                                    modifier = Modifier.padding(vertical = 6.dp)
                                )
                            }
                        }

                        if (filteredShifts.size > 3 || state.shiftsHasMore) {
                            Spacer(Modifier.height(10.dp))
                            GlassSecondaryButton(
                                text = "Lihat Semua Shift (${filteredShifts.size}${if (state.shiftsHasMore) "+" else ""})",
                                icon = Icons.Rounded.History,
                                onClick = { onOpenOverlay(PosOverlay.ShiftHistoryModal) },
                                modifier = Modifier.fillMaxWidth(),
                                testTag = "open_shift_history_modal_button"
                            )
                        }
                    }
                }
            }
        }

        // Export Laporan
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Export Laporan",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Detail penjualan, keuangan, transaksi, penjualan kasir, stok, opname, pengeluaran (Excel, PDF, CSV, Gambar), serta tarik seluruh tabel database ke Excel multi-sheet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                Spacer(Modifier.height(10.dp))
                NeonPrimaryButton(
                    text = "Export Laporan",
                    icon = Icons.Rounded.FileDownload,
                    onClick = { onOpenOverlay(PosOverlay.ExportReportsModal()) },
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "export_reports_button"
                )
                Spacer(Modifier.height(8.dp))
                GlassSecondaryButton(
                    text = "Tarik Data Database (Excel Multi-Sheet)",
                    icon = Icons.Rounded.TableChart,
                    onClick = { onOpenOverlay(PosOverlay.ExportReportsModal(ExportReportType.DATABASE_TABLES)) },
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "export_database_excel_button"
                )
                Spacer(Modifier.height(8.dp))
                GlassSecondaryButton(
                    text = "Panduan Penggunaan Aplikasi",
                    icon = Icons.AutoMirrored.Rounded.MenuBook,
                    contentColor = InfoBlue,
                    borderColor = InfoBlue.copy(alpha = 0.45f),
                    onClick = { onOpenOverlay(PosOverlay.AppUserGuideModal) },
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "app_user_guide_button"
                )
            }
        }

        // Koneksi & Panduan Instalasi Firebase
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Koneksi & Panduan Firebase",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    StatusChip(
                        text = if (state.firebaseConfig.isCustom) "KUSTOM" else "DEFAULT",
                        color = if (state.firebaseConfig.isCustom) InfoBlue else NeonGreen,
                        bgColor = if (state.firebaseConfig.isCustom) InfoBlueBg else NeonGreenDim
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Project aktif: ${state.firebaseConfig.projectId.ifBlank { "-" }}",
                    style = MaterialTheme.typography.labelMedium,
                    fontFamily = JetBrainsMono,
                    color = NeonGreen
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Ganti database Firebase langsung dengan file google-services.json tanpa build ulang APK, atau unduh panduan setup (PDF).",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                Spacer(Modifier.height(10.dp))
                GlassSecondaryButton(
                    text = "Ganti Project Firebase (JSON)",
                    icon = Icons.Rounded.CloudDone,
                    onClick = { onOpenOverlay(PosOverlay.FirebaseConfigModal) },
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "more_firebase_config_button"
                )
                Spacer(Modifier.height(8.dp))
                GlassSecondaryButton(
                    text = "Download Panduan Firebase (PDF)",
                    icon = Icons.Rounded.PictureAsPdf,
                    onClick = { onOpenOverlay(PosOverlay.FirebaseGuideModal) },
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "firebase_guide_button"
                )
            }
        }

        // Admin Settings & Users + Account Actions
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Akun, Sinkronisasi & Pengaturan",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary
                )
                Spacer(Modifier.height(10.dp))

                // Cloud Firestore Sync
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Sinkronisasi Cloud Firestore",
                            style = MaterialTheme.typography.bodyLarge,
                            color = TextPrimary
                        )
                        val syncSubtitle = when {
                            state.pendingSyncCount > 0 -> "${state.pendingSyncCount} data menunggu sinkronisasi otomatis"
                            state.isOnline -> "Mode offline Firestore aktif & terhubung"
                            else -> "Mode offline aktif — tersinkron otomatis saat online"
                        }
                        Text(
                            text = syncSubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (state.pendingSyncCount > 0) WarningAmber else TextSecondary
                        )
                    }
                    NeonPrimaryButton(
                        text = "Sinkronkan",
                        icon = Icons.Rounded.Sync,
                        isLoading = state.isSyncing,
                        onClick = onSyncNow,
                        testTag = "sync_now_button"
                    )
                }

                HorizontalDivider(color = BorderGlass, modifier = Modifier.padding(vertical = 12.dp))

                if (state.isOwner) {
                    GlassSecondaryButton(
                        text = "Manajemen Cabang (Multi-Outlet)",
                        icon = Icons.Rounded.Store,
                        onClick = onOpenBranchesManager,
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "manage_branches_button"
                    )
                    Spacer(Modifier.height(8.dp))
                    GlassSecondaryButton(
                        text = "Cluster Harga Cabang (Gross Margin)",
                        icon = Icons.Rounded.LocalOffer,
                        onClick = onOpenPriceClustersManager,
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "manage_price_clusters_button"
                    )
                    Spacer(Modifier.height(8.dp))
                    GlassSecondaryButton(
                        text = "Ganti Cabang Aktif (${state.activeBranchLabel})",
                        icon = Icons.Rounded.Store,
                        contentColor = InfoBlue,
                        onClick = { onOpenOverlay(PosOverlay.BranchSwitcherModal) },
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "switch_branch_button"
                    )
                    Spacer(Modifier.height(8.dp))
                }

                if (isAdmin) {
                    GlassSecondaryButton(
                        text = "Manajemen Pengguna / Kasir",
                        icon = Icons.Rounded.ManageAccounts,
                        onClick = onOpenUsersManager,
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "manage_users_button"
                    )
                    Spacer(Modifier.height(8.dp))
                    if (state.isOwner || !state.isAdminDc) {
                        GlassSecondaryButton(
                            text = "Pengaturan Toko & Pajak",
                            icon = Icons.Rounded.Store,
                            onClick = { onOpenOverlay(PosOverlay.StoreSettingsModal) },
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "store_settings_button"
                        )
                        Spacer(Modifier.height(8.dp))
                    }
                }

                GlassSecondaryButton(
                    text = if (state.bluetoothPrinterConfig.isConnected) {
                        "Printer Bluetooth: ${state.bluetoothPrinterConfig.deviceName}"
                    } else {
                        "Koneksi Printer Termal Bluetooth"
                    },
                    icon = if (state.bluetoothPrinterConfig.isConnected) {
                        Icons.Rounded.BluetoothConnected
                    } else {
                        Icons.Rounded.Bluetooth
                    },
                    contentColor = if (state.bluetoothPrinterConfig.isConnected) NeonGreen else TextPrimary,
                    onClick = { onOpenOverlay(PosOverlay.BluetoothPrinterSheet) },
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "bluetooth_printer_menu_button"
                )
                Spacer(Modifier.height(8.dp))

                GlassSecondaryButton(
                    text = "Ganti PIN Saya",
                    icon = Icons.Rounded.Key,
                    onClick = { onOpenOverlay(PosOverlay.ChangePinModal) },
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "change_pin_button"
                )
                Spacer(Modifier.height(8.dp))
                DangerButton(
                    text = "Keluar (Logout)",
                    icon = Icons.AutoMirrored.Rounded.Logout,
                    onClick = { onOpenOverlay(PosOverlay.LogoutConfirmModal) },
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "logout_button"
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Versi Aplikasi v${ApiConfig.APP_API_VERSION}",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = JetBrainsMono,
                    color = TextMuted
                )
            }
        }

        // CRM Pelanggan Section
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Pelanggan (CRM)",
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary
                )
                NeonPrimaryButton(
                    text = "Tambah",
                    icon = Icons.Rounded.PersonAdd,
                    onClick = { onOpenOverlay(PosOverlay.CustomerFormModal(null)) },
                    testTag = "add_customer_button"
                )
            }
            Spacer(Modifier.height(8.dp))
            KasirTextField(
                value = state.customerSearchQuery,
                onValueChange = onCustomerSearch,
                label = "Cari nama atau no. HP pelanggan",
                leadingIcon = Icons.Rounded.Search,
                trailingContent = if (state.customerSearchQuery.isNotEmpty()) {
                    {
                        IconButton(onClick = { onCustomerSearch("") }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Bersihkan", tint = TextSecondary)
                        }
                    }
                } else null
            )
        }

        if (state.customers.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.Group,
                    title = "Belum Ada Pelanggan",
                    subtitle = "Tambahkan pelanggan untuk mencatat riwayat belanja dan poin loyalitas."
                )
            }
        } else {
            items(state.customers, key = { it.clientId ?: it.id }) { cust ->
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = cust.name,
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                            Text(
                                text = buildString {
                                    if (cust.id.isNotBlank()) append("ID: ${cust.id}")
                                    if (cust.phone.isNotBlank()) {
                                        if (isNotEmpty()) append(" • ")
                                        append(cust.phone)
                                    }
                                    if (cust.registeredBranchName.isNotBlank()) {
                                        if (isNotEmpty()) append(" • ")
                                        append("Asal: ${cust.registeredBranchName}")
                                    }
                                },
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = JetBrainsMono,
                                color = TextSecondary
                            )
                            Text(
                                text = "Belanja: ${FormatUtils.formatRupiah(cust.totalSpent)} • ${cust.loyaltyPoints} poin",
                                style = MaterialTheme.typography.bodySmall,
                                color = NeonGreen
                            )
                        }
                        Row {
                            IconButton(
                                onClick = { onOpenOverlay(PosOverlay.CustomerBarcodeModal(cust)) },
                                modifier = Modifier
                                    .size(44.dp)
                                    .testTag("customer_barcode_button_${cust.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.QrCode2,
                                    contentDescription = "Cetak barcode pelanggan",
                                    tint = InfoBlue
                                )
                            }
                            IconButton(
                                onClick = { onOpenOverlay(PosOverlay.CustomerFormModal(cust)) },
                                modifier = Modifier.size(44.dp)
                            ) {
                                Icon(Icons.Rounded.Edit, contentDescription = "Edit pelanggan", tint = NeonGreen)
                            }
                            if (isAdmin) {
                                IconButton(
                                    onClick = { onOpenOverlay(PosOverlay.DeleteCustomerConfirm(cust)) },
                                    modifier = Modifier.size(44.dp)
                                ) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Hapus pelanggan", tint = DangerRed)
                                }
                            }
                        }
                    }
                }
            }
            if (state.customersHasMore) {
                item {
                    GlassSecondaryButton(
                        text = "Muat Pelanggan Lainnya",
                        onClick = onLoadMoreCustomers,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }

    if (showShiftDatePicker) {
        ShiftDateRangePickerDialog(
            onDismiss = { showShiftDatePicker = false },
            onApply = { start, end ->
                showShiftDatePicker = false
                onUpdateShiftDateFilter(ShiftDateFilter.CUSTOM, start, end)
            }
        )
    }
}

@Composable
private fun ShiftDateFilterRow(
    selectedFilter: ShiftDateFilter,
    customFrom: String,
    customTo: String,
    onSelectFilter: (ShiftDateFilter) -> Unit
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
    ) {
        ShiftDateFilter.entries.forEach { df ->
            val selected = selectedFilter == df
            val label = if (df == ShiftDateFilter.CUSTOM && selected && customFrom.isNotBlank()) {
                val f = FormatUtils.apiDateToDisplay(customFrom)
                val t = FormatUtils.apiDateToDisplay(customTo.ifBlank { customFrom })
                if (f == t) f else "$f - $t"
            } else {
                df.label
            }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .height(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (selected) NeonGreenDim else SurfaceGlassBright)
                    .border(
                        1.dp,
                        if (selected) NeonGreenBorder else BorderGlass,
                        RoundedCornerShape(10.dp)
                    )
                    .clickable { onSelectFilter(df) }
                    .padding(horizontal = 10.dp)
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (selected) NeonGreen else TextSecondary,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                )
            }
        }
    }
}

@Composable
private fun CompactShiftHistoryRow(
    shift: Shift,
    onOpenShiftDetail: (Shift) -> Unit,
    modifier: Modifier = Modifier
) {
    val isClosed = shift.status.equals("CLOSED", ignoreCase = true)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (isClosed) Modifier.clickable { onOpenShiftDetail(shift) }
                else Modifier
            )
            .padding(vertical = 4.dp)
    ) {
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = shift.cashierName.ifBlank { "Kasir" },
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${FormatUtils.formatDateTimeDisplay(shift.openedAt)} → ${FormatUtils.formatDateTimeDisplay(shift.closedAt)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(8.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                StatusChip(
                    text = shift.status,
                    color = if (shift.status == "OPEN") NeonGreen else InfoBlue,
                    bgColor = if (shift.status == "OPEN") NeonGreenDim else InfoBlueBg
                )
                if (isClosed) {
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = "Lihat detail shift",
                        tint = TextMuted,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "Omzet: ${FormatUtils.formatRupiah(shift.totalSales)} (${shift.transactionCount} trx)",
                style = MaterialTheme.typography.labelSmall,
                fontFamily = JetBrainsMono,
                color = NeonGreen
            )
            Text(
                text = "Selisih: ${FormatUtils.formatRupiah(shift.cashDifference)}",
                style = MaterialTheme.typography.labelSmall,
                fontFamily = JetBrainsMono,
                color = if (shift.cashDifference == 0.0) TextSecondary else WarningAmber
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ShiftDateRangePickerDialog(
    onDismiss: () -> Unit,
    onApply: (String, String) -> Unit
) {
    val pickerState = rememberDateRangePickerState()
    DatePickerDialog(
        onDismissRequest = onDismiss,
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
                onApply(start, end)
            }) {
                Text("Terapkan", color = NeonGreen)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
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
                    Text(" Filter Tanggal Shift", style = MaterialTheme.typography.titleMedium)
                }
            }
        )
    }
}

@Composable
fun ShiftHistoryModal(
    state: PosUiState,
    onUpdateShiftDateFilter: (ShiftDateFilter, String, String) -> Unit,
    onLoadMoreShifts: () -> Unit,
    onOpenShiftDetail: (Shift) -> Unit,
    onDismiss: () -> Unit
) {
    var showDatePicker by remember { mutableStateOf(false) }
    val filteredShifts = remember(
        state.shifts,
        state.shiftDateFilter,
        state.shiftCustomFrom,
        state.shiftCustomTo
    ) {
        filterShiftsByDate(
            shifts = state.shifts,
            filter = state.shiftDateFilter,
            customFrom = state.shiftCustomFrom,
            customTo = state.shiftCustomTo
        )
    }

    KasirModalDialog(
        title = "Riwayat Shift Kasir",
        subtitle = "Filter tanggal untuk melihat riwayat shift sebelumnya. Tap shift CLOSED untuk detail laporan.",
        onDismiss = onDismiss
    ) {
        ShiftDateFilterRow(
            selectedFilter = state.shiftDateFilter,
            customFrom = state.shiftCustomFrom,
            customTo = state.shiftCustomTo,
            onSelectFilter = { filter ->
                if (filter == ShiftDateFilter.CUSTOM) {
                    showDatePicker = true
                } else {
                    onUpdateShiftDateFilter(filter, state.shiftCustomFrom, state.shiftCustomTo)
                }
            }
        )

        Spacer(Modifier.height(8.dp))
        Text(
            text = "Menampilkan ${filteredShifts.size} shift",
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondary
        )
        Spacer(Modifier.height(8.dp))

        if (filteredShifts.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(BgElevated)
                    .border(1.dp, BorderGlass, RoundedCornerShape(12.dp))
                    .padding(14.dp)
            ) {
                Text(
                    text = "Tidak ada riwayat shift pada rentang tanggal ini.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted
                )
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                filteredShifts.forEach { shift ->
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(BgElevated)
                            .border(1.dp, BorderGlass, RoundedCornerShape(12.dp))
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        CompactShiftHistoryRow(
                            shift = shift,
                            onOpenShiftDetail = onOpenShiftDetail
                        )
                    }
                }
            }
        }

        if (state.shiftsHasMore) {
            Spacer(Modifier.height(12.dp))
            GlassSecondaryButton(
                text = if (state.isLoadingShiftsList) "Memuat..." else "Muat Riwayat Lebih Lama",
                enabled = !state.isLoadingShiftsList,
                onClick = onLoadMoreShifts,
                modifier = Modifier.fillMaxWidth()
            )
        }

        Spacer(Modifier.height(14.dp))
        NeonPrimaryButton(
            text = "Tutup",
            onClick = onDismiss,
            modifier = Modifier.fillMaxWidth()
        )
    }

    if (showDatePicker) {
        ShiftDateRangePickerDialog(
            onDismiss = { showDatePicker = false },
            onApply = { start, end ->
                showDatePicker = false
                onUpdateShiftDateFilter(ShiftDateFilter.CUSTOM, start, end)
            }
        )
    }
}

internal fun filterShiftsByDate(
    shifts: List<Shift>,
    filter: ShiftDateFilter,
    customFrom: String,
    customTo: String
): List<Shift> {
    if (filter == ShiftDateFilter.ALL) return shifts
    val (dateFrom, dateTo) = when (filter) {
        ShiftDateFilter.ALL -> "" to ""
        ShiftDateFilter.TODAY -> FormatUtils.todayApiDate() to FormatUtils.todayApiDate()
        ShiftDateFilter.LAST_7_DAYS -> FormatUtils.dateOffsetApiDate(6) to FormatUtils.todayApiDate()
        ShiftDateFilter.THIS_MONTH -> FormatUtils.monthStartApiDate() to FormatUtils.todayApiDate()
        ShiftDateFilter.CUSTOM -> {
            val from = customFrom.ifBlank { FormatUtils.todayApiDate() }
            val to = customTo.ifBlank { from }
            from to to
        }
    }
    return shifts.filter { shift ->
        val openedKey = FormatUtils.toApiDateKey(shift.openedAt)
        val closedKey = FormatUtils.toApiDateKey(shift.closedAt)
        (openedKey.length == 10 && openedKey >= dateFrom && openedKey <= dateTo) ||
            (closedKey.length == 10 && closedKey >= dateFrom && closedKey <= dateTo)
    }
}

@Composable
private fun ShiftStatRow(label: String, value: String, highlight: Boolean = false) {
    Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
    ) {
        Text(text = label, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontFamily = JetBrainsMono,
            color = if (highlight) NeonGreen else TextPrimary,
            fontWeight = if (highlight) FontWeight.Bold else FontWeight.Normal
        )
    }
}

@Composable
fun CloseShiftModal(
    shift: Shift,
    isSubmitting: Boolean,
    onConfirmClose: (actualCash: Double, notes: String) -> Unit,
    onDismiss: () -> Unit
) {
    var actualCashText by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    val actual = actualCashText.toDoubleOrNull() ?: 0.0

    KasirModalDialog(
        title = "Tutup Shift Kasir",
        subtitle = "Hitung uang tunai fisik di laci kasir.",
        onDismiss = onDismiss
    ) {
        ShiftStatRow("Modal Awal", FormatUtils.formatRupiah(shift.openingCash), highlight = true)
        Spacer(Modifier.height(10.dp))
        KasirTextField(
            value = actualCashText,
            onValueChange = { actualCashText = it.filter { c -> c.isDigit() } },
            label = "Uang Tunai Fisik di Laci (Rp)*",
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            testTag = "close_shift_cash_input"
        )
        Spacer(Modifier.height(10.dp))
        KasirTextField(
            value = notes,
            onValueChange = { notes = it },
            label = "Catatan Tutup Shift"
        )
        Spacer(Modifier.height(16.dp))
        DangerButton(
            text = "Konfirmasi Tutup Shift",
            isLoading = isSubmitting,
            enabled = actualCashText.isNotBlank(),
            onClick = { onConfirmClose(actual, notes) },
            modifier = Modifier.fillMaxWidth(),
            testTag = "close_shift_submit_button"
        )
    }
}

@Composable
fun ShiftSummaryModal(
    closedShift: Shift,
    bluetoothConfig: BluetoothPrinterConfig,
    isPrintingBluetooth: Boolean,
    onPrintBluetooth: () -> Unit,
    onOpenBluetoothSettings: () -> Unit,
    onDismiss: () -> Unit
) {
    KasirModalDialog(
        title = "Laporan Tutup Shift",
        subtitle = closedShift.cashierName.ifBlank { "Kasir" },
        onDismiss = onDismiss
    ) {
        ShiftStatRow("Modal Awal", FormatUtils.formatRupiah(closedShift.openingCash))
        ShiftStatRow("Total Transaksi", "${closedShift.transactionCount}")
        ShiftStatRow("Total Penjualan", FormatUtils.formatRupiah(closedShift.totalSales))
        ShiftStatRow("Penjualan Tunai", FormatUtils.formatRupiah(closedShift.cashSales))
        ShiftStatRow("Non-Tunai", FormatUtils.formatRupiah(closedShift.nonCashSales))
        HorizontalDivider(color = BorderGlass, modifier = Modifier.padding(vertical = 8.dp))
        ShiftStatRow("Kas Sistem", FormatUtils.formatRupiah(closedShift.expectedCash))
        ShiftStatRow("Kas Fisik", FormatUtils.formatRupiah(closedShift.actualCash))
        ShiftStatRow("Selisih Kas", FormatUtils.formatRupiah(closedShift.cashDifference), highlight = true)
        if (closedShift.notes.isNotBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Catatan: ${closedShift.notes}",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
        }

        Spacer(Modifier.height(12.dp))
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

        Spacer(Modifier.height(14.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            GlassSecondaryButton(
                text = if (isPrintingBluetooth) "Mencetak..." else "Cetak Ulang",
                icon = Icons.Rounded.Print,
                enabled = !isPrintingBluetooth,
                onClick = onPrintBluetooth,
                modifier = Modifier.weight(1f),
                testTag = "print_shift_summary_button"
            )
            NeonPrimaryButton(
                text = "Selesai",
                onClick = onDismiss,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
fun ShiftDetailModal(
    shift: Shift,
    transactions: List<Transaction>,
    isLoadingTransactions: Boolean,
    bluetoothConfig: BluetoothPrinterConfig,
    isPrintingBluetooth: Boolean,
    onPrintBluetooth: () -> Unit,
    onOpenBluetoothSettings: () -> Unit,
    onTransactionClick: (Transaction) -> Unit,
    onDismiss: () -> Unit
) {
    val completedTxs = transactions.filter { it.status.equals("COMPLETED", ignoreCase = true) }
    val voidCount = transactions.count { it.status.equals("VOID", ignoreCase = true) }
    val paymentTotals = completedTxs
        .groupBy { it.paymentMethod.uppercase().ifBlank { "TUNAI" } }
        .mapValues { (_, list) -> list.sumOf { it.grandTotal } }

    KasirModalDialog(
        title = "Laporan Shift & Penjualan",
        subtitle = "${shift.cashierName.ifBlank { "Kasir" }} • ${shift.id}",
        onDismiss = onDismiss
    ) {
        // Laporan Tutup Shift section
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(BgElevated)
                .border(1.dp, BorderGlass, RoundedCornerShape(14.dp))
                .padding(12.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Ringkasan Tutup Shift",
                        style = MaterialTheme.typography.titleSmall,
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    StatusChip(
                        text = shift.status,
                        color = if (shift.status == "OPEN") NeonGreen else InfoBlue,
                        bgColor = if (shift.status == "OPEN") NeonGreenDim else InfoBlueBg
                    )
                }
                Spacer(Modifier.height(6.dp))
                ShiftStatRow("Dibuka", FormatUtils.formatDateTimeDisplay(shift.openedAt))
                if (shift.closedAt.isNotBlank()) {
                    ShiftStatRow("Ditutup", FormatUtils.formatDateTimeDisplay(shift.closedAt))
                }
                HorizontalDivider(color = BorderGlass, modifier = Modifier.padding(vertical = 6.dp))
                ShiftStatRow("Modal Awal", FormatUtils.formatRupiah(shift.openingCash))
                ShiftStatRow("Total Transaksi", "${shift.transactionCount}")
                ShiftStatRow("Total Penjualan", FormatUtils.formatRupiah(shift.totalSales), highlight = true)
                ShiftStatRow("Penjualan Tunai", FormatUtils.formatRupiah(shift.cashSales))
                ShiftStatRow("Non-Tunai", FormatUtils.formatRupiah(shift.nonCashSales))
                if (paymentTotals.isNotEmpty()) {
                    Spacer(Modifier.height(4.dp))
                    paymentTotals.forEach { (method, total) ->
                        ShiftStatRow("  • $method", FormatUtils.formatRupiah(total))
                    }
                }
                HorizontalDivider(color = BorderGlass, modifier = Modifier.padding(vertical = 6.dp))
                ShiftStatRow("Kas Sistem", FormatUtils.formatRupiah(shift.expectedCash))
                if (shift.status.equals("CLOSED", ignoreCase = true)) {
                    ShiftStatRow("Kas Fisik", FormatUtils.formatRupiah(shift.actualCash))
                    ShiftStatRow(
                        label = "Selisih Kas",
                        value = FormatUtils.formatRupiah(shift.cashDifference),
                        highlight = shift.cashDifference == 0.0
                    )
                }
                if (shift.notes.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Catatan: ${shift.notes}",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))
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
                        "Printer BT: ${bluetoothConfig.deviceName}"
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

        Spacer(Modifier.height(14.dp))
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "Detail Penjualan Shift (${transactions.size})",
                style = MaterialTheme.typography.titleSmall,
                color = TextPrimary,
                fontWeight = FontWeight.Bold
            )
            if (voidCount > 0) {
                Text(
                    text = "$voidCount VOID",
                    style = MaterialTheme.typography.labelSmall,
                    color = DangerRed
                )
            }
        }
        Spacer(Modifier.height(8.dp))

        when {
            isLoadingTransactions && transactions.isEmpty() -> {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 18.dp)
                ) {
                    CircularProgressIndicator(
                        color = NeonGreen,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = "Memuat detail penjualan shift...",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }

            transactions.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(BgElevated)
                        .border(1.dp, BorderGlass, RoundedCornerShape(12.dp))
                        .padding(14.dp)
                ) {
                    Text(
                        text = "Belum ada transaksi penjualan pada shift ini.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted
                    )
                }
            }

            else -> {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    transactions.forEach { tx ->
                        val isVoid = tx.status.equals("VOID", ignoreCase = true)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(BgElevated)
                                .border(1.dp, BorderGlass, RoundedCornerShape(12.dp))
                                .clickable { onTransactionClick(tx) }
                                .padding(10.dp)
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = tx.invoiceNumber.ifBlank { tx.id },
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontFamily = JetBrainsMono,
                                    fontWeight = FontWeight.SemiBold,
                                    color = TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                StatusChip(
                                    text = tx.status,
                                    color = if (isVoid) DangerRed else NeonGreen,
                                    bgColor = if (isVoid) DangerRedBg else NeonGreenDim
                                )
                            }
                            Spacer(Modifier.height(3.dp))
                            Row(
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = buildString {
                                        append(FormatUtils.formatDateTimeDisplay(tx.createdAt))
                                        append(" • ${tx.paymentMethod}")
                                        if (tx.customerName.isNotBlank()) append(" • ${tx.customerName}")
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = FormatUtils.formatRupiah(tx.grandTotal),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontFamily = JetBrainsMono,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isVoid) DangerRed else NeonGreen
                                )
                            }
                            if (tx.items.isNotEmpty()) {
                                Spacer(Modifier.height(3.dp))
                                val itemsSummary = tx.items.joinToString(", ") { "${it.qty}x ${it.productName}" }
                                Text(
                                    text = itemsSummary,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextMuted,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(16.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            GlassSecondaryButton(
                text = "Tutup",
                onClick = onDismiss,
                modifier = Modifier.weight(1f)
            )
            NeonPrimaryButton(
                text = if (isPrintingBluetooth) "Mencetak..." else "Cetak Laporan",
                icon = Icons.Rounded.Print,
                isLoading = isPrintingBluetooth,
                onClick = onPrintBluetooth,
                modifier = Modifier.weight(1f),
                testTag = "print_shift_detail_button"
            )
        }
    }
}

@Composable
fun CustomerFormModal(
    existing: Customer?,
    isSubmitting: Boolean,
    onSave: (id: String, name: String, phone: String, notes: String) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(existing?.name.orEmpty()) }
    var phone by remember { mutableStateOf(existing?.phone.orEmpty()) }
    var notes by remember { mutableStateOf(existing?.notes.orEmpty()) }

    KasirModalDialog(
        title = if (existing == null) "Tambah Pelanggan" else "Edit Pelanggan",
        onDismiss = onDismiss
    ) {
        KasirTextField(value = name, onValueChange = { name = it }, label = "Nama Pelanggan*")
        Spacer(Modifier.height(10.dp))
        KasirTextField(
            value = phone,
            onValueChange = { phone = it },
            label = "Nomor HP / WhatsApp",
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone)
        )
        Spacer(Modifier.height(10.dp))
        KasirTextField(value = notes, onValueChange = { notes = it }, label = "Catatan")
        Spacer(Modifier.height(16.dp))
        NeonPrimaryButton(
            text = "Simpan Pelanggan",
            isLoading = isSubmitting,
            onClick = { onSave(existing?.id.orEmpty(), name, phone, notes) },
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
fun CustomerBarcodeModal(
    customer: Customer,
    storeSettings: StoreSettings,
    bluetoothConfig: BluetoothPrinterConfig,
    isPrintingBluetooth: Boolean,
    onPrintBluetooth: () -> Unit,
    onOpenBluetoothSettings: () -> Unit,
    onSharedToast: (String, Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val barcodeValue = customer.id.ifBlank { customer.clientId ?: customer.name }
    val barcodeBitmap = remember(barcodeValue) {
        BarcodeGenerator.generateCode128Bitmap(
            content = barcodeValue,
            targetWidthPx = 680,
            heightPx = 180
        )
    }

    KasirModalDialog(
        title = "Barcode Pelanggan",
        subtitle = customer.name,
        onDismiss = onDismiss
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(Color.White)
                .border(1.dp, BorderGlass, RoundedCornerShape(16.dp))
                .padding(16.dp)
        ) {
            Text(
                text = storeSettings.storeName.ifBlank { "KasirPro POS" },
                style = MaterialTheme.typography.labelLarge,
                color = Color(0xFF065F46),
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = customer.name,
                style = MaterialTheme.typography.titleMedium,
                color = Color(0xFF0F172A),
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            if (customer.phone.isNotBlank()) {
                Text(
                    text = customer.phone,
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = JetBrainsMono,
                    color = Color(0xFF475569),
                    textAlign = TextAlign.Center
                )
            }
            Text(
                text = "Poin: ${customer.loyaltyPoints} poin",
                style = MaterialTheme.typography.labelMedium,
                color = Color(0xFF047857),
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(12.dp))
            Image(
                bitmap = barcodeBitmap.asImageBitmap(),
                contentDescription = "Barcode pelanggan $barcodeValue",
                contentScale = ContentScale.FillWidth,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(100.dp)
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = barcodeValue,
                style = MaterialTheme.typography.titleSmall,
                fontFamily = JetBrainsMono,
                color = Color(0xFF0F172A),
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
        }

        Spacer(Modifier.height(12.dp))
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
                        "Printer BT belum terhubung (pakai Print Sistem)"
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

        Spacer(Modifier.height(12.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            GlassSecondaryButton(
                text = "Bagikan",
                icon = Icons.Rounded.Share,
                onClick = {
                    val ok = BarcodeGenerator.shareCustomerBarcodeCard(context, customer, storeSettings)
                    onSharedToast(
                        if (ok) "Gambar barcode pelanggan siap dibagikan."
                        else "Gagal membuat gambar barcode pelanggan.",
                        ok
                    )
                },
                modifier = Modifier.weight(1f),
                testTag = "share_customer_barcode_button"
            )
            NeonPrimaryButton(
                text = if (isPrintingBluetooth) "Mencetak..." else "Cetak Barcode",
                icon = Icons.Rounded.Print,
                isLoading = isPrintingBluetooth,
                onClick = {
                    if (bluetoothConfig.isConnected) {
                        onPrintBluetooth()
                    } else {
                        BarcodeGenerator.printCustomerBarcodeSystem(context, customer, storeSettings)
                    }
                },
                modifier = Modifier.weight(1f),
                testTag = "print_customer_barcode_button"
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ManageUsersBottomSheet(
    users: List<User>,
    isLoading: Boolean,
    isCurrentUserOwner: Boolean = false,
    currentUsername: String = "",
    onAddUser: () -> Unit,
    onEditUser: (User) -> Unit,
    onDeleteUser: (User) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SurfaceGlass,
        contentColor = TextPrimary,
        contentWindowInsets = { WindowInsets(0, 0, 0, 0) }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .safeSystemBarsWithImePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Manajemen Pengguna",
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary
                )
                NeonPrimaryButton(
                    text = "Tambah",
                    icon = Icons.Rounded.Add,
                    onClick = onAddUser,
                    testTag = "add_user_button"
                )
            }
            Spacer(Modifier.height(12.dp))
            if (isLoading && users.isEmpty()) {
                Text("Memuat daftar akun...", color = TextSecondary)
            } else if (users.isEmpty()) {
                EmptyStateCard(
                    icon = Icons.Rounded.ManageAccounts,
                    title = "Belum Ada Akun Lain",
                    subtitle = "Tambah akun kasir atau admin baru."
                )
            } else {
                users.forEach { u ->
                    val canManageTarget = isCurrentUserOwner || (!u.isOwner && !u.isAdminDc)
                    val isSelf = currentUsername.isNotBlank() && u.username.equals(currentUsername, ignoreCase = true)
                    val branchLabel = when {
                        u.isOwner -> "Semua Cabang"
                        u.isAdminDc -> u.branchName.ifBlank { "DC / Pusat" }
                        u.branchName.isNotBlank() -> u.branchName
                        u.branchId.isNotBlank() -> u.branchId
                        else -> "Cabang Aktif"
                    }
                    GlassCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${u.fullName.ifBlank { u.username }} (@${u.username})",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TextPrimary
                                )
                                Spacer(Modifier.height(4.dp))
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.horizontalScroll(rememberScrollState())
                                ) {
                                    StatusChip(
                                        text = u.role.uppercase(),
                                        color = when {
                                            u.isOwner -> WarningAmber
                                            u.isAdmin -> NeonGreen
                                            else -> InfoBlue
                                        },
                                        bgColor = when {
                                            u.isOwner -> WarningAmberBg
                                            u.isAdmin -> NeonGreenDim
                                            else -> InfoBlueBg
                                        }
                                    )
                                    StatusChip(
                                        text = branchLabel,
                                        color = InfoBlue,
                                        bgColor = InfoBlueBg
                                    )
                                    StatusChip(
                                        text = if (u.isActive) "Aktif" else "Nonaktif",
                                        color = if (u.isActive) NeonGreen else DangerRed,
                                        bgColor = if (u.isActive) NeonGreenDim else DangerRedBg
                                    )
                                }
                            }
                            if (canManageTarget) {
                                Row {
                                    IconButton(
                                        onClick = { onEditUser(u) },
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Icon(Icons.Rounded.Edit, contentDescription = "Edit akun", tint = NeonGreen)
                                    }
                                    if (!isSelf) {
                                        IconButton(
                                            onClick = { onDeleteUser(u) },
                                            modifier = Modifier.size(48.dp)
                                        ) {
                                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Hapus akun", tint = DangerRed)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(18.dp))
        }
    }
}

@Composable
fun UserFormModal(
    existing: User?,
    branches: List<Branch> = emptyList(),
    isCurrentUserOwner: Boolean = false,
    defaultBranchId: String = "",
    isSubmitting: Boolean,
    onSave: (id: String, username: String, fullName: String, pin: String, role: String, branchId: String, isActive: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    var username by remember { mutableStateOf(existing?.username.orEmpty()) }
    var fullName by remember { mutableStateOf(existing?.fullName.orEmpty()) }
    var pin by remember { mutableStateOf("") }
    var role by remember { mutableStateOf(existing?.role?.lowercase() ?: "kasir") }
    var selectedBranchId by remember(existing, defaultBranchId, branches) {
        mutableStateOf(
            existing?.branchId?.takeIf { it.isNotBlank() }
                ?: defaultBranchId.takeIf { it.isNotBlank() }
                ?: branches.firstOrNull { it.isActive }?.id.orEmpty()
        )
    }
    var isActive by remember { mutableStateOf(existing?.isActive ?: true) }

    KasirModalDialog(
        title = if (existing == null) "Tambah Akun Pengguna" else "Edit Akun / Reset PIN",
        onDismiss = onDismiss
    ) {
        KasirTextField(value = username, onValueChange = { username = it }, label = "Username*")
        Spacer(Modifier.height(10.dp))
        KasirTextField(value = fullName, onValueChange = { fullName = it }, label = "Nama Lengkap*")
        Spacer(Modifier.height(10.dp))
        KasirTextField(
            value = pin,
            onValueChange = { pin = it.filter { c -> c.isDigit() }.take(6) },
            label = if (existing == null) "PIN 6 Digit*" else "Reset PIN 6 Digit (Kosongkan jika tetap)",
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword)
        )
        Spacer(Modifier.height(10.dp))
        Text("Role Pengguna", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
        Spacer(Modifier.height(6.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState())
        ) {
            CategoryChip("Kasir", role == "kasir") { role = "kasir" }
            CategoryChip("Admin", role == "admin") { role = "admin" }
            if (isCurrentUserOwner) {
                CategoryChip("Admin DC", role == "admin_dc") {
                    role = "admin_dc"
                    branches.firstOrNull { it.isHeadOffice && it.isActive }?.id?.let { selectedBranchId = it }
                }
                CategoryChip("Owner", role == "owner") { role = "owner" }
            }
        }
        Spacer(Modifier.height(12.dp))
        if (role == "owner") {
            Text(
                text = "Akses Cabang: Semua Cabang (Owner dapat berpindah cabang & melihat gabungan laporan).",
                style = MaterialTheme.typography.bodySmall,
                color = WarningAmber
            )
            Spacer(Modifier.height(10.dp))
        } else if (role == "admin_dc") {
            val hoBranch = branches.firstOrNull { it.isHeadOffice && it.isActive }
                ?: branches.firstOrNull { it.isHeadOffice }
            Text(
                text = "Penempatan Otomatis: ${hoBranch?.name ?: "Cabang Pusat / DC"} (Admin DC mengelola PO Induk, Buffer DC, Aktivasi SKU cabang, Draft Kiriman & Retur DC; tanpa akses kasir & laporan profit Owner).",
                style = MaterialTheme.typography.bodySmall,
                color = InfoBlue
            )
            Spacer(Modifier.height(10.dp))
        } else if (branches.isNotEmpty()) {
            Text("Penempatan Cabang*", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
            Spacer(Modifier.height(6.dp))
            if (isCurrentUserOwner) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    branches.filter { it.isActive || it.id == selectedBranchId }.forEach { b ->
                        CategoryChip(
                            label = if (b.code.isNotBlank()) "${b.code} • ${b.name}" else b.name,
                            selected = selectedBranchId == b.id,
                            onClick = { selectedBranchId = b.id }
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Pemindahan staf ke cabang lain hanya bisa dilakukan jika tidak ada shift OPEN.",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted
                )
            } else {
                val fixedBranchName = branches.firstOrNull { it.id == selectedBranchId }?.name
                    ?: defaultBranchId.ifBlank { "Cabang Aktif" }
                Text(
                    text = "Cabang: $fixedBranchName (Transfer cabang khusus Owner)",
                    style = MaterialTheme.typography.bodySmall,
                    color = InfoBlue
                )
            }
            Spacer(Modifier.height(10.dp))
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Akun Aktif", style = MaterialTheme.typography.bodyLarge, color = TextPrimary)
            Switch(
                checked = isActive,
                onCheckedChange = { isActive = it },
                colors = SwitchDefaults.colors(checkedThumbColor = OnNeonGreen, checkedTrackColor = NeonGreen)
            )
        }
        Spacer(Modifier.height(16.dp))
        NeonPrimaryButton(
            text = "Simpan Akun",
            isLoading = isSubmitting,
            onClick = {
                val hoId = branches.firstOrNull { it.isHeadOffice && it.isActive }?.id
                    ?: branches.firstOrNull { it.isHeadOffice }?.id
                    ?: selectedBranchId
                val resolvedBranchId = when (role) {
                    "owner" -> ""
                    "admin_dc" -> hoId
                    else -> selectedBranchId
                }
                onSave(existing?.id.orEmpty(), username, fullName, pin, role, resolvedBranchId, isActive)
            },
            modifier = Modifier.fillMaxWidth(),
            testTag = "user_save_button"
        )
    }
}

@Composable
fun StoreSettingsModal(
    current: StoreSettings,
    isOwner: Boolean = true,
    isSubmitting: Boolean,
    onSave: (StoreSettings) -> Unit,
    onDismiss: () -> Unit
) {
    var storeName by remember { mutableStateOf(current.storeName) }
    var storeAddress by remember { mutableStateOf(current.storeAddress) }
    var storePhone by remember { mutableStateOf(current.storePhone) }
    var receiptFooter by remember { mutableStateOf(current.receiptFooter) }
    var taxPercent by remember { mutableStateOf(current.taxPercent.toString()) }
    var pointsPerAmount by remember { mutableStateOf(current.pointsPerAmount.toLong().toString()) }
    var redeemPointValue by remember(current.redeemPointValue) {
        mutableStateOf(current.redeemPointValue.toLong().coerceAtLeast(1L).toString())
    }

    KasirModalDialog(
        title = "Pengaturan Toko",
        onDismiss = onDismiss
    ) {
        KasirTextField(value = storeName, onValueChange = { storeName = it }, label = "Nama Toko*")
        Spacer(Modifier.height(10.dp))
        KasirTextField(value = storeAddress, onValueChange = { storeAddress = it }, label = "Alamat Toko")
        Spacer(Modifier.height(10.dp))
        KasirTextField(value = storePhone, onValueChange = { storePhone = it }, label = "Telepon Toko")
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            KasirTextField(
                value = taxPercent,
                onValueChange = { taxPercent = it },
                label = "Pajak PPN (%)",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.weight(1f)
            )
            KasirTextField(
                value = pointsPerAmount,
                onValueChange = { if (isOwner) pointsPerAmount = it.filter { c -> c.isDigit() } },
                label = "Rp / 1 Poin",
                enabled = isOwner,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(Modifier.height(10.dp))
        KasirTextField(
            value = redeemPointValue,
            onValueChange = { if (isOwner) redeemPointValue = it.filter { c -> c.isDigit() } },
            label = "Nilai Redeem 1 Poin (Rp)",
            placeholder = "100",
            enabled = isOwner,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            testTag = "store_settings_redeem_value_input"
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = if (isOwner) {
                "Nilai tukar per 1 poin lintas cabang saat redeem di kasir (terkunci untuk kasir)."
            } else {
                "Pengaturan poin member berlaku lintas cabang dan hanya dapat diubah oleh Owner."
            },
            style = MaterialTheme.typography.bodySmall,
            color = if (isOwner) TextMuted else InfoBlue
        )
        Spacer(Modifier.height(10.dp))
        KasirTextField(value = receiptFooter, onValueChange = { receiptFooter = it }, label = "Footer Struk")
        Spacer(Modifier.height(16.dp))
        NeonPrimaryButton(
            text = "Simpan Pengaturan",
            isLoading = isSubmitting,
            onClick = {
                onSave(
                    StoreSettings(
                        storeName = storeName,
                        storeAddress = storeAddress,
                        storePhone = storePhone,
                        receiptFooter = receiptFooter,
                        taxPercent = taxPercent.toDoubleOrNull() ?: 0.0,
                        pointsPerAmount = (pointsPerAmount.toDoubleOrNull() ?: 10000.0).coerceAtLeast(1.0),
                        redeemPointValue = redeemPointValue.toDoubleOrNull() ?: 0.0
                    )
                )
            },
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
fun ChangePinModal(
    isSubmitting: Boolean,
    onSubmit: (oldPin: String, newPin: String, confirmPin: String) -> Unit,
    onDismiss: () -> Unit
) {
    var oldPin by remember { mutableStateOf("") }
    var newPin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }

    KasirModalDialog(title = "Ganti PIN Saya", onDismiss = onDismiss) {
        KasirTextField(
            value = oldPin,
            onValueChange = { oldPin = it.filter { c -> c.isDigit() }.take(6) },
            label = "PIN Lama (6 Digit)",
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword)
        )
        Spacer(Modifier.height(10.dp))
        KasirTextField(
            value = newPin,
            onValueChange = { newPin = it.filter { c -> c.isDigit() }.take(6) },
            label = "PIN Baru (6 Digit)",
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword)
        )
        Spacer(Modifier.height(10.dp))
        KasirTextField(
            value = confirmPin,
            onValueChange = { confirmPin = it.filter { c -> c.isDigit() }.take(6) },
            label = "Konfirmasi PIN Baru",
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword)
        )
        Spacer(Modifier.height(16.dp))
        NeonPrimaryButton(
            text = "Simpan PIN Baru",
            isLoading = isSubmitting,
            onClick = { onSubmit(oldPin, newPin, confirmPin) },
            modifier = Modifier.fillMaxWidth()
        )
    }
}
