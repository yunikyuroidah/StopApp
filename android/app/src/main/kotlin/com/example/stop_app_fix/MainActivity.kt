package com.example.stop_app_fix

import android.content.Intent
import android.os.Build
import android.provider.Settings
import io.flutter.embedding.android.FlutterActivity
import io.flutter.embedding.engine.FlutterEngine
import io.flutter.plugin.common.MethodChannel

class MainActivity : FlutterActivity() {
	private var totalMs: Int = 0
	private var currentApp: String = "-"
	private var isMonitoring: Boolean = false

	override fun configureFlutterEngine(flutterEngine: FlutterEngine) {
		super.configureFlutterEngine(flutterEngine)
		MethodChannel(flutterEngine.dartExecutor.binaryMessenger, "stop_sosmed/control")
			.setMethodCallHandler { call, result ->
				when (call.method) {
					"getStatus" -> {
						val map = AppMonitorService.getStatus(this)
						result.success(map)
					}
					"startMonitoring" -> {
						AppMonitorService.setMonitoring(this, true)
						startMonitorService()
						result.success(true)
					}
					"stopMonitoring" -> {
						stopService(Intent(this, AppMonitorService::class.java))
						AppMonitorService.setMonitoring(this, false)
						result.success(true)
					}
					"resetToday" -> {
						AppMonitorService.resetToday(this)
						result.success(true)
					}
					"openAccessibilitySettings" -> {
						startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
						result.success(null)
					}
					"openUsageSettings" -> {
						startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
						result.success(null)
					}
					else -> result.notImplemented()
				}
			}
	}

		private fun startMonitorService() {
			val intent = Intent(this, AppMonitorService::class.java)
			if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
				startForegroundService(intent)
			} else {
				startService(intent)
			}
		}
}
