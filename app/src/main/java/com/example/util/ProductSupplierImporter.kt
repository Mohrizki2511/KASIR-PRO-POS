package com.example.util

import android.content.Context
import android.net.Uri
import com.example.data.model.Product
import com.example.data.model.ProductUnitOption
import com.example.data.model.Supplier
import com.example.data.model.WholesaleTier
import com.example.data.repository.ImportProductPayload
import com.example.data.repository.ImportSupplierPayload
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.ByteArrayInputStream
import java.io.File
import java.io.InputStream
import java.nio.charset.StandardCharsets
import java.util.zip.ZipInputStream

data class ParsedTabularSheet(
    val sheetName: String,
    val rows: List<List<String>>
)

data class ImportPreviewResult(
    val products: List<ImportProductPayload>,
    val suppliers: List<ImportSupplierPayload>,
    val newProductCount: Int,
    val existingProductCount: Int,
    val newSupplierCount: Int,
    val existingSupplierCount: Int,
    val mappedRelationCount: Int,
    val errors: List<String>,
    val warnings: List<String>,
    val sourceSummary: String
)

object ProductSupplierImporter {

    private val PRODUCT_HEADERS = listOf(
        "SKU/Barcode",
        "Nama Produk",
        "Kategori",
        "Satuan Dasar",
        "Harga Modal",
        "Harga Jual",
        "Stok Awal",
        "Min Stok",
        "Status Aktif",
        "Nama Supplier",
        "Satuan Tambahan",
        "Harga Grosir",
        "BKL (Ya/Tidak)",
        "Minor Order",
        "PKM",
        "Min Display Rak",
        "Max Rak Gudang",
        "Lead Time (Hari)",
        "Safety Stock (Hari)",
        "Shelf Life (Hari)",
        "Min Item Order",
        "Skip Bawah Minor"
    )

    private val SUPPLIER_HEADERS = listOf(
        "Nama Supplier",
        "Telepon",
        "Alamat",
        "Catatan",
        "Daftar SKU"
    )

    private val SAMPLE_PRODUCT_ROWS = listOf(
        listOf(
            "8990001001", "Indomie Goreng Original", "Makanan", "pcs",
            "2600", "3500", "120", "24", "TRUE",
            "PT Sinar Pangan", "Dus=40@132000", "5@3300;10@3150",
            "FALSE", "10", "60", "15", "120", "2", "1", "180", "10", "FALSE"
        ),
        listOf(
            "8990001002", "Roti Tawar Segar (Contoh BKL)", "Makanan", "bungkus",
            "11000", "15000", "24", "6", "TRUE",
            "CV Roti Nusantara", "", "",
            "TRUE", "4", "16", "6", "30", "1", "1", "5", "4", "FALSE"
        )
    )

    private val SAMPLE_SUPPLIER_ROWS = listOf(
        listOf(
            "PT Sinar Pangan", "081234567890", "Jl. Industri No. 12",
            "Tempo 14 hari", "8990001001"
        ),
        listOf(
            "CV Roti Nusantara", "085299887766", "Jl. Merdeka No. 8",
            "Supplier BKL Kirim Langsung", "8990001002"
        )
    )

    fun generateMultiSheetTemplateXlsx(context: Context): File {
        val sheets = listOf(
            ExcelWorksheetData(
                sheetName = "Produk",
                headers = PRODUCT_HEADERS,
                rows = SAMPLE_PRODUCT_ROWS.map { row ->
                    row.mapIndexed { idx, value ->
                        val num = if (idx in 4..7 || idx in 13..20) value.toDoubleOrNull() else null
                        ExportCell(text = value, numericValue = num)
                    }
                }
            ),
            ExcelWorksheetData(
                sheetName = "Supplier",
                headers = SUPPLIER_HEADERS,
                rows = SAMPLE_SUPPLIER_ROWS.map { row ->
                    row.map { value -> ExportCell(text = value) }
                }
            )
        )
        return ReportExporter.generateMultiSheetExcelFile(
            context = context,
            fileNamePrefix = "Template_Impor_Produk_Supplier_KasirPro",
            sheets = sheets,
            dateSuffix = FormatUtils.todayDateKey()
        )
    }

    fun generateProductCsvTemplate(context: Context): File {
        return writeCsvTemplate(
            context = context,
            fileName = "Template_Produk_KasirPro.csv",
            headers = PRODUCT_HEADERS,
            rows = SAMPLE_PRODUCT_ROWS
        )
    }

