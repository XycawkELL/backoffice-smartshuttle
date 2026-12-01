package com.smartshuttle.bus.ui.booking

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.widget.GridLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import androidx.lifecycle.lifecycleScope
import com.google.android.material.chip.Chip
import com.smartshuttle.bus.R
import com.smartshuttle.bus.data.DataRepository
import com.smartshuttle.bus.data.model.Schedule
import com.smartshuttle.bus.databinding.ActivityBusDetailBinding
import com.smartshuttle.bus.util.Format
import kotlinx.coroutines.launch

class BusDetailActivity : AppCompatActivity() {
    private lateinit var b: ActivityBusDetailBinding
    private lateinit var schedule: Schedule
    private lateinit var date: String
    private var pax = 1
    private val selected = linkedSetOf<Int>()
    private var occupied = setOf<Int>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        b = ActivityBusDetailBinding.inflate(layoutInflater)
        setContentView(b.root)
        b.btnBack.setOnClickListener { finish() }
        val id = intent.getStringExtra("scheduleId") ?: return finish()
        date = intent.getStringExtra("date") ?: DataRepository.todayIso()
        pax = intent.getIntExtra("passengers", 1)
        lifecycleScope.launch {
            DataRepository.refresh(this@BusDetailActivity)
            schedule = DataRepository.getScheduleById(id) ?: return@launch finish()
            occupied = DataRepository.occupiedSeats(schedule, date)
            val available = DataRepository.availableSeatCount(schedule, date)
            if (available < pax) {
                val previous = pax
                pax = available
                selected.clear()
                if (available == 0) {
                    Format.toast(this@BusDetailActivity, "Tidak ada kursi kosong pada jadwal ini. Silakan pilih jadwal lain.")
                } else if (previous > available) {
                    Format.toast(this@BusDetailActivity, "Hanya tersedia $available kursi. Jumlah penumpang disesuaikan.")
                }
            }
            bind()
        }
        b.btnContinue.setOnClickListener { continueBooking() }
    }

    private fun bind() {
        b.tvOperator.text = schedule.operatorName.ifBlank { schedule.operator }
        b.tvBus.text = "${schedule.busName} - ${schedule.busClass}"
        b.tvRoute.text = "${schedule.originName} - ${schedule.destinationName}"
        b.tvDate.text = Format.date(date)
        b.tvDep.text = schedule.departure
        b.tvArr.text = if (schedule.arrivalDayOffset > 0) "${schedule.arrival} (+1)" else schedule.arrival
        b.tvDur.text = Format.duration(schedule.durationMinutes)
        b.tvPrice.text = Format.currency(schedule.price)
        b.tvPriceNote.text = "per penumpang"
        b.tvFacilities.text = (schedule.facilities ?: schedule.amenities ?: emptyList()).joinToString(" - ")
        val capacity = schedule.seatCapacity.coerceAtLeast(4)
        val available = DataRepository.availableSeatCount(schedule, date)
        b.tvRemaining.text = "Sisa $available dari $capacity kursi"
        b.tvPlateDriver.text = listOfNotNull(
            schedule.plate.takeIf { it.isNotBlank() }?.let { "Plat $it" },
            schedule.driverName.takeIf { it.isNotBlank() }?.let { "Driver $it" }
        ).joinToString(" - ")
        b.tvSeatHint.text = if (pax == 0) {
            "Tidak ada kursi kosong pada jadwal ini. Silakan pilih jadwal lain."
        } else {
            "Pilih $pax kursi sesuai jumlah penumpang. Maksimal $available penumpang untuk jadwal ini; kursi terisi ditandai abu-abu."
        }
        buildItinerary()
        buildAmenities()
        buildServiceInfo()
        renderSeats()
        updateSummary()
    }

    private fun buildItinerary() {
        val container = b.itineraryContainer
        container.removeAllViews()
        val mid = addMinutes(schedule.departure, schedule.durationMinutes / 2)
        addItineraryRow(schedule.departure, schedule.originTerminal.ifBlank { schedule.originName }, "Terminal asal", false)
        addItineraryRow(mid, "Perjalanan ${Format.duration(schedule.durationMinutes)}", "${schedule.distanceKm} km - ${schedule.busClass}", false)
        addItineraryRow(mid, "Titik istirahat", "Perkiraan setengah perjalanan", false)
        addItineraryRow(
            if (schedule.arrivalDayOffset > 0) "${schedule.arrival} (+1)" else schedule.arrival,
            schedule.destinationTerminal.ifBlank { schedule.destinationName },
            "Terminal tujuan",
            true
        )
    }

    private fun addItineraryRow(time: String, title: String, subtitle: String, last: Boolean) {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(4), 0, dp(4))
        }
        val rail = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(dp(24), LinearLayout.LayoutParams.WRAP_CONTENT)
        }
        rail.addView(TextView(this).apply {
            text = "\u25CF"
            setTextColor(getColor(R.color.primary))
            textSize = 12f
        })
        if (!last) {
            rail.addView(android.view.View(this).apply {
                setBackgroundColor(getColor(R.color.border))
                layoutParams = LinearLayout.LayoutParams(dp(2), dp(34))
            })
        }
        val text = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            setPadding(dp(8), 0, 0, 0)
        }
        text.addView(TextView(this).apply {
            this.text = title
            setTextColor(getColor(R.color.navy))
            textSize = 14f
            setTypeface(ResourcesCompat.getFont(this@BusDetailActivity, R.font.inter), android.graphics.Typeface.BOLD)
        })
        text.addView(TextView(this).apply {
            this.text = subtitle
            setTextColor(getColor(R.color.muted))
            textSize = 12f
            setTypeface(ResourcesCompat.getFont(this@BusDetailActivity, R.font.inter))
        })
        text.addView(TextView(this).apply {
            this.text = time
            setTextColor(getColor(R.color.primary_dark))
            textSize = 12f
            setTypeface(ResourcesCompat.getFont(this@BusDetailActivity, R.font.inter), android.graphics.Typeface.BOLD)
        })
        row.addView(rail)
        row.addView(text)
        b.itineraryContainer.addView(row)
    }

    private fun buildAmenities() {
        b.chipAmenities.removeAllViews()
        val facilities = schedule.facilities ?: schedule.amenities ?: emptyList()
        facilities.forEach { facility ->
            b.chipAmenities.addView(Chip(this).apply {
                text = facility
                isCheckable = false
                isClickable = false
                textSize = 12f
                setTypeface(ResourcesCompat.getFont(this@BusDetailActivity, R.font.inter))
            })
        }
    }

    private fun buildServiceInfo() {
        val container = b.serviceInfoContainer
        container.removeAllViews()
        addInfoRow("Kelas bus", schedule.busClass.ifBlank { "-" })
        addInfoRow("Kapasitas", "${schedule.seatCapacity} kursi")
        addInfoRow("Jarak tempuh", "${schedule.distanceKm} km")
        addInfoRow("Durasi", Format.duration(schedule.durationMinutes))
        if (schedule.plate.isNotBlank()) addInfoRow("Nomor polisi", schedule.plate)
        if (schedule.driverName.isNotBlank()) addInfoRow("Driver", schedule.driverName)
        if (schedule.tripNote.isNotBlank()) addInfoRow("Catatan", schedule.tripNote)
    }

    private fun addInfoRow(label: String, value: String) {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(5), 0, dp(5))
        }
        row.addView(TextView(this).apply {
            text = label
            setTextColor(getColor(R.color.muted))
            textSize = 12f
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            setTypeface(ResourcesCompat.getFont(this@BusDetailActivity, R.font.inter))
        })
        row.addView(TextView(this).apply {
            text = value
            setTextColor(getColor(R.color.navy))
            textSize = 12f
            gravity = Gravity.END
            setTypeface(ResourcesCompat.getFont(this@BusDetailActivity, R.font.inter), android.graphics.Typeface.BOLD)
        })
        b.serviceInfoContainer.addView(row)
    }

    private fun renderSeats() {
        val grid = b.gridSeats
        grid.removeAllViews()
        val cap = schedule.seatCapacity.coerceAtLeast(4)
        grid.columnCount = 5
        val seats = schedule.seats ?: (1..cap).toList()
        var row = 0
        var colInRow = 0
        for (seat in seats) {
            if (colInRow == 2) addAisle(grid, row, 2)
            val col = if (colInRow < 2) colInRow else colInRow + 1
            val tv = TextView(this).apply {
                text = seat.toString()
                gravity = Gravity.CENTER
                textSize = 12f
                setTypeface(ResourcesCompat.getFont(this@BusDetailActivity, R.font.inter))
                val size = (44 * resources.displayMetrics.density).toInt()
                layoutParams = GridLayout.LayoutParams(GridLayout.spec(row), GridLayout.spec(col)).apply {
                    width = size
                    height = size
                    setMargins(6, 6, 6, 6)
                }
            }
            styleSeat(tv, seat)
            tv.setOnClickListener { toggleSeat(seat) }
            grid.addView(tv)
            colInRow++
            if (colInRow == 4) {
                colInRow = 0
                row++
            }
        }
    }

    private fun addAisle(grid: GridLayout, row: Int, col: Int) {
        val v = TextView(this).apply {
            layoutParams = GridLayout.LayoutParams(GridLayout.spec(row), GridLayout.spec(col)).apply {
                width = (24 * resources.displayMetrics.density).toInt()
                height = (44 * resources.displayMetrics.density).toInt()
            }
        }
        grid.addView(v)
    }

    private fun styleSeat(tv: TextView, seat: Int) {
        when {
            occupied.contains(seat) -> {
                tv.setBackgroundResource(R.drawable.bg_seat_occupied)
                tv.setTextColor(Color.parseColor("#64748B"))
            }
            selected.contains(seat) -> {
                tv.setBackgroundResource(R.drawable.bg_seat_selected)
                tv.setTextColor(Color.WHITE)
            }
            else -> {
                tv.setBackgroundResource(R.drawable.bg_seat_available)
                tv.setTextColor(ContextCompat.getColor(this, R.color.primary_dark))
            }
        }
    }

    private fun toggleSeat(seat: Int) {
        if (occupied.contains(seat)) return
        if (selected.contains(seat)) selected.remove(seat)
        else {
            if (selected.size >= pax) {
                android.widget.Toast.makeText(this, "Maksimal $pax kursi sesuai jumlah penumpang.", android.widget.Toast.LENGTH_SHORT).show()
                return
            }
            selected.add(seat)
        }
        renderSeats()
        updateSummary()
    }

    private fun updateSummary() {
        b.tvSelectedSeats.text = if (selected.isEmpty()) "Belum ada kursi dipilih" else selected.sorted().joinToString(", ") { "Kursi $it" }
        val total = schedule.price * pax
        val fee = pax * 5000
        b.tvSubtotal.text = Format.currency(total)
        b.tvFee.text = Format.currency(fee)
        b.tvTotal.text = Format.currency(total + fee)
        b.btnContinue.isEnabled = pax > 0 && selected.size == pax
        b.btnContinue.alpha = if (b.btnContinue.isEnabled) 1f else 0.5f
    }

    private fun continueBooking() {
        if (selected.size != pax) {
            android.widget.Toast.makeText(this, "Pilih $pax kursi terlebih dahulu.", android.widget.Toast.LENGTH_SHORT).show()
            return
        }
        startActivity(Intent(this, CheckoutActivity::class.java).apply {
            putExtra("scheduleId", schedule.id)
            putExtra("date", date)
            putExtra("passengers", pax)
            putExtra("seats", selected.sorted().joinToString(","))
        })
    }

    private fun addMinutes(time: String, minutes: Int): String {
        val parts = time.split(":").map { it.toIntOrNull() ?: 0 }
        val total = (parts.getOrElse(0) { 0 } * 60 + parts.getOrElse(1) { 0 } + minutes) % 1440
        return "%02d:%02d".format(total / 60, total % 60)
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
}
