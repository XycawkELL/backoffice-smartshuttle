<?php
/**
 * POST /api/password-reset.php
 * Actions: request { email }, reset { email, code, password, confirm }
 */

require_once __DIR__ . '/helpers.php';
require_once __DIR__ . '/db.php';

corsHeaders();
requireMethod('POST');

$autoload = __DIR__ . '/../vendor/autoload.php';
if (!is_file($autoload)) {
    jsonError(503, 'Layanan email belum disiapkan. Hubungi administrator.');
}
require_once $autoload;

function getPasswordResetSmtpConfig(): array {
    $fileConfig = [];
    $configPath = __DIR__ . '/smtp-config.local.php';
    if (is_file($configPath)) {
        $loaded = require $configPath;
        if (is_array($loaded)) {
            $fileConfig = $loaded;
        }
    }

    $username = trim((string)(getenv('SMTP_USERNAME') ?: ($fileConfig['username'] ?? '')));
    $password = preg_replace('/\s+/', '', (string)(getenv('SMTP_APP_PASSWORD') ?: ($fileConfig['app_password'] ?? $fileConfig['password'] ?? '')));
    $from = trim((string)(getenv('SMTP_FROM') ?: ($fileConfig['from'] ?? $username)));
    $fromName = trim((string)(getenv('SMTP_FROM_NAME') ?: ($fileConfig['from_name'] ?? 'SmartShuttle')));
    $host = trim((string)(getenv('SMTP_HOST') ?: ($fileConfig['host'] ?? 'smtp.gmail.com')));
    $portRaw = getenv('SMTP_PORT');
    if ($portRaw === false || $portRaw === '') {
        $portRaw = (string)($fileConfig['port'] ?? '587');
    }
    $port = filter_var($portRaw, FILTER_VALIDATE_INT);

    if ($username === '' || $password === '' || !filter_var($username, FILTER_VALIDATE_EMAIL)) {
        jsonError(503, 'Layanan email belum dikonfigurasi. Atur SMTP_USERNAME dan SMTP_APP_PASSWORD (Google App Password) di hosting atau isi api/smtp-config.local.php.');
    }
    if (!filter_var($from, FILTER_VALIDATE_EMAIL) || $host === '' || $port === false || $port < 1 || $port > 65535) {
        jsonError(503, 'Konfigurasi email tidak valid. Periksa host, port, dan alamat pengirim SMTP.');
    }

    return compact('username', 'password', 'from', 'fromName', 'host', 'port');
}

function sendPasswordResetEmail(array $config, string $email, string $code): void {
    $mail = new \PHPMailer\PHPMailer\PHPMailer(true);
    $mail->isSMTP();
    $mail->Host = $config['host'];
    $mail->SMTPAuth = true;
    $mail->Username = $config['username'];
    $mail->Password = $config['password'];
    $mail->SMTPSecure = \PHPMailer\PHPMailer\PHPMailer::ENCRYPTION_STARTTLS;
    $mail->Port = $config['port'];
    $mail->Timeout = 15;
    $mail->CharSet = 'UTF-8';
    $mail->setFrom($config['from'], $config['fromName']);
    $mail->addAddress($email);
    $mail->isHTML(true);
    $mail->Subject = 'Kode reset kata sandi SmartShuttle';
    $mail->Body = '<!doctype html><html lang="id"><body>'
        . '<h2>Reset kata sandi SmartShuttle</h2>'
        . '<p>Gunakan kode berikut untuk membuat kata sandi baru:</p>'
        . '<p style="font-size:28px;font-weight:bold;letter-spacing:8px">' . htmlspecialchars($code, ENT_QUOTES, 'UTF-8') . '</p>'
        . '<p>Kode berlaku selama 10 menit dan hanya dapat digunakan sekali. Jika Anda tidak meminta reset, abaikan email ini.</p>'
        . '</body></html>';
    $mail->AltBody = "Kode reset kata sandi SmartShuttle: {$code}\n"
        . "Kode berlaku selama 10 menit dan hanya dapat digunakan sekali.\n"
        . "Jika Anda tidak meminta reset, abaikan email ini.";
    $mail->send();
}

function respondPasswordResetRequested(): void {
    jsonSuccess([
        'message' => 'Jika email terdaftar, permintaan reset akan diproses. Periksa kotak masuk dan folder spam; hubungi administrator jika kode tidak diterima.'
    ]);
}

$body = getJsonBody();
$action = (string)($body['action'] ?? '');
$email = strtolower(trim((string)($body['email'] ?? '')));

if (!filter_var($email, FILTER_VALIDATE_EMAIL) || strlen($email) > 190) {
    jsonError(422, 'Masukkan alamat email yang valid.');
}

