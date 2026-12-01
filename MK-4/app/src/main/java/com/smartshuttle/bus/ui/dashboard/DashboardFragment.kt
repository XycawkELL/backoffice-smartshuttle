package com.smartshuttle.bus.ui.dashboard

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.core.content.res.ResourcesCompat
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.gson.Gson
import com.smartshuttle.bus.R
import com.smartshuttle.bus.data.api.ApiClient
import com.smartshuttle.bus.data.model.Booking
import com.smartshuttle.bus.data.session.SessionManager
import com.smartshuttle.bus.databinding.FragmentDashboardBinding
import com.smartshuttle.bus.ui.admin.AdminActivity
import com.smartshuttle.bus.util.InputValidator
import com.smartshuttle.bus.ui.auth.LoginActivity
import com.smartshuttle.bus.ui.booking.TicketActivity
import com.smartshuttle.bus.ui.main.MainActivity
import com.smartshuttle.bus.util.Format
import com.smartshuttle.bus.util.userMessage
import kotlinx.coroutines.launch

class DashboardFragment : Fragment() {
    private var _b: FragmentDashboardBinding? = null
    private val b get() = _b!!
    private lateinit var session: SessionManager
    private var allBookings: List<Booking> = emptyList()
    private val gson = Gson()

    private enum class Tab { SUMMARY, ORDERS, TRACK, NOTIFICATIONS, PROFILE, SETTINGS }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _b = FragmentDashboardBinding.inflate(inflater, container, false)
        return b.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        session = SessionManager(requireContext())
        b.btnLogin.setOnClickListener { startActivity(Intent(requireContext(), LoginActivity::class.java)) }
        b.btnLogout.setOnClickListener { logout() }
        b.btnSettingsLogout.setOnClickListener { logout() }
        b.btnAdmin.setOnClickListener { startActivity(Intent(requireContext(), AdminActivity::class.java)) }
        b.rv.layoutManager = LinearLayoutManager(requireContext())
        b.rvRecent.layoutManager = LinearLayoutManager(requireContext())
        b.btnRefresh.setOnClickListener { loadBookings() }
        b.btnOpenTrack.setOnClickListener { (activity as? MainActivity)?.navigateTo(R.id.nav_lacak) }
        b.etSearchOrders.doAfterTextChanged { updateOrders() }
        b.chipStatus.setOnCheckedStateChangeListener { _, _ -> updateOrders() }
        b.btnMarkRead.setOnClickListener {
            session.markNotificationsRead(allBookings.map { it.code })
            updateNotifications()
            updateStats()
        }
        b.btnSaveProfile.setOnClickListener { saveProfile() }
        b.cbNotifications.setOnCheckedChangeListener { _, checked ->
            session.setNotificationsEnabled(checked)
            b.tvSettingsNote.text = if (checked) "Notifikasi pesanan diaktifkan di perangkat ini." else "Notifikasi pesanan dimatikan di perangkat ini."
        }
        b.btnDeleteAccount.setOnClickListener { confirmDeleteAccount() }

