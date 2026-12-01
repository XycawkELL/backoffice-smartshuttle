package com.smartshuttle.bus.ui.auth

import android.content.Intent
import android.graphics.drawable.PictureDrawable
import android.os.Bundle
import android.text.method.PasswordTransformationMethod
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.caverock.androidsvg.SVG
import com.smartshuttle.bus.R
import com.smartshuttle.bus.data.api.ApiClient
import com.smartshuttle.bus.data.model.LoginRequest
import com.smartshuttle.bus.data.session.SessionManager
import com.smartshuttle.bus.databinding.ActivityLoginBinding
import com.smartshuttle.bus.ui.main.MainActivity
import com.smartshuttle.bus.util.InputValidator
import com.smartshuttle.bus.util.userMessage
import kotlinx.coroutines.launch

class LoginActivity : AppCompatActivity() {
    private lateinit var binding: ActivityLoginBinding
    private lateinit var session: SessionManager
    private var passwordVisible = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityLoginBinding.inflate(layoutInflater)
        setContentView(binding.root)
        session = SessionManager(this)

        loadHeroSvg()
        restoreRemembered()
        binding.btnLogin.setOnClickListener { doLogin() }
        binding.tvRegister.setOnClickListener { startActivity(Intent(this, RegisterActivity::class.java)) }
        binding.btnBack.setOnClickListener { onBackPressedDispatcher.onBackPressed() }
        binding.btnTogglePassword.setOnClickListener { togglePassword() }
        binding.tvForgot.setOnClickListener { showReset(true) }
        binding.tvResetBack.setOnClickListener { showReset(false) }
        binding.btnResetRequest.setOnClickListener { requestReset() }
        binding.btnResetComplete.setOnClickListener { completeReset() }
    }

    private fun loadHeroSvg() {
        try {
            assets.open("images/login-journey.svg").use {
                val svg = SVG.getFromInputStream(it)
                binding.heroImage.setLayerType(View.LAYER_TYPE_SOFTWARE, null)
                binding.heroImage.setImageDrawable(PictureDrawable(svg.renderToPicture()))
            }
        } catch (_: Exception) { }
    }

    private fun restoreRemembered() {
        val prefs = getSharedPreferences("smartshuttle_login", MODE_PRIVATE)
        val remembered = prefs.getString("remembered_identifier", "") ?: ""
        if (remembered.isNotBlank()) {
            binding.etEmail.setText(remembered)
            binding.cbRemember.isChecked = true
        }
    }

    private fun saveRemembered(identifier: String) {
        val prefs = getSharedPreferences("smartshuttle_login", MODE_PRIVATE)
        prefs.edit().apply {
            if (binding.cbRemember.isChecked && identifier.isNotBlank()) putString("remembered_identifier", identifier)
            else remove("remembered_identifier")
            apply()
        }
    }

    private fun togglePassword() {
        passwordVisible = !passwordVisible
        binding.etPassword.transformationMethod = if (passwordVisible) null else PasswordTransformationMethod.getInstance()
        binding.etPassword.setSelection(binding.etPassword.text?.length ?: 0)
        binding.btnTogglePassword.setImageResource(if (passwordVisible) R.drawable.ic_eye_off else R.drawable.ic_eye)
        binding.btnTogglePassword.contentDescription = if (passwordVisible) "Sembunyikan password" else "Tampilkan password"
    }

    private fun showReset(show: Boolean) {
        binding.loginFormPanel.visibility = if (show) View.GONE else View.VISIBLE
        binding.resetPanel.visibility = if (show) View.VISIBLE else View.GONE
        binding.dividerRow.visibility = if (show) View.GONE else View.VISIBLE
        binding.tvRegister.visibility = if (show) View.GONE else View.VISIBLE
        binding.loginTitle.text = if (show) "Lupa Kata Sandi?" else "Selamat Datang Kembali"
        binding.loginDesc.text = if (show) "Masukkan Gmail yang terdaftar. Kami akan mengirim kode verifikasi untuk membuat kata sandi baru." else "Masuk ke akun Anda untuk melanjutkan perjalanan bersama SmartShuttle."
        binding.tvError.visibility = View.GONE
        if (show) {
            binding.etResetEmail.setText(binding.etEmail.text?.toString()?.trim().orEmpty())
            binding.resetCompletePanel.visibility = View.GONE
            binding.btnResetRequest.text = "Kirim Kode Reset"
        }
    }

    private fun doLogin() {
        val email = binding.etEmail.text?.toString()?.trim().orEmpty()
        val password = binding.etPassword.text?.toString().orEmpty()
        var ok = true
        if (email.isBlank()) {
            binding.tvEmailError.text = "Masukkan email atau username."
            binding.tvEmailError.visibility = View.VISIBLE
            ok = false
        } else if (email.contains("@") && !InputValidator.isValidEmail(email)) {
            binding.tvEmailError.text = "Gunakan email asli yang terdaftar, bukan email dummy."
            binding.tvEmailError.visibility = View.VISIBLE
            ok = false
        } else binding.tvEmailError.visibility = View.GONE
        if (password.isBlank()) { binding.tvPasswordError.text = "Masukkan password."; binding.tvPasswordError.visibility = View.VISIBLE; ok = false } else binding.tvPasswordError.visibility = View.GONE
        if (!ok) return
        saveRemembered(email)
        setLoading(true)
        hideAlert()
        lifecycleScope.launch {
            try {
                val res = ApiClient.service(this@LoginActivity).login(LoginRequest(email, password))
                val user = res.user
                if (res.success && user != null) {
                    session.saveUser(user.id, user.name, user.email, user.phone, user.role)
                    val intent = Intent(this@LoginActivity, MainActivity::class.java)
                    intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                    startActivity(intent)
                } else showAlert(res.message ?: "Email atau password salah.", warning = false)
            } catch (e: Exception) {
                showAlert(e.userMessage("Tidak dapat terhubung ke API. Pastikan koneksi internet tersedia."), warning = false)
            } finally { setLoading(false) }
        }
    }

    private fun requestReset() {
        val email = binding.etResetEmail.text?.toString()?.trim()?.lowercase().orEmpty()
        if (!InputValidator.isValidEmail(email)) { showAlert("Masukkan email asli yang terdaftar, bukan email dummy.", true); return }
        binding.btnResetRequest.isEnabled = false
        binding.btnResetRequest.text = "Mengirim kode..."
        hideAlert()
        lifecycleScope.launch {
            try {
                val body = mapOf("action" to "request", "email" to email)
                val res = ApiClient.service(this@LoginActivity).passwordReset(body)
                if (res.success) {
                    binding.resetCompletePanel.visibility = View.VISIBLE
                    showAlert(res.message ?: "Jika email terdaftar, kode verifikasi telah dikirim.", warning = true)
                } else showAlert(res.message ?: "Kode reset belum dapat dikirim. Silakan coba lagi.", warning = false)
            } catch (e: Exception) { showAlert(e.userMessage("Tidak dapat terhubung ke API."), false) }
            finally { binding.btnResetRequest.isEnabled = true; binding.btnResetRequest.text = "Kirim Kode Reset" }
        }
    }

    private fun completeReset() {
        val email = binding.etResetEmail.text?.toString()?.trim()?.lowercase().orEmpty()
        val code = binding.etResetCode.text?.toString()?.trim().orEmpty()
        val pass = binding.etResetPassword.text?.toString().orEmpty()
        val confirm = binding.etResetConfirm.text?.toString().orEmpty()
        if (!Regex("^\\d{6}$").matches(code)) { showAlert("Masukkan kode verifikasi 6 digit yang dikirim ke email.", true); return }
        if (pass.length < 8 || pass.length > 72) { showAlert("Kata sandi baru harus terdiri dari 8 sampai 72 karakter.", true); return }
        if (pass != confirm) { showAlert("Konfirmasi kata sandi tidak cocok.", true); return }
        binding.btnResetComplete.isEnabled = false
        binding.btnResetComplete.text = "Menyimpan..."
        hideAlert()
        lifecycleScope.launch {
            try {
                val body = mapOf("action" to "reset", "email" to email, "code" to code, "password" to pass, "confirm" to confirm)
                val res = ApiClient.service(this@LoginActivity).passwordReset(body)
                if (res.success) {
                    showReset(false)
                    binding.etEmail.setText(email)
                    binding.etPassword.setText("")
                    showAlert(res.message ?: "Kata sandi berhasil diubah. Silakan masuk.", warning = true)
                } else showAlert(res.message ?: "Kode tidak valid atau sudah kedaluwarsa.", false)
            } catch (e: Exception) { showAlert(e.userMessage("Tidak dapat terhubung ke API."), false) }
            finally { binding.btnResetComplete.isEnabled = true; binding.btnResetComplete.text = "Simpan Kata Sandi Baru" }
        }
    }

    private fun setLoading(loading: Boolean) {
        binding.btnLogin.isEnabled = !loading
        binding.btnLogin.text = if (loading) "Memeriksa..." else "Masuk"
        binding.loginProgress.visibility = if (loading) View.VISIBLE else View.GONE
    }

    private fun showAlert(msg: String, warning: Boolean) {
        binding.tvError.visibility = View.VISIBLE
        binding.tvError.text = msg
        binding.tvError.setBackgroundResource(if (warning) R.drawable.bg_alert_warning else R.drawable.bg_error)
        binding.tvError.setTextColor(ContextCompat.getColor(this, if (warning) R.color.orange_ink else R.color.error))
    }

    private fun hideAlert() { binding.tvError.visibility = View.GONE }
}
