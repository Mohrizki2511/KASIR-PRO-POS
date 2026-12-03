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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.Warning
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.EodPreviewSummary
import com.example.data.model.SafeDrop
import com.example.data.model.SodPrecheckSummary
import com.example.data.model.StoreDay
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
import com.example.ui.theme.OnNeonGreen
import com.example.ui.theme.SurfaceGlassBright
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningAmberBg
import com.example.util.FormatUtils
import kotlin.math.abs
import kotlin.math.roundToLong

@Composable
fun StartOfDayModal(
    branchName: String,
    isOnline: Boolean,
    precheck: SodPrecheckSummary?,
    isLoading: Boolean,
    isSubmitting: Boolean,
    onConfirmSod: (
        openingSafeCash: Double,
        deviceChecked: Boolean,
        stockValidated: Boolean,
        overrideReason: String,
        briefingNotes: String
    ) -> Unit,
    onDismiss: () -> Unit
) {
    var openingCashText by remember { mutableStateOf("0") }
    var initializedCash by remember { mutableStateOf(false) }
    var deviceChecked by remember { mutableStateOf(false) }
    var stockValidated by remember { mutableStateOf(false) }
    var overrideReason by remember { mutableStateOf("") }
    var briefingNotes by remember { mutableStateOf("") }

    LaunchedEffect(precheck?.suggestedOpeningSafeCash) {
        if (precheck != null && !initializedCash) {
            val suggested = precheck.suggestedOpeningSafeCash.roundToLong().coerceAtLeast(0L)
            openingCashText = suggested.toString()
            initializedCash = true
        }
    }

    KasirModalDialog(
        title = "Start of Day (SOD)",
        subtitle = "Buka hari operasional cabang $branchName",
        onDismiss = onDismiss
    ) {
        if (isLoading && precheck == null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 24.dp)
            ) {
                CircularProgressIndicator(color = NeonGreen, modifier = Modifier.size(24.dp))
                Spacer(Modifier.width(12.dp))
                Text("Memeriksa kesiapan hari operasional...", color = TextSecondary)
            }
            return@KasirModalDialog
        }

        val resolved = precheck ?: return@KasirModalDialog
        val openingCash = openingCashText.trim().toDoubleOrNull() ?: 0.0
        val needsOverride = resolved.hasUnclosedPreviousDay
        val canSubmit = deviceChecked &&
            stockValidated &&
            (!needsOverride || overrideReason.isNotBlank()) &&
            !isSubmitting

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            StatusChip(
                text = "Bisnis: ${FormatUtils.apiDateToDisplay(resolved.targetBusinessDate)}",
                color = NeonGreen,
                bgColor = NeonGreenDim
            )
            StatusChip(
                text = if (isOnline) "ONLINE" else "OFFLINE CACHE",
                color = if (isOnline) InfoBlue else WarningAmber,
                bgColor = if (isOnline) InfoBlueBg else WarningAmberBg
            )
        }

        Spacer(Modifier.height(10.dp))

        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "Pra-Cek Stok & Kesiapan Cabang",
                style = MaterialTheme.typography.titleSmall,
                color = TextPrimary
            )
            Spacer(Modifier.height(6.dp))
            StoreDayMetricRow("SKU Aktif Cabang", "${resolved.activeSkuCount} item")
            StoreDayMetricRow(
                label = "Stok Menipis",
                value = "${resolved.lowStockSkuCount} item",
                valueColor = if (resolved.lowStockSkuCount > 0) WarningAmber else NeonGreen
            )
            StoreDayMetricRow("Dalam Perjalanan", "${resolved.inTransitSkuCount} item")
        }

        if (needsOverride) {
            Spacer(Modifier.height(10.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(WarningAmberBg)
                    .border(1.dp, WarningAmber.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                    .padding(12.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Warning,
                            contentDescription = "Peringatan hari sebelumnya belum EOD",
                            tint = WarningAmber,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Hari sebelumnya (${FormatUtils.apiDateToDisplay(resolved.previousOpenStoreDay?.businessDate.orEmpty())}) belum di-EOD!",
                            style = MaterialTheme.typography.labelLarge,
                            color = WarningAmber
                        )
                    }
                    Text(
                        text = "Disarankan menyelesaikan EOD hari sebelumnya terlebih dahulu, atau isi alasan pengecualian untuk tetap membuka hari baru.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextPrimary
                    )
                    KasirTextField(
                        value = overrideReason,
                        onValueChange = { overrideReason = it.take(250) },
                        label = "Alasan Buka Hari Tanpa EOD Sebelumnya *",
                        placeholder = "Contoh: Lanjut operasional sambil menunggu rekonsiliasi kemarin",
                        singleLine = false,
                        maxLines = 2,
                        testTag = "sod_override_reason_input"
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        KasirTextField(
            value = openingCashText,
            onValueChange = { raw -> openingCashText = raw.filter { it.isDigit() } },
            label = "Saldo Brankas / Modal Awal Toko (Rp)",
            placeholder = "0",
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            testTag = "sod_opening_cash_input"
        )
        Text(
            text = "Terbaca: ${FormatUtils.formatRupiah(openingCash)}",
            style = MaterialTheme.typography.labelSmall,
            fontFamily = JetBrainsMono,
            color = NeonGreen,
            modifier = Modifier.padding(top = 4.dp)
        )

        Spacer(Modifier.height(10.dp))

        SodChecklistToggleRow(
            title = "Perangkat kasir, EDC/QRIS & printer siap digunakan",
            checked = deviceChecked,
            onCheckedChange = { deviceChecked = it },
            testTag = "sod_device_check_toggle"
        )
        Spacer(Modifier.height(6.dp))
        SodChecklistToggleRow(
            title = "Cek fisik stok awal & rak display sudah divalidasi",
            checked = stockValidated,
            onCheckedChange = { stockValidated = it },
            testTag = "sod_stock_check_toggle"
        )

        Spacer(Modifier.height(10.dp))

        KasirTextField(
            value = briefingNotes,
            onValueChange = { briefingNotes = it.take(300) },
            label = "Catatan Briefing Pagi (Opsional)",
            placeholder = "Target promo, info shift, atau catatan stok...",
            singleLine = false,
            maxLines = 2,
            testTag = "sod_briefing_notes_input"
        )

        Spacer(Modifier.height(14.dp))

        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            GlassSecondaryButton(
                text = "Batal",
                onClick = onDismiss,
                modifier = Modifier.weight(1f),
                testTag = "sod_cancel_button"
            )
            NeonPrimaryButton(
                text = "Buka Toko (SOD)",
                icon = Icons.Rounded.LockOpen,
                enabled = canSubmit,
                isLoading = isSubmitting,
                onClick = {
                    onConfirmSod(
                        openingCash,
                        deviceChecked,
                        stockValidated,
                        overrideReason.trim(),
                        briefingNotes.trim()
                    )
                },
                modifier = Modifier.weight(1.4f),
                testTag = "sod_confirm_button"
            )
        }
    }
}

@Composable
private fun SodChecklistToggleRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (checked) NeonGreenDim else SurfaceGlassBright.copy(alpha = 0.65f))
            .border(
                1.dp,
                if (checked) NeonGreenBorder else BorderGlass,
                RoundedCornerShape(12.dp)
            )
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .testTag(testTag)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodySmall,
            color = if (checked) TextPrimary else TextSecondary,
            fontWeight = if (checked) FontWeight.SemiBold else FontWeight.Normal,
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = OnNeonGreen,
                checkedTrackColor = NeonGreen
            )
        )
    }
}

