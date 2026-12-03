function setupDatabase() {
  const ss = SpreadsheetApp.getActiveSpreadsheet();
  const props = PropertiesService.getScriptProperties();

  let pinSalt = props.getProperty('PIN_SALT');
  if (!pinSalt) {
    pinSalt = Utilities.getUuid().replace(/-/g, '') + Utilities.getUuid().replace(/-/g, '');
    props.setProperty('PIN_SALT', pinSalt);
    Logger.log('[PIN_SALT] Dibuat salt acak baru di PropertiesService.');
  } else {
    Logger.log('[PIN_SALT] Sudah ada, dilewati.');
  }

  const sheetNames = Object.keys(SCHEMA);
  sheetNames.forEach(function(sheetName) {
    const columns = SCHEMA[sheetName];
    const expectedHeaders = columns.map(function(c) { return c.name; });
    let sheet = ss.getSheetByName(sheetName);
    let status = 'dilewati';

    if (!sheet) {
      sheet = ss.insertSheet(sheetName);
      sheet.getRange(1, 1, 1, expectedHeaders.length).setValues([expectedHeaders]);
      sheet.getRange(1, 1, 1, expectedHeaders.length).setFontWeight('bold');
      sheet.setFrozenRows(1);
      status = 'dibuat';
    } else {
      const lastRow = sheet.getLastRow();
      const lastCol = sheet.getLastColumn();

      if (lastRow === 0 || lastCol === 0) {
        sheet.getRange(1, 1, 1, expectedHeaders.length).setValues([expectedHeaders]);
        sheet.getRange(1, 1, 1, expectedHeaders.length).setFontWeight('bold');
        sheet.setFrozenRows(1);
        status = 'diperbarui';
      } else {
        const currentHeaders = sheet.getRange(1, 1, 1, lastCol).getDisplayValues()[0];
        let headerUpdated = false;

        const normalizedHeaders = currentHeaders.map(function(h) {
          const trimmed = String(h || '').trim();
          if (trimmed !== h) {
            headerUpdated = true;
          }
          return trimmed;
        });

        if (headerUpdated) {
          sheet.getRange(1, 1, 1, normalizedHeaders.length).setValues([normalizedHeaders]);
        }

        const missingHeaders = expectedHeaders.filter(function(colName) {
          return normalizedHeaders.indexOf(colName) === -1;
        });

        if (missingHeaders.length > 0) {
          const startCol = normalizedHeaders.length + 1;
          sheet.getRange(1, startCol, 1, missingHeaders.length).setValues([missingHeaders]);
          sheet.getRange(1, startCol, 1, missingHeaders.length).setFontWeight('bold');
          status = 'diperbarui (ditambahkan kolom: ' + missingHeaders.join(', ') + ')';
        } else if (headerUpdated) {
          status = 'diperbarui (normalisasi spasi header)';
        }
      }
    }

    applyColumnFormats_(sheet, columns);
    Logger.log('[Sheet: ' + sheetName + '] Status: ' + status);
  });

  const defaultSheet = ss.getSheetByName('Sheet1');
  if (defaultSheet && !SCHEMA['Sheet1'] && defaultSheet.getLastRow() === 0 && ss.getSheets().length > 1) {
    ss.deleteSheet(defaultSheet);
    Logger.log('[Sheet: Sheet1] Sheet bawaan kosong dihapus.');
  }

  SpreadsheetApp.flush();
  Logger.log('setupDatabase() selesai dijalankan.');
}

function applyColumnFormats_(sheet, columns) {
  const lastCol = sheet.getLastColumn();
  if (lastCol === 0) return;

  const headers = sheet.getRange(1, 1, 1, lastCol).getDisplayValues()[0];
  const headerMap = {};
  headers.forEach(function(h, idx) {
    headerMap[String(h).trim()] = idx + 1;
  });

  const maxRows = Math.max(sheet.getMaxRows(), 2);
  const numDataRows = maxRows - 1;

  columns.forEach(function(col) {
    const colIndex = headerMap[col.name];
    if (!colIndex) return;
    const format = col.type === 'number' ? '0' : '@';
    sheet.getRange(2, colIndex, numDataRows, 1).setNumberFormat(format);
  });
}

