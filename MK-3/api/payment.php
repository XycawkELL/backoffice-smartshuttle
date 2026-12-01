<?php
/**
 * API Pembuatan Snap Token Midtrans (Mode Sandbox / Demo)
 * Endpoint: POST api/payment.php
 */

require_once __DIR__ . '/helpers.php';
require_once __DIR__ . '/db.php';

corsHeaders();
requireMethod('POST');

function getUserInstallmentBooking(PDO $db, int $userId, string $code): array {
    $statement = $db->prepare('SELECT payload FROM bookings WHERE code = ? AND user_id = ? LIMIT 1');
    $statement->execute([$code, $userId]);
    $payload = $statement->fetchColumn();
    $booking = is_string($payload) ? json_decode($payload, true) : null;
    if (!is_array($booking)) {
        jsonError(404, 'Pesanan tidak ditemukan pada akun ini.');
    }
    if (($booking['paymentMethod'] ?? '') !== 'midtrans-installment') {
        jsonError(409, 'Pesanan ini tidak menggunakan pembayaran bertahap Midtrans.');
    }
    $total = (int)($booking['total'] ?? 0);
    $downPayment = (int)($booking['downPayment'] ?? 0);
    $remainingPayment = (int)($booking['remainingPayment'] ?? 0);
    if ($total <= 0 ||
        $downPayment !== intdiv($total + 1, 2) ||
        $remainingPayment !== $total - $downPayment) {
        jsonError(409, 'Rincian pembayaran pesanan tidak valid.');
    }
    return $booking;
}

