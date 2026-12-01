package com.smartshuttle.bus.data.model

import com.google.gson.JsonElement
import com.google.gson.annotations.SerializedName

data class AdminUsersResponse(
    val success: Boolean = false,
    val message: String? = null,
    val users: List<AdminUser>? = null
)

data class AdminUser(
    val id: Int = 0,
    val name: String = "",
    val email: String = "",
    val phone: String = "",
    val role: String = "user",
    @SerializedName("is_active") val isActive: Any? = null,
    @SerializedName("deleted_at") val deletedAt: String? = null,
    @SerializedName("created_at") val createdAt: String? = null,
    @SerializedName("last_login") val lastLogin: String? = null
) {
    val active: Boolean get() = when (val value = isActive) {
        is Boolean -> value
        is Number -> value.toInt() != 0
        is String -> value == "1" || value.equals("true", true)
        else -> false
    }
}

data class AdminBookingsResponse(
    val success: Boolean = false,
    val message: String? = null,
    val bookings: List<AdminBooking>? = null
)

data class AdminBooking(
    val code: String = "",
    val status: String = "",
    val paymentStatus: String = "",
    val travelDate: String = "",
    val createdAt: String = "",
    val accountName: String = "",
    val accountEmail: String = "",
    val route: String = "",
    val passenger: String = "",
    val total: Int = 0
)

data class AdminSchedulesResponse(
    val success: Boolean = false,
    val message: String? = null,
    val overrides: Overrides? = null,
    val customRoutes: List<Route>? = null,
    val customSchedules: List<Schedule>? = null
)

data class AdminReportsResponse(
    val success: Boolean = false,
    val message: String? = null,
    val bookings: AdminBookingReport? = null,
    val accounts: AdminAccountReport? = null
)

data class AdminBookingReport(
    val total: Int = 0,
    val scheduled: Int = 0,
    @SerializedName("inProgress") val inProgress: Int = 0,
    val completed: Int = 0,
    val cancelled: Int = 0,
    val gross: Int = 0
)

data class AdminAccountReport(
    val total: Int = 0,
    val active: Int = 0,
    val deleted: Int = 0
)

data class AdminAuditResponse(
    val success: Boolean = false,
    val message: String? = null,
    val events: List<AdminEvent>? = null
)

data class AdminEvent(
    val id: Int = 0,
    val action: String = "",
    @SerializedName("entity_type") val entityType: String = "",
    @SerializedName("entity_id") val entityId: String = "",
    val details: JsonElement? = null,
    @SerializedName("created_at") val createdAt: String? = null,
    @SerializedName("admin_name") val adminName: String? = null,
    @SerializedName("admin_email") val adminEmail: String? = null
)

data class PaymentResponse(
    val success: Boolean = false,
    val message: String? = null,
    val token: String? = null,
    @SerializedName("redirect_url") val redirectUrl: String? = null,
    @SerializedName("order_id") val orderId: String? = null,
    val paid: Boolean? = null,
    @SerializedName("transaction_status") val transactionStatus: String? = null,
    val booking: Booking? = null
)