function seedDummyData() {
  const ss = SpreadsheetApp.getActiveSpreadsheet();
  const props = PropertiesService.getScriptProperties();

  if (!props.getProperty('PIN_SALT') || !ss.getSheetByName('users')) {
    setupDatabase();
  }

  const pinSalt = props.getProperty('PIN_SALT');
  const nowStr = Utilities.formatDate(new Date(), TIMEZONE, 'yyyy-MM-dd HH:mm:ss');

  // 1. Seed users
  const usersSheet = ss.getSheetByName('users');
  if (usersSheet.getLastRow() <= 1) {
    const adminPinHash = computeSha256Hex_(pinSalt + '123456');
    const kasirPinHash = computeSha256Hex_(pinSalt + '112233');

    const userRows = [
      {
        id: 'USR-ADMIN001',
        username: 'admin',
        fullName: 'Administrator',
        pinHash: adminPinHash,
        role: 'admin',
        isActive: 'TRUE',
        createdAt: nowStr,
        updatedAt: nowStr,
        isDeleted: 'FALSE'
      },
      {
        id: 'USR-KASIR001',
        username: 'kasir1',
        fullName: 'Kasir Satu',
        pinHash: kasirPinHash,
        role: 'kasir',
        isActive: 'TRUE',
        createdAt: nowStr,
        updatedAt: nowStr,
        isDeleted: 'FALSE'
      }
    ];

    writeSeedRows_(usersSheet, SCHEMA.users, userRows);
    Logger.log('[Seed: users] Dibuat 2 akun contoh (admin & kasir1).');
    Logger.log('PERINGATAN KEAMANAN: Akun "admin" dibuat dengan PIN awal 123456 dan "kasir1" dengan PIN 112233. Segera ganti PIN setelah login pertama!');
  } else {
    Logger.log('[Seed: users] Sudah berisi data, dilewati.');
  }

  // 2. Seed store_settings
  const settingsSheet = ss.getSheetByName('store_settings');
  if (settingsSheet.getLastRow() <= 1) {
    const settingsRows = [
      {
        id: 'SET-DEFAULT',
        storeName: 'KasirPro Store',
        storeAddress: 'Jl. Merdeka No. 10, Jakarta',
        storePhone: '081234567890',
        receiptFooter: 'Terima kasih atas kunjungan Anda!',
        taxPercent: 0,
        pointsPerAmount: 10000,
        createdAt: nowStr,
        updatedAt: nowStr,
        isDeleted: 'FALSE'
      }
    ];
    writeSeedRows_(settingsSheet, SCHEMA.store_settings, settingsRows);
    Logger.log('[Seed: store_settings] Dibuat 1 pengaturan toko default.');
  } else {
    Logger.log('[Seed: store_settings] Sudah berisi data, dilewati.');
  }

  // 3. Seed products (8 produk lintas kategori)
  const productsSheet = ss.getSheetByName('products');
  if (productsSheet.getLastRow() <= 1) {
    const productRows = [
      {
        id: 'PRD-SEED001',
        clientId: 'SEED-PRD-001',
        sku: '8991001000011',
        name: 'Kopi Susu Gula Aren 250ml',
        category: 'Minuman',
        costPrice: 8000,
        sellPrice: 15000,
        stock: 45,
        minStock: 10,
        unit: 'botol',
        isActive: 'TRUE',
        createdAt: nowStr,
        updatedAt: nowStr,
        isDeleted: 'FALSE'
      },
      {
        id: 'PRD-SEED002',
        clientId: 'SEED-PRD-002',
        sku: '8991001000028',
        name: 'Air Mineral 600ml',
        category: 'Minuman',
        costPrice: 2200,
        sellPrice: 4000,
        stock: 120,
        minStock: 24,
        unit: 'botol',
        isActive: 'TRUE',
        createdAt: nowStr,
        updatedAt: nowStr,
        isDeleted: 'FALSE'
      },
      {
        id: 'PRD-SEED003',
        clientId: 'SEED-PRD-003',
        sku: '8991002000032',
        name: 'Roti Bakar Cokelat Keju',
        category: 'Makanan',
        costPrice: 9000,
        sellPrice: 16000,
        stock: 20,
        minStock: 5,
        unit: 'porsi',
        isActive: 'TRUE',
        createdAt: nowStr,
        updatedAt: nowStr,
        isDeleted: 'FALSE'
      },
      {
        id: 'PRD-SEED004',
        clientId: 'SEED-PRD-004',
        sku: '8991002000049',
        name: 'Nasi Goreng Spesial',
        category: 'Makanan',
        costPrice: 12000,
        sellPrice: 22000,
        stock: 15,
        minStock: 5,
        unit: 'porsi',
        isActive: 'TRUE',
        createdAt: nowStr,
        updatedAt: nowStr,
        isDeleted: 'FALSE'
      },
      {
        id: 'PRD-SEED005',
        clientId: 'SEED-PRD-005',
        sku: '8991003000053',
        name: 'Keripik Kentang Original 68g',
        category: 'Snack',
        costPrice: 6500,
        sellPrice: 10000,
        stock: 8,
        minStock: 10,
        unit: 'pcs',
        isActive: 'TRUE',
        createdAt: nowStr,
        updatedAt: nowStr,
        isDeleted: 'FALSE'
      },
      {
        id: 'PRD-SEED006',
        clientId: 'SEED-PRD-006',
        sku: '8991003000060',
        name: 'Biskuit Cokelat Krim 120g',
        category: 'Snack',
        costPrice: 5500,
        sellPrice: 8500,
        stock: 30,
        minStock: 8,
        unit: 'pcs',
        isActive: 'TRUE',
        createdAt: nowStr,
        updatedAt: nowStr,
        isDeleted: 'FALSE'
      },
      {
        id: 'PRD-SEED007',
        clientId: 'SEED-PRD-007',
        sku: '8991004000074',
        name: 'Beras Premium 5kg',
        category: 'Sembako',
        costPrice: 62000,
        sellPrice: 72000,
        stock: 18,
        minStock: 5,
        unit: 'karung',
        isActive: 'TRUE',
        createdAt: nowStr,
        updatedAt: nowStr,
        isDeleted: 'FALSE'
      },
      {
        id: 'PRD-SEED008',
        clientId: 'SEED-PRD-008',
        sku: '8991005000088',
        name: 'Buku Tulis 58 Lembar',
        category: 'ATK',
        costPrice: 3500,
        sellPrice: 5500,
        stock: 4,
        minStock: 10,
        unit: 'pcs',
        isActive: 'TRUE',
        createdAt: nowStr,
        updatedAt: nowStr,
        isDeleted: 'FALSE'
      }
    ];
    writeSeedRows_(productsSheet, SCHEMA.products, productRows);
    Logger.log('[Seed: products] Dibuat 8 produk contoh lintas kategori.');
  } else {
    Logger.log('[Seed: products] Sudah berisi data, dilewati.');
  }

  // 4. Seed customers (2 pelanggan contoh)
  const customersSheet = ss.getSheetByName('customers');
  if (customersSheet.getLastRow() <= 1) {
    const customerRows = [
      {
        id: 'CST-SEED001',
        clientId: 'SEED-CST-001',
        name: 'Budi Santoso',
        phone: '081298765432',
        points: 0,
        totalSpent: 0,
        notes: 'Pelanggan tetap pagi hari',
        createdAt: nowStr,
        updatedAt: nowStr,
        isDeleted: 'FALSE'
      },
      {
        id: 'CST-SEED002',
        clientId: 'SEED-CST-002',
        name: 'Siti Aminah',
        phone: '085712345678',
        points: 0,
        totalSpent: 0,
        notes: 'Member langganan belanja mingguan',
        createdAt: nowStr,
        updatedAt: nowStr,
        isDeleted: 'FALSE'
      }
    ];
    writeSeedRows_(customersSheet, SCHEMA.customers, customerRows);
    Logger.log('[Seed: customers] Dibuat 2 pelanggan contoh.');
  } else {
    Logger.log('[Seed: customers] Sudah berisi data, dilewati.');
  }

  SpreadsheetApp.flush();
  Logger.log('seedDummyData() selesai dijalankan.');
}

