package com.smartshuttle.bus.data

import android.content.Context
import com.smartshuttle.bus.data.api.ApiClient
import com.smartshuttle.bus.data.model.Booking
import com.smartshuttle.bus.data.model.Overrides
import com.smartshuttle.bus.data.model.Route
import com.smartshuttle.bus.data.model.Schedule
import com.smartshuttle.bus.data.session.SessionManager
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

object DataRepository {
    data class City(val id: String, val name: String, val terminal: String, val plate: String)
    data class Corridor(val from: String, val to: String, val distanceKm: Int, val durationMinutes: Int, val basePrice: Int)
    data class Operator(val id: String, val name: String, val initials: String, val image: String, val priceAdd: Int, val tagline: String)
    data class TimeSlot(val departure: String, val busClass: String)
    data class ClassProfile(val priceAdd: Int, val capacity: Int, val amenities: List<String>)

    val cities = listOf(
        City("jkt","Jakarta","Terminal Pulo Gebang","B"),
        City("bdg","Bandung","Terminal Cicaheum","D"),
        City("pwt","Purwokerto","Terminal Bulupitu","R"),
        City("smg","Semarang","Terminal Terboyo","H"),
        City("yog","Yogyakarta","Terminal Giwangan","AB"),
        City("sby","Surabaya","Terminal Bungurasih","L"),
    )
    private val operators = listOf(
        Operator("sinar-jaya","Sinar Jaya","SJ","assets/bus-sinar-jaya.svg",0,"Operator bus antarkota resmi"),
        Operator("agra-mas","Agra Mas","AM","assets/bus-agra-mas.svg",5000,"Operator bus antarkota resmi"),
        Operator("rosalia-indah","Rosalia Indah","RI","assets/bus-rosalia-indah.svg",10000,"Operator bus antarkota resmi"),
        Operator("nusantara-express","Nusantara Express","NE","assets/bus-nusantara-express.svg",15000,"Operator bus antarkota resmi"),
    )
    private val classProfiles = mapOf(
        "Executive" to ClassProfile(0,32,listOf("AC","Wi-Fi","USB Charger","Reclining Seat")),
        "Executive Plus" to ClassProfile(35000,36,listOf("AC","Wi-Fi","USB Charger","Reclining Seat","Snack","Toilet")),
        "Luxury Sleeper" to ClassProfile(90000,28,listOf("AC","Wi-Fi","USB Charger","Sleeper Seat","Selimut","Toilet")),
    )
    private val timeSlots = listOf(
        TimeSlot("05:30","Executive"), TimeSlot("08:15","Executive Plus"), TimeSlot("11:00","Executive"),
        TimeSlot("14:30","Executive Plus"), TimeSlot("18:45","Executive"), TimeSlot("21:30","Luxury Sleeper"),
    )
    private val corridors = listOf(
        Corridor("jkt","bdg",155,195,120000), Corridor("jkt","pwt",330,330,165000), Corridor("jkt","smg",440,390,210000),
        Corridor("jkt","yog",560,480,260000), Corridor("jkt","sby",780,660,340000), Corridor("bdg","pwt",230,270,135000),
        Corridor("bdg","smg",350,345,185000), Corridor("bdg","yog",420,420,200000), Corridor("bdg","sby",690,585,305000),
        Corridor("pwt","smg",170,195,100000), Corridor("pwt","yog",190,210,110000), Corridor("pwt","sby",420,450,230000),
        Corridor("smg","yog",130,150,110000), Corridor("smg","sby",310,270,170000), Corridor("yog","sby",330,300,180000),
    )
    private val drivers = listOf("Ahmad Fauzi","Budi Santoso","Dedi Kurniawan","Eko Prasetyo","Fajar Nugroho","Gilang Ramadhan","Hendra Wijaya","Irfan Maulana")
    private val allDays = listOf(0,1,2,3,4,5,6)
    private val limitedDays = listOf(1,3,5)
    private val durVar = listOf(0,15,30,10,20,25)

    val routes = mutableListOf<Route>()
    val schedules = mutableListOf<Schedule>()
    var customRoutes: List<Route> = emptyList()
    var customSchedules: List<Schedule> = emptyList()
    private var baseSchedules: List<Schedule> = emptyList()
    private var bookingsCache: List<Booking> = emptyList()
    private var built = false

