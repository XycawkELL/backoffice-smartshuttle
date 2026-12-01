(function (window, document) {
  'use strict';

  /* ── Endpoint API ─────────────────────────── */
  const API_REGISTER = 'api/register.php';

  /* ── Elemen DOM ───────────────────────────── */
  const form            = document.getElementById('register-form');
  const nameInput       = document.getElementById('register-name');
  const emailInput      = document.getElementById('register-email');
  const phoneInput      = document.getElementById('register-phone');
  const passwordInput   = document.getElementById('register-password');
  const confirmInput    = document.getElementById('register-confirm');
  const agreeInput      = document.getElementById('register-agree');
  const pwToggle        = document.getElementById('register-password-toggle');
  const cfToggle        = document.getElementById('register-confirm-toggle');
  const submitBtn       = document.getElementById('register-submit');
  const submitText      = document.getElementById('register-submit-text');
  const alertBox        = document.getElementById('register-alert');
  const alertText       = document.getElementById('register-alert-text');

  const nameError       = document.getElementById('register-name-error');
  const emailError      = document.getElementById('register-email-error');
  const phoneError      = document.getElementById('register-phone-error');
  const passwordError   = document.getElementById('register-password-error');
  const confirmError    = document.getElementById('register-confirm-error');
  const agreeError      = document.getElementById('register-agree-error');

  if (!form) return;

  let submitting = false;

  /* ── Helper: Error field ──────────────────── */
  function setError(input, errorEl, msg) {
    input.setAttribute('aria-invalid', 'true');
    errorEl.textContent = msg;
    errorEl.hidden = false;
  }

  function clearError(input, errorEl) {
    input.removeAttribute('aria-invalid');
    errorEl.textContent = '';
    errorEl.hidden = true;
  }

  /* ── Helper: Alert box ────────────────────── */
  function showAlert(msg, tone) {
    if (!alertText) return;
    alertText.textContent = msg;
    alertBox.classList.toggle('is-warning', tone === 'warning');
    alertBox.classList.toggle('is-error',   tone === 'error');
    alertBox.hidden = false;
    alertBox.focus({ preventScroll: false });
  }

  function getConnectionErrorMessage() {
    if (window.location.protocol === 'file:') {
      return 'Halaman dibuka langsung sebagai file. Jalankan Apache dan MySQL di XAMPP, lalu buka http://localhost/bus/register.html.';
    }
    return 'Tidak dapat terhubung ke API. Pastikan Apache dan MySQL XAMPP berjalan, lalu buka halaman melalui http://localhost/bus/register.html.';
  }

  function hideAlert() {
    alertBox.hidden = true;
    alertBox.classList.remove('is-warning', 'is-error');
    if (alertText) alertText.textContent = '';
  }

  /* ── Helper: Password toggle ──────────────── */
  function makeToggle(btn, input) {
    if (!btn || !input) return;
    btn.addEventListener('click', function () {
      const show = input.type === 'password';
      input.type = show ? 'text' : 'password';
      btn.setAttribute('aria-pressed', show ? 'true' : 'false');
      btn.setAttribute('aria-label', show ? 'Sembunyikan password' : 'Tampilkan password');
      input.focus({ preventScroll: true });
    });
  }

  makeToggle(pwToggle, passwordInput);
  makeToggle(cfToggle, confirmInput);

  /* ── Strength meter ───────────────────────── */
  function getStrength(val) {
    let score = 0;
    if (val.length >= 8)                   score++;
    if (val.length >= 12)                  score++;
    if (/[A-Z]/.test(val))                 score++;
    if (/[0-9]/.test(val))                 score++;
    if (/[^A-Za-z0-9]/.test(val))         score++;
    if (score <= 1) return { level: 0, label: 'Lemah',  cls: 'is-weak'   };
    if (score <= 2) return { level: 1, label: 'Cukup',  cls: 'is-fair'   };
    if (score <= 3) return { level: 2, label: 'Bagus',  cls: 'is-good'   };
    return                 { level: 3, label: 'Kuat',   cls: 'is-strong'  };
  }

  /* Inject strength bar */
  const strengthWrap = document.createElement('div');
  strengthWrap.className = 'register-strength';
  strengthWrap.setAttribute('aria-hidden', 'true');
  strengthWrap.innerHTML =
    '<div class="register-strength__bars">' +
      '<span class="register-strength__bar" data-bar="0"></span>' +
      '<span class="register-strength__bar" data-bar="1"></span>' +
      '<span class="register-strength__bar" data-bar="2"></span>' +
      '<span class="register-strength__bar" data-bar="3"></span>' +
    '</div>' +
    '<span class="register-strength__label"></span>';

  if (passwordInput && passwordError) {
    passwordInput.closest('.login-field').insertBefore(strengthWrap, passwordError);
  }

  const strengthBars  = strengthWrap.querySelectorAll('[data-bar]');
  const strengthLabel = strengthWrap.querySelector('.register-strength__label');

  function updateStrength(val) {
    if (!val) {
      strengthBars.forEach(b => { b.className = 'register-strength__bar'; });
      if (strengthLabel) { strengthLabel.textContent = ''; strengthLabel.className = 'register-strength__label'; }
      return;
    }
    const s = getStrength(val);
    strengthBars.forEach((b, i) => {
      b.className = 'register-strength__bar' + (i <= s.level ? ' ' + s.cls : '');
    });
    if (strengthLabel) {
      strengthLabel.textContent = s.label;
      strengthLabel.className = 'register-strength__label ' + s.cls;
    }
  }

  if (passwordInput) {
    passwordInput.addEventListener('input', () => updateStrength(passwordInput.value));
  }

  /* ── Validasi sisi client ─────────────────── */
  const EMAIL_RE = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;
  const PHONE_RE = /^(\+62|62|0)[0-9]{8,13}$/;

  function validateClient() {
    const name     = nameInput     ? nameInput.value.trim()                   : '';
    const email    = emailInput    ? emailInput.value.trim().toLowerCase()    : '';
    const phone    = phoneInput    ? phoneInput.value.trim().replace(/\s/g,'') : '';
    const password = passwordInput ? passwordInput.value                       : '';
    const confirm  = confirmInput  ? confirmInput.value                        : '';
    const agreed   = agreeInput    ? agreeInput.checked                        : false;

    clearError(nameInput,     nameError);
    clearError(emailInput,    emailError);
    clearError(phoneInput,    phoneError);
    clearError(passwordInput, passwordError);
    clearError(confirmInput,  confirmError);
    if (agreeError) { agreeError.hidden = true; agreeError.textContent = ''; }

    let first = null;

    if (name.length < 2) {
      setError(nameInput, nameError, name ? 'Nama terlalu pendek, minimal 2 karakter.' : 'Masukkan nama lengkap Anda.');
      first = first || nameInput;
    }
    if (!EMAIL_RE.test(email)) {
      setError(emailInput, emailError, email ? 'Format email tidak valid.' : 'Masukkan alamat email Anda.');
      first = first || emailInput;
    }
    if (!PHONE_RE.test(phone)) {
      setError(phoneInput, phoneError, phone ? 'Format nomor tidak valid. Contoh: 08123456789.' : 'Masukkan nomor telepon Anda.');
      first = first || phoneInput;
    }
    if (password.length < 8) {
      setError(passwordInput, passwordError, password ? 'Password minimal 8 karakter.' : 'Masukkan password.');
      first = first || passwordInput;
    }
    if (!confirm || confirm !== password) {
      setError(confirmInput, confirmError, confirm ? 'Konfirmasi password tidak cocok.' : 'Ulangi password Anda.');
      first = first || confirmInput;
    }
    if (!agreed) {
      agreeError.textContent = 'Anda harus menyetujui Syarat & Ketentuan.';
      agreeError.hidden = false;
      first = first || agreeInput;
    }

    return { valid: !first, first };
  }

  /* ── Loading state ────────────────────────── */
  function setLoading(on) {
    submitting = on;
    submitBtn.disabled = on;
    submitBtn.classList.toggle('is-loading', on);
    submitBtn.setAttribute('aria-busy', on ? 'true' : 'false');
    if (submitText) submitText.textContent = on ? 'Mendaftarkan...' : 'Buat Akun';
  }

  /* ── Tampil sukses → redirect ke login ───── */
  function showSuccess(userName) {
    const card = form.closest('.login-card');
    if (!card) { window.location.href = 'login.html'; return; }

    card.innerHTML =
      '<div class="register-success">' +
        '<span class="register-success__icon">' +
          '<svg viewBox="0 0 24 24" aria-hidden="true">' +
            '<path d="M20 6 9 17l-5-5"></path>' +
          '</svg>' +
        '</span>' +
        '<h2 class="register-success__title">Selamat, ' + escapeHtml(userName) + '!</h2>' +
        '<p class="register-success__description">Akun Anda berhasil dibuat. Silakan masuk menggunakan email dan password yang sudah Anda daftarkan.</p>' +
        '<a class="register-success__cta" href="login.html">' +
          '<svg viewBox="0 0 24 24" aria-hidden="true"><path d="M15 3h4a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2h-4"></path><polyline points="10 17 15 12 10 7"></polyline><line x1="15" y1="12" x2="3" y2="12"></line></svg>' +
          'Masuk Sekarang' +
        '</a>' +
      '</div>';
  }

  function escapeHtml(str) {
    return str.replace(/[&<>"']/g, m => ({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[m]));
  }

  /* ── Apply server errors ke field ─────────── */
  function applyServerErrors(errors) {
    const map = {
      name:     [nameInput,     nameError],
      email:    [emailInput,    emailError],
      phone:    [phoneInput,    phoneError],
      password: [passwordInput, passwordError],
      confirm:  [confirmInput,  confirmError],
    };
    let first = null;
    for (const [field, msg] of Object.entries(errors || {})) {
      if (msg && map[field]) {
        setError(map[field][0], map[field][1], msg);
        first = first || map[field][0];
      }
    }
    if (first) first.focus();
  }

  /* ── Submit handler ───────────────────────── */
  form.addEventListener('submit', async function (e) {
    e.preventDefault();
    if (submitting) return;

    hideAlert();
    const result = validateClient();
    if (!result.valid) {
      result.first.focus();
      return;
    }

    setLoading(true);

    try {
      const res = await fetch(API_REGISTER, {
        method:  'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          name:     nameInput.value.trim(),
          email:    emailInput.value.trim().toLowerCase(),
          phone:    phoneInput.value.trim().replace(/\s/g, ''),
          password: passwordInput.value,
          confirm:  confirmInput.value,
        }),
      });

      const data = await res.json();

      if (res.ok && data.success) {
        showSuccess(data.user?.name || nameInput.value.trim());
      } else if (res.status === 422 && data.errors) {
        applyServerErrors(data.errors);
        showAlert(data.message || 'Data tidak valid, periksa kembali isian Anda.', 'warning');
        setLoading(false);
      } else if (res.status === 409) {
        applyServerErrors(data.errors || {});
        showAlert(data.message, 'warning');
        setLoading(false);
      } else {
        showAlert(data.message || 'Terjadi kesalahan. Silakan coba lagi.', 'error');
        setLoading(false);
      }
    } catch (err) {
      showAlert(getConnectionErrorMessage(), 'error');
      setLoading(false);
    }
  });

  /* ── Clear error on input ─────────────────── */
  [[nameInput, nameError], [emailInput, emailError], [phoneInput, phoneError],
   [passwordInput, passwordError], [confirmInput, confirmError]].forEach(function (pair) {
    if (pair[0]) {
      pair[0].addEventListener('input', function () {
        clearError(pair[0], pair[1]);
        hideAlert();
      });
    }
  });

  if (agreeInput) {
    agreeInput.addEventListener('change', function () {
      agreeError.hidden = true;
      agreeError.textContent = '';
    });
  }

  /* ── Syarat & Ketentuan notice ────────────── */
  const termsBtn = document.querySelector('.register-terms-link');
  if (termsBtn) {
    termsBtn.addEventListener('click', function () {
      showAlert('Syarat & Ketentuan SmartShuttle: Anda setuju untuk menggunakan layanan ini dengan itikad baik dan tidak menyalahgunakan sistem pemesanan tiket.', 'warning');
    });
  }

})(window, document);
