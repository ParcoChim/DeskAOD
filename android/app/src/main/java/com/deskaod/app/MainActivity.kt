package com.deskaod.app

import android.Manifest
import android.content.Intent
import android.content.pm.ActivityInfo
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.deskaod.app.data.OrientationMode
import com.deskaod.app.ui.DeskDashboardScreen
import com.deskaod.app.ui.DeskViewModel
import com.deskaod.app.ui.theme.DeskAodTheme

class MainActivity : ComponentActivity() {

    private val viewModel: DeskViewModel by viewModels()

    private val calendarPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.refreshCalendar()
        if (granted) {
            Toast.makeText(this, "已連結手機日曆！", Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(this, "未授權日曆，你仍然可以使用內置待辦清單", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Keep screen permanently awake for desk / bedside AOD usage
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        }
        WindowCompat.setDecorFitsSystemWindows(window, false)
        enableImmersiveFullscreen()

        setContent {
            val state by viewModel.uiState.collectAsState()

            // Sync orientation lock
            LaunchedEffect(state.settings.orientationMode) {
                requestedOrientation = when (state.settings.orientationMode) {
                    OrientationMode.LANDSCAPE -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                    OrientationMode.PORTRAIT -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                    OrientationMode.AUTO -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                }
            }

            // Sync hardware window brightness
            LaunchedEffect(state.settings.brightness, state.settings.isNightDimActive) {
                val lp = window.attributes
                lp.screenBrightness = if (state.settings.isNightDimActive) {
                    0.01f
                } else {
                    state.settings.brightness.coerceIn(0.02f, 1.0f)
                }
                window.attributes = lp
            }

            DeskAodTheme {
                DeskDashboardScreen(
                    viewModel = viewModel,
                    isDreamMode = false,
                    onRequestCalendarPermission = {
                        calendarPermissionLauncher.launch(Manifest.permission.READ_CALENDAR)
                    },
                    onOpenScreenSaverSettings = {
                        openScreenSaverSettings()
                    }
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        enableImmersiveFullscreen()
        viewModel.refreshCalendar()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            enableImmersiveFullscreen()
        }
    }

    private fun enableImmersiveFullscreen() {
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.hide(WindowInsetsCompat.Type.systemBars())
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
    }

    private fun openScreenSaverSettings() {
        runCatching {
            startActivity(Intent(Settings.ACTION_DREAM_SETTINGS))
        }.onFailure {
            runCatching {
                startActivity(Intent(Settings.ACTION_DISPLAY_SETTINGS))
            }.onFailure {
                Toast.makeText(this, "請喺手機「設定 → 顯示 → 螢幕保護程式」揀選 DeskAOD", Toast.LENGTH_LONG).show()
            }
        }
    }
}
