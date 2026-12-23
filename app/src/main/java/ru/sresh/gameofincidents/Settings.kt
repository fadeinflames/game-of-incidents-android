package ru.sresh.gameofincidents

import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.text.format.DateFormat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.Alignment
import androidx.compose.runtime.saveable.rememberSaveable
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
    Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(tr("Тема", "Appearance"), style = MaterialTheme.typography.titleMedium)
        modes.chunked(2).forEach { pair ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                pair.forEach { (key, title) ->
                    val chosen = selected == key
                    val colors = MaterialTheme.colorScheme
                    Surface(Modifier.weight(1f).selectable(chosen, role = Role.RadioButton) { onChange(key) },
                        shape = ControlShape, color = if (chosen) colors.primaryContainer else colors.surfaceContainerLow,
                        border = BorderStroke(1.dp, if (chosen) colors.primary else colors.outlineVariant)) {
                        Row(Modifier.heightIn(min = 50.dp).padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Text(title, Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
                            if (chosen) Glyph(Mark.Check, 18.dp, colors.primary)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun Settings(vm: Journal, s: Screen) = Sheet {
    val ctx = LocalContext.current
    val prefs = vm.prefs
    Text(tr("Профиль", "Profile"), style = MaterialTheme.typography.headlineMedium)
    Surface(shape = PanelShape, color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            IconTile(Mark.Profile)
            Column(Modifier.weight(1f)) {
                Text(s.user, style = MaterialTheme.typography.titleLarge)
                Subtle(s.server)
            }
        }
    }
    Appearance(s.theme, vm::theme)
    var alerts by remember { mutableStateOf(prefs.getBoolean("attemptAlerts", false)) }
    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        alerts = granted
        prefs.edit().putBoolean("attemptAlerts", granted).apply()
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f)) {
            Text(tr("Уведомления", "Notifications"), style = MaterialTheme.typography.titleMedium)
            Subtle(tr("Когда стенд готов и за 5 минут до конца", "When ready and 5 min before the end"))
        }
        Switch(checked = alerts, onCheckedChange = { enabled ->
            if (enabled && android.os.Build.VERSION.SDK_INT >= 33 && androidx.core.content.ContextCompat.checkSelfPermission(ctx, android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED)
                notificationPermission.launch(android.Manifest.permission.POST_NOTIFICATIONS)
            else { alerts = enabled; prefs.edit().putBoolean("attemptAlerts", enabled).apply() }
        })
    }
    HorizontalDivider()
    var expanded by rememberSaveable { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().clickable { expanded = !expanded }.heightIn(min = 56.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(tr("Обновления", "Updates"), style = MaterialTheme.typography.titleMedium)
            Subtle("v" + BuildConfig.VERSION_NAME + " · " + BuildConfig.VERSION_CODE)
        }
        Glyph(if (expanded) Mark.Down else Mark.Right)
    }
    if (expanded) UpdateSettings(vm)
    HorizontalDivider()
    OutlinedButton(onClick = vm::servers, enabled = !s.busy, shape = ControlShape,
        modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp)) { Text(tr("Сменить сервер", "Switch server")) }
    TextButton(onClick = vm::logout, enabled = !s.busy, modifier = Modifier.fillMaxWidth()) {
        Text(tr("Выйти", "Sign out"), color = MaterialTheme.colorScheme.error)
    }
}

@Composable
private fun UpdateSettings(vm: Journal) {
    val scope = rememberCoroutineScope()
    val prefs = vm.prefs
    val ctx = LocalContext.current
    var mode by remember { mutableStateOf(prefs.getString("mode", "manual")) }
    var available by remember { mutableStateOf(prefs.getString("release", "").orEmpty()) }
    var checked by remember { mutableLongStateOf(prefs.getLong("checked", 0)) }
    var notes by remember { mutableStateOf(prefs.getString("notes", "").orEmpty()) }
    var loading by remember { mutableStateOf(false) }
    var failure by remember { mutableStateOf(false) }
    Column(Modifier.selectableGroup()) {
        listOf("github" to "GitHub Releases", "manager" to "Obtainium / F-Droid",
            "manual" to tr("Вручную", "Manual"), "off" to tr("Отключено", "Off")).forEach { (key, title) ->
            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).selectable(key == mode, role = Role.RadioButton) {
                mode = key
                prefs.edit().putString("mode", key).apply()
            }, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                RadioButton(key == mode, onClick = null)
                Text(title)
            }
        }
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
                } catch (e: CancellationException) { throw e }
                catch (_: Exception) { failure = true }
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
