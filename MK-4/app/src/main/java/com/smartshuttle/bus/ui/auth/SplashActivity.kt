package com.smartshuttle.bus.ui.auth

import android.content.Intent
import android.graphics.drawable.PictureDrawable
import android.os.Bundle
import android.view.View
import android.widget.ImageView
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.caverock.androidsvg.SVG
import com.smartshuttle.bus.databinding.ActivitySplashBinding
import com.smartshuttle.bus.data.api.ApiClient
import com.smartshuttle.bus.data.session.SessionManager
import com.smartshuttle.bus.ui.main.MainActivity
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class SplashActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val binding = ActivitySplashBinding.inflate(layoutInflater)
        setContentView(binding.root)
        loadSplashLogo(binding.ivSplashLogo)
        val session = SessionManager(this)
        lifecycleScope.launch {
            delay(700)
            if (session.isLoggedIn()) {
                try {
                    val res = ApiClient.service(this@SplashActivity).session()
                    val user = res.user
                    if (res.success && user != null) {
                        session.saveUser(user.id, user.name, user.email, user.phone, user.role)
                        startActivity(Intent(this@SplashActivity, MainActivity::class.java))
                    } else {
                        session.clear(); ApiClient.cookieJar(this@SplashActivity).clear()
                        startActivity(Intent(this@SplashActivity, LoginActivity::class.java))
                    }
                } catch (_: Exception) {
                    startActivity(Intent(this@SplashActivity, MainActivity::class.java))
                }
            } else {
                startActivity(Intent(this@SplashActivity, LoginActivity::class.java))
            }
            finish()
        }
    }

    private fun loadSplashLogo(imageView: ImageView) {
        try {
            assets.open("images/favicon.svg").use {
                val svg = SVG.getFromInputStream(it)
                imageView.setLayerType(View.LAYER_TYPE_SOFTWARE, null)
                imageView.setImageDrawable(PictureDrawable(svg.renderToPicture(192, 192)))
            }
        } catch (_: Exception) { }
    }
}