package com.smartshuttle.bus.data.api

import android.net.Uri
import android.util.Base64

/**
 * Snap dibuat langsung dari APK supaya callbacks deep-link ikut terkirim.
 * Hosted payment.php masih dipakai untuk simpan order pelunasan dan cek status.
 */
object MidtransDirect {
    const val SNAP_URL = "https://app.sandbox.midtrans.com/snap/v1/transactions"
    private const val SERVER_KEY = "SB-Mid-server-Q5tHZfumjkQ1d4.FeqMuKLnT"

    fun authHeader(): String {
        val raw = "$SERVER_KEY:".toByteArray(Charsets.UTF_8)
        return "Basic " + Base64.encodeToString(raw, Base64.NO_WRAP)
    }

    fun callbacks(code: String): Map<String, String> {
        val order = Uri.encode(code)
        val finish = "smartshuttle://payment/finish?code=$order"
        val unfinish = "smartshuttle://payment/unfinish?code=$order"
        val error = "smartshuttle://payment/error?code=$order"
        return mapOf(
            "finish" to finish,
            "unfinish" to unfinish,
            "error" to error,
            "gopayCallback" to finish,
            "shopeepayCallback" to finish
        )
    }

    fun snapBody(
        orderId: String,
        amount: Int,
        name: String,
        email: String,
        phone: String,
        busName: String,
        seats: List<Int>
    ): Map<String, @JvmSuppressWildcards Any?> {
        val c = callbacks(orderId)
        return mapOf(
            "transaction_details" to mapOf(
                "order_id" to orderId,
                "gross_amount" to amount
            ),
            "item_details" to listOf(
                mapOf(
                    "id" to orderId,
                    "price" to amount,
                    "quantity" to 1,
                    "name" to "Tiket Bus: ${busName.take(30)} Kursi ${seats.joinToString(",")}".take(50)
                )
            ),
            "customer_details" to mapOf(
                "first_name" to name.ifBlank { "Penumpang" },
                "email" to email,
                "phone" to phone
            ),
            "callbacks" to mapOf(
                "finish" to c.getValue("finish"),
                "unfinish" to c.getValue("unfinish"),
                "error" to c.getValue("error")
            ),
            "gopay" to mapOf(
                "enable_callback" to true,
                "callback_url" to c.getValue("gopayCallback")
            ),
            "shopeepay" to mapOf(
                "callback_url" to c.getValue("shopeepayCallback")
            )
        )
    }
}