function writeSeedRows_(sheet, schemaCols, objects) {
  if (!objects || objects.length === 0) return;

  const lastCol = sheet.getLastColumn();
  const headers = sheet.getRange(1, 1, 1, lastCol).getDisplayValues()[0];
  const colMap = {};
  headers.forEach(function(h, idx) {
    colMap[String(h).trim()] = idx;
  });

  const typeMap = {};
  schemaCols.forEach(function(c) {
    typeMap[c.name] = c.type;
  });

  const rowsMatrix = objects.map(function(obj) {
    const row = new Array(lastCol).fill('');
    Object.keys(colMap).forEach(function(colName) {
      const idx = colMap[colName];
      const val = Object.prototype.hasOwnProperty.call(obj, colName) ? obj[colName] : '';
      if (typeMap[colName] === 'number') {
        row[idx] = Number(val) || 0;
      } else {
        const str = String(val === null || val === undefined ? '' : val);
        row[idx] = /^[=+\-@]/.test(str) ? '\'' + str : str;
      }
    });
    return row;
  });

  sheet.getRange(2, 1, rowsMatrix.length, lastCol).setValues(rowsMatrix);
}

function computeSha256Hex_(input) {
  const digest = Utilities.computeDigest(Utilities.DigestAlgorithm.SHA_256, input, Utilities.Charset.UTF_8);
  return digest.map(function(byte) {
    const v = byte < 0 ? byte + 256 : byte;
    return ('0' + v.toString(16)).slice(-2);
  }).join('');
}

