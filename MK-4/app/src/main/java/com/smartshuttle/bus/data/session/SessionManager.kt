package com.smartshuttle.bus.data.session

import android.content.Context

class SessionManager(context: Context) {
    private val prefs = context.getSharedPreferences("smartshuttle_session", Context.MODE_PRIVATE)

    fun saveUser(id: Int, name: String, email: String, phone: String, role: String) {
        prefs.edit()
            .putInt("id", id)
            .putString("name", name)
            .putString("email", email)
            .putString("phone", phone)
            .putString("role", role)
            .putBoolean("logged_in", true)
            .apply()
    }

    fun clear() = prefs.edit().clear().apply()
    fun isLoggedIn(): Boolean = prefs.getBoolean("logged_in", false)
    fun isAdmin(): Boolean = prefs.getString("role", "user") == "admin"
    fun id(): Int = prefs.getInt("id", -1)
    fun name(): String = prefs.getString("name", "") ?: ""
    fun email(): String = prefs.getString("email", "") ?: ""
    fun phone(): String = prefs.getString("phone", "") ?: ""
    fun role(): String = prefs.getString("role", "user") ?: "user"

    fun profileName(): String = prefs.getString("profile_name", name()) ?: name()
    fun profileEmail(): String = prefs.getString("profile_email", email()) ?: email()
    fun profilePhone(): String = prefs.getString("profile_phone", phone()) ?: phone()
    fun saveProfile(name: String, email: String, phone: String) {
        prefs.edit()
            .putString("profile_name", name)
            .putString("profile_email", email)
            .putString("profile_phone", phone)
            .putString("name", name)
            .putString("email", email)
            .putString("phone", phone)
            .apply()
    }

    fun notificationsEnabled(): Boolean = prefs.getBoolean("notif_enabled", true)
    fun setNotificationsEnabled(enabled: Boolean) = prefs.edit().putBoolean("notif_enabled", enabled).apply()

    fun readNotifications(): Set<String> =
        prefs.getStringSet("notif_read", emptySet())?.toSet() ?: emptySet()

    fun markNotificationsRead(codes: Collection<String>) {
        prefs.edit().putStringSet("notif_read", readNotifications() + codes).apply()
    }

    // legacy aliases
    fun getId(): Int = id(); fun getName(): String = name(); fun getEmail(): String = email(); fun getPhone(): String = phone(); fun getRole(): String = role()
}
