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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.PaymentMethod
import com.example.data.model.SupplierInvoice
import com.example.ui.components.GlassCard
import com.example.ui.components.KasirModalDialog
import com.example.ui.components.KasirTextField
import com.example.ui.components.NeonPrimaryButton
import com.example.ui.components.StatusChip
import com.example.ui.components.safeSystemBarsWithImePadding
import com.example.ui.theme.BorderGlass
import com.example.ui.theme.BorderGlassStrong
import com.example.ui.theme.DangerRed
import com.example.ui.theme.DangerRedBg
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
import kotlin.math.roundToLong

@Composable
fun SupplierInvoiceStatusBadge(
    invoice: SupplierInvoice,
    todayApiDate: String = FormatUtils.todayApiDate()
) {
    val (label, color, bg) = when {
        invoice.isPaid -> Triple("Lunas", NeonGreen, NeonGreenDim)
        invoice.isOverdue(todayApiDate) -> Triple("Jatuh Tempo", DangerRed, DangerRedBg)
        invoice.paidAmount > 0.01 -> Triple("Cicilan", WarningAmber, WarningAmberBg)
        else -> Triple("Tempo", WarningAmber, WarningAmberBg)
    }
    StatusChip(text = label, color = color, bgColor = bg)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PaySupplierDebtModal(
    invoice: SupplierInvoice,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (
        amount: Double,
        paymentDate: String,
        paymentMethod: String,
        notes: String,
        recordAsExpense: Boolean
    ) -> Unit
) {
    val remaining = invoice.remainingDebt.coerceAtLeast(0.0)
    var amountText by remember(invoice.id, remaining) {
        mutableStateOf(remaining.roundToLong().toString())
    }
    var paymentDate by remember { mutableStateOf(FormatUtils.todayApiDate()) }
    var selectedMethod by remember { mutableStateOf(PaymentMethod.TUNAI.code) }
    var notes by remember { mutableStateOf("") }
    var recordAsExpense by remember { mutableStateOf(true) }
    var showDatePicker by remember { mutableStateOf(false) }

    val parsedAmount = amountText.toDoubleOrNull() ?: 0.0
    val exceedsRemaining = parsedAmount > remaining + 0.5
    val afterBalance = (remaining - parsedAmount).coerceAtLeast(0.0)

    KasirModalDialog(
        title = "Bayar / Cicil Hutang Supplier",
        subtitle = "${invoice.invoiceNumber.ifBlank { invoice.id }} • ${invoice.supplierName}",
        onDismiss = onDismiss
    ) {
        GlassCard(contentPadding = PaddingValues(12.dp), modifier = Modifier.fillMaxWidth()) {
            DebtInfoRow("Total Faktur", FormatUtils.formatRupiah(invoice.totalAmount))
            DebtInfoRow("Sudah Dibayar", FormatUtils.formatRupiah(invoice.paidAmount))
            if (invoice.dueDate.isNotBlank()) {
                DebtInfoRow("Jatuh Tempo", FormatUtils.apiDateToDisplay(invoice.dueDate))
            }
            HorizontalDivider(color = BorderGlass, modifier = Modifier.padding(vertical = 6.dp))
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Sisa Hutang", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                Text(
                    text = FormatUtils.formatRupiah(remaining),
                    style = MaterialTheme.typography.titleMedium,
                    fontFamily = JetBrainsMono,
                    color = WarningAmber,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
        ) {
            DebtQuickChip("Lunas Penuh") {
                amountText = remaining.roundToLong().toString()
            }
            DebtQuickChip("50%") {
                amountText = (remaining * 0.5).roundToLong().coerceAtLeast(1L).toString()
            }
            DebtQuickChip("25%") {
                amountText = (remaining * 0.25).roundToLong().coerceAtLeast(1L).toString()
            }
        }

        Spacer(Modifier.height(10.dp))

        KasirTextField(
            value = amountText,
            onValueChange = { raw -> amountText = raw.filter { it.isDigit() } },
            label = "Nominal Bayar (Rp) *",
            placeholder = "0",
            leadingIcon = Icons.Rounded.Payments,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            testTag = "pay_debt_amount_input"
        )
        if (exceedsRemaining) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Nominal melebihi sisa hutang (${FormatUtils.formatRupiah(remaining)}).",
                style = MaterialTheme.typography.labelSmall,
                color = DangerRed
            )
        } else if (parsedAmount > 0.0) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = if (afterBalance <= 0.01) {
                    "Status faktur akan berubah menjadi LUNAS."
                } else {
                    "Sisa hutang setelah bayar: ${FormatUtils.formatRupiah(afterBalance)}"
                },
                style = MaterialTheme.typography.labelSmall,
                color = NeonGreen
            )
        }

        Spacer(Modifier.height(10.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(SurfaceGlassBright)
                .border(1.dp, BorderGlassStrong, RoundedCornerShape(14.dp))
                .clickable { showDatePicker = true }
                .padding(horizontal = 12.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Rounded.DateRange, contentDescription = null, tint = NeonGreen, modifier = Modifier.size(18.dp))
                Column {
                    Text("Tanggal Pembayaran", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    Text(
                        text = FormatUtils.apiDateToDisplay(paymentDate),
                        style = MaterialTheme.typography.bodyMedium,
                        fontFamily = JetBrainsMono,
                        color = TextPrimary
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        Text("Metode Pembayaran", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
        Spacer(Modifier.height(6.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
        ) {
            PaymentMethod.entries.forEach { method ->
                CategoryChip(
                    label = method.label,
                    selected = selectedMethod == method.code,
                    onClick = { selectedMethod = method.code }
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        KasirTextField(
            value = notes,
            onValueChange = { notes = it },
            label = "Catatan (Opsional)",
            placeholder = "Contoh: Transfer BCA tahap 2",
            testTag = "pay_debt_notes_input"
        )

        Spacer(Modifier.height(10.dp))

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
                .testTag("pay_debt_expense_checkbox")
        ) {
            Checkbox(
                checked = recordAsExpense,
                onCheckedChange = { recordAsExpense = it },
                colors = CheckboxDefaults.colors(checkedColor = NeonGreen)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Catat ke Arus Kas Modal Stok",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextPrimary,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "Dicatat di kategori Pembayaran Hutang Supplier (tidak mengurangi Laba Bersih toko).",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
            }
        }

        Spacer(Modifier.height(14.dp))

        NeonPrimaryButton(
            text = if (isSubmitting) "Menyimpan..." else "Simpan Pembayaran Hutang",
            icon = Icons.Rounded.Payments,
            isLoading = isSubmitting,
            enabled = !isSubmitting && parsedAmount > 0.0 && !exceedsRemaining,
            onClick = {
                onSubmit(parsedAmount, paymentDate, selectedMethod, notes, recordAsExpense)
            },
            modifier = Modifier.fillMaxWidth(),
            testTag = "submit_pay_debt_button"
        )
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
                        paymentDate = FormatUtils.millisToApiDate(millis)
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
private fun DebtInfoRow(label: String, value: String) {
    Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
    ) {
        Text(text = label, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontFamily = JetBrainsMono,
            color = TextPrimary
        )
    }
}

@Composable
private fun DebtQuickChip(label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(SurfaceGlassBright)
            .border(1.dp, NeonGreenBorder, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = NeonGreen,
            fontWeight = FontWeight.SemiBold
        )
    }
}
