<?php
/**
 * GET /api/users.php
 * Daftar pengguna, khusus admin yang sudah terautentikasi.
 */

require_once __DIR__ . '/helpers.php';
require_once __DIR__ . '/db.php';

corsHeaders();
requireMethod('GET');

$db   = getDB();
requireAuthenticatedUser($db, 'admin');
$stmt = $db->query('SELECT id, name, email, phone, created_at, last_login FROM users ORDER BY id DESC');
$users = $stmt->fetchAll();

jsonSuccess([
    'count' => count($users),
    'users' => $users,
]);
