package com.example.util

import com.example.data.model.BranchReturn
import com.example.data.model.DcBadStockEntry
import com.example.data.model.DcMasterPo
import com.example.data.model.PurchaseOrder
import com.example.data.model.StockTransfer
import com.example.data.model.StoreDay
import com.example.data.model.Supplier
import com.example.data.model.SupplierInvoice
import com.example.data.model.SupplierReturn

sealed interface DocumentPrintTarget {
    val label: String

    data class StoreDayDoc(val storeDay: StoreDay) : DocumentPrintTarget {
        override val label: String
            get() = "EOD ${FormatUtils.apiDateToDisplay(storeDay.businessDate)}"
    }

    data class PurchaseOrderDoc(val po: PurchaseOrder) : DocumentPrintTarget {
        override val label: String
            get() = buildString {
                append(po.poNumber.ifBlank { po.id })
                if (po.isBklPo || po.status == "BKL_DRAFT_SUPPLIER" || po.poType.contains("BKL", true)) {
                    append(" [BKL]")
                } else {
                    append(" [DC]")
                }
            }
    }

    data class StockTransferDoc(val transfer: StockTransfer) : DocumentPrintTarget {
        override val label: String
            get() = transfer.transferNumber.ifBlank { transfer.id }
    }

    data class DcMasterPoDoc(val masterPo: DcMasterPo) : DocumentPrintTarget {
        override val label: String
            get() = masterPo.masterPoNumber.ifBlank { masterPo.id }
    }

    data class BranchReturnDoc(val branchReturn: BranchReturn) : DocumentPrintTarget {
        override val label: String
            get() = "${branchReturn.returnNumber.ifBlank { branchReturn.id }} (${branchReturn.returnCode})"
    }

    data class SupplierInvoiceDoc(
        val invoice: SupplierInvoice,
        val supplier: Supplier? = null
    ) : DocumentPrintTarget {
        override val label: String
            get() = invoice.invoiceNumber.ifBlank { invoice.id }
    }

    data class SupplierReturnDoc(
        val supplierReturn: SupplierReturn,
        val supplier: Supplier? = null
    ) : DocumentPrintTarget {
        override val label: String
            get() = supplierReturn.returnNumber.ifBlank { supplierReturn.id }
    }

    data class BadStockDisposalDoc(
        val entry: DcBadStockEntry
    ) : DocumentPrintTarget {
        override val label: String
            get() = if (entry.status.equals("CLAIMED_SUPPLIER", ignoreCase = true)) {
                "Klaim ${entry.id}"
            } else {
                "Musnah ${entry.id}"
            }
    }
}

data class DocLineItem(
    val sku: String = "",
    val title: String,
    val subtitle: String = "",
    val qtyText: String,
    val unit: String = "",
    val unitPriceText: String = "",
    val subtotalText: String = ""
)

data class DocSectionRow(
    val label: String,
    val value: String,
    val isBold: Boolean = false
)

data class PrintableLogisticsDoc(
    val categoryTitle: String,
    val docNumber: String,
    val filePrefix: String,
    val badgeText: String,
    val accentHex: String,
    val softBgHex: String,
    val metaRows: List<Pair<String, String>>,
    val itemsTitle: String = "Rincian Barang",
    val itemQtyHeader: String = "Qty",
    val itemPriceHeader: String = "Harga/HPP",
    val itemSubtotalHeader: String = "Subtotal",
    val items: List<DocLineItem> = emptyList(),
    val sections: List<Pair<String, List<DocSectionRow>>> = emptyList(),
    val summaryRows: List<DocSectionRow> = emptyList(),
    val notes: String = "",
    val signatures: List<String> = listOf("Dibuat Oleh", "Diperiksa / Gudang", "Penerima")
)

object LogisticsDocumentMapper {

