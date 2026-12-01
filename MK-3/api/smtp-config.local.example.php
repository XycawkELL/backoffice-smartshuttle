<?php
/**
 * Salin file ini menjadi smtp-config.local.php di server/hosting.
 * Isi dengan akun Gmail pengirim dan Google App Password (bukan password login Gmail).
 *
 * JANGAN commit/upload password asli ke repo publik.
 */
return [
    'username' => 'emailkamu@gmail.com',
    'app_password' => 'APP_PASSWORD_16_KARAKTER',
    'from' => 'emailkamu@gmail.com',
    'from_name' => 'SmartShuttle',
    'host' => 'smtp.gmail.com',
    'port' => 587,
];