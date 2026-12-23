package ru.sresh.gameofincidents

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.*
import androidx.compose.ui.unit.*

@Composable
internal fun SignIn(vm: Journal, s: Screen) {
    var url by rememberSaveable { mutableStateOf(s.server.ifEmpty { OFFICIAL }) }
    var edit by rememberSaveable { mutableStateOf(url != OFFICIAL) }
    val start = s.page == Page.SERVER
    val focus = LocalFocusManager.current
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 480.dp).fillMaxHeight().verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 16.dp), verticalArrangement = Arrangement.Center) {
            if (start) {
                ServerIllustration()
                Spacer(Modifier.height(26.dp))
            }
            Text("Game of Incidents", style = if (start) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(8.dp))
            if (start) {
                Subtle(tr("Расследуйте сбои и восстанавливайте сервисы в Linux и Kubernetes.",
                    "Investigate incidents and restore services in Linux and Kubernetes."))
                Spacer(Modifier.height(28.dp))
                if (edit) {
                    OutlinedTextField(url, { url = it }, Modifier.fillMaxWidth(), singleLine = true, shape = ControlShape,
                        label = { Text(tr("Адрес сервера", "Server address")) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
                        trailingIcon = { if (url.isNotEmpty()) Tool(Mark.Close, tr("Очистить", "Clear")) { url = "" } })
                    QrImport { url = it }
                    val saved = vm.prefs.getStringSet("servers", emptySet()).orEmpty() - OFFICIAL
                    saved.sorted().forEach { server ->
                        TextButton(onClick = { url = server }) { Text(server) }
                    }
                } else {
                    Surface(onClick = { edit = true }, enabled = !s.busy, shape = ControlShape,
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Glyph(Mark.Server, tint = MaterialTheme.colorScheme.primary)
                            Column(Modifier.weight(1f)) {
                                Subtle(tr("Официальный сервер", "Official server"))
                                Text(OFFICIAL.removePrefix("https://"), style = MaterialTheme.typography.titleMedium)
                            }
                            Glyph(Mark.Right, 18.dp, MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
                Action(if (s.busy) tr("Подключение…", "Connecting…") else tr("Подключиться", "Connect"),
                    !s.busy && url.isNotBlank()) { focus.clearFocus(); vm.choose(url) }
                TextButton(onClick = { edit = !edit; url = OFFICIAL; vm.dismiss() },
                    enabled = !s.busy, modifier = Modifier.fillMaxWidth()) {
                    Text(if (edit) tr("Официальный сервер", "Use official server") else tr("Другой сервер или QR-код", "Other server or QR code"))
                }
                if (s.error.isNotBlank()) vm.offlineBrief()?.let {
                    Label(tr("Последнее задание · офлайн", "Last brief · offline"))
                    Heading(it.str("title"))
                    Materials(it)
                }
            } else {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Glyph(Mark.Lock, 16.dp, MaterialTheme.colorScheme.primary)
                    Subtle(s.server)
                }
                Spacer(Modifier.height(32.dp))
                Credentials(s.busy, vm::login)
            }
        }
    }
}

@Composable
private fun Credentials(busy: Boolean, login: (String, String, Boolean) -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var visible by remember { mutableStateOf(false) }
    var register by rememberSaveable { mutableStateOf(false) }
    val focus = LocalFocusManager.current
    val enabled = name.isNotBlank() && password.isNotBlank() && !busy
    fun submit() {
        if (!enabled) return
        focus.clearFocus()
        login(name, password, register)
        password = ""
        visible = false
    }
    Heading(if (register) tr("Новый аккаунт", "New account") else tr("Вход", "Sign in to your account"))
    Spacer(Modifier.height(18.dp))
    OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(), singleLine = true, shape = ControlShape,
        label = { Text(tr("Логин", "Username")) }, leadingIcon = { Glyph(Mark.Profile, 20.dp) },
        keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Next))
    Spacer(Modifier.height(12.dp))
    OutlinedTextField(password, { password = it }, Modifier.fillMaxWidth(), singleLine = true, shape = ControlShape,
        label = { Text(tr("Пароль", "Password")) }, leadingIcon = { Glyph(Mark.Lock, 20.dp) },
        trailingIcon = {
            Tool(if (visible) Mark.Hidden else Mark.Eye,
                if (visible) tr("Скрыть пароль", "Hide password") else tr("Показать пароль", "Show password")) { visible = !visible }
        }, visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { submit() }))
    Spacer(Modifier.height(22.dp))
    Action(if (register) tr("Создать аккаунт", "Create account") else tr("Войти", "Sign in"), enabled, ::submit)
    TextButton(onClick = { register = !register; visible = false }, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
        Text(if (register) tr("Уже есть аккаунт", "Already registered") else tr("Регистрация", "Register"))
    }
}