// ============================================================================
// MIGRASI GOOGLE SHEETS -> FIRESTORE
// Urutan pemakaian: testFirestoreConnection() -> migrateSheetsToFirestore() -> verifyMigration()
// Google Sheet TIDAK diubah atau dihapus oleh fungsi-fungsi di bawah ini.
// ============================================================================

const MIGRATION_PROGRESS_KEY = 'MIGRATION_FIRESTORE_PROGRESS';
const MIGRATION_TIME_BUDGET_MS = 270000;

function testFirestoreConnection() {
  const res = fsPost_(':runQuery', { structuredQuery: { from: [{ collectionId: 'users' }], limit: 1 } });
  const found = (res || []).filter(function(r) { return r.document; }).length;
  Logger.log('Koneksi Firestore OK (project: ' + FIRESTORE_PROJECT_ID + '). Dokumen contoh di koleksi users: ' + found);
}

function readSheetForMigration_(sheetName) {
  const ss = SpreadsheetApp.getActiveSpreadsheet();
  const sheet = ss.getSheetByName(sheetName);
  const result = { rows: [], skippedNoId: [], skippedBadId: [], duplicateIds: [], missingSheet: false };
  if (!sheet) {
    result.missingSheet = true;
    return result;
  }

  const lastRow = sheet.getLastRow();
  const lastCol = sheet.getLastColumn();
  if (lastRow <= 1 || lastCol === 0) return result;

  const schemaCols = SCHEMA[sheetName];
  const headers = sheet.getRange(1, 1, 1, lastCol).getDisplayValues()[0];
  const colMap = {};
  headers.forEach(function(h, idx) { colMap[String(h).trim()] = idx; });

  const numDataRows = lastRow - 1;
  const displayGrid = sheet.getRange(2, 1, numDataRows, lastCol).getDisplayValues();
  const rawGrid = sheet.getRange(2, 1, numDataRows, lastCol).getValues();

  const byId = {};
  const order = [];
  for (let r = 0; r < numDataRows; r++) {
    const obj = {};
    let hasAnyValue = false;
    schemaCols.forEach(function(colDef) {
      const idx = colMap[colDef.name];
      if (idx === undefined) {
        obj[colDef.name] = colDef.type === 'number' ? 0 : '';
        return;
      }
      if (String(displayGrid[r][idx] || '').trim() !== '') hasAnyValue = true;
      if (colDef.type === 'number') {
        const rawVal = rawGrid[r][idx];
        if (typeof rawVal === 'number' && !isNaN(rawVal) && isFinite(rawVal)) {
          obj[colDef.name] = rawVal;
        } else {
          const parsed = Number(String(displayGrid[r][idx] || '').replace(/,/g, '').trim());
          obj[colDef.name] = (!isNaN(parsed) && isFinite(parsed)) ? parsed : 0;
        }
      } else {
        obj[colDef.name] = String(displayGrid[r][idx] || '');
      }
    });

    if (!hasAnyValue) continue;
    const id = String(obj.id || '').trim();
    if (!id) {
      result.skippedNoId.push(r + 2);
      continue;
    }
    try {
      fsAssertDocId_(id);
    } catch (e) {
      result.skippedBadId.push(r + 2);
      continue;
    }
    obj.id = id;
    if (byId[id]) {
      result.duplicateIds.push(id);
    } else {
      order.push(id);
    }
    byId[id] = obj;
  }

  result.rows = order.map(function(id) { return byId[id]; });
  return result;
}

