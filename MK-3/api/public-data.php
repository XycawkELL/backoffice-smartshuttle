<?php
/**
 * GET /api/public-data.php returns administrator-managed schedule overrides.
 */

require_once __DIR__ . '/helpers.php';
require_once __DIR__ . '/db.php';

corsHeaders();
requireMethod('GET');

$db = getDB();
$rows = $db->query('SELECT entity_type, entity_id, settings FROM schedule_overrides')->fetchAll();
$overrides = ['routes' => [], 'schedules' => []];
foreach ($rows as $row) {
    $settings = json_decode($row['settings'], true);
    if (!is_array($settings)) continue;
    $group = $row['entity_type'] === 'route' ? 'routes' : 'schedules';
    $overrides[$group][$row['entity_id']] = $settings;
}

jsonSuccess([
    'overrides' => $overrides,
]);
