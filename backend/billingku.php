<?php
/**
 * =========================================================================
 * GO BILLING - REST API & DATABASE SYNC SERVER
 * File: billingku.php
 * Versi: 2.3 (Hybrid Delta Sync + Long-Polling Real-Time + Tombstones + Edit Conflict)
 * Kompatibel dengan: config.php (DB_HOST, DB_NAME, DB_USER, DB_PASS, API_KEY)
 * =========================================================================
 */

header('Content-Type: application/json; charset=utf-8');
header('Access-Control-Allow-Origin: *');
header('Access-Control-Allow-Methods: GET, POST, OPTIONS');
header('Access-Control-Allow-Headers: Content-Type, Authorization, X-API-Key');

if ($_SERVER['REQUEST_METHOD'] === 'OPTIONS') {
    http_response_code(200);
    exit();
}

// -------------------------------------------------------------
// 1. MEMUAT KONFIGURASI TERPUSAT (DATABASE & KEAMANAN)
// -------------------------------------------------------------
require_once __DIR__ . '/config.php';

$pdo = getDbConnection();
$api_key = API_KEY;

// -------------------------------------------------------------
// 2. HELPER WAKTU SERVER, KEAMANAN, NORMALISASI & TOMBSTONE
// -------------------------------------------------------------
function nowMs() {
    $raw = number_format(microtime(true) * 1000, 0, '.', '');
    return safeInt64($raw);
}

function toBoolInt($val, $default = 0) {
    if ($val === null) return (int)$default;
    if (is_bool($val)) return $val ? 1 : 0;
    if (is_int($val) || is_float($val)) return ((int)$val) !== 0 ? 1 : 0;
    if (is_string($val)) {
        $lower = strtolower(trim($val));
        if ($lower === '') return (int)$default;
        if (in_array($lower, ['0', 'false', 'no', 'off', 'null'], true)) return 0;
        if (in_array($lower, ['1', 'true', 'yes', 'on'], true)) return 1;
    }
    return $val ? 1 : 0;
}

function safeInt64($val) {
    if ($val === null || $val === '') return 0;
    if (PHP_INT_SIZE >= 8) return (int)$val;
    return is_numeric($val) ? (0 + $val) : 0;
}

function isValidApiKey($expectedKey, $providedKey) {
    $expected = (string)$expectedKey;
    if ($expected === '') return true;
    if (!is_string($providedKey) || $providedKey === '') return false;
    return hash_equals($expected, $providedKey);
}

function isDuplicateKeyException($e) {
    $msg = $e->getMessage();
    return ($e->getCode() == 23000 || strpos($msg, 'Duplicate entry') !== false || strpos($msg, '1062') !== false);
}

function clearTombstone($pdo, $entityType, $entityId) {
    try {
        $stmt = $pdo->prepare("DELETE FROM `sync_tombstones` WHERE `entityType` = :type AND `entityId` = :id");
        $stmt->execute([':type' => $entityType, ':id' => $entityId]);
    } catch (Exception $e) {
        // Abaikan jika gagal membersihkan tombstone
    }
}

