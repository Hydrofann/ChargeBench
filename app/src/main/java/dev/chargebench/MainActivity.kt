package dev.chargebench

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import dev.chargebench.ui.ChargeBenchTheme
import dev.chargebench.ui.Shell

class MainActivity : ComponentActivity() {
    private val monitor get() = (application as ChargeBenchApp).monitor
    private val permission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted) Toast.makeText(this,
            "Notifications are off. Stop recording from the dashboard.", Toast.LENGTH_LONG).show()
        monitor.requestStart(this)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        setContent { ChargeBenchTheme { Shell(monitor, ::startRecording) } }
    }

    override fun onStart() {
        super.onStart()
        monitor.setVisible(true)
    }

    override fun onStop() {
        monitor.setVisible(false)
        super.onStop()
    }

    private fun startRecording() {
        val preferences = getSharedPreferences("preferences", MODE_PRIVATE)
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED &&
            !preferences.getBoolean("asked_for_notifications", false)) {
            preferences.edit().putBoolean("asked_for_notifications", true).apply()
            permission.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else monitor.requestStart(this)
    }
}
