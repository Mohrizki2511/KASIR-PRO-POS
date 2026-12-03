package com.example.util

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothSocket
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Color
import android.os.Build
import androidx.core.content.ContextCompat
import com.example.data.model.BluetoothPrinterConfig
import com.example.data.model.BluetoothPrinterDevice
import com.example.data.model.Customer
import com.example.data.model.Shift
import com.example.data.model.StoreDay
import com.example.data.model.StoreSettings
import com.example.data.model.Supplier
import com.example.data.model.SupplierInvoice
import com.example.data.model.SupplierReturn
import com.example.data.model.Transaction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.nio.charset.Charset
import java.util.UUID

object BluetoothPrinterManager {

    private val SPP_UUID: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")

    private val ESC_INIT = byteArrayOf(0x1B, 0x40)
    private val ESC_ALIGN_LEFT = byteArrayOf(0x1B, 0x61, 0x00)
    private val ESC_ALIGN_CENTER = byteArrayOf(0x1B, 0x61, 0x01)
    private val ESC_BOLD_ON = byteArrayOf(0x1B, 0x45, 0x01)
    private val ESC_BOLD_OFF = byteArrayOf(0x1B, 0x45, 0x00)
    private val ESC_TEXT_NORMAL = byteArrayOf(0x1D, 0x21, 0x00)
    private val ESC_TEXT_DOUBLE_HEIGHT = byteArrayOf(0x1D, 0x21, 0x01)
    private val ESC_CUT_PARTIAL = byteArrayOf(0x1D, 0x56, 0x42, 0x00)

    fun hasConnectPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun isBluetoothAvailable(context: Context): Boolean {
        val manager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        return manager?.adapter != null
    }

    fun isBluetoothEnabled(context: Context): Boolean {
        val manager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        return manager?.adapter?.isEnabled == true
    }

    @SuppressLint("MissingPermission")
    fun getPairedDevices(context: Context): List<BluetoothPrinterDevice> {
        if (!hasConnectPermission(context)) return emptyList()
        val manager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        val adapter = manager?.adapter ?: return emptyList()
        return try {
            adapter.bondedDevices.orEmpty()
                .map { device ->
                    BluetoothPrinterDevice(
                        name = device.name?.takeIf { it.isNotBlank() } ?: "Perangkat Bluetooth",
                        address = device.address.orEmpty()
                    )
                }
                .filter { it.address.isNotBlank() }
                .sortedBy { it.name.lowercase() }
        } catch (_: SecurityException) {
            emptyList()
        } catch (_: Throwable) {
            emptyList()
        }
    }

    suspend fun printReceipt(
        context: Context,
        config: BluetoothPrinterConfig,
        tx: Transaction,
        settings: StoreSettings
    ): Result<Unit> = withContext(Dispatchers.IO) {
        if (!config.isConnected) {
            return@withContext Result.failure(IllegalStateException("Printer Bluetooth belum terhubung."))
        }
        if (!hasConnectPermission(context)) {
            return@withContext Result.failure(IllegalStateException("Izin Bluetooth belum diberikan."))
        }
        val bytes = buildReceiptEscPosBytes(tx, settings, config.paperWidthMm)
        sendBytesToPrinter(context, config.deviceAddress, bytes)
    }

    suspend fun printTestSlip(
        context: Context,
        config: BluetoothPrinterConfig,
        settings: StoreSettings
    ): Result<Unit> = withContext(Dispatchers.IO) {
        if (!config.isConnected) {
            return@withContext Result.failure(IllegalStateException("Printer Bluetooth belum dipilih."))
        }
        if (!hasConnectPermission(context)) {
            return@withContext Result.failure(IllegalStateException("Izin Bluetooth belum diberikan."))
        }
        val bytes = buildTestSlipEscPosBytes(config, settings)
        sendBytesToPrinter(context, config.deviceAddress, bytes)
    }

    suspend fun printShiftReport(
        context: Context,
        config: BluetoothPrinterConfig,
        shift: Shift,
        settings: StoreSettings
    ): Result<Unit> = withContext(Dispatchers.IO) {
        if (!config.isConnected) {
            return@withContext Result.failure(IllegalStateException("Printer Bluetooth belum terhubung."))
        }
        if (!hasConnectPermission(context)) {
            return@withContext Result.failure(IllegalStateException("Izin Bluetooth belum diberikan."))
        }
        val bytes = buildShiftReportEscPosBytes(shift, settings, config.paperWidthMm)
        sendBytesToPrinter(context, config.deviceAddress, bytes)
    }