function updateUserInstallmentBooking(PDO $db, int $userId, array $booking): void {
    $payload = json_encode($booking, JSON_UNESCAPED_UNICODE | JSON_UNESCAPED_SLASHES);
    if ($payload === false) {
        jsonError(422, 'Status pembayaran tidak dapat disimpan.');
    }

    $statement = $db->prepare('
        UPDATE bookings
        SET payment_status = ?, payload = ?, updated_at = ?
        WHERE code = ? AND user_id = ?
    ');
    $statement->execute([
        (string)($booking['paymentStatus'] ?? ''),
        $payload,
        date('Y-m-d H:i:s'),
        (string)($booking['code'] ?? ''),
        $userId,
    ]);
}

function getMidtransServerKey(): string {
    $serverKey = getenv('MIDTRANS_SERVER_KEY');
    if (is_string($serverKey) && trim($serverKey) !== '') {
        return trim($serverKey);
    }

    $configPath = __DIR__ . '/midtrans-config.local.php';
    if (is_file($configPath)) {
        $config = require $configPath;
        if (is_array($config) && !empty($config['server_key'])) {
            return trim((string)$config['server_key']);
        }
    }

    // Default fallback ke kunci server resmi
    return 'SB-Mid-server-Q5tHZfumjkQ1d4.FeqMuKLnT';
}

function getMidtransTransactionStatus(string $serverKey, string $orderId): array {
    $url = 'https://api.sandbox.midtrans.com/v2/' . rawurlencode($orderId) . '/status';
    $ch = curl_init();
    curl_setopt($ch, CURLOPT_URL, $url);
    curl_setopt($ch, CURLOPT_RETURNTRANSFER, true);
    curl_setopt($ch, CURLOPT_HTTPGET, true);
    curl_setopt($ch, CURLOPT_HTTPHEADER, [
        'Accept: application/json',
        'Authorization: Basic ' . base64_encode($serverKey . ':'),
    ]);
    curl_setopt($ch, CURLOPT_SSL_VERIFYPEER, true);
    curl_setopt($ch, CURLOPT_SSL_VERIFYHOST, 2);

    $response = curl_exec($ch);
    $httpCode = curl_getinfo($ch, CURLINFO_HTTP_CODE);
    $curlError = curl_error($ch);
    curl_close($ch);

    if ($curlError) {
        jsonError(502, 'Status pembayaran Midtrans belum dapat diperiksa. Coba lagi.');
    }
    if ($httpCode === 404) {
        return ['transaction_status' => 'not_found'];
    }

    $result = json_decode((string)$response, true);
    if ($httpCode < 200 || $httpCode >= 300 || !is_array($result)) {
        jsonError(502, 'Status pembayaran Midtrans belum dapat diperiksa. Coba lagi.');
    }
    return $result;
}

$serverKey = getMidtransServerKey();
$snapUrl   = 'https://app.sandbox.midtrans.com/snap/v1/transactions';

$body = getJsonBody();

if ($serverKey === '') {
    jsonError(503, 'Kunci server Midtrans belum dikonfigurasi.');
}

$action = (string)($body['action'] ?? 'create');
$db = null;
$user = null;
$balanceBooking = null;

if ($action === 'check_payment_status') {
    $db = getDB();
    $user = requireAuthenticatedUser($db);
    $code = strtoupper(trim((string)($body['code'] ?? '')));
    $stage = (string)($body['stage'] ?? '');
    $booking = getUserInstallmentBooking($db, (int)$user['id'], $code);

    if ($stage === 'deposit') {
        if (!empty($booking['depositPaid'])) {
            jsonSuccess(['paid' => true, 'booking' => $booking]);
        }
        $orderId = $code;
        $expectedAmount = (int)($booking['downPayment'] ?? 0);
    } elseif ($stage === 'balance') {
        if (!empty($booking['ticketIssued'])) {
            jsonSuccess(['paid' => true, 'booking' => $booking]);
        }
        if (empty($booking['depositPaid'])) {
            jsonError(409, 'DP belum terverifikasi. Pelunasan belum dapat diproses.');
        }
        $orderId = (string)($booking['balancePaymentOrderId'] ?? '');
        $expectedAmount = (int)($booking['remainingPayment'] ?? 0);
    } else {
        jsonError(422, 'Tahap pembayaran tidak valid.');
    }

    if ($orderId === '' || $orderId !== (string)($body['order_id'] ?? '') || $expectedAmount <= 0) {
        jsonError(409, 'Informasi transaksi tidak cocok dengan pesanan.');
    }

    $transaction = getMidtransTransactionStatus($serverKey, $orderId);
    $transactionStatus = (string)($transaction['transaction_status'] ?? 'unknown');
    $isPaid = $transactionStatus === 'settlement' ||
        ($transactionStatus === 'capture' && ($transaction['fraud_status'] ?? '') === 'accept');

    if (!$isPaid) {
        if ($stage === 'balance') {
            $booking['balancePaymentStatus'] = $transactionStatus;
            updateUserInstallmentBooking($db, (int)$user['id'], $booking);
        }
        jsonSuccess([
            'paid' => false,
            'transaction_status' => $transactionStatus,
            'booking' => $booking,
        ]);
    }

    if ((string)($transaction['order_id'] ?? '') !== $orderId ||
        abs((float)($transaction['gross_amount'] ?? 0) - $expectedAmount) >= 0.01) {
        jsonError(409, 'Nominal transaksi tidak cocok. E-tiket belum diterbitkan.');
    }

    if ($stage === 'deposit') {
        $booking['depositPaid'] = true;
        $booking['paidAmount'] = $expectedAmount;
        $booking['ticketIssued'] = false;
        $booking['depositPaymentStatus'] = $transactionStatus;
        $booking['depositPaidAt'] = date(DATE_ATOM);
        $booking['paymentStatus'] = 'DP 50% lunas (Midtrans); menunggu pelunasan';
    } else {
        $booking['paidAmount'] = (int)($booking['total'] ?? 0);
        $booking['ticketIssued'] = true;
        $booking['balancePaymentStatus'] = $transactionStatus;
        $booking['balancePaidAt'] = date(DATE_ATOM);
        $booking['paymentStatus'] = 'Lunas (Midtrans)';
        unset($booking['balancePaymentToken']);
    }

    updateUserInstallmentBooking($db, (int)$user['id'], $booking);
    jsonSuccess(['paid' => true, 'booking' => $booking]);
}

if ($action === 'create_balance') {
    $db = getDB();
    $user = requireAuthenticatedUser($db);
    $code = strtoupper(trim((string)($body['code'] ?? '')));
    $balanceBooking = getUserInstallmentBooking($db, (int)$user['id'], $code);
    if (!empty($balanceBooking['ticketIssued'])) {
        jsonError(409, 'Pesanan ini sudah lunas dan e-tiket telah diterbitkan.');
    }
    if (empty($balanceBooking['depositPaid'])) {
        jsonError(409, 'Bayar dan verifikasi DP terlebih dahulu sebelum melakukan pelunasan.');
    }

    $grossAmount = (int)($balanceBooking['remainingPayment'] ?? 0);
    if ($grossAmount <= 0) {
        jsonError(409, 'Sisa pembayaran tidak valid.');
    }

    if (($balanceBooking['balancePaymentStatus'] ?? '') === 'pending' &&
        !empty($balanceBooking['balancePaymentToken'])) {
        jsonSuccess([
            'token' => $balanceBooking['balancePaymentToken'],
            'order_id' => $balanceBooking['balancePaymentOrderId'],
        ]);
    }

    $orderId = $code . '-BAL-' . strtoupper(bin2hex(random_bytes(5)));
    $name = sanitize($balanceBooking['contactName'] ?? 'Penumpang');
    $email = trim((string)($balanceBooking['contactEmail'] ?? 'penumpang@smartshuttle.com'));
    $phone = trim((string)($balanceBooking['contactPhone'] ?? ''));
    $busName = sanitize($balanceBooking['busName'] ?? 'SmartShuttle Bus');
    $seats = sanitize(implode(', ', array_map('strval', $balanceBooking['seats'] ?? [])));
} elseif ($action === 'create') {
    $orderId = $body['order_id'] ?? ('SS-' . date('Ymd') . '-' . strtoupper(substr(uniqid(), -5)));
    $grossAmount = (int)($body['gross_amount'] ?? 0);
    $name = sanitize($body['name'] ?? 'Penumpang');
    $email = trim($body['email'] ?? 'penumpang@smartshuttle.com');
    $phone = trim($body['phone'] ?? '081234567890');
    $busName = sanitize($body['bus_name'] ?? 'SmartShuttle Bus');
    $seats = sanitize($body['seats'] ?? '1');
} else {
    jsonError(422, 'Jenis pembayaran tidak valid.');
}

if ($grossAmount <= 0) {
    jsonError(400, 'Nominal pembayaran tidak valid.');
}

// Susun parameter transaksi Midtrans Snap
$params = [
    'transaction_details' => [
        'order_id'     => $orderId,
        'gross_amount' => $grossAmount,
    ],
    'item_details' => [
        [
            'id'       => $orderId,
            'price'    => $grossAmount,
            'quantity' => 1,
            'name'     => substr("Tiket Bus: {$busName} Kursi {$seats}", 0, 50),
        ]
    ],
    'customer_details' => [
        'first_name' => $name,
        'email'      => $email,
        'phone'      => $phone,
    ],
    'usage_limit' => 1
];

// Kirim request ke Midtrans API
$authString = base64_encode($serverKey . ':');

$ch = curl_init();
curl_setopt($ch, CURLOPT_URL, $snapUrl);
curl_setopt($ch, CURLOPT_RETURNTRANSFER, true);
curl_setopt($ch, CURLOPT_POST, true);
curl_setopt($ch, CURLOPT_POSTFIELDS, json_encode($params));
curl_setopt($ch, CURLOPT_HTTPHEADER, [
    'Content-Type: application/json',
    'Accept: application/json',
    'Authorization: Basic ' . $authString
]);
curl_setopt($ch, CURLOPT_SSL_VERIFYPEER, true);
curl_setopt($ch, CURLOPT_SSL_VERIFYHOST, 2);

$response  = curl_exec($ch);
$httpCode  = curl_getinfo($ch, CURLINFO_HTTP_CODE);
$curlError = curl_error($ch);
curl_close($ch);

if ($curlError) {
    jsonError(500, 'Koneksi ke Midtrans gagal: ' . $curlError);
}

$result = json_decode($response, true);

if ($httpCode >= 200 && $httpCode < 300 && isset($result['token'])) {
    if (is_array($balanceBooking)) {
        $balanceBooking['balancePaymentOrderId'] = $orderId;
        $balanceBooking['balancePaymentToken'] = $result['token'];
        $balanceBooking['balancePaymentStatus'] = 'pending';
        updateUserInstallmentBooking($db, (int)$user['id'], $balanceBooking);
    }
    jsonSuccess([
        'token'        => $result['token'],
        'redirect_url' => $result['redirect_url'] ?? '',
        'order_id'     => $orderId
    ]);
} else {
    $msg = $result['error_messages'][0] ?? 'Gagal membuat transaksi Midtrans. Periksa konfigurasi.';
    jsonError(400, $msg, ['raw' => $result]);
}
