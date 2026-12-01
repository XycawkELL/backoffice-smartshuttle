(function (window) {
  'use strict';

  const USERS_STORAGE_KEY = 'smartshuttle_offline_users';
  const CURRENT_USER_KEY = 'smartshuttle.user.v1';

  function getStoredUsers() {
    try {
      const data = localStorage.getItem(USERS_STORAGE_KEY);
      if (data) return JSON.parse(data);
    } catch (e) {}

    const defaultUsers = [
      {
        id: 1,
        name: 'Pengguna SmartShuttle',
        email: 'demo@smartshuttle.com',
        phone: '081234567890',
        password: 'password123',
        role: 'user',
        created_at: '2026-01-01 10:00:00',
        last_login: new Date().toISOString()
      },
      {
        id: 2,
        name: 'Administrator',
        email: 'admin@smartshuttle.com',
        phone: '081299998888',
        password: 'adminpassword',
        role: 'admin',
        created_at: '2026-01-01 10:00:00',
        last_login: new Date().toISOString()
      }
    ];
    try {
      localStorage.setItem(USERS_STORAGE_KEY, JSON.stringify(defaultUsers));
    } catch (e) {}
    return defaultUsers;
  }

  function saveStoredUsers(users) {
    try {
      localStorage.setItem(USERS_STORAGE_KEY, JSON.stringify(users));
    } catch (e) {}
  }

  function getCurrentUser() {
    try {
      const data = localStorage.getItem(CURRENT_USER_KEY);
      return data ? JSON.parse(data) : null;
    } catch (e) {
      return null;
    }
  }

  function setCurrentUser(user) {
    try {
      if (user) {
        localStorage.setItem(CURRENT_USER_KEY, JSON.stringify(user));
      } else {
        localStorage.removeItem(CURRENT_USER_KEY);
      }
    } catch (e) {}
  }

  const originalFetch = window.fetch;
  window.fetch = async function (resource, options = {}) {
    const url = typeof resource === 'string' ? resource : resource.url;

    if (url && (url.includes('api/login.php') || url.endsWith('/api/login.php'))) {
      const body = options.body ? JSON.parse(options.body) : {};
      const identifier = (body.identifier || '').trim().toLowerCase();
      const password = body.password || '';

      const users = getStoredUsers();
      const matched = users.find(u => 
        (u.email.toLowerCase() === identifier || u.phone === identifier) && u.password === password
      );

      if (matched) {
        const safeUser = {
          id: matched.id,
          name: matched.name,
          email: matched.email,
          phone: matched.phone,
          role: matched.role || 'user',
          created_at: matched.created_at,
          last_login: new Date().toISOString()
        };
        setCurrentUser(safeUser);
        return new Response(JSON.stringify({
          success: true,
          message: 'Login berhasil.',
          user: safeUser
        }), { status: 200, headers: { 'Content-Type': 'application/json' } });
      } else {
        return new Response(JSON.stringify({
          success: false,
          message: 'Email atau password salah. Silakan coba lagi.'
        }), { status: 401, headers: { 'Content-Type': 'application/json' } });
      }
    }

    if (url && (url.includes('api/register.php') || url.endsWith('/api/register.php'))) {
      const body = options.body ? JSON.parse(options.body) : {};
      const name = (body.name || '').trim();
      const email = (body.email || '').trim().toLowerCase();
      const phone = (body.phone || '').trim();
      const password = body.password || '';

      const users = getStoredUsers();
      if (users.some(u => u.email.toLowerCase() === email)) {
        return new Response(JSON.stringify({
          success: false,
          message: 'Email ini sudah terdaftar. Silakan masuk atau gunakan email lain.'
        }), { status: 422, headers: { 'Content-Type': 'application/json' } });
      }

      const newUser = {
        id: Date.now(),
        name: name,
        email: email,
        phone: phone,
        password: password,
        role: 'user',
        created_at: new Date().toISOString(),
        last_login: new Date().toISOString()
      };
      users.push(newUser);
      saveStoredUsers(users);

      return new Response(JSON.stringify({
        success: true,
        message: 'Akun berhasil dibuat. Silakan masuk.',
        user: {
          id: newUser.id,
          name: newUser.name,
          email: newUser.email
        }
      }), { status: 201, headers: { 'Content-Type': 'application/json' } });
    }

    if (url && (url.includes('api/session.php') || url.endsWith('/api/session.php'))) {
      const user = getCurrentUser();
      if (user) {
        return new Response(JSON.stringify({
          success: true,
          user: user
        }), { status: 200, headers: { 'Content-Type': 'application/json' } });
      } else {
        return new Response(JSON.stringify({
          success: false,
          message: 'Belum terautentikasi'
        }), { status: 401, headers: { 'Content-Type': 'application/json' } });
      }
    }

    if (url && (url.includes('api/logout.php') || url.endsWith('/api/logout.php'))) {
      setCurrentUser(null);
      return new Response(JSON.stringify({
        success: true,
        message: 'Logout berhasil'
      }), { status: 200, headers: { 'Content-Type': 'application/json' } });
    }

    if (url && (url.includes('api/public-data.php') || url.endsWith('/api/public-data.php'))) {
      return new Response(JSON.stringify({
        success: true,
        data: []
      }), { status: 200, headers: { 'Content-Type': 'application/json' } });
    }

    return originalFetch.apply(this, arguments);
  };

  getStoredUsers();
})(window);