    suspend fun printCustomerBarcode(
        context: Context,
        config: BluetoothPrinterConfig,
        customer: Customer,
        settings: StoreSettings
    ): Result<Unit> = withContext(Dispatchers.IO) {
        if (!config.isConnected) {
            return@withContext Result.failure(IllegalStateException("Printer Bluetooth belum terhubung."))
        }
        if (!hasConnectPermission(context)) {
            return@withContext Result.failure(IllegalStateException("Izin Bluetooth belum diberikan."))
        }
        val bytes = buildCustomerBarcodeEscPosBytes(customer, settings, config.paperWidthMm)
        sendBytesToPrinter(context, config.deviceAddress, bytes)
    }

    suspend fun printSupplierInvoice(
        context: Context,
        config: BluetoothPrinterConfig,
        invoice: SupplierInvoice,
        settings: StoreSettings,
        supplier: Supplier? = null
    ): Result<Unit> = withContext(Dispatchers.IO) {
        if (!config.isConnected) {
            return@withContext Result.failure(IllegalStateException("Printer Bluetooth belum terhubung."))
        }
        if (!hasConnectPermission(context)) {
            return@withContext Result.failure(IllegalStateException("Izin Bluetooth belum diberikan."))
        }
        val bytes = buildSupplierInvoiceEscPosBytes(invoice, settings, config.paperWidthMm, supplier)
        sendBytesToPrinter(context, config.deviceAddress, bytes)
    }

    suspend fun printSupplierReturn(
        context: Context,
        config: BluetoothPrinterConfig,
        supplierReturn: SupplierReturn,
        settings: StoreSettings,
        supplier: Supplier? = null
    ): Result<Unit> = withContext(Dispatchers.IO) {
        if (!config.isConnected) {
            return@withContext Result.failure(IllegalStateException("Printer Bluetooth belum terhubung."))
        }
        if (!hasConnectPermission(context)) {
            return@withContext Result.failure(IllegalStateException("Izin Bluetooth belum diberikan."))
        }
        val bytes = buildSupplierReturnEscPosBytes(supplierReturn, settings, config.paperWidthMm, supplier)
        sendBytesToPrinter(context, config.deviceAddress, bytes)
    }

    suspend fun printEodReport(
        context: Context,
        config: BluetoothPrinterConfig,
        day: StoreDay,
        settings: StoreSettings
    ): Result<Unit> = withContext(Dispatchers.IO) {
        if (!config.isConnected) {
            return@withContext Result.failure(IllegalStateException("Printer Bluetooth belum terhubung."))
        }
        if (!hasConnectPermission(context)) {
            return@withContext Result.failure(IllegalStateException("Izin Bluetooth belum diberikan."))
        }
        val bytes = buildEodReportEscPosBytes(day, settings, config.paperWidthMm)
        sendBytesToPrinter(context, config.deviceAddress, bytes)
    }

    @SuppressLint("MissingPermission")
    private fun sendBytesToPrinter(
        context: Context,
        macAddress: String,
        payload: ByteArray
    ): Result<Unit> {
        val manager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        val adapter: BluetoothAdapter = manager?.adapter
            ?: return Result.failure(IllegalStateException("Perangkat tidak mendukung Bluetooth."))
        if (!adapter.isEnabled) {
            return Result.failure(IllegalStateException("Bluetooth HP sedang nonaktif. Aktifkan Bluetooth terlebih dahulu."))
        }

        val device = try {
            adapter.getRemoteDevice(macAddress)
        } catch (_: Throwable) {
            return Result.failure(IllegalStateException("Alamat printer tidak valid."))
        }

        try {
            if (adapter.isDiscovering) {
                adapter.cancelDiscovery()
            }
        } catch (_: Throwable) {
        }

        var socket: BluetoothSocket? = null
        return try {
            socket = try {
                device.createRfcommSocketToServiceRecord(SPP_UUID).apply { connect() }
            } catch (_: Throwable) {
                // Fallback for thermal printers requiring insecure RFCOMM SPP
                device.createInsecureRfcommSocketToServiceRecord(SPP_UUID).apply { connect() }
            }

            val out = socket.outputStream
            val chunkSize = 512
            var offset = 0
            while (offset < payload.size) {
                val len = minOf(chunkSize, payload.size - offset)
                out.write(payload, offset, len)
                offset += len
            }
            out.flush()
            Thread.sleep(250L)
            Result.success(Unit)
        } catch (e: Throwable) {
            Result.failure(
                IllegalStateException(
                    "Gagal mencetak ke printer Bluetooth (${e.message ?: "koneksi gagal"}). Pastikan printer menyala."
                )
            )
        } finally {
            try {
                socket?.close()
            } catch (_: Throwable) {
            }
        }
    }

