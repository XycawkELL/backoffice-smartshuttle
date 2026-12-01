package com.smartshuttle.bus.util

import android.content.Context
import android.widget.Toast
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Locale

object Format {
    fun currency(value: Int): String {
        val nf = NumberFormat.getCurrencyInstance(Locale("id", "ID"))
        nf.maximumFractionDigits = 0
        return nf.format(value).replace("\u00A0", " ")
    }
    fun date(iso: String): String = try {
        val inFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val outFmt = SimpleDateFormat("EEEE, d MMMM yyyy", Locale("id", "ID"))
        outFmt.format(inFmt.parse(iso)!!)
    } catch (_: Exception) { iso }
    fun shortDate(iso: String): String = try {
        val inFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val outFmt = SimpleDateFormat("d MMM yyyy", Locale("id", "ID"))
        outFmt.format(inFmt.parse(iso)!!)
    } catch (_: Exception) { iso }
    fun duration(minutes: Int): String {
        val h = minutes / 60; val m = minutes % 60
        return when { h == 0 -> "$m mnt"; m == 0 -> "$h jam"; else -> "$h j $m mnt" }
    }
    fun toast(ctx: Context, msg: String) = Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show()
}