        b.tabsDashboard.addTab(b.tabsDashboard.newTab().setText("Ringkasan"))
        b.tabsDashboard.addTab(b.tabsDashboard.newTab().setText("Pesanan Saya"))
        b.tabsDashboard.addTab(b.tabsDashboard.newTab().setText("Lacak Bus"))
        b.tabsDashboard.addTab(b.tabsDashboard.newTab().setText("Notifikasi"))
        b.tabsDashboard.addTab(b.tabsDashboard.newTab().setText("Profil"))
        b.tabsDashboard.addTab(b.tabsDashboard.newTab().setText("Pengaturan"))
        b.tabsDashboard.addOnTabSelectedListener(object : com.google.android.material.tabs.TabLayout.OnTabSelectedListener {
            override fun onTabSelected(t: com.google.android.material.tabs.TabLayout.Tab) {
                showSection(Tab.values().getOrElse(t.position) { Tab.SUMMARY })
            }
            override fun onTabUnselected(t: com.google.android.material.tabs.TabLayout.Tab) = Unit
            override fun onTabReselected(t: com.google.android.material.tabs.TabLayout.Tab) = Unit
        })
        showSection(Tab.SUMMARY)
    }

    override fun onResume() {
        super.onResume()
        render()
    }

    private fun showSection(tab: Tab) {
        b.sectionSummary.visibility = if (tab == Tab.SUMMARY) View.VISIBLE else View.GONE
        b.sectionOrders.visibility = if (tab == Tab.ORDERS) View.VISIBLE else View.GONE
        b.sectionTrack.visibility = if (tab == Tab.TRACK) View.VISIBLE else View.GONE
        b.sectionNotifications.visibility = if (tab == Tab.NOTIFICATIONS) View.VISIBLE else View.GONE
        b.sectionProfile.visibility = if (tab == Tab.PROFILE) View.VISIBLE else View.GONE
        b.sectionSettings.visibility = if (tab == Tab.SETTINGS) View.VISIBLE else View.GONE
    }

    private fun render() {
        val logged = session.isLoggedIn()
        b.loggedOut.visibility = if (logged) View.GONE else View.VISIBLE
        b.loggedIn.visibility = if (logged) View.VISIBLE else View.GONE
        b.btnAdmin.visibility = if (logged && session.isAdmin()) View.VISIBLE else View.GONE
        if (!logged) return
        b.tvName.text = session.profileName()
        b.tvEmail.text = session.profileEmail()
        b.etProfileName.setText(session.profileName())
        b.etProfileEmail.setText(session.profileEmail())
        b.etProfilePhone.setText(session.profilePhone())
        b.cbNotifications.isChecked = session.notificationsEnabled()
        loadBookings()
    }

    private fun logout() {
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                ApiClient.service(requireContext()).logout()
            } catch (_: Exception) {
            }
            session.clear()
            allBookings = emptyList()
            render()
        }
    }

    private fun loadBookings() {
        if (!session.isLoggedIn()) return
        b.progress.visibility = View.VISIBLE
        b.tvError.visibility = View.GONE
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                val res = ApiClient.service(requireContext()).myBookings()
                allBookings = res.bookings ?: emptyList()
                updateOrders()
                updateStats()
                updateRecent()
                updateNotifications()
                updateTrackList()
            } catch (e: Exception) {
                b.tvError.text = e.userMessage("Gagal memuat pesanan.")
                b.tvError.visibility = View.VISIBLE
            } finally {
                b.progress.visibility = View.GONE
            }
        }
    }

    private fun statusGroup(status: String): String {
        val value = status.lowercase()
        return when {
            value.contains("batal") -> "Dibatalkan"
            value.contains("selesai") -> "Selesai"
            value.contains("berlangsung") || value.contains("aktif") -> "Berlangsung"
            else -> "Terjadwal"
        }
    }

    private fun updateOrders() {
        if (_b == null) return
        val query = b.etSearchOrders.text.toString().trim().lowercase()
        val group = when (b.chipStatus.checkedChipId) {
            R.id.chipScheduled -> "Terjadwal"
            R.id.chipActive -> "Berlangsung"
            R.id.chipDone -> "Selesai"
            R.id.chipCancelled -> "Dibatalkan"
            else -> ""
        }
        val list = allBookings.filter { booking ->
            val matchesQuery = query.isBlank() || listOf(
                booking.code, booking.originName, booking.destinationName,
                booking.status, booking.paymentStatus, booking.contactName
            ).any { it.lowercase().contains(query) }
            val matchesStatus = group.isBlank() || statusGroup(booking.status) == group
            matchesQuery && matchesStatus
        }.sortedWith(compareByDescending<Booking> { it.createdAt }.thenByDescending { it.travelDate })
        b.tvCount.text = "${list.size} pesanan"
        b.empty.visibility = if (list.isEmpty()) View.VISIBLE else View.GONE
        b.rv.adapter = BookAdapter(list) { openTicket(it) }
    }

    private fun updateStats() {
        if (_b == null) return
        b.statTotal.text = allBookings.size.toString()
        b.statUpcoming.text = allBookings.count {
            statusGroup(it.status) == "Terjadwal" && it.travelDate >= today()
        }.toString()
        b.statCompleted.text = allBookings.count { statusGroup(it.status) == "Selesai" }.toString()
        b.statSpend.text = Format.currency(allBookings.filter { statusGroup(it.status) != "Dibatalkan" }.sumOf { it.total })
        b.statUnread.text = unreadNotifications().size.toString()
    }

    private fun updateRecent() {
        if (_b == null) return
        val recent = allBookings.sortedByDescending { it.createdAt }.take(3)
        b.rvRecent.adapter = BookAdapter(recent) { openTicket(it) }
    }

    private data class Notice(val code: String, val title: String, val message: String, val time: String)

    private fun notices(): List<Notice> = allBookings.sortedByDescending { it.createdAt }.map { booking ->
        Notice(
            code = booking.code,
            title = "Pesanan ${booking.code}",
            message = "${booking.originName}  ->  ${booking.destinationName}  -  ${booking.status}  -  ${booking.paymentStatus.ifBlank { booking.paymentLabel }}",
            time = booking.createdAt.ifBlank { booking.travelDate }
        )
    }

    private fun unreadNotifications(): List<Notice> {
        val read = session.readNotifications()
        return notices().filter { !read.contains(it.code) }
    }

    private fun updateNotifications() {
        if (_b == null) return
        val list = notices()
        val unread = unreadNotifications()
        b.tvUnread.text = "${unread.size} belum dibaca  -  ${list.size} total"
        b.btnMarkRead.isEnabled = unread.isNotEmpty()
        b.emptyNotifications.visibility = if (list.isEmpty()) View.VISIBLE else View.GONE
        val container = b.notificationList
        container.removeAllViews()
        val font = ResourcesCompat.getFont(requireContext(), R.font.inter)
        val read = session.readNotifications()
        list.forEach { notice ->
            val isUnread = !read.contains(notice.code)
            val card = LinearLayout(requireContext()).apply {
                orientation = LinearLayout.VERTICAL
                setBackgroundResource(R.drawable.bg_login_card)
                setPadding(dp(14), dp(12), dp(14), dp(12))
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(8) }
            }
            card.addView(TextView(requireContext()).apply {
                text = (if (isUnread) "● " else "") + notice.title
                setTextColor(requireContext().getColor(if (isUnread) R.color.primary_dark else R.color.navy))
                textSize = 14f
                typeface = font
            })
            card.addView(TextView(requireContext()).apply {
                text = notice.message
                setTextColor(requireContext().getColor(R.color.muted_dark))
                textSize = 12f
                typeface = font
                setPadding(0, dp(3), 0, 0)
            })
            card.addView(TextView(requireContext()).apply {
                text = notice.time
                setTextColor(requireContext().getColor(R.color.muted))
                textSize = 11f
                typeface = font
                setPadding(0, dp(3), 0, 0)
            })
            card.setOnClickListener {
                session.markNotificationsRead(listOf(notice.code))
                updateNotifications()
                updateStats()
                openTicketByCode(notice.code)
            }
            container.addView(card)
        }
    }

    private fun updateTrackList() {
        if (_b == null) return
        val container = b.trackList
        container.removeAllViews()
        val trackable = allBookings.filter { statusGroup(it.status) != "Dibatalkan" }
        b.tvTrackHint.text = if (trackable.isEmpty()) "Belum ada pesanan yang dapat dilacak." else "Pilih pesanan untuk membuka pratinjau rute:"
        val font = ResourcesCompat.getFont(requireContext(), R.font.inter)
        trackable.forEach { booking ->
            val row = TextView(requireContext()).apply {
                text = "${booking.code}\n${booking.originName}  ->  ${booking.destinationName}  -  ${booking.status}"
                setTextColor(requireContext().getColor(R.color.navy))
                textSize = 13f
                typeface = font
                setBackgroundResource(R.drawable.bg_login_card)
                setPadding(dp(14), dp(12), dp(14), dp(12))
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(8) }
            }
            row.setOnClickListener {
                (activity as? MainActivity)?.openTrackCode(booking.code)
            }
            container.addView(row)
        }
    }

    private fun openTicket(booking: Booking) {
        startActivity(Intent(requireContext(), TicketActivity::class.java).putExtra("booking_json", gson.toJson(booking)))
    }

    private fun openTicketByCode(code: String) {
        allBookings.find { it.code == code }?.let { openTicket(it) }
    }

    private fun saveProfile() {
        val name = b.etProfileName.text.toString().trim()
        val email = b.etProfileEmail.text.toString().trim()
        val phone = b.etProfilePhone.text.toString().trim()
        if (name.length < 2 || !InputValidator.isValidEmail(email) || !InputValidator.isValidPhone(phone)) {
            b.tvProfileNote.text = "Gunakan nama, email asli, dan nomor HP asli 08xxxxxxxxxx (bukan dummy)."
            b.tvProfileNote.setTextColor(requireContext().getColor(R.color.error))
            return
        }
        session.saveProfile(name, email, phone)
        b.tvName.text = name
        b.tvEmail.text = email
        b.tvProfileNote.setTextColor(requireContext().getColor(R.color.success))
        b.tvProfileNote.text = "Profil disimpan di perangkat ini. Email akun di server tidak berubah."
        (activity as? MainActivity)?.updateAuthButton()
        Toast.makeText(requireContext(), "Profil diperbarui.", Toast.LENGTH_SHORT).show()
    }

    private fun confirmDeleteAccount() {
        val input = EditText(requireContext()).apply {
            hint = "Ketik HAPUS"
            setSingleLine()
        }
        val dialog = AlertDialog.Builder(requireContext())
            .setTitle("Hapus akun?")
            .setMessage("Semua pesanan dan data akun akan dihapus permanen. Ketik HAPUS untuk melanjutkan.")
            .setView(input)
            .setPositiveButton("Hapus", null)
            .setNegativeButton("Batal", null)
            .create()
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val confirm = input.text.toString().trim()
                if (confirm != "HAPUS") {
                    input.error = "Ketik HAPUS untuk mengonfirmasi."
                    return@setOnClickListener
                }
                dialog.dismiss()
                deleteAccount()
            }
        }
        dialog.show()
    }

    private fun deleteAccount() {
        b.progress.visibility = View.VISIBLE
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                val res = ApiClient.service(requireContext()).deleteAccount(mapOf("confirm" to "HAPUS"))
                Toast.makeText(requireContext(), res.message ?: "Akun dihapus.", Toast.LENGTH_LONG).show()
                session.clear()
                allBookings = emptyList()
                render()
            } catch (e: Exception) {
                b.tvError.text = e.userMessage("Gagal menghapus akun.")
                b.tvError.visibility = View.VISIBLE
                Toast.makeText(requireContext(), b.tvError.text, Toast.LENGTH_LONG).show()
            } finally {
                b.progress.visibility = View.GONE
            }
        }
    }

    private fun today(): String {
        val cal = java.util.Calendar.getInstance()
        return "%04d-%02d-%02d".format(cal.get(java.util.Calendar.YEAR), cal.get(java.util.Calendar.MONTH) + 1, cal.get(java.util.Calendar.DAY_OF_MONTH))
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    class BookAdapter(private val items: List<Booking>, val onClick: (Booking) -> Unit) : RecyclerView.Adapter<BookAdapter.VH>() {
        class VH(v: View) : RecyclerView.ViewHolder(v) {
            val code: TextView = v.findViewById(R.id.tvCode)
            val route: TextView = v.findViewById(R.id.tvRoute)
            val date: TextView = v.findViewById(R.id.tvDate)
            val status: TextView = v.findViewById(R.id.tvStatus)
            val total: TextView = v.findViewById(R.id.tvTotal)
        }

        override fun onCreateViewHolder(p: ViewGroup, t: Int) = VH(LayoutInflater.from(p.context).inflate(R.layout.item_booking, p, false))
        override fun getItemCount() = items.size
        override fun onBindViewHolder(h: VH, i: Int) {
            val bk = items[i]
            h.code.text = bk.code
            h.route.text = "${bk.originName}  ->  ${bk.destinationName}"
            h.date.text = "${Format.shortDate(bk.travelDate)}  -  ${bk.departure}"
            h.status.text = bk.status.ifBlank { bk.paymentStatus }
            h.total.text = Format.currency(bk.total)
            h.itemView.setOnClickListener { onClick(bk) }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _b = null
    }
}