    private fun buildTestSlipEscPosBytes(
        config: BluetoothPrinterConfig,
        settings: StoreSettings
    ): ByteArray {
        val cols = if (config.paperWidthMm >= 80) 48 else 32
        val sep = "-".repeat(cols)
        val charset = Charset.forName("UTF-8")
        val out = ByteArrayOutputStream()

        fun writeText(text: String) {
            out.write(text.toByteArray(charset))
        }

        out.write(ESC_INIT)
        out.write(ESC_ALIGN_CENTER)
        out.write(ESC_BOLD_ON)
        out.write(ESC_TEXT_DOUBLE_HEIGHT)
        writeText("${settings.storeName.ifBlank { "KasirPro POS" }}\n")
        out.write(ESC_TEXT_NORMAL)
        out.write(ESC_BOLD_OFF)
        writeText("TES CETAK PRINTER BLUETOOTH\n")
        out.write(ESC_ALIGN_LEFT)
        writeText("$sep\n")
        writeText(formatTwoCols("Printer", config.deviceName, cols) + "\n")
        writeText(formatTwoCols("Alamat", config.deviceAddress, cols) + "\n")
        writeText(formatTwoCols("Kertas", "${config.paperWidthMm}mm ($cols kol)", cols) + "\n")
        writeText("$sep\n")
        out.write(ESC_ALIGN_CENTER)
        writeText("Koneksi printer berhasil!\n")
        writeText("\n\n\n")
        out.write(ESC_CUT_PARTIAL)
        return out.toByteArray()
    }

    private fun buildReceiptEscPosBytes(
        tx: Transaction,
        settings: StoreSettings,
        paperWidthMm: Int
    ): ByteArray {
        val cols = if (paperWidthMm >= 80) 48 else 32
        val sep = "-".repeat(cols)
        val charset = Charset.forName("UTF-8")
        val out = ByteArrayOutputStream()

        fun writeText(text: String) {
            out.write(text.toByteArray(charset))
        }

        out.write(ESC_INIT)
        out.write(ESC_ALIGN_CENTER)
        out.write(ESC_BOLD_ON)
        out.write(ESC_TEXT_DOUBLE_HEIGHT)
        writeText("${settings.storeName.ifBlank { "KasirPro POS" }}\n")
        out.write(ESC_TEXT_NORMAL)
        out.write(ESC_BOLD_OFF)

        if (settings.storeAddress.isNotBlank()) {
            writeText("${settings.storeAddress}\n")
        }
        if (settings.storePhone.isNotBlank()) {
            writeText("Telp: ${settings.storePhone}\n")
        }

        out.write(ESC_ALIGN_LEFT)
        writeText("$sep\n")
        writeText(formatTwoCols("Nota", tx.invoiceNumber.ifBlank { tx.id }, cols) + "\n")
        writeText(formatTwoCols("Tgl", FormatUtils.formatDateTimeDisplay(tx.createdAt), cols) + "\n")
        writeText(formatTwoCols("Kasir", tx.cashierName.ifBlank { "-" }, cols) + "\n")
        if (tx.customerName.isNotBlank()) {
            writeText(formatTwoCols("Plg", tx.customerName, cols) + "\n")
        }
        if (tx.status.equals("VOID", ignoreCase = true)) {
            out.write(ESC_ALIGN_CENTER)
            out.write(ESC_BOLD_ON)
            writeText("** TRANSAKSI VOID **\n")
            out.write(ESC_BOLD_OFF)
            if (tx.voidReason.isNotBlank()) {
                writeText("${tx.voidReason}\n")
            }
            out.write(ESC_ALIGN_LEFT)
        }

        writeText("$sep\n")
        tx.items.forEach { item ->
            out.write(ESC_BOLD_ON)
            writeText("${item.productName}\n")
            out.write(ESC_BOLD_OFF)
            val left = "${item.qty} x ${FormatUtils.formatRupiah(item.price)}"
            val right = FormatUtils.formatRupiah(item.subtotal)
            writeText(formatTwoCols(left, right, cols) + "\n")
        }
        writeText("$sep\n")

        writeText(formatTwoCols("Subtotal", FormatUtils.formatRupiah(tx.subtotal), cols) + "\n")
        if (tx.discountAmount > 0.0) {
            writeText(formatTwoCols("Diskon", "-${FormatUtils.formatRupiah(tx.discountAmount)}", cols) + "\n")
        }
        if (tx.taxAmount > 0.0) {
            writeText(formatTwoCols("Pajak", FormatUtils.formatRupiah(tx.taxAmount), cols) + "\n")
        }
        if (tx.redeemDiscountAmount > 0.0 || (tx.customerPointsRedeemed ?: 0) > 0) {
            writeText(
                formatTwoCols(
                    "Redeem (${tx.customerPointsRedeemed ?: 0}p)",
                    "-${FormatUtils.formatRupiah(tx.redeemDiscountAmount)}",
                    cols
                ) + "\n"
            )
        }

        out.write(ESC_BOLD_ON)
        writeText(formatTwoCols("TOTAL", FormatUtils.formatRupiah(tx.grandTotal), cols) + "\n")
        out.write(ESC_BOLD_OFF)

        writeText(formatTwoCols("Bayar (${tx.paymentMethod})", FormatUtils.formatRupiah(tx.amountPaid), cols) + "\n")
        writeText(formatTwoCols("Kembali", FormatUtils.formatRupiah(tx.changeAmount), cols) + "\n")

        if (tx.hasCustomerPoints()) {
            writeText("$sep\n")
            writeText(formatTwoCols("Jumlah Poin", "${tx.customerPointsBefore ?: 0} poin", cols) + "\n")
            if ((tx.customerPointsRedeemed ?: 0) > 0 || tx.redeemDiscountAmount > 0.0) {
                writeText(formatTwoCols("Poin Di-redeem", "-${tx.customerPointsRedeemed ?: 0} poin", cols) + "\n")
                writeText(formatTwoCols("Potongan Poin", "-${FormatUtils.formatRupiah(tx.redeemDiscountAmount)}", cols) + "\n")
            }
            writeText(formatTwoCols("Ketambahan Poin", "+${tx.customerPointsEarned ?: 0} poin", cols) + "\n")
            out.write(ESC_BOLD_ON)
            writeText(formatTwoCols("Poin Akhir", "${tx.customerPointsAfter ?: 0} poin", cols) + "\n")
            out.write(ESC_BOLD_OFF)
        }

        if (tx.notes.isNotBlank()) {
            writeText("$sep\n")
            writeText("Cat: ${tx.notes}\n")
        }

        writeText("$sep\n")
        out.write(ESC_ALIGN_CENTER)
        writeText("${settings.receiptFooter.ifBlank { "Terima kasih atas kunjungan Anda!" }}\n")
        writeText("\n\n\n")
        out.write(ESC_CUT_PARTIAL)
        return out.toByteArray()
    }

