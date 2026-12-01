<?php
/**
 * Database connection & schema init — SmartShuttle
 * Engine: MySQL / MariaDB (XAMPP)
 */

define('DB_HOST', 'sql307.infinityfree.com');
define('DB_PORT', '3306');
define('DB_USER', 'if0_43447968');
define('DB_PASS', 'Permana81'); // Masukkan password cPanel/vPanel Anda
define('DB_NAME', 'if0_43447968_bus');

function getDB(): PDO {
    static $pdo = null;
    if ($pdo !== null) return $pdo;

    try {
        // Di hosting InfinityFree, database sudah dibuat manual melalui cPanel / vPanel
        // Langsung hubungkan ke database tanpa mencoba CREATE DATABASE (karena shared hosting tidak mengizinkan root CREATE DATABASE)
        $dsnDb = 'mysql:host=' . DB_HOST . ';port=' . DB_PORT . ';dbname=' . DB_NAME . ';charset=utf8mb4';
        $pdo = new PDO($dsnDb, DB_USER, DB_PASS, [
            PDO::ATTR_ERRMODE            => PDO::ERRMODE_EXCEPTION,
            PDO::ATTR_DEFAULT_FETCH_MODE => PDO::FETCH_ASSOC,
        ]);

        initMysqlSchema($pdo);
        return $pdo;
    } catch (Throwable $e) {
        jsonError(500, 'Gagal terhubung ke database MySQL. Pastikan kredensial database sudah benar.', [
            'detail' => $e->getMessage()
        ]);
    }
}

function initMysqlSchema(PDO $pdo): void {
    $pdo->exec("
        CREATE TABLE IF NOT EXISTS `users` (
            `id` INT NOT NULL AUTO_INCREMENT PRIMARY KEY,
            `name` VARCHAR(150) NOT NULL,
            `email` VARCHAR(190) NOT NULL UNIQUE,
            `phone` VARCHAR(50) NOT NULL,
            `password` VARCHAR(255) NOT NULL,
            `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
            `last_login` DATETIME NULL
        ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
    ");

    $roleColumn = $pdo->query("SHOW COLUMNS FROM `users` LIKE 'role'")->fetch();
    if (!$roleColumn) {
        $pdo->exec("ALTER TABLE `users` ADD COLUMN `role` VARCHAR(20) NOT NULL DEFAULT 'user' AFTER `password`");
    }

    $activeColumn = $pdo->query("SHOW COLUMNS FROM `users` LIKE 'is_active'")->fetch();
    if (!$activeColumn) {
        $pdo->exec("ALTER TABLE `users` ADD COLUMN `is_active` TINYINT(1) NOT NULL DEFAULT 1 AFTER `role`");
    }

    $deletedAtColumn = $pdo->query("SHOW COLUMNS FROM `users` LIKE 'deleted_at'")->fetch();
    if (!$deletedAtColumn) {
        $pdo->exec("ALTER TABLE `users` ADD COLUMN `deleted_at` DATETIME NULL DEFAULT NULL AFTER `is_active`");
    }

    $pdo->exec("
        CREATE TABLE IF NOT EXISTS `bookings` (
            `code` VARCHAR(80) NOT NULL PRIMARY KEY,
            `user_id` INT NULL,
            `status` VARCHAR(30) NOT NULL DEFAULT 'Terjadwal',
            `payment_status` VARCHAR(100) NOT NULL DEFAULT '',
            `travel_date` DATE NULL,
            `created_at` DATETIME NOT NULL,
            `updated_at` DATETIME NOT NULL,
            `payload` MEDIUMTEXT NOT NULL,
            INDEX `idx_bookings_user_date` (`user_id`, `travel_date`),
            INDEX `idx_bookings_date` (`travel_date`)
        ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
    ");

    $pdo->exec("
        CREATE TABLE IF NOT EXISTS `admin_audit_log` (
            `id` BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
            `admin_id` INT NOT NULL,
            `action` VARCHAR(80) NOT NULL,
            `entity_type` VARCHAR(40) NOT NULL,
            `entity_id` VARCHAR(100) NOT NULL,
            `details` TEXT NOT NULL,
            `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
            INDEX `idx_admin_audit_created` (`created_at`)
        ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
    ");

    $pdo->exec("
        CREATE TABLE IF NOT EXISTS `schedule_overrides` (
            `entity_type` VARCHAR(20) NOT NULL,
            `entity_id` VARCHAR(100) NOT NULL,
            `settings` TEXT NOT NULL,
            `updated_at` DATETIME NOT NULL,
            PRIMARY KEY (`entity_type`, `entity_id`)
        ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
    ");

    $pdo->exec("
        CREATE TABLE IF NOT EXISTS `password_reset_codes` (
            `id` BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
            `user_id` INT NOT NULL,
            `code_hash` VARCHAR(255) NOT NULL,
            `attempts` TINYINT UNSIGNED NOT NULL DEFAULT 0,
            `expires_at` DATETIME NOT NULL,
            `created_at` DATETIME NOT NULL,
            `used_at` DATETIME NULL,
            INDEX `idx_password_reset_user_created` (`user_id`, `created_at`)
        ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
    ");


}
