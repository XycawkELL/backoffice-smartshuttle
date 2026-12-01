package com.smartshuttle.bus.data.model

import com.google.gson.annotations.SerializedName

data class ApiResponse<T>(
    val success: Boolean = false,
    val message: String? = null,
    val errors: Map<String, String>? = null,
    val user: User? = null,
    val users: List<User>? = null,
    val bookings: List<Booking>? = null,
    val booking: Booking? = null,
    val report: AdminReport? = null,
    val audits: List<AuditLog>? = null,
    val overrides: Overrides? = null,
    val customRoutes: List<Route>? = null,
    val customSchedules: List<Schedule>? = null,
    val data: T? = null
)

data class User(
    val id: Int = 0,
    val name: String = "",
    val email: String = "",
    val phone: String = "",
    val role: String = "user",
    @SerializedName("created_at") val createdAt: String? = null,
    @SerializedName("last_login") val lastLogin: String? = null,
    @SerializedName("is_active") val isActive: Any? = null,
    @SerializedName("deleted_at") val deletedAt: String? = null
)

data class LoginRequest(val identifier: String, val password: String)
data class RegisterRequest(
    val name: String,
    val email: String,
    val phone: String,
    val password: String,
    val confirm: String
)

data class SimpleResponse(val success: Boolean = false, val message: String? = null, val errors: Map<String, String>? = null)

data class Overrides(
    val routes: Map<String, RouteOverride>? = null,
    val schedules: Map<String, ScheduleOverride>? = null
)

data class RouteOverride(
    val basePrice: Int? = null,
    val durationMinutes: Int? = null,
    val status: String? = null,
    val active: Boolean? = null
)

data class ScheduleOverride(
    val departure: String? = null,
    val arrival: String? = null,
    val price: Int? = null,
    val seatCapacity: Int? = null,
    val status: String? = null
)

data class Route(
    val id: String = "",
    val originId: String = "",
    val destinationId: String = "",
    val originName: String = "",
    val destinationName: String = "",
    val originTerminal: String = "",
    val destinationTerminal: String = "",
    val distanceKm: Int = 0,
    val durationMinutes: Int = 0,
    val basePrice: Int = 0,
    val operatingDays: List<Int>? = null,
    val status: String = "Aktif",
    val custom: Boolean = false
)

data class Schedule(
    val id: String = "",
    val routeId: String = "",
    val busId: String = "",
    val originId: String = "",
    val destinationId: String = "",
    val originName: String = "",
    val destinationName: String = "",
    val originTerminal: String = "",
    val destinationTerminal: String = "",
    val departure: String = "",
    val arrival: String = "",
    val arrivalDayOffset: Int = 0,
    val durationMinutes: Int = 0,
    val distanceKm: Int = 0,
    val price: Int = 0,
    val busClass: String = "",
    val busName: String = "",
    val operator: String = "",
    val operatorName: String = "",
    val operatorId: String = "",
    val operatorInitials: String = "",
    val operatorTagline: String = "",
    val operatorImage: String = "",
    val image: String = "",
    val imageAlt: String = "",
    val rating: Double = 0.0,
    val reviews: Int = 0,
    val seatCapacity: Int = 28,
    val seats: List<Int>? = null,
    val seatsPerRow: Int = 4,
    val operatingDays: List<Int>? = null,
    val facilities: List<String>? = null,
    val amenities: List<String>? = null,
    val tripNote: String = "",
    val plate: String = "",
    val driverName: String = "",
    val status: String = "Aktif",
    val custom: Boolean = false
)

data class PassengerDetail(
    val seat: Int = 0,
    val name: String = ""
)

data class Booking(
    val code: String = "",
    val userId: Int? = null,
    val routeId: String = "",
    val scheduleId: String = "",
    val originId: String = "",
    val destinationId: String = "",
    val originName: String = "",
    val destinationName: String = "",
    val originTerminal: String = "",
    val destinationTerminal: String = "",
    val travelDate: String = "",
    val departure: String = "",
    val arrival: String = "",
    val durationMinutes: Int = 0,
    val distanceKm: Int = 0,
    val busName: String = "",
    val busClass: String = "",
    val operatorName: String = "",
    val plate: String = "",
    val price: Int = 0,
    val total: Int = 0,
    val serviceFee: Int = 0,
    val passengers: Int = 1,
    val seats: List<Int>? = null,
    val seatNumbers: List<Int>? = null,
    val passengerDetails: List<PassengerDetail>? = null,
    val status: String = "Terjadwal",
    val paymentStatus: String = "",
    val paymentMethod: String = "",
    val paymentLabel: String = "",
    val ticketIssued: Boolean = false,
    val createdAt: String = "",
    val contactName: String = "",
    val contactEmail: String = "",
    val contactPhone: String = "",
    val notes: String = "",
    val depositAmount: Int? = null,
    val remainingAmount: Int? = null,
    val paidAmount: Int? = null,
    val depositPaid: Boolean? = null,
    val downPayment: Int? = null,
    val remainingPayment: Int? = null,
    val counterPaymentAmount: Int? = null,
    val depositPaymentStatus: String? = null,
    val balancePaymentStatus: String? = null,
    val balancePaymentOrderId: String? = null,
    val previewCompleted: Boolean = false,
    val previewCompletedAt: String? = null
)

data class BookingSubmitRequest(val booking: Booking)

data class AdminReport(
    val total: Int = 0,
    val confirmed: Int = 0,
    val pending: Int = 0,
    val cancelled: Int = 0,
    val revenue: Int = 0
)

data class AuditLog(
    val id: Int = 0,
    val actor: String = "",
    val action: String = "",
    val target: String = "",
    val detail: String = "",
    @SerializedName("created_at") val createdAt: String? = null
)
