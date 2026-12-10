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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import androidx.core.content.ContextCompat
import java.text.SimpleDateFormat
import java.util.*

data class CallItem(val name: String, val number: String, val type: Int, val time: String)
data class ContactItem(val name: String, val number: String)

@Composable
fun DialectPhoneScreen(dialectId: String, onClose: () -> Unit) {
    val context = LocalContext.current
    val isKikuyu = dialectId == "gikuyu"
    var tab by remember { mutableIntStateOf(0) }
    var dial by remember { mutableStateOf("") }
    var contactQuery by remember { mutableStateOf("") }
    val perms = arrayOf(Manifest.permission.READ_CALL_LOG, Manifest.permission.READ_CONTACTS, Manifest.permission.CALL_PHONE)
    var ok by remember { mutableStateOf(perms.take(2).all { ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED }) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { r -> ok = r.values.all { it } }

    LaunchedEffect(Unit) { if (!ok) launcher.launch(perms) }
    val logs = remember(ok) { if (ok) fetchCallLogs(context) else emptyList() }
    val contacts = remember(ok) { if (ok) fetchContacts(context) else emptyList() }
    val filteredContacts = remember(contactQuery, contacts) {
        if (contactQuery.isBlank()) contacts
        else contacts.filter { it.name.contains(contactQuery, true) || it.number.contains(contactQuery, true) }
    }

    Surface(Modifier.fillMaxSize(), color = Color(0xFFF7F8FA)) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onClose) { Icon(Icons.Default.ArrowBack, null) }
                Text(if (isKikuyu) "Thimũ cia Ica Ikuhĩ" else "Simu Machiegni", fontSize = 22.sp, fontWeight = FontWeight.Bold)
            }
            ScrollableTabRow(selectedTabIndex = tab, edgePadding = 8.dp) {
                listOf(
                    if (isKikuyu) "Ciothe" else "Duto",
                    if (isKikuyu) "Thimũ Itahũrĩtwo" else "Ma Ok Imako",
                    if (isKikuyu) "Andũ Akwa" else "Joma Ang'eyo",
                    if (isKikuyu) "Hũũra Thimũ" else "Goyo Simu"
                ).forEachIndexed { idx, label ->
                    Tab(selected = tab == idx, onClick = { tab = idx }, text = { Text(label, fontWeight = FontWeight.SemiBold) })
                }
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
                                trailingContent = { IconButton(onClick = { placeCall(context, c.number) }) { Icon(Icons.Default.Call, null, tint = Color(0xFF1B5E20)) } },
                                modifier = Modifier.clickable { placeCall(context, c.number) }
                            )
                            HorizontalDivider()
                        }
                    }
                }
                2 -> Column(Modifier.weight(1f)) {
                    OutlinedTextField(
                        value = contactQuery,
                        onValueChange = { contactQuery = it },
                        singleLine = true,
                        shape = RoundedCornerShape(24.dp),
                        placeholder = { Text(if (isKikuyu) "Caria mũndũ..." else "Many ng'ato...") },
                        leadingIcon = { Icon(Icons.Default.Search, null) },
                        trailingIcon = { if (contactQuery.isNotEmpty()) IconButton(onClick = { contactQuery = "" }) { Icon(Icons.Default.Clear, null) } },
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                    LazyColumn(Modifier.weight(1f)) {
                        items(filteredContacts) { c ->
                            ListItem(
                                headlineContent = { Text(c.name, fontWeight = FontWeight.SemiBold) },
                                supportingContent = { Text(c.number) },
                                leadingContent = { Box(Modifier.size(40.dp).background(Color(0xFF1B5E20), CircleShape), contentAlignment = Alignment.Center) { Text(c.name.take(1).uppercase(), color = Color.White, fontWeight = FontWeight.Bold) } },
                                trailingContent = { IconButton(onClick = { placeCall(context, c.number) }) { Icon(Icons.Default.Call, null, tint = Color(0xFF1B5E20)) } },
                                modifier = Modifier.clickable { placeCall(context, c.number) }
                            )
                            HorizontalDivider()
                        }
                    }
                }
                3 -> Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.Bottom, horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(dial, fontSize = 32.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 16.dp))
                    listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"), listOf("*", "0", "#")).forEach { row ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                            row.forEach { d -> OutlinedButton(onClick = { dial += d }, shape = CircleShape, modifier = Modifier.size(72.dp).padding(4.dp)) { Text(d, fontSize = 24.sp, fontWeight = FontWeight.Bold) } }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(20.dp), verticalAlignment = Alignment.CenterVertically) {
                        Button(onClick = { if (dial.isNotBlank()) placeCall(context, dial) }, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2E7D32)), shape = RoundedCornerShape(24.dp), modifier = Modifier.height(54.dp).width(160.dp)) {
                            Icon(Icons.Default.Call, null); Spacer(Modifier.width(8.dp)); Text(if (isKikuyu) "Hũũra Thimũ" else "Goyo Simu", fontSize = 16.sp)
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
    runCatching { context.startActivity(Intent(if (canCall) Intent.ACTION_CALL else Intent.ACTION_DIAL, Uri.parse("tel:${Uri.encode(number)}"))) }
}

fun fetchCallLogs(context: Context): List<CallItem> = buildList {
    val fmt = SimpleDateFormat("HH:mm", Locale.getDefault())
    runCatching {
        context.contentResolver.query(CallLog.Calls.CONTENT_URI, null, null, null, "${CallLog.Calls.DATE} DESC")?.use { c ->
            val n = c.getColumnIndex(CallLog.Calls.CACHED_NAME); val p = c.getColumnIndex(CallLog.Calls.NUMBER)
            val t = c.getColumnIndex(CallLog.Calls.TYPE); val d = c.getColumnIndex(CallLog.Calls.DATE)
            while (c.moveToNext() && size < 60) add(CallItem(if (n >= 0) c.getString(n) ?: "" else "", if (p >= 0) c.getString(p) ?: "" else "", if (t >= 0) c.getInt(t) else 1, if (d >= 0) fmt.format(Date(c.getLong(d))) else ""))
        }
    }
}

fun fetchContacts(context: Context): List<ContactItem> = buildList {
    runCatching {
        context.contentResolver.query(ContactsContract.CommonDataKinds.Phone.CONTENT_URI, null, null, null, "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} ASC")?.use { c ->
            val n = c.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME); val p = c.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
            while (c.moveToNext() && size < 300) { val name = if (n >= 0) c.getString(n) ?: "" else ""; if (name.isNotBlank()) add(ContactItem(name, if (p >= 0) c.getString(p) ?: "" else "")) }
        }
    }
}.distinctBy { it.name + it.number.replace(" ", "").takeLast(9) }
