package com.kenya.dialectlauncher

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.CallLog
import android.provider.Settings
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.content.ContextCompat
import java.io.File

fun countUnreadMissedCalls(context: Context): Int {
    if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALL_LOG) != PackageManager.PERMISSION_GRANTED) return 0
    return runCatching {
        context.contentResolver.query(
            CallLog.Calls.CONTENT_URI,
            arrayOf(CallLog.Calls._ID),
            "${CallLog.Calls.TYPE} = ? AND ${CallLog.Calls.NEW} = 1",
            arrayOf(CallLog.Calls.MISSED_TYPE.toString()),
            null
        )?.use { it.count } ?: 0
    }.getOrDefault(0)
}

@SuppressLint("WrongConstant", "PrivateApi")
fun expandNotificationShade(context: Context) {
    runCatching {
        val service = context.getSystemService("statusbar")
        val statusBarManager = Class.forName("android.app.StatusBarManager")
        statusBarManager.getMethod("expandNotificationsPanel").invoke(service)
    }
}

fun uninstallAppPackage(context: Context, packageName: String) {
    val intent = Intent(Intent.ACTION_DELETE, Uri.parse("package:$packageName")).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(intent) }
}

fun openAppInfoSettings(context: Context, packageName: String) {
    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(intent) }
}

fun shareAppPackage(context: Context, appName: String, packageName: String) {
    val playUrl = "https://" + "play." + "google.com" + "/store/apps/details?id=$packageName"
    val sendIntent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, appName)
        putExtra(Intent.EXTRA_TEXT, "$appName: $playUrl")
    }
    runCatching {
        context.startActivity(Intent.createChooser(sendIntent, "Share $appName").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

fun openGoogleSearch(context: Context, voice: Boolean = false) {
    val action = if (voice) "android.speech.action.WEB_SEARCH" else Intent.ACTION_WEB_SEARCH
    val googleApp = Intent(action).setPackage("com.google.android.googlequicksearchbox")
    if (runCatching { context.startActivity(googleApp) }.isFailure) {
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://" + "www." + "google.com"))) }
    }
}

fun openLauncherApp(context: Context, app: InstalledAppInfo, onOpenDialer: () -> Unit) {
    if (app.originalName.equals("Phone", true) || app.originalName.equals("Dialer", true)) {
        onOpenDialer()
        return
    }
    if (app.isCloneProfile && app.componentName != null) {
        val launched = runCatching {
            val la = context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as? LauncherApps
            la?.startMainActivity(app.componentName, app.userHandle, null, null)
            la != null
        }.getOrDefault(false)
        if (launched) return
    }
    runCatching {
        context.packageManager.getLaunchIntentForPackage(app.packageName)?.let {
            it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(it)
        }
    }
}

fun loadSavedSlotsOnly(context: Context): List<String> {
    val saved = context.getSharedPreferences("dialect_launcher_prefs", Context.MODE_PRIVATE).getString("home_slots_v2", null)
    if (saved != null) {
        val list = saved.split("|").toMutableList()
        while (list.size < 32) list.add("")
        return list
    }
    return List(32) { "" }
}

fun buildDefaultSlots(allApps: List<InstalledAppInfo>): List<String> {
    val priority = listOf("phone", "dialer", "messages", "messaging", "sim toolkit", "camera")
    val defaults = priority.mapNotNull { key -> allApps.find { it.originalName.equals(key, true) && !it.isCloneProfile }?.uniqueKey }.distinct().take(4)
    val slots = MutableList(32) { "" }
    defaults.forEachIndexed { idx, pkg -> slots[12 + idx] = pkg }
    return slots
}

fun saveHomeSlots(context: Context, slots: List<String>) {
    context.getSharedPreferences("dialect_launcher_prefs", Context.MODE_PRIVATE).edit().putString("home_slots_v2", slots.joinToString("|")).apply()
}

fun saveWallpaperFromUri(context: Context, uri: Uri): ImageBitmap? = runCatching {
    val file = File(context.filesDir, "custom_wallpaper.jpg")
    context.contentResolver.openInputStream(uri)?.use { input -> file.outputStream().use { output -> input.copyTo(output) } }
    BitmapFactory.decodeFile(file.absolutePath)?.asImageBitmap()
}.getOrNull()

fun loadSavedWallpaper(context: Context): ImageBitmap? = runCatching {
    val file = File(context.filesDir, "custom_wallpaper.jpg")
    if (file.exists()) BitmapFactory.decodeFile(file.absolutePath)?.asImageBitmap() else null
}.getOrNull()
