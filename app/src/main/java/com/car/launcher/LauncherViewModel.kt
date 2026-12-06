package com.car.launcher

import android.app.Application
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

data class AppInfo(val label: String, val packageName: String, val icon: ImageBitmap)

class LauncherViewModel(app: Application) : AndroidViewModel(app) {
    private val prefs = app.getSharedPreferences("launcher", Context.MODE_PRIVATE)

    private val _apps = MutableStateFlow<List<AppInfo>>(emptyList())
    val apps: StateFlow<List<AppInfo>> = _apps

    private val _pinned = MutableStateFlow(loadPinned())
    val pinned: StateFlow<List<String>> = _pinned

    val media = MediaRepository(app)

    private val packageReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) = loadApps()
    }

    init {
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_CHANGED)
            addDataScheme("package")
        }
        app.registerReceiver(packageReceiver, filter)
        loadApps()
    }

    private fun loadApps() {
        val ctx = getApplication<Application>()
        viewModelScope.launch(Dispatchers.Default) {
            val pm = ctx.packageManager
            val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            val list = pm.queryIntentActivities(intent, 0)
                .filter { it.activityInfo.packageName != ctx.packageName }
                .map {
                    AppInfo(
                        label = it.loadLabel(pm).toString(),
                        packageName = it.activityInfo.packageName,
                        icon = it.loadIcon(pm).toBitmap(160, 160).asImageBitmap(),
                    )
                }
                .distinctBy { it.packageName }
                .sortedBy { it.label.lowercase() }
            _apps.value = list
            // bỏ ghim các app đã gỡ
            val installed = list.map { it.packageName }.toSet()
            val cleaned = _pinned.value.filter { it in installed }
            if (cleaned != _pinned.value) savePinned(cleaned)
        }
    }

    fun launch(packageName: String) {
        val ctx = getApplication<Application>()
        ctx.packageManager.getLaunchIntentForPackage(packageName)?.let {
            it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            ctx.startActivity(it)
        }
    }

    /**
     * Mở [left] rồi chia đôi màn hình và mở [right] ở nửa còn lại.
     * Trả về thông báo lỗi (nếu có) để hiển thị cho người dùng.
     */
    fun startSplit(left: String, right: String): String? {
        val ctx = getApplication<Application>()
        val service = SplitService.instance
        if (service == null) {
            ctx.startActivity(Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            return "Hãy bật \"Car Launcher - Chia đôi màn hình\" trong Trợ năng, rồi bấm lại"
        }
        val pm = ctx.packageManager
        val leftIntent = pm.getLaunchIntentForPackage(left) ?: return "Không mở được app bên trái"
        val rightIntent = pm.getLaunchIntentForPackage(right) ?: return "Không mở được app bên phải"
        val handler = android.os.Handler(android.os.Looper.getMainLooper())
        ctx.startActivity(leftIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        handler.postDelayed({
            service.performGlobalAction(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_TOGGLE_SPLIT_SCREEN)
            handler.postDelayed({
                ctx.startActivity(
                    rightIntent.addFlags(
                        Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT or Intent.FLAG_ACTIVITY_MULTIPLE_TASK
                    )
                )
            }, 1500)
        }, 1500)
        return null
    }

    fun togglePin(packageName: String) {
        val cur = _pinned.value
        savePinned(if (packageName in cur) cur - packageName else (cur + packageName).takeLast(MAX_PINNED))
    }

    private fun savePinned(list: List<String>) {
        _pinned.value = list
        prefs.edit().putString("pinned", list.joinToString(",")).apply()
    }

    private fun loadPinned() =
        prefs.getString("pinned", "").orEmpty().split(",").filter { it.isNotBlank() }

    override fun onCleared() {
        getApplication<Application>().unregisterReceiver(packageReceiver)
        media.stop()
    }

    companion object {
        const val MAX_PINNED = 8
    }
}
