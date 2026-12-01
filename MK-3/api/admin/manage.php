<?php
/**
 * Admin-only user, booking, schedule, reporting, and audit operations.
 */

require_once dirname(__DIR__) . '/helpers.php';
require_once dirname(__DIR__) . '/db.php';

corsHeaders();
requireMethod('GET', 'POST');
$db = getDB();
$admin = requireAuthenticatedUser($db, 'admin');

function writeAdminAudit(PDO $db, int $adminId, string $action, string $type, string $id, array $details): void {
    $statement = $db->prepare(
        'INSERT INTO admin_audit_log (admin_id, action, entity_type, entity_id, details) VALUES (?, ?, ?, ?, ?)'
    );
    $statement->execute([
        $adminId,
        $action,
        $type,
        $id,
        json_encode($details, JSON_UNESCAPED_UNICODE | JSON_UNESCAPED_SLASHES) ?: '{}',
    ]);
}

function safeCsvCell($value): string {
    $value = (string)$value;
    return preg_match('/^[\s]*[=+\-@]/', $value) ? "'" . $value : $value;
}

if ($_SERVER['REQUEST_METHOD'] === 'GET') {
    $view = (string)($_GET['view'] ?? 'users');
    if ($view === 'users') {
        $query = trim((string)($_GET['q'] ?? ''));
        $statement = $db->prepare("
            SELECT id, name, email, phone, role, is_active, deleted_at, created_at, last_login
            FROM users
            WHERE (name LIKE ? OR email LIKE ?) AND deleted_at IS NULL
            ORDER BY id DESC
            LIMIT 200
        ");
        $term = '%' . $query . '%';
        $statement->execute([$term, $term]);
        jsonSuccess(['users' => $statement->fetchAll()]);
    }

    if ($view === 'deleted_users') {
        $query = trim((string)($_GET['q'] ?? ''));
        $statement = $db->prepare("
            SELECT id, name, email, phone, role, is_active, deleted_at, created_at, last_login
            FROM users
            WHERE (name LIKE ? OR email LIKE ?) AND deleted_at IS NOT NULL
            ORDER BY deleted_at DESC, id DESC
            LIMIT 200
        ");
        $term = '%' . $query . '%';
        $statement->execute([$term, $term]);
        jsonSuccess(['users' => $statement->fetchAll()]);
    }

    if ($view === 'bookings') {
        $query = trim((string)($_GET['q'] ?? ''));
        $statement = $db->prepare("
            SELECT b.code, b.user_id, b.status, b.payment_status, b.travel_date, b.created_at, b.payload,
                   u.name AS account_name, u.email AS account_email
            FROM bookings b
            LEFT JOIN users u ON u.id = b.user_id
            WHERE b.code LIKE ? OR b.travel_date LIKE ? OR u.name LIKE ? OR u.email LIKE ?
            ORDER BY b.created_at DESC
            LIMIT 300
        ");
        $term = '%' . $query . '%';
        $statement->execute([$term, $term, $term, $term]);
        $bookings = [];
        foreach ($statement->fetchAll() as $row) {
            $payload = json_decode($row['payload'], true);
            if (!is_array($payload)) {
                $payload = [];
            }
            $bookings[] = [
                'code' => $row['code'],
                'status' => $row['status'],
                'paymentStatus' => $row['payment_status'],
                'travelDate' => $row['travel_date'],
                'createdAt' => $row['created_at'],
                'accountName' => $row['account_name'] ?: 'Tamu',
                'accountEmail' => $row['account_email'] ?: '',
                'route' => (string)($payload['originName'] ?? '') . ' → ' . (string)($payload['destinationName'] ?? ''),
                'passenger' => (string)($payload['contactName'] ?? ''),
                'total' => (int)($payload['total'] ?? 0),
            ];
        }
        jsonSuccess(['bookings' => $bookings]);
    }

    if ($view === 'schedules') {
        $rows = $db->query('SELECT entity_type, entity_id, settings FROM schedule_overrides')->fetchAll();
        $overrides = ['routes' => [], 'schedules' => []];
        foreach ($rows as $row) {
            $settings = json_decode($row['settings'], true);
            if (!is_array($settings)) continue;
            $group = $row['entity_type'] === 'route' ? 'routes' : 'schedules';
            $overrides[$group][$row['entity_id']] = $settings;
        }
        jsonSuccess(['overrides' => $overrides]);
    }

    if ($view === 'audit') {
        $statement = $db->query("
            SELECT a.id, a.action, a.entity_type, a.entity_id, a.details, a.created_at, u.name AS admin_name, u.email AS admin_email
            FROM admin_audit_log a
            LEFT JOIN users u ON u.id = a.admin_id
            ORDER BY a.id DESC
            LIMIT 200
        ");
        jsonSuccess(['events' => $statement->fetchAll()]);
    }

    if ($view === 'reports') {
        $summary = $db->query("
            SELECT COUNT(*) AS total,
                   SUM(CASE WHEN status = 'Terjadwal' THEN 1 ELSE 0 END) AS scheduled,
                   SUM(CASE WHEN status = 'Berlangsung' THEN 1 ELSE 0 END) AS in_progress,
                   SUM(CASE WHEN status = 'Selesai' THEN 1 ELSE 0 END) AS completed,
                   SUM(CASE WHEN status = 'Dibatalkan' THEN 1 ELSE 0 END) AS cancelled,
                   COALESCE(SUM(CASE WHEN status <> 'Dibatalkan' THEN 0 + JSON_UNQUOTE(JSON_EXTRACT(payload, '$.total')) ELSE 0 END), 0) AS gross
            FROM bookings
        ")->fetch();
        $accounts = $db->query('SELECT COUNT(*) AS total, SUM(is_active = 1 AND deleted_at IS NULL) AS active, SUM(deleted_at IS NOT NULL) AS deleted FROM users')->fetch();
        jsonSuccess([
            'bookings' => [
                'total' => (int)$summary['total'],
                'scheduled' => (int)$summary['scheduled'],
                'inProgress' => (int)$summary['in_progress'],
                'completed' => (int)$summary['completed'],
                'cancelled' => (int)$summary['cancelled'],
                'gross' => (int)$summary['gross'],
            ],
            'accounts' => [
                'total' => (int)$accounts['total'],
                'active' => (int)$accounts['active'],
                'deleted' => (int)$accounts['deleted'],
            ],
        ]);
    }

    if ($view === 'export') {
        $statement = $db->query("
            SELECT b.code, b.status, b.payment_status, b.travel_date, b.created_at, b.payload,
                   u.name AS account_name, u.email AS account_email
            FROM bookings b
            LEFT JOIN users u ON u.id = b.user_id
            ORDER BY b.created_at DESC
        ");
        header('Content-Type: text/csv; charset=UTF-8');
        header('Content-Disposition: attachment; filename="smartshuttle-pesanan.csv"');
        echo "\xEF\xBB\xBF";
        $output = fopen('php://output', 'w');
        fputcsv($output, ['Kode', 'Akun', 'Email', 'Rute', 'Tanggal', 'Status perjalanan', 'Status pembayaran', 'Total', 'Dibuat']);
        foreach ($statement->fetchAll() as $row) {
            $payload = json_decode($row['payload'], true) ?: [];
            fputcsv($output, array_map('safeCsvCell', [
                $row['code'],
                $row['account_name'] ?: 'Tamu',
                $row['account_email'] ?: '',
                (string)($payload['originName'] ?? '') . ' - ' . (string)($payload['destinationName'] ?? ''),
                $row['travel_date'],
                $row['status'],
                $row['payment_status'],
                (int)($payload['total'] ?? 0),
                $row['created_at'],
            ]));
        }
        fclose($output);
        exit;
    }

    jsonError(404, 'Data panel admin tidak ditemukan.');
}

$body = getJsonBody();
$action = (string)($body['action'] ?? '');

if ($action === 'update_user') {
    $userId = filter_var($body['id'] ?? null, FILTER_VALIDATE_INT);
    $role = (string)($body['role'] ?? '');
    $isActive = filter_var($body['is_active'] ?? null, FILTER_VALIDATE_BOOLEAN, FILTER_NULL_ON_FAILURE);
    if (!$userId || !in_array($role, ['user', 'admin'], true) || $isActive === null) {
        jsonError(422, 'Perubahan akun tidak valid.');
    }
    if ($userId === $admin['id'] && ($role !== 'admin' || !$isActive)) {
        jsonError(422, 'Akun admin yang sedang digunakan tidak dapat diturunkan atau dinonaktifkan.');
    }

    $db->beginTransaction();
    try {
        $lock = $db->query("SELECT id FROM users WHERE role = 'admin' AND is_active = 1 FOR UPDATE");
        $activeAdminIds = array_map('intval', $lock->fetchAll(PDO::FETCH_COLUMN));
        $target = $db->prepare('SELECT id, role, is_active FROM users WHERE id = ? FOR UPDATE');
        $target->execute([$userId]);
        $current = $target->fetch();
        if (!$current) {
            $db->rollBack();
            jsonError(404, 'Akun tidak ditemukan.');
        }
        $removingActiveAdmin = $current['role'] === 'admin'
            && (bool)$current['is_active']
            && ($role !== 'admin' || !$isActive);
        if ($removingActiveAdmin && count($activeAdminIds) <= 1) {
            $db->rollBack();
            jsonError(422, 'Administrator aktif terakhir tidak dapat diturunkan atau dinonaktifkan.');
        }
        $update = $db->prepare('UPDATE users SET role = ?, is_active = ? WHERE id = ?');
        $update->execute([$role, $isActive ? 1 : 0, $userId]);
        writeAdminAudit($db, $admin['id'], 'update_user', 'user', (string)$userId, [
            'role' => $role,
            'is_active' => $isActive,
        ]);
        $db->commit();
    } catch (Throwable $error) {
        if ($db->inTransaction()) {
            $db->rollBack();
        }
        throw $error;
    }
    jsonSuccess(['message' => 'Akun berhasil diperbarui.']);
}

if ($action === 'delete_user') {
    $userId = filter_var($body['id'] ?? null, FILTER_VALIDATE_INT);
    if (!$userId) {
        jsonError(422, 'ID akun tidak valid.');
    }
    if ($userId === $admin['id']) {
        jsonError(422, 'Akun admin yang sedang digunakan tidak dapat dihapus.');
    }

    $db->beginTransaction();
    try {
        $lock = $db->query("SELECT id FROM users WHERE role = 'admin' AND is_active = 1 FOR UPDATE");
        $activeAdminIds = array_map('intval', $lock->fetchAll(PDO::FETCH_COLUMN));
        $target = $db->prepare('SELECT id, name, email, role, is_active FROM users WHERE id = ? FOR UPDATE');
        $target->execute([$userId]);
        $current = $target->fetch();
        if (!$current) {
            $db->rollBack();
            jsonError(404, 'Akun tidak ditemukan.');
        }
        if ($current['role'] === 'admin' && (bool)$current['is_active'] && count($activeAdminIds) <= 1) {
            $db->rollBack();
            jsonError(422, 'Administrator aktif terakhir tidak dapat dihapus.');
        }

        $now = date('Y-m-d H:i:s');
        $deletedBookings = $db->prepare('DELETE FROM bookings WHERE user_id = ?');
        $deletedBookings->execute([$userId]);
        $db->prepare('DELETE FROM password_reset_codes WHERE user_id = ?')->execute([$userId]);
        $db->prepare('UPDATE users SET is_active = 0, deleted_at = ?, last_login = NULL WHERE id = ?')->execute([$now, $userId]);
        writeAdminAudit($db, $admin['id'], 'delete_user', 'user', (string)$userId, [
            'email' => $current['email'],
            'name' => $current['name'],
            'role' => $current['role'],
            'deleted_bookings' => $deletedBookings->rowCount(),
        ]);
        $db->commit();
    } catch (Throwable $error) {
        if ($db->inTransaction()) {
            $db->rollBack();
        }
        throw $error;
    }
    jsonSuccess(['message' => 'Akun berhasil dihapus. Pesanan milik akun ini juga dihapus.']);
}

if ($action === 'restore_user') {
    $userId = filter_var($body['id'] ?? null, FILTER_VALIDATE_INT);
    if (!$userId) {
        jsonError(422, 'ID akun tidak valid.');
    }

    $db->beginTransaction();
    try {
        $target = $db->prepare('SELECT id, name, email, role, deleted_at FROM users WHERE id = ? FOR UPDATE');
        $target->execute([$userId]);
        $current = $target->fetch();
        if (!$current) {
            $db->rollBack();
            jsonError(404, 'Akun tidak ditemukan.');
        }
        if (empty($current['deleted_at'])) {
            $db->rollBack();
            jsonError(422, 'Akun ini tidak dalam status terhapus.');
        }

        $db->prepare('UPDATE users SET is_active = 1, deleted_at = NULL WHERE id = ?')->execute([$userId]);
        writeAdminAudit($db, $admin['id'], 'restore_user', 'user', (string)$userId, [
            'email' => $current['email'],
            'name' => $current['name'],
            'role' => $current['role'],
        ]);
        $db->commit();
    } catch (Throwable $error) {
        if ($db->inTransaction()) {
            $db->rollBack();
        }
        throw $error;
    }
    jsonSuccess(['message' => 'Akun berhasil dipulihkan. Pengguna dapat masuk kembali; pesanan lama akun ini yang sudah terhapus tidak dapat dikembalikan otomatis.']);
}

if ($action === 'purge_user') {
    $userId = filter_var($body['id'] ?? null, FILTER_VALIDATE_INT);
    if (!$userId) {
        jsonError(422, 'ID akun tidak valid.');
    }
    if ($userId === $admin['id']) {
        jsonError(422, 'Akun sendiri tidak dapat dihapus permanen.');
    }

    $db->beginTransaction();
    try {
        $target = $db->prepare('SELECT id, name, email, role, deleted_at FROM users WHERE id = ? FOR UPDATE');
        $target->execute([$userId]);
        $current = $target->fetch();
        if (!$current) {
            $db->rollBack();
            jsonError(404, 'Akun tidak ditemukan.');
        }
        if (empty($current['deleted_at'])) {
            $db->rollBack();
            jsonError(422, 'Hanya akun yang sudah dihapus yang dapat dihapus permanen.');
        }

        $db->prepare('DELETE FROM bookings WHERE user_id = ?')->execute([$userId]);
        $db->prepare('DELETE FROM password_reset_codes WHERE user_id = ?')->execute([$userId]);
        $db->prepare('DELETE FROM admin_audit_log WHERE admin_id = ?')->execute([$userId]);
        $db->prepare('DELETE FROM users WHERE id = ?')->execute([$userId]);
        writeAdminAudit($db, $admin['id'], 'purge_user', 'user', (string)$userId, [
            'email' => $current['email'],
            'name' => $current['name'],
            'role' => $current['role'],
        ]);
        $db->commit();
    } catch (Throwable $error) {
        if ($db->inTransaction()) {
            $db->rollBack();
        }
        throw $error;
    }
    jsonSuccess(['message' => 'Akun berhasil dihapus permanen.']);
}

if ($action === 'update_booking_status') {
    $code = strtoupper(trim((string)($body['code'] ?? '')));
    $status = (string)($body['status'] ?? '');
    if ($code === '' || !in_array($status, ['Terjadwal', 'Berlangsung', 'Selesai', 'Dibatalkan'], true)) {
        jsonError(422, 'Status pesanan tidak valid.');
    }
    $select = $db->prepare('SELECT payload FROM bookings WHERE code = ? LIMIT 1');
    $select->execute([$code]);
    $payload = json_decode((string)$select->fetchColumn(), true);
    if (!is_array($payload)) {
        jsonError(404, 'Pesanan tidak ditemukan.');
    }
    $payload['status'] = $status;
    $payload['updatedAt'] = date(DATE_ATOM);
    $update = $db->prepare('UPDATE bookings SET status = ?, updated_at = ?, payload = ? WHERE code = ?');
    $update->execute([
        $status,
        date('Y-m-d H:i:s'),
        json_encode($payload, JSON_UNESCAPED_UNICODE | JSON_UNESCAPED_SLASHES),
        $code,
    ]);
    writeAdminAudit($db, $admin['id'], 'update_booking_status', 'booking', $code, ['status' => $status]);
    jsonSuccess(['message' => 'Status perjalanan berhasil diperbarui.']);
}

if ($action === 'update_schedule') {
    $type = (string)($body['entity_type'] ?? '');
    $id = trim((string)($body['entity_id'] ?? ''));
    $settings = $body['settings'] ?? null;
    if (!in_array($type, ['route', 'schedule'], true) || !is_array($settings) || $id === '') {
        jsonError(422, 'Perubahan jadwal atau rute tidak valid.');
    }
    if (($type === 'route' && !preg_match('/^[a-z]{3}-[a-z]{3}$/', $id))
        || ($type === 'schedule' && !preg_match('/^[a-z]{3}-[a-z]{3}-[1-6]$/', $id))) {
        jsonError(422, 'ID rute atau jadwal tidak dikenal.');
    }

    $allowed = [];
    if ($type === 'route') {
        if (!array_key_exists('active', $settings) || !is_bool($settings['active'])) {
            jsonError(422, 'Status rute tidak valid.');
        }
        $allowed['active'] = $settings['active'];
    } else {
        if (isset($settings['price'])) {
            $price = filter_var($settings['price'], FILTER_VALIDATE_INT);
            if ($price === false || $price < 10000 || $price > 5000000) {
                jsonError(422, 'Harga tiket harus antara Rp10.000 dan Rp5.000.000.');
            }
            $allowed['price'] = $price;
        }
        if (isset($settings['departure'])) {
            $departure = (string)$settings['departure'];
            if (!preg_match('/^(?:[01]\d|2[0-3]):[0-5]\d$/', $departure)) {
                jsonError(422, 'Jam keberangkatan tidak valid.');
            }
            $allowed['departure'] = $departure;
        }
        if (isset($settings['status'])) {
            if (!in_array($settings['status'], ['Aktif', 'Tidak beroperasi'], true)) {
                jsonError(422, 'Status jadwal tidak valid.');
            }
            $allowed['status'] = $settings['status'];
        }
        if (!$allowed) {
            jsonError(422, 'Tidak ada perubahan jadwal yang dikirim.');
        }
    }

    $currentQuery = $db->prepare('SELECT settings FROM schedule_overrides WHERE entity_type = ? AND entity_id = ?');
    $currentQuery->execute([$type, $id]);
    $current = json_decode((string)$currentQuery->fetchColumn(), true);
    $merged = array_merge(is_array($current) ? $current : [], $allowed);
    $upsert = $db->prepare("
        INSERT INTO schedule_overrides (entity_type, entity_id, settings, updated_at)
        VALUES (?, ?, ?, ?)
        ON DUPLICATE KEY UPDATE settings = VALUES(settings), updated_at = VALUES(updated_at)
    ");
    $upsert->execute([
        $type,
        $id,
        json_encode($merged, JSON_UNESCAPED_UNICODE | JSON_UNESCAPED_SLASHES),
        date('Y-m-d H:i:s'),
    ]);
    writeAdminAudit($db, $admin['id'], 'update_schedule', $type, $id, $allowed);
    jsonSuccess(['message' => 'Jadwal berhasil diperbarui.']);
}

if ($action === 'create_user') {
    $name = sanitize($body['name'] ?? '');
    $email = strtolower(trim((string)($body['email'] ?? '')));
    $phone = trim((string)($body['phone'] ?? ''));
    $password = (string)($body['password'] ?? '');
    $role = (string)($body['role'] ?? 'user');
    $isActive = filter_var($body['is_active'] ?? true, FILTER_VALIDATE_BOOLEAN, FILTER_NULL_ON_FAILURE);

    $errors = [];
    if (mb_strlen($name) < 2) $errors['name'] = 'Nama minimal 2 karakter.';
    if (!filter_var($email, FILTER_VALIDATE_EMAIL)) $errors['email'] = 'Email tidak valid.';
    if (!preg_match('/^(\+62|62|0)[0-9]{8,13}$/', preg_replace('/\s+/', '', $phone))) $errors['phone'] = 'Nomor telepon tidak valid.';
    if (strlen($password) < 8) $errors['password'] = 'Password minimal 8 karakter.';
    if (!in_array($role, ['user', 'admin'], true)) $errors['role'] = 'Peran tidak valid.';
    if ($isActive === null) $isActive = true;
    if ($errors) jsonError(422, 'Data akun baru tidak valid.', ['errors' => $errors]);

    $exists = $db->prepare('SELECT id FROM users WHERE email = ? LIMIT 1');
    $exists->execute([$email]);
    if ($exists->fetch()) jsonError(409, 'Email sudah terdaftar.');

    $hash = password_hash($password, PASSWORD_BCRYPT, ['cost' => 12]);
    $stmt = $db->prepare('INSERT INTO users (name, email, phone, password, role, is_active, created_at) VALUES (?, ?, ?, ?, ?, ?, NOW())');
    $stmt->execute([$name, $email, $phone, $hash, $role, $isActive ? 1 : 0]);
    $newId = (int)$db->lastInsertId();
    writeAdminAudit($db, $admin['id'], 'create_user', 'user', (string)$newId, ['email' => $email, 'role' => $role]);
    jsonSuccess(['message' => 'Akun berhasil dibuat.', 'id' => $newId]);
}

jsonError(404, 'Aksi admin tidak ditemukan.');
