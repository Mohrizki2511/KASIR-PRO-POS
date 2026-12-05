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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.BluetoothPrinterConfig
import com.example.data.model.StoreDay
import com.example.data.model.StoreSettings
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassSecondaryButton
import com.example.ui.components.KasirModalDialog
import com.example.ui.components.NeonPrimaryButton
import com.example.ui.components.StatusChip
import com.example.ui.theme.BgElevated
import com.example.ui.theme.BorderGlass
import com.example.ui.theme.InfoBlue
import com.example.ui.theme.InfoBlueBg
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.NeonGreen
import com.example.ui.theme.NeonGreenBorder
import com.example.ui.theme.NeonGreenDim
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.WarningAmber
import com.example.util.DocumentPrintTarget
import com.example.util.LogisticsDocumentMapper
import com.example.util.LogisticsDocumentPrinter

@Composable
fun DocumentPrintPromptModal(
    heading: String,
    subtitle: String,
    targets: List<DocumentPrintTarget>,
    storeSettings: StoreSettings,
    bluetoothConfig: BluetoothPrinterConfig = BluetoothPrinterConfig(),
    isPrintingBluetooth: Boolean = false,
    onPrintBluetoothEod: ((StoreDay) -> Unit)? = null,
    onFeedbackToast: (String, Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var selectedIdx by remember(targets) { mutableIntStateOf(0) }
    val activeTarget = targets.getOrNull(selectedIdx.coerceIn(0, (targets.size - 1).coerceAtLeast(0)))

    KasirModalDialog(
        title = heading,
        subtitle = subtitle,
        onDismiss = onDismiss
    ) {
        if (targets.size > 1) {
            Text(
                text = "Pilih Dokumen (${targets.size} dokumen terbentuk)",
                style = MaterialTheme.typography.labelMedium,
                color = TextSecondary
            )
            Spacer(Modifier.height(6.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
            ) {
                targets.forEachIndexed { idx, tgt ->
                    val selected = idx == selectedIdx
                    Box(
                        modifier = Modifier
                            .heightIn(min = 40.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (selected) NeonGreenDim else BgElevated)
                            .border(1.dp, if (selected) NeonGreenBorder else BorderGlass, RoundedCornerShape(10.dp))
                            .clickable { selectedIdx = idx }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                            .testTag("doc_print_select_$idx"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = tgt.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) NeonGreen else TextPrimary,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                        )
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
        }

        if (activeTarget != null) {
            DocumentTargetPreviewCard(target = activeTarget)
            Spacer(Modifier.height(12.dp))
            LogisticsPrintActionRow(
                target = activeTarget,
                storeSettings = storeSettings,
                onFeedbackToast = onFeedbackToast,
                testTagPrefix = "prompt_print"
            )
            if (activeTarget is DocumentPrintTarget.StoreDayDoc && onPrintBluetoothEod != null) {
                Spacer(Modifier.height(8.dp))
                GlassSecondaryButton(
                    text = if (bluetoothConfig.isConnected) "Cetak Bluetooth Langsung" else "Printer Bluetooth",
                    icon = Icons.Rounded.Bluetooth,
                    enabled = !isPrintingBluetooth,
                    onClick = { onPrintBluetoothEod(activeTarget.storeDay) },
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "prompt_print_bluetooth"
                )
            }
        }

        Spacer(Modifier.height(10.dp))
        GlassSecondaryButton(
            text = "Tutup",
            onClick = onDismiss,
            modifier = Modifier.fillMaxWidth(),
            testTag = "doc_print_close_button"
        )
    }
}

@Composable
private fun DocumentTargetPreviewCard(target: DocumentPrintTarget) {
    GlassCard(modifier = Modifier.fillMaxWidth()) {
        when (target) {
            is DocumentPrintTarget.PurchaseOrderDoc -> {
                val doc = remember(target.po) { LogisticsDocumentMapper.mapPurchaseOrder(target.po) }
                Text(doc.categoryTitle, style = MaterialTheme.typography.labelMedium, color = InfoBlue, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Text(doc.docNumber, style = MaterialTheme.typography.titleSmall, fontFamily = JetBrainsMono, color = TextPrimary)
                    StatusChip(text = doc.badgeText, color = NeonGreen, bgColor = NeonGreenDim)
                }
                Spacer(Modifier.height(6.dp))
                doc.metaRows.take(4).forEach { (k, v) -> StoreDayMetricRow(k, v) }
                HorizontalDivider(color = BorderGlass, modifier = Modifier.padding(vertical = 6.dp))
                doc.summaryRows.forEach { s -> StoreDayMetricRow(s.label, s.value, valueColor = if (s.isBold) NeonGreen else TextPrimary, bold = s.isBold) }
            }
            is DocumentPrintTarget.StockTransferDoc -> {
                val doc = remember(target.transfer) { LogisticsDocumentMapper.mapStockTransfer(target.transfer) }
                Text(doc.categoryTitle, style = MaterialTheme.typography.labelMedium, color = InfoBlue, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Text(doc.docNumber, style = MaterialTheme.typography.titleSmall, fontFamily = JetBrainsMono, color = TextPrimary)
                    StatusChip(text = doc.badgeText, color = NeonGreen, bgColor = NeonGreenDim)
                }
                Spacer(Modifier.height(6.dp))
                doc.metaRows.take(4).forEach { (k, v) -> StoreDayMetricRow(k, v) }
                HorizontalDivider(color = BorderGlass, modifier = Modifier.padding(vertical = 6.dp))
                doc.summaryRows.forEach { s -> StoreDayMetricRow(s.label, s.value, valueColor = if (s.isBold) NeonGreen else TextPrimary, bold = s.isBold) }
            }
            is DocumentPrintTarget.DcMasterPoDoc -> {
                val doc = remember(target.masterPo) { LogisticsDocumentMapper.mapDcMasterPo(target.masterPo) }
                Text(doc.categoryTitle, style = MaterialTheme.typography.labelMedium, color = InfoBlue, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Text(doc.docNumber, style = MaterialTheme.typography.titleSmall, fontFamily = JetBrainsMono, color = TextPrimary)
                    StatusChip(text = doc.badgeText, color = NeonGreen, bgColor = NeonGreenDim)
                }
                Spacer(Modifier.height(6.dp))
                doc.metaRows.take(4).forEach { (k, v) -> StoreDayMetricRow(k, v) }
                HorizontalDivider(color = BorderGlass, modifier = Modifier.padding(vertical = 6.dp))
                doc.summaryRows.forEach { s -> StoreDayMetricRow(s.label, s.value, valueColor = if (s.isBold) NeonGreen else TextPrimary, bold = s.isBold) }
            }
            is DocumentPrintTarget.BranchReturnDoc -> {
                val doc = remember(target.branchReturn) { LogisticsDocumentMapper.mapBranchReturn(target.branchReturn) }
                Text(doc.categoryTitle, style = MaterialTheme.typography.labelMedium, color = InfoBlue, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Text(doc.docNumber, style = MaterialTheme.typography.titleSmall, fontFamily = JetBrainsMono, color = TextPrimary)
                    StatusChip(text = doc.badgeText, color = NeonGreen, bgColor = NeonGreenDim)
                }
                Spacer(Modifier.height(6.dp))
                doc.metaRows.take(4).forEach { (k, v) -> StoreDayMetricRow(k, v) }
                HorizontalDivider(color = BorderGlass, modifier = Modifier.padding(vertical = 6.dp))
                doc.summaryRows.forEach { s -> StoreDayMetricRow(s.label, s.value, valueColor = if (s.isBold) NeonGreen else TextPrimary, bold = s.isBold) }
            }
            is DocumentPrintTarget.StoreDayDoc -> {
                val doc = remember(target.storeDay) { LogisticsDocumentMapper.mapStoreDay(target.storeDay) }
                Text(doc.categoryTitle, style = MaterialTheme.typography.labelMedium, color = InfoBlue, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(4.dp))
                Text(doc.docNumber, style = MaterialTheme.typography.titleSmall, fontFamily = JetBrainsMono, color = TextPrimary)
                Spacer(Modifier.height(6.dp))
                doc.summaryRows.forEach { s -> StoreDayMetricRow(s.label, s.value, valueColor = if (s.isBold) NeonGreen else TextPrimary, bold = s.isBold) }
            }
            is DocumentPrintTarget.SupplierInvoiceDoc -> {
                Text("FAKTUR PEMBELIAN SUPPLIER", style = MaterialTheme.typography.labelMedium, color = InfoBlue, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(4.dp))
                StoreDayMetricRow("No. Faktur", target.invoice.invoiceNumber.ifBlank { target.invoice.id }, bold = true)
                StoreDayMetricRow("Supplier", target.invoice.supplierName.ifBlank { target.invoice.supplierId })
                StoreDayMetricRow("Total Qty", "${target.invoice.totalQty} unit")
                StoreDayMetricRow("Total Nilai", com.example.util.FormatUtils.formatRupiah(target.invoice.totalAmount), valueColor = NeonGreen, bold = true)
            }
            is DocumentPrintTarget.SupplierReturnDoc -> {
                Text("BUKTI RETUR KE SUPPLIER", style = MaterialTheme.typography.labelMedium, color = InfoBlue, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(4.dp))
                StoreDayMetricRow("No. Retur", target.supplierReturn.returnNumber.ifBlank { target.supplierReturn.id }, bold = true)
                StoreDayMetricRow("Supplier", target.supplierReturn.supplierName.ifBlank { target.supplierReturn.supplierId })
                StoreDayMetricRow("Total Qty", "${target.supplierReturn.totalQty} unit")
                StoreDayMetricRow("Total Nilai", com.example.util.FormatUtils.formatRupiah(target.supplierReturn.totalAmount), valueColor = NeonGreen, bold = true)
            }
            is DocumentPrintTarget.BadStockDisposalDoc -> {
                val isClaim = target.entry.status.equals("CLAIMED_SUPPLIER", ignoreCase = true)
                Text(
                    text = if (isClaim) "BUKTI KLAIM BAD STOCK SUPPLIER" else "BERITA ACARA PEMUSNAHAN BAD STOCK",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isClaim) InfoBlue else WarningAmber,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(4.dp))
                StoreDayMetricRow("No. Dokumen", target.entry.id, bold = true)
                StoreDayMetricRow("Produk", target.entry.productName)
                StoreDayMetricRow("Asal Cabang", "${target.entry.sourceBranchName} (${target.entry.returnCode})")
                StoreDayMetricRow("Qty", "${target.entry.qty} ${target.entry.unit}", bold = true)
                StoreDayMetricRow("Nilai HPP", com.example.util.FormatUtils.formatRupiah(target.entry.totalLossCost), valueColor = WarningAmber, bold = true)
            }
        }
    }
}

@Composable
fun LogisticsPrintActionRow(
    target: DocumentPrintTarget,
    storeSettings: StoreSettings,
    onFeedbackToast: (String, Boolean) -> Unit,
    modifier: Modifier = Modifier,
    testTagPrefix: String = "doc_print"
) {
    val context = LocalContext.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = modifier.fillMaxWidth()) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            NeonPrimaryButton(
                text = "Cetak Thermal",
                icon = Icons.Rounded.Print,
                onClick = {
                    LogisticsDocumentPrinter.printThermal(context, target, storeSettings)
                },
                modifier = Modifier.weight(1f),
                testTag = "${testTagPrefix}_thermal"
            )
            GlassSecondaryButton(
                text = "Cetak A4/PDF",
                icon = Icons.Rounded.Print,
                contentColor = InfoBlue,
                borderColor = InfoBlue.copy(alpha = 0.5f),
                onClick = {
                    LogisticsDocumentPrinter.printA4(context, target, storeSettings)
                },
                modifier = Modifier.weight(1f),
                testTag = "${testTagPrefix}_a4"
            )
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            GlassSecondaryButton(
                text = "Bagikan PDF",
                icon = Icons.Rounded.PictureAsPdf,
                contentColor = NeonGreen,
                borderColor = NeonGreenBorder,
                onClick = {
                    val ok = LogisticsDocumentPrinter.sharePdf(context, target, storeSettings)
                    onFeedbackToast(
                        if (ok) "PDF A4 siap dibagikan." else "Gagal membuat file PDF A4.",
                        ok
                    )
                },
                modifier = Modifier.weight(1f),
                testTag = "${testTagPrefix}_share_pdf"
            )
            GlassSecondaryButton(
                text = "Bagikan Gambar",
                icon = Icons.Rounded.Image,
                contentColor = NeonGreen,
                borderColor = NeonGreenBorder,
                onClick = {
                    val ok = LogisticsDocumentPrinter.shareImage(context, target, storeSettings)
                    onFeedbackToast(
                        if (ok) "Gambar dokumen siap dibagikan." else "Gagal membuat gambar dokumen.",
                        ok
                    )
                },
                modifier = Modifier.weight(1f),
                testTag = "${testTagPrefix}_share_image"
            )
        }
    }
}
