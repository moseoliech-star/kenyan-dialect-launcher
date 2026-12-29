package com.kenya.dialectlauncher

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.os.Process
import android.os.UserHandle
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.text.SimpleDateFormat
import java.util.*

data class InstalledAppInfo(
    val packageName: String,
    val originalName: String,
    val translatedName: String,
    val icon: ImageBitmap?,
    val componentName: ComponentName? = null,
    val userHandle: UserHandle = Process.myUserHandle(),
    val isCloneProfile: Boolean = false
) {
    val uniqueKey: String
        get() = if (isCloneProfile) "$packageName#clone_${userHandle.hashCode()}" else packageName
}

data class LauncherTheme(
    val id: String,
    val name: String,
    val colors: List<Color>,
    val accent: Color,
    val cardColor: Color
)

val launcherThemes = listOf(
    LauncherTheme("forest", "Savannah Green", listOf(Color(0xFF0E2A1E), Color(0xFF163D2B), Color(0xFF0B1F16)), Color(0xFFE5B84B), Color(0xFF1D4734)),
    LauncherTheme("terracotta", "Maasai Clay", listOf(Color(0xFF3E1810), Color(0xFF5C2418), Color(0xFF260D08)), Color(0xFFFFB74D), Color(0xFF4A1D13)),
    LauncherTheme("lake", "Lake Victoria", listOf(Color(0xFF0A2239), Color(0xFF133B5C), Color(0xFF071726)), Color(0xFF4FC3F7), Color(0xFF102E4A)),
    LauncherTheme("midnight", "Rift Midnight", listOf(Color(0xFF121212), Color(0xFF1E1E24), Color(0xFF09090B)), Color(0xFFFFD54F), Color(0xFF24242C))
)

fun loadTranslatedApps(context: Context, dialectId: String): List<InstalledAppInfo> {
    val primaryUser = Process.myUserHandle()
    val launcherApps = runCatching {
        context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as? LauncherApps
    }.getOrNull()

    val multiProfileApps = runCatching {
        if (launcherApps == null) return@runCatching emptyList()
        val profiles = launcherApps.profiles.ifEmpty { listOf(primaryUser) }
        profiles.flatMap { profile ->
            val isClone = profile != primaryUser
            launcherApps.getActivityList(null, profile)
                .filter { it.applicationInfo.packageName != context.packageName }
                .map { info ->
                    val rawLabel = info.label?.toString().orEmpty().ifBlank { info.applicationInfo.packageName }
                    val baseTranslated = translateAppLabel(rawLabel, dialectId)
                    val displayLabel = if (isClone && !baseTranslated.contains("2") && !baseTranslated.contains("Clone", true) && !baseTranslated.contains("Dual", true)) {
                        "$baseTranslated (Dual)"
                    } else {
                        baseTranslated
                    }
                    val badged = runCatching { info.getBadgedIcon(0) }.getOrNull()
                    InstalledAppInfo(
                        packageName = info.applicationInfo.packageName,
                        originalName = rawLabel,
                        translatedName = displayLabel,
                        icon = badged?.let { drawableToImageBitmap(it) },
                        componentName = info.componentName,
                        userHandle = profile,
                        isCloneProfile = isClone
                    )
                }
        }
    }.getOrDefault(emptyList())

    if (multiProfileApps.isNotEmpty()) {
        return multiProfileApps
            .distinctBy { it.uniqueKey }
            .sortedBy { it.translatedName.lowercase() }
    }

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
        .distinctBy { it.uniqueKey }
        .sortedBy { it.translatedName.lowercase() }
}

