(function (window, document) {
  'use strict';

  const message = document.getElementById('admin-message');
  const refreshButton = document.getElementById('admin-refresh');
  const logoutButton = document.getElementById('admin-logout');
  const formatMoney = new Intl.NumberFormat('id-ID');
  let loading = false;
  let usersTimer = 0;
  let bookingsTimer = 0;

  function showMessage(text, showXamppLink) {
    message.replaceChildren(document.createTextNode(text));
    if (showXamppLink) {
      message.appendChild(document.createTextNode(' '));
      const link = document.createElement('a');
      link.href = 'http://localhost/bus/admin.html';
      link.textContent = 'Buka panel admin melalui XAMPP.';
      message.appendChild(link);
    }
    message.hidden = !text;
  }

  async function readResponse(response) {
    const body = await response.text();
    try {
      return JSON.parse(body);
    } catch (error) {
      if (body.trimStart().startsWith('<?php') || /^<!doctype html|^<html/i.test(body.trimStart())) {
        const apiError = new Error('Server preview tidak menjalankan PHP. Gunakan Apache/XAMPP.');
        apiError.requiresXampp = true;
        throw apiError;
      }
      throw new Error('Server mengirim respons yang tidak valid. Pastikan API PHP di Apache berjalan.');
    }
  }

  async function api(url, body) {
    const options = { credentials: 'same-origin', cache: 'no-store' };
    if (body) {
      options.method = 'POST';
      options.headers = { 'Content-Type': 'application/json' };
      options.body = JSON.stringify(body);
    }
    const response = await fetch(url, options);
    const result = await readResponse(response);
    if (response.status === 401) {
      window.location.replace('login.html');
    } else if (response.status === 403) {
      window.location.replace('index.html');
    }
    if (!response.ok || !result.success) {
      throw new Error(result.message || 'Permintaan admin gagal.');
    }
    return result;
  }

  function formatDate(value) {
    if (!value) {
      return 'Belum pernah';
    }
    const date = new Date(String(value).replace(' ', 'T'));
    return Number.isNaN(date.getTime())
      ? 'â€”'
      : date.toLocaleString('id-ID', { dateStyle: 'medium', timeStyle: 'short' });
  }

  function textCell(row, value) {
    const cell = document.createElement('td');
    cell.textContent = value === null || value === undefined || value === '' ? 'â€”' : String(value);
    row.appendChild(cell);
    return cell;
  }

  function emptyRow(tbody, columns, text) {
    tbody.replaceChildren();
    const row = document.createElement('tr');
    const cell = document.createElement('td');
    cell.colSpan = columns;
    cell.className = 'admin-table__empty';
    cell.textContent = text;
    row.appendChild(cell);
    tbody.appendChild(row);
  }

  function actionButton(label, action, id) {
    const button = document.createElement('button');
    button.type = 'button';
    button.className = 'admin-button admin-button--primary admin-button--small';
    button.dataset.adminAction = action;
    button.dataset.id = String(id);
    button.textContent = label;
    return button;
  }

  function selectControl(options, value, label) {
    const select = document.createElement('select');
    select.className = 'admin-control';
    select.setAttribute('aria-label', label);
    options.forEach(function (option) {
      const item = document.createElement('option');
      item.value = option.value;
      item.textContent = option.label;
      item.selected = option.value === value;
      select.appendChild(item);
    });
    return select;
  }

  function renderOverviewUsers(users) {
    const tbody = document.getElementById('admin-users');
    tbody.replaceChildren();
    if (!users.length) {
      emptyRow(tbody, 5, 'Belum ada akun terdaftar.');
      return;
    }
    users.forEach(function (user) {
      const row = document.createElement('tr');
      textCell(row, user.name);
      textCell(row, user.email);
      const roleCell = document.createElement('td');
      const badge = document.createElement('span');
      badge.className = user.role === 'admin' ? 'admin-role admin-role--admin' : 'admin-role';
      badge.textContent = user.role === 'admin' ? 'Admin' : 'User';
      roleCell.appendChild(badge);
      row.appendChild(roleCell);
      textCell(row, formatDate(user.created_at));
      textCell(row, formatDate(user.last_login));
      tbody.appendChild(row);
    });
  }

  function renderManagedUsers(users) {
    const tbody = document.getElementById('admin-user-management');
    tbody.replaceChildren();
    if (!users.length) {
      emptyRow(tbody, 5, 'Akun tidak ditemukan.');
      return;
    }
    const currentEmail = document.getElementById('admin-identity').textContent.split(' Â· ').pop();
    users.forEach(function (user) {
      const row = document.createElement('tr');
      row.dataset.userId = String(user.id);
      const isCurrentAdmin = user.email === currentEmail;
      row.dataset.self = String(isCurrentAdmin);
      textCell(row, user.name);
      textCell(row, user.email);
      const roleCell = document.createElement('td');
      const roleControl = selectControl([
        { value: 'user', label: 'User' },
        { value: 'admin', label: 'Admin' }
      ], user.role, `Peran ${user.email}`);
      roleControl.disabled = isCurrentAdmin;
      roleCell.appendChild(roleControl);
      row.appendChild(roleCell);
      const activeCell = document.createElement('td');
      const activeLabel = document.createElement('label');
      activeLabel.className = 'admin-checkbox';
      const active = document.createElement('input');
      active.type = 'checkbox';
      active.checked = Boolean(Number(user.is_active));
      active.setAttribute('aria-label', `Akun aktif ${user.email}`);
      active.disabled = isCurrentAdmin;
      activeLabel.append(active, document.createTextNode(active.checked ? 'Aktif' : 'Nonaktif'));
      active.addEventListener('change', function () {
        activeLabel.lastChild.textContent = active.checked ? 'Aktif' : 'Nonaktif';
      });
      activeCell.appendChild(activeLabel);
      row.appendChild(activeCell);
      const actionCell = document.createElement('td');
      actionCell.className = 'admin-actions';
      const saveButton = actionButton('Simpan', 'save-user', user.id);
      const deleteButton = actionButton('Hapus', 'delete-user', user.id);
      deleteButton.classList.add('admin-button--danger');
      if (isCurrentAdmin) {
        saveButton.disabled = true;
        saveButton.title = 'Peran dan status akun admin yang sedang digunakan tidak dapat diubah.';
        deleteButton.disabled = true;
        deleteButton.title = 'Akun admin yang sedang digunakan tidak dapat dihapus.';
      }
      actionCell.append(saveButton, deleteButton);
      row.appendChild(actionCell);
      tbody.appendChild(row);
    });
  }

  function renderDeletedUsers(users) {
    const tbody = document.getElementById('admin-deleted-user-management');
    tbody.replaceChildren();
    if (!users.length) {
      emptyRow(tbody, 5, 'Tidak ada akun terhapus.');
      return;
    }
    users.forEach(function (user) {
      const row = document.createElement('tr');
      textCell(row, user.name);
      textCell(row, user.email);
      const roleCell = document.createElement('td');
      const badge = document.createElement('span');
      badge.className = user.role === 'admin' ? 'admin-role admin-role--admin' : 'admin-role';
      badge.textContent = user.role === 'admin' ? 'Admin' : 'User';
      roleCell.appendChild(badge);
      row.appendChild(roleCell);
      textCell(row, formatDate(user.deleted_at));
      const actionCell = document.createElement('td');
      actionCell.className = 'admin-actions';
      const restoreButton = actionButton('Pulihkan', 'restore-user', user.id);
      const purgeButton = actionButton('Hapus permanen', 'purge-user', user.id);
      purgeButton.classList.add('admin-button--danger');
      actionCell.append(restoreButton, purgeButton);
      row.appendChild(actionCell);
      tbody.appendChild(row);
    });
  }

  function renderBookings(bookings) {
    const tbody = document.getElementById('admin-booking-management');
    tbody.replaceChildren();
    if (!bookings.length) {
      emptyRow(tbody, 7, 'Belum ada pesanan tersimpan di database.');
      return;
    }
    bookings.forEach(function (booking) {
      const row = document.createElement('tr');
      row.dataset.bookingCode = booking.code;
      const accountCell = document.createElement('td');
      const code = document.createElement('strong');
      code.textContent = booking.code;
      const owner = document.createElement('small');
      owner.className = 'admin-cell-subtitle';
      owner.textContent = booking.accountName + (booking.accountEmail ? ` Â· ${booking.accountEmail}` : '');
      accountCell.append(code, owner);
      row.appendChild(accountCell);
      textCell(row, booking.route);
      textCell(row, booking.travelDate);
      textCell(row, `Rp${formatMoney.format(Number(booking.total) || 0)}`);
      const statusCell = document.createElement('td');
      statusCell.appendChild(selectControl([
        { value: 'Terjadwal', label: 'Terjadwal' },
        { value: 'Berlangsung', label: 'Berlangsung' },
        { value: 'Selesai', label: 'Selesai' },
        { value: 'Dibatalkan', label: 'Dibatalkan' }
      ], booking.status, `Status perjalanan ${booking.code}`));
      row.appendChild(statusCell);
      textCell(row, booking.paymentStatus || 'â€”');
      const actionCell = document.createElement('td');
      actionCell.className = 'admin-actions';
      actionCell.appendChild(actionButton('Simpan', 'save-booking', booking.code));
      row.appendChild(actionCell);
      tbody.appendChild(row);
    });
  }

  function renderReport(result) {
    const fields = {
      'report-total': result.bookings.total,
      'report-scheduled': result.bookings.scheduled,
      'report-progress': result.bookings.inProgress,
      'report-completed': result.bookings.completed,
      'report-cancelled': result.bookings.cancelled,
      'report-gross': `Rp${formatMoney.format(result.bookings.gross)}`,
      'report-active-users': result.accounts.active,
      'report-deleted-users': result.accounts.deleted || 0,
      'report-total-users': result.accounts.total
    };
    Object.keys(fields).forEach(function (id) {
      document.getElementById(id).textContent = String(fields[id]);
    });
  }

  function renderAudit(events) {
    const tbody = document.getElementById('admin-audit-log');
    tbody.replaceChildren();
    if (!events.length) {
      emptyRow(tbody, 5, 'Belum ada perubahan admin.');
      return;
    }
    events.forEach(function (event) {
      const row = document.createElement('tr');
      textCell(row, formatDate(event.created_at));
      textCell(row, `${event.admin_name || 'Admin'} Â· ${event.admin_email || ''}`);
      textCell(row, event.action);
      textCell(row, `${event.entity_type} Â· ${event.entity_id}`);
      let details = event.details;
      try {
        details = JSON.stringify(JSON.parse(details));
      } catch (error) {
        details = String(details);
      }
      textCell(row, details);
      tbody.appendChild(row);
    });
  }

  async function loadDashboard() {
    const result = await api('api/admin/dashboard.php');
    document.getElementById('admin-identity').textContent = `${result.admin.name} Â· ${result.admin.email}`;
    document.getElementById('admin-total').textContent = String(result.stats.totalUsers);
    document.getElementById('admin-members').textContent = String(result.stats.members);
    document.getElementById('admin-admins').textContent = String(result.stats.admins);
    document.getElementById('admin-deleted').textContent = String(result.stats.deleted || 0);
    document.getElementById('admin-users-caption').textContent =
      `Menampilkan ${result.users.length} dari ${result.stats.totalUsers} akun terbaru.`;
    renderOverviewUsers(result.users);
  }

  async function loadView(view) {
    const result = await api(`api/admin/manage.php?view=${encodeURIComponent(view)}`);
    if (view === 'users') {
      renderManagedUsers(result.users);
    } else if (view === 'deleted_users') {
      renderDeletedUsers(result.users);
    } else if (view === 'bookings') {
      renderBookings(result.bookings);
    } else if (view === 'reports') {
      renderReport(result);
    } else if (view === 'audit') {
      renderAudit(result.events);
    }
  }

  async function refreshAll() {
    if (loading) {
      return;
    }
    loading = true;
    refreshButton.disabled = true;
    showMessage('');
    try {
      await Promise.all([
        loadDashboard(),
        loadView('users'),
        loadView('deleted_users'),
        loadView('bookings'),
        loadView('reports'),
        loadView('audit')
      ]);
    } catch (error) {
      showMessage(error.message || 'Tidak dapat memuat data admin. Pastikan Apache dan MySQL berjalan.', Boolean(error.requiresXampp));
    } finally {
      loading = false;
      refreshButton.disabled = false;
    }
  }

  async function saveAction(button) {
    const action = button.dataset.adminAction;
    const row = button.closest('tr');
    if (action === 'delete-user') {
      const email = row?.children[1]?.textContent?.trim() || 'akun ini';
      if (!window.confirm(`Hapus akun ${email}? Pesanan milik akun ini akan dihapus. Akun masih bisa dipulihkan admin, tetapi pesanan lama tidak dapat dikembalikan otomatis.`)) {
        return;
      }
    }
    if (action === 'purge-user') {
      const email = row?.children[1]?.textContent?.trim() || 'akun ini';
      if (!window.confirm(`Hapus permanen akun ${email}? Akun akan dihapus dari database dan tidak bisa dipulihkan.`)) {
        return;
      }
    }
    button.disabled = true;
    showMessage('');
    try {
      if (action === 'save-user') {
        await api('api/admin/manage.php', {
          action: 'update_user',
          id: Number(button.dataset.id),
          role: row.querySelector('select').value,
          is_active: row.querySelector('input[type="checkbox"]').checked
        });
        await Promise.all([loadDashboard(), loadView('users'), loadView('reports')]);
      } else if (action === 'delete-user') {
        await api('api/admin/manage.php', {
          action: 'delete_user',
          id: Number(button.dataset.id)
        });
        await Promise.all([loadDashboard(), loadView('users'), loadView('deleted_users'), loadView('bookings'), loadView('reports'), loadView('audit')]);
      } else if (action === 'restore-user') {
        await api('api/admin/manage.php', {
          action: 'restore_user',
          id: Number(button.dataset.id)
        });
        await Promise.all([loadDashboard(), loadView('users'), loadView('deleted_users'), loadView('reports'), loadView('audit')]);
      } else if (action === 'purge-user') {
        await api('api/admin/manage.php', {
          action: 'purge_user',
          id: Number(button.dataset.id)
        });
        await Promise.all([loadDashboard(), loadView('users'), loadView('deleted_users'), loadView('reports'), loadView('audit')]);
      } else if (action === 'save-booking') {
        await api('api/admin/manage.php', {
          action: 'update_booking_status',
          code: button.dataset.id,
          status: row.querySelector('select').value
        });
        await Promise.all([loadView('bookings'), loadView('reports'), loadView('audit')]);
      }
      showMessage('Perubahan berhasil disimpan.');
    } catch (error) {
      showMessage(error.message || 'Perubahan tidak dapat disimpan.', Boolean(error.requiresXampp));
    } finally {
      button.disabled = false;
    }
  }

  function switchView(view) {
    document.querySelectorAll('[data-admin-panel]').forEach(function (panel) {
      panel.hidden = panel.id !== `admin-view-${view}`;
    });
    document.querySelectorAll('[data-admin-view]').forEach(function (tab) {
      const selected = tab.dataset.adminView === view;
      tab.classList.toggle('is-active', selected);
      tab.setAttribute('aria-current', selected ? 'page' : 'false');
    });
    if (['users', 'deleted_users', 'bookings', 'reports', 'audit'].includes(view)) {
      loadView(view).catch(function (error) {
        showMessage(error.message || 'Data panel gagal dimuat.', Boolean(error.requiresXampp));
      });
    }
  }

  async function logout() {
    logoutButton.disabled = true;
    try {
      const response = await fetch('api/logout.php', {
        method: 'POST',
        credentials: 'same-origin'
      });
      const result = await readResponse(response);
      if (!response.ok || !result.success) {
        throw new Error(result.message || 'Gagal keluar dari akun.');
      }
      window.localStorage.removeItem('smartshuttle.user.v1');
      window.location.replace('login.html');
    } catch (error) {
      showMessage(error.message || 'Tidak dapat terhubung ke server untuk keluar.', Boolean(error.requiresXampp));
      logoutButton.disabled = false;
    }
  }

  document.querySelectorAll('[data-admin-view]').forEach(function (tab) {
    tab.addEventListener('click', function () {
      switchView(tab.dataset.adminView);
    });
  });
  document.body.addEventListener('click', function (event) {
    const button = event.target.closest('[data-admin-action]');
    if (button) {
      saveAction(button);
    }
  });
  document.getElementById('admin-user-search').addEventListener('input', function (event) {
    window.clearTimeout(usersTimer);
    usersTimer = window.setTimeout(function () {
      const query = encodeURIComponent(event.target.value.trim());
      api(`api/admin/manage.php?view=users&q=${query}`)
        .then((result) => renderManagedUsers(result.users))
        .catch((error) => showMessage(error.message));
      api(`api/admin/manage.php?view=deleted_users&q=${query}`)
        .then((result) => renderDeletedUsers(result.users))
        .catch((error) => showMessage(error.message));
    }, 250);
  });
  document.getElementById('admin-create-user-form').addEventListener('submit', async function (event) {
    event.preventDefault();
    const form = event.currentTarget;
    const submitBtn = form.querySelector('button[type="submit"]');
    const fd = new FormData(form);
    submitBtn.disabled = true;
    showMessage('');
    try {
      const result = await api('api/admin/manage.php', {
        action: 'create_user',
        name: String(fd.get('name') || '').trim(),
        email: String(fd.get('email') || '').trim(),
        phone: String(fd.get('phone') || '').trim(),
        password: String(fd.get('password') || ''),
        role: String(fd.get('role') || 'user'),
        is_active: fd.get('is_active') === 'on'
      });
      form.reset();
      form.querySelector('[name="is_active"]').checked = true;
      showMessage(result.message || 'Akun berhasil dibuat.');
      await Promise.all([loadDashboard(), loadView('users'), loadView('reports'), loadView('audit')]);
    } catch (error) {
      showMessage(error.message || 'Akun tidak dapat dibuat.', Boolean(error.requiresXampp));
    } finally {
      submitBtn.disabled = false;
    }
  });
  document.getElementById('admin-booking-search').addEventListener('input', function (event) {
    window.clearTimeout(bookingsTimer);
    bookingsTimer = window.setTimeout(function () {
      const query = encodeURIComponent(event.target.value.trim());
      api(`api/admin/manage.php?view=bookings&q=${query}`)
        .then((result) => renderBookings(result.bookings))
        .catch((error) => showMessage(error.message));
    }, 250);
  });
  // schedule admin UI removed by request

  // schedule admin UI removed by request
  refreshButton.addEventListener('click', refreshAll);
  logoutButton.addEventListener('click', logout);
  refreshAll();
})(window, document);




