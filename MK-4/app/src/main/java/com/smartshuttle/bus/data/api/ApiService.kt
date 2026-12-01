package com.smartshuttle.bus.data.api

import com.smartshuttle.bus.data.model.AdminAuditResponse
import com.smartshuttle.bus.data.model.AdminBookingsResponse
import com.smartshuttle.bus.data.model.AdminReportsResponse
import com.smartshuttle.bus.data.model.AdminSchedulesResponse
import com.smartshuttle.bus.data.model.AdminUsersResponse
import com.smartshuttle.bus.data.model.ApiResponse
import com.smartshuttle.bus.data.model.Booking
import com.smartshuttle.bus.data.model.BookingSubmitRequest
import com.smartshuttle.bus.data.model.LoginRequest
import com.smartshuttle.bus.data.model.PaymentResponse
import com.smartshuttle.bus.data.model.RegisterRequest
import com.smartshuttle.bus.data.model.SimpleResponse
import com.smartshuttle.bus.data.model.User
import okhttp3.ResponseBody
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Query
import retrofit2.http.Url
import retrofit2.http.Streaming

data class AuthResponse(val success: Boolean = false, val message: String? = null, val errors: Map<String,String>? = null, val user: User? = null)
data class PublicDataResponse(
    val success: Boolean = false,
    val overrides: com.smartshuttle.bus.data.model.Overrides? = null,
    val customRoutes: List<com.smartshuttle.bus.data.model.Route>? = null,
    val customSchedules: List<com.smartshuttle.bus.data.model.Schedule>? = null
)
data class BookingsResponse(val success: Boolean = false, val message: String? = null, val booking: Booking? = null, val bookings: List<Booking>? = null)
data class LegacyImportRequest(val legacyImport: Boolean = true, val bookings: List<Booking>)

interface ApiService {
    @POST("api/login.php")
    suspend fun login(@Body body: LoginRequest): AuthResponse

    @POST("api/register.php")
    suspend fun register(@Body body: RegisterRequest): AuthResponse

    @GET("api/session.php")
    suspend fun session(): AuthResponse

    @POST("api/logout.php")
    suspend fun logout(): SimpleResponse

    @POST("api/password-reset.php")
    suspend fun passwordReset(@Body body: Map<String, String>): SimpleResponse

    @POST("api/delete-account.php")
    suspend fun deleteAccount(@Body body: Map<String, String>): SimpleResponse

    @GET("api/public-data.php")
    suspend fun publicData(): PublicDataResponse

    @GET("api/bookings.php")
    suspend fun myBookings(): BookingsResponse

    @POST("api/bookings.php")
    suspend fun createBooking(@Body body: BookingSubmitRequest): BookingsResponse

    @POST("api/bookings.php")
    suspend fun importLegacyBookings(@Body body: LegacyImportRequest): SimpleResponse

    @POST("api/bookings.php")
    suspend fun completePreview(@Body body: Map<String, @JvmSuppressWildcards Any?>): SimpleResponse

    @POST("api/payment.php")
    suspend fun payment(@Body body: Map<String, @JvmSuppressWildcards Any?>): PaymentResponse

    @POST("")
    suspend fun snapCreate(
        @Url url: String,
        @Header("Authorization") authorization: String,
        @Body body: Map<String, @JvmSuppressWildcards Any?>
    ): PaymentResponse

    @POST("api/admin/manage.php")
    suspend fun admin(@Body body: Map<String, @JvmSuppressWildcards Any?>): ApiResponse<Any>

    @GET("api/admin/manage.php")
    suspend fun adminUsers(
        @Query("view") view: String = "users",
        @Query("q") query: String = ""
    ): AdminUsersResponse

    @GET("api/admin/manage.php")
    suspend fun adminBookings(@Query("view") view: String = "bookings", @Query("q") query: String = ""): AdminBookingsResponse

    @GET("api/admin/manage.php")
    suspend fun adminSchedules(@Query("view") view: String = "schedules"): AdminSchedulesResponse

    @GET("api/admin/manage.php")
    suspend fun adminReports(@Query("view") view: String = "reports"): AdminReportsResponse

    @GET("api/admin/manage.php")
    suspend fun adminAudit(@Query("view") view: String = "audit"): AdminAuditResponse

    @Streaming
    @GET("api/admin/manage.php")
    suspend fun adminExport(@Query("view") view: String = "export"): ResponseBody
}