    fun mapStoreDay(day: StoreDay): PrintableLogisticsDoc {
        val statusLabel = when {
            day.eodStatus.equals("PENDING_SYNC", ignoreCase = true) || day.isPendingSync -> "PENDING SYNC"
            day.isLocked -> "TERKUNCI (FINAL)"
            day.eodStatus.equals("REOPENED", ignoreCase = true) -> "DIBUKA ULANG"
            else -> day.eodStatus
        }
        val netDiscounts = day.totalDiscount + day.totalRedeemDiscount
        return PrintableLogisticsDoc(
            categoryTitle = "LAPORAN TUTUP HARI TOKO (END OF DAY)",
            docNumber = "EOD-${day.businessDate.ifBlank { day.id }}",
            filePrefix = "Laporan_EOD",
            badgeText = statusLabel,
            accentHex = "#065F46",
            softBgHex = "#ECFDF5",
            metaRows = listOfNotNull(
                "Cabang" to day.branchName.ifBlank { day.branchId.ifBlank { "-" } },
                "Tanggal Bisnis" to FormatUtils.apiDateToDisplay(day.businessDate),
                "SOD Oleh" to "${day.openedBy.ifBlank { "-" }} (${FormatUtils.formatDateTimeDisplay(day.openedAt)})",
                "EOD Oleh" to "${day.closedBy.ifBlank { "-" }} (${FormatUtils.formatDateTimeDisplay(day.closedAt)})",
                day.autoPoNumber.takeIf { it.isNotBlank() }?.let {
                    "Auto PO EOD" to "$it (${day.autoPoItemCount} SKU)"
                }
            ),
            sections = listOf(
                "Rekap Penjualan & Laba" to listOf(
                    DocSectionRow("Total Transaksi", "${day.totalTxCount} nota (Void: ${day.voidTxCount}x)"),
                    DocSectionRow("Penjualan Kotor", FormatUtils.formatRupiah(day.grossSales)),
                    DocSectionRow("Diskon + Redeem Poin", "-${FormatUtils.formatRupiah(netDiscounts)}"),
                    DocSectionRow("Pajak / PPN", FormatUtils.formatRupiah(day.totalTax)),
                    DocSectionRow("Omzet Bersih (Net Sales)", FormatUtils.formatRupiah(day.netSales), isBold = true),
                    DocSectionRow("Total HPP", FormatUtils.formatRupiah(day.totalCost)),
                    DocSectionRow("Laba Kotor", FormatUtils.formatRupiah(day.grossProfit), isBold = true)
                ),
                "Rincian Pembayaran & Kas" to listOf(
                    DocSectionRow("Penjualan Tunai", FormatUtils.formatRupiah(day.cashSales)),
                    DocSectionRow("QRIS (Sistem / Aktual)", "${FormatUtils.formatRupiah(day.qrisSales)} / ${FormatUtils.formatRupiah(day.actualQrisSettlement)}"),
                    DocSectionRow("Transfer (Sistem / Aktual)", "${FormatUtils.formatRupiah(day.transferSales)} / ${FormatUtils.formatRupiah(day.actualTransferSettlement)}"),
                    DocSectionRow("Debit (Sistem / Aktual)", "${FormatUtils.formatRupiah(day.debitSales)} / ${FormatUtils.formatRupiah(day.actualDebitSettlement)}"),
                    DocSectionRow("Modal Brankas Awal (SOD)", FormatUtils.formatRupiah(day.openingSafeCash)),
                    DocSectionRow("Total Modal Shift Kasir", FormatUtils.formatRupiah(day.totalShiftOpeningCash)),
                    DocSectionRow("Safe Drop / Setor Bank", "-${FormatUtils.formatRupiah(day.safeDropsTotal)}"),
                    DocSectionRow("Pengeluaran / OPEX Kas", "-${FormatUtils.formatRupiah(day.cashExpensesTotal)}")
                )
            ),
            summaryRows = listOfNotNull(
                DocSectionRow("Kas Sistem (Expected)", FormatUtils.formatRupiah(day.expectedCash)),
                DocSectionRow("Kas Fisik Aktual", FormatUtils.formatRupiah(day.actualCash), isBold = true),
                DocSectionRow("Selisih Kas", FormatUtils.formatRupiah(day.cashVariance), isBold = true),
                DocSectionRow("Selisih Non-Tunai", FormatUtils.formatRupiah(day.nonCashVariance)),
                day.varianceReason.takeIf { it.isNotBlank() }?.let {
                    DocSectionRow("Alasan Selisih", it)
                }
            ),
            notes = day.notes,
            signatures = listOf("Kasir / Admin Shift", "Kepala Toko", "Owner / Pusat")
        )
    }

