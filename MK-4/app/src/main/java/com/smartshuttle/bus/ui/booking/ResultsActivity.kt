package com.smartshuttle.bus.ui.booking

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.res.ResourcesCompat
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.smartshuttle.bus.R
import com.smartshuttle.bus.data.DataRepository
import com.smartshuttle.bus.data.model.Schedule
import com.smartshuttle.bus.databinding.ActivityResultsBinding
import com.smartshuttle.bus.databinding.DialogResultsFilterBinding
import com.smartshuttle.bus.util.Format
import kotlinx.coroutines.launch

class ResultsActivity : AppCompatActivity() {
    private lateinit var b: ActivityResultsBinding
    private lateinit var originId: String
    private lateinit var destId: String
    private lateinit var date: String
    private var pax = 1
    private var all: List<Schedule> = emptyList()

    private val operatorFilter = linkedSetOf<String>()
    private val classFilter = linkedSetOf<String>()
    private val facilityFilter = linkedSetOf<String>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        b = ActivityResultsBinding.inflate(layoutInflater)
        setContentView(b.root)
        originId = intent.getStringExtra("originId") ?: ""
        destId = intent.getStringExtra("destinationId") ?: ""
        date = intent.getStringExtra("date") ?: DataRepository.todayIso()
        pax = intent.getIntExtra("passengers", 1)
        b.btnBack.setOnClickListener { finish() }
        b.btnEdit.setOnClickListener { finish() }
        b.rv.layoutManager = LinearLayoutManager(this)
        b.chipSort.setOnCheckedStateChangeListener { _, _ -> render() }
        b.btnFilter.setOnClickListener { showFilterDialog() }
        load()
    }

    private fun load() {
        b.progress.visibility = View.VISIBLE
        lifecycleScope.launch {
            DataRepository.refresh(this@ResultsActivity)
            val o = DataRepository.allCities().find { it.id == originId }?.name ?: originId
            val d = DataRepository.allCities().find { it.id == destId }?.name ?: destId
            b.tvTitle.text = "$o - $d"
            b.tvSubtitle.text = "${Format.date(date)} - $pax penumpang"
            all = DataRepository.search(originId, destId, date)
                .filter { DataRepository.availableSeatCount(it, date) >= pax }
            b.progress.visibility = View.GONE
            render()
        }
    }

    private fun filtered(): List<Schedule> = all.filter { s ->
        val operator = s.operatorName.ifBlank { s.operator }
        val facilities = s.facilities ?: s.amenities ?: emptyList()
        (operatorFilter.isEmpty() || operatorFilter.contains(operator)) &&
            (classFilter.isEmpty() || classFilter.contains(s.busClass)) &&
            (facilityFilter.isEmpty() || facilityFilter.all { facilities.contains(it) })
    }

    private fun render() {
        val base = filtered()
        val sorted = when (b.chipSort.checkedChipId) {
            R.id.chipDepart -> base.sortedBy { it.departure }
            R.id.chipDuration -> base.sortedBy { it.durationMinutes }
            else -> base.sortedBy { it.price }
        }
        val active = operatorFilter.size + classFilter.size + facilityFilter.size
        b.btnFilter.text = if (active > 0) "Filter ($active)" else "Filter"
        b.tvFilterInfo.visibility = if (active > 0) View.VISIBLE else View.GONE
        if (active > 0) {
            val parts = mutableListOf<String>()
            if (operatorFilter.isNotEmpty()) parts += operatorFilter.joinToString(", ")
            if (classFilter.isNotEmpty()) parts += classFilter.joinToString(", ")
            if (facilityFilter.isNotEmpty()) parts += facilityFilter.joinToString(", ")
            b.tvFilterInfo.text = "Filter aktif: ${parts.joinToString(" - ")}"
        }
        b.tvCount.text = if (active > 0) {
            "${sorted.size} dari ${all.size} bus cocok"
        } else {
            "${sorted.size} bus ditemukan"
        }
        b.empty.visibility = if (sorted.isEmpty()) View.VISIBLE else View.GONE
        b.rv.adapter = ResultsAdapter(sorted, date) { s ->
            startActivity(Intent(this@ResultsActivity, BusDetailActivity::class.java).apply {
                putExtra("scheduleId", s.id)
                putExtra("date", date)
                putExtra("passengers", pax)
            })
        }
    }

    private fun showFilterDialog() {
        val dialogBinding = DialogResultsFilterBinding.inflate(layoutInflater)
        val operators = all.map { it.operatorName.ifBlank { it.operator } }.filter { it.isNotBlank() }.distinct().sorted()
        val classes = all.map { it.busClass }.filter { it.isNotBlank() }.distinct().sorted()
        val facilities = all.flatMap { it.facilities ?: it.amenities ?: emptyList() }.filter { it.isNotBlank() }.distinct().sorted()
        fillChips(dialogBinding.chipOperators, operators, operatorFilter)
        fillChips(dialogBinding.chipClasses, classes, classFilter)
        fillChips(dialogBinding.chipFacilities, facilities, facilityFilter)

        MaterialAlertDialogBuilder(this)
            .setTitle("Filter Pencarian")
            .setView(dialogBinding.root)
            .setPositiveButton("Terapkan") { _, _ ->
                collectChips(dialogBinding.chipOperators, operatorFilter)
                collectChips(dialogBinding.chipClasses, classFilter)
                collectChips(dialogBinding.chipFacilities, facilityFilter)
                render()
            }
            .setNeutralButton("Reset") { _, _ ->
                operatorFilter.clear()
                classFilter.clear()
                facilityFilter.clear()
                render()
            }
            .setNegativeButton("Batal", null)
            .show()
    }

    private fun fillChips(group: ChipGroup, values: List<String>, selected: Set<String>) {
        group.removeAllViews()
        values.forEach { value ->
            val chip = Chip(this).apply {
                text = value
                isCheckable = true
                isChecked = selected.contains(value)
                textSize = 12f
                setTypeface(ResourcesCompat.getFont(this@ResultsActivity, R.font.inter))
            }
            group.addView(chip)
        }
    }

    private fun collectChips(group: ChipGroup, target: MutableSet<String>) {
        target.clear()
        for (i in 0 until group.childCount) {
            val chip = group.getChildAt(i) as? Chip ?: continue
            if (chip.isChecked) target.add(chip.text.toString())
        }
    }

    class ResultsAdapter(private val items: List<Schedule>, private val date: String, private val onClick: (Schedule) -> Unit) : RecyclerView.Adapter<ResultsAdapter.VH>() {
        class VH(v: View) : RecyclerView.ViewHolder(v) {
            val operator: TextView = v.findViewById(R.id.tvOperator)
            val bus: TextView = v.findViewById(R.id.tvBus)
            val dep: TextView = v.findViewById(R.id.tvDep)
            val arr: TextView = v.findViewById(R.id.tvArr)
            val dur: TextView = v.findViewById(R.id.tvDur)
            val price: TextView = v.findViewById(R.id.tvPrice)
            val seats: TextView = v.findViewById(R.id.tvSeats)
            val badge: TextView = v.findViewById(R.id.tvClass)
        }

        override fun onCreateViewHolder(p: ViewGroup, t: Int) = VH(LayoutInflater.from(p.context).inflate(R.layout.item_result_bus, p, false))
        override fun getItemCount() = items.size
        override fun onBindViewHolder(h: VH, i: Int) {
            val s = items[i]
            h.operator.text = s.operatorName.ifBlank { s.operator }
            h.bus.text = s.busName
            h.dep.text = s.departure
            h.arr.text = if (s.arrivalDayOffset > 0) "${s.arrival} (+1)" else s.arrival
            h.dur.text = Format.duration(s.durationMinutes)
            h.price.text = Format.currency(s.price)
            h.seats.text = "Sisa ${DataRepository.availableSeatCount(s, date)} dari ${s.seatCapacity} kursi - ${s.originTerminal}"
            h.badge.text = s.busClass
            h.itemView.setOnClickListener { onClick(s) }
        }
    }
}