    private fun buildShiftReportEscPosBytes(
        shift: Shift,
        settings: StoreSettings,
        paperWidthMm: Int
    ): ByteArray {
        val cols = if (paperWidthMm >= 80) 48 else 32
        val sep = "-".repeat(cols)
        val charset = Charset.forName("UTF-8")
        val out = ByteArrayOutputStream()

        fun writeText(text: String) {
            out.write(text.toByteArray(charset))
        }

        out.write(ESC_INIT)
        out.write(ESC_ALIGN_CENTER)
        out.write(ESC_BOLD_ON)
        out.write(ESC_TEXT_DOUBLE_HEIGHT)
        writeText("${settings.storeName.ifBlank { "KasirPro POS" }}\n")
        out.write(ESC_TEXT_NORMAL)
        if (settings.storeAddress.isNotBlank()) {
            out.write(ESC_BOLD_OFF)
            writeText("${settings.storeAddress}\n")
        }
        if (settings.storePhone.isNotBlank()) {
            out.write(ESC_BOLD_OFF)
            writeText("Telp: ${settings.storePhone}\n")
        }
        out.write(ESC_BOLD_ON)
        writeText(
            if (shift.status.equals("CLOSED", ignoreCase = true)) {
                "LAPORAN TUTUP SHIFT\n"
            } else {
                "LAPORAN SHIFT KASIR\n"
            }
        )
        out.write(ESC_BOLD_OFF)

        out.write(ESC_ALIGN_LEFT)
        writeText("$sep\n")
        writeText(formatTwoCols("ID Shift", shift.id, cols) + "\n")
        writeText(formatTwoCols("Kasir", shift.cashierName.ifBlank { "-" }, cols) + "\n")
        writeText(formatTwoCols("Buka", FormatUtils.formatDateTimeDisplay(shift.openedAt), cols) + "\n")
        if (shift.closedAt.isNotBlank()) {
            writeText(formatTwoCols("Tutup", FormatUtils.formatDateTimeDisplay(shift.closedAt), cols) + "\n")
        }
        writeText(formatTwoCols("Status", shift.status, cols) + "\n")

        writeText("$sep\n")
        writeText(formatTwoCols("Modal Awal", FormatUtils.formatRupiah(shift.openingCash), cols) + "\n")
        writeText(formatTwoCols("Total Trx", "${shift.transactionCount}", cols) + "\n")
        writeText(formatTwoCols("Penj. Tunai", FormatUtils.formatRupiah(shift.cashSales), cols) + "\n")
        writeText(formatTwoCols("Non-Tunai", FormatUtils.formatRupiah(shift.nonCashSales), cols) + "\n")
        out.write(ESC_BOLD_ON)
        writeText(formatTwoCols("TOTAL PENJUALAN", FormatUtils.formatRupiah(shift.totalSales), cols) + "\n")
        out.write(ESC_BOLD_OFF)

        writeText("$sep\n")
        writeText(formatTwoCols("Kas Sistem", FormatUtils.formatRupiah(shift.expectedCash), cols) + "\n")
        if (shift.status.equals("CLOSED", ignoreCase = true)) {
            writeText(formatTwoCols("Kas Fisik", FormatUtils.formatRupiah(shift.actualCash), cols) + "\n")
            out.write(ESC_BOLD_ON)
            writeText(formatTwoCols("Selisih Kas", FormatUtils.formatRupiah(shift.cashDifference), cols) + "\n")
            out.write(ESC_BOLD_OFF)
        }

        if (shift.notes.isNotBlank()) {
            writeText("$sep\n")
            writeText("Cat: ${shift.notes}\n")
        }

        writeText("$sep\n")
        out.write(ESC_ALIGN_CENTER)
        writeText("Dicetak: ${FormatUtils.formatDateTimeDisplay(FormatUtils.nowIsoString())}\n")
        writeText("\n\n\n")
        out.write(ESC_CUT_PARTIAL)
        return out.toByteArray()
    }