    fun mapPurchaseOrder(po: PurchaseOrder): PrintableLogisticsDoc {
        val isBkl = po.isBklPo ||
            po.status.equals("BKL_DRAFT_SUPPLIER", ignoreCase = true) ||
            po.poType.contains("BKL", ignoreCase = true)
        val isReceived = po.status.equals("RECEIVED", ignoreCase = true)
        val title = when {
            isBkl && isReceived -> "BUKTI RECEIPT PO BKL (KIRIM LANGSUNG SUPPLIER)"
            isBkl -> "DRAFT PO BKL CABANG KE SUPPLIER"
            po.poType.equals("AUTO_EOD", ignoreCase = true) -> "DRAFT PO OTOMATIS EOD KE DC"
            else -> "PURCHASE ORDER (PO) CABANG KE DC"
        }
        val statusText = when (po.status.uppercase()) {
            "BKL_DRAFT_SUPPLIER" -> "DRAFT BKL -> SUPPLIER"
            "SUBMITTED" -> "DIAJUKAN KE DC"
            "CONSOLIDATED_TO_DC" -> "GABUNG PO INDUK"
            "READY_TO_DISPATCH" -> "SIAP KIRIM DC"
            "APPROVED_IN_TRANSIT" -> "DALAM PERJALANAN"
            "RECEIVED" -> "DITERIMA / RECEIPT"
            else -> po.status
        }
        return PrintableLogisticsDoc(
            categoryTitle = title,
            docNumber = po.poNumber.ifBlank { po.id },
            filePrefix = if (isBkl) "PO_BKL" else "PO_Cabang",
            badgeText = statusText,
            accentHex = if (isBkl) "#B45309" else "#1D4ED8",
            softBgHex = if (isBkl) "#FFFBEB" else "#EFF6FF",
            metaRows = listOfNotNull(
                "Cabang Pemesan" to po.branchName.ifBlank { po.branchId },
                (if (isBkl) "Supplier Tujuan" else "Tujuan / Supplier") to po.supplierName.ifBlank { if (isBkl) "Supplier BKL" else "Distributor Center (DC)" },
                "Tanggal PO" to FormatUtils.apiDateToDisplay(po.poDate.ifBlank { po.businessDate }),
                "Tipe PO" to when (po.poType.uppercase()) {
                    "AUTO_EOD_BKL" -> "Auto EOD (BKL Langsung Supplier)"
                    "MANUAL_BKL" -> "Manual (BKL Langsung Supplier)"
                    "AUTO_EOD" -> "Auto EOD (Pusat / DC)"
                    else -> "Manual (Pusat / DC)"
                },
                "Dibuat Oleh" to "${po.createdBy.ifBlank { "-" }} (${FormatUtils.formatDateTimeDisplay(po.createdAt)})",
                po.masterPoNumber.takeIf { it.isNotBlank() }?.let { "PO Induk DC" to it },
                po.transferNumber.takeIf { it.isNotBlank() }?.let { "No. Kiriman DC" to it },
                po.receivedAt.takeIf { it.isNotBlank() }?.let { "Receipt Cabang" to "${po.receivedBy} ($it)" }
            ),
            itemsTitle = "Daftar Barang Pesanan (${po.items.size} SKU)",
            items = po.items.map { item ->
                DocLineItem(
                    sku = item.sku.ifBlank { item.productId },
                    title = item.productName,
                    subtitle = "PKM ${item.pkmQty} • Stok ${item.currentStock} • Transit ${item.inTransitQty} • Minor ${item.minorQty}",
                    qtyText = item.orderedQty.toString(),
                    unit = item.unit,
                    unitPriceText = FormatUtils.formatRupiah(item.unitCostPrice),
                    subtotalText = FormatUtils.formatRupiah(item.estimatedSubtotal)
                )
            },
            summaryRows = listOf(
                DocSectionRow("Jumlah SKU", "${po.items.size} SKU"),
                DocSectionRow("Total Unit Dipesan", "${po.totalOrderedQty} unit", isBold = true),
                DocSectionRow("Estimasi Total Nilai", FormatUtils.formatRupiah(po.totalEstimatedAmount), isBold = true)
            ),
            notes = listOfNotNull(
                po.notes.takeIf { it.isNotBlank() },
                po.belowMinNoteWarning.takeIf { it.isNotBlank() }?.let { "Info Minimal Order: $it" }
            ).joinToString("\n"),
            signatures = if (isBkl) listOf("Admin Cabang", "Driver / Sales Supplier", "Kepala Toko")
            else listOf("Admin Cabang", "Admin DC / Pusat", "Penerima")
        )
    }