    fun generateSupplierCsvTemplate(context: Context): File {
        return writeCsvTemplate(
            context = context,
            fileName = "Template_Supplier_KasirPro.csv",
            headers = SUPPLIER_HEADERS,
            rows = SAMPLE_SUPPLIER_ROWS
        )
    }

    private fun writeCsvTemplate(
        context: Context,
        fileName: String,
        headers: List<String>,
        rows: List<List<String>>
    ): File {
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(exportDir, fileName)
        val sb = StringBuilder()
        sb.append('\uFEFF')
        fun esc(raw: String): String {
            val need = raw.contains(',') || raw.contains('"') || raw.contains('\n') || raw.contains('\r')
            return if (need) "\"${raw.replace("\"", "\"\"")}\"" else raw
        }
        sb.append(headers.joinToString(",") { esc(it) }).append("\r\n")
        rows.forEach { row ->
            sb.append(row.joinToString(",") { esc(it) }).append("\r\n")
        }
        file.writeText(sb.toString(), StandardCharsets.UTF_8)
        return file
    }

    fun parseUriAndBuildPreview(
        context: Context,
        productUri: Uri?,
        supplierUri: Uri?,
        existingProducts: List<Product>,
        existingSuppliers: List<Supplier>
    ): ImportPreviewResult {
        val productSheets = productUri?.let { readSheetsFromUri(context, it) }.orEmpty()
        val supplierSheets = supplierUri?.let { readSheetsFromUri(context, it) }.orEmpty()

        val selectedProductSheet = when {
            productSheets.isEmpty() -> null
            else -> productSheets.firstOrNull { isLikelyProductSheet(it) } ?: productSheets.first()
        }

        // If user uploads a multi-sheet .xlsx in Product slot and leaves Supplier slot empty, auto-detect Supplier sheet
        val selectedSupplierSheet = when {
            supplierSheets.isNotEmpty() ->
                supplierSheets.firstOrNull { isLikelySupplierSheet(it) } ?: supplierSheets.first()
            productSheets.size > 1 ->
                productSheets.firstOrNull { sheet ->
                    sheet !== selectedProductSheet && isLikelySupplierSheet(sheet)
                }
            else -> null
        }

        val errors = mutableListOf<String>()
        val warnings = mutableListOf<String>()

        val parsedProducts = if (selectedProductSheet != null) {
            parseProductSheet(selectedProductSheet, errors, warnings)
        } else emptyList()

        val parsedSuppliers = if (selectedSupplierSheet != null) {
            parseSupplierSheet(selectedSupplierSheet, errors)
        } else emptyList()

        val existingSkus = existingProducts
            .mapNotNull { it.sku.trim().lowercase().takeIf { s -> s.isNotBlank() } }
            .toSet()
        val importedSkus = parsedProducts
            .mapNotNull { it.sku.trim().lowercase().takeIf { s -> s.isNotBlank() } }
            .toSet()
        val allKnownSkus = existingSkus + importedSkus

        var newProdCount = 0
        var existingProdCount = 0
        parsedProducts.forEach { p ->
            val skuKey = p.sku.trim().lowercase()
            if (skuKey.isNotBlank() && skuKey in existingSkus) {
                existingProdCount++
            } else {
                newProdCount++
            }
        }

        // Collect all supplier names + relations
        val existingSupNames = existingSuppliers.map { it.name.trim().lowercase() }.toSet()
        val allSupplierNames = linkedSetOf<String>()
        val relationPairs = linkedSetOf<Pair<String, String>>()

        parsedSuppliers.forEach { sup ->
            val supKey = sup.name.trim().lowercase()
            if (supKey.isNotBlank()) {
                allSupplierNames.add(supKey)
                sup.linkedSkus.forEach { rawSku ->
                    val skuKey = rawSku.trim().lowercase()
                    if (skuKey.isNotBlank()) {
                        if (skuKey in allKnownSkus) {
                            relationPairs.add(supKey to skuKey)
                        } else {
                            warnings.add("SKU \"$rawSku\" pada supplier \"${sup.name}\" belum ditemukan di daftar produk/katalog.")
                        }
                    }
                }
            }
        }

        parsedProducts.forEach { prod ->
            val supKey = prod.supplierName.trim().lowercase()
            val skuKey = prod.sku.trim().lowercase()
            if (supKey.isNotBlank()) {
                allSupplierNames.add(supKey)
                if (skuKey.isNotBlank()) {
                    relationPairs.add(supKey to skuKey)
                }
            }
        }

        val newSupCount = allSupplierNames.count { it !in existingSupNames }
        val existingSupCount = allSupplierNames.count { it in existingSupNames }

        val bklCount = parsedProducts.count { it.isBkl }
        val nonBklCount = parsedProducts.size - bklCount
        val pkmConfiguredCount = parsedProducts.count { it.pkmQty > 0 }
        val summary = buildString {
            append("${parsedProducts.size} produk")
            if (parsedProducts.isNotEmpty()) append(" ($nonBklCount DC / $bklCount BKL)")
            if (pkmConfiguredCount > 0) append(" • $pkmConfiguredCount PKM")
            if (allSupplierNames.isNotEmpty()) append(" • ${allSupplierNames.size} supplier")
            if (relationPairs.isNotEmpty()) append(" • ${relationPairs.size} relasi SKU")
        }

        return ImportPreviewResult(
            products = parsedProducts,
            suppliers = parsedSuppliers,
            newProductCount = newProdCount,
            existingProductCount = existingProdCount,
            newSupplierCount = newSupCount,
            existingSupplierCount = existingSupCount,
            mappedRelationCount = relationPairs.size,
            errors = errors.take(25),
            warnings = warnings.distinct().take(25),
            sourceSummary = summary
        )
    }

    private fun isLikelyProductSheet(sheet: ParsedTabularSheet): Boolean {
        val nameLower = sheet.sheetName.trim().lowercase()
        if (nameLower.contains("produk") || nameLower.contains("product")) return true
        val header = sheet.rows.firstOrNull().orEmpty().map { normalizeHeader(it) }
        return header.any { it in setOf("hargajual", "sellprice", "namaproduk", "stok", "stokawal") }
    }

    private fun isLikelySupplierSheet(sheet: ParsedTabularSheet): Boolean {
        val nameLower = sheet.sheetName.trim().lowercase()
        if (nameLower.contains("supplier") || nameLower.contains("pemasok")) return true
        val header = sheet.rows.firstOrNull().orEmpty().map { normalizeHeader(it) }
        return header.any { it in setOf("daftarsku", "telepon", "alamat") } &&
            header.none { it in setOf("hargajual", "sellprice", "hargamodal") }
    }

    private fun parseProductSheet(
        sheet: ParsedTabularSheet,
        errors: MutableList<String>,
        warnings: MutableList<String>
    ): List<ImportProductPayload> {
        if (sheet.rows.size < 2) {
            errors.add("Sheet Produk kosong atau tidak memiliki baris data.")
            return emptyList()
        }
        val headers = sheet.rows.first().map { normalizeHeader(it) }

        fun findCol(vararg keys: String, excludeContains: String? = null): Int {
            val exact = headers.indexOfFirst { h -> keys.any { k -> h == k } }
            if (exact >= 0) return exact
            return headers.indexOfFirst { h ->
                (excludeContains == null || !h.contains(excludeContains)) &&
                    keys.any { k -> h.contains(k) }
            }
        }

        val colSku = findCol("skubarcode", "sku", "barcode", "kodebarang", "kode")
        val colName = findCol("namaproduk", "namabarang", "productname", "nama")
        val colCategory = findCol("kategori", "category")
        val colUnit = findCol("satuandasar", "satuan", "unit")
        val colCost = findCol("hargamodal", "hpp", "modal", "costprice", "cost")
        val colSell = findCol("hargajual", "sellprice", "harga", "price")
        val colStock = findCol("stokawal", "stok", "stock", "qty")
        val colMinStock = findCol("minstok", "stokmin", "minstock")
        val colActive = findCol("statusaktif", "aktif", "isactive", "status")
        val colSupplier = findCol("namasupplier", "supplier", "pemasok")
        val colExtraUnits = findCol("satuantambahan", "multisatuan", "additionalunits")
        val colWholesale = findCol("hargagrosir", "grosir", "wholesaletiers", "wholesale")
        val colBkl = findCol("bklyatidak", "isbkl", "bkl", "barangkhususlokal", "baranglangsung")
        val colMinor = findCol("minororder", "kelipatanminor", "minorqty", "minor", excludeContains = "skip")
        val colPkm = findCol("pkm", "pkmqty", "kapasitaspkm")
        val colDisplayMin = findCol("mindisplayrak", "mindisplay", "displaymincapacity", "displaymin")
        val colMaxCap = findCol("maxrakgudang", "maxstockcapacity", "maxgudang", "maxrak", "maxstok")
        val colLeadTime = findCol("leadtimehari", "leadtimedays", "leadtime")
        val colSafetyStock = findCol("safetystockhari", "safetystockdays", "safetystock")
        val colShelfLife = findCol("shelflifehari", "shelflifedays", "shelflife", "masasimpan")
        val colMinItemOrder = findCol("minitemorder", "minitemorderqty", "minorder")
        val colSkipBelowMinor = findCol("skipbawahminor", "skipbelowminor")

        if (colName < 0) {
            errors.add("Kolom \"Nama Produk\" tidak ditemukan pada file produk.")
            return emptyList()
        }
        if (colSell < 0) {
            errors.add("Kolom \"Harga Jual\" tidak ditemukan pada file produk.")
            return emptyList()
        }

        val results = mutableListOf<ImportProductPayload>()
        val seenSkus = mutableSetOf<String>()

        for (rIdx in 1 until sheet.rows.size) {
            val row = sheet.rows[rIdx]
            if (row.all { it.isBlank() }) continue
            val rowNum = rIdx + 1
            fun cell(col: Int): String = if (col in row.indices) row[col].trim() else ""

            val name = cell(colName)
            if (name.isBlank()) {
                errors.add("Produk baris $rowNum: Nama produk wajib diisi.")
                continue
            }
            val sku = cell(colSku)
            val sellPrice = parseFlexibleMoney(cell(colSell))
            if (sellPrice == null || sellPrice < 0.0) {
                errors.add("Produk baris $rowNum ($name): Harga jual tidak valid.")
                continue
            }
            val costPrice = cell(colCost).let { raw ->
                if (raw.isBlank()) 0.0 else parseFlexibleMoney(raw) ?: run {
                    errors.add("Produk baris $rowNum ($name): Harga modal tidak valid.")
                    return@let -1.0
                }
            }
            if (costPrice < 0.0) continue

            val stock = cell(colStock).let { raw ->
                if (raw.isBlank()) 0 else parseFlexibleInt(raw) ?: run {
                    errors.add("Produk baris $rowNum ($name): Stok awal harus angka bulat.")
                    return@let -1
                }
            }
            if (stock < 0) continue

            val minStock = cell(colMinStock).let { raw ->
                if (raw.isBlank()) 5 else (parseFlexibleInt(raw) ?: 5).coerceAtLeast(0)
            }
            val unit = cell(colUnit).ifBlank { "pcs" }
            val category = cell(colCategory).ifBlank { "Umum" }
            val isActive = cell(colActive).let { raw ->
                if (raw.isBlank()) true
                else raw.lowercase() in setOf("true", "1", "ya", "yes", "aktif", "active")
            }
            val supplierName = cell(colSupplier)
            val additionalUnits = parseAdditionalUnitsSpec(cell(colExtraUnits), warnings, rowNum)
            val wholesaleTiers = parseWholesaleTiersSpec(cell(colWholesale), warnings, rowNum)
            val isBkl = cell(colBkl).let { raw ->
                if (raw.isBlank()) false
                else raw.lowercase() in setOf("true", "1", "ya", "yes", "y", "bkl")
            }
            val minorQty = cell(colMinor).let { raw ->
                if (raw.isBlank()) 1 else (parseFlexibleInt(raw) ?: 1).coerceAtLeast(1)
            }
            val pkmQty = cell(colPkm).let { raw ->
                if (raw.isBlank()) 0 else (parseFlexibleInt(raw) ?: 0).coerceAtLeast(0)
            }
            val displayMinCapacity = cell(colDisplayMin).let { raw ->
                if (raw.isBlank()) 0 else (parseFlexibleInt(raw) ?: 0).coerceAtLeast(0)
            }
            val maxStockCapacity = cell(colMaxCap).let { raw ->
                if (raw.isBlank()) 0 else (parseFlexibleInt(raw) ?: 0).coerceAtLeast(0)
            }
            val leadTimeDays = cell(colLeadTime).let { raw ->
                if (raw.isBlank()) 2 else (parseFlexibleInt(raw) ?: 2).coerceIn(1, 60)
            }
            val safetyStockDays = cell(colSafetyStock).let { raw ->
                if (raw.isBlank()) 1 else (parseFlexibleInt(raw) ?: 1).coerceIn(0, 30)
            }
            val shelfLifeDays = cell(colShelfLife).let { raw ->
                if (raw.isBlank()) 0 else (parseFlexibleInt(raw) ?: 0).coerceAtLeast(0)
            }
            val minItemOrderQty = cell(colMinItemOrder).let { raw ->
                if (raw.isBlank()) 1 else (parseFlexibleInt(raw) ?: 1).coerceAtLeast(1)
            }
            val skipBelowMinor = cell(colSkipBelowMinor).let { raw ->
                if (raw.isBlank()) false
                else raw.lowercase() in setOf("true", "1", "ya", "yes", "y")
            }

            if (sku.isNotBlank()) {
                val skuKey = sku.lowercase()
                if (!seenSkus.add(skuKey)) {
                    warnings.add("Duplikat SKU \"$sku\" di file produk baris $rowNum — baris terakhir akan menimpa sebelumnya.")
                }
            }

            results.add(
                ImportProductPayload(
                    sku = sku,
                    name = name,
                    category = category,
                    unit = unit,
                    costPrice = costPrice,
                    sellPrice = sellPrice,
                    stock = stock,
                    minStock = minStock,
                    isActive = isActive,
                    supplierName = supplierName,
                    additionalUnits = additionalUnits,
                    wholesaleTiers = wholesaleTiers,
                    isBkl = isBkl,
                    minorQty = minorQty,
                    displayMinCapacity = displayMinCapacity,
                    maxStockCapacity = maxStockCapacity,
                    pkmQty = pkmQty,
                    leadTimeDays = leadTimeDays,
                    safetyStockDays = safetyStockDays,
                    shelfLifeDays = shelfLifeDays,
                    minItemOrderQty = minItemOrderQty,
                    skipBelowMinor = skipBelowMinor
                )
            )
        }
        return results
    }

    private fun parseSupplierSheet(
        sheet: ParsedTabularSheet,
        errors: MutableList<String>
    ): List<ImportSupplierPayload> {
        if (sheet.rows.size < 2) {
            return emptyList()
        }
        val headers = sheet.rows.first().map { normalizeHeader(it) }
        fun findCol(vararg keys: String): Int {
            return headers.indexOfFirst { h -> keys.any { k -> h == k || h.contains(k) } }
        }

        val colName = findCol("namasupplier", "supplier", "pemasok", "nama", "name")
        val colPhone = findCol("telepon", "telp", "nohp", "hp", "phone", "wa")
        val colAddress = findCol("alamat", "address")
        val colNotes = findCol("catatan", "notes", "keterangan")
        val colSkus = findCol("daftarsku", "sku", "daftarbarang", "kodeproduk", "product")

        if (colName < 0) {
            errors.add("Kolom \"Nama Supplier\" tidak ditemukan pada file supplier.")
            return emptyList()
        }

        val results = mutableListOf<ImportSupplierPayload>()
        for (rIdx in 1 until sheet.rows.size) {
            val row = sheet.rows[rIdx]
            if (row.all { it.isBlank() }) continue
            fun cell(col: Int): String = if (col in row.indices) row[col].trim() else ""

            val name = cell(colName)
            if (name.isBlank()) {
                errors.add("Supplier baris ${rIdx + 1}: Nama supplier wajib diisi.")
                continue
            }
            val rawSkus = cell(colSkus)
            val skus = rawSkus
                .split(';', ',', '\n', '|')
                .map { it.trim() }
                .filter { it.isNotBlank() }
                .distinct()

            results.add(
                ImportSupplierPayload(
                    name = name,
                    phone = cell(colPhone),
                    address = cell(colAddress),
                    notes = cell(colNotes),
                    linkedSkus = skus
                )
            )
        }
        return results
    }

    /**
     * Format: `Pack=12@57000;Dus=24@110000` or with optional barcode: `Pack=12@57000|899123`
     */
    private fun parseAdditionalUnitsSpec(
        raw: String,
        warnings: MutableList<String>,
        rowNum: Int
    ): List<ProductUnitOption> {
        if (raw.isBlank()) return emptyList()
        val list = mutableListOf<ProductUnitOption>()
        raw.split(';').forEach { part ->
            val trimmed = part.trim()
            if (trimmed.isBlank()) return@forEach
            val eqIdx = trimmed.indexOf('=')
            val atIdx = trimmed.indexOf('@')
            if (eqIdx <= 0 || atIdx <= eqIdx + 1) {
                warnings.add("Baris $rowNum: format Satuan Tambahan \"$trimmed\" diabaikan (gunakan Satuan=Isi@Harga, mis. Dus=24@110000).")
                return@forEach
            }
            val unitName = trimmed.substring(0, eqIdx).trim()
            val factor = trimmed.substring(eqIdx + 1, atIdx).trim().toIntOrNull()
            val rightPart = trimmed.substring(atIdx + 1).trim()
            val pipeIdx = rightPart.indexOf('|')
            val priceStr = if (pipeIdx >= 0) rightPart.substring(0, pipeIdx).trim() else rightPart
            val barcode = if (pipeIdx >= 0) rightPart.substring(pipeIdx + 1).trim() else ""
            val price = parseFlexibleMoney(priceStr)
            if (unitName.isBlank() || factor == null || factor < 2 || price == null || price < 0.0) {
                warnings.add("Baris $rowNum: nilai Satuan Tambahan \"$trimmed\" tidak valid (konversi min. 2).")
            } else {
                list.add(
                    ProductUnitOption(
                        unitName = unitName,
                        conversionFactor = factor,
                        sellPrice = price,
                        barcode = barcode
                    )
                )
            }
        }
        return list
    }

    /**
     * Format: `5@3300;10@3150`
     */
    private fun parseWholesaleTiersSpec(
        raw: String,
        warnings: MutableList<String>,
        rowNum: Int
    ): List<WholesaleTier> {
        if (raw.isBlank()) return emptyList()
        val list = mutableListOf<WholesaleTier>()
        raw.split(';').forEach { part ->
            val trimmed = part.trim()
            if (trimmed.isBlank()) return@forEach
            val atIdx = trimmed.indexOf('@')
            if (atIdx <= 0) {
                warnings.add("Baris $rowNum: format Harga Grosir \"$trimmed\" diabaikan (gunakan MinQty@Harga, mis. 5@3300).")
                return@forEach
            }
            val minQty = trimmed.substring(0, atIdx).trim().toIntOrNull()
            val price = parseFlexibleMoney(trimmed.substring(atIdx + 1).trim())
            if (minQty == null || minQty < 2 || price == null || price <= 0.0) {
                warnings.add("Baris $rowNum: nilai Harga Grosir \"$trimmed\" tidak valid (minQty >= 2).")
            } else {
                list.add(WholesaleTier(minQty = minQty, unitPrice = price))
            }
        }
        return list.sortedBy { it.minQty }
    }

    private fun normalizeHeader(raw: String): String {
        return raw.trim()
            .lowercase()
            .replace("\uFEFF", "")
            .replace(Regex("[^a-z0-9]"), "")
    }

    private fun parseFlexibleMoney(raw: String): Double? {
        if (raw.isBlank()) return null
        var cleaned = raw.trim()
            .replace("Rp", "", ignoreCase = true)
            .replace(" ", "")
        if (cleaned.isEmpty()) return null
        // Handle Indonesian grouping like 15.000 or 15.000,50 vs standard 15000.00
        if (cleaned.contains('.') && cleaned.contains(',')) {
            cleaned = cleaned.replace(".", "").replace(',', '.')
        } else if (cleaned.contains('.') && cleaned.substringAfterLast('.').length == 3 && cleaned.count { it == '.' } >= 1) {
            // Looks like thousands separator e.g. 50.000 or 1.250.000
            cleaned = cleaned.replace(".", "")
        } else if (cleaned.contains(',') && cleaned.substringAfterLast(',').length == 3 && cleaned.count { it == ',' } >= 1) {
            cleaned = cleaned.replace(",", "")
        } else if (cleaned.contains(',')) {
            cleaned = cleaned.replace(',', '.')
        }
        return cleaned.toDoubleOrNull()
    }

    private fun parseFlexibleInt(raw: String): Int? {
        val d = parseFlexibleMoney(raw) ?: return null
        return d.toInt()
    }

    // ==================== FILE PARSERS (.xlsx & .csv) ====================

    private fun readSheetsFromUri(context: Context, uri: Uri): List<ParsedTabularSheet> {
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: throw IllegalStateException("Gagal membaca file yang dipilih.")
        if (bytes.size >= 2 && bytes[0] == 0x50.toByte() && bytes[1] == 0x4B.toByte()) {
            // ZIP signature ("PK") -> .xlsx spreadsheet
            return parseXlsxBytes(bytes)
        }
        val text = String(bytes, StandardCharsets.UTF_8).removePrefix("\uFEFF")
        val rows = parseCsvText(text)
        return listOf(ParsedTabularSheet(sheetName = "CSV", rows = rows))
    }

    private fun parseCsvText(text: String): List<List<String>> {
        val lines = text.replace("\r\n", "\n").replace("\r", "\n")
        val firstLine = lines.substringBefore('\n')
        val commaCount = firstLine.count { it == ',' }
        val semiCount = firstLine.count { it == ';' }
        val delimiter = if (semiCount > commaCount) ';' else ','

        val rows = mutableListOf<List<String>>()
        val currentRow = mutableListOf<String>()
        val cell = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < lines.length) {
            val c = lines[i]
            if (inQuotes) {
                if (c == '"') {
                    if (i + 1 < lines.length && lines[i + 1] == '"') {
                        cell.append('"')
                        i++
                    } else {
                        inQuotes = false
                    }
                } else {
                    cell.append(c)
                }
            } else {
                when (c) {
                    '"' -> inQuotes = true
                    delimiter -> {
                        currentRow.add(cell.toString())
                        cell.clear()
                    }
                    '\n' -> {
                        currentRow.add(cell.toString())
                        cell.clear()
                        if (currentRow.any { it.isNotBlank() }) {
                            rows.add(currentRow.toList())
                        }
                        currentRow.clear()
                    }
                    else -> cell.append(c)
                }
            }
            i++
        }
        if (cell.isNotEmpty() || currentRow.isNotEmpty()) {
            currentRow.add(cell.toString())
            if (currentRow.any { it.isNotBlank() }) {
                rows.add(currentRow.toList())
            }
        }
        return rows
    }

    private fun parseXlsxBytes(bytes: ByteArray): List<ParsedTabularSheet> {
        val entries = mutableMapOf<String, ByteArray>()
        ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (!entry.isDirectory) {
                    entries[entry.name] = zis.readBytes()
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }

        val sharedStrings = entries["xl/sharedStrings.xml"]?.let { parseSharedStrings(ByteArrayInputStream(it)) }.orEmpty()
        val rels = entries["xl/_rels/workbook.xml.rels"]?.let { parseWorkbookRels(ByteArrayInputStream(it)) }.orEmpty()
        val workbookSheets = entries["xl/workbook.xml"]?.let { parseWorkbookSheets(ByteArrayInputStream(it), rels) }.orEmpty()

        val targetSheets = if (workbookSheets.isNotEmpty()) {
            workbookSheets
        } else {
            entries.keys
                .filter { it.startsWith("xl/worksheets/sheet") && it.endsWith(".xml") }
                .sorted()
                .mapIndexed { idx, path -> "Sheet${idx + 1}" to path }
        }

        return targetSheets.mapNotNull { (name, path) ->
            val xmlBytes = entries[path] ?: return@mapNotNull null
            val rows = parseWorksheetXml(ByteArrayInputStream(xmlBytes), sharedStrings)
            ParsedTabularSheet(sheetName = name, rows = rows)
        }
    }

    private fun parseSharedStrings(input: InputStream): List<String> {
        val result = mutableListOf<String>()
        val factory = XmlPullParserFactory.newInstance()
        val parser = factory.newPullParser()
        parser.setInput(input, "UTF-8")

        var inSi = false
        var inT = false
        val currentText = StringBuilder()

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    when (parser.name) {
                        "si" -> {
                            inSi = true
                            currentText.clear()
                        }
                        "t" -> if (inSi) inT = true
                    }
                }
                XmlPullParser.TEXT -> {
                    if (inSi && inT) currentText.append(parser.text.orEmpty())
                }
                XmlPullParser.END_TAG -> {
                    when (parser.name) {
                        "t" -> inT = false
                        "si" -> {
                            result.add(currentText.toString())
                            inSi = false
                        }
                    }
                }
            }
            event = parser.next()
        }
        return result
    }

    private fun parseWorkbookRels(input: InputStream): Map<String, String> {
        val rels = mutableMapOf<String, String>()
        val factory = XmlPullParserFactory.newInstance()
        val parser = factory.newPullParser()
        parser.setInput(input, "UTF-8")
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            if (event == XmlPullParser.START_TAG && parser.name == "Relationship") {
                val id = parser.getAttributeValue(null, "Id").orEmpty()
                val target = parser.getAttributeValue(null, "Target").orEmpty()
                if (id.isNotBlank() && target.isNotBlank()) {
                    val cleanPath = target.trimStart('/').let {
                        if (it.startsWith("xl/")) it else "xl/$it"
                    }
                    rels[id] = cleanPath
                }
            }
            event = parser.next()
        }
        return rels
    }

    private fun parseWorkbookSheets(input: InputStream, rels: Map<String, String>): List<Pair<String, String>> {
        val list = mutableListOf<Pair<String, String>>()
        val factory = XmlPullParserFactory.newInstance()
        val parser = factory.newPullParser()
        parser.setInput(input, "UTF-8")
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            if (event == XmlPullParser.START_TAG && parser.name == "sheet") {
                val name = parser.getAttributeValue(null, "name").orEmpty()
                var rId = ""
                for (i in 0 until parser.attributeCount) {
                    if (parser.getAttributeName(i).endsWith("id") && parser.getAttributeName(i) != "sheetId") {
                        rId = parser.getAttributeValue(i)
                        break
                    }
                }
                val path = rels[rId]
                if (name.isNotBlank() && !path.isNullOrBlank()) {
                    list.add(name to path)
                }
            }
            event = parser.next()
        }
        return list
    }

    private fun parseWorksheetXml(input: InputStream, sharedStrings: List<String>): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        val factory = XmlPullParserFactory.newInstance()
        val parser = factory.newPullParser()
        parser.setInput(input, "UTF-8")

        var currentRowCells = mutableMapOf<Int, String>()
        var currentColIdx = -1
        var currentCellType = ""
        var inV = false
        var inT = false
        val valueBuilder = StringBuilder()

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    when (parser.name) {
                        "row" -> currentRowCells = mutableMapOf()
                        "c" -> {
                            val ref = parser.getAttributeValue(null, "r").orEmpty()
                            currentColIdx = columnIndexFromCellRef(ref).let {
                                if (it >= 0) it else (currentRowCells.keys.maxOrNull() ?: -1) + 1
                            }
                            currentCellType = parser.getAttributeValue(null, "t").orEmpty()
                            valueBuilder.clear()
                        }
                        "v" -> inV = true
                        "t" -> if (currentCellType == "inlineStr") inT = true
                    }
                }
                XmlPullParser.TEXT -> {
                    if (inV || inT) valueBuilder.append(parser.text.orEmpty())
                }
                XmlPullParser.END_TAG -> {
                    when (parser.name) {
                        "v" -> inV = false
                        "t" -> inT = false
                        "c" -> {
                            val raw = valueBuilder.toString()
                            val decoded = when (currentCellType) {
                                "s" -> {
                                    val idx = raw.trim().toIntOrNull()
                                    if (idx != null && idx in sharedStrings.indices) sharedStrings[idx] else ""
                                }
                                else -> raw
                            }
                            if (currentColIdx >= 0) {
                                currentRowCells[currentColIdx] = decoded
                            }
                        }
                        "row" -> {
                            if (currentRowCells.isNotEmpty()) {
                                val maxCol = currentRowCells.keys.maxOrNull() ?: 0
                                val rowList = MutableList(maxCol + 1) { col ->
                                    currentRowCells[col].orEmpty()
                                }
                                if (rowList.any { it.isNotBlank() }) {
                                    rows.add(rowList)
                                }
                            }
                        }
                    }
                }
            }
            event = parser.next()
        }
        return rows
    }

    private fun columnIndexFromCellRef(ref: String): Int {
        if (ref.isBlank()) return -1
        var col = 0
        var foundLetter = false
        for (ch in ref) {
            if (ch in 'A'..'Z' || ch in 'a'..'z') {
                foundLetter = true
                col = col * 26 + (ch.uppercaseChar() - 'A' + 1)
            } else {
                break
            }
        }
        return if (foundLetter) col - 1 else -1
    }
}