    fun ensureBuilt() {
        if (built) return
        routes.clear(); schedules.clear()
        var counter = 0
        for (c in corridors) {
            val a = cities.first { it.id == c.from }; val b = cities.first { it.id == c.to }
            for (dir in listOf(a to b, b to a)) {
                val o = dir.first; val d = dir.second
                val routeId = "${o.id}-${d.id}"
                val opDays = if (routeId == "pwt-sby" || routeId == "sby-pwt") limitedDays else allDays
                val note = if (opDays.size < 7) "Rute ini hanya beroperasi pada hari Senin, Rabu, dan Jumat." else "Rute ini beroperasi setiap hari."
                routes.add(Route(routeId,o.id,d.id,o.name,d.name,o.terminal,d.terminal,c.distanceKm,c.durationMinutes,c.basePrice,opDays,"Aktif",false))
                timeSlots.forEachIndexed { idx, slot ->
                    val profile = classProfiles[slot.busClass]!!
                    val op = operators[counter % operators.size]
                    val duration = c.durationMinutes + durVar[idx]
                    val arr = addMinutes(slot.departure, duration)
                    counter++
                    val id = "$routeId-${idx+1}"
                    schedules.add(Schedule(
                        id=id, routeId=routeId, busId="BUS-${counter.toString().padStart(3,'0')}",
                        originId=o.id, destinationId=d.id, originName=o.name, destinationName=d.name,
                        originTerminal=o.terminal, destinationTerminal=d.terminal,
                        departure=slot.departure, arrival=arr.first, arrivalDayOffset=arr.second,
                        durationMinutes=duration, distanceKm=c.distanceKm,
                        price=c.basePrice + profile.priceAdd + op.priceAdd,
                        busClass=slot.busClass, busName="${op.name} ${slot.busClass}",
                        operator=op.name, operatorName=op.name, operatorId=op.id, operatorInitials=op.initials,
                        operatorTagline=op.tagline, operatorImage=op.image, image=op.image,
                        imageAlt="Ilustrasi bus ${op.name} resmi", rating=4.5, reviews=0,
                        seatCapacity=profile.capacity, seats=(1..profile.capacity).toList(), seatsPerRow=4,
                        operatingDays=opDays, facilities=profile.amenities, amenities=profile.amenities,
                        tripNote=note, plate="${o.plate} ${1027 + counter*13} SS", driverName=drivers[counter % drivers.size],
                        status=if (counter % 37 == 0) "Tidak beroperasi" else "Aktif", custom=false
                    ))
                }
            }
        }
        baseSchedules = schedules.toList()
        built = true
    }

    suspend fun refresh(context: Context) {
        ensureBuilt()
        val api = ApiClient.service(context)
        try {
            val res = api.publicData()
            customRoutes = res.customRoutes ?: emptyList()
            customSchedules = res.customSchedules ?: emptyList()
            applyAdminOverrides(res.overrides)
        } catch (_: Exception) { }
        bookingsCache = if (SessionManager(context).isLoggedIn()) {
            try { api.myBookings().bookings.orEmpty() } catch (_: Exception) { emptyList() }
        } else {
            emptyList()
        }
    }

    /** Kursi terisi mengikuti web: okupansi demo deterministik + booking akun yang tersimpan. */
    fun occupiedSeats(schedule: Schedule, date: String): Set<Int> {
        val capacity = schedule.seatCapacity.coerceAtLeast(4)
        val occupied = demoOccupiedSeats(schedule, date).toMutableSet()
        bookingsCache
            .filter { it.scheduleId == schedule.id && it.travelDate == date && !it.status.equals("dibatalkan", true) }
            .flatMap { it.seats ?: it.seatNumbers ?: emptyList() }
            .forEach { if (it in 1..capacity) occupied.add(it) }
        return occupied
    }

    fun availableSeatCount(schedule: Schedule, date: String): Int {
        val capacity = schedule.seatCapacity.coerceAtLeast(4)
        return (capacity - occupiedSeats(schedule, date).size).coerceAtLeast(0)
    }

    /** Sama persis dengan Data.getDemoOccupiedSeats() pada web. */
    fun demoOccupiedSeats(schedule: Schedule, date: String): Set<Int> {
        if (date.isBlank()) return emptySet()
        val capacity = schedule.seatCapacity.coerceAtLeast(4)
        val occupied = linkedSetOf<Int>()
        var seed = hashString("${schedule.id}:$date")
        for (seat in 1..capacity) {
            seed = (seed * 1664525L + 1013904223L) and 0xFFFFFFFFL
            val probability = ((seed ushr 9) % 100).toInt()
            if (probability < 21) occupied.add(seat)
        }
        return occupied
    }

    private fun hashString(value: String): Long {
        var hash = 2166136261L
        for (ch in value) {
            hash = hash xor ch.code.toLong()
            hash = (hash * 16777619L) and 0xFFFFFFFFL
        }
        return hash and 0xFFFFFFFFL
    }