function migrateSheetsToFirestore() {
  const startedAt = Date.now();
  const props = PropertiesService.getScriptProperties();
  let progress = {};
  try {
    progress = JSON.parse(props.getProperty(MIGRATION_PROGRESS_KEY) || '{}');
  } catch (e) {
    progress = {};
  }
  progress.sheets = progress.sheets || {};

  const sheetNames = Object.keys(SCHEMA);
  for (let s = 0; s < sheetNames.length; s++) {
    const name = sheetNames[s];
    const state = progress.sheets[name] || { written: 0, skippedNewer: 0, complete: false };

    if (state.complete) {
      Logger.log('[' + name + '] sudah selesai pada run sebelumnya, dilewati.');
      continue;
    }

    const data = readSheetForMigration_(name);
    if (data.missingSheet) {
      Logger.log('[' + name + '] PERINGATAN: sheet tidak ditemukan, dilewati.');
      state.complete = true;
      progress.sheets[name] = state;
      continue;
    }
    if (data.skippedNoId.length > 0) {
      Logger.log('[' + name + '] PERINGATAN: baris berisi data tapi id kosong, TIDAK dimigrasi. Baris: ' + data.skippedNoId.join(', '));
    }
    if (data.skippedBadId.length > 0) {
      Logger.log('[' + name + '] PERINGATAN: id tidak valid untuk Firestore, TIDAK dimigrasi. Baris: ' + data.skippedBadId.join(', '));
    }
    if (data.duplicateIds.length > 0) {
      Logger.log('[' + name + '] PERINGATAN: id ganda (baris terbawah dipakai): ' + data.duplicateIds.join(', '));
    }

    const rows = data.rows;
    let offset = state.offset || 0;
    while (offset < rows.length) {
      if (Date.now() - startedAt > MIGRATION_TIME_BUDGET_MS) {
        state.offset = offset;
        progress.sheets[name] = state;
        props.setProperty(MIGRATION_PROGRESS_KEY, JSON.stringify(progress));
        Logger.log('Batas waktu hampir habis. Progres disimpan di [' + name + '] baris ke-' + offset + ' dari ' + rows.length + '. JALANKAN migrateSheetsToFirestore() LAGI untuk melanjutkan.');
        return;
      }

      const chunk = rows.slice(offset, offset + FS_COMMIT_LIMIT);
      // Pengaman: jangan timpa dokumen Firestore yang updatedAt-nya lebih baru dari Sheet.
      const existing = {};
      fsBatchGet_(name, chunk.map(function(r) { return r.id; })).forEach(function(d) {
        const decoded = fsDecodeDoc_(name, d);
        existing[decoded.id] = decoded;
      });

      const writes = [];
      chunk.forEach(function(row) {
        const ex = existing[row.id];
        if (ex && String(ex.updatedAt || '') > String(row.updatedAt || '')) {
          state.skippedNewer += 1;
          return;
        }
        writes.push({ update: { name: fsDocName_(name, row.id), fields: fsEncodeDoc_(name, row, true) } });
      });
      if (writes.length > 0) {
        fsPost_(':commit', { writes: writes });
      }
      state.written += writes.length;
      offset += chunk.length;
    }

    state.offset = rows.length;
    state.complete = true;
    progress.sheets[name] = state;
    props.setProperty(MIGRATION_PROGRESS_KEY, JSON.stringify(progress));
    Logger.log('[' + name + '] selesai. Baris di Sheet: ' + rows.length + ', ditulis ke Firestore: ' + state.written +
      (state.skippedNewer ? ', dilewati karena Firestore lebih baru: ' + state.skippedNewer : '') + '.');
  }

  props.setProperty(MIGRATION_PROGRESS_KEY, JSON.stringify(progress));
  Logger.log('Migrasi selesai. Jalankan verifyMigration() untuk memastikan semua data sama.');
}

