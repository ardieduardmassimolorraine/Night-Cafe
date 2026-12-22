package com.nightcafe.app

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue

class MainActivity : ComponentActivity() {
    private var pendingSection = "Cozy"
    private var pendingSub = ""
    private lateinit var permLauncher: androidx.activity.result.ActivityResultLauncher<Array<String>>
    private lateinit var pickLauncher: androidx.activity.result.ActivityResultLauncher<Array<String>>

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        Engine.init(applicationContext)
        permLauncher = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { askBattery() }
        pickLauncher = registerForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
            uris?.forEach { Engine.addCustom(it, pendingSection, pendingSub) }
        }
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(primary = CY, background = BG, surface = CARD)) {
                AppRoot(
                    onAdd = { sec, sb -> pendingSection = sec; pendingSub = sb; pickLauncher.launch(arrayOf("audio/*", "application/ogg", "application/octet-stream")) },
                    onPerms = { requestAll() }
                )
            }
        }
        // ask on every launch while something is missing (storage, notifications, background / battery)
        if (missingPerms().isNotEmpty()) requestAll() else askBattery()
        WidgetUtil.refresh(this)
    }

    private fun wanted(): List<String> {
        val l = ArrayList<String>()
        if (Build.VERSION.SDK_INT >= 33) { l.add(Manifest.permission.POST_NOTIFICATIONS); l.add(Manifest.permission.READ_MEDIA_AUDIO) }
        else l.add(Manifest.permission.READ_EXTERNAL_STORAGE)
        return l
    }

    private fun missingPerms() = wanted().filter { checkSelfPermission(it) != android.content.pm.PackageManager.PERMISSION_GRANTED }

    private fun requestAll() {
        val m = missingPerms()
        if (m.isEmpty()) askBattery() else permLauncher.launch(m.toTypedArray())
    }

    private fun askBattery() {
        try {
            val pm = getSystemService(POWER_SERVICE) as PowerManager
            if (!pm.isIgnoringBatteryOptimizations(packageName)) {
                startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).setData(Uri.parse("package:$packageName")))
            }
        } catch (e: Throwable) { }
    }
}
