<?php
/**
 * GET /api/session.php
 * Response: { success, user }
 */

require_once __DIR__ . '/helpers.php';
require_once __DIR__ . '/db.php';

corsHeaders();
requireMethod('GET');

$user = requireAuthenticatedUser(getDB());

jsonSuccess([
    'user' => [
        'id' => $user['id'],
        'name' => $user['name'],
        'email' => $user['email'],
        'role' => $user['role'],
        'phone' => $user['phone'],
    ],
]);
