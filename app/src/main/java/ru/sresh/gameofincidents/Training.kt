package ru.sresh.gameofincidents

import android.annotation.SuppressLint
import android.net.Uri
import android.webkit.*
import androidx.webkit.ProfileStore
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

@Composable
fun Training(vm: Journal, s: Screen) {
    val session = s.attempt!!
    val id = session.getString("id")
    val info = s.materials!!
    val item = info.getJSONObject("materials")
    val status = session.str("status")
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle, id) { lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) { vm.watch() } }
    var panel by rememberSaveable(id) { mutableStateOf("TTY") }
    var confirmation by remember { mutableStateOf<JSONObject?>(null) }
    var stopping by remember { mutableStateOf(false) }
    var focusMode by rememberSaveable(id) { mutableStateOf(false) }
    var showCheckDetails by remember(id) { mutableStateOf(false) }
    val result = session.optJSONObject("result")
    val done = status in finished
    val ready = status == "RUNNING" || status == "CHECKING"
    val grafana = info.str("grafanaPath") == "/grafana/$id/"
    if (!ready) {
        Sheet {
            Tool(Mark.Back, tr("Назад", "Back"), !s.busy, vm::back)
            Heading(item.str("title"))
            Label(listOf(statusText(status), if (done) "" else session.str("startupPhase"))
                .filter { it.isNotBlank() }.joinToString(" · "))
            session.str("lastError").takeIf { it.isNotBlank() }?.let { Text(it) }
            if (!done) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
                if (session.has("queuePosition")) Text(tr("Очередь ", "Queue ") + session.str("queuePosition"))
                OutlinedButton(onClick = { stopping = true }) { Text(tr("Остановить", "Stop")) }
            } else {
                Label(tr("Оценка ", "Score ") + session.str("score").ifBlank { "—" } + " · " + tr("Подсказки ", "Hints ") + (session.optJSONArray("hintsUsed")?.length() ?: 0))
                Text(listOf(session.str("readyAt").ifBlank { session.str("createdAt") }, session.str("finishedAt")).joinToString(" → ") { it.take(19).replace('T', ' ') } + " UTC")
                if (info.optBoolean("legacy")) Text(tr("Материалы могут отличаться от исходной версии",
                    "Materials may differ from the original version"))
                s.checks?.let { CheckSummary(it, true) } ?: Verdict(result)
                Heading(tr("Разбор", "Debrief"))
                Reading(info.str("debrief"))
                info.list("timeline").forEach { Text(it.str("offsetSeconds") + " s · " + it.str("label")) }
                info.list("hints").filter { it.optBoolean("opened") }.forEach { Reading(it.str("text")) }
                Action(tr("Повторить", "Try again"), !s.busy) { vm.start(session.str("scenarioId")) }
            }
            Materials(item)
        }
    } else BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = maxWidth >= 820.dp && !focusMode
        var fraction by remember { mutableFloatStateOf(0.39f) }
        val widthPx = with(LocalDensity.current) { maxWidth.toPx() }
        Column {
            SessionHeader(item.str("title"), session.str("expiresAt"), s.clockBase, focusMode, panel, grafana,
                s.checks, s.busy || status == "CHECKING", vm::back, { vm.change("check") }, {
                    focusMode = !focusMode
                    if (focusMode) panel = "TTY"
                }, { panel = it }, { stopping = true })
            Row(Modifier.weight(1f)) {
                if (wide) {
                    Box(Modifier.fillMaxWidth(fraction)) {
                        TrainingPanel(if (panel == "TTY") "brief" else panel, info, item, result, vm.api, id, s,
                            showCheckDetails, { showCheckDetails = !showCheckDetails }) { confirmation = it }
                    }
                    Box(Modifier.width(14.dp).fillMaxHeight().background(MaterialTheme.colorScheme.surfaceContainerHighest)
                        .draggable(rememberDraggableState { fraction = (fraction + it / widthPx).coerceIn(0.25f, 0.65f) },
                            Orientation.Horizontal))
                }
                Box(Modifier.weight(1f)) {
                    val visible = wide || panel == "TTY"
                    Console(vm.api, id, visible, Modifier.fillMaxSize())
                    if (!visible) Surface(Modifier.fillMaxSize()) {
                        TrainingPanel(panel, info, item, result, vm.api, id, s,
                            showCheckDetails, { showCheckDetails = !showCheckDetails }) { confirmation = it }
                    }
                }
            }
        }
    }
    if (stopping || confirmation != null) AlertDialog(
        onDismissRequest = { stopping = false; confirmation = null },
        title = { Text(if (stopping) tr("Завершить тренировку?", "End training?")
            else tr("Открыть подсказку?", "Open hint?")) },
        text = { Text(if (stopping) tr("Стенд будет удалён.", "The lab will be destroyed.")
            else tr("Подсказка №", "Hint #") + confirmation?.str("level") + tr(" · штраф ", " · penalty ") + confirmation?.str("penalty")) },
        confirmButton = { TextButton(enabled = !s.busy, onClick = {
            if (stopping) vm.change("end") else vm.change("hint", confirmation!!.getInt("level"))
            stopping = false
            confirmation = null
        }) { Text(tr("Подтвердить", "Confirm")) } },
        dismissButton = { TextButton(onClick = { stopping = false; confirmation = null }) { Text(tr("Отмена", "Cancel")) } })
}

