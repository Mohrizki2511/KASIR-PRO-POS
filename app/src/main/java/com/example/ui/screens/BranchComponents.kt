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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.LocalOffer
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Store
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.Branch
import com.example.data.model.PriceCluster
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassSecondaryButton
import com.example.ui.components.KasirModalDialog
import com.example.ui.components.KasirTextField
import com.example.ui.components.NeonPrimaryButton
import com.example.ui.components.StatusChip
import com.example.ui.components.safeSystemBarsWithImePadding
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
import com.example.util.FormatUtils

@Composable
fun ActiveBranchBadge(
    branchName: String,
    branchCode: String,
    isOwner: Boolean,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val label = buildString {
        if (branchCode.isNotBlank()) {
            append(branchCode)
            append(" • ")
        }
        append(branchName.ifBlank { "Cabang Pusat" })
    }
    val clickableMod = if (onClick != null) {
        Modifier
            .heightIn(min = 48.dp)
            .clickable(onClick = onClick)
    } else {
        Modifier
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(if (isOwner) InfoBlueBg else SurfaceGlassBright)
            .border(
                1.dp,
                if (isOwner) InfoBlue.copy(alpha = 0.45f) else BorderGlass,
                RoundedCornerShape(50)
            )
            .then(clickableMod)
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.Store,
            contentDescription = "Cabang aktif",
            tint = if (isOwner) InfoBlue else NeonGreen,
            modifier = Modifier.size(15.dp)
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = TextPrimary,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false)
        )
        if (isOwner && onClick != null) {
            Spacer(Modifier.width(6.dp))
            Icon(
                imageVector = Icons.Rounded.SwapHoriz,
                contentDescription = "Ganti cabang",
                tint = InfoBlue,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
fun BranchFilterStrip(
    branches: List<Branch>,
    selectedBranchId: String,
    onSelectBranch: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    if (branches.isEmpty()) return
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
    ) {
        BranchFilterChip(
            label = "Semua Cabang",
            selected = selectedBranchId.equals("ALL", ignoreCase = true) || selectedBranchId.isBlank(),
            onClick = { onSelectBranch("ALL") },
            modifier = Modifier.testTag("branch_filter_all")
        )
        branches.forEach { branch ->
            BranchFilterChip(
                label = if (branch.code.isNotBlank()) "${branch.code} • ${branch.name}" else branch.name,
                selected = selectedBranchId == branch.id,
                onClick = { onSelectBranch(branch.id) },
                modifier = Modifier.testTag("branch_filter_${branch.id}")
            )
        }
    }
}

@Composable
private fun BranchFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(50))
            .background(if (selected) InfoBlueBg else SurfaceGlass)
            .border(
                1.dp,
                if (selected) InfoBlue.copy(alpha = 0.65f) else BorderGlass,
                RoundedCornerShape(50)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) InfoBlue else TextSecondary,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun BranchSwitcherModal(
    branches: List<Branch>,
    priceClusters: List<PriceCluster> = emptyList(),
    activeBranchId: String,
    isSubmitting: Boolean,
    onSelectBranch: (Branch) -> Unit,
    onManageBranches: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val clusterById = remember(priceClusters) { priceClusters.associateBy { it.id } }
    KasirModalDialog(
        title = "Pilih Cabang Aktif",
        subtitle = "Semua transaksi POS, shift, dan stok kasir mengikuti cabang aktif.",
        onDismiss = onDismiss
    ) {
        if (branches.isEmpty()) {
            EmptyStateCard(
                icon = Icons.Rounded.Store,
                title = "Belum Ada Cabang",
                subtitle = "Tambahkan cabang terlebih dahulu di menu Manajemen Cabang."
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                branches.forEach { branch ->
                    val isCurrent = branch.id == activeBranchId
                    val assignedCluster = branch.clusterId.takeIf { it.isNotBlank() }?.let { clusterById[it] }
                    GlassCard(
                        highlighted = isCurrent,
                        onClick = if (branch.isActive && !isSubmitting) {
                            { onSelectBranch(branch) }
                        } else null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("branch_switch_${branch.id}")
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
                                        text = branch.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    if (branch.isHeadOffice) {
                                        StatusChip("PUSAT", InfoBlue, InfoBlueBg)
                                    }
                                    if (!branch.isActive) {
                                        StatusChip("NONAKTIF", DangerRed, DangerRedBg)
                                    }
                                }
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = buildString {
                                        append(branch.code.ifBlank { branch.id })
                                        if (assignedCluster != null) {
                                            append(" • ${assignedCluster.name} (${formatMarginPercent(assignedCluster.grossMarginPercent)}% GM)")
                                        }
                                        if (branch.address.isNotBlank()) append(" • ${branch.address}")
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            if (isCurrent) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = "Cabang aktif",
                                    tint = NeonGreen,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        if (onManageBranches != null) {
            Spacer(Modifier.height(14.dp))
            GlassSecondaryButton(
                text = "Kelola Daftar Cabang",
                icon = Icons.Rounded.Store,
                onClick = onManageBranches,
                enabled = !isSubmitting,
                modifier = Modifier.fillMaxWidth(),
                testTag = "branch_switcher_manage_button"
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ManageBranchesBottomSheet(
    branches: List<Branch>,
    priceClusters: List<PriceCluster> = emptyList(),
    activeBranchId: String,
    isLoading: Boolean,
    onAddBranch: () -> Unit,
    onEditBranch: (Branch) -> Unit,
    onDeleteBranch: (Branch) -> Unit,
    onSwitchBranch: (Branch) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val clusterById = remember(priceClusters) { priceClusters.associateBy { it.id } }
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
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Manajemen Cabang",
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary
                    )
                    Text(
                        text = "${branches.size} cabang terdaftar",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
                NeonPrimaryButton(
                    text = "Tambah",
                    icon = Icons.Rounded.Add,
                    onClick = onAddBranch,
                    testTag = "add_branch_button"
                )
            }

            Spacer(Modifier.height(12.dp))

            if (isLoading && branches.isEmpty()) {
                Text("Memuat daftar cabang...", color = TextSecondary)
            } else if (branches.isEmpty()) {
                EmptyStateCard(
                    icon = Icons.Rounded.Store,
                    title = "Belum Ada Cabang",
                    subtitle = "Tambah cabang pertama Anda (misalnya Cabang Pusat).",
                    actionLabel = "Tambah Cabang",
                    onAction = onAddBranch
                )
            } else {
                branches.forEach { b ->
                    val isCurrent = b.id == activeBranchId
                    val assignedCluster = b.clusterId.takeIf { it.isNotBlank() }?.let { clusterById[it] }
                    GlassCard(
                        highlighted = isCurrent,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = b.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TextPrimary
                                )
                                Text(
                                    text = "Kode: ${b.code.ifBlank { b.id }} • PPN ${b.taxPercent}%",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontFamily = JetBrainsMono,
                                    color = NeonGreen
                                )
                                if (b.address.isNotBlank()) {
                                    Spacer(Modifier.height(2.dp))
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Rounded.LocationOn,
                                            contentDescription = null,
                                            tint = TextMuted,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            text = b.address,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextSecondary,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                if (b.cashToleranceAmount > 0.0) {
                                    Text(
                                        text = "Toleransi selisih kas EOD: ${FormatUtils.formatRupiah(b.cashToleranceAmount)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextMuted
                                    )
                                }
                                Spacer(Modifier.height(6.dp))
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.horizontalScroll(rememberScrollState())
                                ) {
                                    if (b.isHeadOffice) {
                                        StatusChip("PUSAT", InfoBlue, InfoBlueBg)
                                    }
                                    if (assignedCluster != null) {
                                        StatusChip(
                                            text = "${assignedCluster.name} (${formatMarginPercent(assignedCluster.grossMarginPercent)}% GM)",
                                            color = WarningAmber,
                                            bgColor = WarningAmberBg
                                        )
                                    } else {
                                        StatusChip("Harga Master", TextSecondary, SurfaceGlassBright)
                                    }
                                    StatusChip(
                                        text = if (b.isActive) "Aktif" else "Nonaktif",
                                        color = if (b.isActive) NeonGreen else DangerRed,
                                        bgColor = if (b.isActive) NeonGreenDim else DangerRedBg
                                    )
                                    if (isCurrent) {
                                        StatusChip("SEDANG DIPAKAI", WarningAmber, WarningAmberBg)
                                    }
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = { onEditBranch(b) },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("edit_branch_${b.id}")
                                ) {
                                    Icon(Icons.Rounded.Edit, contentDescription = "Edit cabang", tint = NeonGreen)
                                }
                                if (branches.size > 1 && !isCurrent) {
                                    IconButton(
                                        onClick = { onDeleteBranch(b) },
                                        modifier = Modifier
                                            .size(48.dp)
                                            .testTag("delete_branch_${b.id}")
                                    ) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Hapus cabang", tint = DangerRed)
                                    }
                                }
                            }
                        }

                        if (!isCurrent && b.isActive) {
                            Spacer(Modifier.height(8.dp))
                            GlassSecondaryButton(
                                text = "Gunakan Cabang Ini",
                                icon = Icons.Rounded.SwapHoriz,
                                onClick = { onSwitchBranch(b) },
                                modifier = Modifier.fillMaxWidth(),
                                testTag = "use_branch_${b.id}"
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(18.dp))
        }
    }
}

@Composable
fun BranchFormModal(
    existing: Branch?,
    priceClusters: List<PriceCluster> = emptyList(),
    isSubmitting: Boolean,
    onSave: (
        id: String,
        code: String,
        name: String,
        address: String,
        phone: String,
        receiptFooter: String,
        taxPercent: Double,
        clusterId: String,
        isHeadOffice: Boolean,
        cashToleranceAmount: Double,
        isActive: Boolean
    ) -> Unit,
    onDismiss: () -> Unit
) {
    var code by remember { mutableStateOf(existing?.code.orEmpty()) }
    var name by remember { mutableStateOf(existing?.name.orEmpty()) }
    var address by remember { mutableStateOf(existing?.address.orEmpty()) }
    var phone by remember { mutableStateOf(existing?.phone.orEmpty()) }
    var receiptFooter by remember {
        mutableStateOf(existing?.receiptFooter ?: "Terima kasih atas kunjungan Anda!")
    }
    var taxPercent by remember {
        mutableStateOf((existing?.taxPercent ?: 0.0).toString())
    }
    var selectedClusterId by remember { mutableStateOf(existing?.clusterId.orEmpty()) }
    var cashTolerance by remember {
        mutableStateOf((existing?.cashToleranceAmount ?: 0.0).toLong().toString())
    }
    var isHeadOffice by remember { mutableStateOf(existing?.isHeadOffice ?: false) }
    var isActive by remember { mutableStateOf(existing?.isActive ?: true) }

    val activeClusters = remember(priceClusters) {
        priceClusters.filter { it.isActive || it.id == existing?.clusterId }
    }

    KasirModalDialog(
        title = if (existing == null) "Tambah Cabang Baru" else "Edit Cabang",
        subtitle = "Setiap cabang memiliki shift, stok, nota, dan cluster harga jual sendiri.",
        onDismiss = onDismiss
    ) {
        KasirTextField(
            value = code,
            onValueChange = { input ->
                code = input.uppercase().filter { it.isLetterOrDigit() || it == '-' || it == '_' }.take(20)
            },
            label = "Kode Cabang*",
            placeholder = "Contoh: PUSAT, JKT01, BDG",
            testTag = "branch_code_input"
        )
        Spacer(Modifier.height(10.dp))
        KasirTextField(
            value = name,
            onValueChange = { name = it },
            label = "Nama Cabang*",
            placeholder = "Contoh: Cabang Sudirman",
            testTag = "branch_name_input"
        )
        Spacer(Modifier.height(10.dp))
        KasirTextField(
            value = address,
            onValueChange = { address = it },
            label = "Alamat Cabang",
            placeholder = "Jl. ..."
        )
        Spacer(Modifier.height(10.dp))
        KasirTextField(
            value = phone,
            onValueChange = { phone = it },
            label = "Telepon Cabang",
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone)
        )
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            KasirTextField(
                value = taxPercent,
                onValueChange = { taxPercent = it },
                label = "PPN Cabang (%)",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.weight(1f)
            )
            KasirTextField(
                value = cashTolerance,
                onValueChange = { cashTolerance = it.filter { c -> c.isDigit() } },
                label = "Toleransi Kas EOD (Rp)",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(Modifier.height(10.dp))
        KasirTextField(
            value = receiptFooter,
            onValueChange = { receiptFooter = it },
            label = "Footer Struk Cabang"
        )
        Spacer(Modifier.height(12.dp))
        Text(
            text = "Cluster Harga (Gross Margin Cabang)",
            style = MaterialTheme.typography.labelLarge,
            color = TextPrimary,
            fontWeight = FontWeight.SemiBold
        )
        Text(
            text = "Harga jual otomatis dihitung: HPP / (1 - Margin%). Kosongkan untuk harga master.",
            style = MaterialTheme.typography.labelSmall,
            color = TextMuted
        )
        Spacer(Modifier.height(6.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
        ) {
            BranchFilterChip(
                label = "Tanpa Cluster (Master)",
                selected = selectedClusterId.isBlank(),
                onClick = { selectedClusterId = "" },
                modifier = Modifier.testTag("branch_cluster_none")
            )
            activeClusters.forEach { cluster ->
                BranchFilterChip(
                    label = "${cluster.name} (${formatMarginPercent(cluster.grossMarginPercent)}%)",
                    selected = selectedClusterId == cluster.id,
                    onClick = { selectedClusterId = cluster.id },
                    modifier = Modifier.testTag("branch_cluster_${cluster.id}")
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Cabang Pusat (Head Office)", style = MaterialTheme.typography.bodyLarge, color = TextPrimary)
                Text("Pusat kendali utama multi-cabang", style = MaterialTheme.typography.bodySmall, color = TextMuted)
            }
            Switch(
                checked = isHeadOffice,
                onCheckedChange = { isHeadOffice = it },
                colors = SwitchDefaults.colors(checkedThumbColor = OnNeonGreen, checkedTrackColor = NeonGreen)
            )
        }
        Spacer(Modifier.height(6.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
        ) {
            Text("Cabang Aktif", style = MaterialTheme.typography.bodyLarge, color = TextPrimary)
            Switch(
                checked = isActive,
                onCheckedChange = { isActive = it },
                colors = SwitchDefaults.colors(checkedThumbColor = OnNeonGreen, checkedTrackColor = NeonGreen)
            )
        }
        Spacer(Modifier.height(16.dp))
        NeonPrimaryButton(
            text = "Simpan Cabang",
            isLoading = isSubmitting,
            onClick = {
                onSave(
                    existing?.id.orEmpty(),
                    code,
                    name,
                    address,
                    phone,
                    receiptFooter,
                    taxPercent.toDoubleOrNull() ?: 0.0,
                    selectedClusterId,
                    isHeadOffice,
                    cashTolerance.toDoubleOrNull() ?: 0.0,
                    isActive
                )
            },
            modifier = Modifier.fillMaxWidth(),
            testTag = "branch_save_button"
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ManagePriceClustersBottomSheet(
    clusters: List<PriceCluster>,
    branches: List<Branch>,
    isLoading: Boolean,
    onAddCluster: () -> Unit,
    onEditCluster: (PriceCluster) -> Unit,
    onDeleteCluster: (PriceCluster) -> Unit,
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
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Cluster Harga (Gross Margin)",
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary
                    )
                    Text(
                        text = "Rumus: Harga Jual = HPP / (1 - Margin%)",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
                NeonPrimaryButton(
                    text = "Tambah",
                    icon = Icons.Rounded.Add,
                    onClick = onAddCluster,
                    testTag = "add_cluster_button"
                )
            }

            Spacer(Modifier.height(12.dp))

            if (isLoading && clusters.isEmpty()) {
                Text("Memuat cluster harga...", color = TextSecondary)
            } else if (clusters.isEmpty()) {
                EmptyStateCard(
                    icon = Icons.Rounded.LocalOffer,
                    title = "Belum Ada Cluster Harga",
                    subtitle = "Buat cluster margin keuntungan (misalnya Cluster Kota 25% atau Cluster Bandara 35%).",
                    actionLabel = "Tambah Cluster",
                    onAction = onAddCluster
                )
            } else {
                clusters.forEach { c ->
                    val linkedBranches = branches.filter { it.clusterId == c.id }
                    GlassCard(
                        highlighted = c.isActive,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = c.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TextPrimary
                                )
                                Text(
                                    text = "Gross Margin: ${formatMarginPercent(c.grossMarginPercent)}% • Bulat: ${formatRoundingLabel(c.roundingStep)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontFamily = JetBrainsMono,
                                    color = NeonGreen
                                )
                                if (c.description.isNotBlank()) {
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = c.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(Modifier.height(6.dp))
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.horizontalScroll(rememberScrollState())
                                ) {
                                    StatusChip(
                                        text = if (c.isActive) "Aktif" else "Nonaktif",
                                        color = if (c.isActive) NeonGreen else DangerRed,
                                        bgColor = if (c.isActive) NeonGreenDim else DangerRedBg
                                    )
                                    if (linkedBranches.isNotEmpty()) {
                                        StatusChip(
                                            text = "Dipakai: ${linkedBranches.joinToString(", ") { it.code.ifBlank { it.name } }}",
                                            color = InfoBlue,
                                            bgColor = InfoBlueBg
                                        )
                                    }
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = { onEditCluster(c) },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("edit_cluster_${c.id}")
                                ) {
                                    Icon(Icons.Rounded.Edit, contentDescription = "Edit cluster", tint = NeonGreen)
                                }
                                IconButton(
                                    onClick = { onDeleteCluster(c) },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("delete_cluster_${c.id}")
                                ) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Hapus cluster", tint = DangerRed)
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
fun PriceClusterFormModal(
    existing: PriceCluster?,
    isSubmitting: Boolean,
    onSave: (
        id: String,
        name: String,
        grossMarginPercent: Double,
        roundingStep: Int,
        description: String,
        isActive: Boolean
    ) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(existing?.name.orEmpty()) }
    var marginText by remember {
        mutableStateOf(
            if (existing != null && existing.grossMarginPercent > 0.0) {
                formatMarginPercent(existing.grossMarginPercent)
            } else ""
        )
    }
    var roundingStep by remember { mutableStateOf(existing?.roundingStep ?: 100) }
    var description by remember { mutableStateOf(existing?.description.orEmpty()) }
    var isActive by remember { mutableStateOf(existing?.isActive ?: true) }

    val parsedMargin = marginText.replace(',', '.').toDoubleOrNull() ?: 0.0
    val previewCluster = remember(parsedMargin, roundingStep, isActive) {
        PriceCluster(
            grossMarginPercent = parsedMargin,
            roundingStep = roundingStep,
            isActive = isActive
        )
    }
    val sample1 = previewCluster.calculateSellPrice(10000.0, 10000.0)
    val sample2 = previewCluster.calculateSellPrice(25000.0, 25000.0)

    KasirModalDialog(
        title = if (existing == null) "Tambah Cluster Harga" else "Edit Cluster Harga",
        subtitle = "Rumus Gross Margin: Harga Jual = Harga Modal / (1 - Margin%).",
        onDismiss = onDismiss
    ) {
        KasirTextField(
            value = name,
            onValueChange = { name = it },
            label = "Nama Cluster*",
            placeholder = "Contoh: Cluster Reguler / Cluster Mall",
            testTag = "cluster_name_input"
        )
        Spacer(Modifier.height(10.dp))
        KasirTextField(
            value = marginText,
            onValueChange = { raw ->
                marginText = raw.filter { it.isDigit() || it == '.' || it == ',' }.take(6)
            },
            label = "Target Gross Margin (%)*",
            placeholder = "Contoh: 25",
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            testTag = "cluster_margin_input"
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = "Pembulatan Harga Jual",
            style = MaterialTheme.typography.labelLarge,
            color = TextPrimary,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(Modifier.height(6.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
        ) {
            listOf(0, 50, 100, 500, 1000).forEach { step ->
                BranchFilterChip(
                    label = formatRoundingLabel(step),
                    selected = roundingStep == step,
                    onClick = { roundingStep = step },
                    modifier = Modifier.testTag("cluster_round_$step")
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        if (parsedMargin > 0.0 && parsedMargin < 99.5) {
            GlassCard(
                highlighted = true,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Simulasi Harga Jual (${formatMarginPercent(parsedMargin)}% GM)",
                    style = MaterialTheme.typography.labelLarge,
                    color = NeonGreen,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "• Modal Rp 10.000 → Jual ${FormatUtils.formatRupiah(sample1)}",
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = JetBrainsMono,
                    color = TextPrimary
                )
                Text(
                    text = "• Modal Rp 25.000 → Jual ${FormatUtils.formatRupiah(sample2)}",
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = JetBrainsMono,
                    color = TextPrimary
                )
            }
            Spacer(Modifier.height(10.dp))
        }
        KasirTextField(
            value = description,
            onValueChange = { description = it },
            label = "Keterangan (Opsional)",
            placeholder = "Contoh: Cabang area pusat kota"
        )
        Spacer(Modifier.height(10.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
        ) {
            Text("Cluster Aktif", style = MaterialTheme.typography.bodyLarge, color = TextPrimary)
            Switch(
                checked = isActive,
                onCheckedChange = { isActive = it },
                colors = SwitchDefaults.colors(checkedThumbColor = OnNeonGreen, checkedTrackColor = NeonGreen)
            )
        }
        Spacer(Modifier.height(16.dp))
        NeonPrimaryButton(
            text = "Simpan Cluster",
            isLoading = isSubmitting,
            onClick = {
                onSave(
                    existing?.id.orEmpty(),
                    name,
                    parsedMargin,
                    roundingStep,
                    description,
                    isActive
                )
            },
            modifier = Modifier.fillMaxWidth(),
            testTag = "cluster_save_button"
        )
    }
}

internal fun formatMarginPercent(value: Double): String {
    if (value <= 0.0) return "0"
    val roundedInt = value.toInt()
    return if (kotlin.math.abs(value - roundedInt) < 0.001) {
        roundedInt.toString()
    } else {
        String.format(java.util.Locale.US, "%.1f", value)
    }
}

private fun formatRoundingLabel(step: Int): String = when {
    step <= 1 -> "Rp 1"
    else -> "Rp ${FormatUtils.formatNumber(step.toDouble())}"
}