function recordTombstone($pdo, $entityType, $entityId, $deletedAtMs) {
    try {
        $stmt = $pdo->prepare("INSERT INTO `sync_tombstones` (`entityType`, `entityId`, `deletedAtMs`)
            VALUES (:type, :id, :ts)
            ON DUPLICATE KEY UPDATE `deletedAtMs` = VALUES(`deletedAtMs`)");
        $stmt->execute([
            ':type' => $entityType,
            ':id'   => $entityId,
            ':ts'   => $deletedAtMs
        ]);
    } catch (Exception $e) {
        // Abaikan jika gagal mencatat tombstone
    }
}

function normalizeCustomerRow($row) {
    $row['id'] = safeInt64($row['id'] ?? 0);
    $row['packageId'] = safeInt64($row['packageId'] ?? 0);
    $row['monthlyFee'] = safeInt64($row['monthlyFee'] ?? 0);
    $row['dueDay'] = (int)($row['dueDay'] ?? 10);
    $row['createdAt'] = safeInt64($row['createdAt'] ?? 0);
    $row['syncUpdatedAt'] = safeInt64($row['syncUpdatedAt'] ?? 0);
    return $row;
}

function normalizePackageRow($row) {
    $row['id'] = safeInt64($row['id'] ?? 0);
    $row['speedMbps'] = (int)($row['speedMbps'] ?? 0);
    $row['price'] = safeInt64($row['price'] ?? 0);
    $row['isActive'] = (bool)($row['isActive'] ?? true);
    $row['syncUpdatedAt'] = safeInt64($row['syncUpdatedAt'] ?? 0);
    return $row;
}

function normalizeTransactionRow($row) {
    $row['id'] = safeInt64($row['id'] ?? 0);
    $row['customerId'] = safeInt64($row['customerId'] ?? 0);
    $row['monthlyFee'] = safeInt64($row['monthlyFee'] ?? 0);
    $row['adminFee'] = safeInt64($row['adminFee'] ?? 0);
    $row['discount'] = safeInt64($row['discount'] ?? 0);
    $row['totalAmount'] = safeInt64($row['totalAmount'] ?? 0);
    $row['paidAt'] = safeInt64($row['paidAt'] ?? 0);
    $row['isPrinted'] = (bool)($row['isPrinted'] ?? false);
    $row['isDeposited'] = (bool)($row['isDeposited'] ?? false);
    if (isset($row['settlementBatchId']) && $row['settlementBatchId'] !== null) {
        $row['settlementBatchId'] = safeInt64($row['settlementBatchId']);
    }
    if (isset($row['depositedAt']) && $row['depositedAt'] !== null) {
        $row['depositedAt'] = safeInt64($row['depositedAt']);
    }
    $row['syncUpdatedAt'] = safeInt64($row['syncUpdatedAt'] ?? 0);
    return $row;
}

function normalizeSettlementRow($row) {
    $row['id'] = safeInt64($row['id'] ?? 0);
    $row['totalAmount'] = safeInt64($row['totalAmount'] ?? 0);
    $row['totalCashAmount'] = safeInt64($row['totalCashAmount'] ?? 0);
    $row['totalNonCashAmount'] = safeInt64($row['totalNonCashAmount'] ?? 0);
    $row['customerCount'] = (int)($row['customerCount'] ?? 0);
    $row['createdAt'] = safeInt64($row['createdAt'] ?? 0);
    $row['syncUpdatedAt'] = safeInt64($row['syncUpdatedAt'] ?? 0);
    return $row;
}

function normalizeStaffRow($row) {
    $row['id'] = safeInt64($row['id'] ?? 0);
    $row['isActive'] = (bool)($row['isActive'] ?? true);
    $row['syncUpdatedAt'] = safeInt64($row['syncUpdatedAt'] ?? 0);
    return $row;
}

function normalizeExpenseCategoryRow($row) {
    $row['id'] = safeInt64($row['id'] ?? 0);
    $row['isDefault'] = (bool)($row['isDefault'] ?? false);
    $row['syncUpdatedAt'] = safeInt64($row['syncUpdatedAt'] ?? 0);
    return $row;
}

function normalizeExpenseRow($row) {
    $row['id'] = safeInt64($row['id'] ?? 0);
    $row['categoryId'] = safeInt64($row['categoryId'] ?? 0);
    $row['amount'] = safeInt64($row['amount'] ?? 0);
    $row['expenseDate'] = safeInt64($row['expenseDate'] ?? 0);
    $row['createdAt'] = safeInt64($row['createdAt'] ?? 0);
    $row['syncUpdatedAt'] = safeInt64($row['syncUpdatedAt'] ?? 0);
    return $row;
}

function normalizeSettingsRow($row) {
    $row['feedLines'] = (int)($row['feedLines'] ?? 1);
    $row['isAutoCutEnabled'] = (bool)($row['isAutoCutEnabled'] ?? false);
    $row['qrisIsCustom'] = (bool)($row['qrisIsCustom'] ?? false);
    $row['updatedAt'] = safeInt64($row['updatedAt'] ?? 0);
    return $row;
}

function readExpectedUpdatedAt($jsonData) {
    if (is_array($jsonData) && isset($jsonData['expectedUpdatedAt'])) {
        return safeInt64($jsonData['expectedUpdatedAt']);
    }
    if (isset($_POST['expectedUpdatedAt'])) {
        return safeInt64($_POST['expectedUpdatedAt']);
    }
    return 0;
}

function readForceOverwrite($jsonData) {
    if (is_array($jsonData) && array_key_exists('forceOverwrite', $jsonData)) {
        return toBoolInt($jsonData['forceOverwrite'], 0) === 1;
    }
    if (isset($_POST['forceOverwrite'])) {
        return toBoolInt($_POST['forceOverwrite'], 0) === 1;
    }
    return false;
}

/**
 * Mengecek apakah record di server telah berubah sejak expectedUpdatedAt milik client.
 * Dipanggil di dalam transaksi PDO aktif agar penguncian baris (FOR UPDATE) atomik.
 */
function checkEditConflict($pdo, $table, $id, $expectedUpdatedAt, $forceOverwrite, $entityType, $label, $normalizer) {
    if ($forceOverwrite || $expectedUpdatedAt <= 0) {
        return null;
    }

    $stmt = $pdo->prepare("SELECT * FROM `{$table}` WHERE `id` = :id LIMIT 1 FOR UPDATE");
    $stmt->execute([':id' => $id]);
    $existing = $stmt->fetch();
    if (!$existing) {
        return null;
    }

    $serverUpdatedAt = safeInt64($existing['syncUpdatedAt'] ?? 0);
    if ($serverUpdatedAt > $expectedUpdatedAt) {
        $normalized = $normalizer($existing);
        return [
            'status'            => 'edit_conflict',
            'code'              => 409,
            'entity_type'       => $entityType,
            'entity_id'         => safeInt64($id),
            'server_updated_at' => $serverUpdatedAt,
            'server_record'     => $normalized,
            'server_data'       => $normalized,
            'message'           => "Data {$label} ini telah diubah di perangkat lain. Silakan tinjau perbedaan sebelum menyimpan."
        ];
    }

    return null;
}

// -------------------------------------------------------------
// 3. FUNGSI OTOMATIS MEMBUAT TABEL (AUTO MIGRATION v2.3)
// -------------------------------------------------------------
function initTables($pdo) {
    // Tabel Pelanggan
    $pdo->exec("CREATE TABLE IF NOT EXISTS `customers` (
        `id` BIGINT NOT NULL PRIMARY KEY,
        `customerCode` VARCHAR(50) NOT NULL,
        `name` VARCHAR(150) NOT NULL,
        `phone` VARCHAR(50) DEFAULT '',
        `address` TEXT,
        `odpLocation` VARCHAR(150) DEFAULT '',
        `packageId` BIGINT DEFAULT 0,
        `packageName` VARCHAR(100) DEFAULT '',
        `monthlyFee` BIGINT DEFAULT 0,
        `dueDay` INT DEFAULT 10,
        `ipOrPppoe` VARCHAR(100) DEFAULT '',
        `status` VARCHAR(30) DEFAULT 'ACTIVE',
        `createdAt` BIGINT DEFAULT 0,
        `syncUpdatedAt` BIGINT NOT NULL DEFAULT 0,
        `updatedAt` TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
        INDEX (`customerCode`),
        INDEX (`status`),
        INDEX `idx_sync_updated` (`syncUpdatedAt`)
    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;");

    // Tabel Paket Internet
    $pdo->exec("CREATE TABLE IF NOT EXISTS `package_plans` (
        `id` BIGINT NOT NULL PRIMARY KEY,
        `name` VARCHAR(100) NOT NULL,
        `speedMbps` INT DEFAULT 0,
        `price` BIGINT DEFAULT 0,
        `description` TEXT,
        `isActive` TINYINT(1) DEFAULT 1,
        `syncUpdatedAt` BIGINT NOT NULL DEFAULT 0,
        `updatedAt` TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
        INDEX `idx_sync_updated` (`syncUpdatedAt`)
    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;");

    // Tabel Transaksi / Pembayaran
    $pdo->exec("CREATE TABLE IF NOT EXISTS `transactions` (
        `id` BIGINT NOT NULL PRIMARY KEY,
        `invoiceNumber` VARCHAR(60) NOT NULL,
        `customerId` BIGINT NOT NULL,
        `customerName` VARCHAR(150) NOT NULL,
        `customerCode` VARCHAR(50) NOT NULL,
        `packageName` VARCHAR(100) DEFAULT '',
        `monthlyFee` BIGINT DEFAULT 0,
        `adminFee` BIGINT DEFAULT 0,
        `discount` BIGINT DEFAULT 0,
        `totalAmount` BIGINT NOT NULL,
        `periodMonth` VARCHAR(60) NOT NULL,
        `paymentMethod` VARCHAR(30) DEFAULT 'TUNAI',
        `cashierName` VARCHAR(100) DEFAULT 'Kasir Utama',
        `cashierRole` VARCHAR(50) DEFAULT 'KASIR',
        `notes` TEXT,
        `paidAt` BIGINT NOT NULL,
        `isPrinted` TINYINT(1) DEFAULT 0,
        `isDeposited` TINYINT(1) DEFAULT 0,
        `settlementBatchId` BIGINT NULL,
        `settlementBatchNumber` VARCHAR(60) NULL,
        `depositedAt` BIGINT NULL,
        `syncUpdatedAt` BIGINT NOT NULL DEFAULT 0,
        `createdAt` TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
        INDEX (`customerId`),
        INDEX (`invoiceNumber`),
        INDEX (`periodMonth`),
        INDEX `idx_sync_updated` (`syncUpdatedAt`)
    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;");

    // Pastikan constraint UNIQUE (customerId, periodMonth) ada tanpa membuat index duplikat
    try {
        $idxStmt = $pdo->query("SHOW INDEX FROM `transactions` WHERE `Key_name` IN ('uniq_customer_period', 'uq_customer_period')");
        $existingIndexes = $idxStmt ? $idxStmt->fetchAll() : [];
        $hasUniq = false;
        $hasUq = false;
        foreach ($existingIndexes as $idxRow) {
            if (($idxRow['Key_name'] ?? '') === 'uniq_customer_period') $hasUniq = true;
            if (($idxRow['Key_name'] ?? '') === 'uq_customer_period') $hasUq = true;
        }
        if ($hasUniq && $hasUq) {
            $pdo->exec("ALTER TABLE `transactions` DROP INDEX `uq_customer_period`;");
        } elseif (!$hasUniq && !$hasUq) {
            $pdo->exec("ALTER TABLE `transactions` ADD UNIQUE INDEX `uniq_customer_period` (`customerId`, `periodMonth`);");
        }
    } catch (Exception $e) {
        // Lewati jika index tidak bisa dimodifikasi
    }

    // Tabel Setoran Kasir (Settlement Batches)
    $pdo->exec("CREATE TABLE IF NOT EXISTS `settlement_batches` (
        `id` BIGINT NOT NULL PRIMARY KEY,
        `batchNumber` VARCHAR(60) NOT NULL,
        `periodMonth` VARCHAR(60) NOT NULL,
        `cashierName` VARCHAR(100) NOT NULL,
        `recipientName` VARCHAR(100) DEFAULT 'Owner / Admin',
        `totalAmount` BIGINT NOT NULL,
        `totalCashAmount` BIGINT DEFAULT 0,
        `totalNonCashAmount` BIGINT DEFAULT 0,
        `customerCount` INT DEFAULT 0,
        `notes` TEXT,
        `createdAt` BIGINT NOT NULL,
        `syncUpdatedAt` BIGINT NOT NULL DEFAULT 0,
        INDEX (`batchNumber`),
        INDEX (`periodMonth`),
        INDEX `idx_sync_updated` (`syncUpdatedAt`)
    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;");

    // Tabel Anggota Staf & Teknisi
    $pdo->exec("CREATE TABLE IF NOT EXISTS `staff_members` (
        `id` BIGINT NOT NULL PRIMARY KEY,
        `username` VARCHAR(60) NOT NULL,
        `name` VARCHAR(150) NOT NULL,
        `role` VARCHAR(30) DEFAULT 'KASIR',
        `phone` VARCHAR(50) DEFAULT '',
        `pin` VARCHAR(255) DEFAULT '1234',
        `isActive` TINYINT(1) DEFAULT 1,
        `syncUpdatedAt` BIGINT NOT NULL DEFAULT 0,
        `updatedAt` TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
        UNIQUE KEY (`username`),
        INDEX `idx_sync_updated` (`syncUpdatedAt`)
    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;");

    // Tabel Pengaturan Aplikasi (Printer Struk & QRIS Dinamis)
    $pdo->exec("CREATE TABLE IF NOT EXISTS `app_settings` (
        `id` VARCHAR(50) NOT NULL PRIMARY KEY DEFAULT 'GLOBAL_CONFIG',
        `businessName` VARCHAR(150) DEFAULT 'Go billing',
        `businessAddress` TEXT,
        `businessPhone` VARCHAR(50) DEFAULT '',
        `footerMessage` TEXT,
        `receiptTemplate` VARCHAR(30) DEFAULT 'MODERN',
        `feedLines` INT DEFAULT 1,
        `isAutoCutEnabled` TINYINT(1) DEFAULT 0,
        `printerMacAddress` VARCHAR(60) DEFAULT NULL,
        `printerName` VARCHAR(100) DEFAULT NULL,
        `qrisRawPayload` TEXT,
        `qrisMerchantName` VARCHAR(150) DEFAULT '',
        `qrisMerchantCity` VARCHAR(100) DEFAULT '',
        `qrisNmid` VARCHAR(50) DEFAULT '',
        `qrisIsCustom` TINYINT(1) DEFAULT 0,
        `qrisImagePath` VARCHAR(255) DEFAULT NULL,
        `updatedAt` BIGINT DEFAULT 0
    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;");

    // Tabel Tombstone Penghapusan (untuk Delta Sync antar perangkat)
    $pdo->exec("CREATE TABLE IF NOT EXISTS `sync_tombstones` (
        `id` BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
        `entityType` VARCHAR(32) NOT NULL,
        `entityId` BIGINT NOT NULL,
        `deletedAtMs` BIGINT NOT NULL,
        UNIQUE KEY `uq_entity` (`entityType`, `entityId`),
        INDEX `idx_deleted_at` (`deletedAtMs`)
    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;");

    // Tabel Kategori Pengeluaran
    $pdo->exec("CREATE TABLE IF NOT EXISTS `expense_categories` (
        `id` BIGINT NOT NULL PRIMARY KEY,
        `name` VARCHAR(100) NOT NULL,
        `iconKey` VARCHAR(32) DEFAULT 'OTHER',
        `colorHex` VARCHAR(16) DEFAULT '#64748B',
        `isDefault` TINYINT(1) DEFAULT 0,
        `syncUpdatedAt` BIGINT NOT NULL DEFAULT 0,
        `updatedAt` TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
        INDEX `idx_sync_updated` (`syncUpdatedAt`)
    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;");

    // Tabel Catatan Pengeluaran
    $pdo->exec("CREATE TABLE IF NOT EXISTS `expenses` (
        `id` BIGINT NOT NULL PRIMARY KEY,
        `title` VARCHAR(180) NOT NULL,
        `categoryId` BIGINT DEFAULT 0,
        `categoryName` VARCHAR(100) DEFAULT 'Lain-lain',
        `categoryColorHex` VARCHAR(16) DEFAULT '#64748B',
        `amount` BIGINT NOT NULL DEFAULT 0,
        `paymentMethod` VARCHAR(30) DEFAULT 'TUNAI',
        `expenseDate` BIGINT DEFAULT 0,
        `notes` TEXT,
        `recordedBy` VARCHAR(100) DEFAULT 'Admin',
        `createdAt` BIGINT DEFAULT 0,
        `syncUpdatedAt` BIGINT NOT NULL DEFAULT 0,
        INDEX (`categoryId`),
        INDEX (`expenseDate`),
        INDEX (`paymentMethod`),
        INDEX `idx_sync_updated` (`syncUpdatedAt`)
    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;");

    // Safe Column Migrations untuk instalasi database lama
    try { $pdo->exec("ALTER TABLE `staff_members` MODIFY COLUMN `pin` VARCHAR(255) DEFAULT '1234'"); } catch (Exception $e) {}
    try { $pdo->exec("ALTER TABLE `customers` ADD COLUMN `odpLocation` VARCHAR(150) DEFAULT '' AFTER `address`"); } catch (Exception $e) {}
    try { $pdo->exec("ALTER TABLE `customers` ADD COLUMN `ipOrPppoe` VARCHAR(100) DEFAULT '' AFTER `dueDay`"); } catch (Exception $e) {}
    try { $pdo->exec("ALTER TABLE `transactions` ADD COLUMN `settlementBatchId` BIGINT NULL AFTER `isDeposited`"); } catch (Exception $e) {}
    try { $pdo->exec("ALTER TABLE `transactions` ADD COLUMN `settlementBatchNumber` VARCHAR(60) NULL AFTER `settlementBatchId`"); } catch (Exception $e) {}
    try { $pdo->exec("ALTER TABLE `transactions` ADD COLUMN `depositedAt` BIGINT NULL AFTER `settlementBatchNumber`"); } catch (Exception $e) {}
    try { $pdo->exec("ALTER TABLE `app_settings` ADD COLUMN `qrisRawPayload` TEXT"); } catch (Exception $e) {}
    try { $pdo->exec("ALTER TABLE `app_settings` ADD COLUMN `printerMacAddress` VARCHAR(60) DEFAULT NULL"); } catch (Exception $e) {}

    // Tambah kolom syncUpdatedAt & backfill data lama agar Delta Sync & Conflict Check konsisten
    $initTs = nowMs();
    foreach (['customers', 'package_plans', 'transactions', 'settlement_batches', 'staff_members', 'expense_categories', 'expenses'] as $tbl) {
        try { $pdo->exec("ALTER TABLE `$tbl` ADD COLUMN `syncUpdatedAt` BIGINT NOT NULL DEFAULT 0"); } catch (Exception $e) {}
        try { $pdo->exec("ALTER TABLE `$tbl` ADD INDEX `idx_sync_updated` (`syncUpdatedAt`)"); } catch (Exception $e) {}
        try { $pdo->exec("UPDATE `$tbl` SET `syncUpdatedAt` = $initTs WHERE `syncUpdatedAt` = 0"); } catch (Exception $e) {}
    }
}

function ensureTablesReady($pdo, $action = '') {
    $schemaVersion = '2.2';
    $markerFile = rtrim(sys_get_temp_dir(), '/\\') . '/gobilling_schema_' . md5(DB_NAME) . '.ver';
    $forceCheck = in_array($action, ['ping', 'test_connection', ''], true);
    $currentVer = is_file($markerFile) ? @file_get_contents($markerFile) : '';

    if (!$forceCheck && $currentVer === $schemaVersion) {
        try {
            $pdo->query("SELECT 1 FROM `sync_tombstones` LIMIT 1");
            $pdo->query("SELECT 1 FROM `expense_categories` LIMIT 1");
            $pdo->query("SELECT 1 FROM `expenses` LIMIT 1");
            return;
        } catch (Exception $e) {
            // Tabel belum ada atau DB baru di-reset, lanjutkan inisialisasi
        }
    }

    try {
        initTables($pdo);
        @file_put_contents($markerFile, $schemaVersion);
    } catch (Exception $e) {
        // Abaikan jika tabel sudah siap
    }
}

// -------------------------------------------------------------
// 4. VALIDASI OTORISASI / API KEY (TIMING-SAFE)
// -------------------------------------------------------------
$rawInput = file_get_contents('php://input');
$jsonData = json_decode($rawInput, true, 512, JSON_BIGINT_AS_STRING);

$req_key = $_SERVER['HTTP_X_API_KEY'] ?? ($_POST['api_key'] ?? ($_GET['api_key'] ?? ''));
if (empty($req_key) && is_array($jsonData) && isset($jsonData['api_key'])) {
    $req_key = $jsonData['api_key'];
}
if (empty($req_key) && isset($_SERVER['HTTP_AUTHORIZATION'])) {
    $authHeader = $_SERVER['HTTP_AUTHORIZATION'];
    if (stripos($authHeader, 'Bearer ') === 0) {
        $req_key = substr($authHeader, 7);
    }
}

// Mendapatkan aksi yang diminta
$action = $_GET['action'] ?? ($_POST['action'] ?? '');
if (empty($action) && is_array($jsonData) && isset($jsonData['action'])) {
    $action = $jsonData['action'];
}

// Pastikan struktur tabel siap sebelum memproses aksi
ensureTablesReady($pdo, $action);

// Validasi API Key untuk semua aksi selain ping & test_connection
if ($action !== 'ping' && $action !== 'test_connection' && !empty($action)) {
    if (!isValidApiKey($api_key, $req_key)) {
        http_response_code(401);
        echo json_encode([
            'status'  => 'error',
            'code'    => 401,
            'message' => 'Akses ditolak: API Key tidak valid. Silakan periksa pengaturan di aplikasi.'
        ]);
        exit();
    }
}

// -------------------------------------------------------------
// 5. PENANGANAN ROUTE & ENDPOINT
// -------------------------------------------------------------

// (A) PING / TEST CONNECTION / CEK KONEKSI
if ($action === 'ping' || $action === 'test_connection' || empty($action)) {
    $keyConfigured = !empty((string)$api_key);
    $keyMatch = isValidApiKey($api_key, $req_key);
    echo json_encode([
        'status'                 => 'success',
        'code'                   => 200,
        'version'                 => '2.3',
        'supports_delta'          => true,
        'supports_edit_conflict'  => true,
        'supports_realtime_watch' => true,
        'api_key_configured'      => $keyConfigured,
        'message'                => 'Koneksi ke MySQL Server Go billing Berhasil!',
        'server_time'            => date('Y-m-d H:i:s'),
        'server_time_ms'         => nowMs(),
        'php_version'            => phpversion(),
        'database'               => DB_NAME,
        'api_key_valid'          => $keyMatch,
        'tables_ready'           => true
    ]);
    exit();
}

// (B) SINKRONISASI SEMUA DATA (UPLOAD DARI APLIKASI KE MYSQL)
if ($action === 'sync_all') {
    $data = $jsonData['data'] ?? ($_POST['data'] ?? []);
    if (is_string($data)) {
        $data = json_decode($data, true, 512, JSON_BIGINT_AS_STRING);
    }

    if (!is_array($data)) {
        http_response_code(400);
        echo json_encode([
            'status'  => 'error',
            'code'    => 400,
            'message' => 'Format data tidak valid (membutuhkan object data)'
        ]);
        exit();
    }

    $pdo->beginTransaction();
    try {
        $serverNow = nowMs();
        $skippedDuplicateTransactions = [];
        $stats = [
            'customers'          => 0,
            'packages'           => 0,
            'transactions'       => 0,
            'settlements'        => 0,
            'staff'              => 0,
            'expense_categories' => 0,
            'expenses'           => 0,
            'settings'           => 0
        ];

        // 1. Simpan Data Pelanggan
        if (!empty($data['customers']) && is_array($data['customers'])) {
            $stmt = $pdo->prepare("INSERT INTO `customers`
                (`id`, `customerCode`, `name`, `phone`, `address`, `odpLocation`, `packageId`, `packageName`, `monthlyFee`, `dueDay`, `ipOrPppoe`, `status`, `createdAt`, `syncUpdatedAt`)
                VALUES (:id, :customerCode, :name, :phone, :address, :odpLocation, :packageId, :packageName, :monthlyFee, :dueDay, :ipOrPppoe, :status, :createdAt, :syncUpdatedAt)
                ON DUPLICATE KEY UPDATE
                `customerCode` = VALUES(`customerCode`),
                `name` = VALUES(`name`),
                `phone` = VALUES(`phone`),
                `address` = VALUES(`address`),
                `odpLocation` = VALUES(`odpLocation`),
                `packageId` = VALUES(`packageId`),
                `packageName` = VALUES(`packageName`),
                `monthlyFee` = VALUES(`monthlyFee`),
                `dueDay` = VALUES(`dueDay`),
                `ipOrPppoe` = VALUES(`ipOrPppoe`),
                `status` = VALUES(`status`),
                `createdAt` = IF(`createdAt` > 0, `createdAt`, VALUES(`createdAt`)),
                `syncUpdatedAt` = VALUES(`syncUpdatedAt`);");

            foreach ($data['customers'] as $c) {
                $stmt->execute([
                    ':id'            => $c['id'],
                    ':customerCode'  => $c['customerCode'] ?? '',
                    ':name'          => $c['name'] ?? '',
                    ':phone'         => $c['phone'] ?? '',
                    ':address'       => $c['address'] ?? '',
                    ':odpLocation'   => $c['odpLocation'] ?? '',
                    ':packageId'     => $c['packageId'] ?? 0,
                    ':packageName'   => $c['packageName'] ?? '',
                    ':monthlyFee'    => $c['monthlyFee'] ?? 0,
                    ':dueDay'        => $c['dueDay'] ?? 10,
                    ':ipOrPppoe'     => $c['ipOrPppoe'] ?? '',
                    ':status'        => $c['status'] ?? 'ACTIVE',
                    ':createdAt'     => $c['createdAt'] ?? $serverNow,
                    ':syncUpdatedAt' => $serverNow
                ]);
                clearTombstone($pdo, 'CUSTOMER', $c['id']);
                $stats['customers']++;
            }
        }

        // 2. Simpan Data Paket
        if (!empty($data['packages']) && is_array($data['packages'])) {
            $stmt = $pdo->prepare("INSERT INTO `package_plans`
                (`id`, `name`, `speedMbps`, `price`, `description`, `isActive`, `syncUpdatedAt`)
                VALUES (:id, :name, :speedMbps, :price, :description, :isActive, :syncUpdatedAt)
                ON DUPLICATE KEY UPDATE
                `name` = VALUES(`name`),
                `speedMbps` = VALUES(`speedMbps`),
                `price` = VALUES(`price`),
                `description` = VALUES(`description`),
                `isActive` = VALUES(`isActive`),
                `syncUpdatedAt` = VALUES(`syncUpdatedAt`);");

            foreach ($data['packages'] as $p) {
                $stmt->execute([
                    ':id'            => $p['id'],
                    ':name'          => $p['name'] ?? '',
                    ':speedMbps'     => $p['speedMbps'] ?? 0,
                    ':price'         => $p['price'] ?? 0,
                    ':description'   => $p['description'] ?? '',
                    ':isActive'      => toBoolInt($p['isActive'] ?? null, 1),
                    ':syncUpdatedAt' => $serverNow
                ]);
                clearTombstone($pdo, 'PACKAGE', $p['id']);
                $stats['packages']++;
            }
        }

        // 3. Simpan Data Transaksi (lewati duplikat customerId+periodMonth agar tidak menggagalkan seluruh upload)
        if (!empty($data['transactions']) && is_array($data['transactions'])) {
            $dupCheckStmt = $pdo->prepare("SELECT `id`, `invoiceNumber` FROM `transactions`
                WHERE `customerId` = :customerId AND `periodMonth` = :periodMonth LIMIT 1");

            $stmt = $pdo->prepare("INSERT INTO `transactions`
                (`id`, `invoiceNumber`, `customerId`, `customerName`, `customerCode`, `packageName`, `monthlyFee`, `adminFee`, `discount`, `totalAmount`, `periodMonth`, `paymentMethod`, `cashierName`, `cashierRole`, `notes`, `paidAt`, `isPrinted`, `isDeposited`, `settlementBatchId`, `settlementBatchNumber`, `depositedAt`, `syncUpdatedAt`)
                VALUES (:id, :invoiceNumber, :customerId, :customerName, :customerCode, :packageName, :monthlyFee, :adminFee, :discount, :totalAmount, :periodMonth, :paymentMethod, :cashierName, :cashierRole, :notes, :paidAt, :isPrinted, :isDeposited, :settlementBatchId, :settlementBatchNumber, :depositedAt, :syncUpdatedAt)
                ON DUPLICATE KEY UPDATE
                `invoiceNumber` = VALUES(`invoiceNumber`),
                `customerId` = VALUES(`customerId`),
                `customerName` = VALUES(`customerName`),
                `customerCode` = VALUES(`customerCode`),
                `packageName` = VALUES(`packageName`),
                `monthlyFee` = VALUES(`monthlyFee`),
                `adminFee` = VALUES(`adminFee`),
                `discount` = VALUES(`discount`),
                `totalAmount` = VALUES(`totalAmount`),
                `periodMonth` = VALUES(`periodMonth`),
                `paymentMethod` = VALUES(`paymentMethod`),
                `cashierName` = VALUES(`cashierName`),
                `cashierRole` = VALUES(`cashierRole`),
                `notes` = VALUES(`notes`),
                `paidAt` = VALUES(`paidAt`),
                `isPrinted` = VALUES(`isPrinted`),
                `isDeposited` = VALUES(`isDeposited`),
                `settlementBatchId` = VALUES(`settlementBatchId`),
                `settlementBatchNumber` = VALUES(`settlementBatchNumber`),
                `depositedAt` = VALUES(`depositedAt`),
                `syncUpdatedAt` = VALUES(`syncUpdatedAt`);");

            foreach ($data['transactions'] as $t) {
                $cid = $t['customerId'] ?? 0;
                $pmonth = $t['periodMonth'] ?? '';
                if (!empty($cid) && !empty($pmonth)) {
                    $dupCheckStmt->execute([
                        ':customerId'  => $cid,
                        ':periodMonth' => $pmonth
                    ]);
                    $existingTrx = $dupCheckStmt->fetch();
                    if ($existingTrx && (string)$existingTrx['id'] !== (string)$t['id']) {
                        $skippedDuplicateTransactions[] = [
                            'id'               => safeInt64($t['id']),
                            'invoiceNumber'    => $t['invoiceNumber'] ?? '',
                            'customerId'       => safeInt64($cid),
                            'periodMonth'      => $pmonth,
                            'existing_invoice' => $existingTrx['invoiceNumber'] ?? ''
                        ];
                        continue;
                    }
                }

                $stmt->execute([
                    ':id'                    => $t['id'],
                    ':invoiceNumber'         => $t['invoiceNumber'] ?? '',
                    ':customerId'            => $cid,
                    ':customerName'          => $t['customerName'] ?? '',
                    ':customerCode'          => $t['customerCode'] ?? '',
                    ':packageName'           => $t['packageName'] ?? '',
                    ':monthlyFee'            => $t['monthlyFee'] ?? 0,
                    ':adminFee'              => $t['adminFee'] ?? 0,
                    ':discount'              => $t['discount'] ?? 0,
                    ':totalAmount'           => $t['totalAmount'] ?? 0,
                    ':periodMonth'           => $pmonth,
                    ':paymentMethod'         => $t['paymentMethod'] ?? 'TUNAI',
                    ':cashierName'           => $t['cashierName'] ?? 'Kasir Utama',
                    ':cashierRole'           => $t['cashierRole'] ?? 'KASIR',
                    ':notes'                 => $t['notes'] ?? '',
                    ':paidAt'                => $t['paidAt'] ?? $serverNow,
                    ':isPrinted'             => toBoolInt($t['isPrinted'] ?? null, 0),
                    ':isDeposited'           => toBoolInt($t['isDeposited'] ?? null, 0),
                    ':settlementBatchId'     => $t['settlementBatchId'] ?? null,
                    ':settlementBatchNumber' => $t['settlementBatchNumber'] ?? null,
                    ':depositedAt'           => $t['depositedAt'] ?? null,
                    ':syncUpdatedAt'         => $serverNow
                ]);
                clearTombstone($pdo, 'TRANSACTION', $t['id']);
                $stats['transactions']++;
            }
        }

        // 4. Simpan Data Setoran Kasir (mendukung key settlement_batches maupun settlements)
        $settlementRows = !empty($data['settlement_batches']) && is_array($data['settlement_batches'])
            ? $data['settlement_batches']
            : ((!empty($data['settlements']) && is_array($data['settlements'])) ? $data['settlements'] : []);
        if (!empty($settlementRows)) {
            $stmt = $pdo->prepare("INSERT INTO `settlement_batches`
                (`id`, `batchNumber`, `periodMonth`, `cashierName`, `recipientName`, `totalAmount`, `totalCashAmount`, `totalNonCashAmount`, `customerCount`, `notes`, `createdAt`, `syncUpdatedAt`)
                VALUES (:id, :batchNumber, :periodMonth, :cashierName, :recipientName, :totalAmount, :totalCashAmount, :totalNonCashAmount, :customerCount, :notes, :createdAt, :syncUpdatedAt)
                ON DUPLICATE KEY UPDATE
                `batchNumber` = VALUES(`batchNumber`),
                `periodMonth` = VALUES(`periodMonth`),
                `cashierName` = VALUES(`cashierName`),
                `recipientName` = VALUES(`recipientName`),
                `totalAmount` = VALUES(`totalAmount`),
                `totalCashAmount` = VALUES(`totalCashAmount`),
                `totalNonCashAmount` = VALUES(`totalNonCashAmount`),
                `customerCount` = VALUES(`customerCount`),
                `notes` = VALUES(`notes`),
                `syncUpdatedAt` = VALUES(`syncUpdatedAt`);");

            foreach ($settlementRows as $sb) {
                $stmt->execute([
                    ':id'                 => $sb['id'],
                    ':batchNumber'        => $sb['batchNumber'] ?? '',
                    ':periodMonth'        => $sb['periodMonth'] ?? '',
                    ':cashierName'        => $sb['cashierName'] ?? '',
                    ':recipientName'      => $sb['recipientName'] ?? 'Owner / Admin',
                    ':totalAmount'        => $sb['totalAmount'] ?? 0,
                    ':totalCashAmount'    => $sb['totalCashAmount'] ?? 0,
                    ':totalNonCashAmount' => $sb['totalNonCashAmount'] ?? 0,
                    ':customerCount'      => $sb['customerCount'] ?? 0,
                    ':notes'              => $sb['notes'] ?? '',
                    ':createdAt'          => $sb['createdAt'] ?? $serverNow,
                    ':syncUpdatedAt'      => $serverNow
                ]);
                clearTombstone($pdo, 'SETTLEMENT', $sb['id']);
                $stats['settlements']++;
            }
        }

        // 5. Simpan Data Staf
        if (!empty($data['staff']) && is_array($data['staff'])) {
            $stmt = $pdo->prepare("INSERT INTO `staff_members`
                (`id`, `username`, `name`, `role`, `phone`, `pin`, `isActive`, `syncUpdatedAt`)
                VALUES (:id, :username, :name, :role, :phone, :pin, :isActive, :syncUpdatedAt)
                ON DUPLICATE KEY UPDATE
                `username` = VALUES(`username`),
                `name` = VALUES(`name`),
                `role` = VALUES(`role`),
                `phone` = VALUES(`phone`),
                `pin` = VALUES(`pin`),
                `isActive` = VALUES(`isActive`),
                `syncUpdatedAt` = VALUES(`syncUpdatedAt`);");

            foreach ($data['staff'] as $s) {
                $stmt->execute([
                    ':id'            => $s['id'],
                    ':username'      => $s['username'] ?? '',
                    ':name'          => $s['name'] ?? '',
                    ':role'          => $s['role'] ?? 'KASIR',
                    ':phone'         => $s['phone'] ?? '',
                    ':pin'           => $s['pin'] ?? '1234',
                    ':isActive'      => toBoolInt($s['isActive'] ?? null, 1),
                    ':syncUpdatedAt' => $serverNow
                ]);
                clearTombstone($pdo, 'STAFF', $s['id']);
                $stats['staff']++;
            }
        }

        // 5b. Simpan Kategori Pengeluaran
        if (!empty($data['expense_categories']) && is_array($data['expense_categories'])) {
            $stmt = $pdo->prepare("INSERT INTO `expense_categories`
                (`id`, `name`, `iconKey`, `colorHex`, `isDefault`, `syncUpdatedAt`)
                VALUES (:id, :name, :iconKey, :colorHex, :isDefault, :syncUpdatedAt)
                ON DUPLICATE KEY UPDATE
                `name` = VALUES(`name`),
                `iconKey` = VALUES(`iconKey`),
                `colorHex` = VALUES(`colorHex`),
                `isDefault` = VALUES(`isDefault`),
                `syncUpdatedAt` = VALUES(`syncUpdatedAt`);");

            foreach ($data['expense_categories'] as $ec) {
                $stmt->execute([
                    ':id'            => $ec['id'],
                    ':name'          => $ec['name'] ?? 'Lain-lain',
                    ':iconKey'       => $ec['iconKey'] ?? 'OTHER',
                    ':colorHex'      => $ec['colorHex'] ?? '#64748B',
                    ':isDefault'     => toBoolInt($ec['isDefault'] ?? null, 0),
                    ':syncUpdatedAt' => $serverNow
                ]);
                clearTombstone($pdo, 'EXPENSE_CATEGORY', $ec['id']);
                $stats['expense_categories']++;
            }
        }

        // 5c. Simpan Catatan Pengeluaran
        if (!empty($data['expenses']) && is_array($data['expenses'])) {
            $stmt = $pdo->prepare("INSERT INTO `expenses`
                (`id`, `title`, `categoryId`, `categoryName`, `categoryColorHex`, `amount`, `paymentMethod`, `expenseDate`, `notes`, `recordedBy`, `createdAt`, `syncUpdatedAt`)
                VALUES (:id, :title, :categoryId, :categoryName, :categoryColorHex, :amount, :paymentMethod, :expenseDate, :notes, :recordedBy, :createdAt, :syncUpdatedAt)
                ON DUPLICATE KEY UPDATE
                `title` = VALUES(`title`),
                `categoryId` = VALUES(`categoryId`),
                `categoryName` = VALUES(`categoryName`),
                `categoryColorHex` = VALUES(`categoryColorHex`),
                `amount` = VALUES(`amount`),
                `paymentMethod` = VALUES(`paymentMethod`),
                `expenseDate` = VALUES(`expenseDate`),
                `notes` = VALUES(`notes`),
                `recordedBy` = VALUES(`recordedBy`),
                `createdAt` = IF(`createdAt` > 0, `createdAt`, VALUES(`createdAt`)),
                `syncUpdatedAt` = VALUES(`syncUpdatedAt`);");

            foreach ($data['expenses'] as $ex) {
                $stmt->execute([
                    ':id'               => $ex['id'],
                    ':title'            => $ex['title'] ?? '',
                    ':categoryId'       => $ex['categoryId'] ?? 0,
                    ':categoryName'     => $ex['categoryName'] ?? 'Lain-lain',
                    ':categoryColorHex' => $ex['categoryColorHex'] ?? '#64748B',
                    ':amount'           => $ex['amount'] ?? 0,
                    ':paymentMethod'    => $ex['paymentMethod'] ?? 'TUNAI',
                    ':expenseDate'      => $ex['expenseDate'] ?? $serverNow,
                    ':notes'            => $ex['notes'] ?? '',
                    ':recordedBy'       => $ex['recordedBy'] ?? 'Admin',
                    ':createdAt'        => $ex['createdAt'] ?? $serverNow,
                    ':syncUpdatedAt'    => $serverNow
                ]);
                clearTombstone($pdo, 'EXPENSE', $ex['id']);
                $stats['expenses']++;
            }
        }

        // 6. Simpan Pengaturan Aplikasi (Printer & QRIS) jika dikirim
        if (!empty($data['settings']) && is_array($data['settings'])) {
            $st = $data['settings'];
            $stmtSt = $pdo->prepare("INSERT INTO `app_settings`
                (`id`, `businessName`, `businessAddress`, `businessPhone`, `footerMessage`, `receiptTemplate`, `feedLines`, `isAutoCutEnabled`, `printerMacAddress`, `printerName`, `qrisRawPayload`, `qrisMerchantName`, `qrisMerchantCity`, `qrisNmid`, `qrisIsCustom`, `qrisImagePath`, `updatedAt`)
                VALUES (:id, :businessName, :businessAddress, :businessPhone, :footerMessage, :receiptTemplate, :feedLines, :isAutoCutEnabled, :printerMacAddress, :printerName, :qrisRawPayload, :qrisMerchantName, :qrisMerchantCity, :qrisNmid, :qrisIsCustom, :qrisImagePath, :updatedAt)
                ON DUPLICATE KEY UPDATE
                `businessName` = VALUES(`businessName`),
                `businessAddress` = VALUES(`businessAddress`),
                `businessPhone` = VALUES(`businessPhone`),
                `footerMessage` = VALUES(`footerMessage`),
                `receiptTemplate` = VALUES(`receiptTemplate`),
                `feedLines` = VALUES(`feedLines`),
                `isAutoCutEnabled` = VALUES(`isAutoCutEnabled`),
                `printerMacAddress` = VALUES(`printerMacAddress`),
                `printerName` = VALUES(`printerName`),
                `qrisRawPayload` = VALUES(`qrisRawPayload`),
                `qrisMerchantName` = VALUES(`qrisMerchantName`),
                `qrisMerchantCity` = VALUES(`qrisMerchantCity`),
                `qrisNmid` = VALUES(`qrisNmid`),
                `qrisIsCustom` = VALUES(`qrisIsCustom`),
                `qrisImagePath` = VALUES(`qrisImagePath`),
                `updatedAt` = VALUES(`updatedAt`);");

            $stmtSt->execute([
                ':id'                => !empty($st['id']) ? $st['id'] : 'GLOBAL_CONFIG',
                ':businessName'      => $st['businessName'] ?? 'Go billing',
                ':businessAddress'   => $st['businessAddress'] ?? '',
                ':businessPhone'     => $st['businessPhone'] ?? '',
                ':footerMessage'     => $st['footerMessage'] ?? '',
                ':receiptTemplate'   => $st['receiptTemplate'] ?? 'MODERN',
                ':feedLines'         => isset($st['feedLines']) ? (int)$st['feedLines'] : 1,
                ':isAutoCutEnabled'  => toBoolInt($st['isAutoCutEnabled'] ?? null, 0),
                ':printerMacAddress' => $st['printerMacAddress'] ?? null,
                ':printerName'       => $st['printerName'] ?? null,
                ':qrisRawPayload'    => $st['qrisRawPayload'] ?? null,
                ':qrisMerchantName'  => $st['qrisMerchantName'] ?? '',
                ':qrisMerchantCity'  => $st['qrisMerchantCity'] ?? '',
                ':qrisNmid'          => $st['qrisNmid'] ?? '',
                ':qrisIsCustom'      => toBoolInt($st['qrisIsCustom'] ?? null, 0),
                ':qrisImagePath'     => $st['qrisImagePath'] ?? null,
                ':updatedAt'         => $serverNow
            ]);
            $stats['settings'] = 1;
        }

        $pdo->commit();

        $msg = 'Sinkronisasi berhasil! Semua data tersimpan di MySQL server.';
        if (!empty($skippedDuplicateTransactions)) {
            $msg .= ' (' . count($skippedDuplicateTransactions) . ' transaksi duplikat dilewati otomatis)';
        }

        echo json_encode([
            'status'                         => 'success',
            'code'                           => 200,
            'message'                        => $msg,
            'server_time'                    => $serverNow,
            'stats'                          => $stats,
            'skipped_duplicate_transactions' => $skippedDuplicateTransactions
        ]);
        exit();

    } catch (Exception $e) {
        if ($pdo->inTransaction()) {
            $pdo->rollBack();
        }
        $isDuplicate = isDuplicateKeyException($e);
        http_response_code($isDuplicate ? 409 : 500);
        echo json_encode([
            'status'  => $isDuplicate ? 'duplicate_rejected' : 'error',
            'code'    => $isDuplicate ? 409 : 500,
            'message' => 'Gagal menyimpan ke MySQL: ' . $e->getMessage()
        ]);
        exit();
    }
}

// (C) DOWNLOAD SEMUA DATA (FULL SYNC - DARI MYSQL KE APLIKASI ANDROID)
if ($action === 'download_all' || $action === 'get_all_data') {
    try {
        // Ambil server_time SEBELUM query agar write bersamaan tidak terlewat di delta sync berikutnya
        $serverTime = nowMs();

        $customers         = array_map('normalizeCustomerRow', $pdo->query("SELECT * FROM `customers` ORDER BY `name` ASC")->fetchAll());
        $packages          = array_map('normalizePackageRow', $pdo->query("SELECT * FROM `package_plans` ORDER BY `price` ASC")->fetchAll());
        $transactions      = array_map('normalizeTransactionRow', $pdo->query("SELECT * FROM `transactions` ORDER BY `paidAt` DESC")->fetchAll());
        $settlements       = array_map('normalizeSettlementRow', $pdo->query("SELECT * FROM `settlement_batches` ORDER BY `createdAt` DESC")->fetchAll());
        $staff             = array_map('normalizeStaffRow', $pdo->query("SELECT * FROM `staff_members` ORDER BY `name` ASC")->fetchAll());
        $expenseCategories = array_map('normalizeExpenseCategoryRow', $pdo->query("SELECT * FROM `expense_categories` ORDER BY `isDefault` DESC, `name` ASC")->fetchAll());
        $expenses          = array_map('normalizeExpenseRow', $pdo->query("SELECT * FROM `expenses` ORDER BY `expenseDate` DESC, `id` DESC")->fetchAll());

        $settingsRaw = $pdo->query("SELECT * FROM `app_settings` WHERE `id` = 'GLOBAL_CONFIG' LIMIT 1")->fetch();
        $settings = $settingsRaw ? normalizeSettingsRow($settingsRaw) : null;

        echo json_encode([
            'status'      => 'success',
            'code'        => 200,
            'mode'        => 'full',
            'server_time' => $serverTime,
            'data'        => [
                'customers'          => $customers,
                'packages'           => $packages,
                'transactions'       => $transactions,
                'settlements'        => $settlements,
                'settlement_batches' => $settlements,
                'staff'              => $staff,
                'expense_categories' => $expenseCategories,
                'expenses'           => $expenses,
                'settings'           => $settings
            ]
        ]);
        exit();

    } catch (Exception $e) {
        http_response_code(500);
        echo json_encode([
            'status'  => 'error',
            'code'    => 500,
            'message' => 'Gagal mengunduh dari MySQL: ' . $e->getMessage()
        ]);
        exit();
    }
}

// (C2) DELTA SYNC (HANYA DATA BERUBAH & TOMBSTONE HAPUS SEJAK CURSOR)
if ($action === 'get_delta' || $action === 'sync_delta' || $action === 'get_changes_since') {
    $since = safeInt64($_GET['since'] ?? ($_POST['since'] ?? ($jsonData['since'] ?? 0)));
    if ($since < 0) $since = 0;

    try {
        $serverTime = nowMs();

        $custStmt = $pdo->prepare("SELECT * FROM `customers` WHERE `syncUpdatedAt` > :since ORDER BY `syncUpdatedAt` ASC");
        $custStmt->execute([':since' => $since]);
        $customers = array_map('normalizeCustomerRow', $custStmt->fetchAll());

        $pkgStmt = $pdo->prepare("SELECT * FROM `package_plans` WHERE `syncUpdatedAt` > :since ORDER BY `syncUpdatedAt` ASC");
        $pkgStmt->execute([':since' => $since]);
        $packages = array_map('normalizePackageRow', $pkgStmt->fetchAll());

        $trxStmt = $pdo->prepare("SELECT * FROM `transactions` WHERE `syncUpdatedAt` > :since ORDER BY `syncUpdatedAt` ASC");
        $trxStmt->execute([':since' => $since]);
        $transactions = array_map('normalizeTransactionRow', $trxStmt->fetchAll());

        $setStmt = $pdo->prepare("SELECT * FROM `settlement_batches` WHERE `syncUpdatedAt` > :since ORDER BY `syncUpdatedAt` ASC");
        $setStmt->execute([':since' => $since]);
        $settlements = array_map('normalizeSettlementRow', $setStmt->fetchAll());

        $staffStmt = $pdo->prepare("SELECT * FROM `staff_members` WHERE `syncUpdatedAt` > :since ORDER BY `syncUpdatedAt` ASC");
        $staffStmt->execute([':since' => $since]);
        $staff = array_map('normalizeStaffRow', $staffStmt->fetchAll());

        $expCatStmt = $pdo->prepare("SELECT * FROM `expense_categories` WHERE `syncUpdatedAt` > :since ORDER BY `syncUpdatedAt` ASC");
        $expCatStmt->execute([':since' => $since]);
        $expenseCategories = array_map('normalizeExpenseCategoryRow', $expCatStmt->fetchAll());

        $expStmt = $pdo->prepare("SELECT * FROM `expenses` WHERE `syncUpdatedAt` > :since ORDER BY `syncUpdatedAt` ASC");
        $expStmt->execute([':since' => $since]);
        $expenses = array_map('normalizeExpenseRow', $expStmt->fetchAll());

        $settingsStmt = $pdo->prepare("SELECT * FROM `app_settings` WHERE `id` = 'GLOBAL_CONFIG' AND `updatedAt` > :since LIMIT 1");
        $settingsStmt->execute([':since' => $since]);
        $settingsRaw = $settingsStmt->fetch();
        $settings = $settingsRaw ? normalizeSettingsRow($settingsRaw) : null;

        $tbStmt = $pdo->prepare("SELECT `entityType`, `entityId` FROM `sync_tombstones` WHERE `deletedAtMs` > :since");
        $tbStmt->execute([':since' => $since]);
        $tombstones = $tbStmt->fetchAll();

        $deletedMap = [
            'customers'          => [],
            'packages'           => [],
            'transactions'       => [],
            'settlements'        => [],
            'staff'              => [],
            'expense_categories' => [],
            'expenses'           => []
        ];
        foreach ($tombstones as $tb) {
            $type = strtoupper($tb['entityType'] ?? '');
            $eid = safeInt64($tb['entityId'] ?? 0);
            if ($eid <= 0) continue;
            if ($type === 'CUSTOMER') $deletedMap['customers'][] = $eid;
            elseif ($type === 'PACKAGE') $deletedMap['packages'][] = $eid;
            elseif ($type === 'TRANSACTION') $deletedMap['transactions'][] = $eid;
            elseif ($type === 'SETTLEMENT') $deletedMap['settlements'][] = $eid;
            elseif ($type === 'STAFF') $deletedMap['staff'][] = $eid;
            elseif ($type === 'EXPENSE_CATEGORY') $deletedMap['expense_categories'][] = $eid;
            elseif ($type === 'EXPENSE') $deletedMap['expenses'][] = $eid;
        }

        // Bersihkan tombstone yang sudah lebih dari 30 hari agar tabel tetap ramping
        try {
            $cutoffMs = $serverTime - 2592000000;
            $pruneStmt = $pdo->prepare("DELETE FROM `sync_tombstones` WHERE `deletedAtMs` < :cutoff");
            $pruneStmt->execute([':cutoff' => $cutoffMs]);
        } catch (Exception $e) {}

        $hasChanges = !empty($customers) || !empty($packages) || !empty($transactions)
            || !empty($settlements) || !empty($staff) || !empty($expenseCategories)
            || !empty($expenses) || ($settings !== null) || !empty($tombstones);

        echo json_encode([
            'status'      => 'success',
            'code'        => 200,
            'mode'        => 'delta',
            'since'       => $since,
            'server_time' => $serverTime,
            'has_changes' => $hasChanges,
            'data'        => [
                'customers'          => $customers,
                'packages'           => $packages,
                'transactions'       => $transactions,
                'settlements'        => $settlements,
                'settlement_batches' => $settlements,
                'staff'              => $staff,
                'expense_categories' => $expenseCategories,
                'expenses'           => $expenses,
                'settings'           => $settings,
                'deleted'            => $deletedMap
            ]
        ]);
        exit();
    } catch (Exception $e) {
        http_response_code(500);
        echo json_encode([
            'status'  => 'error',
            'code'    => 500,
            'message' => 'Gagal mengambil delta sync: ' . $e->getMessage()
        ]);
        exit();
    }
}

// (D) PUSH TRANSAKSI TUNGGAL (AUTO-SYNC KETIKA BAYAR)
if ($action === 'push_transaction') {
    $t = $jsonData['transaction'] ?? ($_POST['transaction'] ?? []);
    if (is_string($t)) $t = json_decode($t, true, 512, JSON_BIGINT_AS_STRING);
    if (empty($t) && !empty($jsonData['id'])) $t = $jsonData;

    if (empty($t) || empty($t['id']) || empty($t['invoiceNumber'])) {
        http_response_code(400);
        echo json_encode([
            'status'  => 'error',
            'code'    => 400,
            'message' => 'Data transaksi tidak lengkap (ID atau Nomor Invoice wajib diisi)'
        ]);
        exit();
    }

    try {
        // CEK DUPLIKASI PEMBAYARAN
        if (!empty($t['customerId']) && !empty($t['periodMonth'])) {
            $checkStmt = $pdo->prepare("SELECT * FROM `transactions`
                WHERE `customerId` = :customerId AND `periodMonth` = :periodMonth
                LIMIT 1");
            $checkStmt->execute([
                ':customerId'  => $t['customerId'],
                ':periodMonth' => $t['periodMonth']
            ]);
            $existingTrx = $checkStmt->fetch();

            if ($existingTrx && (string)$existingTrx['id'] !== (string)$t['id']) {
                $existingTrx = normalizeTransactionRow($existingTrx);
                http_response_code(409);
                echo json_encode([
                    'status'               => 'duplicate_rejected',
                    'code'                 => 409,
                    'is_duplicate'         => true,
                    'message'              => "Tagihan {$existingTrx['customerName']} periode {$existingTrx['periodMonth']} sudah dibayar sebelumnya oleh {$existingTrx['cashierName']} (No. Faktur: {$existingTrx['invoiceNumber']}). Pembuatan invoice kedua dicegah!",
                    'existing_invoice'     => $existingTrx['invoiceNumber'],
                    'existing_transaction' => $existingTrx
                ]);
                exit();
            }
        }

        $serverNow = nowMs();
        $stmt = $pdo->prepare("INSERT INTO `transactions`
            (`id`, `invoiceNumber`, `customerId`, `customerName`, `customerCode`, `packageName`, `monthlyFee`, `adminFee`, `discount`, `totalAmount`, `periodMonth`, `paymentMethod`, `cashierName`, `cashierRole`, `notes`, `paidAt`, `isPrinted`, `isDeposited`, `settlementBatchId`, `settlementBatchNumber`, `depositedAt`, `syncUpdatedAt`)
            VALUES (:id, :invoiceNumber, :customerId, :customerName, :customerCode, :packageName, :monthlyFee, :adminFee, :discount, :totalAmount, :periodMonth, :paymentMethod, :cashierName, :cashierRole, :notes, :paidAt, :isPrinted, :isDeposited, :settlementBatchId, :settlementBatchNumber, :depositedAt, :syncUpdatedAt)
            ON DUPLICATE KEY UPDATE
            `customerName` = VALUES(`customerName`),
            `packageName` = VALUES(`packageName`),
            `monthlyFee` = VALUES(`monthlyFee`),
            `adminFee` = VALUES(`adminFee`),
            `discount` = VALUES(`discount`),
            `totalAmount` = VALUES(`totalAmount`),
            `periodMonth` = VALUES(`periodMonth`),
            `paymentMethod` = VALUES(`paymentMethod`),
            `cashierName` = VALUES(`cashierName`),
            `cashierRole` = VALUES(`cashierRole`),
            `notes` = VALUES(`notes`),
            `isPrinted` = VALUES(`isPrinted`),
            `isDeposited` = VALUES(`isDeposited`),
            `settlementBatchId` = VALUES(`settlementBatchId`),
            `settlementBatchNumber` = VALUES(`settlementBatchNumber`),
            `depositedAt` = VALUES(`depositedAt`),
            `syncUpdatedAt` = VALUES(`syncUpdatedAt`);");

        $stmt->execute([
            ':id'                    => $t['id'],
            ':invoiceNumber'         => $t['invoiceNumber'],
            ':customerId'            => $t['customerId'] ?? 0,
            ':customerName'          => $t['customerName'] ?? '',
            ':customerCode'          => $t['customerCode'] ?? '',
            ':packageName'           => $t['packageName'] ?? '',
            ':monthlyFee'            => $t['monthlyFee'] ?? 0,
            ':adminFee'              => $t['adminFee'] ?? 0,
            ':discount'              => $t['discount'] ?? 0,
            ':totalAmount'           => $t['totalAmount'] ?? 0,
            ':periodMonth'           => $t['periodMonth'] ?? '',
            ':paymentMethod'         => $t['paymentMethod'] ?? 'TUNAI',
            ':cashierName'           => $t['cashierName'] ?? 'Kasir Utama',
            ':cashierRole'           => $t['cashierRole'] ?? 'KASIR',
            ':notes'                 => $t['notes'] ?? '',
            ':paidAt'                => $t['paidAt'] ?? $serverNow,
            ':isPrinted'             => toBoolInt($t['isPrinted'] ?? null, 0),
            ':isDeposited'           => toBoolInt($t['isDeposited'] ?? null, 0),
            ':settlementBatchId'     => $t['settlementBatchId'] ?? null,
            ':settlementBatchNumber' => $t['settlementBatchNumber'] ?? null,
            ':depositedAt'           => $t['depositedAt'] ?? null,
            ':syncUpdatedAt'         => $serverNow
        ]);
        clearTombstone($pdo, 'TRANSACTION', $t['id']);

        echo json_encode([
            'status'          => 'success',
            'code'            => 200,
            'server_time'     => $serverNow,
            'sync_updated_at' => $serverNow,
            'message'         => 'Transaksi berhasil disimpan ke database MySQL!'
        ]);
        exit();
    } catch (Exception $e) {
        if (isDuplicateKeyException($e)) {
            http_response_code(409);
            echo json_encode([
                'status'       => 'duplicate_rejected',
                'code'         => 409,
                'is_duplicate' => true,
                'message'      => "Tagihan periode " . ($t['periodMonth'] ?? '') . " untuk pelanggan ini sudah pernah dibayar sebelumnya di database. Pembuatan invoice ganda dicegah!"
            ]);
            exit();
        }
        http_response_code(500);
        echo json_encode([
            'status'  => 'error',
            'code'    => 500,
            'message' => 'Gagal menyimpan transaksi: ' . $e->getMessage()
        ]);
        exit();
    }
}

// (E) PUSH PELANGGAN TUNGGAL (DENGAN DETEKSI KONFLIK EDIT REAL-TIME)
if ($action === 'push_customer') {
    $c = $jsonData['customer'] ?? ($_POST['customer'] ?? []);
    if (is_string($c)) $c = json_decode($c, true, 512, JSON_BIGINT_AS_STRING);
    if (empty($c) && !empty($jsonData['id'])) $c = $jsonData;

    if (empty($c) || empty($c['id']) || empty($c['name'])) {
        http_response_code(400);
        echo json_encode([
            'status'  => 'error',
            'code'    => 400,
            'message' => 'Data pelanggan tidak lengkap (ID dan Nama wajib diisi)'
        ]);
        exit();
    }

    $expectedUpdatedAt = readExpectedUpdatedAt($jsonData);
    $forceOverwrite = readForceOverwrite($jsonData);

    $pdo->beginTransaction();
    try {
        $conflict = checkEditConflict(
            $pdo, 'customers', $c['id'], $expectedUpdatedAt, $forceOverwrite,
            'CUSTOMER', 'Pelanggan', 'normalizeCustomerRow'
        );
        if ($conflict !== null) {
            $pdo->rollBack();
            http_response_code(409);
            echo json_encode($conflict);
            exit();
        }

        $serverNow = nowMs();
        $stmt = $pdo->prepare("INSERT INTO `customers`
            (`id`, `customerCode`, `name`, `phone`, `address`, `odpLocation`, `packageId`, `packageName`, `monthlyFee`, `dueDay`, `ipOrPppoe`, `status`, `createdAt`, `syncUpdatedAt`)
            VALUES (:id, :customerCode, :name, :phone, :address, :odpLocation, :packageId, :packageName, :monthlyFee, :dueDay, :ipOrPppoe, :status, :createdAt, :syncUpdatedAt)
            ON DUPLICATE KEY UPDATE
            `customerCode` = VALUES(`customerCode`),
            `name` = VALUES(`name`),
            `phone` = VALUES(`phone`),
            `address` = VALUES(`address`),
            `odpLocation` = VALUES(`odpLocation`),
            `packageId` = VALUES(`packageId`),
            `packageName` = VALUES(`packageName`),
            `monthlyFee` = VALUES(`monthlyFee`),
            `dueDay` = VALUES(`dueDay`),
            `ipOrPppoe` = VALUES(`ipOrPppoe`),
            `status` = VALUES(`status`),
            `createdAt` = IF(`createdAt` > 0, `createdAt`, VALUES(`createdAt`)),
            `syncUpdatedAt` = VALUES(`syncUpdatedAt`);");

        $stmt->execute([
            ':id'            => $c['id'],
            ':customerCode'  => $c['customerCode'] ?? '',
            ':name'          => $c['name'],
            ':phone'         => $c['phone'] ?? '',
            ':address'       => $c['address'] ?? '',
            ':odpLocation'   => $c['odpLocation'] ?? '',
            ':packageId'     => $c['packageId'] ?? 0,
            ':packageName'   => $c['packageName'] ?? '',
            ':monthlyFee'    => $c['monthlyFee'] ?? 0,
            ':dueDay'        => $c['dueDay'] ?? 10,
            ':ipOrPppoe'     => $c['ipOrPppoe'] ?? '',
            ':status'        => $c['status'] ?? 'ACTIVE',
            ':createdAt'     => $c['createdAt'] ?? $serverNow,
            ':syncUpdatedAt' => $serverNow
        ]);
        clearTombstone($pdo, 'CUSTOMER', $c['id']);
        $pdo->commit();

        echo json_encode([
            'status'          => 'success',
            'code'            => 200,
            'server_time'     => $serverNow,
            'sync_updated_at' => $serverNow,
            'message'         => 'Pelanggan berhasil disimpan ke database MySQL!'
        ]);
        exit();
    } catch (Exception $e) {
        if ($pdo->inTransaction()) $pdo->rollBack();
        http_response_code(500);
        echo json_encode([
            'status'  => 'error',
            'code'    => 500,
            'message' => 'Gagal menyimpan pelanggan: ' . $e->getMessage()
        ]);
        exit();
    }
}

// (E2) HAPUS DATA TUNGGAL (DENGAN PENCATATAN TOMBSTONE UNTUK DELTA SYNC)
$deleteRoutes = [
    'delete_customer'         => ['table' => 'customers',          'label' => 'Pelanggan',            'type' => 'CUSTOMER'],
    'delete_package'          => ['table' => 'package_plans',      'label' => 'Paket',                'type' => 'PACKAGE'],
    'delete_staff'            => ['table' => 'staff_members',      'label' => 'Staf',                 'type' => 'STAFF'],
    'delete_transaction'      => ['table' => 'transactions',       'label' => 'Transaksi',            'type' => 'TRANSACTION'],
    'delete_settlement'       => ['table' => 'settlement_batches', 'label' => 'Setoran',              'type' => 'SETTLEMENT'],
    'delete_expense_category' => ['table' => 'expense_categories', 'label' => 'Kategori Pengeluaran', 'type' => 'EXPENSE_CATEGORY'],
    'delete_expense'          => ['table' => 'expenses',           'label' => 'Pengeluaran',          'type' => 'EXPENSE'],
];
if (isset($deleteRoutes[$action])) {
    $route = $deleteRoutes[$action];
    $id = $jsonData['id'] ?? ($_POST['id'] ?? ($_GET['id'] ?? 0));
    if (empty($id)) {
        http_response_code(400);
        echo json_encode([
            'status'  => 'error',
            'code'    => 400,
            'message' => "ID {$route['label']} tidak boleh kosong"
        ]);
        exit();
    }

    try {
        $serverNow = nowMs();
        $stmt = $pdo->prepare("DELETE FROM `{$route['table']}` WHERE `id` = :id");
        $stmt->execute([':id' => $id]);
        recordTombstone($pdo, $route['type'], $id, $serverNow);

        echo json_encode([
            'status'      => 'success',
            'code'        => 200,
            'server_time' => $serverNow,
            'message'     => "{$route['label']} berhasil dihapus dari MySQL!"
        ]);
        exit();
    } catch (Exception $e) {
        http_response_code(500);
        echo json_encode([
            'status'  => 'error',
            'code'    => 500,
            'message' => 'Gagal menghapus ' . strtolower($route['label']) . ': ' . $e->getMessage()
        ]);
        exit();
    }
}

// (G) PUSH PAKET INTERNET TUNGGAL (DENGAN DETEKSI KONFLIK EDIT REAL-TIME)
if ($action === 'push_package') {
    $p = $jsonData['package'] ?? ($_POST['package'] ?? []);
    if (is_string($p)) $p = json_decode($p, true, 512, JSON_BIGINT_AS_STRING);
    if (empty($p) && !empty($jsonData['id'])) $p = $jsonData;

    if (empty($p) || empty($p['id']) || empty($p['name'])) {
        http_response_code(400);
        echo json_encode([
            'status'  => 'error',
            'code'    => 400,
            'message' => 'Data paket tidak lengkap (ID dan Nama Paket wajib diisi)'
        ]);
        exit();
    }

    $expectedUpdatedAt = readExpectedUpdatedAt($jsonData);
    $forceOverwrite = readForceOverwrite($jsonData);

    $pdo->beginTransaction();
    try {
        $conflict = checkEditConflict(
            $pdo, 'package_plans', $p['id'], $expectedUpdatedAt, $forceOverwrite,
            'PACKAGE', 'Paket WiFi', 'normalizePackageRow'
        );
        if ($conflict !== null) {
            $pdo->rollBack();
            http_response_code(409);
            echo json_encode($conflict);
            exit();
        }

        $serverNow = nowMs();
        $stmt = $pdo->prepare("INSERT INTO `package_plans`
            (`id`, `name`, `speedMbps`, `price`, `description`, `isActive`, `syncUpdatedAt`)
            VALUES (:id, :name, :speedMbps, :price, :description, :isActive, :syncUpdatedAt)
            ON DUPLICATE KEY UPDATE
            `name` = VALUES(`name`),
            `speedMbps` = VALUES(`speedMbps`),
            `price` = VALUES(`price`),
            `description` = VALUES(`description`),
            `isActive` = VALUES(`isActive`),
            `syncUpdatedAt` = VALUES(`syncUpdatedAt`);");

        $stmt->execute([
            ':id'            => $p['id'],
            ':name'          => $p['name'],
            ':speedMbps'     => $p['speedMbps'] ?? 0,
            ':price'         => $p['price'] ?? 0,
            ':description'   => $p['description'] ?? '',
            ':isActive'      => toBoolInt($p['isActive'] ?? null, 1),
            ':syncUpdatedAt' => $serverNow
        ]);
        clearTombstone($pdo, 'PACKAGE', $p['id']);
        $pdo->commit();

        echo json_encode([
            'status'          => 'success',
            'code'            => 200,
            'server_time'     => $serverNow,
            'sync_updated_at' => $serverNow,
            'message'         => 'Paket internet berhasil disimpan ke database MySQL!'
        ]);
        exit();
    } catch (Exception $e) {
        if ($pdo->inTransaction()) $pdo->rollBack();
        http_response_code(500);
        echo json_encode([
            'status'  => 'error',
            'code'    => 500,
            'message' => 'Gagal menyimpan paket: ' . $e->getMessage()
        ]);
        exit();
    }
}

// (I) PUSH STAF / KASIR TUNGGAL (DENGAN DETEKSI KONFLIK EDIT REAL-TIME)
if ($action === 'push_staff') {
    $s = $jsonData['staff'] ?? ($_POST['staff'] ?? []);
    if (is_string($s)) $s = json_decode($s, true, 512, JSON_BIGINT_AS_STRING);
    if (empty($s) && !empty($jsonData['id'])) $s = $jsonData;

    if (empty($s) || empty($s['id']) || empty($s['username'])) {
        http_response_code(400);
        echo json_encode([
            'status'  => 'error',
            'code'    => 400,
            'message' => 'Data staf tidak lengkap (ID dan Username wajib diisi)'
        ]);
        exit();
    }

    $expectedUpdatedAt = readExpectedUpdatedAt($jsonData);
    $forceOverwrite = readForceOverwrite($jsonData);

    $pdo->beginTransaction();
    try {
        $conflict = checkEditConflict(
            $pdo, 'staff_members', $s['id'], $expectedUpdatedAt, $forceOverwrite,
            'STAFF', 'Staf & Kasir', 'normalizeStaffRow'
        );
        if ($conflict !== null) {
            $pdo->rollBack();
            http_response_code(409);
            echo json_encode($conflict);
            exit();
        }

        $serverNow = nowMs();
        $stmt = $pdo->prepare("INSERT INTO `staff_members`
            (`id`, `username`, `name`, `role`, `phone`, `pin`, `isActive`, `syncUpdatedAt`)
            VALUES (:id, :username, :name, :role, :phone, :pin, :isActive, :syncUpdatedAt)
            ON DUPLICATE KEY UPDATE
            `username` = VALUES(`username`),
            `name` = VALUES(`name`),
            `role` = VALUES(`role`),
            `phone` = VALUES(`phone`),
            `pin` = VALUES(`pin`),
            `isActive` = VALUES(`isActive`),
            `syncUpdatedAt` = VALUES(`syncUpdatedAt`);");

        $stmt->execute([
            ':id'            => $s['id'],
            ':username'      => $s['username'],
            ':name'          => $s['name'] ?? '',
            ':role'          => $s['role'] ?? 'KASIR',
            ':phone'         => $s['phone'] ?? '',
            ':pin'           => $s['pin'] ?? '1234',
            ':isActive'      => toBoolInt($s['isActive'] ?? null, 1),
            ':syncUpdatedAt' => $serverNow
        ]);
        clearTombstone($pdo, 'STAFF', $s['id']);
        $pdo->commit();

        echo json_encode([
            'status'          => 'success',
            'code'            => 200,
            'server_time'     => $serverNow,
            'sync_updated_at' => $serverNow,
            'message'         => 'Data staf berhasil disimpan ke database MySQL!'
        ]);
        exit();
    } catch (Exception $e) {
        if ($pdo->inTransaction()) $pdo->rollBack();
        if (isDuplicateKeyException($e)) {
            http_response_code(409);
            echo json_encode([
                'status'  => 'error',
                'code'    => 409,
                'message' => 'Username staf sudah digunakan oleh akun lain.'
            ]);
            exit();
        }
        http_response_code(500);
        echo json_encode([
            'status'  => 'error',
            'code'    => 500,
            'message' => 'Gagal menyimpan staf: ' . $e->getMessage()
        ]);
        exit();
    }
}

// (L) PUSH SETORAN KASIR TUNGGAL
if ($action === 'push_settlement') {
    $sb = $jsonData['settlement_batch'] ?? ($_POST['settlement_batch'] ?? []);
    if (is_string($sb)) $sb = json_decode($sb, true, 512, JSON_BIGINT_AS_STRING);
    if (empty($sb) && !empty($jsonData['id'])) $sb = $jsonData;

    if (empty($sb) || empty($sb['id']) || empty($sb['batchNumber'])) {
        http_response_code(400);
        echo json_encode([
            'status'  => 'error',
            'code'    => 400,
            'message' => 'Data setoran tidak lengkap (ID dan Nomor Setoran wajib diisi)'
        ]);
        exit();
    }

    try {
        $serverNow = nowMs();
        $stmt = $pdo->prepare("INSERT INTO `settlement_batches`
            (`id`, `batchNumber`, `periodMonth`, `cashierName`, `recipientName`, `totalAmount`, `totalCashAmount`, `totalNonCashAmount`, `customerCount`, `notes`, `createdAt`, `syncUpdatedAt`)
            VALUES (:id, :batchNumber, :periodMonth, :cashierName, :recipientName, :totalAmount, :totalCashAmount, :totalNonCashAmount, :customerCount, :notes, :createdAt, :syncUpdatedAt)
            ON DUPLICATE KEY UPDATE
            `batchNumber` = VALUES(`batchNumber`),
            `periodMonth` = VALUES(`periodMonth`),
            `cashierName` = VALUES(`cashierName`),
            `recipientName` = VALUES(`recipientName`),
            `totalAmount` = VALUES(`totalAmount`),
            `totalCashAmount` = VALUES(`totalCashAmount`),
            `totalNonCashAmount` = VALUES(`totalNonCashAmount`),
            `customerCount` = VALUES(`customerCount`),
            `notes` = VALUES(`notes`),
            `syncUpdatedAt` = VALUES(`syncUpdatedAt`);");

        $stmt->execute([
            ':id'                 => $sb['id'],
            ':batchNumber'        => $sb['batchNumber'],
            ':periodMonth'        => $sb['periodMonth'] ?? '',
            ':cashierName'        => $sb['cashierName'] ?? '',
            ':recipientName'      => $sb['recipientName'] ?? 'Owner / Admin',
            ':totalAmount'        => $sb['totalAmount'] ?? 0,
            ':totalCashAmount'    => $sb['totalCashAmount'] ?? 0,
            ':totalNonCashAmount' => $sb['totalNonCashAmount'] ?? 0,
            ':customerCount'      => $sb['customerCount'] ?? 0,
            ':notes'              => $sb['notes'] ?? '',
            ':createdAt'          => $sb['createdAt'] ?? $serverNow,
            ':syncUpdatedAt'      => $serverNow
        ]);
        clearTombstone($pdo, 'SETTLEMENT', $sb['id']);

        echo json_encode([
            'status'          => 'success',
            'code'            => 200,
            'server_time'     => $serverNow,
            'sync_updated_at' => $serverNow,
            'message'         => 'Data setoran berhasil disimpan ke database MySQL!'
        ]);
        exit();
    } catch (Exception $e) {
        http_response_code(500);
        echo json_encode([
            'status'  => 'error',
            'code'    => 500,
            'message' => 'Gagal menyimpan setoran: ' . $e->getMessage()
        ]);
        exit();
    }
}

// (M1) PUSH KATEGORI PENGELUARAN TUNGGAL (DENGAN DETEKSI KONFLIK EDIT REAL-TIME)
if ($action === 'push_expense_category') {
    $ec = $jsonData['expense_category'] ?? ($_POST['expense_category'] ?? []);
    if (is_string($ec)) $ec = json_decode($ec, true, 512, JSON_BIGINT_AS_STRING);
    if (empty($ec) && !empty($jsonData['id'])) $ec = $jsonData;

    if (empty($ec) || empty($ec['id']) || empty($ec['name'])) {
        http_response_code(400);
        echo json_encode([
            'status'  => 'error',
            'code'    => 400,
            'message' => 'Data kategori pengeluaran tidak lengkap (ID dan Nama wajib diisi)'
        ]);
        exit();
    }

    $expectedUpdatedAt = readExpectedUpdatedAt($jsonData);
    $forceOverwrite = readForceOverwrite($jsonData);

    $pdo->beginTransaction();
    try {
        $conflict = checkEditConflict(
            $pdo, 'expense_categories', $ec['id'], $expectedUpdatedAt, $forceOverwrite,
            'EXPENSE_CATEGORY', 'Kategori Pengeluaran', 'normalizeExpenseCategoryRow'
        );
        if ($conflict !== null) {
            $pdo->rollBack();
            http_response_code(409);
            echo json_encode($conflict);
            exit();
        }

        $serverNow = nowMs();
        $stmt = $pdo->prepare("INSERT INTO `expense_categories`
            (`id`, `name`, `iconKey`, `colorHex`, `isDefault`, `syncUpdatedAt`)
            VALUES (:id, :name, :iconKey, :colorHex, :isDefault, :syncUpdatedAt)
            ON DUPLICATE KEY UPDATE
            `name` = VALUES(`name`),
            `iconKey` = VALUES(`iconKey`),
            `colorHex` = VALUES(`colorHex`),
            `isDefault` = VALUES(`isDefault`),
            `syncUpdatedAt` = VALUES(`syncUpdatedAt`);");

        $stmt->execute([
            ':id'            => $ec['id'],
            ':name'          => $ec['name'],
            ':iconKey'       => $ec['iconKey'] ?? 'OTHER',
            ':colorHex'      => $ec['colorHex'] ?? '#64748B',
            ':isDefault'     => toBoolInt($ec['isDefault'] ?? null, 0),
            ':syncUpdatedAt' => $serverNow
        ]);
        clearTombstone($pdo, 'EXPENSE_CATEGORY', $ec['id']);
        $pdo->commit();

        echo json_encode([
            'status'          => 'success',
            'code'            => 200,
            'server_time'     => $serverNow,
            'sync_updated_at' => $serverNow,
            'message'         => 'Kategori pengeluaran berhasil disimpan ke database MySQL!'
        ]);
        exit();
    } catch (Exception $e) {
        if ($pdo->inTransaction()) $pdo->rollBack();
        http_response_code(500);
        echo json_encode([
            'status'  => 'error',
            'code'    => 500,
            'message' => 'Gagal menyimpan kategori pengeluaran: ' . $e->getMessage()
        ]);
        exit();
    }
}

// (M2) PUSH CATATAN PENGELUARAN TUNGGAL (DENGAN DETEKSI KONFLIK EDIT REAL-TIME)
if ($action === 'push_expense') {
    $ex = $jsonData['expense'] ?? ($_POST['expense'] ?? []);
    if (is_string($ex)) $ex = json_decode($ex, true, 512, JSON_BIGINT_AS_STRING);
    if (empty($ex) && !empty($jsonData['id'])) $ex = $jsonData;

    if (empty($ex) || empty($ex['id']) || empty($ex['title'])) {
        http_response_code(400);
        echo json_encode([
            'status'  => 'error',
            'code'    => 400,
            'message' => 'Data pengeluaran tidak lengkap (ID dan Judul wajib diisi)'
        ]);
        exit();
    }

    $expectedUpdatedAt = readExpectedUpdatedAt($jsonData);
    $forceOverwrite = readForceOverwrite($jsonData);

    $pdo->beginTransaction();
    try {
        $conflict = checkEditConflict(
            $pdo, 'expenses', $ex['id'], $expectedUpdatedAt, $forceOverwrite,
            'EXPENSE', 'Pengeluaran', 'normalizeExpenseRow'
        );
        if ($conflict !== null) {
            $pdo->rollBack();
            http_response_code(409);
            echo json_encode($conflict);
            exit();
        }

        $serverNow = nowMs();
        $stmt = $pdo->prepare("INSERT INTO `expenses`
            (`id`, `title`, `categoryId`, `categoryName`, `categoryColorHex`, `amount`, `paymentMethod`, `expenseDate`, `notes`, `recordedBy`, `createdAt`, `syncUpdatedAt`)
            VALUES (:id, :title, :categoryId, :categoryName, :categoryColorHex, :amount, :paymentMethod, :expenseDate, :notes, :recordedBy, :createdAt, :syncUpdatedAt)
            ON DUPLICATE KEY UPDATE
            `title` = VALUES(`title`),
            `categoryId` = VALUES(`categoryId`),
            `categoryName` = VALUES(`categoryName`),
            `categoryColorHex` = VALUES(`categoryColorHex`),
            `amount` = VALUES(`amount`),
            `paymentMethod` = VALUES(`paymentMethod`),
            `expenseDate` = VALUES(`expenseDate`),
            `notes` = VALUES(`notes`),
            `recordedBy` = VALUES(`recordedBy`),
            `createdAt` = IF(`createdAt` > 0, `createdAt`, VALUES(`createdAt`)),
            `syncUpdatedAt` = VALUES(`syncUpdatedAt`);");

        $stmt->execute([
            ':id'               => $ex['id'],
            ':title'            => $ex['title'],
            ':categoryId'       => $ex['categoryId'] ?? 0,
            ':categoryName'     => $ex['categoryName'] ?? 'Lain-lain',
            ':categoryColorHex' => $ex['categoryColorHex'] ?? '#64748B',
            ':amount'           => $ex['amount'] ?? 0,
            ':paymentMethod'    => $ex['paymentMethod'] ?? 'TUNAI',
            ':expenseDate'      => $ex['expenseDate'] ?? $serverNow,
            ':notes'            => $ex['notes'] ?? '',
            ':recordedBy'       => $ex['recordedBy'] ?? 'Admin',
            ':createdAt'        => $ex['createdAt'] ?? $serverNow,
            ':syncUpdatedAt'    => $serverNow
        ]);
        clearTombstone($pdo, 'EXPENSE', $ex['id']);
        $pdo->commit();

        echo json_encode([
            'status'          => 'success',
            'code'            => 200,
            'server_time'     => $serverNow,
            'sync_updated_at' => $serverNow,
            'message'         => 'Catatan pengeluaran berhasil disimpan ke database MySQL!'
        ]);
        exit();
    } catch (Exception $e) {
        if ($pdo->inTransaction()) $pdo->rollBack();
        http_response_code(500);
        echo json_encode([
            'status'  => 'error',
            'code'    => 500,
            'message' => 'Gagal menyimpan catatan pengeluaran: ' . $e->getMessage()
        ]);
        exit();
    }
}

// (N) CEK STATUS PEMBAYARAN PELANGGAN
if ($action === 'check_payment_status') {
    $cid = $_GET['customerId'] ?? ($_POST['customerId'] ?? ($jsonData['customerId'] ?? 0));
    $pmonth = $_GET['periodMonth'] ?? ($_POST['periodMonth'] ?? ($jsonData['periodMonth'] ?? ''));

    if (empty($cid) || empty($pmonth)) {
        http_response_code(400);
        echo json_encode(['status' => 'error', 'code' => 400, 'message' => 'Parameter customerId dan periodMonth diperlukan']);
        exit();
    }

    try {
        $stmt = $pdo->prepare("SELECT * FROM `transactions` WHERE `customerId` = :cid AND `periodMonth` = :pmonth LIMIT 1");
        $stmt->execute([':cid' => $cid, ':pmonth' => $pmonth]);
        $existing = $stmt->fetch();

        if ($existing) {
            $existing = normalizeTransactionRow($existing);
            echo json_encode([
                'status'               => 'success',
                'code'                 => 200,
                'is_paid'              => true,
                'existing_invoice'     => $existing['invoiceNumber'],
                'existing_transaction' => $existing,
                'message'              => "Tagihan periode $pmonth sudah lunas (No Faktur: {$existing['invoiceNumber']})"
            ]);
        } else {
            echo json_encode([
                'status'  => 'success',
                'code'    => 200,
                'is_paid' => false,
                'message' => "Tagihan periode $pmonth belum dibayar"
            ]);
        }
        exit();
    } catch (Exception $e) {
        http_response_code(500);
        echo json_encode(['status' => 'error', 'code' => 500, 'message' => 'Gagal memeriksa status: ' . $e->getMessage()]);
        exit();
    }
}

// (P) PUSH PENGATURAN APLIKASI (PRINTER & QRIS)
if ($action === 'push_settings') {
    $s = $jsonData['settings'] ?? ($_POST['settings'] ?? []);
    if (is_string($s)) $s = json_decode($s, true, 512, JSON_BIGINT_AS_STRING);
    if (empty($s) && !empty($jsonData['id'])) $s = $jsonData;

    if (empty($s)) {
        http_response_code(400);
        echo json_encode([
            'status'  => 'error',
            'code'    => 400,
            'message' => 'Data pengaturan tidak lengkap atau format salah'
        ]);
        exit();
    }

    try {
        $serverNow = nowMs();
        $stmt = $pdo->prepare("INSERT INTO `app_settings`
            (`id`, `businessName`, `businessAddress`, `businessPhone`, `footerMessage`, `receiptTemplate`, `feedLines`, `isAutoCutEnabled`, `printerMacAddress`, `printerName`, `qrisRawPayload`, `qrisMerchantName`, `qrisMerchantCity`, `qrisNmid`, `qrisIsCustom`, `qrisImagePath`, `updatedAt`)
            VALUES (:id, :businessName, :businessAddress, :businessPhone, :footerMessage, :receiptTemplate, :feedLines, :isAutoCutEnabled, :printerMacAddress, :printerName, :qrisRawPayload, :qrisMerchantName, :qrisMerchantCity, :qrisNmid, :qrisIsCustom, :qrisImagePath, :updatedAt)
            ON DUPLICATE KEY UPDATE
            `businessName` = VALUES(`businessName`),
            `businessAddress` = VALUES(`businessAddress`),
            `businessPhone` = VALUES(`businessPhone`),
            `footerMessage` = VALUES(`footerMessage`),
            `receiptTemplate` = VALUES(`receiptTemplate`),
            `feedLines` = VALUES(`feedLines`),
            `isAutoCutEnabled` = VALUES(`isAutoCutEnabled`),
            `printerMacAddress` = VALUES(`printerMacAddress`),
            `printerName` = VALUES(`printerName`),
            `qrisRawPayload` = VALUES(`qrisRawPayload`),
            `qrisMerchantName` = VALUES(`qrisMerchantName`),
            `qrisMerchantCity` = VALUES(`qrisMerchantCity`),
            `qrisNmid` = VALUES(`qrisNmid`),
            `qrisIsCustom` = VALUES(`qrisIsCustom`),
            `qrisImagePath` = VALUES(`qrisImagePath`),
            `updatedAt` = VALUES(`updatedAt`);");

        $stmt->execute([
            ':id'                => !empty($s['id']) ? $s['id'] : 'GLOBAL_CONFIG',
            ':businessName'      => $s['businessName'] ?? 'Go billing',
            ':businessAddress'   => $s['businessAddress'] ?? '',
            ':businessPhone'     => $s['businessPhone'] ?? '',
            ':footerMessage'     => $s['footerMessage'] ?? '',
            ':receiptTemplate'   => $s['receiptTemplate'] ?? 'MODERN',
            ':feedLines'         => isset($s['feedLines']) ? (int)$s['feedLines'] : 1,
            ':isAutoCutEnabled'  => toBoolInt($s['isAutoCutEnabled'] ?? null, 0),
            ':printerMacAddress' => $s['printerMacAddress'] ?? null,
            ':printerName'       => $s['printerName'] ?? null,
            ':qrisRawPayload'    => $s['qrisRawPayload'] ?? null,
            ':qrisMerchantName'  => $s['qrisMerchantName'] ?? '',
            ':qrisMerchantCity'  => $s['qrisMerchantCity'] ?? '',
            ':qrisNmid'          => $s['qrisNmid'] ?? '',
            ':qrisIsCustom'      => toBoolInt($s['qrisIsCustom'] ?? null, 0),
            ':qrisImagePath'     => $s['qrisImagePath'] ?? null,
            ':updatedAt'         => $serverNow
        ]);

        echo json_encode([
            'status'          => 'success',
            'code'            => 200,
            'server_time'     => $serverNow,
            'sync_updated_at' => $serverNow,
            'message'         => 'Pengaturan printer & QRIS berhasil disimpan ke database MySQL!'
        ]);
        exit();
    } catch (Exception $e) {
        http_response_code(500);
        echo json_encode([
            'status'  => 'error',
            'code'    => 500,
            'message' => 'Gagal menyimpan pengaturan: ' . $e->getMessage()
        ]);
        exit();
    }
}

// (Q) GET PENGATURAN APLIKASI (PRINTER & QRIS)
if ($action === 'get_settings') {
    try {
        $stmt = $pdo->prepare("SELECT * FROM `app_settings` WHERE `id` = :id LIMIT 1");
        $stmt->execute([':id' => 'GLOBAL_CONFIG']);
        $settings = $stmt->fetch();

        if ($settings) {
            $settings = normalizeSettingsRow($settings);

            echo json_encode([
                'status'  => 'success',
                'code'    => 200,
                'message' => 'Pengaturan printer & QRIS berhasil dimuat dari MySQL',
                'data'    => $settings
            ], JSON_PRETTY_PRINT | JSON_UNESCAPED_UNICODE);
        } else {
            echo json_encode([
                'status'  => 'success',
                'code'    => 200,
                'message' => 'Belum ada data pengaturan di MySQL (menggunakan default)',
                'data'    => null
            ]);
        }
        exit();
    } catch (Exception $e) {
        http_response_code(500);
        echo json_encode([
            'status'  => 'error',
            'code'    => 500,
            'message' => 'Gagal mengambil pengaturan: ' . $e->getMessage()
        ]);
        exit();
    }
}

// (R) LONG-POLLING REAL-TIME WATCH PERUBAHAN DATA (v2.3)
if ($action === 'watch_changes' || $action === 'long_poll_changes') {
    $sinceRaw = $jsonData['since'] ?? ($_GET['since'] ?? ($_POST['since'] ?? 0));
    $sinceMs = safeInt64($sinceRaw);

    $timeoutRaw = $jsonData['timeout'] ?? ($_GET['timeout'] ?? ($_POST['timeout'] ?? 20));
    $timeoutSec = (int)$timeoutRaw;
    if ($timeoutSec < 5) $timeoutSec = 5;
    if ($timeoutSec > 25) $timeoutSec = 25;

    $maxExec = (int)@ini_get('max_execution_time');
    if ($maxExec > 0) {
        $safeMax = $maxExec - 5;
        if ($safeMax < 5) $safeMax = 5;
        if ($timeoutSec > $safeMax) $timeoutSec = $safeMax;
    }

    if (function_exists('session_status') && session_status() === PHP_SESSION_ACTIVE) {
        @session_write_close();
    }
    @ignore_user_abort(false);

    $getLatestChangeMs = function() use ($pdo) {
        $latest = 0;
        $queries = [
            "SELECT MAX(`syncUpdatedAt`) AS max_ts FROM `customers`",
            "SELECT MAX(`syncUpdatedAt`) AS max_ts FROM `package_plans`",
            "SELECT MAX(`syncUpdatedAt`) AS max_ts FROM `transactions`",
            "SELECT MAX(`syncUpdatedAt`) AS max_ts FROM `settlement_batches`",
            "SELECT MAX(`syncUpdatedAt`) AS max_ts FROM `staff_members`",
            "SELECT MAX(`syncUpdatedAt`) AS max_ts FROM `expense_categories`",
            "SELECT MAX(`syncUpdatedAt`) AS max_ts FROM `expenses`",
            "SELECT MAX(`updatedAt`) AS max_ts FROM `app_settings`",
            "SELECT MAX(`deletedAtMs`) AS max_ts FROM `sync_tombstones`"
        ];
        foreach ($queries as $sql) {
            try {
                $stmt = $pdo->query($sql);
                if ($stmt) {
                    $row = $stmt->fetch();
                    $ts = safeInt64($row['max_ts'] ?? 0);
                    if ($ts > $latest) $latest = $ts;
                }
            } catch (Exception $e) {
                // Abaikan tabel yang mungkin belum tersedia di instalasi lama
            }
        }
        return $latest;
    };

    try {
        if ($sinceMs <= 0) {
            $latest = $getLatestChangeMs();
            echo json_encode([
                'status'           => 'success',
                'code'             => 200,
                'has_changes'      => true,
                'latest_change_ms' => $latest,
                'server_time'      => nowMs(),
                'mode'             => 'watch'
            ]);
            exit();
        }

        $deadline = microtime(true) + $timeoutSec;
        $lastChecked = 0;

        while (true) {
            if (connection_aborted()) {
                exit();
            }

            $lastChecked = $getLatestChangeMs();
            if ($lastChecked > $sinceMs) {
                echo json_encode([
                    'status'           => 'success',
                    'code'             => 200,
                    'has_changes'      => true,
                    'latest_change_ms' => $lastChecked,
                    'server_time'      => nowMs(),
                    'mode'             => 'watch'
                ]);
                exit();
            }

            if (microtime(true) >= $deadline) {
                break;
            }

            usleep(1000000);
        }

        echo json_encode([
            'status'           => 'success',
            'code'             => 200,
            'has_changes'      => false,
            'latest_change_ms' => $lastChecked,
            'server_time'      => nowMs(),
            'mode'             => 'watch'
        ]);
        exit();
    } catch (Exception $e) {
        http_response_code(500);
        echo json_encode([
            'status'  => 'error',
            'code'    => 500,
            'message' => 'Gagal memantau perubahan server: ' . $e->getMessage()
        ]);
        exit();
    }
}

// Aksi tidak dikenal
http_response_code(400);
echo json_encode([
    'status'  => 'error',
    'code'    => 400,
    'message' => 'Aksi (' . htmlspecialchars($action) . ') tidak dikenali oleh billingku.php.'
]);
exit();
?>
