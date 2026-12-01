package com.smartshuttle.bus.ui.booking

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.EditText
import android.widget.RadioButton
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.res.ResourcesCompat
import androidx.lifecycle.lifecycleScope
import com.google.gson.Gson
import com.smartshuttle.bus.R
import com.smartshuttle.bus.data.DataRepository
import com.smartshuttle.bus.data.api.ApiClient
import com.smartshuttle.bus.data.api.MidtransDirect
import com.smartshuttle.bus.data.model.Booking
import com.smartshuttle.bus.data.model.BookingSubmitRequest
import com.smartshuttle.bus.data.model.PassengerDetail
import com.smartshuttle.bus.data.session.SessionManager
import com.smartshuttle.bus.databinding.ActivityCheckoutBinding
import com.smartshuttle.bus.ui.auth.LoginActivity
import com.smartshuttle.bus.util.Format
import com.smartshuttle.bus.util.InputValidator
import com.smartshuttle.bus.util.userMessage
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

class CheckoutActivity : AppCompatActivity() {
    private lateinit var b: ActivityCheckoutBinding
    private lateinit var session: SessionManager
    private var scheduleId = ""
    private var date = ""
    private var pax = 1
    private var seats = listOf<Int>()
    private val passengerInputs = mutableListOf<Pair<Int, EditText>>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        b = ActivityCheckoutBinding.inflate(layoutInflater)
        setContentView(b.root)
        session = SessionManager(this)
        b.btnBack.setOnClickListener { finish() }
        scheduleId = intent.getStringExtra("scheduleId") ?: return finish()
        date = intent.getStringExtra("date") ?: DataRepository.todayIso()
        pax = intent.getIntExtra("passengers", 1)
        seats = intent.getStringExtra("seats").orEmpty().split(",").mapNotNull { it.toIntOrNull() }
        if (!session.isLoggedIn()) {
            startActivity(Intent(this, LoginActivity::class.java))
            finish()
            return
        }
        lifecycleScope.launch {
            DataRepository.refresh(this@CheckoutActivity)
            bind()
        }
        b.rgPayment.setOnCheckedChangeListener { _, _ -> updatePaymentSummary() }
        b.btnPay.isEnabled = false
        b.btnPay.setOnClickListener { submit() }
    }

    private fun bind() {
        val s = DataRepository.getScheduleById(scheduleId) ?: return finish()
        val capacity = s.seatCapacity.coerceAtLeast(4)
        val occupied = DataRepository.occupiedSeats(s, date)
        val validSeats = seats.distinct().filter { it in 1..capacity && !occupied.contains(it) }
        if (pax < 1 || validSeats.size != pax || DataRepository.availableSeatCount(s, date) < pax) {
            Format.toast(this, "Kursi tidak tersedia. Silakan pilih jadwal dan kursi lain.")
            finish()
            return
        }
        seats = validSeats
        b.tvRoute.text = "${s.originName} - ${s.destinationName}"
        b.tvSchedule.text = "${Format.date(date)} - ${s.departure} - ${if (s.arrivalDayOffset > 0) s.arrival + " (+1)" else s.arrival}"
        b.tvBus.text = "${s.operatorName.ifBlank { s.operator }} - ${s.busName}"
        b.tvSeats.text = seats.joinToString(", ") { "Kursi $it" }
        b.tvPax.text = "$pax penumpang"
        b.tvPrice.text = Format.currency(s.price)
        val total = s.price * pax
        val fee = pax * 5000
        b.tvSubtotal.text = Format.currency(total)
        b.tvFee.text = Format.currency(fee)
        b.tvTotal.text = Format.currency(total + fee)
        b.etName.setText(session.name())
        b.etEmail.setText(session.email())
        b.etPhone.setText(session.phone())
        b.rbMidtrans.isChecked = true
        buildPassengerInputs()
        updatePaymentSummary()
        b.btnPay.isEnabled = true
    }

    private fun buildPassengerInputs() {
        passengerInputs.clear()
        val container = b.passengerContainer
        while (container.childCount > 2) container.removeViewAt(2)
        val font = ResourcesCompat.getFont(this, R.font.inter)
        seats.forEachIndexed { idx, seat ->
            val label = TextView(this).apply {
                text = "Penumpang ${idx + 1} - Kursi $seat"
                setTextColor(getColor(R.color.navy))
                textSize = 13f
                typeface = font
                setPadding(0, dp(12), 0, dp(6))
            }
            val input = EditText(this).apply {
                setBackgroundResource(R.drawable.bg_input_selector)
                hint = "Nama penumpang kursi $seat"
                setPadding(dp(14), dp(12), dp(14), dp(12))
                textSize = 14f
                typeface = font
                if (idx == 0) setText(session.name())
            }
            container.addView(label)
            container.addView(input)
            passengerInputs.add(seat to input)
        }
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun selectedPaymentMethod(): String {
        val id = b.rgPayment.checkedRadioButtonId
        if (id == -1) return ""
        return findViewById<RadioButton>(id).tag?.toString().orEmpty()
    }

    private fun paymentAmounts(total: Int, method: String): Triple<Int?, Int?, Int?> = when (method) {
        "counter" -> Triple(null, null, total)
        "midtrans" -> Triple(null, null, null)
        "midtrans-installment" -> {
            val dp = Math.ceil(total / 2.0).toInt()
            Triple(dp, total - dp, null)
        }
        else -> Triple(null, null, null)
    }

    private fun updatePaymentSummary() {
        val s = DataRepository.getScheduleById(scheduleId) ?: return
        val total = s.price * pax + pax * 5000
        val method = selectedPaymentMethod()
        val (deposit, remaining, counter) = paymentAmounts(total, method)
        b.rowDeposit.visibility = if (deposit != null) View.VISIBLE else View.GONE
        b.rowRemaining.visibility = if (remaining != null) View.VISIBLE else View.GONE
        b.rowCounter.visibility = if (counter != null) View.VISIBLE else View.GONE
        b.tvDeposit.text = deposit?.let { Format.currency(it) } ?: "-"
        b.tvRemaining.text = remaining?.let { Format.currency(it) } ?: "-"
        b.tvCounter.text = counter?.let { Format.currency(it) } ?: "-"
        b.tvPaymentNotice.text = when {
            method == "counter" -> "Bayar lunas sebesar ${Format.currency(total)} di loket agen sebelum keberangkatan."
            method == "midtrans" -> "Bayar lunas sebesar ${Format.currency(total)} melalui Midtrans."
            method == "midtrans-installment" && deposit != null && remaining != null ->
                "Bayarkan DP 50% sebesar ${Format.currency(deposit)} sekarang melalui Midtrans. Sisa ${Format.currency(remaining)} dibayar saat keberangkatan."
            else -> "Pilih metode pembayaran untuk melihat rincian."
        }
    }

    private fun submit() {
        val name = b.etName.text.toString().trim()
        val email = b.etEmail.text.toString().trim()
        val phone = b.etPhone.text.toString().trim()
        val notes = b.etNotes.text.toString().trim()
        b.tvError.visibility = View.GONE
        if (name.isBlank() || !InputValidator.isValidEmail(email) || !InputValidator.isValidPhone(phone)) {
            showError("Isi data pemesan dengan email asli dan nomor HP asli 08xxxxxxxxxx (bukan dummy).")
            return
        }
        val details = passengerInputs.map { (seat, input) -> seat to input.text.toString().trim() }
        if (details.any { it.second.isBlank() }) {
            showError("Isi nama semua penumpang sesuai kursi.")
            return
        }
        if (!b.cbTerms.isChecked) {
            showError("Setujui syarat dan ketentuan pemesanan.")
            return
        }
        val payMethod = selectedPaymentMethod()
        if (payMethod.isBlank()) {
            showError("Pilih metode pembayaran.")
            return
        }
        val s = DataRepository.getScheduleById(scheduleId) ?: return
        val subtotal = s.price * pax
        val fee = pax * 5000
        val total = subtotal + fee
        val (deposit, remaining, counter) = paymentAmounts(total, payMethod)
        val label = when (payMethod) {
            "midtrans" -> "Midtrans Payment Gateway"
            "midtrans-installment" -> "Midtrans DP 50% + Pelunasan saat Keberangkatan"
            else -> "Bayar di Loket Agen"
        }
        val code = "SS-" + SimpleDateFormat("yyMMdd", Locale.US).format(Date()) + "-" + UUID.randomUUID().toString().take(4).uppercase()
        val booking = Booking(
            code = code, userId = session.id(), routeId = s.routeId, scheduleId = s.id,
            originId = s.originId, destinationId = s.destinationId, originName = s.originName, destinationName = s.destinationName,
            originTerminal = s.originTerminal, destinationTerminal = s.destinationTerminal, travelDate = date,
            departure = s.departure, arrival = s.arrival, durationMinutes = s.durationMinutes, distanceKm = s.distanceKm,
            busName = s.busName, busClass = s.busClass, operatorName = s.operatorName.ifBlank { s.operator }, plate = s.plate,
            price = s.price, total = total, serviceFee = fee, passengers = pax, seats = seats, seatNumbers = seats,
            passengerDetails = details.map { PassengerDetail(it.first, it.second) }, status = "Terjadwal",
            paymentStatus = when (payMethod) {
                "counter" -> "Menunggu Pembayaran Lunas di Loket Agen"
                "midtrans-installment" -> "Menunggu DP 50% (Midtrans)"
                else -> "Menunggu Pembayaran (Midtrans)"
            },
            paymentMethod = payMethod, paymentLabel = label,
            ticketIssued = payMethod != "midtrans-installment",
            downPayment = deposit, remainingPayment = remaining, counterPaymentAmount = counter,
            depositPaid = if (payMethod == "midtrans-installment") false else null,
            paidAmount = if (payMethod == "midtrans-installment") 0 else null,
            createdAt = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date()),
            contactName = name, contactEmail = email, contactPhone = phone, notes = notes
        )
        b.btnPay.isEnabled = false
        b.btnPay.text = "Menyimpan pesanan..."
        lifecycleScope.launch {
            try {
                val res = ApiClient.service(this@CheckoutActivity).createBooking(BookingSubmitRequest(booking))
                val saved = res.booking ?: booking
                if (payMethod == "counter") {
                    openTicket(saved)
                } else {
                    startMidtrans(saved, payMethod, deposit ?: total, name, email, phone, s.busName)
                }
            } catch (e: Exception) {
                showError(e.userMessage("Gagal menyimpan pesanan. Cek koneksi API."))
                b.btnPay.isEnabled = true
                b.btnPay.text = "Konfirmasi & Bayar"
            }
        }
    }

    private fun startMidtrans(
        booking: Booking,
        method: String,
        amount: Int,
        name: String,
        email: String,
        phone: String,
        busName: String
    ) {
        b.btnPay.text = "Menyiapkan pembayaran..."
        lifecycleScope.launch {
            var redirect: String? = null
            var failure: String? = null
            try {
                val body = MidtransDirect.snapBody(
                    orderId = booking.code,
                    amount = amount,
                    name = name,
                    email = email,
                    phone = phone,
                    busName = busName,
                    seats = booking.seats ?: emptyList()
                )
                val res = ApiClient.service(this@CheckoutActivity).snapCreate(
                    MidtransDirect.SNAP_URL,
                    MidtransDirect.authHeader(),
                    body
                )
                redirect = res.redirectUrl?.takeIf { it.isNotBlank() }
                if (redirect == null) failure = res.message ?: "Tautan pembayaran Midtrans tidak tersedia."
            } catch (e: Exception) {
                failure = e.userMessage("Gagal memulai pembayaran Midtrans.")
            }
            openTicket(booking, redirect, failure)
            finish()
        }
    }

    private fun openTicket(booking: Booking, redirect: String? = null, error: String? = null) {
        startActivity(Intent(this, TicketActivity::class.java).apply {
            putExtra("booking_json", Gson().toJson(booking))
            if (!redirect.isNullOrBlank()) putExtra("payment_redirect", redirect)
            if (!error.isNullOrBlank()) putExtra("payment_error", error)
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_NEW_TASK
        })
    }

    private fun showError(message: String) {
        b.tvError.text = message
        b.tvError.visibility = View.VISIBLE
    }
}
