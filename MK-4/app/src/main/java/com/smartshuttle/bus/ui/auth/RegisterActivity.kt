package com.smartshuttle.bus.ui.auth

import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.PictureDrawable
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.text.method.PasswordTransformationMethod
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.caverock.androidsvg.SVG
import com.smartshuttle.bus.R
import com.smartshuttle.bus.data.api.ApiClient
import com.smartshuttle.bus.data.model.RegisterRequest
import com.smartshuttle.bus.databinding.ActivityRegisterBinding
import com.smartshuttle.bus.util.InputValidator
import com.smartshuttle.bus.util.userMessage
import kotlinx.coroutines.launch

class RegisterActivity : AppCompatActivity() {
    private lateinit var binding: ActivityRegisterBinding
    private var pwVisible = false
    private var confirmVisible = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityRegisterBinding.inflate(layoutInflater)
        setContentView(binding.root)

        loadHeroSvg()
        binding.btnBack.setOnClickListener { finish() }
        binding.tvLogin.setOnClickListener { finish() }
        binding.btnGoLogin.setOnClickListener { finish() }
        binding.btnRegister.setOnClickListener { doRegister() }
        binding.btnTogglePassword.setOnClickListener { toggle(binding.etPassword, true) }
        binding.btnToggleConfirm.setOnClickListener { toggle(binding.etConfirm, false) }

