package com.example.ui.screens

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.repository.ImportDuplicateMode
import com.example.ui.components.GlassSecondaryButton
import com.example.ui.components.NeonPrimaryButton
import com.example.ui.components.StatusChip
import com.example.ui.components.safeSystemBarsWithImePadding
import com.example.ui.theme.BgElevated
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
import com.example.util.ImportPreviewResult

private val IMPORT_MIME_TYPES = arrayOf(
    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
    "text/csv",
    "text/comma-separated-values",
    "application/csv",
    "text/plain",
    "*/*"
)

@Composable
fun ImportProductsModal(
    preview: ImportPreviewResult?,
    isSubmitting: Boolean,
    onPreparePreview: (productUri: Uri?, supplierUri: Uri?) -> Unit,
    onClearPreview: () -> Unit,
    onShareTemplate: (kind: String) -> Unit,
    onExecuteImport: (duplicateMode: ImportDuplicateMode) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var productUri by remember { mutableStateOf<Uri?>(null) }
    var productFileName by remember { mutableStateOf("") }
    var supplierUri by remember { mutableStateOf<Uri?>(null) }
    var supplierFileName by remember { mutableStateOf("") }
    var duplicateMode by remember { mutableStateOf(ImportDuplicateMode.UPDATE_INFO_ONLY) }

    val pickProductLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            productUri = uri
            productFileName = queryUriDisplayName(context, uri)
            onPreparePreview(uri, supplierUri)
        }
    }

    val pickSupplierLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            supplierUri = uri
            supplierFileName = queryUriDisplayName(context, uri)
            onPreparePreview(productUri, uri)
        }
    }

    Dialog(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(isSubmitting) {
                    detectTapGestures { if (!isSubmitting) onDismiss() }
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
                    .widthIn(max = 580.dp)
                    .heightIn(max = 780.dp)
                    .pointerInput(Unit) { detectTapGestures { } }
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Impor Katalog & Supplier",
                                style = MaterialTheme.typography.titleLarge,
                                color = TextPrimary
                            )
                            Text(
                                text = "Impor massal katalog DC (BKL, Minor, PKM, Display/Max Rak, Lead Time, Safety Stock, multi-satuan, grosir) & supplier dari Excel (.xlsx) atau CSV.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                        IconButton(
                            onClick = { if (!isSubmitting) onDismiss() },
                            modifier = Modifier.size(48.dp)
                        ) {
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
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(InfoBlueBg)
                                    .border(1.dp, InfoBlue.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                                    .padding(12.dp)
                            ) {
                                Text(
                                    text = "1. Unduh / Bagikan Template Resmi",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = TextPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "Template resmi memuat 2 sheet (Produk & Supplier) beserta kolom BKL, Minor Order, PKM, Min Display Rak, Max Gudang, Lead Time, Safety Stock & Shelf Life. Stok awal otomatis masuk ke cabang Pusat / DC (cabang retail tetap 0 SKU sampai diaktifkan DC).",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary
                                )
                                Spacer(Modifier.height(8.dp))
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState())
                                ) {
                                    TemplateActionChip(
                                        label = "Template Excel (2 Sheet)",
                                        icon = Icons.Rounded.TableChart,
                                        onClick = { onShareTemplate("XLSX") },
                                        testTag = "download_template_xlsx"
                                    )
                                    TemplateActionChip(
                                        label = "CSV Produk",
                                        icon = Icons.Rounded.Download,
                                        onClick = { onShareTemplate("CSV_PRODUCT") },
                                        testTag = "download_template_csv_product"
                                    )
                                    TemplateActionChip(
                                        label = "CSV Supplier",
                                        icon = Icons.Rounded.Download,
                                        onClick = { onShareTemplate("CSV_SUPPLIER") },
                                        testTag = "download_template_csv_supplier"
                                    )
                                }
                            }
                        }

                        item {
                            Text(
                                text = "2. Pilih File Impor (.xlsx atau .csv)",
                                style = MaterialTheme.typography.labelLarge,
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.height(6.dp))

                            FilePickerSlotCard(
                                title = "File Utama / Produk (.xlsx atau .csv)",
                                subtitle = "Jika file .xlsx memiliki sheet \"Produk\" & \"Supplier\", keduanya dibaca otomatis dari file ini.",
                                selectedFileName = productFileName,
                                placeholder = "Ketuk untuk pilih file Produk / Excel multi-sheet",
                                enabled = !isSubmitting,
                                onPick = { pickProductLauncher.launch(IMPORT_MIME_TYPES) },
                                onClear = if (productUri != null) {
                                    {
                                        productUri = null
                                        productFileName = ""
                                        if (supplierUri == null) onClearPreview()
                                        else onPreparePreview(null, supplierUri)
                                    }
                                } else null,
                                testTag = "pick_import_product_file"
                            )

                            Spacer(Modifier.height(8.dp))

                            FilePickerSlotCard(
                                title = "File Supplier Terpisah (Opsional)",
                                subtitle = "Pilih jika memakai CSV terpisah atau file Excel Supplier tersendiri.",
                                selectedFileName = supplierFileName,
                                placeholder = "Ketuk untuk pilih file Supplier (opsional)",
                                enabled = !isSubmitting,
                                onPick = { pickSupplierLauncher.launch(IMPORT_MIME_TYPES) },
                                onClear = if (supplierUri != null) {
                                    {
                                        supplierUri = null
                                        supplierFileName = ""
                                        if (productUri == null) onClearPreview()
                                        else onPreparePreview(productUri, null)
                                    }
                                } else null,
                                testTag = "pick_import_supplier_file"
                            )
                        }

                        if (preview != null) {
                            item {
                                ImportPreviewCard(preview = preview)
                            }
                        }

                        item {
                            Text(
                                text = "3. Penanganan Data Duplikat (SKU / Nama Sama)",
                                style = MaterialTheme.typography.labelLarge,
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.height(6.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                ImportDuplicateMode.entries.forEach { mode ->
                                    DuplicateModeOption(
                                        title = mode.label,
                                        subtitle = mode.description,
                                        selected = duplicateMode == mode,
                                        onClick = { duplicateMode = mode }
                                    )
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(12.dp))

                    val hasDataToImport = preview != null &&
                        (preview.products.isNotEmpty() || preview.suppliers.isNotEmpty())
                    val buttonLabel = when {
                        isSubmitting -> "Memproses Impor..."
                        preview == null -> "Pilih File Terlebih Dahulu"
                        !hasDataToImport -> "Tidak Ada Data Valid"
                        else -> "Impor ${preview.products.size} Produk & ${preview.suppliers.size} Supplier"
                    }

                    NeonPrimaryButton(
                        text = buttonLabel,
                        icon = Icons.Rounded.CloudUpload,
                        isLoading = isSubmitting,
                        enabled = !isSubmitting && hasDataToImport,
                        onClick = { onExecuteImport(duplicateMode) },
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "execute_catalog_import_button"
                    )
                }
            }
        }
    }
}