    fun mapStockTransfer(transfer: StockTransfer): PrintableLogisticsDoc {
        val isReceived = transfer.status.equals("RECEIVED", ignoreCase = true)
        val isCancelled = transfer.status.equals("CANCELLED", ignoreCase = true)
        val title = when {
            isReceived -> "BUKTI RECEIPT KIRIMAN DC / TRANSFER STOK"
            isCancelled -> "PEMBATALAN DRAFT KIRIMAN DC"
            else -> "DRAFT KIRIMAN DC / SURAT JALAN STOK"
        }
        val statusText = when (transfer.status.uppercase()) {
            "IN_TRANSIT" -> "DRAFT • STOK RESERVED"
            "RECEIVED" -> "SUDAH RECEIPT CABANG"
            else -> "DIBATALKAN"
        }
        return PrintableLogisticsDoc(
            categoryTitle = title,
            docNumber = transfer.transferNumber.ifBlank { transfer.id },
            filePrefix = if (isReceived) "Receipt_Kiriman_DC" else "Draft_Kiriman_DC",
            badgeText = statusText,
            accentHex = if (isReceived) "#065F46" else if (isCancelled) "#B91C1C" else "#1D4ED8",
            softBgHex = if (isReceived) "#ECFDF5" else if (isCancelled) "#FEF2F2" else "#EFF6FF",
            metaRows = listOfNotNull(
                "Gudang Pengirim" to transfer.sourceBranchName.ifBlank { transfer.sourceBranchId },
                "Cabang Tujuan" to transfer.targetBranchName.ifBlank { transfer.targetBranchId },
                "Tanggal Kiriman" to FormatUtils.apiDateToDisplay(transfer.transferDate),
                transfer.sourcePoNumber.takeIf { it.isNotBlank() }?.let { "Referensi PO Cabang" to it },
                "Dikirim Oleh" to "${transfer.dispatchedBy.ifBlank { "-" }} (${FormatUtils.formatDateTimeDisplay(transfer.dispatchedAt)})",
                transfer.receivedAt.takeIf { it.isNotBlank() }?.let {
                    "Receipt Cabang" to "${transfer.receivedBy.ifBlank { "-" }} (${FormatUtils.formatDateTimeDisplay(it)})"
                },
                transfer.cancelledAt.takeIf { it.isNotBlank() }?.let {
                    "Dibatalkan" to "${transfer.cancelledBy}: ${transfer.cancelReason}"
                }
            ),
            itemsTitle = "Daftar Barang Kiriman (${transfer.items.size} SKU)",
            items = transfer.items.map { item ->
                DocLineItem(
                    sku = item.sku.ifBlank { item.productId },
                    title = item.productName,
                    qtyText = item.qty.toString(),
                    unit = item.unit,
                    unitPriceText = FormatUtils.formatRupiah(item.costPrice),
                    subtotalText = FormatUtils.formatRupiah(item.subtotal)
                )
            },
            summaryRows = listOf(
                DocSectionRow("Jumlah SKU", "${transfer.items.size} SKU"),
                DocSectionRow("Total Qty Kiriman", "${transfer.totalQty} unit", isBold = true),
                DocSectionRow("Total Nilai HPP", FormatUtils.formatRupiah(transfer.totalValue), isBold = true)
            ),
            notes = transfer.notes,
            signatures = listOf("Admin DC / Pengirim", "Ekspedisi / Kurir", "Penerima Cabang")
        )
    }

