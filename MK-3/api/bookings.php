<?php
/**
 * GET /api/bookings.php returns the signed-in user's bookings.
 * POST /api/bookings.php stores one booking or imports a browser's legacy list.
 */

require_once __DIR__ . '/helpers.php';
require_once __DIR__ . '/db.php';

corsHeaders();
requireMethod('GET', 'POST');
$db = getDB();

function saveBooking(PDO $db, array $booking, ?int $userId): void {
    $code = strtoupper(trim((string)($booking['code'] ?? $booking['id'] ?? '')));
    if ($code === '' || strlen($code) > 80) {
        jsonError(422, 'Kode pesanan tidak valid.');
    }

    if (($booking['paymentMethod'] ?? '') === 'midtrans-installment') {
        $booking['depositPaid'] = false;
        $booking['paidAmount'] = 0;
        $booking['ticketIssued'] = false;
        $booking['paymentStatus'] = 'Menunggu DP 50% (Midtrans)';
        unset(
            $booking['balancePaymentOrderId'],
            $booking['balancePaymentToken'],
            $booking['balancePaymentStatus'],
            $booking['depositPaymentStatus'],
            $booking['depositPaidAt'],
            $booking['balancePaidAt']
        );
    }

    $json = json_encode($booking, JSON_UNESCAPED_UNICODE | JSON_UNESCAPED_SLASHES);
    if ($json === false) {
        jsonError(422, 'Data pesanan tidak dapat disimpan.');
    }

    $now = date('Y-m-d H:i:s');
    $createdAt = $booking['createdAt'] ?? $now;
    $createdAt = date('Y-m-d H:i:s', strtotime((string)$createdAt) ?: time());
    $travelDate = (string)($booking['travelDate'] ?? '');
    if (!preg_match('/^\d{4}-\d{2}-\d{2}$/', $travelDate)) {
        $travelDate = null;
    }

    $existing = $db->prepare('SELECT user_id FROM bookings WHERE code = ? LIMIT 1');
    $existing->execute([$code]);
    $ownerId = $existing->fetchColumn();
    if ($ownerId !== false && $ownerId !== null && (int)$ownerId !== $userId) {
        jsonError(409, 'Kode pesanan sudah terdaftar pada akun lain.');
    }
    if ($ownerId !== false) {
        return;
    }
    if ($userId !== null) {
        $booking['accountUserId'] = $userId;
        $json = json_encode($booking, JSON_UNESCAPED_UNICODE | JSON_UNESCAPED_SLASHES);
        if ($json === false) {
            jsonError(422, 'Data pesanan tidak dapat disimpan.');
        }
    }

    $statement = $db->prepare("
        INSERT INTO bookings (code, user_id, status, payment_status, travel_date, created_at, updated_at, payload)
        VALUES (?, ?, ?, ?, ?, ?, ?, ?)
    ");
    $statement->execute([
        $code,
        $userId,
        (string)($booking['status'] ?? 'Terjadwal'),
        (string)($booking['paymentStatus'] ?? ''),
        $travelDate,
        $createdAt,
        $now,
        $json,
    ]);
}

if ($_SERVER['REQUEST_METHOD'] === 'GET') {
    $user = requireAuthenticatedUser($db);
    $statement = $db->prepare('SELECT payload FROM bookings WHERE user_id = ? ORDER BY created_at DESC LIMIT 500');
    $statement->execute([$user['id']]);
    $bookings = array_map(
        static function (array $row) use ($user): array {
            $booking = json_decode($row['payload'], true) ?: [];
            $booking['accountUserId'] = $user['id'];
            return $booking;
        },
        $statement->fetchAll()
    );
    jsonSuccess(['bookings' => $bookings]);
}

$body = getJsonBody();
$userId = null;
startAppSession();
if (isset($_SESSION['user_id']) && is_numeric($_SESSION['user_id'])) {
    $userQuery = $db->prepare('SELECT id, email FROM users WHERE id = ? AND is_active = 1 LIMIT 1');
    $userQuery->execute([(int)$_SESSION['user_id']]);
    $activeUser = $userQuery->fetch();
    $userId = $activeUser === false ? null : (int)$activeUser['id'];
} else {
    $activeUser = null;
}

if (isset($body['action']) && $body['action'] === 'preview_completed') {
    $user = requireAuthenticatedUser($db);
    $code = strtoupper(trim((string)($body['code'] ?? '')));
    $statement = $db->prepare('SELECT user_id, payload FROM bookings WHERE code = ? LIMIT 1');
    $statement->execute([$code]);
    $row = $statement->fetch();
    if (!$row || (int)$row['user_id'] !== $user['id']) {
        jsonError(404, 'Pesanan akun tidak ditemukan.');
    }
    $payload = json_decode($row['payload'], true);
    if (!is_array($payload)) {
        jsonError(500, 'Data pesanan tidak valid.');
    }
    $payload['previewCompleted'] = true;
    $payload['previewCompletedAt'] = date(DATE_ATOM);
    $update = $db->prepare('UPDATE bookings SET payload = ?, updated_at = ? WHERE code = ?');
    $update->execute([
        json_encode($payload, JSON_UNESCAPED_UNICODE | JSON_UNESCAPED_SLASHES),
        date('Y-m-d H:i:s'),
        $code,
    ]);
    jsonSuccess(['message' => 'Pratinjau perjalanan disimpan.']);
}

$items = isset($body['bookings']) && is_array($body['bookings'])
    ? $body['bookings']
    : [$body['booking'] ?? $body];
if (!empty($body['legacyImport'])) {
    if ($userId === null || !$activeUser) {
        jsonError(401, 'Masuk terlebih dahulu untuk mengimpor pesanan lama.');
    }
    foreach ($items as $item) {
        if (!is_array($item)) {
            jsonError(422, 'Data pesanan lama tidak valid.');
        }
        $ownerEmail = '';
        foreach (['userEmail', 'accountEmail', 'contactEmail', 'email'] as $emailField) {
            $candidateEmail = strtolower(trim((string)($item[$emailField] ?? '')));
            if ($candidateEmail !== '') {
                $ownerEmail = $candidateEmail;
                break;
            }
        }
        if ($ownerEmail !== strtolower($activeUser['email'])) {
            jsonError(422, 'Pesanan lama hanya dapat diimpor jika email kontak cocok dengan akun yang sedang masuk.');
        }
    }
}
if (count($items) > 500) {
    jsonError(422, 'Maksimal 500 pesanan dapat diimpor sekaligus.');
}

$db->beginTransaction();
try {
    foreach ($items as $item) {
        if (is_array($item)) {
            saveBooking($db, $item, $userId);
        }
    }
    $db->commit();
} catch (Throwable $error) {
    $db->rollBack();
    throw $error;
}

jsonSuccess(['saved' => count($items)]);