fun translateAppLabel(originalName: String, dialectId: String): String {
    val key = originalName.trim().lowercase()
    DialectRepository.getPack(dialectId)?.app_labels?.get(key)
        ?.replace("(SMS)", "", ignoreCase = true)
        ?.trim()
        ?.takeIf { it.isNotEmpty() }
        ?.let { return it }

    val luoMap = mapOf(
        "phone" to "Goyo Simu", "dialer" to "Goyo Simu",
        "contacts" to "Joma Ang'eyo",
        "messages" to "Ote", "messaging" to "Ote",
        "camera" to "Picha", "gallery" to "Pichega", "photos" to "Pichega",
        "settings" to "Chenro", "calculator" to "Kwano",
        "clock" to "Saa", "calendar" to "Kwano mar Ndalo",
        "facebook" to "Wangbook", "facebook lite" to "Wangbook Lite",
        "files" to "Fael", "my files" to "Faelga", "file manager" to "Fael",
        "music" to "Thum", "fm radio" to "Redio", "radio" to "Redio",
        "browser" to "Intanet", "chrome" to "Intanet",
        "maps" to "Ramani", "google maps" to "Ramani",
        "compass" to "Ranyisi mar Yore",
        "play store" to "Duka mar Apps",
        "notes" to "Ndiko", "recorder" to "Mako Dwol",
        "weather" to "Koth gi Chieng'", "sim toolkit" to "M-Pesa / SIM"
    )
    val kikuyuMap = mapOf(
        "phone" to "Kũhũũra Thimũ", "dialer" to "Kũhũũra Thimũ",
        "contacts" to "Andũ Akwa",
        "messages" to "Ndeto", "messaging" to "Ndeto",
        "camera" to "Mbica", "gallery" to "Mbica Ciakwa", "photos" to "Mbica Ciakwa",
        "settings" to "Mĩbango", "calculator" to "Gũtara",
        "clock" to "Thaa", "calendar" to "Karenda",
        "facebook" to "Ũthiũ Ibuku", "facebook lite" to "Ũthiũ Ibuku Lite",
        "files" to "Mabuku", "my files" to "Mabuku Makwa", "file manager" to "Mabuku",
        "music" to "Nyĩmbo", "fm radio" to "Redio", "radio" to "Redio",
        "browser" to "Intaneti", "chrome" to "Intaneti",
        "maps" to "Mũcoro wa Njĩra", "google maps" to "Mũcoro wa Njĩra",
        "compass" to "Kĩonereria kĩa Njĩra",
        "play store" to "Ndũka ya Apps",
        "notes" to "Mandĩko", "recorder" to "Kũnyita Mũgambo",
        "weather" to "Rĩera", "sim toolkit" to "M-Pesa / SIM"
    )
    val isDholuo = dialectId.equals("dholuo", true)
    val isKikuyu = dialectId.equals("kikuyu", true) || dialectId.equals("gikuyu", true)
    val dict = when {
        isDholuo -> luoMap
        isKikuyu -> kikuyuMap
        else -> emptyMap()
    }
    return dict[key] ?: originalName
}

fun formatDialectDate(date: Date, dialectId: String): String {
    val cal = Calendar.getInstance().apply { time = date }
    val dayOfWeek = cal.get(Calendar.DAY_OF_WEEK)
    val dayNum = cal.get(Calendar.DAY_OF_MONTH)
    val monthName = SimpleDateFormat("MMMM", Locale.getDefault()).format(date)

    val jsonDays = DialectRepository.getPack(dialectId)?.days_of_week.orEmpty()
    if (jsonDays.size >= 7) {
        return "${jsonDays[dayOfWeek - 1]}, $dayNum $monthName"
    }

    val luoDays = listOf("", "Jumapil", "Wuok Tich", "Tich Ariyo", "Tich Adek", "Tich Ang'wen", "Tich Abich", "Ngeso")
    val kikuyuDays = listOf("", "Kĩũmĩa", "Wambere", "Wakerĩ", "Wagatathũ", "Wagatano", "Wagatandatũ", "Njuuma")
    val isKikuyu = dialectId.equals("kikuyu", true) || dialectId.equals("gikuyu", true)
    val dayLabel = if (isKikuyu) kikuyuDays[dayOfWeek] else luoDays[dayOfWeek]
    return "$dayLabel, $dayNum $monthName"
}

fun drawableToImageBitmap(drawable: Drawable): ImageBitmap? {
    return runCatching {
        if (drawable is BitmapDrawable && drawable.bitmap != null) {
            return drawable.bitmap.asImageBitmap()
        }
        val width = if (drawable.intrinsicWidth > 0) drawable.intrinsicWidth else 144
        val height = if (drawable.intrinsicHeight > 0) drawable.intrinsicHeight else 144
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, canvas.width, canvas.height)
        drawable.draw(canvas)
        bitmap.asImageBitmap()
    }.getOrNull()
}
