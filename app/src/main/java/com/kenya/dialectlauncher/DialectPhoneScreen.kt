package com.kenya.dialectlauncher

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.CallLog
import android.provider.ContactsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import androidx.core.content.ContextCompat
import java.text.SimpleDateFormat
import java.util.*

data class CallItem(val name: String, val number: String, val type: Int, val time: String)
data class ContactItem(val name: String, val number: String)

@Composable
fun DialectPhoneScreen(dialectId: String, onClose: () -> Unit) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val isKikuyu = dialectId.equals("kikuyu", true) || dialectId.equals("gikuyu", true)
    var tab by remember { mutableIntStateOf(0) }
    var dial by remember { mutableStateOf("") }
    var query by remember { mutableStateOf("") }
    val perms = arrayOf(Manifest.permission.READ_CALL_LOG, Manifest.permission.READ_CONTACTS, Manifest.permission.CALL_PHONE)
    var ok by remember { mutableStateOf(perms.take(2).all { ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED }) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { r -> ok = r.values.all { it } }

    LaunchedEffect(Unit) { if (!ok) launcher.launch(perms) }
    val logs = remember(ok) { if (ok) fetchCallLogs(context) else emptyList() }
    val contacts = remember(ok) { if (ok) fetchContacts(context) else emptyList() }
    val filtered = remember(query, contacts) { if (query.isBlank()) contacts else contacts.filter { it.name.contains(query, true) || it.number.contains(query, true) } }

    Surface(Modifier.fillMaxSize(), color = Color(0xFFF7F8FA)) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onClose) { Icon(Icons.Default.ArrowBack, null) }
                Text(if (isKikuyu) "Thimũ cia Ica Ikuhĩ" else "Simu Machiegni", fontSize = 22.sp, fontWeight = FontWeight.Bold)
            }
            ScrollableTabRow(selectedTabIndex = tab, edgePadding = 8.dp) {
                listOf(if (isKikuyu) "Ciothe" else "Duto", if (isKikuyu) "Thimũ Itahũrĩtwo" else "Ma Ok Imako", if (isKikuyu) "Andũ Akwa" else "Joma Ang'eyo", if (isKikuyu) "Hũũra Thimũ" else "Goyo Simu")
                    .forEachIndexed { idx, label -> Tab(selected = tab == idx, onClick = { tab = idx }, text = { Text(label, fontWeight = FontWeight.SemiBold) }) }
            }
            if (!ok && tab != 3) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Button(onClick = { launcher.launch(perms) }) { Text(if (isKikuyu) "Hingũra Thimũ & Andũ" else "Yaw Simu gi Joma Ang'eyo") }
                }
            } else when (tab) {
                0, 1 -> {
                    val items = if (tab == 1) logs.filter { it.type == CallLog.Calls.MISSED_TYPE } else logs
                    LazyColumn(Modifier.weight(1f)) {
                        items(items) { c ->
                            val missed = c.type == CallLog.Calls.MISSED_TYPE
                            ListItem(
                                headlineContent = { Text(c.name.ifBlank { c.number }, color = if (missed) Color(0xFFD32F2F) else Color.Black, fontWeight = FontWeight.SemiBold) },
                                supportingContent = { Text(if (missed) (if (isKikuyu) "Thimũ ĩtahũrĩtwo • ${c.time}" else "Simu ma ok imako • ${c.time}") else "${c.number} • ${c.time}") },
                                leadingContent = { Icon(if (missed) Icons.Default.CallMissed else Icons.Default.Call, null, tint = if (missed) Color(0xFFD32F2F) else Color(0xFF2E7D32)) },
                                trailingContent = {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(onClick = { openSms(context, c.number) }) { Icon(Icons.Default.Message, "SMS", tint = Color(0xFF1976D2)) }
                                        IconButton(onClick = { openWhatsApp(context, c.number) }) { Icon(Icons.Default.Chat, "WhatsApp", tint = Color(0xFF25D366)) }
                                        IconButton(onClick = { placeCall(context, c.number) }) { Icon(Icons.Default.Call, "Call", tint = Color(0xFF1B5E20)) }
                                    }
                                },
                                modifier = Modifier.clickable { placeCall(context, c.number) }
                            )
                            HorizontalDivider()
                        }
                    }
                }
                2 -> Column(Modifier.weight(1f)) {
                    OutlinedTextField(
                        value = query, onValueChange = { query = it }, singleLine = true, shape = RoundedCornerShape(24.dp),
                        placeholder = { Text(if (isKikuyu) "Caria mũndũ..." else "Many ng'ato...") },
                        leadingIcon = { Icon(Icons.Default.Search, null) },
                        trailingIcon = { if (query.isNotEmpty()) IconButton(onClick = { query = "" }) { Icon(Icons.Default.Clear, null) } },
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                    LazyColumn(Modifier.weight(1f)) {
                        items(filtered) { c ->
                            ListItem(
                                headlineContent = { Text(c.name, fontWeight = FontWeight.SemiBold) },
                                supportingContent = { Text(c.number) },
                                leadingContent = { Box(Modifier.size(40.dp).background(Color(0xFF1B5E20), CircleShape), contentAlignment = Alignment.Center) { Text(c.name.take(1).uppercase(), color = Color.White, fontWeight = FontWeight.Bold) } },
                                trailingContent = {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(onClick = { openSms(context, c.number) }) { Icon(Icons.Default.Message, "SMS", tint = Color(0xFF1976D2)) }
                                        IconButton(onClick = { openWhatsApp(context, c.number) }) { Icon(Icons.Default.Chat, "WhatsApp", tint = Color(0xFF25D366)) }
                                        IconButton(onClick = { placeCall(context, c.number) }) { Icon(Icons.Default.Call, "Call", tint = Color(0xFF1B5E20)) }
                                    }
                                },
                                modifier = Modifier.clickable { placeCall(context, c.number) }
                            )
                            HorizontalDivider()
                        }
                    }
                }
                3 -> Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.Bottom, horizontalAlignment = Alignment.CenterHorizontally) {
                    OutlinedTextField(
                        value = dial,
                        onValueChange = { input -> dial = input.filter { it.isDigit() || it in setOf('+', '*', '#', '-', ' ') } },
                        singleLine = true,
                        textStyle = TextStyle(fontSize = 28.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        shape = RoundedCornerShape(16.dp),
                        leadingIcon = {
                            IconButton(onClick = {
                                val pasted = clipboardManager.getText()?.text.orEmpty()
                                val cleaned = pasted.filter { it.isDigit() || it in setOf('+', '*', '#') }
                                if (cleaned.isNotEmpty()) dial += cleaned
                            }) { Icon(Icons.Default.ContentPaste, contentDescription = "Paste") }
                        },
                        trailingIcon = {
                            if (dial.isNotEmpty()) {
                                IconButton(onClick = { clipboardManager.setText(AnnotatedString(dial)) }) {
                                    Icon(Icons.Default.ContentCopy, contentDescription = "Copy")
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp)
                    )
                    listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"), listOf("*", "0", "#")).forEach { row ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                            row.forEach { d -> OutlinedButton(onClick = { dial += d }, shape = CircleShape, modifier = Modifier.size(72.dp).padding(4.dp)) { Text(d, fontSize = 24.sp, fontWeight = FontWeight.Bold) } }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (dial.isNotEmpty()) {
                            IconButton(onClick = { openSms(context, dial) }) { Icon(Icons.Default.Message, "SMS", tint = Color(0xFF1976D2)) }
                            IconButton(onClick = { openWhatsApp(context, dial) }) { Icon(Icons.Default.Chat, "WhatsApp", tint = Color(0xFF25D366)) }
                        }
                        Button(onClick = { if (dial.isNotBlank()) placeCall(context, dial) }, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2E7D32)), shape = RoundedCornerShape(24.dp), modifier = Modifier.height(54.dp).width(150.dp)) {
                            Icon(Icons.Default.Call, null); Spacer(Modifier.width(6.dp)); Text(if (isKikuyu) "Hũũra Thimũ" else "Goyo Simu", fontSize = 15.sp)
                        }
                        if (dial.isNotEmpty()) IconButton(onClick = { dial = dial.dropLast(1) }) { Icon(Icons.Default.Backspace, null) }
                    }
                }
            }
        }
    }
}

