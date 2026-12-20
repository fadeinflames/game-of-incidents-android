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
    var panel by remember(id) { mutableStateOf("TTY") }
    var confirmation by remember { mutableStateOf<JSONObject?>(null) }
    var stopping by remember { mutableStateOf(false) }
    var workMode by remember(id) { mutableStateOf(true) }
    var showCheckDetails by remember(id) { mutableStateOf(false) }
    val result = session.optJSONObject("result")
    val done = status in finished
    val ready = status == "RUNNING" || status == "CHECKING"
    val grafana = info.str("grafanaPath") == "/grafana/$id/"
    if (!ready) {
        Sheet {
            TextButton(onClick = vm::back) { Text("‹ " + tr("Назад", "Back")) }
            Heading(item.str("title"))
            Label(when (status) {
                "FINISHED" -> tr("Решено", "Solved")
                "KILLED" -> tr("Остановлено", "Stopped")
                "FAILED" -> tr("Сбой запуска", "Startup failed")
                "EXPIRED" -> tr("Время истекло", "Expired")
                else -> listOf(status, session.str("startupPhase")).filter { it.isNotBlank() }.joinToString(" · ")
            })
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
        val wide = maxWidth >= 820.dp
        var fraction by remember { mutableFloatStateOf(0.39f) }
        val widthPx = with(LocalDensity.current) { maxWidth.toPx() }
        Column {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                if (!workMode) TextButton(onClick = vm::back, contentPadding = PaddingValues(2.dp)) { Text("‹ GOI") }
                Text(item.str("title"), maxLines = 1, modifier = Modifier.weight(1f))
                Clock(session.str("expiresAt"), s.clockBase)
                TextButton(onClick = { vm.change("check") }, enabled = status == "RUNNING" && !s.busy) {
                    Text(if (s.busy || status == "CHECKING") "…" else tr("Проверить", "Check"))
                }
                TextButton(onClick = {
                    workMode = !workMode
                    if (workMode) panel = "TTY"
                }, contentPadding = PaddingValues(2.dp)) {
                    Text(if (workMode) tr("Обычный вид", "Full view") else tr("К терминалу", "Terminal"))
                }
            }
            Row(Modifier.horizontalScroll(rememberScrollState())) {
                if (workMode) {
                    TextButton(onClick = { panel = "TTY" }) { Text("TTY") }
                    TextButton(onClick = { panel = "brief" }) { Text(tr("Задание", "Brief")) }
                    TextButton(onClick = { panel = "tips" }) { Text(tr("Подсказки", "Hints")) }
                    TextButton(onClick = { panel = "result" }) {
                        Text(s.checks?.let(::checkSummary) ?: tr("Итог", "Result"), maxLines = 1)
                    }
                    if (grafana) TextButton(onClick = { panel = "graphs" }) { Text("Grafana") }
                } else {
                listOf("TTY" to "TTY", "brief" to tr("Задание", "Brief"), "tips" to tr("Подсказки", "Hints"),
                    "result" to (s.checks?.let { check ->
                        checkSummary(check)
                    } ?: tr("Итог", "Result"))
                ).forEach { (key, title) ->
                    TextButton(onClick = { panel = key }, contentPadding = PaddingValues(5.dp)) {
                        Text(if (panel == key) "• $title" else title)
                    }
                }
                if (grafana) TextButton(onClick = { panel = "graphs" }) { Text("Grafana") }
                }
                TextButton(onClick = { stopping = true }) { Text(tr("Стоп", "Stop")) }
            }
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
                Label(tr("Прошло", "Elapsed"))
                Clock(s.attempt!!.str("readyAt"), s.clockBase, true)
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