@Composable
private fun TemplateActionChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    testTag: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(SurfaceGlassBright)
            .border(1.dp, NeonGreenBorder, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 9.dp)
            .testTag(testTag)
    ) {
        Icon(icon, contentDescription = null, tint = NeonGreen, modifier = Modifier.size(16.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = NeonGreen,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun FilePickerSlotCard(
    title: String,
    subtitle: String,
    selectedFileName: String,
    placeholder: String,
    enabled: Boolean,
    onPick: () -> Unit,
    onClear: (() -> Unit)?,
    testTag: String
) {
    val hasFile = selectedFileName.isNotBlank()
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(if (hasFile) NeonGreenDim else SurfaceGlassBright)
            .border(
                1.dp,
                if (hasFile) NeonGreenBorder else BorderGlassStrong,
                RoundedCornerShape(14.dp)
            )
            .clickable(enabled = enabled, onClick = onPick)
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag(testTag)
    ) {
        Icon(
            imageVector = if (hasFile) Icons.Rounded.Description else Icons.Rounded.CloudUpload,
            contentDescription = null,
            tint = if (hasFile) NeonGreen else TextSecondary,
            modifier = Modifier.size(22.dp)
        )
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = TextPrimary,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = if (hasFile) selectedFileName else placeholder,
                style = MaterialTheme.typography.bodySmall,
                fontFamily = if (hasFile) JetBrainsMono else MaterialTheme.typography.bodySmall.fontFamily,
                color = if (hasFile) NeonGreen else TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (onClear != null) {
            IconButton(onClick = onClear, enabled = enabled, modifier = Modifier.size(40.dp)) {
                Icon(Icons.Rounded.Close, contentDescription = "Hapus file terpilih", tint = TextSecondary)
            }
        }
    }
}

@Composable
private fun ImportPreviewCard(preview: ImportPreviewResult) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(BgElevated)
            .border(1.dp, BorderGlassStrong, RoundedCornerShape(14.dp))
            .padding(12.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "Preview Hasil Baca File",
                style = MaterialTheme.typography.labelLarge,
                color = TextPrimary,
                fontWeight = FontWeight.Bold
            )
            StatusChip(
                text = "${preview.products.size} SKU • ${preview.suppliers.size} Sup",
                color = NeonGreen,
                bgColor = NeonGreenDim
            )
        }
        if (preview.sourceSummary.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = preview.sourceSummary,
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary
            )
        }

        HorizontalDivider(color = BorderGlass, modifier = Modifier.padding(vertical = 8.dp))

        PreviewCountRow("Produk Baru", "${preview.newProductCount} SKU", NeonGreen)
        PreviewCountRow("Produk Update/Duplikat", "${preview.existingProductCount} SKU", InfoBlue)
        PreviewCountRow("Supplier Baru", "${preview.newSupplierCount} supplier", NeonGreen)
        PreviewCountRow("Supplier Update/Duplikat", "${preview.existingSupplierCount} supplier", InfoBlue)
        PreviewCountRow("Relasi Produk ↔ Supplier", "${preview.mappedRelationCount} link", WarningAmber)

        if (preview.errors.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Column(
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(DangerRedBg)
                    .border(1.dp, DangerRed.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                    .padding(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = DangerRed, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Baris Dilewati / Error (${preview.errors.size})",
                        style = MaterialTheme.typography.labelMedium,
                        color = DangerRed,
                        fontWeight = FontWeight.Bold
                    )
                }
                preview.errors.take(6).forEach { err ->
                    Text("• $err", style = MaterialTheme.typography.labelSmall, color = TextPrimary)
                }
                if (preview.errors.size > 6) {
                    Text(
                        text = "...dan ${preview.errors.size - 6} error lainnya.",
                        style = MaterialTheme.typography.labelSmall,
                        color = DangerRed
                    )
                }
            }
        }

        if (preview.warnings.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Column(
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(WarningAmberBg)
                    .border(1.dp, WarningAmber.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                    .padding(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Warning, contentDescription = null, tint = WarningAmber, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Catatan Parsing (${preview.warnings.size})",
                        style = MaterialTheme.typography.labelMedium,
                        color = WarningAmber,
                        fontWeight = FontWeight.Bold
                    )
                }
                preview.warnings.take(5).forEach { warn ->
                    Text("• $warn", style = MaterialTheme.typography.labelSmall, color = TextPrimary)
                }
                if (preview.warnings.size > 5) {
                    Text(
                        text = "...dan ${preview.warnings.size - 5} catatan lainnya.",
                        style = MaterialTheme.typography.labelSmall,
                        color = WarningAmber
                    )
                }
            }
        }
    }
}

@Composable
private fun PreviewCountRow(
    label: String,
    value: String,
    accent: androidx.compose.ui.graphics.Color
) {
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
            color = accent,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun DuplicateModeOption(
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) NeonGreenDim else SurfaceGlassBright)
            .border(
                1.dp,
                if (selected) NeonGreenBorder else BorderGlass,
                RoundedCornerShape(12.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Icon(
            imageVector = if (selected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
            contentDescription = null,
            tint = if (selected) NeonGreen else TextMuted,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodySmall,
                color = if (selected) NeonGreen else TextPrimary,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary
            )
        }
    }
}

private fun queryUriDisplayName(context: Context, uri: Uri): String {
    return runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) cursor.getString(idx) else null
                } else null
            }
    }.getOrNull()?.takeIf { it.isNotBlank() }
        ?: uri.lastPathSegment?.substringAfterLast('/')
        ?: "file_terpilih"
}
