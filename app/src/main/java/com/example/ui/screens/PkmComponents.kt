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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.Branch
import com.example.data.model.PkmCalculationItem
import com.example.data.model.Product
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
import com.example.ui.theme.SurfaceGlassBright
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningAmberBg

@Composable
fun PkmManagerModal(
    branches: List<Branch>,
    selectedBranchId: String,
    items: List<PkmCalculationItem>,
    products: List<Product>,
    isLoading: Boolean,
    isSubmitting: Boolean,
    onSelectBranch: (String, Int?) -> Unit,
    onApplyRecalculatedPkm: (String, Int?) -> Unit,
    onEditProductPkm: (Product, String) -> Unit,
    onDismiss: () -> Unit
) {
    var windowDays by remember { mutableIntStateOf(28) } // 28 = 4 minggu, 56 = 8 minggu
    var searchQuery by remember { mutableStateOf("") }
    var onlyNeedOrder by remember { mutableStateOf(false) }

    val productsById = remember(products) { products.associateBy { it.id } }
    val filtered = remember(items, searchQuery, onlyNeedOrder) {
        val q = searchQuery.trim().lowercase()
        items.filter { item ->
            val matchQ = q.isBlank() || item.productName.lowercase().contains(q) || item.sku.lowercase().contains(q)
            val matchOrder = !onlyNeedOrder || item.needQty > 0
            matchQ && matchOrder
        }
    }

    KasirModalDialog(
        title = "Manajemen PKM & Aturan Minor",
        subtitle = "Hitung PKM = (Avg Harian x Lead Time) + Safety Stock (tanpa hari promo/lonjakan)",
        onDismiss = onDismiss
    ) {
        Text("Pilih Cabang", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
        Spacer(Modifier.height(4.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
        ) {
            branches.filter { it.isActive }.forEach { b ->
                val selected = selectedBranchId == b.id
                Box(
                    modifier = Modifier
                        .heightIn(min = 38.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (selected) NeonGreenDim else BgElevated)
                        .border(1.dp, if (selected) NeonGreenBorder else BorderGlass, RoundedCornerShape(10.dp))
                        .clickable { onSelectBranch(b.id, windowDays) }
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

        Spacer(Modifier.height(8.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            listOf(28 to "4 Minggu (28h)", 56 to "8 Minggu (56h)").forEach { (days, label) ->
                val selected = windowDays == days
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 40.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (selected) InfoBlueBg else BgElevated)
                        .border(1.dp, if (selected) InfoBlue else BorderGlass, RoundedCornerShape(10.dp))
                        .clickable {
                            windowDays = days
                            onSelectBranch(selectedBranchId, days)
                        }
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (selected) InfoBlue else TextSecondary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        NeonPrimaryButton(
            text = "Terapkan Hasil Hitung PKM ke Cabang Ini",
            icon = Icons.Rounded.AutoAwesome,
            enabled = selectedBranchId.isNotBlank() && items.isNotEmpty() && !isSubmitting && !isLoading,
            isLoading = isSubmitting,
            onClick = { onApplyRecalculatedPkm(selectedBranchId, windowDays) },
            modifier = Modifier.fillMaxWidth(),
            testTag = "pkm_apply_batch_button"
        )

        Spacer(Modifier.height(8.dp))
        KasirTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            label = "Cari SKU / Nama Produk",
            leadingIcon = Icons.Rounded.Search,
            testTag = "pkm_search_input"
        )
        Spacer(Modifier.height(6.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(BgElevated)
                .clickable { onlyNeedOrder = !onlyNeedOrder }
                .padding(horizontal = 12.dp, vertical = 6.dp)
        ) {
            Text(
                text = "Hanya produk yang perlu PO (Stok+Transit < PKM)",
                style = MaterialTheme.typography.bodySmall,
                color = TextPrimary
            )
            Switch(
                checked = onlyNeedOrder,
                onCheckedChange = { onlyNeedOrder = it },
                colors = SwitchDefaults.colors(checkedThumbColor = OnNeonGreen, checkedTrackColor = NeonGreen)
            )
        }

        Spacer(Modifier.height(10.dp))

        if (isLoading) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 20.dp)
            ) {
                CircularProgressIndicator(color = NeonGreen, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(10.dp))
                Text("Menghitung rata-rata penjualan & PKM...", color = TextSecondary)
            }
        } else if (filtered.isEmpty()) {
            EmptyStateCard(
                icon = Icons.Rounded.Calculate,
                title = "Data PKM Tidak Ditemukan",
                subtitle = "Belum ada produk aktif yang cocok dengan filter pencarian."
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                filtered.forEach { calc ->
                    val prod = productsById[calc.productId]
                    GlassCard(
                        highlighted = calc.needQty > 0,
                        onClick = if (prod != null) {
                            { onEditProductPkm(prod, selectedBranchId) }
                        } else null,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = calc.productName,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Avg ${calc.avgDailySales}/hr • LT ${calc.leadTimeDays}h • SS ${calc.safetyStockQty} • Minor ${calc.minorQty}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary
                                )
                            }
                            StatusChip(
                                text = "PKM: ${calc.recommendedPkmQty}",
                                color = NeonGreen,
                                bgColor = NeonGreenDim
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Stok ${calc.currentStock} + Transit ${calc.inTransitQty} | PKM Aktif: ${calc.previousPkmQty}",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = JetBrainsMono,
                                color = TextSecondary
                            )
                            val orderLabel = when {
                                calc.isSkippedBelowMinor -> "Lewati (< Minor)"
                                calc.suggestedOrderQty > 0 -> "Saran PO: ${calc.suggestedOrderQty}"
                                else -> "Aman"
                            }
                            val orderColor = when {
                                calc.isSkippedBelowMinor -> WarningAmber
                                calc.suggestedOrderQty > 0 -> InfoBlue
                                else -> TextMuted
                            }
                            Text(
                                text = orderLabel,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = orderColor
                            )
                        }
                        if (calc.excludedSpikeDays > 0) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "${calc.excludedSpikeDays} hari lonjakan/promo ekstrem dikecualikan dari rata-rata",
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
fun EditPkmConfigModal(
    product: Product,
    branchId: String,
    branchName: String,
    isSubmitting: Boolean,
    onSave: (
        branchId: String,
        productId: String,
        pkmQty: Int,
        displayMinCapacity: Int,
        maxStockCapacity: Int,
        leadTimeDays: Int,
        safetyStockDays: Int,
        shelfLifeDays: Int,
        pkmWindowDays: Int,
        minItemOrderQty: Int,
        skipBelowMinor: Boolean
    ) -> Unit,
    onDismiss: () -> Unit
) {
    var pkmText by remember(product.id) { mutableStateOf(product.pkmQty.toString()) }
    var displayMinText by remember(product.id) { mutableStateOf(product.displayMinCapacity.toString()) }
    var maxCapText by remember(product.id) { mutableStateOf(product.maxStockCapacity.toString()) }
    var leadTimeText by remember(product.id) { mutableStateOf(product.leadTimeDays.coerceAtLeast(1).toString()) }
    var safetyDaysText by remember(product.id) { mutableStateOf(product.safetyStockDays.coerceAtLeast(0).toString()) }
    var shelfLifeText by remember(product.id) { mutableStateOf(product.shelfLifeDays.coerceAtLeast(0).toString()) }
    var windowDaysText by remember(product.id) { mutableStateOf(product.pkmWindowDays.coerceIn(7, 90).toString()) }
    var minItemText by remember(product.id) { mutableStateOf(product.minItemOrderQty.coerceAtLeast(1).toString()) }
    var skipBelowMinor by remember(product.id) { mutableStateOf(product.skipBelowMinor) }

    KasirModalDialog(
        title = "Atur PKM & Batas Rak",
        subtitle = "${product.name} • $branchName (Minor: ${product.minorQty} ${product.unit})",
        onDismiss = onDismiss
    ) {
        KasirTextField(
            value = pkmText,
            onValueChange = { pkmText = it.filter { c -> c.isDigit() } },
            label = "PKM Target (Unit)",
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            testTag = "edit_pkm_qty_input"
        )
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            KasirTextField(
                value = displayMinText,
                onValueChange = { displayMinText = it.filter { c -> c.isDigit() } },
                label = "Min. Display Rak",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f),
                testTag = "edit_pkm_display_min_input"
            )
            KasirTextField(
                value = maxCapText,
                onValueChange = { maxCapText = it.filter { c -> c.isDigit() } },
                label = "Maks. Rak+Gudang",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f),
                testTag = "edit_pkm_max_cap_input"
            )
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            KasirTextField(
                value = leadTimeText,
                onValueChange = { leadTimeText = it.filter { c -> c.isDigit() } },
                label = "Lead Time (Hari)",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f),
                testTag = "edit_pkm_lead_time_input"
            )
            KasirTextField(
                value = safetyDaysText,
                onValueChange = { safetyDaysText = it.filter { c -> c.isDigit() } },
                label = "Safety Stock (Hari)",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f),
                testTag = "edit_pkm_safety_days_input"
            )
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            KasirTextField(
                value = shelfLifeText,
                onValueChange = { shelfLifeText = it.filter { c -> c.isDigit() } },
                label = "Masa Kedaluwarsa (Hari, 0=Bebas)",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f)
            )
            KasirTextField(
                value = windowDaysText,
                onValueChange = { windowDaysText = it.filter { c -> c.isDigit() } },
                label = "Rentang Histori (28-56h)",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(Modifier.height(8.dp))
        KasirTextField(
            value = minItemText,
            onValueChange = { minItemText = it.filter { c -> c.isDigit() } },
            label = "Minimal Order per Item (Unit)",
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            testTag = "edit_pkm_min_item_input"
        )
        Spacer(Modifier.height(8.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(BgElevated)
                .border(1.dp, BorderGlass, RoundedCornerShape(12.dp))
                .clickable { skipBelowMinor = !skipBelowMinor }
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Lewati PO jika kebutuhan < Minor (${product.minorQty})", style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                Text("Jika aktif, barang tidak dipesan sampai kebutuhan >= 1 kelipatan Minor", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            }
            Switch(
                checked = skipBelowMinor,
                onCheckedChange = { skipBelowMinor = it },
                colors = SwitchDefaults.colors(checkedThumbColor = OnNeonGreen, checkedTrackColor = NeonGreen),
                modifier = Modifier.testTag("edit_pkm_skip_minor_switch")
            )
        }

        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            GlassSecondaryButton(text = "Batal", onClick = onDismiss, modifier = Modifier.weight(1f))
            NeonPrimaryButton(
                text = "Simpan PKM",
                isLoading = isSubmitting,
                onClick = {
                    onSave(
                        branchId,
                        product.id,
                        pkmText.toIntOrNull() ?: 0,
                        displayMinText.toIntOrNull() ?: 0,
                        maxCapText.toIntOrNull() ?: 0,
                        (leadTimeText.toIntOrNull() ?: 2).coerceIn(1, 60),
                        (safetyDaysText.toIntOrNull() ?: 1).coerceIn(0, 30),
                        (shelfLifeText.toIntOrNull() ?: 0).coerceAtLeast(0),
                        (windowDaysText.toIntOrNull() ?: 28).coerceIn(7, 90),
                        (minItemText.toIntOrNull() ?: 1).coerceAtLeast(1),
                        skipBelowMinor
                    )
                },
                modifier = Modifier.weight(1.4f),
                testTag = "edit_pkm_save_button"
            )
        }
    }
}
