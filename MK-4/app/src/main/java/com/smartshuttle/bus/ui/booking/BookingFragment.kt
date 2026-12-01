package com.smartshuttle.bus.ui.booking

import android.app.DatePickerDialog
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.smartshuttle.bus.data.DataRepository
import com.smartshuttle.bus.databinding.FragmentBookingBinding
import kotlinx.coroutines.launch
import java.util.Calendar

class BookingFragment : Fragment() {
    private var _b: FragmentBookingBinding? = null
    private val b get() = _b!!

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _b = FragmentBookingBinding.inflate(inflater, container, false)
        return b.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        setupDate()
        viewLifecycleOwner.lifecycleScope.launch {
            DataRepository.refresh(requireContext())
            val names = DataRepository.allCities().map { it.name }
            val ad = ArrayAdapter(requireContext(), android.R.layout.simple_spinner_dropdown_item, names)
            b.spOrigin.adapter = ad; b.spDestination.adapter = ad
            val j = names.indexOf("Jakarta"); val bd = names.indexOf("Bandung")
            if (j >= 0) b.spOrigin.setSelection(j); if (bd >= 0) b.spDestination.setSelection(bd)
        }
        b.btnSwap.setOnClickListener {
            val o = b.spOrigin.selectedItemPosition; val d = b.spDestination.selectedItemPosition
            b.spOrigin.setSelection(d); b.spDestination.setSelection(o)
        }
        b.btnSearch.setOnClickListener {
            val cities = DataRepository.allCities()
            val o = cities.getOrNull(b.spOrigin.selectedItemPosition) ?: return@setOnClickListener
            val d = cities.getOrNull(b.spDestination.selectedItemPosition) ?: return@setOnClickListener
            val date = b.etDate.text.toString()
            val pax = b.spPassengers.selectedItem?.toString()?.toIntOrNull() ?: 1
            if (o.id == d.id) { b.tvError.text = "Kota asal dan tujuan tidak boleh sama."; b.tvError.visibility = View.VISIBLE; return@setOnClickListener }
            b.tvError.visibility = View.GONE
            startActivity(Intent(requireContext(), ResultsActivity::class.java).apply {
                putExtra("originId", o.id); putExtra("destinationId", d.id); putExtra("date", date); putExtra("passengers", pax)
            })
        }
    }

    private fun setupDate() {
        val cal = Calendar.getInstance()
        b.etDate.setText(DataRepository.todayIso())
        b.etDate.setOnClickListener {
            DatePickerDialog(requireContext(), { _, y, m, d -> b.etDate.setText("%04d-%02d-%02d".format(y, m+1, d)) },
                cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).apply { datePicker.minDate = cal.timeInMillis }.show()
        }
    }
    override fun onDestroyView() { super.onDestroyView(); _b = null }
}