    private fun buildCustomerBarcodeEscPosBytes(
        customer: Customer,
        settings: StoreSettings,
        paperWidthMm: Int
    ): ByteArray {
        val cols = if (paperWidthMm >= 80) 48 else 32
        val dotsWidth = if (paperWidthMm >= 80) 576 else 384
        val sep = "-".repeat(cols)
        val charset = Charset.forName("UTF-8")
        val out = ByteArrayOutputStream()
        val barcodeValue = customer.id.ifBlank { customer.clientId ?: customer.name }

        fun writeText(text: String) {
            out.write(text.toByteArray(charset))
        }

        out.write(ESC_INIT)
        out.write(ESC_ALIGN_CENTER)
        out.write(ESC_BOLD_ON)
        out.write(ESC_TEXT_DOUBLE_HEIGHT)
        writeText("${settings.storeName.ifBlank { "KasirPro POS" }}\n")
        out.write(ESC_TEXT_NORMAL)
        writeText("KARTU BARCODE PELANGGAN\n")
        out.write(ESC_BOLD_OFF)
        out.write(ESC_ALIGN_LEFT)
        writeText("$sep\n")

        out.write(ESC_ALIGN_CENTER)
        out.write(ESC_BOLD_ON)
        writeText("${customer.name}\n")
        out.write(ESC_BOLD_OFF)
        if (customer.phone.isNotBlank()) {
            writeText("HP: ${customer.phone}\n")
        }
        writeText("Poin: ${customer.loyaltyPoints} poin\n\n")

        val barcodeBmp = BarcodeGenerator.generateCode128Bitmap(
            content = barcodeValue,
            targetWidthPx = dotsWidth,
            heightPx = 110
        )
        out.write(encodeBitmapEscPosRaster(barcodeBmp))
        barcodeBmp.recycle()

        out.write(ESC_ALIGN_CENTER)
        out.write(ESC_BOLD_ON)
        writeText("\n$barcodeValue\n")
        out.write(ESC_BOLD_OFF)
        writeText("Scan barcode ini saat transaksi\n")
        writeText("\n\n\n")
        out.write(ESC_CUT_PARTIAL)
        return out.toByteArray()
    }