fun placeCall(context: Context, number: String) {
    val canCall = ContextCompat.checkSelfPermission(context, Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED
    val action = if (canCall) Intent.ACTION_CALL else Intent.ACTION_DIAL
    runCatching { context.startActivity(Intent(action, Uri.parse("tel:${Uri.encode(number)}"))) }
}

fun openSms(context: Context, number: String) {
    runCatching { context.startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:${Uri.encode(number)}"))) }
}

fun openWhatsApp(context: Context, number: String) {
    val digits = number.filter { it.isDigit() }
    val intl = when {
        digits.startsWith("0") && digits.length == 10 -> "254${digits.drop(1)}"
        digits.startsWith("7") || digits.startsWith("1") -> "254$digits"
        else -> digits
    }
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://whatsapp.com"))
    runCatching { context.startActivity(intent) }
}

fun fetchCallLogs(context: Context): List<CallItem> {
    val list = mutableListOf<CallItem>()
    val fmt = SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault())
    runCatching {
        context.contentResolver.query(
            CallLog.Calls.CONTENT_URI,
            arrayOf(CallLog.Calls.CACHED_NAME, CallLog.Calls.NUMBER, CallLog.Calls.TYPE, CallLog.Calls.DATE),
            null, null, "${CallLog.Calls.DATE} DESC"
        )?.use { cursor ->
            while (cursor.moveToNext() && list.size < 60) {
                val name = cursor.getString(0) ?: ""
                val num = cursor.getString(1) ?: ""
                val type = cursor.getInt(2)
                val date = cursor.getLong(3)
                list.add(CallItem(name, num, type, fmt.format(Date(date))))
            }
        }
    }
    return list
}

fun fetchContacts(context: Context): List<ContactItem> {
    val list = mutableListOf<ContactItem>()
    val seen = mutableSetOf<String>()
    runCatching {
        context.contentResolver.query(
            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            arrayOf(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME, ContactsContract.CommonDataKinds.Phone.NUMBER),
            null, null, "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} ASC"
        )?.use { cursor ->
            while (cursor.moveToNext()) {
                val name = cursor.getString(0) ?: continue
                val num = cursor.getString(1) ?: continue
                val key = "$name|$num"
                if (seen.add(key)) list.add(ContactItem(name, num))
            }
        }
    }
    return list
}
