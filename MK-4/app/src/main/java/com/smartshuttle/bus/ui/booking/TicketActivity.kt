package com.smartshuttle.bus.ui.booking

import android.content.Intent
import android.content.SharedPreferences
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.res.ResourcesCompat
import androidx.lifecycle.lifecycleScope
import com.google.gson.Gson
import com.smartshuttle.bus.R
import com.smartshuttle.bus.data.api.ApiClient
import com.smartshuttle.bus.data.api.MidtransDirect
import com.smartshuttle.bus.data.model.Booking
import com.smartshuttle.bus.data.session.SessionManager
import com.smartshuttle.bus.databinding.ActivityTicketBinding
import com.smartshuttle.bus.ui.main.MainActivity
import com.smartshuttle.bus.util.Format
import com.smartshuttle.bus.util.InputValidator
import com.smartshuttle.bus.util.userMessage
import kotlinx.coroutines.launch
import java.util.UUID

class TicketActivity : AppCompatActivity() {
    companion object {
        const val PREFS_PAYMENT = "smartshuttle_payment"
        const val KEY_AWAITING_CODE = "awaiting_code"
    }

    private lateinit var b: ActivityTicketBinding
    private lateinit var booking: Booking
    private val gson = Gson()
    private var skipResumeCheck = false
    private val paymentLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        if (::booking.isInitialized && consumeAwaitingPayment(booking.code)) autoCheckStatus()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        b = ActivityTicketBinding.inflate(layoutInflater)
        setContentView(b.root)
        b.btnClose.setOnClickListener { finish() }
        b.btnDone.setOnClickListener { finish() }
        val json = intent.getStringExtra("booking_json") ?: return finish()
        booking = gson.fromJson(json, Booking::class.java) ?: return finish()
        b.btnTrack.setOnClickListener { openTracking() }
        b.btnNew.setOnClickListener { openBookingTab() }
        b.btnPayAction.setOnClickListener { payAction() }
        b.btnCheckStatus.setOnClickListener { checkStatus() }
        render()