@Composable
internal fun SessionHeader(title: String, expiresAt: String, clockBase: Long, focused: Boolean, panel: String,
                           grafana: Boolean, checks: CheckSnapshot?, checking: Boolean, back: () -> Unit,
                           check: () -> Unit, toggleFocus: () -> Unit, select: (String) -> Unit, stop: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Tool(Mark.Back, tr("Назад", "Back"), onClick = back)
        Column(Modifier.weight(1f).padding(vertical = 4.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (expiresAt.isNotBlank()) Row(verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Glyph(Mark.Clock, 14.dp, MaterialTheme.colorScheme.onSurfaceVariant, tr("Осталось", "Remaining"))
                Clock(expiresAt, clockBase)
            }
        }
        Button(onClick = check, enabled = !checking, shape = ControlShape,
            contentPadding = PaddingValues(horizontal = 12.dp), modifier = Modifier.padding(start = 8.dp)) {
            if (checking) CircularProgressIndicator(Modifier.size(20.dp).semantics {
                contentDescription = tr("Проверяем решение", "Checking solution")
            }, strokeWidth = 2.dp)
            else Text(tr("Проверить", "Check"))
        }
        Tool(if (focused) Mark.ExitFocus else Mark.Focus,
            if (focused) tr("Обычный вид", "Full view") else tr("Только терминал", "Focus terminal"), onClick = toggleFocus)
    }
    if (!focused) {
        val result = tr("Итог", "Result") + when {
            checks == null -> ""
            checks.passed == null -> " !"
            else -> " ${checks.criteria.count { it.ok }}/${checks.criteria.size}"
        }
        val sections = listOf("TTY" to "TTY", "brief" to tr("Задание", "Brief"),
            "tips" to tr("Подсказки", "Hints"), "result" to result) +
            if (grafana) listOf("graphs" to "Grafana") else emptyList()
        Row(verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f).horizontalScroll(rememberScrollState()).selectableGroup()) {
                sections.forEach { (key, label) ->
                    val selected = panel == key
                    Box(Modifier.selectable(selected, role = Role.Tab) { select(key) }.heightIn(min = 48.dp)
                        .widthIn(min = 48.dp), contentAlignment = Alignment.Center) {
                        Text(label, Modifier.padding(horizontal = 10.dp), style = MaterialTheme.typography.labelLarge,
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                        if (selected) Box(Modifier.align(Alignment.BottomCenter).height(3.dp).width(28.dp)
                            .background(MaterialTheme.colorScheme.primary, ControlShape))
                    }
                }
            }
            IconButton(onClick = stop) {
                Glyph(Mark.Stop, 19.dp, MaterialTheme.colorScheme.error, tr("Остановить тренировку", "Stop training"))
            }
        }
        HorizontalDivider()
    }
}

@Composable
internal fun CheckSummary(check: CheckSnapshot, expanded: Boolean, onToggle: (() -> Unit)? = null) {
    Text(checkSummary(check))
    if (check.passed == null) return
    if (!check.passed && onToggle != null) TextButton(onClick = onToggle) { Text(if (expanded) tr("Скрыть", "Hide") else tr("Подробнее", "Details")) }
    if (expanded || check.passed) Column(Modifier.fillMaxWidth()) {
        check.criteria.forEach { row ->
            val marker = when (row.change) {
                CheckChange.FIXED -> tr("Исправлено", "Fixed")
                CheckChange.REGRESSED -> tr("Снова не проходит", "Regressed")
                CheckChange.SAME -> if (row.ok) tr("Выполняется", "Passing") else tr("Не выполнено", "Not passing")
            }
            Text(marker + " · " + row.message, color = if (row.ok) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.error)
        }
    }
}