// Scalable diagram of a failing node, drawn in a 320 x 196 viewport.
@Composable
private fun ServerIllustration() {
    Canvas(Modifier.fillMaxWidth().aspectRatio(320f / 196f)
        .background(Brush.linearGradient(listOf(Color(0xFF10202B), Color(0xFF133942))), PanelShape)) {
        scale(size.width / 320f, pivot = Offset.Zero) {
            for (x in 16..304 step 12) for (y in 14..182 step 12)
                drawCircle(Mint.copy(alpha = 0.18f), 0.8f, Offset(x.toFloat(), y.toFloat()))
            fun line(x: Int, y: Int, x2: Int, y2: Int, color: Color = Mint, width: Float = 1.6f) {
                drawLine(color, Offset(x.toFloat(), y.toFloat()), Offset(x2.toFloat(), y2.toFloat()), width, StrokeCap.Round)
            }
            fun face(color: Color, vararg points: Int) {
                val path = Path().apply {
                    moveTo(points[0].toFloat(), points[1].toFloat())
                    for (i in 2 until points.size step 2) lineTo(points[i].toFloat(), points[i + 1].toFloat())
                    close()
                }
                drawPath(path, color)
                drawPath(path, Ink, style = Stroke(1.6f, join = StrokeJoin.Round))
            }
            val trace = Color(0xFF409B90)
            line(31, 129, 72, 108, trace); line(72, 108, 121, 133, trace)
            line(59, 53, 78, 63, trace); line(78, 63, 78, 83, trace); line(78, 83, 106, 97, trace)
            line(189, 142, 223, 159, trace); line(223, 159, 282, 129, trace)
            line(219, 108, 255, 90, trace); line(255, 90, 284, 90, trace)
            for (point in listOf(Offset(31f,129f), Offset(59f,53f), Offset(282f,129f), Offset(284f,90f))) {
                drawCircle(Mint.copy(alpha = 0.12f), 9f, point)
                drawCircle(Mint, 3f, point)
            }
            drawOval(Color.Black.copy(alpha = 0.18f), Offset(85f, 119f), androidx.compose.ui.geometry.Size(142f, 44f))
            for (y in listOf(114, 88, 62)) {
                face(Color(0xFF265968), 91,y, 152,y+31, 152,y+52, 91,y+21)
                face(Color(0xFF18404E), 152,y+31, 213,y, 213,y+21, 152,y+52)
                face(if (y == 62) Mint else Color(0xFF57A99D), 91,y, 152,y-31, 213,y, 152,y+31)
                line(100,y+12,119,y+22, Mint, 3f)
                for (i in 0..3) line(177+i*7,y+26-i*35/10,177+i*7,y+32-i*35/10, Color(0xFF509090), 2f)
                drawCircle(if (y == 62) Amber else Mint, 2.6f, Offset(141f, y+36f))
            }
            line(132,54,143,60, Ink, 3f); line(143,60,132,66, Ink, 3f); line(149,69,166,69, Ink, 3f)
            drawCircle(Amber.copy(alpha = 0.11f), 34f, Offset(222f, 54f))
            drawCircle(Amber, 24f, Offset(222f, 54f))
            line(222,42,222,56, Ink, 5f)
            drawCircle(Ink, 2.8f, Offset(222f, 65f))
        }
    }
}