    fun mapDcMasterPo(masterPo: DcMasterPo): PrintableLogisticsDoc {
        val isReceived = masterPo.status.equals("RECEIVED", ignoreCase = true)
        val title = when {
            isReceived -> "FAKTUR RECEIPT PO INDUK / BUFFER DC"
            masterPo.poType.equals("BUFFER", ignoreCase = true) -> "DRAFT PO BUFFER GUDANG DC"
            else -> "DRAFT PO INDUK GABUNGAN DC"
        }
        val statusText = when (masterPo.status.uppercase()) {
            "DRAFT" -> "DRAFT PO DC"
            "SENT_TO_SUPPLIER" -> "DIKIRIM KE SUPPLIER"
            "RECEIVED" -> "RECEIPT MASUK STOK DC"
            else -> masterPo.status
        }
        return PrintableLogisticsDoc(
            categoryTitle = title,
            docNumber = masterPo.masterPoNumber.ifBlank { masterPo.id },
            filePrefix = if (isReceived) "Faktur_Receipt_DC" else "PO_Induk_DC",
            badgeText = statusText,
            accentHex = if (isReceived) "#065F46" else "#1D4ED8",
            softBgHex = if (isReceived) "#ECFDF5" else "#EFF6FF",
            metaRows = listOfNotNull(
                "Gudang DC" to masterPo.dcBranchName.ifBlank { "Distributor Center" },
                "Supplier" to masterPo.supplierName.ifBlank { masterPo.supplierId },
                "Tanggal PO" to FormatUtils.apiDateToDisplay(masterPo.poDate),
                masterPo.supplierInvoiceNumber.takeIf { it.isNotBlank() }?.let { "No. Faktur Supplier" to it },
                masterPo.linkedBranchPoNumbers.takeIf { it.isNotEmpty() }?.let {
                    "PO Cabang Terkait" to it.joinToString(", ")
                },
                "Dibuat Oleh" to "${masterPo.createdBy.ifBlank { "-" }} (${FormatUtils.formatDateTimeDisplay(masterPo.createdAt)})",
                masterPo.receivedAt.takeIf { it.isNotBlank() }?.let {
                    "Receipt Stok DC" to "${masterPo.receivedBy.ifBlank { "-" }} (${FormatUtils.formatDateTimeDisplay(it)})"
                }
            ),
            itemsTitle = if (isReceived) "Rincian Receipt Faktur DC (${masterPo.items.size} SKU)" else "Daftar Item PO DC (${masterPo.items.size} SKU)",
            itemQtyHeader = if (isReceived) "Rcv/Req" else "Req",
            items = masterPo.items.map { item ->
                val qtyDisplay = if (isReceived) "${item.receivedQty}/${item.requestedQty}" else item.requestedQty.toString()
                DocLineItem(
                    sku = item.sku.ifBlank { item.productId },
                    title = item.productName,
                    subtitle = if (item.isAddedOnReceipt) "Tambahan saat Receipt Faktur" else item.notes,
                    qtyText = qtyDisplay,
                    unit = item.unit,
                    unitPriceText = FormatUtils.formatRupiah(item.unitCostPrice),
                    subtotalText = FormatUtils.formatRupiah(item.subtotal)
                )
            },
            summaryRows = listOf(
                DocSectionRow("Total Qty Dipesan", "${masterPo.totalRequestedQty} unit"),
                DocSectionRow("Total Qty Diterima", "${masterPo.totalReceivedQty} unit", isBold = true),
                DocSectionRow("Total Nilai Faktur / Estimasi", FormatUtils.formatRupiah(masterPo.totalAmount), isBold = true)
            ),
            notes = masterPo.notes,
            signatures = listOf("Admin Gudang DC", "Driver Supplier", "Kepala DC / Owner")
        )
    }

