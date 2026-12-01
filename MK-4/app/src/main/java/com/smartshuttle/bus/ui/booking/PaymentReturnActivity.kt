package com.smartshuttle.bus.ui.booking

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.google.gson.Gson
import com.smartshuttle.bus.data.api.ApiClient
import com.smartshuttle.bus.data.session.SessionManager
import com.smartshuttle.bus.ui.auth.LoginActivity
import com.smartshuttle.bus.ui.main.MainActivity
import kotlinx.coroutines.launch

/** Menerima redirect smartshuttle://payment/finish dari Midtrans lalu membuka e-tiket. */
class PaymentReturnActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val data = intent.data
        if (data == null || data.scheme != "smartshuttle" || data.host != "payment") {
            finish()
            return
        }
        val prefs = getSharedPreferences(TicketActivity.PREFS_PAYMENT, MODE_PRIVATE)
        val code = data.getQueryParameter("code").orEmpty().uppercase()
            .ifBlank { prefs.getString(TicketActivity.KEY_AWAITING_CODE, null).orEmpty().uppercase() }
        if (code.isBlank()) {
            openMain()
            finish()
            return
        }

        prefs.edit().putString(TicketActivity.KEY_AWAITING_CODE, code).apply()

        if (!SessionManager(this).isLoggedIn()) {
            startActivity(Intent(this, LoginActivity::class.java))
            finish()
            return
        }

        lifecycleScope.launch {
            val booking = try {
                ApiClient.service(this@PaymentReturnActivity)
                    .myBookings()
                    .bookings
                    .orEmpty()
                    .find { it.code.equals(code, true) }
            } catch (_: Exception) {
                null
            }
            if (booking == null) {
                openMain()
            } else {
                startActivity(Intent(this@PaymentReturnActivity, TicketActivity::class.java).apply {
                    putExtra("booking_json", Gson().toJson(booking))
                    flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_NEW_TASK
                })
            }
            finish()
        }
    }

    private fun openMain() {
        startActivity(Intent(this, MainActivity::class.java).apply {
            putExtra("open_tab", "account")
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_NEW_TASK
        })
    }
}
