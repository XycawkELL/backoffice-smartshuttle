package com.smartshuttle.bus.ui.home

import android.app.DatePickerDialog
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.ImageView
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.smartshuttle.bus.R
import com.smartshuttle.bus.data.DataRepository
import com.smartshuttle.bus.databinding.FragmentHomeBinding
import com.smartshuttle.bus.ui.main.MainActivity
import kotlinx.coroutines.launch
import java.util.Calendar

class HomeFragment : Fragment() {
    private var _binding: FragmentHomeBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentHomeBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        bindStaticContent()
        setupDate()
        loadCities()
        binding.btnSwap.setOnClickListener {
            val o = binding.spOrigin.selectedItemPosition
            val d = binding.spDestination.selectedItemPosition
            binding.spOrigin.setSelection(d)
            binding.spDestination.setSelection(o)
        }
        val toBooking = View.OnClickListener { (activity as? MainActivity)?.navigateTo(R.id.nav_pesan) }
        val toTrack = View.OnClickListener { (activity as? MainActivity)?.navigateTo(R.id.nav_lacak) }
        binding.btnHeroBook.setOnClickListener(toBooking)
        binding.btnCtaBook.setOnClickListener(toBooking)
        binding.btnHeroTrack.setOnClickListener(toTrack)
        binding.btnCtaTrack.setOnClickListener(toTrack)
        binding.btnSearch.setOnClickListener {
            val cities = com.smartshuttle.bus.data.DataRepository.allCities()
            val o = cities.getOrNull(binding.spOrigin.selectedItemPosition) ?: return@setOnClickListener
            val d = cities.getOrNull(binding.spDestination.selectedItemPosition) ?: return@setOnClickListener
            val date = binding.etDate.text.toString()
            val pax = binding.spPassengers.selectedItem?.toString()?.toIntOrNull() ?: 1
            startActivity(android.content.Intent(requireContext(), com.smartshuttle.bus.ui.booking.ResultsActivity::class.java).apply {
                putExtra("originId", o.id); putExtra("destinationId", d.id); putExtra("date", date); putExtra("passengers", pax)
            })
        }
    }

    private fun bindStaticContent() {
        setAdv(binding.adv1.root, R.drawable.ic_ticket, "Pemesanan mudah", "Alur formulir yang terarah dalam satu halaman.")
        setAdv(binding.adv2.root, R.drawable.ic_route, "Informasi perjalanan", "Rute, jadwal, terminal, dan kelas bus yang jelas.")
        setAdv(binding.adv3.root, R.drawable.ic_clock, "Jadwal perjalanan", "Lihat jadwal tiba; posisi langsung memerlukan sambungan GPS operator.")

        setStep(binding.step1.root, "01", R.drawable.ic_map_pin, "Tentukan rute", "Pilih kota asal, kota tujuan, tanggal, dan jumlah penumpang. SmartShuttle menampilkan jadwal resmi keberangkatan bus.")
        setStep(binding.step2.root, "02", R.drawable.ic_armchair, "Pilih jadwal dan kursi", "Lihat kelas bus, jam keberangkatan, harga, dan pilih kursi. Data pemesanan disimpan hanya di browser Anda.")
        setStep(binding.step3.root, "03", R.drawable.ic_nav, "Lacak perjalanan bus", "Masukkan kode tiket untuk melihat detail perjalanan dan rute rencana. Posisi bus langsung memerlukan sambungan GPS operator.")

        setFeature(binding.feature1.root, R.drawable.ic_ticket, "Pemesanan terarah", "Validasi kolom, ringkasan harga, dan konfirmasi modal membantu Anda memeriksa data sebelum menyelesaikan pemesanan tiket.")
        setFeature(binding.feature2.root, R.drawable.ic_route, "Informasi perjalanan", "Terminal, durasi, kelas bus, fasilitas, dan jadwal ditampilkan konsisten dari pemesanan sampai pelacakan.")
        setFeature(binding.feature3.root, R.drawable.ic_clock, "Jadwal perjalanan", "Lihat jadwal tiba dan rute rencana. Posisi bus langsung memerlukan sambungan GPS operator.")
        setFeature(binding.feature4.root, R.drawable.ic_shield_check, "Data tetap lokal", "Tiket dan preferensi perjalanan Anda tersimpan aman dan dapat diakses kapan saja melalui dashboard.")

        setFleet(binding.fleet1.root, "Ekonomis", "SmartShuttle Executive", "Kursi 2-2 dengan ruang kaki nyaman untuk perjalanan reguler.", "AC  •  Wi-Fi  •  USB Charger  •  Reclining Seat", "Rp 110.000", false)
        setFleet(binding.fleet2.root, "Paling lengkap", "SmartShuttle Prime", "Kelas unggulan dengan kursi lebih lega dan fasilitas perjalanan.", "AC  •  Wi-Fi  •  Snack  •  Bagasi", "Rp 145.000", true)
        setFleet(binding.fleet3.root, "Perjalanan malam", "SmartShuttle Nightliner", "Kelas sleeper untuk perjalanan malam yang lebih nyaman.", "Sleeper Seat  •  Wi-Fi  •  Selimut  •  Berangkat malam", "Rp 200.000", false)
    }

    private fun setAdv(root: View, icon: Int, title: String, desc: String) {
        root.findViewById<ImageView>(R.id.icon).setImageResource(icon)
        root.findViewById<TextView>(R.id.title).text = title
        root.findViewById<TextView>(R.id.desc).text = desc
    }
    private fun setStep(root: View, num: String, icon: Int, title: String, desc: String) {
        root.findViewById<TextView>(R.id.stepNumber).text = num
        root.findViewById<ImageView>(R.id.icon).setImageResource(icon)
        root.findViewById<TextView>(R.id.title).text = title
        root.findViewById<TextView>(R.id.desc).text = desc
    }
    private fun setFeature(root: View, icon: Int, title: String, desc: String) {
        root.findViewById<ImageView>(R.id.icon).setImageResource(icon)
        root.findViewById<TextView>(R.id.title).text = title
        root.findViewById<TextView>(R.id.desc).text = desc
    }
    private fun setFleet(root: View, badge: String, title: String, desc: String, amenities: String, price: String, featured: Boolean) {
        val badgeView = root.findViewById<TextView>(R.id.badge)
        badgeView.text = badge
        badgeView.setBackgroundResource(if (featured) R.drawable.bg_badge_orange else R.drawable.bg_badge_soft)
        badgeView.setTextColor(requireContext().getColor(if (featured) R.color.orange_ink else R.color.primary_dark))
        root.findViewById<TextView>(R.id.title).text = title
        root.findViewById<TextView>(R.id.desc).text = desc
        root.findViewById<TextView>(R.id.amenities).text = amenities
        root.findViewById<TextView>(R.id.price).text = price
    }

    private fun setupDate() {
        val cal = Calendar.getInstance()
        val today = "%04d-%02d-%02d".format(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1, cal.get(Calendar.DAY_OF_MONTH))
        binding.etDate.setText(today)
        binding.etDate.setOnClickListener {
            DatePickerDialog(requireContext(), { _, y, m, d ->
                binding.etDate.setText("%04d-%02d-%02d".format(y, m + 1, d))
            }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).apply {
                datePicker.minDate = cal.timeInMillis
            }.show()
        }
    }

    private fun loadCities() {
        viewLifecycleOwner.lifecycleScope.launch {
            DataRepository.refresh(requireContext())
            val cities = DataRepository.allCities()
            val names = cities.map { it.name }
            val adapter = ArrayAdapter(requireContext(), android.R.layout.simple_spinner_dropdown_item, names)
            binding.spOrigin.adapter = adapter
            binding.spDestination.adapter = adapter
            val jkt = names.indexOf("Jakarta"); val bdg = names.indexOf("Bandung")
            if (jkt >= 0) binding.spOrigin.setSelection(jkt)
            if (bdg >= 0) binding.spDestination.setSelection(bdg)
        }
    }

    override fun onDestroyView() { super.onDestroyView(); _binding = null }
}