private fun checkSummary(check: CheckSnapshot) = when {
    check.passed == null -> check.error?.takeIf(String::isNotBlank)?.let { tr("Ошибка: ", "Error: ") + it }
        ?: tr("Проверка не завершилась", "Check failed")
    check.compared && check.fixed + check.regressed == 0 -> "${check.criteria.count { it.ok }}/${check.criteria.size}" + tr(" · без изменений", " · unchanged")
    check.compared -> "${check.criteria.count { it.ok }} " + tr("из", "of") + " ${check.criteria.size} · " +
        tr("исправлено", "fixed") + " ${check.fixed} · " + tr("снова не проходит", "regressed") + " ${check.regressed}"
    else -> "${check.criteria.count { it.ok }} " + tr("из", "of") + " ${check.criteria.size}"
}

@Composable
private fun Verdict(result: JSONObject?) {
    if (result == null) Text(tr("Проверки ещё не было", "No checks yet"))
    else {
        result.str("error").takeIf { it.isNotBlank() }?.let { Text(it) }
        result.list("criteria").forEach { Text((if (it.optBoolean("ok")) "✓ " else "× ") + it.str("message")) }
    }
}

@Composable
private fun TrainingPanel(panel: String, info: JSONObject, item: JSONObject, result: JSONObject?,
                          api: Platform, id: String, s: Screen, checkDetails: Boolean,
                          toggleCheckDetails: () -> Unit, hint: (JSONObject) -> Unit) {
    if (panel == "graphs") Graphs(api, id, s.accountId)
    else Sheet {
        when (panel) {
            "result" -> s.checks?.let { CheckSummary(it, checkDetails, toggleCheckDetails) } ?: Verdict(result)
            "tips" -> {
                val hints = info.list("hints")
                hints.filter { it.optBoolean("opened") }.forEach { Reading(it.str("text")) }
                hints.firstOrNull { !it.optBoolean("opened") }?.let {
                    Action(tr("Подсказка ", "Hint ") + it.str("level") + " · −" + it.str("penalty"), !s.busy) { hint(it) }
                }
                if (hints.isEmpty()) Text(tr("Подсказок нет", "No hints"))
            }
            else -> {
                Heading(item.str("title"))
                s.attempt!!.str("readyAt").takeIf { it.isNotBlank() }?.let { readyAt ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Label(tr("Прошло", "Elapsed"))
                        Clock(readyAt, s.clockBase, true)
                    }
                }
                Materials(item)
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun Graphs(api: Platform, id: String, accountId: String) {
    val target = api.server + "/grafana/" + segment(id) + "/"
    val dashboard = target + "d/incident/incident?from=now-2h&to=now"
    if (!WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE)) {
        Text(tr("Обновите Android System WebView для изоляции Grafana", "Update Android System WebView for isolated Grafana profiles"))
        return
    }
    val profileName = remember(api.server, accountId) {
        "graphs-" + java.util.UUID.nameUUIDFromBytes((api.server + "|" + accountId).toByteArray())
    }
    val profile = remember(profileName) { ProfileStore.getInstance().getOrCreateProfile(profileName) }
    val jar = profile.cookieManager
    var authorized by remember { mutableStateOf(false) }
    var alive by remember { mutableStateOf(true) }
    LaunchedEffect(target) {
        val value = withContext(Dispatchers.IO) { api.vault.read() } ?: return@LaunchedEffect
        jar.setCookie(target, "$value; Secure; HttpOnly; SameSite=Strict; Path=/grafana/$id/") { if (alive) authorized = it }
    }
    DisposableEffect(target) { onDispose {
        alive = false
        jar.setCookie(target, "wom_session=; Max-Age=0; Path=/grafana/$id/; Secure; HttpOnly")
        profile.webStorage.deleteAllData()
    } }
    if (authorized) AndroidView(factory = { context ->
        WebView(context).apply {
            WebViewCompat.setProfile(this, profileName)
            settings.apply {
                javaScriptEnabled = true
                allowFileAccess = false
                allowContentAccess = false
                cacheMode = WebSettings.LOAD_NO_CACHE
                mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                domStorageEnabled = true
            }
            jar.setAcceptThirdPartyCookies(this, false)
            webViewClient = object : WebViewClient() {
                fun allowed(url: Uri) = url.toString().startsWith(target) && url.pathSegments.none { it == ".." }
                override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest) = !allowed(request.url)
                override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? =
                    if (allowed(request.url)) null else WebResourceResponse("text/plain", "utf-8", null)
            }
            loadUrl(dashboard)
        }
    }, modifier = Modifier.fillMaxSize(), onRelease = { it.stopLoading(); it.destroy() })
}