        val redirect = intent.getStringExtra("payment_redirect")
        val error = intent.getStringExtra("payment_error")
        if (!redirect.isNullOrBlank()) {
            skipResumeCheck = true
            markAwaitingPayment(booking.code)
            launchSnap(redirect)
        }
        if (!error.isNullOrBlank()) toast(error)
    }

    override fun onNewIntent(newIntent: Intent?) {
        super.onNewIntent(newIntent)
        val json = newIntent?.getStringExtra("booking_json")
        if (!json.isNullOrBlank()) {
            booking = gson.fromJson(json, Booking::class.java) ?: return
            render()
        }
        if (consumeAwaitingPayment(booking.code)) autoCheckStatus()
    }

    override fun onResume() {
        super.onResume()
        if (skipResumeCheck) {
            skipResumeCheck = false
            return
        }
        if (!::booking.isInitialized) return
        if (consumeAwaitingPayment(booking.code)) autoCheckStatus()
    }

    private fun paymentPrefs(): SharedPreferences = getSharedPreferences(PREFS_PAYMENT, MODE_PRIVATE)

    private fun markAwaitingPayment(code: String) {
        paymentPrefs().edit().putString(KEY_AWAITING_CODE, code.uppercase()).apply()
    }

    private fun consumeAwaitingPayment(code: String): Boolean {
        val prefs = paymentPrefs()
        val awaiting = prefs.getString(KEY_AWAITING_CODE, null)
        if (awaiting.isNullOrBlank() || !awaiting.equals(code, true)) return false
        prefs.edit().remove(KEY_AWAITING_CODE).apply()
        return true
    }

    private fun currentStage(): String = if (booking.depositPaid == true) "balance" else "deposit"

    private fun render() {
        val issued = booking.paymentMethod != "midtrans-installment" || booking.ticketIssued
        b.tvHeading.text = when {
            issued -> "Pemesanan Berhasil"
            booking.depositPaid == true -> "E-Tiket menunggu pelunasan"
            else -> "E-Tiket menunggu pembayaran DP"
        }
        b.tvCode.text = booking.code
        b.tvStatus.text = booking.paymentStatus.ifBlank { booking.status }
        b.tvStatus.setBackgroundResource(if (issued) R.drawable.bg_badge_success else R.drawable.bg_badge_orange)
        b.tvStatus.setTextColor(getColor(if (issued) R.color.success else R.color.orange_ink))
        b.tvRoute.text = "${booking.originName} - ${booking.destinationName}"
        b.tvDate.text = Format.date(booking.travelDate)
        b.tvTime.text = "${booking.departure} - ${booking.arrival}${if (booking.arrival != "" && booking.departure != "") "" else ""}"
        b.tvBus.text = "${booking.operatorName.ifBlank { "SmartShuttle" }} - ${booking.busName}"
        val terminal = listOf(booking.originTerminal, booking.destinationTerminal).filter { it.isNotBlank() }
        b.tvTerminal.text = if (terminal.size == 2) "${terminal[0]} - ${terminal[1]}" else ""
        b.tvTerminal.visibility = if (b.tvTerminal.text.isBlank()) View.GONE else View.VISIBLE
        val seats = booking.seats ?: booking.seatNumbers ?: emptyList()
        b.tvSeats.text = "Kursi: ${seats.joinToString(", ")} - ${booking.passengers} penumpang"
        b.tvPassenger.text = "${booking.contactName.ifBlank { "Pemesan" }} - ${booking.contactPhone}"
        b.tvPayment.text = booking.paymentLabel.ifBlank { booking.paymentStatus.ifBlank { booking.paymentMethod } }
        b.tvTotal.text = Format.currency(booking.total)

        val installment = booking.paymentMethod == "midtrans-installment"
        val counter = booking.paymentMethod == "counter"
        b.rowDeposit.visibility = if (installment && booking.downPayment != null) View.VISIBLE else View.GONE
        b.rowRemaining.visibility = if (installment && booking.remainingPayment != null) View.VISIBLE else View.GONE
        b.rowCounter.visibility = if (counter) View.VISIBLE else View.GONE
        b.tvDeposit.text = booking.downPayment?.let { Format.currency(it) } ?: "-"
        b.tvRemaining.text = booking.remainingPayment?.let { Format.currency(it) } ?: "-"
        b.tvCounter.text = booking.counterPaymentAmount?.let { Format.currency(it) } ?: Format.currency(booking.total)

        val note = when {
            counter -> "Bayar lunas di loket agen sebelum keberangkatan. Tunjukkan kode booking ini kepada petugas."
            installment && booking.depositPaid != true ->
                "Pembayaran DP 50% sedang menunggu verifikasi Midtrans. E-tiket diterbitkan setelah DP dan pelunasan terverifikasi."
            installment && booking.ticketIssued != true ->
                "DP 50% telah terverifikasi. Bayar sisa ${Format.currency(booking.remainingPayment ?: 0)} melalui Midtrans untuk menerbitkan e-tiket."
            installment -> "Pembayaran lunas. E-tiket resmi telah diterbitkan."
            else -> "Pembayaran Midtrans sedang diproses. Gunakan tombol cek status setelah menyelesaikan pembayaran."
        }
        b.tvPaymentNote.text = note
        b.tvPaymentNote.visibility = View.VISIBLE

        b.passengerCard.visibility = if (issued) View.VISIBLE else View.GONE
        b.btnTrack.visibility = if (issued) View.VISIBLE else View.GONE
        renderPassengers()

        val showPay = installment && booking.ticketIssued != true
        b.btnPayAction.visibility = if (showPay) View.VISIBLE else View.GONE
        b.btnPayAction.text = when {
            !showPay -> ""
            booking.depositPaid == true -> "Bayar Pelunasan (Midtrans)"
            else -> "Bayar DP 50% (Midtrans)"
        }
        b.btnCheckStatus.visibility = if (installment || booking.paymentMethod == "midtrans") View.VISIBLE else View.GONE
    }

    private fun renderPassengers() {
        b.passengerList.removeAllViews()
        val font = ResourcesCompat.getFont(this, R.font.inter)
        val details = booking.passengerDetails.orEmpty()
        if (details.isNotEmpty()) {
            details.sortedBy { it.seat }.forEach { detail ->
                b.passengerList.addView(TextView(this).apply {
                    text = "Kursi ${detail.seat}  -  ${detail.name}"
                    setTextColor(getColor(R.color.muted_dark))
                    textSize = 13f
                    typeface = font
                    setPadding(0, dp(4), 0, dp(4))
                })
            }
        } else {
            val seats = booking.seats ?: booking.seatNumbers ?: emptyList()
            seats.forEachIndexed { index, seat ->
                b.passengerList.addView(TextView(this).apply {
                    text = "Kursi $seat  -  Penumpang ${index + 1}"
                    setTextColor(getColor(R.color.muted_dark))
                    textSize = 13f
                    typeface = font
                    setPadding(0, dp(4), 0, dp(4))
                })
            }
        }
    }

    private fun payAction() {
        if (booking.paymentMethod != "midtrans-installment") return
        b.btnPayAction.isEnabled = false
        lifecycleScope.launch {
            try {
                val stage = currentStage()
                val alreadyPaid = verifyInstallmentPayment(stage, showToast = false)
                if (alreadyPaid) {
                    toast("Pembayaran sudah terverifikasi.")
                } else if (stage == "balance") {
                    createBalancePayment()
                } else {
                    createDepositPayment()
                }
            } catch (e: Exception) {
                toast(e.userMessage("Gagal memeriksa status pembayaran."))
            } finally {
                b.btnPayAction.isEnabled = true
            }
        }
    }

    private fun hasRealContact(): Boolean {
        if (!InputValidator.isValidEmail(booking.contactEmail)) {
            toast("Email pemesan tidak valid. Gunakan email asli yang terdaftar.")
            return false
        }
        if (!InputValidator.isValidPhone(booking.contactPhone)) {
            toast("Nomor pemesan tidak valid. Gunakan nomor HP asli 08xxxxxxxxxx.")
            return false
        }
        return true
    }

    private suspend fun createDepositPayment() {
        if (!hasRealContact()) return
        val amount = booking.downPayment ?: run { toast("Nominal DP tidak tersedia."); return }
        b.btnPayAction.isEnabled = false
        try {
            val body = MidtransDirect.snapBody(
                orderId = booking.code,
                amount = amount,
                name = booking.contactName,
                email = booking.contactEmail,
                phone = booking.contactPhone,
                busName = booking.busName,
                seats = booking.seats ?: emptyList()
            )
            val res = ApiClient.service(this@TicketActivity).snapCreate(
                MidtransDirect.SNAP_URL,
                MidtransDirect.authHeader(),
                body
            )
            if (!res.redirectUrl.isNullOrBlank()) {
                launchSnap(res.redirectUrl)
            } else {
                toast(res.message ?: "Tautan pembayaran DP Midtrans tidak tersedia.")
            }
        } catch (e: Exception) {
            toast(e.userMessage("Gagal memulai pembayaran DP."))
        } finally {
            b.btnPayAction.isEnabled = true
        }
    }

    private suspend fun createBalancePayment() {
        if (!hasRealContact()) return
        b.btnPayAction.isEnabled = false
        val amount = booking.remainingPayment ?: 0
        if (amount <= 0) {
            toast("Nominal pelunasan tidak tersedia.")
            b.btnPayAction.isEnabled = true
            return
        }
        val freshOrderId = "${booking.code}-BAL-" + UUID.randomUUID().toString().replace("-", "").take(10).uppercase()
        try {
            val hosted = ApiClient.service(this@TicketActivity).payment(
                mapOf(
                    "action" to "create_balance",
                    "code" to booking.code,
                    "order_id" to freshOrderId,
                    "force_new" to true
                )
            )
            if (hosted.paid == true) {
                hosted.booking?.let { booking = it }
                render()
                toast("Pembayaran sudah terverifikasi.")
                return
            }
            val orderId = hosted.orderId?.takeIf { it.isNotBlank() } ?: freshOrderId
            booking = booking.copy(
                balancePaymentOrderId = orderId,
                balancePaymentStatus = "pending"
            )
            render()

            val body = MidtransDirect.snapBody(
                orderId = orderId,
                amount = amount,
                name = booking.contactName,
                email = booking.contactEmail,
                phone = booking.contactPhone,
                busName = booking.busName,
                seats = booking.seats ?: emptyList()
            )
            val snap = ApiClient.service(this@TicketActivity).snapCreate(
                MidtransDirect.SNAP_URL,
                MidtransDirect.authHeader(),
                body
            )
            if (!snap.redirectUrl.isNullOrBlank()) {
                launchSnap(snap.redirectUrl)
            } else {
                toast(snap.message ?: "Tautan pembayaran pelunasan Midtrans tidak tersedia.")
            }
        } catch (e: Exception) {
            toast(e.userMessage("Gagal memulai pembayaran pelunasan."))
        } finally {
            b.btnPayAction.isEnabled = true
        }
    }

    private fun paymentCallbacks(orderId: String): Map<String, String> {
        val code = Uri.encode(booking.code)
        val order = Uri.encode(orderId)
        return mapOf(
            "finish" to "smartshuttle://payment/finish?code=$code&order_id=$order",
            "unfinish" to "smartshuttle://payment/unfinish?code=$code&order_id=$order",
            "error" to "smartshuttle://payment/error?code=$code&order_id=$order"
        )
    }

    private fun launchSnap(url: String?) {
        if (url.isNullOrBlank()) {
            toast("Tautan pembayaran Midtrans tidak tersedia. Periksa konfigurasi server.")
            return
        }
        markAwaitingPayment(booking.code)
        paymentLauncher.launch(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    }

    private fun checkStatus() {
        if (booking.paymentMethod == "midtrans-installment") {
            autoCheckStatus()
            return
        }
        b.btnCheckStatus.isEnabled = false
        lifecycleScope.launch {
            try {
                val res = ApiClient.service(this@TicketActivity).myBookings()
                val latest = res.bookings.orEmpty().find { it.code == booking.code }
                if (latest != null) {
                    booking = latest
                    render()
                    toast("Status pesanan diperbarui.")
                } else {
                    toast("Pesanan tidak ditemukan pada akun ini.")
                }
            } catch (e: Exception) {
                toast(e.userMessage("Gagal memeriksa status pembayaran."))
            } finally {
                b.btnCheckStatus.isEnabled = true
            }
        }
    }

    private fun autoCheckStatus() {
        if (!::booking.isInitialized) return
        if (booking.paymentMethod != "midtrans-installment") {
            checkStatus()
            return
        }
        b.btnCheckStatus.isEnabled = false
        lifecycleScope.launch {
            try {
                verifyInstallmentPayment(currentStage(), showToast = true)
            } catch (e: Exception) {
                toast(e.userMessage("Gagal memeriksa status pembayaran."))
            } finally {
                b.btnCheckStatus.isEnabled = true
            }
        }
    }

    private suspend fun verifyInstallmentPayment(stage: String, showToast: Boolean): Boolean {
        val orderId = if (stage == "deposit") booking.code else booking.balancePaymentOrderId.orEmpty()
        if (orderId.isBlank()) {
            if (showToast) toast("Order pelunasan belum tersedia. Mulai pembayaran pelunasan terlebih dahulu.")
            return false
        }
        val res = ApiClient.service(this@TicketActivity).payment(
            mapOf(
                "action" to "check_payment_status",
                "code" to booking.code,
                "stage" to stage,
                "order_id" to orderId
            )
        )
        res.booking?.let { booking = it }
        render()
        val paid = res.paid == true
        if (showToast) {
            toast(
                if (paid) "Pembayaran terverifikasi."
                else "Pembayaran belum terverifikasi (${res.transactionStatus ?: "pending"})."
            )
        }
        return paid
    }

    private fun openTracking() {
        startActivity(Intent(this, MainActivity::class.java).apply {
            putExtra("track_code", booking.code)
            addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_NEW_TASK)
        })
        finish()
    }

    private fun openBookingTab() {
        startActivity(Intent(this, MainActivity::class.java).apply {
            putExtra("open_tab", "booking")
            addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_NEW_TASK)
        })
        finish()
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
    private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
}
