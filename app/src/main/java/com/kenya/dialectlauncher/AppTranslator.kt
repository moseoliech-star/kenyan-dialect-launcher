package com.kenya.dialectlauncher

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.text.SimpleDateFormat
import java.util.*

data class InstalledAppInfo(
    val packageName: String,
    val originalName: String,
    val translatedName: String,
    val icon: ImageBitmap?
)

fun loadTranslatedApps(context: Context, dialectId: String): List<InstalledAppInfo> {
    val pm = context.packageManager
    val mainIntent = Intent(Intent.ACTION_MAIN, null).apply { addCategory(Intent.CATEGORY_LAUNCHER) }
    val resolveInfos = pm.queryIntentActivities(mainIntent, 0)

    return resolveInfos
        .filter { it.activityInfo.packageName != context.packageName }
        .map { info ->
            val original = info.loadLabel(pm).toString()
            InstalledAppInfo(
                packageName = info.activityInfo.packageName,
                originalName = original,
                translatedName = translateAppLabel(original, dialectId),
                icon = drawableToImageBitmap(info.loadIcon(pm))
            )
        }
        .distinctBy { it.packageName }
        .sortedBy { it.translatedName.lowercase() }
}
fun translateAppLabel(originalName: String, dialectId: String): String {
    val key = originalName.trim().lowercase()
    val luoMap = mapOf(
        "phone" to "Goyo Simu", "dialer" to "Goyo Simu",
        "contacts" to "Joma Ang'eyo",
        "messages" to "Ote (SMS)", "messaging" to "Ote (SMS)",
        "camera" to "Picha", "gallery" to "Pichega", "photos" to "Pichega",
        "settings" to "Chenro", "calculator" to "Kwano",
        "clock" to "Saa", "calendar" to "Kalenda",
        "files" to "Fael", "my files" to "Faelga", "file manager" to "Fael",
        "music" to "Thum", "fm radio" to "Redio", "radio" to "Redio",
        "browser" to "Intanet", "chrome" to "Intanet",
        "maps" to "Ramani", "play store" to "Duka mar Apps",
        "notes" to "Ndiko", "recorder" to "Mako Dwol",
        "weather" to "Koth gi Chieng'", "sim toolkit" to "M-Pesa / SIM"
    )
    val kikuyuMap = mapOf(
        "phone" to "Kũhũũra Thimũ", "dialer" to "Kũhũũra Thimũ",
        "contacts" to "Andũ Akwa",
        "messages" to "Ndeto (SMS)", "messaging" to "Ndeto (SMS)",
        "camera" to "Mbica", "gallery" to "Mbica Ciakwa", "photos" to "Mbica Ciakwa",
        "settings" to "Mĩbango", "calculator" to "Gũtara",
        "clock" to "Thaa", "calendar" to "Kalenda",
        "files" to "Mabuku", "my files" to "Mabuku Makwa", "file manager" to "Mabuku",
        "music" to "Nyĩmbo", "fm radio" to "Redio", "radio" to "Redio",
        "browser" to "Intaneti", "chrome" to "Intaneti",
        "maps" to "Mabu", "play store" to "Ndũka ya Apps",
        "notes" to "Mandĩko", "recorder" to "Kũnyita Mũgambo",
        "weather" to "Rĩera", "sim toolkit" to "M-Pesa / SIM"
    )
    val dict = if (dialectId == "gikuyu") kikuyuMap else luoMap
    return dict[key] ?: originalName
}

fun formatDialectDate(date: Date, dialectId: String): String {
    val cal = Calendar.getInstance().apply { time = date }
    val dayOfWeek = cal.get(Calendar.DAY_OF_WEEK)
    val dayNum = cal.get(Calendar.DAY_OF_MONTH)
    val luoDays = listOf("", "Jumapil", "Wuok Tich", "Tich Ariyo", "Tich Adek", "Tich Ang'wen", "Tich Abich", "Ngeso")
    val kikuyuDays = listOf("", "Kĩũmĩa", "Wambere", "Wakerĩ", "Wagatathũ", "Wagatano", "Wagatandatũ", "Kũmũthĩ")
    val monthName = SimpleDateFormat("MMMM", Locale.getDefault()).format(date)
    val dayLabel = if (dialectId == "gikuyu") kikuyuDays[dayOfWeek] else luoDays[dayOfWeek]
    return "$dayLabel, $dayNum $monthName"
}

fun drawableToImageBitmap(drawable: Drawable): ImageBitmap? {
    return runCatching {
        if (drawable is BitmapDrawable && drawable.bitmap != null) {
            return drawable.bitmap.asImageBitmap()
        }
        val width = if (drawable.intrinsicWidth > 0) drawable.intrinsicWidth else 96
        val height = if (drawable.intrinsicHeight > 0) drawable.intrinsicHeight else 96
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, canvas.width, canvas.height)
        drawable.draw(canvas)
        bitmap.asImageBitmap()
    }.getOrNull()
}