    private fun buildSupplierInvoiceEscPosBytes(
        invoice: SupplierInvoice,
        settings: StoreSettings,
        paperWidthMm: Int,
        supplier: Supplier? = null
    ): ByteArray {
        val cols = if (paperWidthMm >= 80) 48 else 32
        val sep = "-".repeat(cols)
        val charset = Charset.forName("UTF-8")
        val out = ByteArrayOutputStream()

        fun writeText(text: String) {
            out.write(text.toByteArray(charset))
        }

        out.write(ESC_INIT)
        out.write(ESC_ALIGN_CENTER)
        out.write(ESC_BOLD_ON)
        out.write(ESC_TEXT_DOUBLE_HEIGHT)
        writeText("${settings.storeName.ifBlank { "KasirPro POS" }}\n")
        out.write(ESC_TEXT_NORMAL)
        out.write(ESC_BOLD_OFF)
        if (settings.storeAddress.isNotBlank()) {
            writeText("${settings.storeAddress}\n")
        }
        if (settings.storePhone.isNotBlank()) {
            writeText("Telp: ${settings.storePhone}\n")
        }
        out.write(ESC_BOLD_ON)
        writeText("BUKTI TERIMA FAKTUR PEMBELIAN\n")
        out.write(ESC_BOLD_OFF)

        out.write(ESC_ALIGN_LEFT)
        writeText("$sep\n")
        writeText(formatTwoCols("No.Faktur", invoice.invoiceNumber.ifBlank { invoice.id }, cols) + "\n")
        writeText(formatTwoCols("ID Doc", invoice.id, cols) + "\n")
        writeText(
            formatTwoCols(
                "Tgl",
                FormatUtils.apiDateToDisplay(invoice.invoiceDate.ifBlank { invoice.createdAt }),
                cols
            ) + "\n"
        )
        writeText(formatTwoCols("Supplier", invoice.supplierName.ifBlank { invoice.supplierId }, cols) + "\n")
        if (supplier != null && supplier.phone.isNotBlank()) {
            writeText(formatTwoCols("Telp Sup", supplier.phone, cols) + "\n")
        }
        writeText(formatTwoCols("Penerima", invoice.createdBy.ifBlank { "-" }, cols) + "\n")

        writeText("$sep\n")
        invoice.items.forEach { item ->
            out.write(ESC_BOLD_ON)
            writeText("${item.productName}\n")
            out.write(ESC_BOLD_OFF)
            val left = "+${item.qty} ${item.unit} x ${FormatUtils.formatRupiah(item.costPrice)}"
            val right = FormatUtils.formatRupiah(item.subtotal)
            writeText(formatTwoCols(left, right, cols) + "\n")
        }
        writeText("$sep\n")

        writeText(formatTwoCols("Jml SKU", "${invoice.items.size} SKU", cols) + "\n")
        writeText(formatTwoCols("Total Qty", "+${invoice.totalQty} unit", cols) + "\n")
        out.write(ESC_BOLD_ON)
        writeText(formatTwoCols("TOTAL FAKTUR", FormatUtils.formatRupiah(invoice.totalAmount), cols) + "\n")
        out.write(ESC_BOLD_OFF)
        if (invoice.recordAsExpense) {
            writeText(formatTwoCols("Pengeluaran", invoice.expenseId.ifBlank { "Tercatat" }, cols) + "\n")
        }

        if (invoice.notes.isNotBlank()) {
            writeText("$sep\n")
            writeText("Cat: ${invoice.notes}\n")
        }

        writeText("$sep\n")
        out.write(ESC_ALIGN_CENTER)
        writeText("Barang telah diterima dengan baik.\n")
        writeText("Dicetak: ${FormatUtils.formatDateTimeDisplay(FormatUtils.nowIsoString())}\n")
        writeText("\n\n\n")
        out.write(ESC_CUT_PARTIAL)
        return out.toByteArray()
    }

    private fun buildSupplierReturnEscPosBytes(
        supplierReturn: SupplierReturn,
        settings: StoreSettings,
        paperWidthMm: Int,
        supplier: Supplier? = null
    ): ByteArray {
        val cols = if (paperWidthMm >= 80) 48 else 32
        val sep = "-".repeat(cols)
        val charset = Charset.forName("UTF-8")
        val out = ByteArrayOutputStream()

        fun writeText(text: String) {
            out.write(text.toByteArray(charset))
        }

        out.write(ESC_INIT)
        out.write(ESC_ALIGN_CENTER)
        out.write(ESC_BOLD_ON)
        out.write(ESC_TEXT_DOUBLE_HEIGHT)
        writeText("${settings.storeName.ifBlank { "KasirPro POS" }}\n")
        out.write(ESC_TEXT_NORMAL)
        out.write(ESC_BOLD_OFF)
        if (settings.storeAddress.isNotBlank()) {
            writeText("${settings.storeAddress}\n")
        }
        if (settings.storePhone.isNotBlank()) {
            writeText("Telp: ${settings.storePhone}\n")
        }
        out.write(ESC_BOLD_ON)
        writeText("BUKTI RETUR BARANG SUPPLIER\n")
        out.write(ESC_BOLD_OFF)

        out.write(ESC_ALIGN_LEFT)
        writeText("$sep\n")
        writeText(formatTwoCols("No.Retur", supplierReturn.returnNumber.ifBlank { supplierReturn.id }, cols) + "\n")
        if (supplierReturn.invoiceNumber.isNotBlank()) {
            writeText(formatTwoCols("Ref Faktur", supplierReturn.invoiceNumber, cols) + "\n")
        }
        writeText(
            formatTwoCols(
                "Tgl Retur",
                FormatUtils.apiDateToDisplay(supplierReturn.returnDate.ifBlank { supplierReturn.createdAt }),
                cols
            ) + "\n"
        )
        writeText(formatTwoCols("Supplier", supplierReturn.supplierName.ifBlank { supplierReturn.supplierId }, cols) + "\n")
        if (supplier != null && supplier.phone.isNotBlank()) {
            writeText(formatTwoCols("Telp Sup", supplier.phone, cols) + "\n")
        }
        writeText(formatTwoCols("Petugas", supplierReturn.createdBy.ifBlank { "-" }, cols) + "\n")
        writeText("Alasan: ${supplierReturn.reason.ifBlank { "-" }}\n")

        writeText("$sep\n")
        supplierReturn.items.forEach { item ->
            out.write(ESC_BOLD_ON)
            writeText("${item.productName}\n")
            out.write(ESC_BOLD_OFF)
            val left = "-${item.qty} ${item.unit} x ${FormatUtils.formatRupiah(item.costPrice)}"
            val right = FormatUtils.formatRupiah(item.subtotal)
            writeText(formatTwoCols(left, right, cols) + "\n")
        }
        writeText("$sep\n")

        writeText(formatTwoCols("Jml SKU", "${supplierReturn.items.size} SKU", cols) + "\n")
        writeText(formatTwoCols("Total Qty", "-${supplierReturn.totalQty} unit", cols) + "\n")
        out.write(ESC_BOLD_ON)
        writeText(formatTwoCols("TOTAL RETUR", FormatUtils.formatRupiah(supplierReturn.totalAmount), cols) + "\n")
        out.write(ESC_BOLD_OFF)
        if (supplierReturn.recordAsExpenseRefund) {
            writeText(formatTwoCols("Refund Biaya", supplierReturn.expenseId.ifBlank { "Tercatat" }, cols) + "\n")
        }

        if (supplierReturn.notes.isNotBlank()) {
            writeText("$sep\n")
            writeText("Cat: ${supplierReturn.notes}\n")
        }

        writeText("$sep\n")
        out.write(ESC_ALIGN_CENTER)
        writeText("Barang retur telah diserahkan.\n")
        writeText("Dicetak: ${FormatUtils.formatDateTimeDisplay(FormatUtils.nowIsoString())}\n")
        writeText("\n\n\n")
        out.write(ESC_CUT_PARTIAL)
        return out.toByteArray()
    }

