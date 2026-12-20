package ru.sresh.gameofincidents

import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.text.format.DateFormat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.google.zxing.*
import com.google.zxing.common.HybridBinarizer
import kotlinx.coroutines.*
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject

@Composable
fun QrImport(choose: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var error by remember { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    context.contentResolver.openInputStream(uri).use { BitmapFactory.decodeStream(it, null, options) }
                    options.inJustDecodeBounds = false
                    options.inSampleSize = (maxOf(options.outWidth, options.outHeight) / 960).coerceAtLeast(1)
                    val bitmap = context.contentResolver.openInputStream(uri).use { BitmapFactory.decodeStream(it, null, options) }!!
                    val pixels = IntArray(bitmap.width * bitmap.height)
                    bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
                    val source = RGBLuminanceSource(bitmap.width, bitmap.height, pixels)
                    origin(MultiFormatReader().decode(BinaryBitmap(HybridBinarizer(source))).text)
                }.getOrNull()
            }
            error = result == null
            result?.let(choose)
        }
    }
    TextButton(onClick = { picker.launch("image/*") }) { Text(tr("Выбрать QR-код из фото", "Choose a QR image")) }
    if (error) Text(tr("В QR-коде нужен адрес HTTPS", "QR must contain an HTTPS origin"))
}

const val PROJECT = "fadeinflames/game-of-incidents-android"

@Composable
internal fun Appearance(selected: String, onChange: (String) -> Unit) {
    val modes = listOf("system" to tr("Система", "System"), "light" to tr("Светлая", "Light"),
        "dark" to tr("Тёмная", "Dark"), "AMOLED" to "AMOLED")
    Column {
        Label(tr("Тема", "Appearance"))
        modes.chunked(2).forEach { pair ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                pair.forEach { (key, title) ->
                    FilterChip(selected == key, { onChange(key) }, { Text(title) },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        leadingIcon = if (selected == key) ({ Text("✓") }) else null)
                }
            }
        }
    }
}

@Composable
fun Settings(vm: Journal, s: Screen) = Sheet {
    val scope = rememberCoroutineScope()
    val ctx = LocalContext.current
    val prefs = vm.prefs
    Heading(s.user)
    Label(s.server)
    Appearance(s.theme, vm::theme)
    var alerts by remember { mutableStateOf(prefs.getBoolean("attemptAlerts", false)) }
    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        alerts = granted
        prefs.edit().putBoolean("attemptAlerts", granted).apply()
    }
    Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
        Text(tr("Локальные уведомления о готовности стенда и скором завершении", "Local ready and ending-soon alerts"), Modifier.weight(1f))
        Switch(checked = alerts, onCheckedChange = { enabled ->
            if (enabled && android.os.Build.VERSION.SDK_INT >= 33 && androidx.core.content.ContextCompat.checkSelfPermission(ctx, android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED)
                notificationPermission.launch(android.Manifest.permission.POST_NOTIFICATIONS)
            else { alerts = enabled; prefs.edit().putBoolean("attemptAlerts", enabled).apply() }
        })
    }
    Action(tr("Сменить сервер", "Switch server"), !s.busy) { vm.servers() }
    OutlinedButton(onClick = vm::logout, enabled = !s.busy) { Text(tr("Выйти", "Sign out")) }
    Heading(tr("Обновления", "Updates"))
    Label("v" + BuildConfig.VERSION_NAME + " · " + BuildConfig.VERSION_CODE)
    var mode by remember { mutableStateOf(prefs.getString("mode", "manual")) }
    var available by remember { mutableStateOf(prefs.getString("release", "").orEmpty()) }
    var checked by remember { mutableLongStateOf(prefs.getLong("checked", 0)) }
    var notes by remember { mutableStateOf(prefs.getString("notes", "").orEmpty()) }
    var loading by remember { mutableStateOf(false) }
    var failure by remember { mutableStateOf(false) }
    listOf("github" to "GitHub Releases", "manager" to "Obtainium / F-Droid",
        "manual" to tr("Вручную", "Manual"), "off" to tr("Отключено", "Off")).forEach { (key, title) ->
        FilterChip(key == mode, { mode = key; prefs.edit().putString("mode", key).apply() }, { Text(title) })
    }
    if (mode == "github" || mode == "manual") {
        Text(tr("Стабильный канал. Запрос к GitHub только по нажатию.", "Stable channel. GitHub is contacted only on demand."))
        if (checked > 0) Text(DateFormat.format("yyyy-MM-dd HH:mm", checked).toString())
        Action(tr("Проверить обновления", "Check for updates"), !loading) {
            scope.launch {
                loading = true
                failure = false
                try {
                    val result = withContext(Dispatchers.IO) {
                        val req = Request.Builder().url("https://api.github.com/repos/$PROJECT/releases/latest")
                        prefs.getString("etag", null)?.let { req.header("If-None-Match", it) }
                        OkHttpClient.Builder().followRedirects(false).build().newCall(req.build()).execute().use {
                            if (it.code == 304) null else {
                                check(it.isSuccessful)
                                val body = JSONObject(it.body!!.string())
                                val tag = body.getString("tag_name")
                                require(tag.matches(Regex("v[0-9]+[.][0-9]+[.][0-9]+")))
                                Triple(tag, body.str("body").take(5000), it.header("ETag"))
                            }
                        }
                    }
                    checked = System.currentTimeMillis()
                    if (result != null) {
                        available = result.first
                        notes = result.second
                        prefs.edit().putString("etag", result.third).putString("release", available).putString("notes", notes).apply()
                    }
                    prefs.edit().putLong("checked", checked).apply()
                } catch (_: Exception) { failure = true }
                finally { loading = false }
            }
        }
        if (failure) Text(tr("Релиз недоступен. Повторите позже.", "Release unavailable. Try again later."))
        if (available.isNotBlank()) {
            Label(tr("Последний релиз ", "Latest release ") + available)
            Text(notes)
            TextButton(onClick = {
                ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/$PROJECT/releases/tag/$available")))
            }) { Text(tr("Открыть в браузере", "Open in browser")) }
        }
    }
}
