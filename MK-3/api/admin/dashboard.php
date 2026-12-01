<?php
/**
 * GET /api/admin/dashboard.php
 * Admin-only user overview.
 */

require_once dirname(__DIR__) . '/helpers.php';
require_once dirname(__DIR__) . '/db.php';

corsHeaders();
requireMethod('GET');

$db = getDB();
$admin = requireAuthenticatedUser($db, 'admin');

$counts = $db->query("
    SELECT
        COUNT(*) AS total,
        SUM(CASE WHEN role = 'admin' AND deleted_at IS NULL THEN 1 ELSE 0 END) AS admins,
        SUM(CASE WHEN role = 'user' AND deleted_at IS NULL THEN 1 ELSE 0 END) AS users,
        SUM(CASE WHEN deleted_at IS NOT NULL THEN 1 ELSE 0 END) AS deleted
    FROM users
")->fetch();

$users = $db->query("
    SELECT id, name, email, role, is_active, deleted_at, created_at, last_login
    FROM users
    WHERE deleted_at IS NULL
    ORDER BY id DESC
    LIMIT 100
")->fetchAll();

jsonSuccess([
    'admin' => [
        'name' => $admin['name'],
        'email' => $admin['email'],
    ],
    'stats' => [
        'totalUsers' => (int)$counts['total'],
        'admins' => (int)$counts['admins'],
        'members' => (int)$counts['users'],
        'deleted' => (int)$counts['deleted'],
    ],
    'users' => $users,
]);