    fun mapBranchReturn(ret: BranchReturn): PrintableLogisticsDoc {
        val statusText = when (ret.status.uppercase()) {
            "PENDING_BTA_AUTH" -> "MENUNGGU IZIN BTA >24J"
            "DRAFT_AT_DC" -> "DRAFT RETUR DI DC"
            "REJECTED_DRAFT_TO_STORE" -> "TOLAK RETUR KE TOKO"
            "DISPUTED_BACK_TO_DC" -> "SENGKETA KEMBALI KE DC"
            "BL_SAVED_AT_BRANCH" -> "BL DISIMPAN DI CABANG"
            "RECEIVED_AT_DC" -> "RECEIPT RETUR DI DC"
            "RESOLVED_STORE_ACCEPTED" -> "TOLAK RETUR DITERIMA TOKO"
            "OWNER_RESOLVED_DC_WIN" -> "PUTUSAN OWNER: DC MENANG"
            "OWNER_RESOLVED_STORE_WIN" -> "PUTUSAN OWNER: TOKO MENANG"
            else -> ret.status
        }
        val title = when (ret.status.uppercase()) {
            "RECEIVED_AT_DC", "OWNER_RESOLVED_STORE_WIN" -> "BUKTI RECEIPT RETUR CABANG DI DC (${ret.returnCode})"
            "REJECTED_DRAFT_TO_STORE" -> "NOTA TOLAK RETUR DC KE CABANG (${ret.returnCode})"
            "BL_SAVED_AT_BRANCH" -> "BERITA ACARA BARANG LEBIH (BL) CABANG"
            else -> "NOTA / DRAFT RETUR CABANG KE DC (${ret.returnCode})"
        }
        val isRed = ret.returnCode in setOf("BRP", "BKE") || ret.status == "REJECTED_DRAFT_TO_STORE"
        return PrintableLogisticsDoc(
            categoryTitle = title,
            docNumber = ret.returnNumber.ifBlank { ret.id },
            filePrefix = "Retur_${ret.returnCode}",
            badgeText = statusText,
            accentHex = if (isRed) "#B91C1C" else "#1D4ED8",
            softBgHex = if (isRed) "#FEF2F2" else "#EFF6FF",
            metaRows = listOfNotNull(
                "Cabang Pengirim" to ret.branchName.ifBlank { ret.branchId },
                "Tujuan DC" to ret.dcBranchName.ifBlank { "Distributor Center (DC)" },
                "Kode & Jenis" to when (ret.returnCode.uppercase()) {
                    "BTA" -> "BTA - Barang Tidak Ada (1x24 jam)"
                    "BRP" -> "BRP - Barang Rusak Pengiriman (Bad Stock DC)"
                    "BL" -> "BL - Barang Lebih (${if (ret.blCondition == "SAVE_AT_BRANCH") "Simpan Cabang" else "Retur ke DC"})"
                    "BKE" -> "BKE - Barang Expired (Bad Stock DC)"
                    else -> ret.returnCode
                },
                "Tanggal Retur" to FormatUtils.apiDateToDisplay(ret.returnDate),
                "Ref. Faktur Draft" to ret.refTransferNumber.ifBlank { "Tanpa Referensi (BKE Expired)" },
                "Dibuat Oleh" to "${ret.createdBy.ifBlank { "-" }} (${FormatUtils.formatDateTimeDisplay(ret.createdAt)})",
                ret.btaAuthorizedBy.takeIf { it.isNotBlank() }?.let {
                    "Otorisasi BTA >24J" to "$it (${FormatUtils.formatDateTimeDisplay(ret.btaAuthorizedAt)})"
                },
                ret.dcDecisionBy.takeIf { it.isNotBlank() }?.let {
                    "Keputusan DC" to "$it (${FormatUtils.formatDateTimeDisplay(ret.dcDecisionAt)})"
                },
                ret.dcRejectReason.takeIf { it.isNotBlank() }?.let { "Alasan Tolak DC" to it },
                ret.storeDisputeReason.takeIf { it.isNotBlank() }?.let { "Sanggahan Toko" to it },
                ret.ownerResolvedBy.takeIf { it.isNotBlank() }?.let {
                    "Putusan Owner" to "$it: ${ret.ownerResolveNote}"
                }
            ),
            itemsTitle = "Item Retur (${ret.items.size} SKU)",
            items = ret.items.map { item ->
                DocLineItem(
                    sku = item.sku.ifBlank { item.productId },
                    title = item.productName,
                    subtitle = item.reason,
                    qtyText = item.qty.toString(),
                    unit = item.unit,
                    unitPriceText = FormatUtils.formatRupiah(item.unitCostPrice),
                    subtotalText = FormatUtils.formatRupiah(item.subtotal)
                )
            },
            summaryRows = listOf(
                DocSectionRow("Jumlah SKU Retur", "${ret.items.size} SKU"),
                DocSectionRow("Total Qty Retur", "${ret.totalQty} unit", isBold = true),
                DocSectionRow("Total Nilai HPP", FormatUtils.formatRupiah(ret.totalCostValue), isBold = true)
            ),
            notes = ret.notes,
            signatures = listOf("Admin Cabang", "Kurir / Pengantar", "Admin DC / Owner")
        )
    }

