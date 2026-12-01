<?php
/**
 * POST /api/delete-account.php
 * Hapus akun milik user yang sedang login.
 */
require_once __DIR__ . '/helpers.php';
require_once __DIR__ . '/db.php';

corsHeaders();
requireMethod('POST');

$db = getDB();
$user = requireAuthenticatedUser($db);

$body = getJsonBody();
$confirm = trim((string)($body['confirm'] ?? ''));
if ($confirm !== 'HAPUS') {
    jsonError(422, 'Ketik HAPUS untuk mengonfirmasi penghapusan akun.');
}

$db->beginTransaction();
try {
    $target = $db->prepare('SELECT id, role, is_active FROM users WHERE id = ? FOR UPDATE');
    $target->execute([$user['id']]);
    $current = $target->fetch();
    if (!$current) {
        $db->rollBack();
        jsonError(404, 'Akun tidak ditemukan.');
    }

    if ($current['role'] === 'admin' && (bool)$current['is_active']) {
        $lock = $db->query("SELECT COUNT(*) FROM users WHERE role = 'admin' AND is_active = 1 FOR UPDATE");
        $activeAdmins = (int)$lock->fetchColumn();
        if ($activeAdmins <= 1) {
            $db->rollBack();
            jsonError(422, 'Administrator aktif terakhir tidak dapat menghapus akunnya sendiri.');
        }
    }

    $now = date('Y-m-d H:i:s');
    $db->prepare('DELETE FROM bookings WHERE user_id = ?')->execute([$user['id']]);
    $db->prepare('DELETE FROM password_reset_codes WHERE user_id = ?')->execute([$user['id']]);
    $db->prepare('UPDATE users SET is_active = 0, deleted_at = ?, last_login = NULL WHERE id = ?')->execute([$now, $user['id']]);
    $db->commit();
} catch (Throwable $error) {
    if ($db->inTransaction()) {
        $db->rollBack();
    }
    throw $error;
}

$_SESSION = [];
if (session_status() === PHP_SESSION_ACTIVE) {
    session_destroy();
}

jsonSuccess(['message' => 'Akun berhasil dihapus. Pesanan milik akun ini juga telah dihapus.']);