    private fun applyAdminOverrides(overrides: Overrides?) {
        if (overrides == null) {
            schedules.clear()
            schedules.addAll(baseSchedules.map { it.copy() })
            return
        }
        val timePattern = Regex("^(?:[01]\\d|2[0-3]):[0-5]\\d$")
        schedules.clear()
        schedules.addAll(baseSchedules.map { original ->
            val settings = overrides.schedules?.get(original.id)
            val capacity = settings?.seatCapacity?.takeIf { it in 8..60 }
            val departure = settings?.departure?.takeIf { timePattern.matches(it.orEmpty()) }
            val arrival = departure?.let { addMinutes(it, original.durationMinutes) }
            val routeOff = overrides.routes?.get(original.routeId)?.active == false
            original.copy(
                price = settings?.price?.takeIf { it > 0 } ?: original.price,
                seatCapacity = capacity ?: original.seatCapacity,
                seats = capacity?.let { (1..it).toList() } ?: original.seats,
                departure = departure ?: original.departure,
                arrival = arrival?.first ?: original.arrival,
                arrivalDayOffset = arrival?.second ?: original.arrivalDayOffset,
                status = when {
                    routeOff || settings?.status == "Tidak beroperasi" -> "Tidak beroperasi"
                    else -> settings?.status?.takeIf { it.isNotBlank() } ?: original.status
                }
            )
        })
    }

    fun allCities(): List<City> {
        ensureBuilt()
        val map = linkedMapOf<String, City>()
        cities.forEach { map[it.id] = it }
        customRoutes.forEach { r ->
            if (r.originId.isNotBlank()) map.putIfAbsent(r.originId, City(r.originId, r.originName.ifBlank { r.originId }, r.originTerminal, ""))
            if (r.destinationId.isNotBlank()) map.putIfAbsent(r.destinationId, City(r.destinationId, r.destinationName.ifBlank { r.destinationId }, r.destinationTerminal, ""))
        }
        return map.values.toList()
    }

    fun allSchedules(): List<Schedule> {
        ensureBuilt()
        return schedules + customSchedules
    }

    fun search(originId: String, destinationId: String, date: String): List<Schedule> {
        return allSchedules().filter { s ->
            s.originId == originId && s.destinationId == destinationId && isDepartureAvailable(s, date)
        }.sortedBy { it.price }
    }

    fun isDepartureAvailable(s: Schedule, date: String): Boolean {
        if (s.status == "Tidak beroperasi") return false
        val cal = parseDate(date) ?: return false
        val day = cal.get(Calendar.DAY_OF_WEEK) - 1 // Sunday=0
        val opDays = s.operatingDays ?: allDays
        if (!opDays.contains(day)) return false
        val today = todayIso()
        if (date < today) return false
        if (date > today) return true
        val now = Calendar.getInstance()
        val dep = s.departure.split(":").map { it.toIntOrNull() ?: 0 }
        val depMin = dep[0]*60 + dep.getOrElse(1){0}
        val curMin = now.get(Calendar.HOUR_OF_DAY)*60 + now.get(Calendar.MINUTE)
        return depMin > curMin
    }

    fun formatCurrency(value: Int): String {
        val nf = NumberFormat.getCurrencyInstance(Locale("id", "ID"))
        nf.maximumFractionDigits = 0
        return nf.format(value).replace("\u00A0", " ")
    }

    fun formatDuration(minutes: Int): String {
        val h = minutes / 60; val m = minutes % 60
        return when { h == 0 -> "$m menit"; m == 0 -> "$h jam"; else -> "$h jam $m menit" }
    }

    fun formatDate(date: String): String {
        return try {
            val inFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            val outFmt = SimpleDateFormat("EEEE, d MMMM yyyy", Locale("id", "ID"))
            outFmt.format(inFmt.parse(date)!!)
        } catch (_: Exception) { date }
    }

    fun todayIso(): String {
        val cal = Calendar.getInstance()
        return "%04d-%02d-%02d".format(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH)+1, cal.get(Calendar.DAY_OF_MONTH))
    }

    private fun parseDate(date: String): Calendar? = try {
        val p = date.split("-").map { it.toInt() }
        Calendar.getInstance().apply { set(p[0], p[1]-1, p[2], 0,0,0); set(Calendar.MILLISECOND,0) }
    } catch (_: Exception) { null }

    private fun addMinutes(time: String, minutes: Int): Pair<String, Int> {
        val parts = time.split(":").map { it.toIntOrNull() ?: 0 }
        val total = parts[0]*60 + parts.getOrElse(1){0} + minutes
        val dayOffset = Math.floorDiv(total, 1440)
        val norm = ((total % 1440) + 1440) % 1440
        return "%02d:%02d".format(norm/60, norm%60) to dayOffset
    }

    fun getScheduleById(id: String): Schedule? = allSchedules().find { it.id == id }
}