    private fun buildEodReportEscPosBytes(
        day: StoreDay,
        settings: StoreSettings,
        paperWidthMm: Int
    ): ByteArray {
        val cols = if (paperWidthMm >= 80) 48 else 32
        val sep = "-".repeat(cols)
        val charset = Charset.forName("UTF-8")
        val out = ByteArrayOutputStream()

        fun writeText(text: String) {
            out.write(text.toByteArray(charset))
        }

        out.write(ESC_INIT)
        out.write(ESC_ALIGN_CENTER)
        out.write(ESC_BOLD_ON)
        out.write(ESC_TEXT_DOUBLE_HEIGHT)
        writeText("${settings.storeName.ifBlank { "KasirPro POS" }}\n")
        out.write(ESC_TEXT_NORMAL)
        out.write(ESC_BOLD_OFF)
        if (day.branchName.isNotBlank()) {
            writeText("Cabang: ${day.branchName}\n")
        }
        out.write(ESC_BOLD_ON)
        writeText("LAPORAN TUTUP TOKO (EOD)\n")
        out.write(ESC_BOLD_OFF)

        out.write(ESC_ALIGN_LEFT)
        writeText("$sep\n")
        writeText(formatTwoCols("Tgl Bisnis", FormatUtils.apiDateToDisplay(day.businessDate), cols) + "\n")
        writeText(formatTwoCols("Status EOD", day.eodStatus, cols) + "\n")
        writeText(formatTwoCols("Buka (SOD)", "${day.openedBy} (${FormatUtils.formatDateTimeDisplay(day.openedAt)})", cols) + "\n")
        if (day.closedAt.isNotBlank()) {
            writeText(formatTwoCols("Tutup (EOD)", "${day.closedBy} (${FormatUtils.formatDateTimeDisplay(day.closedAt)})", cols) + "\n")
        }

        writeText("$sep\n")
        writeText(formatTwoCols("Trx Sukses", "${day.totalTxCount} nota", cols) + "\n")
        if (day.voidTxCount > 0) {
            writeText(formatTwoCols("Trx Void", "${day.voidTxCount} (${FormatUtils.formatRupiah(day.voidTxAmount)})", cols) + "\n")
        }
        writeText(formatTwoCols("Gross Sales", FormatUtils.formatRupiah(day.grossSales), cols) + "\n")
        if (day.totalDiscount > 0.0 || day.totalRedeemDiscount > 0.0) {
            writeText(formatTwoCols("Diskon+Poin", "-${FormatUtils.formatRupiah(day.totalDiscount + day.totalRedeemDiscount)}", cols) + "\n")
        }
        if (day.totalTax > 0.0) {
            writeText(formatTwoCols("Pajak", FormatUtils.formatRupiah(day.totalTax), cols) + "\n")
        }
        out.write(ESC_BOLD_ON)
        writeText(formatTwoCols("NET SALES", FormatUtils.formatRupiah(day.netSales), cols) + "\n")
        out.write(ESC_BOLD_OFF)
        writeText(formatTwoCols("Laba Kotor", FormatUtils.formatRupiah(day.grossProfit), cols) + "\n")

        writeText("$sep\n")
        writeText(formatTwoCols("Tunai", FormatUtils.formatRupiah(day.cashSales), cols) + "\n")
        writeText(formatTwoCols("QRIS", FormatUtils.formatRupiah(day.qrisSales), cols) + "\n")
        writeText(formatTwoCols("Transfer", FormatUtils.formatRupiah(day.transferSales), cols) + "\n")
        writeText(formatTwoCols("Debit", FormatUtils.formatRupiah(day.debitSales), cols) + "\n")

        writeText("$sep\n")
        writeText(formatTwoCols("Modal Brankas", FormatUtils.formatRupiah(day.openingSafeCash), cols) + "\n")
        writeText(formatTwoCols("Modal Shift", FormatUtils.formatRupiah(day.totalShiftOpeningCash), cols) + "\n")
        writeText(formatTwoCols("Setoran/Drop", "-${FormatUtils.formatRupiah(day.safeDropsTotal)}", cols) + "\n")
        writeText(formatTwoCols("Biaya OPEX", "-${FormatUtils.formatRupiah(day.cashExpensesTotal)}", cols) + "\n")
        writeText(formatTwoCols("Kas Sistem", FormatUtils.formatRupiah(day.expectedCash), cols) + "\n")
        writeText(formatTwoCols("Kas Aktual", FormatUtils.formatRupiah(day.actualCash), cols) + "\n")
        out.write(ESC_BOLD_ON)
        writeText(formatTwoCols("Selisih Kas", FormatUtils.formatRupiah(day.cashVariance), cols) + "\n")
        out.write(ESC_BOLD_OFF)
        writeText(formatTwoCols("Selisih NonTunai", FormatUtils.formatRupiah(day.nonCashVariance), cols) + "\n")
        if (day.varianceReason.isNotBlank()) {
            writeText("Ket Selisih: ${day.varianceReason}\n")
        }
        if (day.notes.isNotBlank()) {
            writeText("Catatan: ${day.notes}\n")
        }

        writeText("$sep\n")
        out.write(ESC_ALIGN_CENTER)
        writeText("Kunci Hari Bisnis: ${if (day.isLocked) "TERKUNCI" else "TERBUKA"}\n")
        writeText("Dicetak: ${FormatUtils.formatDateTimeDisplay(FormatUtils.nowIsoString())}\n")
        writeText("\n\n\n")
        out.write(ESC_CUT_PARTIAL)
        return out.toByteArray()
    }

