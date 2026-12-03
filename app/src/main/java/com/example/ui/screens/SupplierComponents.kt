package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BluetoothConnected
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Tune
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
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.example.data.model.SupplierDebtPayment
import com.example.data.model.SupplierInvoice
import com.example.data.model.SupplierInvoiceItemInput
import com.example.ui.PosOverlay
import com.example.ui.PosUiState
import com.example.ui.components.BarcodeScannerOverlay
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassSecondaryButton
import com.example.ui.components.KasirModalDialog
import com.example.ui.components.KasirTextField
import com.example.ui.components.NeonPrimaryButton
import com.example.ui.components.SkeletonBox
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SupplierManagementTab(
    state: PosUiState,
    onSearchChange: (String) -> Unit,
    onSelectSubView: (Int) -> Unit,
    onInvoiceFilterChanged: (String) -> Unit,
    onRefresh: () -> Unit,
    onOpenOverlay: (PosOverlay) -> Unit,
    modifier: Modifier = Modifier
) {
    val todayApi = remember { FormatUtils.todayApiDate() }
    val allProducts = remember(state.supplierCatalogProducts, state.catalogProducts, state.posProducts) {
        (state.supplierCatalogProducts + state.catalogProducts + state.posProducts)
            .distinctBy { it.id }
    }
    val productById = remember(allProducts) {
        allProducts.associateBy { it.id }
    }
    val kw = state.supplierSearchQuery.trim()
    val filteredSuppliers = remember(state.suppliers, kw) {
        if (kw.isBlank()) state.suppliers
        else state.suppliers.filter { s ->
            s.name.contains(kw, ignoreCase = true) ||
                s.phone.contains(kw, ignoreCase = true) ||
                s.address.contains(kw, ignoreCase = true)
        }
    }
    val filteredInvoices = remember(state.supplierInvoices, kw, state.supplierInvoiceFilter, todayApi) {
        state.supplierInvoices.filter { inv ->
            val matchKw = kw.isBlank() ||
                inv.invoiceNumber.contains(kw, ignoreCase = true) ||
                inv.id.contains(kw, ignoreCase = true) ||
                inv.supplierName.contains(kw, ignoreCase = true) ||
                inv.notes.contains(kw, ignoreCase = true)
            val matchStatus = when (state.supplierInvoiceFilter.uppercase()) {
                "UNPAID" -> !inv.isPaid
                "OVERDUE" -> inv.isOverdue(todayApi)
                "PAID" -> inv.isPaid
                else -> true
            }
            matchKw && matchStatus
        }
    }
    val unpaidInvoicesCount = remember(state.supplierInvoices) {
        state.supplierInvoices.count { !it.isPaid }
    }
    val overdueInvoicesCount = remember(state.supplierInvoices, todayApi) {
        state.supplierInvoices.count { it.isOverdue(todayApi) }
    }
    val totalOutstandingDebt = remember(state.supplierInvoices) {
        state.supplierInvoices.filter { !it.isPaid }.sumOf { it.remainingDebt.coerceAtLeast(0.0) }
    }
    val filteredReturns = remember(state.supplierReturns, kw) {
        if (kw.isBlank()) state.supplierReturns
        else state.supplierReturns.filter { ret ->
            ret.returnNumber.contains(kw, ignoreCase = true) ||
                ret.id.contains(kw, ignoreCase = true) ||
                ret.invoiceNumber.contains(kw, ignoreCase = true) ||
                ret.supplierName.contains(kw, ignoreCase = true) ||
                ret.reason.contains(kw, ignoreCase = true) ||
                ret.notes.contains(kw, ignoreCase = true)
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.padding(horizontal = 16.dp)) {
            if (!state.isOwner) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(InfoBlueBg)
                        .border(1.dp, InfoBlue.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = "Pembelian reguler & pelunasan hutang supplier dikelola terpusat oleh Owner. Cabang hanya dapat menerima faktur barang BKL.",
                        style = MaterialTheme.typography.labelSmall,
                        color = InfoBlue
                    )
                }
                Spacer(Modifier.height(8.dp))
            }

            KasirTextField(
                value = state.supplierSearchQuery,
                onValueChange = onSearchChange,
                label = when (state.supplierSubView) {
                    0 -> "Cari nama supplier / no. telepon"
                    1 -> "Cari nomor faktur / nama supplier"
                    else -> "Cari no. retur / faktur / supplier / alasan"
                },
                leadingIcon = Icons.Rounded.Search,
                trailingContent = if (state.supplierSearchQuery.isNotEmpty()) {
                    {
                        IconButton(onClick = { onSearchChange("") }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Bersihkan", tint = TextSecondary)
                        }
                    }
                } else null,
                testTag = "supplier_search_input"
            )

            Spacer(Modifier.height(8.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                NeonPrimaryButton(
                    text = if (state.isOwner) "Terima Faktur" else "Terima Faktur BKL",
                    icon = Icons.Rounded.ReceiptLong,
                    enabled = state.suppliers.any { it.isActive },
                    onClick = { onOpenOverlay(PosOverlay.ReceiveSupplierInvoiceModal(null)) },
                    modifier = Modifier.weight(1f),
                    testTag = "open_receive_invoice_button"
                )
                GlassSecondaryButton(
                    text = "Retur Barang",
                    icon = Icons.AutoMirrored.Rounded.AssignmentReturn,
                    enabled = state.suppliers.isNotEmpty(),
                    contentColor = WarningAmber,
                    borderColor = WarningAmber.copy(alpha = 0.5f),
                    onClick = { onOpenOverlay(PosOverlay.CreateSupplierReturnModal(null, null)) },
                    modifier = Modifier.weight(1f),
                    testTag = "open_create_return_button"
                )
            }

            if (state.isOwner) {
                Spacer(Modifier.height(6.dp))

                GlassSecondaryButton(
                    text = "Tambah Supplier",
                    icon = Icons.Rounded.Add,
                    onClick = { onOpenOverlay(PosOverlay.SupplierFormModal(null)) },
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "add_supplier_button"
                )
            }

            Spacer(Modifier.height(8.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                SupplierToggleChip(
                    label = "Supplier (${state.suppliers.size})",
                    selected = state.supplierSubView == 0,
                    onClick = { onSelectSubView(0) },
                    modifier = Modifier.weight(1f),
                    testTag = "supplier_list_toggle"
                )
                SupplierToggleChip(
                    label = "Faktur (${state.supplierInvoices.size})",
                    selected = state.supplierSubView == 1,
                    onClick = { onSelectSubView(1) },
                    modifier = Modifier.weight(1f),
                    testTag = "supplier_invoices_toggle"
                )
                SupplierToggleChip(
                    label = "Retur (${state.supplierReturns.size})",
                    selected = state.supplierSubView == 2,
                    onClick = { onSelectSubView(2) },
                    modifier = Modifier.weight(1f),
                    testTag = "supplier_returns_toggle"
                )
            }
            if (state.supplierSubView == 1) {
                Spacer(Modifier.height(8.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                ) {
                    CategoryChip(
                        label = "Semua (${state.supplierInvoices.size})",
                        selected = state.supplierInvoiceFilter.equals("ALL", ignoreCase = true),
                        onClick = { onInvoiceFilterChanged("ALL") }
                    )
                    CategoryChip(
                        label = "Belum Lunas ($unpaidInvoicesCount)",
                        selected = state.supplierInvoiceFilter.equals("UNPAID", ignoreCase = true),
                        onClick = { onInvoiceFilterChanged("UNPAID") }
                    )
                    CategoryChip(
                        label = "Jatuh Tempo ($overdueInvoicesCount)",
                        selected = state.supplierInvoiceFilter.equals("OVERDUE", ignoreCase = true),
                        onClick = { onInvoiceFilterChanged("OVERDUE") }
                    )
                    CategoryChip(
                        label = "Lunas",
                        selected = state.supplierInvoiceFilter.equals("PAID", ignoreCase = true),
                        onClick = { onInvoiceFilterChanged("PAID") }
                    )
                }
                if (totalOutstandingDebt > 0.01) {
                    Spacer(Modifier.height(8.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(WarningAmberBg)
                            .border(1.dp, WarningAmber.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = "Total Hutang Supplier Aktif ($unpaidInvoicesCount faktur)",
                            style = MaterialTheme.typography.labelMedium,
                            color = WarningAmber
                        )
                        Text(
                            text = FormatUtils.formatRupiah(totalOutstandingDebt),
                            style = MaterialTheme.typography.labelLarge,
                            fontFamily = JetBrainsMono,
                            color = WarningAmber,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }

        PullToRefreshBox(
            isRefreshing = when (state.supplierSubView) {
                0 -> state.isLoadingSuppliers
                1 -> state.isLoadingSupplierInvoices
                else -> state.isLoadingSupplierReturns
            },
            onRefresh = onRefresh,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            if (state.supplierSubView == 0) {
                when {
                    state.isLoadingSuppliers && state.suppliers.isEmpty() -> {
                        LazyColumn(
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(4) {
                                SkeletonBox(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(126.dp)
                                )
                            }
                        }
                    }

                    filteredSuppliers.isEmpty() -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(16.dp)
                        ) {
                            EmptyStateCard(
                                icon = Icons.Rounded.LocalShipping,
                                title = if (state.suppliers.isEmpty()) "Belum Ada Data Supplier" else "Supplier Tidak Ditemukan",
                                subtitle = if (state.suppliers.isEmpty()) {
                                    "Tambahkan supplier dan hubungkan SKU produk untuk mencatat faktur pembelian & stok masuk."
                                } else {
                                    "Tidak ada supplier yang cocok dengan kata kunci pencarian."
                                },
                                actionLabel = if (state.suppliers.isEmpty() && state.isOwner) "Tambah Supplier" else "Muat Ulang",
                                onAction = {
                                    if (state.suppliers.isEmpty() && state.isOwner) {
                                        onOpenOverlay(PosOverlay.SupplierFormModal(null))
                                    } else {
                                        onRefresh()
                                    }
                                }
                            )
                        }
                    }

                    else -> {
                        LazyColumn(
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 20.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(filteredSuppliers, key = { it.id }) { supplier ->
                                val linkedProducts = supplier.productIds.mapNotNull { productById[it] }
                                SupplierCard(
                                    supplier = supplier,
                                    linkedProducts = linkedProducts,
                                    isOwner = state.isOwner,
                                    onReceiveInvoice = {
                                        onOpenOverlay(PosOverlay.ReceiveSupplierInvoiceModal(supplier))
                                    },
                                    onManageProducts = {
                                        onOpenOverlay(PosOverlay.SupplierProductsModal(supplier))
                                    },
                                    onEdit = {
                                        onOpenOverlay(PosOverlay.SupplierFormModal(supplier))
                                    },
                                    onDelete = {
                                        onOpenOverlay(PosOverlay.DeleteSupplierConfirm(supplier))
                                    }
                                )
                            }
                        }
                    }
                }
            } else if (state.supplierSubView == 1) {
                when {
                    state.isLoadingSupplierInvoices && state.supplierInvoices.isEmpty() -> {
                        LazyColumn(
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(4) {
                                SkeletonBox(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(104.dp)
                                )
                            }
                        }
                    }

                    filteredInvoices.isEmpty() -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(16.dp)
                        ) {
                            EmptyStateCard(
                                icon = Icons.Rounded.ReceiptLong,
                                title = if (state.supplierInvoices.isEmpty()) "Belum Ada Faktur Masuk" else "Faktur Tidak Ditemukan",
                                subtitle = if (state.supplierInvoices.isEmpty()) {
                                    "Klik \"Terima Faktur\" untuk mencatat barang masuk dari supplier sekaligus memperbarui stok & HPP."
                                } else {
                                    "Tidak ada faktur pembelian yang cocok dengan pencarian."
                                },
                                actionLabel = if (state.suppliers.any { it.isActive }) {
                                    if (state.isOwner) "Terima Faktur" else "Terima Faktur BKL"
                                } else "Muat Ulang",
                                onAction = {
                                    if (state.suppliers.any { it.isActive }) {
                                        onOpenOverlay(PosOverlay.ReceiveSupplierInvoiceModal(null))
                                    } else {
                                        onRefresh()
                                    }
                                }
                            )
                        }
                    }

                    else -> {
                        LazyColumn(
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 20.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(filteredInvoices, key = { it.id }) { invoice ->
                                SupplierInvoiceCard(
                                    invoice = invoice,
                                    onClick = { onOpenOverlay(PosOverlay.SupplierInvoiceDetailModal(invoice)) }
                                )
                            }
                        }
                    }
                }
            } else {
                when {
                    state.isLoadingSupplierReturns && state.supplierReturns.isEmpty() -> {
                        LazyColumn(
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(4) {
                                SkeletonBox(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(104.dp)
                                )
                            }
                        }
                    }

                    filteredReturns.isEmpty() -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(16.dp)
                        ) {
                            EmptyStateCard(
                                icon = Icons.AutoMirrored.Rounded.AssignmentReturn,
                                title = if (state.supplierReturns.isEmpty()) "Belum Ada Retur Supplier" else "Retur Tidak Ditemukan",
                                subtitle = if (state.supplierReturns.isEmpty()) {
                                    "Klik \"Retur Barang\" untuk mencatat pengembalian stok ke supplier (berdasarkan faktur atau SKU supplier)."
                                } else {
                                    "Tidak ada retur supplier yang cocok dengan pencarian."
                                },
                                actionLabel = if (state.suppliers.isNotEmpty()) "Buat Retur" else "Muat Ulang",
                                onAction = {
                                    if (state.suppliers.isNotEmpty()) {
                                        onOpenOverlay(PosOverlay.CreateSupplierReturnModal(null, null))
                                    } else {
                                        onRefresh()
                                    }
                                }
                            )
                        }
                    }

                    else -> {
                        LazyColumn(
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 20.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(filteredReturns, key = { it.id }) { supplierReturn ->
                                SupplierReturnCard(
                                    supplierReturn = supplierReturn,
                                    onClick = { onOpenOverlay(PosOverlay.SupplierReturnDetailModal(supplierReturn)) }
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
private fun SupplierToggleChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String? = null
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .height(42.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) NeonGreenDim else SurfaceGlass)
            .border(1.dp, if (selected) NeonGreen else BorderGlass, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .padding(horizontal = 8.dp)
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
private fun SupplierCard(
    supplier: Supplier,
    linkedProducts: List<Product>,
    isOwner: Boolean = true,
    onReceiveInvoice: () -> Unit,
    onManageProducts: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = supplier.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (supplier.phone.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Phone,
                            contentDescription = null,
                            tint = TextSecondary,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = supplier.phone,
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = JetBrainsMono,
                            color = TextSecondary
                        )
                    }
                }
                if (supplier.address.isNotBlank()) {
                    Text(
                        text = supplier.address,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (supplier.minOrderAmount > 0.0 || supplier.minOrderQty > 0 || supplier.leadTimeDays != 2) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = buildString {
                            append("Lead Time: ${supplier.leadTimeDays}h")
                            if (supplier.minOrderAmount > 0.0) {
                                append(" • Min Nota: ${FormatUtils.formatRupiah(supplier.minOrderAmount)}")
                            }
                            if (supplier.minOrderQty > 0) {
                                append(" • Min Qty: ${supplier.minOrderQty}")
                            }
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = WarningAmber
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            StatusChip(
                text = if (supplier.isActive) "Aktif" else "Nonaktif",
                color = if (supplier.isActive) NeonGreen else DangerRed,
                bgColor = if (supplier.isActive) NeonGreenDim else DangerRedBg
            )
        }

        Spacer(Modifier.height(8.dp))

        val previewText = when {
            linkedProducts.isEmpty() -> "Belum ada SKU terhubung"
            linkedProducts.size <= 3 -> linkedProducts.joinToString(", ") { it.name }
            else -> linkedProducts.take(3).joinToString(", ") { it.name } + " (+${linkedProducts.size - 3} lainnya)"
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(SurfaceGlassBright)
                .border(1.dp, BorderGlass, RoundedCornerShape(10.dp))
                .padding(horizontal = 10.dp, vertical = 8.dp)
        ) {
            StatusChip(
                text = "${supplier.productIds.size} SKU",
                color = InfoBlue,
                bgColor = InfoBlueBg
            )
            Text(
                text = previewText,
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(Modifier.height(10.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            GlassSecondaryButton(
                text = if (isOwner) "Terima Faktur" else "Terima Faktur BKL",
                icon = Icons.Rounded.ReceiptLong,
                enabled = supplier.isActive,
                contentColor = if (supplier.isActive) NeonGreen else TextMuted,
                borderColor = if (supplier.isActive) NeonGreenBorder else BorderGlass,
                onClick = onReceiveInvoice,
                modifier = Modifier.weight(1f),
                testTag = "supplier_receive_invoice_${supplier.id}"
            )
            if (isOwner) {
                GlassSecondaryButton(
                    text = "Atur SKU",
                    icon = Icons.Rounded.Tune,
                    contentColor = InfoBlue,
                    borderColor = InfoBlue.copy(alpha = 0.45f),
                    onClick = onManageProducts,
                    modifier = Modifier.weight(1f),
                    testTag = "supplier_manage_sku_${supplier.id}"
                )
                IconButton(
                    onClick = onEdit,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(Icons.Rounded.Edit, contentDescription = "Edit supplier", tint = NeonGreen)
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Hapus supplier", tint = DangerRed)
                }
            }
        }
    }
}

@Composable
private fun SupplierInvoiceCard(
    invoice: SupplierInvoice,
    onClick: () -> Unit
) {
    val todayApi = remember { FormatUtils.todayApiDate() }
    GlassCard(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("supplier_invoice_card_${invoice.id}")
    ) {
        Row(
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = invoice.invoiceNumber.ifBlank { invoice.id },
                    style = MaterialTheme.typography.titleMedium,
                    fontFamily = JetBrainsMono,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = invoice.supplierName.ifBlank { invoice.supplierId },
                    style = MaterialTheme.typography.bodyMedium,
                    color = NeonGreen,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = buildString {
                        append(FormatUtils.apiDateToDisplay(invoice.invoiceDate.ifBlank { invoice.createdAt }))
                        if (invoice.branchName.isNotBlank()) {
                            append(" • ${invoice.branchName}")
                        }
                        if (!invoice.isPaid && invoice.dueDate.isNotBlank()) {
                            append(" • Tempo: ${FormatUtils.apiDateToDisplay(invoice.dueDate)}")
                        }
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (invoice.isOverdue(todayApi)) DangerRed else TextMuted
                )
                if (!invoice.isPaid) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "Sisa Hutang: ${FormatUtils.formatRupiah(invoice.remainingDebt)}",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMono,
                        color = WarningAmber,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = FormatUtils.formatRupiah(invoice.totalAmount),
                    style = MaterialTheme.typography.titleMedium,
                    fontFamily = JetBrainsMono,
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (invoice.isBklInvoice) {
                        StatusChip(
                            text = "BKL",
                            color = InfoBlue,
                            bgColor = InfoBlueBg
                        )
                    }
                    SupplierInvoiceStatusBadge(invoice = invoice, todayApiDate = todayApi)
                    StatusChip(
                        text = "${invoice.items.size} SKU",
                        color = InfoBlue,
                        bgColor = InfoBlueBg
                    )
                }
            }
        }
    }
}

@Composable
fun SupplierFormModal(
    existing: Supplier?,
    isSubmitting: Boolean,
    onSave: (
        id: String,
        name: String,
        phone: String,
        address: String,
        notes: String,
        productIds: List<String>,
        minOrderAmount: Double,
        minOrderQty: Int,
        leadTimeDays: Int,
        isActive: Boolean
    ) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember(existing) { mutableStateOf(existing?.name.orEmpty()) }
    var phone by remember(existing) { mutableStateOf(existing?.phone.orEmpty()) }
    var address by remember(existing) { mutableStateOf(existing?.address.orEmpty()) }
    var notes by remember(existing) { mutableStateOf(existing?.notes.orEmpty()) }
    var minOrderAmountText by remember(existing) {
        mutableStateOf(existing?.minOrderAmount?.takeIf { it > 0.0 }?.toLong()?.toString().orEmpty())
    }
    var minOrderQtyText by remember(existing) {
        mutableStateOf(existing?.minOrderQty?.takeIf { it > 0 }?.toString().orEmpty())
    }
    var leadTimeDaysText by remember(existing) {
        mutableStateOf((existing?.leadTimeDays ?: 2).coerceAtLeast(1).toString())
    }
    var isActive by remember(existing) { mutableStateOf(existing?.isActive ?: true) }

    KasirModalDialog(
        title = if (existing == null) "Tambah Supplier" else "Edit Supplier",
        subtitle = if (existing == null) {
            "Setelah disimpan, Anda dapat menghubungkan SKU barang pada tombol Atur SKU."
        } else {
            "Perbarui profil, syarat minimal order & status keaktifan supplier."
        },
        onDismiss = onDismiss
    ) {
        KasirTextField(
            value = name,
            onValueChange = { name = it },
            label = "Nama Supplier *",
            placeholder = "Contoh: CV Multi Sejati",
            testTag = "supplier_form_name"
        )
        Spacer(Modifier.height(10.dp))
        KasirTextField(
            value = phone,
            onValueChange = { phone = it },
            label = "No. Telepon / WhatsApp",
            placeholder = "0812xxxxxxxx",
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            testTag = "supplier_form_phone"
        )
        Spacer(Modifier.height(10.dp))
        KasirTextField(
            value = address,
            onValueChange = { address = it },
            label = "Alamat",
            singleLine = false,
            maxLines = 3,
            testTag = "supplier_form_address"
        )
        Spacer(Modifier.height(10.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            KasirTextField(
                value = minOrderAmountText,
                onValueChange = { minOrderAmountText = it.filter { c -> c.isDigit() } },
                label = "Min. Nota (Rp)",
                placeholder = "0",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1.1f),
                testTag = "supplier_form_min_amount"
            )
            KasirTextField(
                value = minOrderQtyText,
                onValueChange = { minOrderQtyText = it.filter { c -> c.isDigit() } },
                label = "Min. Qty",
                placeholder = "0",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(0.75f),
                testTag = "supplier_form_min_qty"
            )
            KasirTextField(
                value = leadTimeDaysText,
                onValueChange = { leadTimeDaysText = it.filter { c -> c.isDigit() } },
                label = "Lead (Hr)",
                placeholder = "2",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(0.75f),
                testTag = "supplier_form_lead_time"
            )
        }
        Spacer(Modifier.height(10.dp))
        KasirTextField(
            value = notes,
            onValueChange = { notes = it },
            label = "Catatan (opsional)",
            singleLine = false,
            maxLines = 2,
            testTag = "supplier_form_notes"
        )
        Spacer(Modifier.height(10.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
        ) {
            Text(
                text = "Status Supplier Aktif",
                style = MaterialTheme.typography.bodyMedium,
                color = TextPrimary
            )
            Switch(
                checked = isActive,
                onCheckedChange = { isActive = it },
                colors = SwitchDefaults.colors(checkedThumbColor = NeonGreen)
            )
        }
        Spacer(Modifier.height(16.dp))
        NeonPrimaryButton(
            text = "Simpan Supplier",
            isLoading = isSubmitting,
            enabled = name.isNotBlank() && !isSubmitting,
            onClick = {
                onSave(
                    existing?.id.orEmpty(),
                    name,
                    phone,
                    address,
                    notes,
                    existing?.productIds.orEmpty(),
                    (minOrderAmountText.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0),
                    (minOrderQtyText.toIntOrNull() ?: 0).coerceAtLeast(0),
                    (leadTimeDaysText.toIntOrNull() ?: 2).coerceIn(1, 60),
                    isActive
                )
            },
            modifier = Modifier.fillMaxWidth(),
            testTag = "supplier_form_save_button"
        )
    }
}

@Composable
fun SupplierProductsModal(
    supplier: Supplier,
    allProducts: List<Product>,
    isSubmitting: Boolean,
    onSave: (supplierId: String, productIds: List<String>) -> Unit,
    onDismiss: () -> Unit
) {
    val selectedIds = remember(supplier.id, supplier.productIds) {
        mutableStateMapOf<String, Boolean>().apply {
            supplier.productIds.forEach { put(it, true) }
        }
    }
    var searchQuery by remember { mutableStateOf("") }
    var filterSelectedOnly by remember { mutableStateOf(false) }
    var showScanner by remember { mutableStateOf(false) }
    var scanNotice by remember { mutableStateOf<String?>(null) }

    val sortedProducts = remember(allProducts) {
        allProducts.sortedBy { it.name.lowercase() }
    }
    val filteredProducts = remember(sortedProducts, searchQuery, filterSelectedOnly, selectedIds.size) {
        val kw = searchQuery.trim()
        sortedProducts.filter { p ->
            val matchSelected = !filterSelectedOnly || selectedIds[p.id] == true
            val matchKw = kw.isBlank() ||
                p.name.contains(kw, ignoreCase = true) ||
                p.sku.contains(kw, ignoreCase = true) ||
                p.category.contains(kw, ignoreCase = true)
            matchSelected && matchKw
        }
    }
    val selectedCount = selectedIds.count { it.value }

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
                .padding(horizontal = 16.dp, vertical = 16.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = SurfaceGlass,
                border = BorderStroke(1.dp, BorderGlassStrong),
                shadowElevation = 16.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 540.dp)
                    .heightIn(max = 680.dp)
                    .pointerInput(Unit) { detectTapGestures { } }
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Atur SKU Supplier",
                                style = MaterialTheme.typography.titleLarge,
                                color = TextPrimary
                            )
                            Text(
                                text = "${supplier.name} • $selectedCount SKU dipilih",
                                style = MaterialTheme.typography.bodySmall,
                                color = NeonGreen
                            )
                        }
                        IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Rounded.Close, contentDescription = "Tutup", tint = TextSecondary)
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        KasirTextField(
                            value = searchQuery,
                            onValueChange = {
                                searchQuery = it
                                scanNotice = null
                            },
                            label = "Cari produk / SKU",
                            leadingIcon = Icons.Rounded.Search,
                            trailingContent = if (searchQuery.isNotEmpty()) {
                                {
                                    IconButton(onClick = {
                                        searchQuery = ""
                                        scanNotice = null
                                    }) {
                                        Icon(Icons.Rounded.Close, contentDescription = "Bersihkan", tint = TextSecondary)
                                    }
                                }
                            } else null,
                            modifier = Modifier.weight(1f),
                            testTag = "supplier_sku_search_input"
                        )
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(54.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(SurfaceGlassBright)
                                .border(1.dp, NeonGreenBorder, RoundedCornerShape(14.dp))
                                .clickable { showScanner = true }
                                .testTag("supplier_sku_scan_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.QrCodeScanner,
                                contentDescription = "Scan Barcode Produk",
                                tint = NeonGreen,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }

                    Spacer(Modifier.height(8.dp))

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CategoryChip(
                            label = "Semua (${sortedProducts.size})",
                            selected = !filterSelectedOnly,
                            onClick = { filterSelectedOnly = false }
                        )
                        CategoryChip(
                            label = "Terpilih ($selectedCount)",
                            selected = filterSelectedOnly,
                            onClick = { filterSelectedOnly = true }
                        )
                    }

                    if (!scanNotice.isNullOrBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = scanNotice.orEmpty(),
                            style = MaterialTheme.typography.labelSmall,
                            color = NeonGreen
                        )
                    }

                    Spacer(Modifier.height(10.dp))

                    if (filteredProducts.isEmpty()) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .fillMaxWidth()
                                .heightIn(min = 160.dp)
                        ) {
                            Text(
                                text = "Tidak ada produk yang cocok.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary
                            )
                        }
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .fillMaxWidth()
                        ) {
                            items(filteredProducts, key = { it.id }) { prod ->
                                val checked = selectedIds[prod.id] == true
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 56.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(if (checked) NeonGreenDim else SurfaceGlassBright)
                                        .border(
                                            1.dp,
                                            if (checked) NeonGreenBorder else BorderGlass,
                                            RoundedCornerShape(12.dp)
                                        )
                                        .clickable {
                                            if (checked) selectedIds.remove(prod.id)
                                            else selectedIds[prod.id] = true
                                        }
                                        .padding(horizontal = 8.dp, vertical = 6.dp)
                                ) {
                                    Checkbox(
                                        checked = checked,
                                        onCheckedChange = { isChecked ->
                                            if (isChecked) selectedIds[prod.id] = true
                                            else selectedIds.remove(prod.id)
                                        },
                                        colors = CheckboxDefaults.colors(checkedColor = NeonGreen)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = prod.name,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = TextPrimary,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${prod.sku.ifBlank { "-" }} • Stok: ${prod.stock} ${prod.unit} • HPP: ${FormatUtils.formatRupiah(prod.costPrice)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TextSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(14.dp))

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        GlassSecondaryButton(
                            text = "Batal",
                            onClick = onDismiss,
                            enabled = !isSubmitting,
                            modifier = Modifier.weight(1f)
                        )
                        NeonPrimaryButton(
                            text = "Simpan SKU ($selectedCount)",
                            isLoading = isSubmitting,
                            enabled = !isSubmitting,
                            onClick = {
                                val ids = selectedIds.filterValues { it }.keys.toList()
                                onSave(supplier.id, ids)
                            },
                            modifier = Modifier.weight(1.4f),
                            testTag = "supplier_sku_save_button"
                        )
                    }
                }
            }
        }
    }

    if (showScanner) {
        BackHandler { showScanner = false }
        BarcodeScannerOverlay(
            onCodeScanned = { code ->
                val clean = code.trim()
                showScanner = false
                if (clean.isNotBlank()) {
                    searchQuery = clean
                    val match = sortedProducts.firstOrNull {
                        it.sku.equals(clean, ignoreCase = true) || it.id.equals(clean, ignoreCase = true)
                    }
                    if (match != null) {
                        selectedIds[match.id] = true
                        scanNotice = "SKU ditemukan & dicentang: ${match.name}"
                    } else {
                        scanNotice = "Menampilkan hasil untuk \"$clean\""
                    }
                }
            },
            onDismiss = { showScanner = false },
            manualSubmitLabel = "Cari"
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReceiveSupplierInvoiceModal(
    preselectedSupplier: Supplier?,
    suppliers: List<Supplier>,
    allProducts: List<Product>,
    isOwner: Boolean = true,
    isSubmitting: Boolean,
    onOpenManageProducts: (Supplier) -> Unit,
    onSubmitInvoice: (
        supplierId: String,
        invoiceNumber: String,
        invoiceDate: String,
        notes: String,
        items: List<SupplierInvoiceItemInput>,
        recordAsExpense: Boolean,
        paymentStatus: String,
        paidAmount: Double,
        dueDate: String
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val activeSuppliers = remember(suppliers) { suppliers.filter { it.isActive } }
    var selectedSupplierId by remember(preselectedSupplier, activeSuppliers) {
        mutableStateOf(
            preselectedSupplier?.id
                ?: activeSuppliers.firstOrNull()?.id
                ?: suppliers.firstOrNull()?.id.orEmpty()
        )
    }
    val selectedSupplier = remember(selectedSupplierId, suppliers) {
        suppliers.firstOrNull { it.id == selectedSupplierId }
    }

    var invoiceNumber by remember { mutableStateOf("") }
    var invoiceDate by remember { mutableStateOf(FormatUtils.todayApiDate()) }
    var notes by remember { mutableStateOf("") }
    var skuFilterQuery by remember { mutableStateOf("") }
    var isTempoPayment by remember { mutableStateOf(false) }
    var dpAmountText by remember { mutableStateOf("") }
    var dueDate by remember { mutableStateOf(FormatUtils.dateOffsetApiDate(-14)) }
    var recordAsExpense by remember { mutableStateOf(true) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showDueDatePicker by remember { mutableStateOf(false) }

    val qtyByProductId = remember(selectedSupplierId) { mutableStateMapOf<String, String>() }
    val costByProductId = remember(selectedSupplierId, allProducts) {
        mutableStateMapOf<String, String>()
    }
    val selectedUnitByProductId = remember(selectedSupplierId) {
        mutableStateMapOf<String, ProductUnitOption>()
    }

    val productById = remember(allProducts) { allProducts.associateBy { it.id } }
    val supplierProducts = remember(selectedSupplier, productById, isOwner) {
        selectedSupplier?.productIds
            ?.mapNotNull { productById[it] }
            ?.filter { isOwner || it.isBkl }
            ?.sortedBy { it.name.lowercase() }
            .orEmpty()
    }
    val visibleProducts = remember(supplierProducts, skuFilterQuery) {
        val kw = skuFilterQuery.trim()
        if (kw.isBlank()) supplierProducts
        else supplierProducts.filter {
            it.name.contains(kw, ignoreCase = true) || it.sku.contains(kw, ignoreCase = true)
        }
    }

    // Calculate summary over all supplierProducts with qty > 0
    val parsedLines = supplierProducts.mapNotNull { prod ->
        val qty = qtyByProductId[prod.id].orEmpty().toIntOrNull() ?: 0
        if (qty <= 0) {
            null
        } else {
            val chosenUnit = selectedUnitByProductId[prod.id] ?: prod.allUnitOptions().first()
            val factor = chosenUnit.conversionFactor.coerceAtLeast(1)
            val defaultCost = prod.costPrice * factor
            val defaultCostStr = defaultCost.roundToLong().toString()
            val costText = costByProductId[prod.id] ?: defaultCostStr
            val unitCost = (costText.toDoubleOrNull() ?: defaultCost).coerceAtLeast(0.0)
            SupplierInvoiceItemInput(
                productId = prod.id,
                qty = qty,
                unitCostPrice = unitCost,
                unitName = chosenUnit.unitName,
                conversionFactor = factor
            )
        }
    }
    val totalSelectedSku = parsedLines.size
    val totalQty = parsedLines.sumOf { it.qty * it.conversionFactor.coerceAtLeast(1) }
    val totalAmount = parsedLines.sumOf { it.qty * it.unitCostPrice }
    val dpAmount = if (isTempoPayment) (dpAmountText.toDoubleOrNull() ?: 0.0).coerceIn(0.0, totalAmount) else totalAmount
    val remainingDebtPreview = if (isTempoPayment) (totalAmount - dpAmount).coerceAtLeast(0.0) else 0.0
    val effectivePaymentStatus = when {
        !isTempoPayment || remainingDebtPreview <= 0.01 -> "PAID"
        dpAmount > 0.01 -> "PARTIAL"
        else -> "UNPAID"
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
                    .heightIn(max = 740.dp)
                    .pointerInput(Unit) { detectTapGestures { } }
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isOwner) "Terima Faktur Supplier" else "Terima Faktur BKL Cabang",
                                style = MaterialTheme.typography.titleLarge,
                                color = TextPrimary
                            )
                            Text(
                                text = if (isOwner) {
                                    "Stok & HPP hanya diperbarui untuk barang dengan Qty > 0."
                                } else {
                                    "Cabang hanya dapat menerima SKU berstatus BKL (Barang Kirim Langsung)."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isOwner) TextSecondary else InfoBlue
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
                                    text = "Belum ada supplier aktif. Tambah atau aktifkan supplier terlebih dahulu.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = DangerRed
                                )
                            } else {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState())
                                ) {
                                    activeSuppliers.forEach { sup ->
                                        CategoryChip(
                                            label = "${sup.name} (${sup.productIds.size})",
                                            selected = sup.id == selectedSupplierId,
                                            onClick = {
                                                selectedSupplierId = sup.id
                                                skuFilterQuery = ""
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        item {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                KasirTextField(
                                    value = invoiceNumber,
                                    onValueChange = { invoiceNumber = it },
                                    label = "No. Faktur *",
                                    placeholder = "FKT/2026/001",
                                    modifier = Modifier.weight(1.3f),
                                    testTag = "invoice_number_input"
                                )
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
                                            contentDescription = "Pilih tanggal faktur",
                                            tint = NeonGreen,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Column {
                                            Text(
                                                text = "Tgl Faktur",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = TextSecondary
                                            )
                                            Text(
                                                text = FormatUtils.apiDateToDisplay(invoiceDate),
                                                style = MaterialTheme.typography.labelMedium,
                                                fontFamily = JetBrainsMono,
                                                color = TextPrimary
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        item {
                            KasirTextField(
                                value = notes,
                                onValueChange = { notes = it },
                                label = "Catatan Faktur (opsional)",
                                placeholder = "Contoh: Kiriman minggu 1",
                                testTag = "invoice_notes_input"
                            )
                        }

                        item {
                            Column {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "2. Barang Supplier (${supplierProducts.size} SKU)",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = TextPrimary,
                                        fontWeight = FontWeight.Bold
                                    )
                                    if (selectedSupplier != null && isOwner) {
                                        TextButton(onClick = { onOpenManageProducts(selectedSupplier) }) {
                                            Text("Atur SKU", color = InfoBlue)
                                        }
                                    }
                                }
                                Text(
                                    text = "Biarkan Qty kosong/0 untuk SKU yang tidak masuk di faktur hari ini. Harga HPP bisa langsung diubah jika modal berubah.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary
                                )
                                if (supplierProducts.size > 4) {
                                    Spacer(Modifier.height(8.dp))
                                    KasirTextField(
                                        value = skuFilterQuery,
                                        onValueChange = { skuFilterQuery = it },
                                        label = "Filter barang supplier",
                                        leadingIcon = Icons.Rounded.Search
                                    )
                                }
                            }
                        }

                        if (supplierProducts.isEmpty()) {
                            item {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(WarningAmberBg)
                                        .border(1.dp, WarningAmber.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                                        .padding(14.dp)
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text(
                                            text = if (isOwner) {
                                                "Supplier ini belum memiliki daftar SKU barang."
                                            } else {
                                                "Supplier ini belum memiliki SKU berstatus BKL."
                                            },
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = WarningAmber,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = if (isOwner) {
                                                "Hubungkan minimal 1 SKU dari master produk agar dapat menerima faktur dari supplier ini."
                                            } else {
                                                "Pembelian barang reguler dikelola terpusat oleh Owner. Hubungi Owner untuk menandai produk BKL jika barang dikirim langsung ke cabang."
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TextSecondary
                                        )
                                        if (selectedSupplier != null && isOwner) {
                                            GlassSecondaryButton(
                                                text = "Atur SKU Supplier Ini",
                                                icon = Icons.Rounded.Tune,
                                                contentColor = NeonGreen,
                                                borderColor = NeonGreenBorder,
                                                onClick = { onOpenManageProducts(selectedSupplier) },
                                                modifier = Modifier.fillMaxWidth()
                                            )
                                        }
                                    }
                                }
                            }
                        } else {
                            items(visibleProducts, key = { it.id }) { prod ->
                                val unitOptions = remember(prod.id, prod.additionalUnits) { prod.allUnitOptions() }
                                val chosenUnit = selectedUnitByProductId[prod.id] ?: unitOptions.first()
                                val factor = chosenUnit.conversionFactor.coerceAtLeast(1)
                                val qtyStr = qtyByProductId[prod.id].orEmpty()
                                val qtyVal = qtyStr.toIntOrNull() ?: 0
                                val baseQtyAdded = qtyVal * factor
                                val defaultCostStr = remember(prod.id, prod.costPrice, factor) {
                                    (prod.costPrice * factor).roundToLong().toString()
                                }
                                val costStr = costByProductId[prod.id] ?: defaultCostStr
                                val costVal = (costStr.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0)
                                val resolvedBaseHpp = if (factor > 1) costVal / factor else costVal
                                val hppChanged = qtyVal > 0 && kotlin.math.abs(resolvedBaseHpp - prod.costPrice) >= 0.5
                                val lineSubtotal = qtyVal * costVal

                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(if (qtyVal > 0) NeonGreenDim else SurfaceGlassBright)
                                        .border(
                                            1.dp,
                                            if (qtyVal > 0) NeonGreenBorder else BorderGlass,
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
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Text(
                                                    text = prod.name,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = TextPrimary,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f, fill = false)
                                                )
                                                if (prod.isBkl) {
                                                    StatusChip(text = "BKL", color = InfoBlue, bgColor = InfoBlueBg)
                                                }
                                            }
                                            Text(
                                                text = "${prod.sku.ifBlank { "-" }} • Stok saat ini: ${prod.stock} ${prod.unit}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = TextSecondary
                                            )
                                        }
                                        if (qtyVal > 0) {
                                            StatusChip(
                                                text = "+$baseQtyAdded ${prod.unit}",
                                                color = NeonGreen,
                                                bgColor = NeonGreenDim
                                            )
                                        }
                                    }

                                    if (unitOptions.size > 1) {
                                        Spacer(Modifier.height(8.dp))
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .horizontalScroll(rememberScrollState())
                                        ) {
                                            unitOptions.forEach { opt ->
                                                val isUnitSelected = chosenUnit.unitName.equals(opt.unitName, ignoreCase = true)
                                                val chipText = if (opt.conversionFactor > 1) {
                                                    "${opt.unitName} (${opt.conversionFactor} ${prod.unit})"
                                                } else {
                                                    opt.unitName
                                                }
                                                Box(
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(8.dp))
                                                        .background(if (isUnitSelected) NeonGreenDim else SurfaceGlass)
                                                        .border(
                                                            1.dp,
                                                            if (isUnitSelected) NeonGreen else BorderGlass,
                                                            RoundedCornerShape(8.dp)
                                                        )
                                                        .clickable {
                                                            selectedUnitByProductId[prod.id] = opt
                                                            val nextDefaultCost = (prod.costPrice * opt.conversionFactor.coerceAtLeast(1)).roundToLong().toString()
                                                            costByProductId[prod.id] = nextDefaultCost
                                                        }
                                                        .padding(horizontal = 10.dp, vertical = 5.dp)
                                                ) {
                                                    Text(
                                                        text = chipText,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = if (isUnitSelected) NeonGreen else TextSecondary,
                                                        fontWeight = if (isUnitSelected) FontWeight.Bold else FontWeight.Medium
                                                    )
                                                }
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
                                                qtyByProductId[prod.id] = raw.filter { it.isDigit() }
                                            },
                                            label = "Qty (${chosenUnit.unitName})",
                                            placeholder = "0",
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                            modifier = Modifier.weight(0.85f),
                                            testTag = "invoice_qty_${prod.id}"
                                        )
                                        KasirTextField(
                                            value = costStr,
                                            onValueChange = { raw ->
                                                costByProductId[prod.id] = raw.filter { it.isDigit() }
                                            },
                                            label = "Harga Beli/${chosenUnit.unitName}",
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                            modifier = Modifier.weight(1.15f),
                                            testTag = "invoice_hpp_${prod.id}"
                                        )
                                    }

                                    if (qtyVal > 0) {
                                        Spacer(Modifier.height(6.dp))
                                        Row(
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(
                                                text = if (hppChanged) {
                                                    "HPP/${prod.unit}: ${FormatUtils.formatRupiah(prod.costPrice)} → ${FormatUtils.formatRupiah(resolvedBaseHpp)}"
                                                } else {
                                                    "Stok jadi: ${prod.stock + baseQtyAdded} ${prod.unit}"
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (hppChanged) WarningAmber else TextSecondary
                                            )
                                            Text(
                                                text = FormatUtils.formatRupiah(lineSubtotal),
                                                style = MaterialTheme.typography.labelMedium,
                                                fontFamily = JetBrainsMono,
                                                color = NeonGreen,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        item {
                            Text(
                                text = "3. Metode & Status Pembayaran Faktur",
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
                                    label = "Lunas (Tunai)",
                                    selected = !isTempoPayment,
                                    onClick = { isTempoPayment = false }
                                )
                                CategoryChip(
                                    label = "Tempo / Hutang",
                                    selected = isTempoPayment,
                                    onClick = { isTempoPayment = true }
                                )
                            }

                            if (isTempoPayment) {
                                Spacer(Modifier.height(8.dp))
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    KasirTextField(
                                        value = dpAmountText,
                                        onValueChange = { raw -> dpAmountText = raw.filter { it.isDigit() } },
                                        label = "DP / Uang Muka (Rp)",
                                        placeholder = "0",
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        modifier = Modifier.weight(1.2f),
                                        testTag = "invoice_dp_input"
                                    )
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(56.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(SurfaceGlassBright)
                                            .border(1.dp, BorderGlassStrong, RoundedCornerShape(14.dp))
                                            .clickable { showDueDatePicker = true }
                                            .padding(horizontal = 12.dp),
                                        contentAlignment = Alignment.CenterStart
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(Icons.Rounded.DateRange, contentDescription = null, tint = WarningAmber, modifier = Modifier.size(18.dp))
                                            Column {
                                                Text("Jatuh Tempo", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                                Text(
                                                    text = FormatUtils.apiDateToDisplay(dueDate),
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontFamily = JetBrainsMono,
                                                    color = TextPrimary
                                                )
                                            }
                                        }
                                    }
                                }
                                if (totalAmount > 0.0) {
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = "Sisa Hutang Faktur: ${FormatUtils.formatRupiah(remainingDebtPreview)}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontFamily = JetBrainsMono,
                                        color = WarningAmber,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            Spacer(Modifier.height(8.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(SurfaceGlassBright)
                                    .border(1.dp, BorderGlass, RoundedCornerShape(12.dp))
                                    .clickable { recordAsExpense = !recordAsExpense }
                                    .padding(horizontal = 8.dp, vertical = 6.dp)
                                    .testTag("invoice_record_expense_checkbox")
                            ) {
                                Checkbox(
                                    checked = recordAsExpense,
                                    onCheckedChange = { recordAsExpense = it },
                                    colors = CheckboxDefaults.colors(checkedColor = NeonGreen)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (isTempoPayment) {
                                            "Catat pembayaran DP ke Arus Kas Modal Stok"
                                        } else {
                                            "Catat total faktur ke Arus Kas Modal Stok"
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextPrimary,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = if (isTempoPayment) {
                                            "Jika DP > 0, hanya nominal DP yang dicatat ke arus kas (tidak mengurangi Laba Bersih toko)."
                                        } else {
                                            "Tercatat di kategori Pembelian Stok sebagai arus kas modal (tidak mengurangi Laba Bersih toko)."
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextSecondary
                                    )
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
                            .border(1.dp, NeonGreenBorder, RoundedCornerShape(12.dp))
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Column {
                            Text(
                                text = "$totalSelectedSku SKU • +$totalQty unit dasar",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                            Text(
                                text = if (isTempoPayment && remainingDebtPreview > 0.01) {
                                    "Total Faktur (Hutang ${FormatUtils.formatRupiah(remainingDebtPreview)})"
                                } else {
                                    "Total Faktur (Lunas)"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = TextPrimary
                            )
                        }
                        Text(
                            text = FormatUtils.formatRupiah(totalAmount),
                            style = MaterialTheme.typography.titleMedium,
                            fontFamily = JetBrainsMono,
                            color = NeonGreen,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Spacer(Modifier.height(10.dp))

                    NeonPrimaryButton(
                        text = "Simpan Faktur & Tambah Stok",
                        icon = Icons.Rounded.ReceiptLong,
                        isLoading = isSubmitting,
                        enabled = !isSubmitting &&
                            selectedSupplier != null &&
                            selectedSupplier.isActive &&
                            invoiceNumber.isNotBlank() &&
                            totalSelectedSku > 0,
                        onClick = {
                            onSubmitInvoice(
                                selectedSupplierId,
                                invoiceNumber,
                                invoiceDate,
                                notes,
                                parsedLines,
                                recordAsExpense,
                                effectivePaymentStatus,
                                dpAmount,
                                if (isTempoPayment && remainingDebtPreview > 0.01) dueDate else ""
                            )
                        },
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "submit_supplier_invoice_button"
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
                        invoiceDate = FormatUtils.millisToApiDate(millis)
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

    if (showDueDatePicker) {
        val duePickerState = rememberDatePickerState()
        DatePickerDialog(
            onDismissRequest = { showDueDatePicker = false },
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false
            ),
            modifier = Modifier
                .safeSystemBarsWithImePadding()
                .padding(16.dp),
            confirmButton = {
                TextButton(onClick = {
                    duePickerState.selectedDateMillis?.let { millis ->
                        dueDate = FormatUtils.millisToApiDate(millis)
                    }
                    showDueDatePicker = false
                }) {
                    Text("Pilih", color = NeonGreen)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDueDatePicker = false }) {
                    Text("Batal", color = TextSecondary)
                }
            }
        ) {
            DatePicker(state = duePickerState)
        }
    }
}

@Composable
fun SupplierInvoiceDetailModal(
    invoice: SupplierInvoice,
    supplier: Supplier? = null,
    debtPayments: List<SupplierDebtPayment> = emptyList(),
    storeSettings: StoreSettings = StoreSettings(),
    bluetoothConfig: BluetoothPrinterConfig = BluetoothPrinterConfig(),
    isOwner: Boolean = true,
    isPrintingBluetooth: Boolean = false,
    onPrintBluetooth: () -> Unit = {},
    onOpenBluetoothSettings: () -> Unit = {},
    onOpenPayDebt: (SupplierInvoice) -> Unit = {},
    onOpenReturn: () -> Unit = {},
    onSharedToast: (String, Boolean) -> Unit = { _, _ -> },
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val invoicePayments = remember(debtPayments, invoice.id) {
        debtPayments.filter { it.invoiceId == invoice.id }
    }

    KasirModalDialog(
        title = "Detail Faktur Pembelian",
        subtitle = "${invoice.invoiceNumber} • ${invoice.id}",
        onDismiss = onDismiss
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Supplier", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                Text(
                    text = invoice.supplierName.ifBlank { invoice.supplierId },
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
                Text("Tanggal Faktur", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                Text(
                    text = FormatUtils.apiDateToDisplay(invoice.invoiceDate.ifBlank { invoice.createdAt }),
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = JetBrainsMono,
                    color = TextPrimary
                )
            }
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Status Pembayaran", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                SupplierInvoiceStatusBadge(invoice = invoice)
            }
            if (invoice.dueDate.isNotBlank()) {
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Jatuh Tempo", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    Text(
                        text = FormatUtils.apiDateToDisplay(invoice.dueDate),
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = JetBrainsMono,
                        color = if (invoice.isOverdue(FormatUtils.todayApiDate())) DangerRed else TextPrimary
                    )
                }
            }
            if (invoice.branchName.isNotBlank() || invoice.isBklInvoice) {
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Cabang / Tipe", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (invoice.branchName.isNotBlank()) {
                            Text(
                                text = invoice.branchName,
                                style = MaterialTheme.typography.bodySmall,
                                color = TextPrimary,
                                fontWeight = FontWeight.Medium
                            )
                        }
                        if (invoice.isBklInvoice) {
                            StatusChip(text = "BKL", color = InfoBlue, bgColor = InfoBlueBg)
                        }
                    }
                }
            }
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Diinput Oleh", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                Text(
                    text = invoice.createdBy.ifBlank { "-" },
                    style = MaterialTheme.typography.bodySmall,
                    color = TextPrimary
                )
            }
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Arus Kas", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                if (invoice.recordAsExpense) {
                    StatusChip(
                        text = "Tercatat (${invoice.expenseId})",
                        color = InfoBlue,
                        bgColor = InfoBlueBg
                    )
                } else {
                    Text(
                        text = "Arsip Pembelian Saja",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                }
            }
            if (invoice.notes.isNotBlank()) {
                Text(
                    text = "Catatan: ${invoice.notes}",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }

            HorizontalDivider(color = BorderGlass, modifier = Modifier.padding(vertical = 4.dp))

            Text(
                text = "Rincian Barang (${invoice.items.size} SKU • +${invoice.totalQty} unit)",
                style = MaterialTheme.typography.labelLarge,
                color = TextPrimary,
                fontWeight = FontWeight.Bold
            )

            invoice.items.forEach { item ->
                val hppChanged = kotlin.math.abs(item.costPrice - item.previousCostPrice) >= 0.5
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
                            Text(
                                text = "${item.sku.ifBlank { "-" }} • +${item.qty} ${item.unit} x ${FormatUtils.formatRupiah(item.costPrice)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                            if (item.resolvedConversionFactor > 1) {
                                Text(
                                    text = "Konversi stok: +${item.resolvedBaseQty} satuan dasar",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = InfoBlue
                                )
                            }
                        }
                        Text(
                            text = FormatUtils.formatRupiah(item.subtotal),
                            style = MaterialTheme.typography.labelLarge,
                            fontFamily = JetBrainsMono,
                            color = NeonGreen,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    if (hppChanged) {
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = "HPP berubah: ${FormatUtils.formatRupiah(item.previousCostPrice)} -> ${FormatUtils.formatRupiah(item.costPrice)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = WarningAmber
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
                    text = "TOTAL FAKTUR",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = FormatUtils.formatRupiah(invoice.totalAmount),
                    style = MaterialTheme.typography.titleLarge,
                    fontFamily = JetBrainsMono,
                    color = NeonGreen,
                    fontWeight = FontWeight.Bold
                )
            }

            if (!invoice.isPaid || invoice.paidAmount > 0.01) {
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Sudah Dibayar / Potong Retur", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    Text(
                        text = FormatUtils.formatRupiah(invoice.paidAmount),
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = JetBrainsMono,
                        color = NeonGreen
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Sisa Hutang Faktur", style = MaterialTheme.typography.bodyMedium, color = TextPrimary, fontWeight = FontWeight.SemiBold)
                    Text(
                        text = FormatUtils.formatRupiah(invoice.remainingDebt),
                        style = MaterialTheme.typography.bodyMedium,
                        fontFamily = JetBrainsMono,
                        color = if (invoice.isPaid) NeonGreen else WarningAmber,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            if (!invoice.isPaid) {
                Spacer(Modifier.height(4.dp))
                if (isOwner) {
                    NeonPrimaryButton(
                        text = "Bayar / Cicil Hutang (${FormatUtils.formatRupiah(invoice.remainingDebt)})",
                        icon = Icons.Rounded.Payments,
                        onClick = { onOpenPayDebt(invoice) },
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "invoice_open_pay_debt_button"
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(WarningAmberBg)
                            .border(1.dp, WarningAmber.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = "Pelunasan hutang supplier dikelola terpusat oleh Owner.",
                            style = MaterialTheme.typography.labelSmall,
                            color = WarningAmber
                        )
                    }
                }
            }

            if (invoicePayments.isNotEmpty()) {
                HorizontalDivider(color = BorderGlass, modifier = Modifier.padding(vertical = 4.dp))
                Text(
                    text = "Riwayat Cicilan / Pelunasan (${invoicePayments.size})",
                    style = MaterialTheme.typography.labelLarge,
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold
                )
                invoicePayments.forEach { pay ->
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(SurfaceGlassBright)
                            .border(1.dp, BorderGlass, RoundedCornerShape(10.dp))
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${pay.paymentNumber} • ${pay.paymentMethod}",
                                style = MaterialTheme.typography.labelMedium,
                                color = TextPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = buildString {
                                    append(FormatUtils.apiDateToDisplay(pay.paymentDate))
                                    if (pay.notes.isNotBlank()) append(" • ${pay.notes}")
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                        }
                        Text(
                            text = FormatUtils.formatRupiah(pay.amount),
                            style = MaterialTheme.typography.labelLarge,
                            fontFamily = JetBrainsMono,
                            color = NeonGreen,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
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
                        val shared = ReceiptPrinter.shareSupplierInvoice(
                            context = context,
                            invoice = invoice,
                            settings = storeSettings,
                            supplier = supplier
                        )
                        onSharedToast(
                            if (shared) "Bukti faktur siap dibagikan."
                            else "Gagal membuat gambar bukti faktur.",
                            shared
                        )
                    },
                    modifier = Modifier.weight(1f),
                    testTag = "share_supplier_invoice_button"
                )
                NeonPrimaryButton(
                    text = if (isPrintingBluetooth) "Mencetak..." else "Cetak Termal",
                    icon = Icons.Rounded.Print,
                    isLoading = isPrintingBluetooth,
                    onClick = {
                        if (bluetoothConfig.isConnected) {
                            onPrintBluetooth()
                        } else {
                            ReceiptPrinter.printThermalSupplierInvoice(
                                context = context,
                                invoice = invoice,
                                settings = storeSettings,
                                supplier = supplier
                            )
                        }
                    },
                    modifier = Modifier.weight(1f),
                    testTag = "print_thermal_supplier_invoice_button"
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
                        val shared = ReceiptPrinter.shareA4SupplierInvoicePdf(
                            context = context,
                            invoice = invoice,
                            settings = storeSettings,
                            supplier = supplier
                        )
                        onSharedToast(
                            if (shared) "PDF A4 faktur siap dibagikan."
                            else "Gagal membuat file PDF A4 faktur.",
                            shared
                        )
                    },
                    modifier = Modifier.weight(1f),
                    testTag = "share_a4_pdf_supplier_invoice_button"
                )
                GlassSecondaryButton(
                    text = "Cetak A4",
                    icon = Icons.Rounded.Print,
                    contentColor = NeonGreen,
                    borderColor = NeonGreenBorder,
                    onClick = {
                        ReceiptPrinter.printA4SupplierInvoice(
                            context = context,
                            invoice = invoice,
                            settings = storeSettings,
                            supplier = supplier
                        )
                    },
                    modifier = Modifier.weight(1f),
                    testTag = "print_a4_supplier_invoice_button"
                )
            }

            GlassSecondaryButton(
                text = "Retur Barang dari Faktur Ini",
                icon = Icons.AutoMirrored.Rounded.AssignmentReturn,
                contentColor = WarningAmber,
                borderColor = WarningAmber.copy(alpha = 0.55f),
                onClick = onOpenReturn,
                modifier = Modifier.fillMaxWidth(),
                testTag = "invoice_open_return_button"
            )
        }
    }
}
