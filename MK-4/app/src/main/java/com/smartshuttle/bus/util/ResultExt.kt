package com.smartshuttle.bus.util

import org.json.JSONObject
import retrofit2.HttpException

fun Throwable.userMessage(defaultMessage: String): String {
    if (this is HttpException) {
        return try {
            val body = response()?.errorBody()?.string().orEmpty()
            val msg = JSONObject(body).optString("message")
            msg.ifBlank { defaultMessage }
        } catch (_: Exception) {
            defaultMessage
        }
    }
    return localizedMessage?.takeIf { it.isNotBlank() } ?: defaultMessage
}