    /**
     * Encodes an ARGB Bitmap into ESC/POS GS v 0 raster bit image bytes.
     */
    private fun encodeBitmapEscPosRaster(bitmap: Bitmap): ByteArray {
        val w = bitmap.width
        val h = bitmap.height
        val widthBytes = (w + 7) / 8
        val out = ByteArrayOutputStream(8 + widthBytes * h)
        // GS v 0 m xL xH yL yH
        out.write(0x1D)
        out.write(0x76)
        out.write(0x30)
        out.write(0x00)
        out.write(widthBytes and 0xFF)
        out.write((widthBytes shr 8) and 0xFF)
        out.write(h and 0xFF)
        out.write((h shr 8) and 0xFF)

        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)

        for (y in 0 until h) {
            val rowOffset = y * w
            for (byteIdx in 0 until widthBytes) {
                var b = 0
                for (bit in 0 until 8) {
                    val x = byteIdx * 8 + bit
                    if (x < w) {
                        val c = pixels[rowOffset + x]
                        val lum = (Color.red(c) * 299 + Color.green(c) * 587 + Color.blue(c) * 114) / 1000
                        if (lum < 128) {
                            b = b or (1 shl (7 - bit))
                        }
                    }
                }
                out.write(b)
            }
        }
        return out.toByteArray()
    }

    private fun formatTwoCols(left: String, right: String, width: Int): String {
        val cleanLeft = left.replace("\n", " ").trim()
        val cleanRight = right.replace("\n", " ").trim()
        val minGap = 1
        if (cleanLeft.length + minGap + cleanRight.length <= width) {
            val spaces = width - cleanLeft.length - cleanRight.length
            return cleanLeft + " ".repeat(spaces) + cleanRight
        }
        val maxLeft = (width - cleanRight.length - minGap).coerceAtLeast(1)
        val trimmedLeft = if (cleanLeft.length > maxLeft) cleanLeft.take(maxLeft) else cleanLeft
        val spaces = (width - trimmedLeft.length - cleanRight.length).coerceAtLeast(1)
        return trimmedLeft + " ".repeat(spaces) + cleanRight
    }
}
