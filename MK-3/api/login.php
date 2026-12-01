<?php
/**
 * POST /api/login.php
 * Body JSON: { identifier, password }
 * Response: { success, message, user? }
 */

require_once __DIR__ . '/helpers.php';
require_once __DIR__ . '/db.php';

corsHeaders();
requireMethod('POST');

$body = getJsonBody();

$identifier = strtolower(trim($body['identifier'] ?? ''));
$password   = $body['password'] ?? '';

/* ── Validasi dasar ─────────────────────────── */
if ($identifier === '' || $password === '') {
    jsonError(422, 'Email dan password wajib diisi.', [
        'errors' => [
            'identifier' => $identifier === '' ? 'Masukkan email.' : null,
            'password'   => $password   === '' ? 'Masukkan password.'           : null,
        ]
    ]);
}

/* ── Cari user di DB ────────────────────────── */
$db   = getDB();
$stmt = $db->prepare('SELECT * FROM users WHERE email = ? LIMIT 1');
$stmt->execute([$identifier]);
$user = $stmt->fetch();

/* ── Verifikasi password ────────────────────── */
if (!$user || !password_verify($password, $user['password'])) {
    jsonError(401, 'Email atau password salah. Silakan coba lagi.');
}
if (array_key_exists('deleted_at', $user) && !empty($user['deleted_at'])) {
    jsonError(403, 'Akun ini telah dihapus. Hubungi administrator untuk pemulihan.');
}
if (array_key_exists('is_active', $user) && !(bool)$user['is_active']) {
    jsonError(403, 'Akun ini dinonaktifkan. Hubungi administrator.');
}

/* ── Update last_login (kompatibel MySQL & SQLite) ── */
$now = date('Y-m-d H:i:s');
$db->prepare("UPDATE users SET last_login = ? WHERE id = ?")
   ->execute([$now, $user['id']]);

startAppSession();
session_regenerate_id(true);
$_SESSION['user_id'] = (int)$user['id'];
$_SESSION['role'] = $user['role'];

jsonSuccess([
    'message' => 'Login berhasil.',
    'user'    => [
        'id'         => (int)$user['id'],
        'name'       => $user['name'],
        'email'      => $user['email'],
        'phone'      => $user['phone'],
        'role'       => $user['role'],
        'created_at' => $user['created_at'],
        'last_login' => $now,
    ]
]);
