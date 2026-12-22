<?php
/**
 * =========================================================================
 * NETPLUS BILLING - REST API & DATABASE SYNC SERVER
 * File: billingku.php
 * Versi: 1.4 (Perbaikan test_connection, Index DB, Sync Upsert & Keamanan)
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
// 3. FUNGSI OTOMATIS MEMBUAT TABEL (AUTO MIGRATION)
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
        `updatedAt` TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
        INDEX (`customerCode`),
        INDEX (`status`)
    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;");

    // Tabel Paket Internet
    $pdo->exec("CREATE TABLE IF NOT EXISTS `package_plans` (
        `id` BIGINT NOT NULL PRIMARY KEY,
        `name` VARCHAR(100) NOT NULL,
        `speedMbps` INT DEFAULT 0,
        `price` BIGINT DEFAULT 0,
        `description` TEXT,
        `isActive` TINYINT(1) DEFAULT 1,
        `updatedAt` TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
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
        `createdAt` TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
        INDEX (`customerId`),
        INDEX (`invoiceNumber`),
        INDEX (`periodMonth`)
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
        INDEX (`batchNumber`),
        INDEX (`periodMonth`)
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
        `updatedAt` TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
        UNIQUE KEY (`username`)
    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;");

    // Tabel Pengaturan Aplikasi (Printer Struk & QRIS Dinamis)
    $pdo->exec("CREATE TABLE IF NOT EXISTS `app_settings` (
        `id` VARCHAR(50) NOT NULL PRIMARY KEY DEFAULT 'GLOBAL_CONFIG',
        `businessName` VARCHAR(150) DEFAULT 'NETPLUS BILLING',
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

    // Safe Column Migrations untuk instalasi database lama
    try { $pdo->exec("ALTER TABLE `staff_members` MODIFY COLUMN `pin` VARCHAR(255) DEFAULT '1234'"); } catch (Exception $e) {}
    try { $pdo->exec("ALTER TABLE `customers` ADD COLUMN `odpLocation` VARCHAR(150) DEFAULT '' AFTER `address`"); } catch (Exception $e) {}
    try { $pdo->exec("ALTER TABLE `customers` ADD COLUMN `ipOrPppoe` VARCHAR(100) DEFAULT '' AFTER `dueDay`"); } catch (Exception $e) {}
    try { $pdo->exec("ALTER TABLE `transactions` ADD COLUMN `settlementBatchId` BIGINT NULL AFTER `isDeposited`"); } catch (Exception $e) {}
    try { $pdo->exec("ALTER TABLE `transactions` ADD COLUMN `settlementBatchNumber` VARCHAR(60) NULL AFTER `settlementBatchId`"); } catch (Exception $e) {}
    try { $pdo->exec("ALTER TABLE `transactions` ADD COLUMN `depositedAt` BIGINT NULL AFTER `settlementBatchNumber`"); } catch (Exception $e) {}
    try { $pdo->exec("ALTER TABLE `app_settings` ADD COLUMN `qrisRawPayload` TEXT"); } catch (Exception $e) {}
    try { $pdo->exec("ALTER TABLE `app_settings` ADD COLUMN `printerMacAddress` VARCHAR(60) DEFAULT NULL"); } catch (Exception $e) {}
}

function ensureTablesReady($pdo, $action = '') {
    $schemaVersion = '1.4';
    $markerFile = rtrim(sys_get_temp_dir(), '/\\') . '/netplus_schema_' . md5(DB_NAME) . '.ver';
    $forceCheck = in_array($action, ['ping', 'test_connection', ''], true);
    $currentVer = is_file($markerFile) ? @file_get_contents($markerFile) : '';

    if (!$forceCheck && $currentVer === $schemaVersion) {
        try {
            $pdo->query("SELECT 1 FROM `app_settings` LIMIT 1");
            return;
        } catch (Exception $e) {
            // Tabel belum ada (misal database baru di-reset), lanjutkan inisialisasi
        }
    }

    try {
        initTables($pdo);
        @file_put_contents($markerFile, $schemaVersion);
    } catch (Exception $e) {
        // Abaikan jika tabel sudah siap
    }
}

function toBoolInt($val, $default = 0) {
    if ($val === null) return (int)$default;
    if (is_bool($val)) return $val ? 1 : 0;
    if (is_int($val) || is_float($val)) return ((int)$val) !== 0 ? 1 : 0;
    if (is_string($val)) {
        $lower = strtolower(trim($val));
        if ($lower === '' ) return (int)$default;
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

// -------------------------------------------------------------
// 4. VALIDASI OTORISASI / API KEY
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
    if (!empty($api_key) && $req_key !== $api_key) {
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
    $keyMatch = empty($api_key) || ($req_key === $api_key);
    echo json_encode([
        'status'         => 'success',
        'code'           => 200,
        'message'        => 'Koneksi ke MySQL Server Netplus Billing Berhasil!',
        'server_time'    => date('Y-m-d H:i:s'),
        'php_version'    => phpversion(),
        'database'       => DB_NAME,
        'api_key_valid'  => $keyMatch,
        'tables_ready'   => true
    ]);
    exit();
}

// (B) SINKRONISASI SEMUA DATA (UPLOAD DARI APLIKASI KE MYSQL)
if ($action === 'sync_all') {
    $data = $jsonData['data'] ?? ($_POST['data'] ?? []);
    if (is_string($data)) {
        $data = json_decode($data, true);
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
        $stats = [
            'customers'    => 0,
            'packages'     => 0,
            'transactions' => 0,
            'settlements'  => 0,
            'staff'        => 0,
            'settings'     => 0
        ];

        // 1. Simpan Data Pelanggan
        if (!empty($data['customers']) && is_array($data['customers'])) {
            $stmt = $pdo->prepare("INSERT INTO `customers` 
                (`id`, `customerCode`, `name`, `phone`, `address`, `odpLocation`, `packageId`, `packageName`, `monthlyFee`, `dueDay`, `ipOrPppoe`, `status`, `createdAt`)
                VALUES (:id, :customerCode, :name, :phone, :address, :odpLocation, :packageId, :packageName, :monthlyFee, :dueDay, :ipOrPppoe, :status, :createdAt)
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
                `createdAt` = IF(`createdAt` > 0, `createdAt`, VALUES(`createdAt`));");

            foreach ($data['customers'] as $c) {
                $stmt->execute([
                    ':id'           => $c['id'],
                    ':customerCode' => $c['customerCode'] ?? '',
                    ':name'         => $c['name'] ?? '',
                    ':phone'        => $c['phone'] ?? '',
                    ':address'      => $c['address'] ?? '',
                    ':odpLocation'  => $c['odpLocation'] ?? '',
                    ':packageId'    => $c['packageId'] ?? 0,
                    ':packageName'  => $c['packageName'] ?? '',
                    ':monthlyFee'   => $c['monthlyFee'] ?? 0,
                    ':dueDay'       => $c['dueDay'] ?? 10,
                    ':ipOrPppoe'    => $c['ipOrPppoe'] ?? '',
                    ':status'       => $c['status'] ?? 'ACTIVE',
                    ':createdAt'    => $c['createdAt'] ?? round(microtime(true) * 1000)
                ]);
                $stats['customers']++;
            }
        }

        // 2. Simpan Data Paket
        if (!empty($data['packages']) && is_array($data['packages'])) {
            $stmt = $pdo->prepare("INSERT INTO `package_plans`
                (`id`, `name`, `speedMbps`, `price`, `description`, `isActive`)
                VALUES (:id, :name, :speedMbps, :price, :description, :isActive)
                ON DUPLICATE KEY UPDATE
                `name` = VALUES(`name`),
                `speedMbps` = VALUES(`speedMbps`),
                `price` = VALUES(`price`),
                `description` = VALUES(`description`),
                `isActive` = VALUES(`isActive`);");

            foreach ($data['packages'] as $p) {
                $stmt->execute([
                    ':id'          => $p['id'],
                    ':name'        => $p['name'] ?? '',
                    ':speedMbps'   => $p['speedMbps'] ?? 0,
                    ':price'       => $p['price'] ?? 0,
                    ':description' => $p['description'] ?? '',
                    ':isActive'    => toBoolInt($p['isActive'] ?? null, 1)
                ]);
                $stats['packages']++;
            }
        }

        // 3. Simpan Data Transaksi
        if (!empty($data['transactions']) && is_array($data['transactions'])) {
            $stmt = $pdo->prepare("INSERT INTO `transactions`
                (`id`, `invoiceNumber`, `customerId`, `customerName`, `customerCode`, `packageName`, `monthlyFee`, `adminFee`, `discount`, `totalAmount`, `periodMonth`, `paymentMethod`, `cashierName`, `cashierRole`, `notes`, `paidAt`, `isPrinted`, `isDeposited`, `settlementBatchId`, `settlementBatchNumber`, `depositedAt`)
                VALUES (:id, :invoiceNumber, :customerId, :customerName, :customerCode, :packageName, :monthlyFee, :adminFee, :discount, :totalAmount, :periodMonth, :paymentMethod, :cashierName, :cashierRole, :notes, :paidAt, :isPrinted, :isDeposited, :settlementBatchId, :settlementBatchNumber, :depositedAt)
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
                `depositedAt` = VALUES(`depositedAt`);");

            foreach ($data['transactions'] as $t) {
                $stmt->execute([
                    ':id'                   => $t['id'],
                    ':invoiceNumber'        => $t['invoiceNumber'] ?? '',
                    ':customerId'           => $t['customerId'] ?? 0,
                    ':customerName'         => $t['customerName'] ?? '',
                    ':customerCode'         => $t['customerCode'] ?? '',
                    ':packageName'          => $t['packageName'] ?? '',
                    ':monthlyFee'           => $t['monthlyFee'] ?? 0,
                    ':adminFee'             => $t['adminFee'] ?? 0,
                    ':discount'             => $t['discount'] ?? 0,
                    ':totalAmount'          => $t['totalAmount'] ?? 0,
                    ':periodMonth'          => $t['periodMonth'] ?? '',
                    ':paymentMethod'        => $t['paymentMethod'] ?? 'TUNAI',
                    ':cashierName'          => $t['cashierName'] ?? 'Kasir Utama',
                    ':cashierRole'          => $t['cashierRole'] ?? 'KASIR',
                    ':notes'                => $t['notes'] ?? '',
                    ':paidAt'               => $t['paidAt'] ?? round(microtime(true) * 1000),
                    ':isPrinted'            => toBoolInt($t['isPrinted'] ?? null, 0),
                    ':isDeposited'          => toBoolInt($t['isDeposited'] ?? null, 0),
                    ':settlementBatchId'    => $t['settlementBatchId'] ?? null,
                    ':settlementBatchNumber'=> $t['settlementBatchNumber'] ?? null,
                    ':depositedAt'          => $t['depositedAt'] ?? null
                ]);
                $stats['transactions']++;
            }
        }

        // 4. Simpan Data Setoran Kasir (mendukung key settlement_batches maupun settlements)
        $settlementRows = !empty($data['settlement_batches']) && is_array($data['settlement_batches'])
            ? $data['settlement_batches']
            : ((!empty($data['settlements']) && is_array($data['settlements'])) ? $data['settlements'] : []);
        if (!empty($settlementRows)) {
            $stmt = $pdo->prepare("INSERT INTO `settlement_batches`
                (`id`, `batchNumber`, `periodMonth`, `cashierName`, `recipientName`, `totalAmount`, `totalCashAmount`, `totalNonCashAmount`, `customerCount`, `notes`, `createdAt`)
                VALUES (:id, :batchNumber, :periodMonth, :cashierName, :recipientName, :totalAmount, :totalCashAmount, :totalNonCashAmount, :customerCount, :notes, :createdAt)
                ON DUPLICATE KEY UPDATE
                `batchNumber` = VALUES(`batchNumber`),
                `periodMonth` = VALUES(`periodMonth`),
                `cashierName` = VALUES(`cashierName`),
                `recipientName` = VALUES(`recipientName`),
                `totalAmount` = VALUES(`totalAmount`),
                `totalCashAmount` = VALUES(`totalCashAmount`),
                `totalNonCashAmount` = VALUES(`totalNonCashAmount`),
                `customerCount` = VALUES(`customerCount`),
                `notes` = VALUES(`notes`);");

            foreach ($settlementRows as $sb) {
                $stmt->execute([
                    ':id'                => $sb['id'],
                    ':batchNumber'       => $sb['batchNumber'] ?? '',
                    ':periodMonth'       => $sb['periodMonth'] ?? '',
                    ':cashierName'       => $sb['cashierName'] ?? '',
                    ':recipientName'     => $sb['recipientName'] ?? 'Owner / Admin',
                    ':totalAmount'       => $sb['totalAmount'] ?? 0,
                    ':totalCashAmount'   => $sb['totalCashAmount'] ?? 0,
                    ':totalNonCashAmount'=> $sb['totalNonCashAmount'] ?? 0,
                    ':customerCount'     => $sb['customerCount'] ?? 0,
                    ':notes'             => $sb['notes'] ?? '',
                    ':createdAt'         => $sb['createdAt'] ?? round(microtime(true) * 1000)
                ]);
                $stats['settlements']++;
            }
        }

        // 5. Simpan Data Staf
        if (!empty($data['staff']) && is_array($data['staff'])) {
            $stmt = $pdo->prepare("INSERT INTO `staff_members`
                (`id`, `username`, `name`, `role`, `phone`, `pin`, `isActive`)
                VALUES (:id, :username, :name, :role, :phone, :pin, :isActive)
                ON DUPLICATE KEY UPDATE
                `username` = VALUES(`username`),
                `name` = VALUES(`name`),
                `role` = VALUES(`role`),
                `phone` = VALUES(`phone`),
                `pin` = VALUES(`pin`),
                `isActive` = VALUES(`isActive`);");

            foreach ($data['staff'] as $s) {
                $stmt->execute([
                    ':id'       => $s['id'],
                    ':username' => $s['username'] ?? '',
                    ':name'     => $s['name'] ?? '',
                    ':role'     => $s['role'] ?? 'KASIR',
                    ':phone'    => $s['phone'] ?? '',
                    ':pin'      => $s['pin'] ?? '1234',
                    ':isActive' => toBoolInt($s['isActive'] ?? null, 1)
                ]);
                $stats['staff']++;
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
                ':businessName'      => $st['businessName'] ?? 'NETPLUS BILLING',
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
                ':updatedAt'         => $st['updatedAt'] ?? round(microtime(true) * 1000)
            ]);
            $stats['settings'] = 1;
        }

        $pdo->commit();

        echo json_encode([
            'status'  => 'success',
            'code'    => 200,
            'message' => 'Sinkronisasi berhasil! Semua data tersimpan di MySQL server.',
            'stats'   => $stats
        ]);
        exit();

    } catch (Exception $e) {
        if ($pdo->inTransaction()) {
            $pdo->rollBack();
        }
        $isDuplicate = ($e->getCode() == 23000 || strpos($e->getMessage(), 'Duplicate entry') !== false || strpos($e->getMessage(), '1062') !== false);
        http_response_code($isDuplicate ? 409 : 500);
        echo json_encode([
            'status'  => $isDuplicate ? 'duplicate_rejected' : 'error',
            'code'    => $isDuplicate ? 409 : 500,
            'message' => 'Gagal menyimpan ke MySQL: ' . $e->getMessage()
        ]);
        exit();
    }
}

// (C) DOWNLOAD SEMUA DATA (DARI MYSQL KE APLIKASI ANDROID)
if ($action === 'download_all' || $action === 'get_all_data') {
    try {
        $customers   = $pdo->query("SELECT * FROM `customers` ORDER BY `name` ASC")->fetchAll();
        $packages    = $pdo->query("SELECT * FROM `package_plans` ORDER BY `price` ASC")->fetchAll();
        $transactions= $pdo->query("SELECT * FROM `transactions` ORDER BY `paidAt` DESC")->fetchAll();
        $settlements = $pdo->query("SELECT * FROM `settlement_batches` ORDER BY `createdAt` DESC")->fetchAll();
        $staff       = $pdo->query("SELECT * FROM `staff_members` ORDER BY `name` ASC")->fetchAll();

        // Konversi tipe data boolean dan integer kecil yang aman
        foreach ($packages as &$p) {
            $p['speedMbps'] = (int)$p['speedMbps'];
            $p['isActive'] = (bool)$p['isActive'];
        }
        foreach ($customers as &$c) {
            $c['dueDay'] = (int)$c['dueDay'];
        }
        foreach ($transactions as &$t) {
            $t['isPrinted'] = (bool)$t['isPrinted'];
            $t['isDeposited'] = (bool)$t['isDeposited'];
        }
        foreach ($settlements as &$sb) {
            $sb['customerCount'] = (int)$sb['customerCount'];
        }
        foreach ($staff as &$s) {
            $s['isActive'] = (bool)$s['isActive'];
        }

        // Ambil data pengaturan printer & QRIS
        $settingsRaw = $pdo->query("SELECT * FROM `app_settings` WHERE `id` = 'GLOBAL_CONFIG' LIMIT 1")->fetch();
        $settings = null;
        if ($settingsRaw) {
            $settings = $settingsRaw;
            $settings['feedLines'] = (int)$settings['feedLines'];
            $settings['isAutoCutEnabled'] = (bool)$settings['isAutoCutEnabled'];
            $settings['qrisIsCustom'] = (bool)$settings['qrisIsCustom'];
            $settings['updatedAt'] = safeInt64($settings['updatedAt']);
        }

        echo json_encode([
            'status' => 'success',
            'code'   => 200,
            'data'   => [
                'customers'          => $customers,
                'packages'           => $packages,
                'transactions'       => $transactions,
                'settlement_batches' => $settlements,
                'staff'              => $staff,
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
            $checkStmt = $pdo->prepare("SELECT `id`, `invoiceNumber`, `customerName`, `periodMonth`, `cashierName`, `paidAt`, `totalAmount` 
                FROM `transactions` 
                WHERE `customerId` = :customerId AND `periodMonth` = :periodMonth 
                LIMIT 1");
            $checkStmt->execute([
                ':customerId'  => $t['customerId'],
                ':periodMonth' => $t['periodMonth']
            ]);
            $existingTrx = $checkStmt->fetch();

            if ($existingTrx && (string)$existingTrx['id'] !== (string)$t['id']) {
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

        $stmt = $pdo->prepare("INSERT INTO `transactions`
            (`id`, `invoiceNumber`, `customerId`, `customerName`, `customerCode`, `packageName`, `monthlyFee`, `adminFee`, `discount`, `totalAmount`, `periodMonth`, `paymentMethod`, `cashierName`, `cashierRole`, `notes`, `paidAt`, `isPrinted`, `isDeposited`, `settlementBatchId`, `settlementBatchNumber`, `depositedAt`)
            VALUES (:id, :invoiceNumber, :customerId, :customerName, :customerCode, :packageName, :monthlyFee, :adminFee, :discount, :totalAmount, :periodMonth, :paymentMethod, :cashierName, :cashierRole, :notes, :paidAt, :isPrinted, :isDeposited, :settlementBatchId, :settlementBatchNumber, :depositedAt)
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
            `depositedAt` = VALUES(`depositedAt`);");

        $stmt->execute([
            ':id'                   => $t['id'],
            ':invoiceNumber'        => $t['invoiceNumber'],
            ':customerId'           => $t['customerId'] ?? 0,
            ':customerName'         => $t['customerName'] ?? '',
            ':customerCode'         => $t['customerCode'] ?? '',
            ':packageName'          => $t['packageName'] ?? '',
            ':monthlyFee'           => $t['monthlyFee'] ?? 0,
            ':adminFee'             => $t['adminFee'] ?? 0,
            ':discount'             => $t['discount'] ?? 0,
            ':totalAmount'          => $t['totalAmount'] ?? 0,
            ':periodMonth'          => $t['periodMonth'] ?? '',
            ':paymentMethod'        => $t['paymentMethod'] ?? 'TUNAI',
            ':cashierName'          => $t['cashierName'] ?? 'Kasir Utama',
            ':cashierRole'          => $t['cashierRole'] ?? 'KASIR',
            ':notes'                => $t['notes'] ?? '',
            ':paidAt'               => $t['paidAt'] ?? round(microtime(true) * 1000),
            ':isPrinted'            => toBoolInt($t['isPrinted'] ?? null, 0),
            ':isDeposited'          => toBoolInt($t['isDeposited'] ?? null, 0),
            ':settlementBatchId'    => $t['settlementBatchId'] ?? null,
            ':settlementBatchNumber'=> $t['settlementBatchNumber'] ?? null,
            ':depositedAt'          => $t['depositedAt'] ?? null
        ]);

        echo json_encode([
            'status'  => 'success',
            'code'    => 200,
            'message' => 'Transaksi berhasil disimpan ke database MySQL!'
        ]);
        exit();
    } catch (Exception $e) {
        if ($e->getCode() == 23000 || strpos($e->getMessage(), 'Duplicate entry') !== false || strpos($e->getMessage(), '1062') !== false) {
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

// (E) PUSH PELANGGAN TUNGGAL (TAMBAH / EDIT PELANGGAN OTOMATIS)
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

    try {
        $stmt = $pdo->prepare("INSERT INTO `customers`
            (`id`, `customerCode`, `name`, `phone`, `address`, `odpLocation`, `packageId`, `packageName`, `monthlyFee`, `dueDay`, `ipOrPppoe`, `status`, `createdAt`)
            VALUES (:id, :customerCode, :name, :phone, :address, :odpLocation, :packageId, :packageName, :monthlyFee, :dueDay, :ipOrPppoe, :status, :createdAt)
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
            `createdAt` = IF(`createdAt` > 0, `createdAt`, VALUES(`createdAt`));");

        $stmt->execute([
            ':id'           => $c['id'],
            ':customerCode' => $c['customerCode'] ?? '',
            ':name'         => $c['name'],
            ':phone'        => $c['phone'] ?? '',
            ':address'      => $c['address'] ?? '',
            ':odpLocation'  => $c['odpLocation'] ?? '',
            ':packageId'    => $c['packageId'] ?? 0,
            ':packageName'  => $c['packageName'] ?? '',
            ':monthlyFee'   => $c['monthlyFee'] ?? 0,
            ':dueDay'       => $c['dueDay'] ?? 10,
            ':ipOrPppoe'    => $c['ipOrPppoe'] ?? '',
            ':status'       => $c['status'] ?? 'ACTIVE',
            ':createdAt'    => $c['createdAt'] ?? round(microtime(true) * 1000)
        ]);

        echo json_encode([
            'status'  => 'success',
            'code'    => 200,
            'message' => 'Pelanggan berhasil disimpan ke database MySQL!'
        ]);
        exit();
    } catch (Exception $e) {
        http_response_code(500);
        echo json_encode([
            'status'  => 'error',
            'code'    => 500,
            'message' => 'Gagal menyimpan pelanggan: ' . $e->getMessage()
        ]);
        exit();
    }
}

// (E2) HAPUS DATA TUNGGAL (delete_customer, delete_package, delete_staff, delete_transaction, delete_settlement)
$deleteRoutes = [
    'delete_customer'    => ['table' => 'customers',          'label' => 'Pelanggan'],
    'delete_package'     => ['table' => 'package_plans',      'label' => 'Paket'],
    'delete_staff'       => ['table' => 'staff_members',      'label' => 'Staf'],
    'delete_transaction' => ['table' => 'transactions',       'label' => 'Transaksi'],
    'delete_settlement'  => ['table' => 'settlement_batches', 'label' => 'Setoran'],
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
        $stmt = $pdo->prepare("DELETE FROM `{$route['table']}` WHERE `id` = :id");
        $stmt->execute([':id' => $id]);
        echo json_encode([
            'status'  => 'success',
            'code'    => 200,
            'message' => "{$route['label']} berhasil dihapus dari MySQL!"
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

// (G) PUSH PAKET INTERNET TUNGGAL (TAMBAH / EDIT PAKET OTOMATIS)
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

    try {
        $stmt = $pdo->prepare("INSERT INTO `package_plans`
            (`id`, `name`, `speedMbps`, `price`, `description`, `isActive`)
            VALUES (:id, :name, :speedMbps, :price, :description, :isActive)
            ON DUPLICATE KEY UPDATE
            `name` = VALUES(`name`),
            `speedMbps` = VALUES(`speedMbps`),
            `price` = VALUES(`price`),
            `description` = VALUES(`description`),
            `isActive` = VALUES(`isActive`);");

        $stmt->execute([
            ':id'          => $p['id'],
            ':name'        => $p['name'],
            ':speedMbps'   => $p['speedMbps'] ?? 0,
            ':price'       => $p['price'] ?? 0,
            ':description' => $p['description'] ?? '',
            ':isActive'    => toBoolInt($p['isActive'] ?? null, 1)
        ]);

        echo json_encode([
            'status'  => 'success',
            'code'    => 200,
            'message' => 'Paket internet berhasil disimpan ke database MySQL!'
        ]);
        exit();
    } catch (Exception $e) {
        http_response_code(500);
        echo json_encode([
            'status'  => 'error',
            'code'    => 500,
            'message' => 'Gagal menyimpan paket: ' . $e->getMessage()
        ]);
        exit();
    }
}



// (I) PUSH STAF / KASIR TUNGGAL (TAMBAH / EDIT STAF OTOMATIS)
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

    try {
        $stmt = $pdo->prepare("INSERT INTO `staff_members`
            (`id`, `username`, `name`, `role`, `phone`, `pin`, `isActive`)
            VALUES (:id, :username, :name, :role, :phone, :pin, :isActive)
            ON DUPLICATE KEY UPDATE
            `username` = VALUES(`username`),
            `name` = VALUES(`name`),
            `role` = VALUES(`role`),
            `phone` = VALUES(`phone`),
            `pin` = VALUES(`pin`),
            `isActive` = VALUES(`isActive`);");

        $stmt->execute([
            ':id'       => $s['id'],
            ':username' => $s['username'],
            ':name'     => $s['name'] ?? '',
            ':role'     => $s['role'] ?? 'KASIR',
            ':phone'    => $s['phone'] ?? '',
            ':pin'      => $s['pin'] ?? '1234',
            ':isActive' => toBoolInt($s['isActive'] ?? null, 1)
        ]);

        echo json_encode([
            'status'  => 'success',
            'code'    => 200,
            'message' => 'Data staf berhasil disimpan ke database MySQL!'
        ]);
        exit();
    } catch (Exception $e) {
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
        $stmt = $pdo->prepare("INSERT INTO `settlement_batches`
            (`id`, `batchNumber`, `periodMonth`, `cashierName`, `recipientName`, `totalAmount`, `totalCashAmount`, `totalNonCashAmount`, `customerCount`, `notes`, `createdAt`)
            VALUES (:id, :batchNumber, :periodMonth, :cashierName, :recipientName, :totalAmount, :totalCashAmount, :totalNonCashAmount, :customerCount, :notes, :createdAt)
            ON DUPLICATE KEY UPDATE
            `batchNumber` = VALUES(`batchNumber`),
            `periodMonth` = VALUES(`periodMonth`),
            `cashierName` = VALUES(`cashierName`),
            `recipientName` = VALUES(`recipientName`),
            `totalAmount` = VALUES(`totalAmount`),
            `totalCashAmount` = VALUES(`totalCashAmount`),
            `totalNonCashAmount` = VALUES(`totalNonCashAmount`),
            `customerCount` = VALUES(`customerCount`),
            `notes` = VALUES(`notes`);");

        $stmt->execute([
            ':id'                => $sb['id'],
            ':batchNumber'       => $sb['batchNumber'],
            ':periodMonth'       => $sb['periodMonth'] ?? '',
            ':cashierName'       => $sb['cashierName'] ?? '',
            ':recipientName'     => $sb['recipientName'] ?? 'Owner / Admin',
            ':totalAmount'       => $sb['totalAmount'] ?? 0,
            ':totalCashAmount'   => $sb['totalCashAmount'] ?? 0,
            ':totalNonCashAmount'=> $sb['totalNonCashAmount'] ?? 0,
            ':customerCount'     => $sb['customerCount'] ?? 0,
            ':notes'             => $sb['notes'] ?? '',
            ':createdAt'         => $sb['createdAt'] ?? round(microtime(true) * 1000)
        ]);

        echo json_encode([
            'status'  => 'success',
            'code'    => 200,
            'message' => 'Data setoran berhasil disimpan ke database MySQL!'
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
            $existing['isPrinted'] = (bool)$existing['isPrinted'];
            $existing['isDeposited'] = (bool)$existing['isDeposited'];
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
                'status'   => 'success',
                'code'     => 200,
                'is_paid'  => false,
                'message'  => "Tagihan periode $pmonth belum dibayar"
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
            ':businessName'      => $s['businessName'] ?? 'NETPLUS BILLING',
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
            ':updatedAt'         => $s['updatedAt'] ?? round(microtime(true) * 1000)
        ]);

        echo json_encode([
            'status'  => 'success',
            'code'    => 200,
            'message' => 'Pengaturan printer & QRIS berhasil disimpan ke database MySQL!'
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
            $settings['feedLines'] = (int)$settings['feedLines'];
            $settings['isAutoCutEnabled'] = (bool)$settings['isAutoCutEnabled'];
            $settings['qrisIsCustom'] = (bool)$settings['qrisIsCustom'];
            $settings['updatedAt'] = safeInt64($settings['updatedAt']);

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

// Aksi tidak dikenal
http_response_code(400);
echo json_encode([
    'status'  => 'error',
    'code'    => 400,
    'message' => 'Aksi (' . htmlspecialchars($action) . ') tidak dikenali oleh billingku.php.'
]);
exit();
?>