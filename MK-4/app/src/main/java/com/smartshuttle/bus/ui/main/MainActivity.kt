package com.smartshuttle.bus.ui.main

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.Fragment
import com.smartshuttle.bus.R
import com.smartshuttle.bus.data.session.SessionManager
import com.smartshuttle.bus.databinding.ActivityMainBinding
import com.smartshuttle.bus.ui.auth.LoginActivity
import com.smartshuttle.bus.ui.dashboard.DashboardFragment
import com.smartshuttle.bus.ui.home.HomeFragment
import com.smartshuttle.bus.ui.track.TrackFragment
import com.smartshuttle.bus.ui.booking.BookingFragment

class MainActivity : AppCompatActivity() {
    lateinit var binding: ActivityMainBinding
    lateinit var session: SessionManager
    private var pendingTrackCode: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        session = SessionManager(this)

        updateAuthButton()
        binding.btnHeaderAuth.setOnClickListener {
            if (session.isLoggedIn()) {
                binding.bottomNav.selectedItemId = R.id.nav_dashboard
            } else {
                startActivity(Intent(this, LoginActivity::class.java))
            }
        }

        binding.bottomNav.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.nav_home -> show(HomeFragment(), "home")
                R.id.nav_pesan -> show(BookingFragment(), "booking")
                R.id.nav_lacak -> show(TrackFragment(), "track")
                R.id.nav_dashboard -> show(DashboardFragment(), "dashboard")
                else -> false
            }
        }

        if (savedInstanceState == null) {
            handleIntent(intent)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        val trackCode = intent?.getStringExtra("track_code")
        val tab = intent?.getStringExtra("open_tab")
        when {
            !trackCode.isNullOrBlank() -> openTrack(trackCode)
            tab == "booking" -> binding.bottomNav.selectedItemId = R.id.nav_pesan
            else -> binding.bottomNav.selectedItemId = R.id.nav_home
        }
        intent?.removeExtra("track_code")
        intent?.removeExtra("open_tab")
    }

    private fun openTrack(code: String) {
        pendingTrackCode = code
        binding.bottomNav.selectedItemId = R.id.nav_lacak
        supportFragmentManager.executePendingTransactions()
        (supportFragmentManager.findFragmentByTag("track") as? TrackFragment)?.prefill(code)
    }

    fun openTrackCode(code: String) = openTrack(code)

    fun consumeTrackCode(): String? {
        val code = pendingTrackCode
        pendingTrackCode = null
        return code
    }

    fun updateAuthButton() {
        binding.btnHeaderAuth.text = if (session.isLoggedIn()) session.getName().substringBefore(" ").ifBlank { "Akun" } else "Masuk"
    }

    private fun show(fragment: Fragment, tag: String): Boolean {
        supportFragmentManager.beginTransaction()
            .replace(R.id.fragmentContainer, fragment, tag)
            .commit()
        return true
    }

    fun navigateTo(tabId: Int) {
        binding.bottomNav.selectedItemId = tabId
    }
}