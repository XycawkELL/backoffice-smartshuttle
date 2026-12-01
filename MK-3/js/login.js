(function (window, document) {
  'use strict';

  /* ── Endpoint API ─────────────────────────── */
  const API_LOGIN  = 'api/login.php';
  const API_PASSWORD_RESET = 'api/password-reset.php';
  const REMEMBER_KEY = 'smartshuttle.login.identifier.v1';
  const USER_KEY     = 'smartshuttle.user.v1';
  const SUBMIT_DELAY   = 650;

  const form            = document.getElementById('login-form');
  const identifier      = document.getElementById('login-identifier');
  const password        = document.getElementById('login-password');
  const remember        = document.getElementById('login-remember');
  const passwordToggle  = document.getElementById('login-password-toggle');
  const submit          = document.getElementById('login-submit');
  const submitText      = document.getElementById('login-submit-text');
  const alertBox        = document.getElementById('login-alert');
  const alertText       = document.getElementById('login-alert-text');
  const identifierError = document.getElementById('login-identifier-error');
  const passwordError   = document.getElementById('login-password-error');
  const loginTitle      = document.getElementById('login-title');
  const loginDescription = document.querySelector('.login-card__description');
  const loginOptions    = document.querySelector('.login-options');
  const loginDivider    = document.querySelector('.login-divider');
  const loginRegister   = document.querySelector('.login-register');
  const resetToggle     = document.getElementById('login-forgot-toggle');
  const resetPanel      = document.getElementById('login-reset-panel');
  const resetTitle      = document.getElementById('login-reset-title');
  const resetDescription = document.getElementById('login-reset-description');
  const resetRequestForm = document.getElementById('login-reset-request-form');
  const resetCompleteForm = document.getElementById('login-reset-complete-form');
  const resetEmail      = document.getElementById('login-reset-email');
  const resetCode       = document.getElementById('login-reset-code');
  const resetPassword   = document.getElementById('login-reset-password');
  const resetConfirm    = document.getElementById('login-reset-confirm');
  const resetRequestSubmit = document.getElementById('login-reset-request-submit');
  const resetRequestSubmitText = document.getElementById('login-reset-request-submit-text');
  const resetCompleteSubmit = document.getElementById('login-reset-complete-submit');
  const resetCompleteSubmitText = document.getElementById('login-reset-complete-submit-text');
  const resetBack       = document.getElementById('login-reset-back');

  if (!form || !identifier || !password || !remember || !passwordToggle || !submit || !alertBox) {
    return;
  }
  if (!loginTitle || !loginDescription || !resetToggle || !resetPanel || !resetTitle
    || !resetDescription || !resetRequestForm || !resetCompleteForm || !resetEmail
    || !resetCode || !resetPassword || !resetConfirm || !resetRequestSubmit
    || !resetRequestSubmitText || !resetCompleteSubmit || !resetCompleteSubmitText || !resetBack) {
    return;
  }

  let submitting = false;
  let resetSubmitting = false;

  /* ── localStorage helpers ─────────────────── */
  function readRememberedIdentifier() {
    try { return window.localStorage.getItem(REMEMBER_KEY) || ''; } catch { return ''; }
  }

  function saveRememberedIdentifier(value) {
    try {
      if (value) window.localStorage.setItem(REMEMBER_KEY, value);
      else        window.localStorage.removeItem(REMEMBER_KEY);
    } catch { /* noop */ }
  }

  function saveUser(user) {
    try { window.localStorage.setItem(USER_KEY, JSON.stringify(user)); } catch { /* noop */ }
  }

  /* ── Field error helpers ──────────────────── */
  function setFieldError(input, errorElement, message) {
    input.setAttribute('aria-invalid', 'true');
    errorElement.textContent = message;
    errorElement.hidden = false;
  }

  function clearFieldError(input, errorElement) {
    input.removeAttribute('aria-invalid');
    errorElement.textContent = '';
    errorElement.hidden = true;
  }

  /* ── Alert helpers ────────────────────────── */
  function hideAlert() {
    alertBox.hidden = true;
    alertBox.classList.remove('is-warning', 'is-error');
    if (alertText) alertText.textContent = '';
  }

  function showAlert(message, tone) {
    if (!alertText) return;
    alertText.textContent = message;
    alertBox.classList.toggle('is-warning', tone === 'warning');
    alertBox.classList.toggle('is-error',   tone === 'error');
    alertBox.hidden = false;
    alertBox.focus({ preventScroll: false });
  }

  function showResetView() {
    hideAlert();
    form.hidden = true;
    if (loginOptions) loginOptions.hidden = true;
    if (loginDivider) loginDivider.hidden = true;
    if (loginRegister) loginRegister.hidden = true;
    resetPanel.hidden = false;
    loginTitle.textContent = 'Lupa Kata Sandi?';
    loginDescription.textContent = 'Verifikasi email Anda untuk membuat kata sandi baru.';
    resetEmail.value = identifier.value.trim();
    resetRequestForm.hidden = false;
    resetCompleteForm.hidden = true;
    resetCode.value = '';
    resetPassword.value = '';
    resetConfirm.value = '';
    resetEmail.focus();
  }

  function showLoginView() {
    hideAlert();
    resetPanel.hidden = true;
    form.hidden = false;
    if (loginOptions) loginOptions.hidden = false;
    if (loginDivider) loginDivider.hidden = false;
    if (loginRegister) loginRegister.hidden = false;
    loginTitle.textContent = 'Selamat Datang Kembali';
    loginDescription.textContent = 'Masuk ke akun Anda untuk melanjutkan perjalanan bersama SmartShuttle.';
    resetRequestForm.hidden = false;
    resetCompleteForm.hidden = true;
    resetCode.value = '';
    resetPassword.value = '';
    resetConfirm.value = '';
  }

  function setResetLoading(button, text, isLoading, idleLabel, loadingLabel) {
    button.disabled = isLoading;
    button.classList.toggle('is-loading', isLoading);
    button.setAttribute('aria-busy', isLoading ? 'true' : 'false');
    text.textContent = isLoading ? loadingLabel : idleLabel;
  }

  function getConnectionErrorMessage() {
    if (window.location.protocol === 'file:') {
      return 'Halaman dibuka langsung sebagai file. Jalankan Apache dan MySQL di XAMPP, lalu buka http://localhost/bus/login.html.';
    }
    return 'Tidak dapat terhubung ke API. Pastikan Apache dan MySQL XAMPP berjalan, lalu buka halaman melalui http://localhost/bus/login.html.';
  }

  /* ── Client-side validation ───────────────── */
  function validate() {
    const identifierValue = identifier.value.trim();
    const passwordValue   = password.value;
    let firstInvalid = null;

    clearFieldError(identifier, identifierError);
    clearFieldError(password, passwordError);

    if (!identifierValue) {
      setFieldError(identifier, identifierError, 'Masukkan email atau username.');
      firstInvalid = identifier;
    }
    if (!passwordValue) {
      setFieldError(password, passwordError, 'Masukkan password.');
      if (!firstInvalid) firstInvalid = password;
    }

    return { valid: !firstInvalid, firstInvalid, identifierValue };
  }

  /* ── Loading state ────────────────────────── */
  function setLoading(isLoading) {
    submitting = isLoading;
    submit.disabled = isLoading;
    submit.classList.toggle('is-loading', isLoading);
    submit.setAttribute('aria-busy', isLoading ? 'true' : 'false');
    if (submitText) submitText.textContent = isLoading ? 'Memeriksa...' : 'Masuk';
  }

  /* ── Restore remembered identifier ───────── */
  function restoreRememberedIdentifier() {
    const remembered = readRememberedIdentifier();
    if (!remembered) return;
    identifier.value = remembered;
    remember.checked = true;
  }

  /* ── Password toggle ──────────────────────── */
  function handlePasswordToggle() {
    const isVisible = password.type === 'text';
    password.type = isVisible ? 'password' : 'text';
    passwordToggle.setAttribute('aria-pressed', isVisible ? 'false' : 'true');
    passwordToggle.setAttribute('aria-label', isVisible ? 'Tampilkan password' : 'Sembunyikan password');
    password.focus({ preventScroll: true });
  }

  /* ── Submit: panggil API nyata ────────────── */
  async function handleSubmit(event) {
    event.preventDefault();
    if (submitting) return;

    hideAlert();
    const result = validate();
    if (!result.valid) {
      result.firstInvalid.focus();
      return;
    }

    identifier.value = result.identifierValue;
    saveRememberedIdentifier(remember.checked ? result.identifierValue : '');
    setLoading(true);

    try {
      const res  = await fetch(API_LOGIN, {
        method:  'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          identifier: result.identifierValue,
          password:   password.value,
        }),
      });

      const data = await res.json();

      if (res.ok && data.success) {
        // Simpan info user ke localStorage agar index.html bisa menyapanya
        saveUser(data.user);
        window.location.href = data.user.role === 'admin' ? 'admin.html' : 'index.html';
      } else if (res.status === 401) {
        setLoading(false);
        showAlert(data.message || 'Email atau password salah.', 'error');
      } else if (res.status === 422 && data.errors) {
        setLoading(false);
        if (data.errors.identifier) setFieldError(identifier, identifierError, data.errors.identifier);
        if (data.errors.password)   setFieldError(password,   passwordError,   data.errors.password);
        showAlert(data.message || 'Data tidak valid.', 'warning');
      } else {
        setLoading(false);
        showAlert(data.message || 'Terjadi kesalahan. Silakan coba lagi.', 'error');
      }
    } catch (err) {
      setLoading(false);
      showAlert(getConnectionErrorMessage(), 'error');
    }
  }

  async function handlePasswordResetRequest(event) {
    event.preventDefault();
    if (resetSubmitting) return;

    hideAlert();
    const email = resetEmail.value.trim().toLowerCase();
    if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email)) {
      showAlert('Masukkan alamat Gmail yang valid.', 'warning');
      resetEmail.focus();
      return;
    }

    resetEmail.value = email;
    resetSubmitting = true;
    setResetLoading(resetRequestSubmit, resetRequestSubmitText, true, 'Kirim Kode Reset', 'Mengirim kode...');

    try {
      const response = await fetch(API_PASSWORD_RESET, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ action: 'request', email })
      });
      const data = await response.json();

      if (!response.ok || !data.success) {
        showAlert(data.message || 'Kode reset belum dapat dikirim. Silakan coba lagi.', 'error');
        return;
      }

      resetRequestForm.hidden = true;
      resetCompleteForm.hidden = false;
      showAlert(data.message || 'Jika email terdaftar, kode verifikasi telah dikirim.', 'warning');
      resetCode.focus();
    } catch (error) {
      showAlert(getConnectionErrorMessage(), 'error');
    } finally {
      resetSubmitting = false;
      setResetLoading(resetRequestSubmit, resetRequestSubmitText, false, 'Kirim Kode Reset', 'Mengirim kode...');
    }
  }

  async function handlePasswordResetComplete(event) {
    event.preventDefault();
    if (resetSubmitting) return;

    hideAlert();
    const code = resetCode.value.trim();
    if (!/^\d{6}$/.test(code)) {
      showAlert('Masukkan kode verifikasi 6 digit yang dikirim ke email.', 'warning');
      resetCode.focus();
      return;
    }
    if (resetPassword.value.length < 8 || resetPassword.value.length > 72) {
      showAlert('Kata sandi baru harus terdiri dari 8 sampai 72 karakter.', 'warning');
      resetPassword.focus();
      return;
    }
    if (resetPassword.value !== resetConfirm.value) {
      showAlert('Konfirmasi kata sandi tidak cocok.', 'warning');
      resetConfirm.focus();
      return;
    }

    resetSubmitting = true;
    setResetLoading(resetCompleteSubmit, resetCompleteSubmitText, true, 'Simpan Kata Sandi Baru', 'Menyimpan...');

    try {
      const response = await fetch(API_PASSWORD_RESET, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          action: 'reset',
          email: resetEmail.value.trim().toLowerCase(),
          code,
          password: resetPassword.value,
          confirm: resetConfirm.value
        })
      });
      const data = await response.json();

      if (!response.ok || !data.success) {
        showAlert(data.message || 'Kode tidak valid atau sudah kedaluwarsa.', 'error');
        return;
      }

      const email = resetEmail.value.trim().toLowerCase();
      showLoginView();
      identifier.value = email;
      password.value = '';
      showAlert(data.message || 'Kata sandi berhasil diubah. Silakan masuk.', 'warning');
    } catch (error) {
      showAlert(getConnectionErrorMessage(), 'error');
    } finally {
      resetSubmitting = false;
      setResetLoading(resetCompleteSubmit, resetCompleteSubmitText, false, 'Simpan Kata Sandi Baru', 'Menyimpan...');
    }
  }

  /* ── Event listeners ──────────────────────── */
  identifier.addEventListener('input', () => { clearFieldError(identifier, identifierError); hideAlert(); });
  password.addEventListener('input',   () => { clearFieldError(password, passwordError);     hideAlert(); });
  passwordToggle.addEventListener('click', handlePasswordToggle);
  form.addEventListener('submit', handleSubmit);
  resetToggle.addEventListener('click', showResetView);
  resetBack.addEventListener('click', showLoginView);
  resetRequestForm.addEventListener('submit', handlePasswordResetRequest);
  resetCompleteForm.addEventListener('submit', handlePasswordResetComplete);

  restoreRememberedIdentifier();

})(window, document);
