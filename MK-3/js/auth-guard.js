/**
 * auth-guard.js - SmartShuttle
 * Proteksi halaman: pesan, lacak, dashboard/profil
 * Jika belum login, redirect ke halaman login
 */
(function (window) {
  'use strict';

  const USER_KEY = 'smartshuttle.user.v1';
  const PROTECTED_ROUTES = ['pesan', 'dashboard', 'lacak'];
  const LOGIN_URL = 'login.html';

  function getCurrentUser() {
    try {
      const raw = window.localStorage.getItem(USER_KEY);
      return raw ? JSON.parse(raw) : null;
    } catch (e) {
      return null;
    }
  }

  function getRouteFromHash() {
    const hash = window.location.hash || '';
    const match = hash.match(/^#\/([^/?]+)/);
    return match ? match[1] : 'beranda';
  }

  function showLoginRequiredModal(routeLabel) {
    // Cegah buka route dulu - kembali ke beranda
    window.history.replaceState(null, '', '#/beranda');

    // Hapus modal lama jika ada
    const existing = document.getElementById('auth-guard-modal');
    if (existing) existing.remove();

    const overlay = document.createElement('div');
    overlay.id = 'auth-guard-modal';
    overlay.style.cssText = [
      'position:fixed', 'inset:0', 'z-index:99999',
      'background:rgba(15,23,42,0.6)',
      'display:flex', 'align-items:center', 'justify-content:center',
      'padding:20px', 'backdrop-filter:blur(4px)'
    ].join(';');

    overlay.innerHTML = `
      <div style="
        background:#fff;
        border-radius:20px;
        padding:36px 32px;
        max-width:400px;
        width:100%;
        text-align:center;
        box-shadow:0 20px 60px rgba(15,23,42,0.25);
        animation: guardFadeIn 0.25s ease;
      ">
        <div style="
          width:64px;height:64px;
          background:#EFF6FF;
          border-radius:50%;
          display:flex;align-items:center;justify-content:center;
          margin:0 auto 20px;
        ">
          <svg width="32" height="32" viewBox="0 0 24 24" fill="none" stroke="#2563EB" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
            <rect x="3" y="11" width="18" height="11" rx="2" ry="2"/>
            <path d="M7 11V7a5 5 0 0 1 10 0v4"/>
          </svg>
        </div>
        <h2 style="margin:0 0 10px;font-size:1.3rem;font-weight:700;color:#0F172A;">
          Login Diperlukan
        </h2>
        <p style="margin:0 0 24px;color:#64748B;font-size:0.95rem;line-height:1.6;">
          Untuk mengakses fitur <strong>${routeLabel}</strong>, Anda harus masuk ke akun SmartShuttle terlebih dahulu.
        </p>
        <div style="display:flex;gap:12px;flex-direction:column;">
          <a href="login.html" style="
            display:block;
            background:#2563EB;
            color:#fff;
            padding:14px;
            border-radius:12px;
            font-weight:700;
            font-size:1rem;
            text-decoration:none;
          ">🔑 Masuk Sekarang</a>
          <a href="register.html" style="
            display:block;
            background:#F1F5F9;
            color:#0F172A;
            padding:14px;
            border-radius:12px;
            font-weight:600;
            font-size:0.95rem;
            text-decoration:none;
          ">📝 Buat Akun Baru</a>
          <button onclick="document.getElementById('auth-guard-modal').remove()" style="
            background:none;
            border:none;
            color:#94A3B8;
            cursor:pointer;
            font-size:0.9rem;
            padding:8px;
          ">Kembali ke Beranda</button>
        </div>
      </div>
      <style>
        @keyframes guardFadeIn {
          from { opacity:0; transform:scale(0.92); }
          to   { opacity:1; transform:scale(1); }
        }
      </style>
    `;

    document.body.appendChild(overlay);

    // Tutup jika klik di luar kotak
    overlay.addEventListener('click', function (e) {
      if (e.target === overlay) overlay.remove();
    });
  }

  const ROUTE_LABELS = {
    pesan: 'Pesan Tiket',
    lacak: 'Lacak Bus',
    dashboard: 'Profil & Dashboard'
  };

  function checkAuthGuard() {
    const user = getCurrentUser();
    const route = getRouteFromHash();

    if (!user && PROTECTED_ROUTES.includes(route)) {
      const label = ROUTE_LABELS[route] || route;
      // Tunggu DOM siap
      if (document.body) {
        showLoginRequiredModal(label);
      } else {
        document.addEventListener('DOMContentLoaded', function () {
          showLoginRequiredModal(label);
        });
      }
    }
  }

  // Cek saat halaman pertama dibuka
  if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', checkAuthGuard);
  } else {
    checkAuthGuard();
  }

  // Cek setiap kali hash URL berubah (pindah halaman)
  window.addEventListener('hashchange', checkAuthGuard);

})(window);
