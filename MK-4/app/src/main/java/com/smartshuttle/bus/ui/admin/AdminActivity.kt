package com.smartshuttle.bus.ui.admin

import android.content.Intent
import android.os.Bundle
import android.text.InputType
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.FileProvider
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.smartshuttle.bus.data.api.ApiClient
import com.smartshuttle.bus.data.model.AdminAuditResponse
import com.smartshuttle.bus.data.model.AdminBooking
import com.smartshuttle.bus.data.model.AdminEvent
import com.smartshuttle.bus.data.model.AdminReportsResponse
import com.smartshuttle.bus.data.model.AdminSchedulesResponse
import com.smartshuttle.bus.data.model.AdminUser
import com.smartshuttle.bus.data.model.AdminUsersResponse
import com.smartshuttle.bus.data.model.Route
import com.smartshuttle.bus.data.model.Schedule
import com.smartshuttle.bus.databinding.ActivityAdminBinding
import com.smartshuttle.bus.databinding.ItemAdminRowBinding
import com.smartshuttle.bus.util.Format
import com.smartshuttle.bus.util.userMessage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class AdminActivity : AppCompatActivity() {
    private lateinit var b: ActivityAdminBinding
    private val adapter = AdminRowAdapter { showActions(it) }
    private var tab = Tab.USERS
    private var searchJob: Job? = null
    private var loading = false

    private enum class Tab { USERS, BOOKINGS, SCHEDULES, REPORTS, AUDIT }

    private data class AdminAction(val label: String, val run: () -> Unit)
    private data class AdminRow(
        val id: String,
        val title: String,
        val subtitle: String = "",
        val detail: String = "",
        val badge: String = "",
        val actions: List<AdminAction> = emptyList()
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        b = ActivityAdminBinding.inflate(layoutInflater)
        setContentView(b.root)
        b.rv.layoutManager = LinearLayoutManager(this)
        b.rv.adapter = adapter
        b.btnBack.setOnClickListener { finish() }
        b.btnRefresh.setOnClickListener { load() }
        b.etSearch.doAfterTextChanged {
            searchJob?.cancel()
            searchJob = lifecycleScope.launch {
                delay(350)
                load()
            }
        }
        b.cbDeleted.setOnCheckedChangeListener { _, _ -> load() }
        b.btnPrimary.setOnClickListener { primaryAction() }

        b.tabs.addTab(b.tabs.newTab().setText("Akun"))
        b.tabs.addTab(b.tabs.newTab().setText("Pesanan"))
        b.tabs.addTab(b.tabs.newTab().setText("Rute & Jadwal"))
        b.tabs.addTab(b.tabs.newTab().setText("Laporan"))
        b.tabs.addTab(b.tabs.newTab().setText("Audit"))
        b.tabs.addOnTabSelectedListener(object : com.google.android.material.tabs.TabLayout.OnTabSelectedListener {
            override fun onTabSelected(t: com.google.android.material.tabs.TabLayout.Tab) {
                tab = Tab.values().getOrElse(t.position) { Tab.USERS }
                applyTabUi()
                load()
            }
            override fun onTabUnselected(t: com.google.android.material.tabs.TabLayout.Tab) = Unit
            override fun onTabReselected(t: com.google.android.material.tabs.TabLayout.Tab) = load()
        })
        applyTabUi()
        load()
    }

    private fun applyTabUi() {
        b.etSearch.visibility = if (tab == Tab.USERS || tab == Tab.BOOKINGS) View.VISIBLE else View.GONE
        b.cbDeleted.visibility = if (tab == Tab.USERS) View.VISIBLE else View.GONE
        b.etSearch.hint = when (tab) {
            Tab.BOOKINGS -> "Cari kode, tanggal, nama, atau email..."
            else -> "Cari nama atau email..."
        }
        b.btnPrimary.visibility = if (tab == Tab.AUDIT) View.GONE else View.VISIBLE
        b.btnPrimary.text = when (tab) {
            Tab.USERS -> "Tambah Akun"
            Tab.BOOKINGS -> "Ekspor CSV Pesanan"
            Tab.SCHEDULES -> "Tambah Rute / Jadwal"
            Tab.REPORTS -> "Ekspor CSV Pesanan"
            Tab.AUDIT -> ""
        }
        b.tvSubtitle.text = when (tab) {
            Tab.USERS -> "Kelola peran, status, dan akun pengguna"
            Tab.BOOKINGS -> "Pantau dan ubah status pesanan"
            Tab.SCHEDULES -> "Atur rute, jadwal, harga, dan ketersediaan"
            Tab.REPORTS -> "Ringkasan pesanan dan akun"
            Tab.AUDIT -> "Riwayat tindakan administrator"
        }
        if (tab != Tab.USERS) b.cbDeleted.isChecked = false
    }

    private fun query() = b.etSearch.text.toString().trim()

    private fun load() {
        if (loading) return
        loading = true
        b.progress.visibility = View.VISIBLE
        b.tvMessage.visibility = View.GONE
        b.tvEmpty.visibility = View.GONE
        lifecycleScope.launch {
            try {
                val rows = when (tab) {
                    Tab.USERS -> loadUsers()
                    Tab.BOOKINGS -> loadBookings()
                    Tab.SCHEDULES -> loadSchedules()
                    Tab.REPORTS -> loadReports()
                    Tab.AUDIT -> loadAudit()
                }
                adapter.submit(rows)
                b.tvEmpty.visibility = if (rows.isEmpty()) View.VISIBLE else View.GONE
                b.tvEmpty.text = when (tab) {
                    Tab.USERS -> "Tidak ada akun yang cocok."
                    Tab.BOOKINGS -> "Tidak ada pesanan yang cocok."
                    Tab.SCHEDULES -> "Belum ada rute atau jadwal."
                    Tab.REPORTS -> "Belum ada data laporan."
                    Tab.AUDIT -> "Belum ada audit log."
                }
            } catch (e: Exception) {
                adapter.submit(emptyList())
                b.tvMessage.text = e.userMessage("Gagal memuat data admin. Pastikan akun ini administrator.")
                b.tvMessage.visibility = View.VISIBLE
            } finally {
                b.progress.visibility = View.GONE
                loading = false
            }
        }
    }

    private suspend fun loadUsers(): List<AdminRow> {
        val res: AdminUsersResponse = ApiClient.service(this).adminUsers(
            view = if (b.cbDeleted.isChecked) "deleted_users" else "users",
            query = query()
        )
        return res.users.orEmpty().map { user ->
            val actions = mutableListOf<AdminAction>()
            if (user.deletedAt.isNullOrBlank()) {
                actions += AdminAction("Ubah peran & status") { editUser(user) }
                actions += AdminAction("Hapus akun") {
                    confirm("Hapus akun ${user.email}?", "Pesanan milik akun ini ikut dihapus dan akun tidak dapat masuk lagi.") {
                        post("delete_user", mapOf("id" to user.id))
                    }
                }
            } else {
                actions += AdminAction("Pulihkan akun") {
                    post("restore_user", mapOf("id" to user.id))
                }
                actions += AdminAction("Hapus permanen") {
                    confirm("Hapus permanen ${user.email}?", "Tindakan ini tidak dapat dibatalkan.") {
                        post("purge_user", mapOf("id" to user.id))
                    }
                }
            }
            AdminRow(
                id = user.id.toString(),
                title = "${user.name} - #${user.id}",
                subtitle = "${user.email} - ${user.phone.ifBlank { "tanpa telepon" }}",
                detail = "Peran: ${user.role} - Login terakhir: ${user.lastLogin ?: "-"} - Dibuat: ${user.createdAt ?: "-"}",
                badge = when {
                    !user.deletedAt.isNullOrBlank() -> "Terhapus"
                    user.active -> "Aktif"
                    else -> "Nonaktif"
                },
                actions = actions
            )
        }
    }

    private suspend fun loadBookings(): List<AdminRow> {
        val res = ApiClient.service(this).adminBookings(query = query())
        return res.bookings.orEmpty().map { booking -> bookingRow(booking) }
    }

    private fun cleanText(s: String): String {
        var out = s.replace("→", " - ").replace("->", " - ")
        out = Regex("\\s*[^A-Za-z0-9\\s.,:()/#@&'+\\-]{2,}\\s*").replace(out, " - ")
        out = Regex("\\s{2,}").replace(out, " ").trim().trim('-', ' ')
        return out
    }
    private fun bookingRow(booking: AdminBooking): AdminRow = AdminRow(
        id = booking.code,
        title = booking.code,
        subtitle = "${cleanText(booking.route.ifBlank { "Rute tidak tersedia" })} - ${booking.travelDate}",
        detail = "${booking.accountName} (${booking.accountEmail.ifBlank { "tamu" }}) - ${Format.currency(booking.total)}\n${cleanText(booking.status)} - ${cleanText(booking.paymentStatus)}",
        badge = cleanText(booking.status),
        actions = listOf(
            AdminAction("Ubah status perjalanan") { chooseBookingStatus(booking.code) },
            AdminAction("Hapus pesanan") {
                confirm("Hapus pesanan ${booking.code}?", "Pesanan akan dihapus permanen dari database.") {
                    post("delete_booking", mapOf("code" to booking.code))
                }
            }
        )
    )

    private suspend fun loadSchedules(): List<AdminRow> {
        val res: AdminSchedulesResponse = ApiClient.service(this).adminSchedules()
        val rows = mutableListOf<AdminRow>()
        res.overrides?.routes.orEmpty().forEach { (id, setting) ->
            val active = setting.active != false
            rows += AdminRow(
                id = "route-$id",
                title = "Rute $id",
                subtitle = "Status: ${if (active) "Aktif" else "Nonaktif"}",
                detail = "Perubahan berlaku untuk rute bawaan.",
                badge = "Bawaan",
                actions = listOf(
                    AdminAction(if (active) "Nonaktifkan rute" else "Aktifkan rute") {
                        post("update_schedule", mapOf(
                            "entity_type" to "route",
                            "entity_id" to id,
                            "settings" to mapOf("active" to !active)
                        ))
                    }
                )
            )
        }
        res.overrides?.schedules.orEmpty().forEach { (id, setting) ->
            rows += AdminRow(
                id = "schedule-$id",
                title = "Jadwal ${cleanText(id)}",
                subtitle = listOfNotNull(
                    setting.departure?.let { "Berangkat $it" },
                    setting.price?.let { Format.currency(it) },
                    setting.status
                ).joinToString(" - ").ifBlank { "Belum ada perubahan" },
                detail = "Override jadwal bawaan.",
                badge = "Override",
                actions = listOf(
                    AdminAction("Ubah jadwal") { editSchedule("schedule", id, setting.departure, setting.price, setting.status) }
                )
            )
        }
        res.customRoutes.orEmpty().forEach { route -> rows += customRouteRow(route) }
        res.customSchedules.orEmpty().forEach { schedule -> rows += customScheduleRow(schedule) }
        return rows
    }

    private fun customRouteRow(route: Route): AdminRow = AdminRow(
        id = "custom-route-${route.id}",
        title = "${cleanText(route.originName)} - ${cleanText(route.destinationName)}",
        subtitle = "${route.distanceKm} km - ${Format.duration(route.durationMinutes)} - ${Format.currency(route.basePrice)}",
        detail = "Terminal: ${cleanText(route.originTerminal)} - ${cleanText(route.destinationTerminal)}\nID: ${route.id}",
        badge = "Rute custom",
        actions = listOf(
            AdminAction("Nonaktifkan / aktifkan rute") {
                post("update_schedule", mapOf(
                    "entity_type" to "route",
                    "entity_id" to route.id,
                    "settings" to mapOf("active" to (route.status == "Tidak beroperasi"))
                ))
            },
            AdminAction("Hapus rute custom") {
                confirm("Hapus rute ${route.originName} - ${route.destinationName}?", "Semua jadwal custom pada rute ini ikut dihapus.") {
                    post("delete_route", mapOf("id" to route.id))
                }
            }
        )
    )

    private fun customScheduleRow(schedule: Schedule): AdminRow = AdminRow(
        id = "custom-schedule-${schedule.id}",
        title = "${cleanText(schedule.busName.ifBlank { "Jadwal custom" })} - ${schedule.departure}",
        subtitle = "${cleanText(schedule.originName)} - ${cleanText(schedule.destinationName)} - ${Format.currency(schedule.price)}",
        detail = "Kursi: ${schedule.seatCapacity} - Tiba: ${schedule.arrival}${if (schedule.arrivalDayOffset > 0) " (+1)" else ""}\nID: ${schedule.id}",
        badge = "Jadwal custom",
        actions = listOf(
            AdminAction("Ubah jadwal") { editSchedule("schedule", schedule.id, schedule.departure, schedule.price, schedule.status) },
            AdminAction("Hapus jadwal") {
                confirm("Hapus jadwal ${schedule.id}?", "Jadwal akan dihapus permanen.") {
                    post("delete_schedule", mapOf("id" to schedule.id))
                }
            }
        )
    )

    private suspend fun loadReports(): List<AdminRow> {
        val res: AdminReportsResponse = ApiClient.service(this).adminReports()
        val bookings = res.bookings
        val accounts = res.accounts
        return listOf(
            AdminRow("total", "Total pesanan", subtitle = "${bookings?.total ?: 0} pesanan"),
            AdminRow("scheduled", "Terjadwal", subtitle = "${bookings?.scheduled ?: 0} pesanan"),
            AdminRow("progress", "Berlangsung", subtitle = "${bookings?.inProgress ?: 0} pesanan"),
            AdminRow("completed", "Selesai", subtitle = "${bookings?.completed ?: 0} pesanan"),
            AdminRow("cancelled", "Dibatalkan", subtitle = "${bookings?.cancelled ?: 0} pesanan"),
            AdminRow("gross", "Pendapatan kotor", subtitle = Format.currency(bookings?.gross ?: 0), badge = "Tidak termasuk dibatalkan"),
            AdminRow("accounts", "Total akun", subtitle = "${accounts?.total ?: 0} akun"),
            AdminRow("active-accounts", "Akun aktif", subtitle = "${accounts?.active ?: 0} akun"),
            AdminRow("deleted-accounts", "Akun terhapus", subtitle = "${accounts?.deleted ?: 0} akun")
        )
    }

    private suspend fun loadAudit(): List<AdminRow> {
        val res: AdminAuditResponse = ApiClient.service(this).adminAudit()
        return res.events.orEmpty().map { event -> auditRow(event) }
    }

    private fun auditRow(event: AdminEvent): AdminRow = AdminRow(
        id = event.id.toString(),
        title = event.action.replace('_', ' ').replaceFirstChar { it.uppercase() },
        subtitle = "${event.adminName ?: "Admin"} - ${event.entityType} ${event.entityId}",
        detail = "${event.details?.toString() ?: "{}"}\n${event.createdAt ?: "-"}",
        badge = event.entityType.ifBlank { "audit" }
    )

    private fun primaryAction() {
        when (tab) {
            Tab.USERS -> createUser()
            Tab.BOOKINGS, Tab.REPORTS -> exportCsv()
            Tab.SCHEDULES -> {
                AlertDialog.Builder(this)
                    .setTitle("Tambah data")
                    .setItems(arrayOf("Rute custom", "Jadwal custom")) { _, which ->
                        if (which == 0) createRoute() else createSchedule()
                    }
                    .show()
            }
            Tab.AUDIT -> Unit
        }
    }

    private fun showActions(row: AdminRow) {
        if (row.actions.isEmpty()) return
        AlertDialog.Builder(this)
            .setTitle(row.title)
            .setItems(row.actions.map { it.label }.toTypedArray()) { _, which ->
                row.actions.getOrNull(which)?.run?.invoke()
            }
            .setNegativeButton("Tutup", null)
            .show()
    }

    private fun editUser(user: AdminUser) {
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(16), dp(24), 0)
        }
        val roleGroup = RadioGroup(this).apply { orientation = RadioGroup.HORIZONTAL }
        val rbUser = RadioButton(this).apply { text = "User"; id = View.generateViewId() }
        val rbAdmin = RadioButton(this).apply { text = "Admin"; id = View.generateViewId() }
        roleGroup.addView(rbUser)
        roleGroup.addView(rbAdmin)
        if (user.role == "admin") rbAdmin.isChecked = true else rbUser.isChecked = true
        val active = CheckBox(this).apply { text = "Akun aktif"; isChecked = user.active }
        layout.addView(TextView(this).apply { text = "Peran"; setPadding(0, dp(8), 0, 0) })
        layout.addView(roleGroup)
        layout.addView(active)
        AlertDialog.Builder(this)
            .setTitle(user.email)
            .setView(layout)
            .setPositiveButton("Simpan") { _, _ ->
                post("update_user", mapOf(
                    "id" to user.id,
                    "role" to if (rbAdmin.isChecked) "admin" else "user",
                    "is_active" to active.isChecked
                ))
            }
            .setNegativeButton("Batal", null)
            .show()
    }

    private fun chooseBookingStatus(code: String) {
        val statuses = arrayOf("Terjadwal", "Berlangsung", "Selesai", "Dibatalkan")
        AlertDialog.Builder(this)
            .setTitle("Status $code")
            .setItems(statuses) { _, which ->
                post("update_booking_status", mapOf("code" to code, "status" to statuses[which]))
            }
            .setNegativeButton("Batal", null)
            .show()
    }

    private fun editSchedule(type: String, id: String, departure: String?, price: Int?, status: String?) {
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(16), dp(24), 0)
        }
        val etDeparture = EditText(this).apply {
            hint = "Jam keberangkatan (HH:MM, kosongkan bila tetap)"
            setText(departure.orEmpty())
            inputType = InputType.TYPE_CLASS_DATETIME
        }
        val etPrice = EditText(this).apply {
            hint = "Harga tiket (kosongkan bila tetap)"
            setText(price?.toString().orEmpty())
            inputType = InputType.TYPE_CLASS_NUMBER
        }
        val etStatus = EditText(this).apply {
            hint = "Status: Aktif / Tidak beroperasi (kosongkan bila tetap)"
            setText(status.orEmpty())
        }
        layout.addView(etDeparture)
        layout.addView(etPrice)
        layout.addView(etStatus)
        AlertDialog.Builder(this)
            .setTitle("Ubah jadwal")
            .setView(layout)
            .setPositiveButton("Simpan") { _, _ ->
                val settings = mutableMapOf<String, Any?>()
                etDeparture.text.toString().trim().takeIf { it.isNotBlank() }?.let { settings["departure"] = it }
                etPrice.text.toString().trim().toIntOrNull()?.let { settings["price"] = it }
                etStatus.text.toString().trim().takeIf { it.isNotBlank() }?.let { settings["status"] = it }
                if (settings.isEmpty()) {
                    toast("Isi minimal satu perubahan.")
                    return@setPositiveButton
                }
                post("update_schedule", mapOf("entity_type" to type, "entity_id" to id, "settings" to settings))
            }
            .setNegativeButton("Batal", null)
            .show()
    }

    private fun createUser() {
        promptFields(
            "Tambah Akun",
            listOf(
                Field("Nama lengkap", InputType.TYPE_CLASS_TEXT),
                Field("Email", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS),
                Field("Nomor telepon", InputType.TYPE_CLASS_PHONE),
                Field("Password (min. 8 karakter)", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD),
                Field("Peran (user/admin)", InputType.TYPE_CLASS_TEXT, "user")
            )
        ) { v ->
            post("create_user", mapOf(
                "name" to v[0],
                "email" to v[1],
                "phone" to v[2],
                "password" to v[3],
                "role" to v[4].ifBlank { "user" },
                "is_active" to true
            ))
        }
    }

    private fun createRoute() {
        promptFields(
            "Tambah Rute Custom",
            listOf(
                Field("ID kota asal (mis. jkt)", InputType.TYPE_CLASS_TEXT),
                Field("ID kota tujuan (mis. bdg)", InputType.TYPE_CLASS_TEXT),
                Field("Nama kota asal", InputType.TYPE_CLASS_TEXT),
                Field("Nama kota tujuan", InputType.TYPE_CLASS_TEXT),
                Field("Terminal asal", InputType.TYPE_CLASS_TEXT),
                Field("Terminal tujuan", InputType.TYPE_CLASS_TEXT),
                Field("Jarak (km)", InputType.TYPE_CLASS_NUMBER),
                Field("Durasi (menit)", InputType.TYPE_CLASS_NUMBER),
                Field("Harga dasar", InputType.TYPE_CLASS_NUMBER)
            )
        ) { v ->
            val distance = v[6].toIntOrNull()
            val duration = v[7].toIntOrNull()
            val price = v[8].toIntOrNull()
            if (distance == null || duration == null || price == null) {
                toast("Jarak, durasi, dan harga harus berupa angka.")
                return@promptFields
            }
            post("create_route", mapOf(
                "origin_id" to v[0],
                "destination_id" to v[1],
                "origin_name" to v[2],
                "destination_name" to v[3],
                "origin_terminal" to v[4],
                "destination_terminal" to v[5],
                "distance_km" to distance,
                "duration_minutes" to duration,
                "base_price" to price,
                "operating_days" to listOf(0, 1, 2, 3, 4, 5, 6)
            ))
        }
    }

    private fun createSchedule() {
        promptFields(
            "Tambah Jadwal Custom",
            listOf(
                Field("ID rute (mis. jkt-bdg)", InputType.TYPE_CLASS_TEXT),
                Field("Jam keberangkatan (HH:MM)", InputType.TYPE_CLASS_DATETIME),
                Field("Harga tiket", InputType.TYPE_CLASS_NUMBER),
                Field("Nama bus", InputType.TYPE_CLASS_TEXT, "SmartShuttle Bus"),
                Field("Kelas bus", InputType.TYPE_CLASS_TEXT, "Ekonomi"),
                Field("Kapasitas kursi (8-60)", InputType.TYPE_CLASS_NUMBER, "28")
            )
        ) { v ->
            val price = v[2].toIntOrNull()
            if (price == null) {
                toast("Harga tiket harus berupa angka.")
                return@promptFields
            }
            post("create_schedule", mapOf(
                "route_id" to v[0],
                "departure" to v[1],
                "price" to price,
                "bus_name" to v[3],
                "bus_class" to v[4],
                "seat_capacity" to (v[5].toIntOrNull() ?: 28)
            ))
        }
    }

    private data class Field(val label: String, val inputType: Int, val value: String = "")

    private fun promptFields(title: String, fields: List<Field>, onOk: (List<String>) -> Unit) {
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(12), dp(24), 0)
        }
        val inputs = fields.map { field ->
            EditText(this).apply {
                hint = field.label
                inputType = field.inputType
                setText(field.value)
                setPadding(0, dp(10), 0, dp(10))
            }.also { layout.addView(it) }
        }
        AlertDialog.Builder(this)
            .setTitle(title)
            .setView(androidx.core.widget.NestedScrollView(this).apply { addView(layout) })
            .setPositiveButton("Kirim") { _, _ -> onOk(inputs.map { it.text.toString().trim() }) }
            .setNegativeButton("Batal", null)
            .show()
    }

    private fun post(action: String, extra: Map<String, Any?>) {
        b.progress.visibility = View.VISIBLE
        lifecycleScope.launch {
            try {
                val body = mutableMapOf<String, Any?>("action" to action)
                body.putAll(extra)
                val res = ApiClient.service(this@AdminActivity).admin(body)
                toast(res.message ?: "Berhasil.")
                load()
            } catch (e: Exception) {
                toast(e.userMessage("Aksi admin gagal."))
            } finally {
                b.progress.visibility = View.GONE
            }
        }
    }

    private fun exportCsv() {
        b.progress.visibility = View.VISIBLE
        lifecycleScope.launch {
            try {
                val body = ApiClient.service(this@AdminActivity).adminExport()
                val file = File(cacheDir, "smartshuttle-pesanan.csv")
                withContext(Dispatchers.IO) {
                    body.byteStream().use { input ->
                        file.outputStream().use { output -> input.copyTo(output) }
                    }
                }
                if (file.length() == 0L) {
                    toast("File CSV kosong.")
                    return@launch
                }
                val uri = FileProvider.getUriForFile(this@AdminActivity, "$packageName.fileprovider", file)
                val send = Intent(Intent.ACTION_SEND).apply {
                    type = "text/csv"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                startActivity(Intent.createChooser(send, "Bagikan CSV pesanan"))
            } catch (e: Exception) {
                toast(e.userMessage("Gagal mengekspor CSV."))
            } finally {
                b.progress.visibility = View.GONE
            }
        }
    }

    private fun confirm(title: String, message: String, onConfirm: () -> Unit) {
        AlertDialog.Builder(this)
            .setTitle(title)
            .setMessage(message)
            .setPositiveButton("Ya, lanjutkan") { _, _ -> onConfirm() }
            .setNegativeButton("Batal", null)
            .show()
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
    private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()

    private class AdminRowAdapter(private val onManage: (AdminRow) -> Unit) :
        RecyclerView.Adapter<AdminRowAdapter.VH>() {
        private var items: List<AdminRow> = emptyList()

        fun submit(list: List<AdminRow>) {
            items = list
            notifyDataSetChanged()
        }

        class VH(val binding: ItemAdminRowBinding) : RecyclerView.ViewHolder(binding.root)

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH =
            VH(ItemAdminRowBinding.inflate(LayoutInflater.from(parent.context), parent, false))

        override fun getItemCount() = items.size

        override fun onBindViewHolder(holder: VH, position: Int) {
            val item = items[position]
            with(holder.binding) {
                tvTitle.text = item.title
                tvSubtitle.text = item.subtitle
                tvDetail.text = item.detail
                tvDetail.visibility = if (item.detail.isBlank()) View.GONE else View.VISIBLE
                tvBadge.text = item.badge
                tvBadge.visibility = if (item.badge.isBlank()) View.GONE else View.VISIBLE
                btnManage.visibility = if (item.actions.isEmpty()) View.GONE else View.VISIBLE
                btnManage.setOnClickListener { onManage(item) }
            }
        }
    }
}
