<?php
/**
 * POST /api/register.php
 * Body JSON: { name, email, phone, password, confirm }
 * Response: { success, message, user? }
 */

require_once __DIR__ . '/helpers.php';
require_once __DIR__ . '/db.php';

corsHeaders();
requireMethod('POST');

$body = getJsonBody();

/* ── Ambil & bersihkan input ───────────────── */
$name     = sanitize($body['name']     ?? '');
$email    = strtolower(trim($body['email']    ?? ''));
$phone    = trim($body['phone']    ?? '');
$password = $body['password'] ?? '';
$confirm  = $body['confirm']  ?? '';

/* ── Validasi server-side ───────────────────── */
$errors = [];

if (mb_strlen($name) < 2) {
    $errors['name'] = 'Nama lengkap minimal 2 karakter.';
}

if (!filter_var($email, FILTER_VALIDATE_EMAIL)) {
    $errors['email'] = 'Format email tidak valid.';
}

if (!preg_match('/^(\+62|62|0)[0-9]{8,13}$/', preg_replace('/\s+/', '', $phone))) {
    $errors['phone'] = 'Format nomor telepon tidak valid. Contoh: 08123456789.';
}

if (strlen($password) < 8) {
    $errors['password'] = 'Password minimal 8 karakter.';
}

if ($password !== $confirm) {
    $errors['confirm'] = 'Konfirmasi password tidak cocok.';
}

if (!empty($errors)) {
    jsonError(422, 'Data tidak valid.', ['errors' => $errors]);
}

/* ── Cek duplikat email ─────────────────────── */
$db   = getDB();
$stmt = $db->prepare('SELECT id FROM users WHERE email = ?');
$stmt->execute([$email]);

if ($stmt->fetch()) {
    jsonError(409, 'Email sudah digunakan. Silakan gunakan email lain atau masuk.', [
        'errors' => ['email' => 'Email sudah terdaftar.']
    ]);
}

/* ── Simpan ke database ─────────────────────── */
$hash = password_hash($password, PASSWORD_BCRYPT, ['cost' => 12]);

$insert = $db->prepare('
    INSERT INTO users (name, email, phone, password)
    VALUES (?, ?, ?, ?)
');
$insert->execute([$name, $email, $phone, $hash]);
$userId = $db->lastInsertId();

/* ── Respons sukses ─────────────────────────── */
jsonSuccess([
    'message' => 'Akun berhasil dibuat. Silakan masuk.',
    'user'    => [
        'id'    => (int)$userId,
        'name'  => $name,
        'email' => $email,
    ]
], 201);