// Hapus catatan progres (dipakai bila ingin menyalin ulang dari awal, mis. sinkron terakhir sebelum pindah penuh).
function resetMigrationProgress() {
  PropertiesService.getScriptProperties().deleteProperty(MIGRATION_PROGRESS_KEY);
  Logger.log('Progres migrasi direset. Data di Firestore tidak dihapus.');
}

function verifyMigration() {
  const summary = {};
  let allOk = true;

  Object.keys(SCHEMA).forEach(function(name) {
    const sheetData = readSheetForMigration_(name);
    const fsRows = readSheetRows_(name).rows;
    const fsById = {};
    fsRows.forEach(function(r) { fsById[r.id] = r; });

    const missing = [];
    const different = [];
    sheetData.rows.forEach(function(row) {
      const other = fsById[row.id];
      if (!other) {
        missing.push(row.id);
        return;
      }
      const diffFields = SCHEMA[name].filter(function(col) {
        return col.type === 'number'
          ? Number(row[col.name]) !== Number(other[col.name])
          : String(row[col.name]) !== String(other[col.name]);
      }).map(function(col) { return col.name; });
      if (diffFields.length > 0) {
        different.push(row.id + ' (' + diffFields.join(',') + ')');
      }
    });

    const ok = missing.length === 0 && different.length === 0;
    if (!ok) allOk = false;
    summary[name] = { sheetRows: sheetData.rows.length, firestoreDocs: fsRows.length, missing: missing.length, different: different.length };

    Logger.log('[' + name + '] Sheet: ' + sheetData.rows.length + ' | Firestore: ' + fsRows.length +
      ' | hilang: ' + missing.length + ' | beda isi: ' + different.length + (ok ? ' => OK' : ' => PERIKSA'));
    if (missing.length > 0) Logger.log('  id hilang (maks 10): ' + missing.slice(0, 10).join(', '));
    if (different.length > 0) Logger.log('  id beda (maks 10): ' + different.slice(0, 10).join(' | '));
  });

  Logger.log(allOk
    ? 'HASIL: semua data di Sheet sudah ada dan identik di Firestore.'
    : 'HASIL: ada data yang belum cocok. Jalankan migrateSheetsToFirestore() lagi (aman diulang), lalu verifyMigration().');
  return summary;
}