@Composable
fun SafeDropModal(
    activeStoreDay: StoreDay?,
    safeDrops: List<SafeDrop>,
    isSubmitting: Boolean,
    onSubmitSafeDrop: (type: String, amount: Double, referenceNo: String, notes: String) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedType by remember { mutableStateOf("SAFE_DROP") }
    var amountText by remember { mutableStateOf("") }
    var referenceNo by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }

    val amount = amountText.trim().toDoubleOrNull() ?: 0.0
    val todayDrops = remember(safeDrops, activeStoreDay?.businessDate) {
        val targetDate = activeStoreDay?.businessDate.orEmpty()
        if (targetDate.isBlank()) safeDrops else safeDrops.filter { it.businessDate == targetDate }
    }

    KasirModalDialog(
        title = "Safe Drop & Setoran Bank",
        subtitle = if (activeStoreDay != null) {
            "Hari bisnis ${FormatUtils.apiDateToDisplay(activeStoreDay.businessDate)} • ${activeStoreDay.branchName}"
        } else {
            "Catat pemindahan uang tunai dari kasir ke brankas/bank"
        },
        onDismiss = onDismiss
    ) {
        if (activeStoreDay == null || !activeStoreDay.isOpenForBusiness) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(WarningAmberBg)
                    .border(1.dp, WarningAmber.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                    .padding(12.dp)
            ) {
                Text(
                    text = "Toko belum dibuka (SOD) atau hari bisnis sudah dikunci. Safe Drop hanya dapat dicatat pada hari bisnis yang masih OPEN.",
                    style = MaterialTheme.typography.bodySmall,
                    color = WarningAmber
                )
            }
            Spacer(Modifier.height(12.dp))
            GlassSecondaryButton(
                text = "Tutup",
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth()
            )
            return@KasirModalDialog
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            SafeDropTypeChoice(
                label = "Brankas (Safe Drop)",
                icon = Icons.Rounded.Savings,
                selected = selectedType == "SAFE_DROP",
                onClick = { selectedType = "SAFE_DROP" },
                modifier = Modifier
                    .weight(1f)
                    .testTag("safedrop_type_safe")
            )
            SafeDropTypeChoice(
                label = "Setor ke Bank",
                icon = Icons.Rounded.AccountBalance,
                selected = selectedType == "BANK_DEPOSIT",
                onClick = { selectedType = "BANK_DEPOSIT" },
                modifier = Modifier
                    .weight(1f)
                    .testTag("safedrop_type_bank")
            )
        }

        Spacer(Modifier.height(10.dp))

        KasirTextField(
            value = amountText,
            onValueChange = { raw -> amountText = raw.filter { it.isDigit() } },
            label = "Nominal Setoran (Rp) *",
            placeholder = "0",
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            testTag = "safedrop_amount_input"
        )
        Text(
            text = "Nominal: ${FormatUtils.formatRupiah(amount)}",
            style = MaterialTheme.typography.labelSmall,
            fontFamily = JetBrainsMono,
            color = NeonGreen,
            modifier = Modifier.padding(top = 4.dp)
        )

        Spacer(Modifier.height(8.dp))

        KasirTextField(
            value = referenceNo,
            onValueChange = { referenceNo = it.take(80) },
            label = "No. Slip / Referensi (Opsional)",
            placeholder = "Contoh: SLIP-BCA-001 / Amplop #2",
            testTag = "safedrop_ref_input"
        )

        Spacer(Modifier.height(8.dp))

        KasirTextField(
            value = notes,
            onValueChange = { notes = it.take(200) },
            label = "Catatan (Opsional)",
            placeholder = "Keterangan setoran...",
            testTag = "safedrop_notes_input"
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
                text = "Catat Setoran",
                enabled = amount > 0.0 && !isSubmitting,
                isLoading = isSubmitting,
                onClick = {
                    onSubmitSafeDrop(
                        selectedType,
                        amount,
                        referenceNo.trim(),
                        notes.trim()
                    )
                },
                modifier = Modifier.weight(1.3f),
                testTag = "safedrop_submit_button"
            )
        }

        if (todayDrops.isNotEmpty()) {
            HorizontalDivider(color = BorderGlass, modifier = Modifier.padding(vertical = 12.dp))
            Text(
                text = "Riwayat Setoran Hari Ini (${todayDrops.size})",
                style = MaterialTheme.typography.titleSmall,
                color = TextPrimary
            )
            Spacer(Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                todayDrops.forEach { drop ->
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (drop.type == "BANK_DEPOSIT") "Setoran Bank" else "Safe Drop Brankas",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = TextPrimary
                                )
                                Text(
                                    text = buildString {
                                        append(FormatUtils.formatDateTimeDisplay(drop.createdAt))
                                        if (drop.referenceNo.isNotBlank()) append(" • Ref: ${drop.referenceNo}")
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (drop.notes.isNotBlank()) {
                                    Text(
                                        text = drop.notes,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextMuted
                                    )
                                }
                            }
                            Spacer(Modifier.width(8.dp))
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = FormatUtils.formatRupiah(drop.amount),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontFamily = JetBrainsMono,
                                    color = NeonGreen,
                                    fontWeight = FontWeight.Bold
                                )
                                if (drop.isPendingSync) {
                                    StatusChip(
                                        text = "PENDING",
                                        color = WarningAmber,
                                        bgColor = WarningAmberBg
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
private fun SafeDropTypeChoice(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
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
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (selected) NeonGreen else TextSecondary,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(6.dp))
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
fun EndOfDayModal(
    branchName: String,
    preview: EodPreviewSummary?,
    isLoading: Boolean,
    isSubmitting: Boolean,
    onConfirmEod: (
        storeDayId: String,
        actualCash: Double,
        actualQris: Double,
        actualTransfer: Double,
        actualDebit: Double,
        varianceReason: String,
        varianceApproved: Boolean,
        notes: String,
        generateAutoPo: Boolean
    ) -> Unit,
    onDismiss: () -> Unit
) {
    var initializedFields by remember { mutableStateOf(false) }
    var actualCashText by remember { mutableStateOf("") }
    var actualQrisText by remember { mutableStateOf("") }
    var actualTransferText by remember { mutableStateOf("") }
    var actualDebitText by remember { mutableStateOf("") }
    var varianceReason by remember { mutableStateOf("") }
    var varianceApproved by remember { mutableStateOf(false) }
    var notes by remember { mutableStateOf("") }
    var generateAutoPo by remember(preview?.storeDay?.id) { mutableStateOf(true) }

    LaunchedEffect(preview?.storeDay?.id, preview?.expectedCash) {
        if (preview != null && !initializedFields) {
            actualCashText = preview.expectedCash.roundToLong().coerceAtLeast(0L).toString()
            actualQrisText = preview.qrisSales.roundToLong().coerceAtLeast(0L).toString()
            actualTransferText = preview.transferSales.roundToLong().coerceAtLeast(0L).toString()
            actualDebitText = preview.debitSales.roundToLong().coerceAtLeast(0L).toString()
            initializedFields = true
        }
    }

    KasirModalDialog(
        title = "End of Day (EOD)",
        subtitle = "Tutup hari bisnis & kunci transaksi cabang $branchName",
        onDismiss = onDismiss
    ) {
        if (isLoading && preview == null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 24.dp)
            ) {
                CircularProgressIndicator(color = NeonGreen, modifier = Modifier.size(24.dp))
                Spacer(Modifier.width(12.dp))
                Text("Menghitung rekap harian EOD...", color = TextSecondary)
            }
            return@KasirModalDialog
        }

        val resolved = preview ?: return@KasirModalDialog
        val actualCash = actualCashText.trim().toDoubleOrNull() ?: 0.0
        val actualQris = actualQrisText.trim().toDoubleOrNull() ?: 0.0
        val actualTransfer = actualTransferText.trim().toDoubleOrNull() ?: 0.0
        val actualDebit = actualDebitText.trim().toDoubleOrNull() ?: 0.0

        val cashVariance = actualCash - resolved.expectedCash
        val tolerance = resolved.cashToleranceAmount.coerceAtLeast(0.0)
        val withinTolerance = abs(cashVariance) <= tolerance

        val nonCashVariance = (actualQris - resolved.qrisSales) +
            (actualTransfer - resolved.transferSales) +
            (actualDebit - resolved.debitSales)

        val canSubmit = resolved.canCloseEod &&
            actualCashText.isNotBlank() &&
            (withinTolerance || (varianceReason.isNotBlank() && varianceApproved)) &&
            !isSubmitting

        StatusChip(
            text = "Tanggal Bisnis: ${FormatUtils.apiDateToDisplay(resolved.storeDay.businessDate)}",
            color = InfoBlue,
            bgColor = InfoBlueBg
        )

        if (!resolved.canCloseEod) {
            Spacer(Modifier.height(10.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(DangerRedBg)
                    .border(1.dp, DangerRed.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
                    .padding(12.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Warning,
                            contentDescription = "Syarat EOD belum terpenuhi",
                            tint = DangerRed,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "EOD Belum Dapat Dijalankan",
                            style = MaterialTheme.typography.titleSmall,
                            color = DangerRed
                        )
                    }
                    if (resolved.openShiftCount > 0) {
                        val names = resolved.openShiftCashiers.joinToString(", ").ifBlank { "${resolved.openShiftCount} kasir" }
                        Text(
                            text = "• Masih ada ${resolved.openShiftCount} shift kasir OPEN ($names). Tutup semua shift terlebih dahulu.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextPrimary
                        )
                    }
                    if (resolved.holdBillCount > 0) {
                        Text(
                            text = "• Masih ada ${resolved.holdBillCount} pesanan ditunda (Hold Bill). Selesaikan atau batalkan sebelum EOD.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextPrimary
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        // Daily Sales Recap
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "Rekap Penjualan Otomatis",
                style = MaterialTheme.typography.titleSmall,
                color = TextPrimary
            )
            Spacer(Modifier.height(6.dp))
            StoreDayMetricRow("Total Transaksi", "${resolved.totalTxCount} nota (${resolved.totalShiftCount} shift)")
            if (resolved.voidTxCount > 0) {
                StoreDayMetricRow(
                    label = "Transaksi Void",
                    value = "${resolved.voidTxCount}x (-${FormatUtils.formatRupiah(resolved.voidTxAmount)})",
                    valueColor = WarningAmber
                )
            }
            StoreDayMetricRow("Penjualan Kotor", FormatUtils.formatRupiah(resolved.grossSales))
            val discountAll = resolved.totalDiscount + resolved.totalRedeemDiscount
            if (discountAll > 0.0) {
                StoreDayMetricRow("Diskon + Redeem Poin", "-${FormatUtils.formatRupiah(discountAll)}")
            }
            if (resolved.totalTax > 0.0) {
                StoreDayMetricRow("Pajak / PPN", FormatUtils.formatRupiah(resolved.totalTax))
            }
            StoreDayMetricRow("Omzet Bersih (Net Sales)", FormatUtils.formatRupiah(resolved.netSales), valueColor = NeonGreen, bold = true)
            StoreDayMetricRow("Total HPP", FormatUtils.formatRupiah(resolved.totalCost))
            StoreDayMetricRow("Laba Kotor", FormatUtils.formatRupiah(resolved.grossProfit), valueColor = InfoBlue, bold = true)
            HorizontalDivider(color = BorderGlass, modifier = Modifier.padding(vertical = 6.dp))
            StoreDayMetricRow("Tunai", FormatUtils.formatRupiah(resolved.cashSales))
            StoreDayMetricRow("QRIS", FormatUtils.formatRupiah(resolved.qrisSales))
            StoreDayMetricRow("Transfer", FormatUtils.formatRupiah(resolved.transferSales))
            StoreDayMetricRow("Debit", FormatUtils.formatRupiah(resolved.debitSales))
            StoreDayMetricRow("Mutasi Stok Hari Ini", "${resolved.stockMutationCount} aktivitas")
        }

        Spacer(Modifier.height(10.dp))

        // Cash Reconciliation
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "Rekonsiliasi Kas & Brankas",
                style = MaterialTheme.typography.titleSmall,
                color = TextPrimary
            )
            Spacer(Modifier.height(6.dp))
            StoreDayMetricRow("Modal Brankas Awal (SOD)", FormatUtils.formatRupiah(resolved.storeDay.openingSafeCash))
            StoreDayMetricRow("Modal Awal Shift", FormatUtils.formatRupiah(resolved.totalShiftOpeningCash))
            StoreDayMetricRow("Penjualan Tunai", "+${FormatUtils.formatRupiah(resolved.cashSales)}")
            StoreDayMetricRow(
                label = "Safe Drop / Setor Bank (${resolved.safeDropsCount}x)",
                value = "-${FormatUtils.formatRupiah(resolved.safeDropsTotal)}"
            )
            StoreDayMetricRow("Pengeluaran / OPEX Kas", "-${FormatUtils.formatRupiah(resolved.cashExpensesTotal)}")
            HorizontalDivider(color = BorderGlass, modifier = Modifier.padding(vertical = 6.dp))
            StoreDayMetricRow("Kas Sistem (Expected)", FormatUtils.formatRupiah(resolved.expectedCash), valueColor = NeonGreen, bold = true)

            Spacer(Modifier.height(8.dp))
            KasirTextField(
                value = actualCashText,
                onValueChange = { raw -> actualCashText = raw.filter { it.isDigit() } },
                label = "Hitung Uang Fisik Aktual (Rp) *",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                testTag = "eod_actual_cash_input"
            )
            Spacer(Modifier.height(8.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                StatusChip(
                    text = "Selisih: ${FormatUtils.formatRupiah(cashVariance)}",
                    color = if (withinTolerance) NeonGreen else DangerRed,
                    bgColor = if (withinTolerance) NeonGreenDim else DangerRedBg
                )
                Text(
                    text = "Toleransi: ${FormatUtils.formatRupiah(tolerance)}",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = JetBrainsMono,
                    color = TextSecondary
                )
            }

            if (!withinTolerance) {
                Spacer(Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(DangerRedBg)
                        .border(1.dp, DangerRed.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                        .padding(10.dp)
                ) {
                    Text(
                        text = "Selisih kas (${FormatUtils.formatRupiah(cashVariance)}) melebihi batas toleransi cabang! Wajib isi alasan dan centang persetujuan kepala toko.",
                        style = MaterialTheme.typography.bodySmall,
                        color = DangerRed
                    )
                }
                Spacer(Modifier.height(8.dp))
                KasirTextField(
                    value = varianceReason,
                    onValueChange = { varianceReason = it.take(300) },
                    label = "Alasan Selisih Kas *",
                    placeholder = "Jelaskan penyebab selisih kas...",
                    singleLine = false,
                    maxLines = 2,
                    testTag = "eod_variance_reason_input"
                )
                Spacer(Modifier.height(8.dp))
                SodChecklistToggleRow(
                    title = "Saya menyetujui selisih kas di atas batas toleransi",
                    checked = varianceApproved,
                    onCheckedChange = { varianceApproved = it },
                    testTag = "eod_variance_approval_switch"
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        // Non-cash Settlement Reconciliation
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "Rekonsiliasi Settlement Non-Tunai",
                style = MaterialTheme.typography.titleSmall,
                color = TextPrimary
            )
            Spacer(Modifier.height(6.dp))
            KasirTextField(
                value = actualQrisText,
                onValueChange = { raw -> actualQrisText = raw.filter { it.isDigit() } },
                label = "Settlement Aktual QRIS (Sistem: ${FormatUtils.formatRupiah(resolved.qrisSales)})",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                testTag = "eod_qris_input"
            )
            Spacer(Modifier.height(8.dp))
            KasirTextField(
                value = actualTransferText,
                onValueChange = { raw -> actualTransferText = raw.filter { it.isDigit() } },
                label = "Settlement Aktual Transfer (Sistem: ${FormatUtils.formatRupiah(resolved.transferSales)})",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                testTag = "eod_transfer_input"
            )
            Spacer(Modifier.height(8.dp))
            KasirTextField(
                value = actualDebitText,
                onValueChange = { raw -> actualDebitText = raw.filter { it.isDigit() } },
                label = "Settlement Aktual EDC Debit (Sistem: ${FormatUtils.formatRupiah(resolved.debitSales)})",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                testTag = "eod_debit_input"
            )
            Spacer(Modifier.height(6.dp))
            StoreDayMetricRow(
                label = "Selisih Non-Tunai",
                value = FormatUtils.formatRupiah(nonCashVariance),
                valueColor = if (abs(nonCashVariance) <= 0.5) NeonGreen else WarningAmber
            )
        }

        Spacer(Modifier.height(10.dp))

        // Auto-PO Preview (PKM + Aturan Minor)
        val autoPo = resolved.autoPoPreview
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "PO Otomatis Saat EOD (PKM)",
                style = MaterialTheme.typography.titleSmall,
                color = TextPrimary
            )
            Spacer(Modifier.height(6.dp))
            if (autoPo == null || (autoPo.eligibleItems.isEmpty() && autoPo.skippedItems.isEmpty())) {
                Text(
                    text = "Semua stok cabang masih aman di atas PKM atau PKM belum dikonfigurasi.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            } else {
                StoreDayMetricRow(
                    label = "SKU Diusulkan PO",
                    value = "${autoPo.eligibleItems.size} SKU (${autoPo.totalOrderQty} unit)",
                    valueColor = NeonGreen,
                    bold = true
                )
                if (autoPo.dcItemCount > 0 || autoPo.bklItemCount > 0) {
                    StoreDayMetricRow(
                        label = "Pembagian Jalur PO",
                        value = "${autoPo.dcItemCount} DC • ${autoPo.bklItemCount} BKL Supplier",
                        valueColor = InfoBlue
                    )
                }
                StoreDayMetricRow(
                    label = "Estimasi Nilai PO",
                    value = FormatUtils.formatRupiah(autoPo.totalEstimatedAmount),
                    valueColor = InfoBlue,
                    bold = true
                )
                if (autoPo.skippedItems.isNotEmpty()) {
                    StoreDayMetricRow(
                        label = "Dilewati (< Batas Minor)",
                        value = "${autoPo.skippedItems.size} SKU",
                        valueColor = WarningAmber
                    )
                }
                if (autoPo.supplierMinNoteWarnings.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    autoPo.supplierMinNoteWarnings.forEach { warn ->
                        Text(
                            text = "• $warn",
                            style = MaterialTheme.typography.labelSmall,
                            color = WarningAmber
                        )
                    }
                }
                if (autoPo.eligibleItems.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    SodChecklistToggleRow(
                        title = "Buat & kirim PO Otomatis ke Owner saat tutup hari (EOD)",
                        checked = generateAutoPo,
                        onCheckedChange = { generateAutoPo = it },
                        testTag = "eod_auto_po_switch"
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        KasirTextField(
            value = notes,
            onValueChange = { notes = it.take(300) },
            label = "Catatan Tutup Toko (Opsional)",
            placeholder = "Catatan kendala EDC, stok, atau serah terima...",
            singleLine = false,
            maxLines = 2,
            testTag = "eod_notes_input"
        )

        Spacer(Modifier.height(14.dp))

        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            GlassSecondaryButton(
                text = "Batal",
                onClick = onDismiss,
                modifier = Modifier.weight(1f),
                testTag = "eod_cancel_button"
            )
            NeonPrimaryButton(
                text = "Tutup & Kunci Hari (EOD)",
                icon = Icons.Rounded.Lock,
                enabled = canSubmit,
                isLoading = isSubmitting,
                onClick = {
                    onConfirmEod(
                        resolved.storeDay.id,
                        actualCash,
                        actualQris,
                        actualTransfer,
                        actualDebit,
                        varianceReason.trim(),
                        varianceApproved,
                        notes.trim(),
                        generateAutoPo && (autoPo?.eligibleItems?.isNotEmpty() == true)
                    )
                },
                modifier = Modifier.weight(1.5f),
                testTag = "eod_confirm_button"
            )
        }
    }
}

@Composable
internal fun StoreDayMetricRow(
    label: String,
    value: String,
    valueColor: Color = TextPrimary,
    bold: Boolean = false
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary,
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontFamily = JetBrainsMono,
            color = valueColor,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium
        )
    }
}
