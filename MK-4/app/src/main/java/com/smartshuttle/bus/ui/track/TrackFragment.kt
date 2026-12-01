package com.smartshuttle.bus.ui.track

import android.animation.ValueAnimator
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.animation.LinearInterpolator
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.res.ResourcesCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.smartshuttle.bus.R
import com.smartshuttle.bus.data.api.ApiClient
import com.smartshuttle.bus.data.model.Booking
import com.smartshuttle.bus.data.session.SessionManager
import com.smartshuttle.bus.databinding.FragmentTrackBinding
import com.smartshuttle.bus.ui.main.MainActivity
import com.smartshuttle.bus.util.Format
import com.smartshuttle.bus.util.userMessage
import kotlinx.coroutines.launch

class TrackFragment : Fragment() {
    private var _b: FragmentTrackBinding? = null
    private val b get() = _b!!
    private lateinit var session: SessionManager
    private var bookings: List<Booking> = emptyList()
    private var current: Booking? = null
    private var pendingLookup = false
    private var speed = 1
    private var animator: ValueAnimator? = null
    private var playing = false

    private fun isCompleted(booking: Booking?): Boolean =
        booking != null && (booking.previewCompleted || booking.status.equals("Selesai", true))

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _b = FragmentTrackBinding.inflate(inflater, container, false)
        return b.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        session = SessionManager(requireContext())
        b.btnTrack.setOnClickListener { lookup() }
        b.btnLoadMine.setOnClickListener { loadMine() }
        b.btnPlay.setOnClickListener { togglePlay() }
        b.btnReset.setOnClickListener { resetPreview() }
        b.chipSpeed.setOnCheckedStateChangeListener { _, _ ->
            speed = when (b.chipSpeed.checkedChipId) {
                R.id.chip2x -> 2
                R.id.chip4x -> 4
                else -> 1
            }
            if (playing) {
                startPreview()
            }
        }
        if (session.isLoggedIn()) loadMine()
        (activity as? MainActivity)?.consumeTrackCode()?.let { prefill(it) }
    }

    fun prefill(code: String) {
        if (_b == null) return
        b.etCode.setText(code)
        if (bookings.isNotEmpty()) {
            lookup()
        } else {
            pendingLookup = true
            if (!session.isLoggedIn()) {
                b.tvMsg.text = "Masuk untuk memuat kode booking Anda, lalu tekan Lacak."
                b.tvMsg.visibility = View.VISIBLE
            }
        }
    }

    private fun loadMine() {
        if (!session.isLoggedIn()) {
            b.tvMsg.text = "Masuk untuk memuat kode booking Anda."
            b.tvMsg.visibility = View.VISIBLE
            return
        }
        b.progress.visibility = View.VISIBLE
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                bookings = ApiClient.service(requireContext()).myBookings().bookings ?: emptyList()
                b.tvMsg.text = if (bookings.isEmpty()) "Belum ada booking. Masukkan kode manual." else "Ditemukan ${bookings.size} booking. Masukkan kode untuk melacak."
                b.tvMsg.visibility = View.VISIBLE
                if (pendingLookup) {
                    pendingLookup = false
                    lookup()
                }
            } catch (e: Exception) {
                b.tvMsg.text = e.userMessage("Gagal memuat booking.")
                b.tvMsg.visibility = View.VISIBLE
            } finally {
                b.progress.visibility = View.GONE
            }
        }
    }

    private fun lookup() {
        val code = b.etCode.text.toString().trim().uppercase()
        if (code.isBlank()) {
            b.tvMsg.text = "Masukkan kode booking."
            b.tvMsg.visibility = View.VISIBLE
            return
        }
        val booking = bookings.find { it.code.equals(code, true) }
        if (booking == null) {
            b.result.visibility = View.GONE
            b.tvMsg.text = "Kode tidak ditemukan di akun ini. Pastikan Anda login dengan akun yang sama dan kode benar."
            b.tvMsg.visibility = View.VISIBLE
            return
        }
        current = if (isCompleted(booking)) booking.copy(status = "Selesai", previewCompleted = true) else booking
        b.tvMsg.visibility = View.GONE
        b.result.visibility = View.VISIBLE
        b.tvCode.text = booking.code
        b.tvStatus.text = current?.status?.ifBlank { "Terjadwal" } ?: "Terjadwal"
        b.tvRoute.text = "${booking.originName} -> ${booking.destinationName}"
        b.tvDate.text = "${Format.date(booking.travelDate)} - ${booking.departure} - ${booking.arrival}"
        b.tvBus.text = "${booking.operatorName} - ${booking.busName}"
        b.tvSeats.text = "Kursi: ${(booking.seats ?: booking.seatNumbers ?: emptyList()).joinToString(", ")}"
        b.tvPayment.text = "Pembayaran: ${booking.paymentStatus.ifBlank { booking.paymentLabel }}"
        b.routeMap.setLabels(
            booking.originTerminal.ifBlank { booking.originName },
            booking.destinationTerminal.ifBlank { booking.destinationName }
        )
        buildStops(booking)
        resetPreview()
    }

    private fun buildStops(booking: Booking) {
        val container = b.stopsContainer
        container.removeAllViews()
        val origin = booking.originTerminal.ifBlank { booking.originName }
        val destination = booking.destinationTerminal.ifBlank { booking.destinationName }
        val stops = listOf(
            origin to 0f,
            "Titik istirahat" to 0.34f,
            "Titik istirahat" to 0.68f,
            destination to 1f
        )
        val font = ResourcesCompat.getFont(requireContext(), R.font.inter)
        stops.forEach { _ ->
            container.addView(TextView(requireContext()).apply {
                textSize = 12f
                typeface = font
                setPadding(0, dp(5), 0, dp(5))
            })
        }
        updateStopsUi(booking, b.routeMap.progress)
    }

    private fun updateStopsUi(booking: Booking, progress: Float) {
        val container = b.stopsContainer
        val origin = booking.originTerminal.ifBlank { booking.originName }
        val destination = booking.destinationTerminal.ifBlank { booking.destinationName }
        val stops = listOf(origin to 0f, "Titik istirahat" to 0.34f, "Titik istirahat" to 0.68f, destination to 1f)
        for (i in 0 until container.childCount) {
            val tv = container.getChildAt(i) as? TextView ?: continue
            val (name, fraction) = stops.getOrNull(i) ?: continue
            val done = progress >= fraction - 0.001f
            val next = !done && (i == 0 || progress >= (stops.getOrNull(i - 1)?.second ?: 0f) - 0.001f)
            val marker = when { done -> "[x]"; next -> "[>]"; else -> "[ ]" }
            val status = when {
                progress >= 0.999f && fraction >= 0.999f -> "Selesai - tujuan"
                done -> "Selesai"
                next && progress <= 0f && fraction == 0f -> "Titik awal"
                next -> "Berikutnya"
                else -> "Menunggu"
            }
            tv.text = "$marker  $name  -  ${timeAt(booking.departure, booking.durationMinutes, fraction)}  ($status)"
            tv.setTextColor(requireContext().getColor(if (done || next) R.color.navy else R.color.muted))
        }
    }

    private fun timeAt(departure: String, durationMinutes: Int, fraction: Float): String {
        val parts = departure.split(":").map { it.toIntOrNull() ?: 0 }
        val total = (parts.getOrElse(0) { 0 } * 60 + parts.getOrElse(1) { 0 } + (durationMinutes * fraction).toInt()) % 1440
        return "%02d:%02d".format(total / 60, total % 60)
    }

    private fun togglePlay() {
        val booking = current ?: return
        if (isCompleted(booking)) {
            b.tvMapStatus.text = "Perjalanan sudah selesai dan tidak dapat diputar ulang."
            return
        }
        if (booking.status.equals("Dibatalkan", true)) return
        if (playing) {
            animator?.cancel()
            playing = false
            b.btnPlay.text = "Lanjutkan"
            b.tvMapStatus.text = "Pratinjau dijeda pada ${(b.routeMap.progress * 100).toInt()}%."
            return
        }
        if (b.routeMap.progress >= 0.999f) {
            b.routeMap.progress = 0f
            updateProgressUi(0f)
        }
        startPreview()
    }

    private fun startPreview() {
        val booking = current ?: return
        if (isCompleted(booking) || booking.status.equals("Dibatalkan", true)) return
        animator?.cancel()
        val start = b.routeMap.progress
        val duration = (((1f - start) * 45000f) / speed).toLong().coerceAtLeast(250L)
        animator = ValueAnimator.ofFloat(start, 1f).apply {
            this.duration = duration
            interpolator = LinearInterpolator()
            addUpdateListener { updateProgressUi(it.animatedValue as Float) }
            addListener(object : android.animation.AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: android.animation.Animator) {
                    if (!playing) return
                    playing = false
                    finishPreview()
                }
            })
            start()
        }
        playing = true
        b.btnPlay.text = "Jeda"
        b.tvMapStatus.text = "Memutar pratinjau rute - kecepatan ${speed}x"
    }

    private fun finishPreview() {
        val booking = current ?: return
        if (isCompleted(booking)) {
            updateCompletedUi("Perjalanan selesai.")
            return
        }

        animator?.cancel()
        playing = false
        b.btnPlay.text = "Perjalanan Selesai"
        b.btnPlay.isEnabled = false
        b.btnReset.isEnabled = false
        updateProgressUi(1f)
        b.tvMapStatus.text = "Menyimpan status perjalanan selesai..."

        viewLifecycleOwner.lifecycleScope.launch {
            try {
                val res = ApiClient.service(requireContext()).completePreview(
                    mapOf("action" to "preview_completed", "code" to booking.code)
                )
                if (!res.success) throw IllegalStateException(res.message ?: "Gagal menyimpan status selesai.")
                val updated = booking.copy(status = "Selesai", previewCompleted = true)
                current = updated
                bookings = bookings.map { if (it.code.equals(booking.code, true)) updated else it }
                updateCompletedUi("Perjalanan selesai dan tersimpan pada tiket ini.")
            } catch (e: Exception) {
                updateCompletedUi(e.userMessage("Pratinjau selesai, tetapi status belum berhasil disimpan. Tekan Lacak untuk mencoba lagi."))
            }
        }
    }

    private fun updateCompletedUi(message: String) {
        animator?.cancel()
        playing = false
        b.btnPlay.text = "Perjalanan Selesai"
        b.btnPlay.isEnabled = false
        b.btnReset.isEnabled = false
        updateProgressUi(1f)
        b.tvMapStatus.text = message
    }

    private fun resetPreview() {
        animator?.cancel()
        playing = false
        b.btnPlay.text = "Pratinjau Rute"
        b.routeMap.progress = 0f
        val booking = current
        val status = booking?.status.orEmpty()
        when {
            isCompleted(booking) -> {
                updateProgressUi(1f)
                b.btnPlay.text = "Perjalanan Selesai"
                b.btnPlay.isEnabled = false
                b.btnReset.isEnabled = false
                b.tvMapStatus.text = "Perjalanan sudah selesai dan tidak dapat diputar ulang."
            }
            status.equals("Dibatalkan", true) -> {
                updateProgressUi(0f)
                b.tvMapStatus.text = "Pesanan dibatalkan. Pratinjau tidak tersedia."
                b.btnPlay.isEnabled = false
                b.btnReset.isEnabled = false
            }
            else -> {
                updateProgressUi(0f)
                b.tvMapStatus.text = "Pratinjau rute siap diputar."
                b.btnPlay.text = "Pratinjau Rute"
                b.btnPlay.isEnabled = true
                b.btnReset.isEnabled = true
            }
        }
    }

    private fun updateProgressUi(progress: Float) {
        b.routeMap.progress = progress
        b.progressTrip.progress = (progress * 100).toInt()
        b.tvProgress.text = "${(progress * 100).toInt()}% perjalanan"
        val booking = current
        if (booking != null) {
            val remainingMinutes = ((1f - progress) * booking.durationMinutes).toInt()
            val status = when {
                isCompleted(booking) -> "Perjalanan selesai."
                booking.status.equals("Dibatalkan", true) -> "Pesanan dibatalkan."
                progress >= 0.999f -> "Bus telah tiba di tujuan."
                progress > 0f -> "Bus sedang dalam perjalanan."
                else -> "Menunggu keberangkatan sesuai jadwal."
            }
            b.tvProgress.text = "${(progress * 100).toInt()}% - $status"
            b.tvEta.text = if (progress >= 0.999f) {
                "Tiba di ${booking.destinationTerminal.ifBlank { booking.destinationName }}"
            } else {
                "Estimasi tiba ${booking.arrival} - sisa ${Format.duration(remainingMinutes)}"
            }
            if (b.stopsContainer.childCount > 0) updateStopsUi(booking, progress)
        }
    }

    override fun onDestroyView() {
        animator?.cancel()
        animator = null
        super.onDestroyView()
        _b = null
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
}
