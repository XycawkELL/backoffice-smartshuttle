<?php
/**
 * Helper fungsi response JSON — SmartShuttle API
 */

function jsonResponse(int $status, array $data): void {
    http_response_code($status);
    header('Content-Type: application/json; charset=UTF-8');
    header('X-Content-Type-Options: nosniff');
    echo json_encode($data, JSON_UNESCAPED_UNICODE | JSON_UNESCAPED_SLASHES);
    exit;
}

function jsonSuccess(array $data, int $status = 200): void {
    jsonResponse($status, array_merge(['success' => true], $data));
}

function jsonError(int $status, string $message, array $extra = []): void {
    jsonResponse($status, array_merge(['success' => false, 'message' => $message], $extra));
}

function corsHeaders(): void {
    $origin = $_SERVER['HTTP_ORIGIN'] ?? '';
    if ($origin === '' || str_starts_with($origin, 'http://localhost') || str_starts_with($origin, 'http://127.0.0.1')) {
        header('Access-Control-Allow-Origin: ' . ($origin ?: '*'));
    } else {
        header('Access-Control-Allow-Origin: *');
    }
    header('Access-Control-Allow-Methods: GET, POST, OPTIONS');
    header('Access-Control-Allow-Headers: Content-Type');
}

function startAppSession(): void {
    if (session_status() === PHP_SESSION_ACTIVE) {
        return;
    }

    $isHttps = !empty($_SERVER['HTTPS']) && strtolower((string)$_SERVER['HTTPS']) !== 'off';
    session_set_cookie_params([
        'lifetime' => 0,
        'path' => '/',
        'secure' => $isHttps,
        'httponly' => true,
        'samesite' => 'Lax',
    ]);
    session_start();
}

function requireAuthenticatedUser(PDO $db, ?string $requiredRole = null): array {
    startAppSession();
    $userId = $_SESSION['user_id'] ?? null;
    if (!is_numeric($userId)) {
        jsonError(401, 'Silakan masuk terlebih dahulu.');
    }

    $stmt = $db->prepare('SELECT id, name, email, phone, role, is_active, deleted_at, created_at, last_login FROM users WHERE id = ? LIMIT 1');
    $stmt->execute([(int)$userId]);
    $user = $stmt->fetch();

    if (!$user) {
        $_SESSION = [];
        session_destroy();
        jsonError(401, 'Sesi tidak berlaku. Silakan masuk kembali.');
    }

    if (!empty($user['deleted_at'])) {
        $_SESSION = [];
        session_destroy();
        jsonError(403, 'Akun ini telah dihapus. Hubungi administrator untuk pemulihan.');
    }

    if (!(bool)$user['is_active']) {
        $_SESSION = [];
        session_destroy();
        jsonError(403, 'Akun ini dinonaktifkan. Hubungi administrator.');
    }

    $_SESSION['role'] = $user['role'];
    if ($requiredRole !== null && $user['role'] !== $requiredRole) {
        jsonError(403, 'Akses khusus admin.');
    }

    $user['id'] = (int)$user['id'];
    return $user;
}

function requireMethod(string ...$methods): void {
    $method = $_SERVER['REQUEST_METHOD'] ?? 'GET';
    if ($method === 'OPTIONS') {
        http_response_code(204);
        exit;
    }
    if (!in_array($method, $methods, true)) {
        jsonError(405, 'Method tidak diizinkan.');
    }
}

function getJsonBody(): array {
    $raw = file_get_contents('php://input');
    if (!$raw) return [];
    $decoded = json_decode($raw, true);
    return is_array($decoded) ? $decoded : [];
}

function sanitize(string $value): string {
    return trim(htmlspecialchars($value, ENT_QUOTES, 'UTF-8'));
}