        binding.etPassword.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(s: Editable?) { updateStrength(s?.toString().orEmpty()) }
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
        })
        clearErrorsOnInput()
    }

    private fun loadHeroSvg() {
        try {
            assets.open("images/login-journey.svg").use {
                val svg = SVG.getFromInputStream(it)
                binding.heroImage.setLayerType(View.LAYER_TYPE_SOFTWARE, null)
                binding.heroImage.setImageDrawable(PictureDrawable(svg.renderToPicture()))
            }
        } catch (_: Exception) {}
    }

    private fun toggle(field: android.widget.EditText, isPw: Boolean) {
        val visible = if (isPw) !pwVisible else !confirmVisible
        if (isPw) pwVisible = visible else confirmVisible = visible
        field.transformationMethod = if (visible) null else PasswordTransformationMethod.getInstance()
        field.setSelection(field.text?.length ?: 0)
        val btn = if (isPw) binding.btnTogglePassword else binding.btnToggleConfirm
        btn.setImageResource(if (visible) R.drawable.ic_eye_off else R.drawable.ic_eye)
        btn.contentDescription = if (visible) (if (isPw) "Sembunyikan password" else "Sembunyikan konfirmasi password") else (if (isPw) "Tampilkan password" else "Tampilkan konfirmasi password")
    }

    private fun updateStrength(value: String) {
        val bars = listOf(binding.strength1, binding.strength2, binding.strength3, binding.strength4)
        val neutral = ContextCompat.getColor(this, R.color.border)
        bars.forEach { it.setBackgroundColor(neutral) }
        if (value.isEmpty()) { binding.tvStrengthLabel.text = ""; return }
        var score = 0
        if (value.length >= 8) score++
        if (value.length >= 12) score++
        if (Regex("[A-Z]").containsMatchIn(value)) score++
        if (Regex("[0-9]").containsMatchIn(value)) score++
        if (Regex("[^A-Za-z0-9]").containsMatchIn(value)) score++
        val (level, label, colorHex) = when {
            score <= 1 -> Triple(0, "Lemah", "#EF4444")
            score <= 2 -> Triple(1, "Cukup", "#F59E0B")
            score <= 3 -> Triple(2, "Bagus", "#3B82F6")
            else -> Triple(3, "Kuat", "#10B981")
        }
        val c = Color.parseColor(colorHex)
        for (i in 0..level) bars[i].setBackgroundColor(c)
        binding.tvStrengthLabel.text = label
        binding.tvStrengthLabel.setTextColor(c)
    }

    private fun clearErrorsOnInput() {
        fun clear(et: android.widget.EditText, tv: android.widget.TextView) {
            et.addTextChangedListener(object : TextWatcher {
                override fun afterTextChanged(s: Editable?) { tv.visibility = View.GONE; hideAlert() }
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            })
        }
        clear(binding.etName, binding.tvNameError)
        clear(binding.etEmail, binding.tvEmailError)
        clear(binding.etPhone, binding.tvPhoneError)
        clear(binding.etPassword, binding.tvPasswordError)
        clear(binding.etConfirm, binding.tvConfirmError)
        binding.cbAgree.setOnCheckedChangeListener { _, _ -> binding.tvAgreeError.visibility = View.GONE; hideAlert() }
    }

    private fun doRegister() {
        val name = binding.etName.text?.toString()?.trim().orEmpty()
        val email = binding.etEmail.text?.toString()?.trim()?.lowercase().orEmpty()
        val phone = binding.etPhone.text?.toString()?.trim()?.replace("\\s".toRegex(), "").orEmpty()
        val pass = binding.etPassword.text?.toString().orEmpty()
        val confirm = binding.etConfirm.text?.toString().orEmpty()
        val agreed = binding.cbAgree.isChecked

        var firstInvalid: View? = null
        fun err(cond: Boolean, tv: android.widget.TextView, msg: String, focus: View) {
            if (cond) { tv.text = msg; tv.visibility = View.VISIBLE; if (firstInvalid == null) firstInvalid = focus }
            else tv.visibility = View.GONE
        }

        err(name.length < 2, binding.tvNameError, if (name.isEmpty()) "Masukkan nama lengkap Anda." else "Nama terlalu pendek, minimal 2 karakter.", binding.etName)
        err(!InputValidator.isValidEmail(email), binding.tvEmailError, if (email.isEmpty()) "Masukkan alamat email Anda." else "Gunakan email asli, bukan email contoh/dummy.", binding.etEmail)
        err(!InputValidator.isValidPhone(phone), binding.tvPhoneError, if (phone.isEmpty()) "Masukkan nomor telepon Anda." else "Gunakan nomor HP asli 08xxxxxxxxxx, bukan nomor dummy.", binding.etPhone)
        err(pass.length < 8, binding.tvPasswordError, if (pass.isEmpty()) "Masukkan password." else "Password minimal 8 karakter.", binding.etPassword)
        err(confirm.isEmpty() || confirm != pass, binding.tvConfirmError, if (confirm.isEmpty()) "Ulangi password Anda." else "Konfirmasi password tidak cocok.", binding.etConfirm)
        if (!agreed) {
            binding.tvAgreeError.text = "Anda harus menyetujui Syarat & Ketentuan."
            binding.tvAgreeError.visibility = View.VISIBLE
            if (firstInvalid == null) firstInvalid = binding.cbAgree
        } else binding.tvAgreeError.visibility = View.GONE

        if (firstInvalid != null) {
            firstInvalid?.requestFocus()
            showAlert("Data tidak valid, periksa kembali isian Anda.", warning = true)
            return
        }

        hideAlert()
        setLoading(true)
        lifecycleScope.launch {
            try {
                val res = ApiClient.service(this@RegisterActivity).register(RegisterRequest(name, email, phone, pass, confirm))
                if (res.success) {
                    showSuccess(res.user?.name ?: name)
                } else {
                    applyServerErrors(res.errors)
                    showAlert(res.message ?: "Pendaftaran gagal. Silakan coba lagi.", warning = res.errors != null)
                }
            } catch (e: Exception) {
                showAlert(e.userMessage("Tidak dapat terhubung ke API. Pastikan koneksi internet tersedia."), warning = false)
            } finally { setLoading(false) }
        }
    }

    private fun applyServerErrors(errors: Map<String, String>?) {
        if (errors.isNullOrEmpty()) return
        errors["name"]?.let { binding.tvNameError.text = it; binding.tvNameError.visibility = View.VISIBLE }
        errors["email"]?.let { binding.tvEmailError.text = it; binding.tvEmailError.visibility = View.VISIBLE }
        errors["phone"]?.let { binding.tvPhoneError.text = it; binding.tvPhoneError.visibility = View.VISIBLE }
        errors["password"]?.let { binding.tvPasswordError.text = it; binding.tvPasswordError.visibility = View.VISIBLE }
        errors["confirm"]?.let { binding.tvConfirmError.text = it; binding.tvConfirmError.visibility = View.VISIBLE }
    }

    private fun setLoading(loading: Boolean) {
        binding.btnRegister.isEnabled = !loading
        binding.btnRegister.text = if (loading) "Mendaftarkan..." else "Buat Akun"
        binding.registerProgress.visibility = if (loading) View.VISIBLE else View.GONE
    }

    private fun showAlert(msg: String, warning: Boolean) {
        binding.tvError.visibility = View.VISIBLE
        binding.tvError.text = msg
        binding.tvError.setBackgroundResource(if (warning) R.drawable.bg_alert_warning else R.drawable.bg_error)
        binding.tvError.setTextColor(ContextCompat.getColor(this, if (warning) R.color.orange_ink else R.color.error))
    }

    private fun hideAlert() { binding.tvError.visibility = View.GONE }

    private fun showSuccess(name: String) {
        binding.formPanel.visibility = View.GONE
        binding.successPanel.visibility = View.VISIBLE
        binding.tvError.visibility = View.GONE
        binding.tvSuccessTitle.text = "Selamat, $name!"
        binding.tvSuccessDesc.text = "Akun Anda berhasil dibuat. Silakan masuk menggunakan email dan password yang sudah Anda daftarkan."
    }
}
