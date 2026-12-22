<?php
// ============================================================
// FILE: config.php
// Konfigurasi Terpusat Netplus Billing (Database MySQL & API Key)
// PENTING: Isi kredensial server Anda sebelum mengunggah file ini.
// ============================================================

// 1. Kredensial Database MySQL
define('DB_HOST', 'localhost');
define('DB_NAME', 'billingku_db');
define('DB_USER', 'root');
define('DB_PASS', 'GANTI_PASSWORD_MYSQL_ANDA');

// 2. API Key untuk Sinkronisasi Aplikasi Android Netplus Billing
define('API_KEY', 'GANTI_DENGAN_API_KEY_ANDA'); // Samakan dengan Secret Key di menu Pengaturan Aplikasi

// ------------------------------------------------------------
// Koneksi Database Tunggal (Singleton PDO)
// ------------------------------------------------------------
function getDbConnection() {
    static $pdo = null;
    if ($pdo === null) {
        $dsn = "mysql:host=" . DB_HOST . ";dbname=" . DB_NAME . ";charset=utf8mb4";
        $options = [
            PDO::ATTR_ERRMODE            => PDO::ERRMODE_EXCEPTION,
            PDO::ATTR_DEFAULT_FETCH_MODE => PDO::FETCH_ASSOC,
            PDO::ATTR_EMULATE_PREPARES   => false,
        ];
        try {
            $pdo = new PDO($dsn, DB_USER, DB_PASS, $options);
        } catch (PDOException $e) {
            error_log('[Netplus Billing DB Error] ' . $e->getMessage());
            http_response_code(500);
            header('Content-Type: application/json; charset=utf-8');
            echo json_encode([
                'success' => false,
                'status'  => 'error',
                'code'    => 500,
                'message' => 'Gagal terkoneksi ke database MySQL. Silakan periksa konfigurasi server.'
            ]);
            exit;
        }
    }
    return $pdo;
}
?>