    fun mapBadStockDisposal(entry: DcBadStockEntry): PrintableLogisticsDoc {
        val isClaim = entry.status.equals("CLAIMED_SUPPLIER", ignoreCase = true)
        return PrintableLogisticsDoc(
            categoryTitle = if (isClaim) {
                "BUKTI KLAIM BAD STOCK KE SUPPLIER"
            } else {
                "BERITA ACARA PEMUSNAHAN BAD STOCK"
            },
            docNumber = entry.id.ifBlank { entry.sourceReturnNumber },
            filePrefix = if (isClaim) "Klaim_BadStock" else "Musnah_BadStock",
            badgeText = if (isClaim) "KLAIM SUPPLIER" else "DIMUSNAHKAN",
            accentHex = if (isClaim) "#1D4ED8" else "#B91C1C",
            softBgHex = if (isClaim) "#EFF6FF" else "#FEF2F2",
            metaRows = listOfNotNull(
                "No. Dokumen" to entry.id,
                "Asal Cabang Retur" to entry.sourceBranchName.ifBlank { entry.sourceBranchId },
                "No. Retur Cabang" to "${entry.sourceReturnNumber} (${entry.returnCode})",
                entry.refTransferNumber.takeIf { it.isNotBlank() }?.let { "Ref Kiriman DC" to it },
                "Diproses Oleh" to entry.resolvedBy.ifBlank { entry.createdBy.ifBlank { "-" } },
                "Waktu Proses" to FormatUtils.formatDateTimeDisplay(entry.resolvedAt.ifBlank { entry.createdAt })
            ),
            itemsTitle = "Item Bad Stock",
            items = listOf(
                DocLineItem(
                    sku = entry.sku.ifBlank { entry.productId },
                    title = entry.productName,
                    subtitle = entry.reason,
                    qtyText = entry.qty.toString(),
                    unit = entry.unit,
                    unitPriceText = FormatUtils.formatRupiah(entry.unitCostPrice),
                    subtotalText = FormatUtils.formatRupiah(entry.totalLossCost)
                )
            ),
            summaryRows = listOf(
                DocSectionRow("Kode Retur", entry.returnCode),
                DocSectionRow("Total Qty", "${entry.qty} ${entry.unit}", isBold = true),
                DocSectionRow("Estimasi Nilai HPP", FormatUtils.formatRupiah(entry.totalLossCost), isBold = true)
            ),
            notes = entry.dispositionNotes.ifBlank { entry.reason },
            signatures = if (isClaim) {
                listOf("Admin DC / Gudang", "Saksi / Manager", "Perwakilan Supplier")
            } else {
                listOf("Admin DC / Gudang", "Saksi Pemusnahan", "Owner / Manager")
            }
        )
    }
}