$db = getDB();
$db->exec("
    DELETE FROM password_reset_codes
    WHERE expires_at < NOW()
       OR (used_at IS NOT NULL AND used_at < DATE_SUB(NOW(), INTERVAL 1 DAY))
");

if ($action === 'request') {
    $smtpConfig = getPasswordResetSmtpConfig();
    $userQuery = $db->prepare('SELECT id FROM users WHERE email = ? AND is_active = 1 AND deleted_at IS NULL LIMIT 1');
    $userQuery->execute([$email]);
    $userId = $userQuery->fetchColumn();

    if ($userId === false) {
        respondPasswordResetRequested();
    }

    $recentQuery = $db->prepare("
        SELECT id FROM password_reset_codes
        WHERE user_id = ? AND used_at IS NULL
          AND created_at >= DATE_SUB(NOW(), INTERVAL 60 SECOND)
        ORDER BY id DESC LIMIT 1
    ");
    $recentQuery->execute([(int)$userId]);
    if ($recentQuery->fetchColumn() !== false) {
        respondPasswordResetRequested();
    }

    $code = str_pad((string)random_int(0, 999999), 6, '0', STR_PAD_LEFT);
    $codeHash = password_hash($code, PASSWORD_DEFAULT);
    $db->prepare('DELETE FROM password_reset_codes WHERE user_id = ? AND used_at IS NULL')
        ->execute([(int)$userId]);
    $insert = $db->prepare("
        INSERT INTO password_reset_codes (user_id, code_hash, expires_at, created_at)
        VALUES (?, ?, DATE_ADD(NOW(), INTERVAL 10 MINUTE), NOW())
    ");
    $insert->execute([(int)$userId, $codeHash]);
    $resetId = (int)$db->lastInsertId();

    try {
        sendPasswordResetEmail($smtpConfig, $email, $code);
    } catch (Throwable $error) {
        $db->prepare('DELETE FROM password_reset_codes WHERE id = ?')->execute([$resetId]);
        error_log('Password reset email delivery failed: ' . $error->getMessage());
        respondPasswordResetRequested();
    }

    respondPasswordResetRequested();
}

if ($action !== 'reset') {
    jsonError(422, 'Permintaan reset kata sandi tidak valid.');
}

$code = trim((string)($body['code'] ?? ''));
$password = (string)($body['password'] ?? '');
$confirm = (string)($body['confirm'] ?? '');
if (!preg_match('/^\d{6}$/', $code)) {
    jsonError(422, 'Masukkan kode verifikasi 6 digit.');
}
if (strlen($password) < 8 || strlen($password) > 72) {
    jsonError(422, 'Kata sandi baru harus terdiri dari 8 sampai 72 karakter.');
}
if ($password !== $confirm) {
    jsonError(422, 'Konfirmasi kata sandi tidak cocok.');
}

$userQuery = $db->prepare('SELECT id FROM users WHERE email = ? AND is_active = 1 AND deleted_at IS NULL LIMIT 1');
$userQuery->execute([$email]);
$userId = $userQuery->fetchColumn();
if ($userId === false) {
    jsonError(422, 'Kode verifikasi tidak valid atau sudah kedaluwarsa.');
}

$db->beginTransaction();
try {
    $resetQuery = $db->prepare("
        SELECT id, code_hash, attempts, expires_at, (expires_at > NOW()) AS not_expired
        FROM password_reset_codes
        WHERE user_id = ? AND used_at IS NULL
        ORDER BY id DESC LIMIT 1 FOR UPDATE
    ");
    $resetQuery->execute([(int)$userId]);
    $reset = $resetQuery->fetch();

    if (!$reset || !(int)($reset['not_expired'] ?? 0) || (int)$reset['attempts'] >= 5) {
        $db->rollBack();
        jsonError(422, 'Kode verifikasi tidak valid atau sudah kedaluwarsa.');
    }

    if (!password_verify($code, $reset['code_hash'])) {
        $attempts = (int)$reset['attempts'] + 1;
        $usedAt = $attempts >= 5 ? date('Y-m-d H:i:s') : null;
        $db->prepare('UPDATE password_reset_codes SET attempts = ?, used_at = ? WHERE id = ?')
            ->execute([$attempts, $usedAt, $reset['id']]);
        $db->commit();
        jsonError(422, 'Kode verifikasi tidak valid atau sudah kedaluwarsa.');
    }

    $passwordHash = password_hash($password, PASSWORD_BCRYPT, ['cost' => 12]);
    $updateUser = $db->prepare('UPDATE users SET password = ? WHERE id = ? AND is_active = 1');
    $updateUser->execute([$passwordHash, (int)$userId]);
    if ($updateUser->rowCount() !== 1) {
        $db->rollBack();
        jsonError(422, 'Akun tidak dapat diperbarui. Silakan coba lagi.');
    }

    $db->prepare('UPDATE password_reset_codes SET used_at = NOW() WHERE id = ?')
        ->execute([$reset['id']]);
    $db->prepare('DELETE FROM password_reset_codes WHERE user_id = ? AND id <> ?')
        ->execute([(int)$userId, $reset['id']]);
    $db->commit();
} catch (Throwable $error) {
    if ($db->inTransaction()) {
        $db->rollBack();
    }
    throw $error;
}

jsonSuccess(['message' => 'Kata sandi berhasil diubah. Silakan masuk dengan kata sandi baru.']);
