package ru.sresh.gameofincidents

import android.annotation.SuppressLint
import android.content.Context
import android.webkit.*
import android.view.inputmethod.InputMethodManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.background
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Alignment
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import kotlinx.coroutines.CoroutineScope
import org.json.JSONObject

fun modifiedKey(data: String, ctrl: Boolean, alt: Boolean): String {
    val key = if (ctrl && data.length == 1 && data.uppercase()[0] in '@'..'_')
        (data.uppercase()[0].code - 64).toChar().toString() else data
    return (if (alt) "\u001b" else "") + key
}

/** Keep printable text and explicit line structure; never replay terminal control bytes from a log. */
private val terminalControl = Regex("""(?:\x1B\[|\x9B)[0-?]*[ -/]*[@-~]|\x1B\][^\x07\x1B]*(?:\x07|\x1B\\)?|[\x00-\x08\x0B\x0C\x0E-\x1F\x7F-\x9F\u202A-\u202E\u2066-\u2069]""")
fun safeTerminalText(value: String) = terminalControl.replace(value, "")

fun moveDraftCursor(value: TextFieldValue, direction: Int, byWord: Boolean): TextFieldValue {
    val text = value.text
    var cursor = value.selection.end.coerceIn(0, text.length)
    if (!byWord) cursor = (cursor + if (direction >= 0) 1 else -1).coerceIn(0, text.length)
    else if (direction > 0) {
        while (cursor < text.length && !text[cursor].isWhitespace()) cursor++
        while (cursor < text.length && text[cursor].isWhitespace()) cursor++
    } else {
        while (cursor > 0 && text[cursor - 1].isWhitespace()) cursor--
        while (cursor > 0 && !text[cursor - 1].isWhitespace()) cursor--
    }
    return value.copy(selection = TextRange(cursor))
}

data class Observation(val tab: Int, val fragment: String, val hypothesis: String)
fun canAddObservation(count: Int, fragment: String, hypothesis: String) =
    count < 3 && fragment.isNotBlank() && fragment.length <= 320 && hypothesis.length <= 180
fun updateKeySet(current: Set<String>, key: String, enabled: Boolean) = if (enabled) current + key else current - key
fun undoDraft(current: TextFieldValue, previous: TextFieldValue?): Pair<TextFieldValue, TextFieldValue?> =
    if (previous == null) current to null else previous to null

@SuppressLint("SetJavaScriptEnabled", "ViewConstructor")
class Shell(context: Context, api: Platform, id: String, scope: CoroutineScope, val tty: Int) : WebView(context) {
    var connection by mutableStateOf("")
    var ctrl by mutableStateOf(false)
    var alt by mutableStateOf(false)
    var preview by mutableStateOf<String?>(null)
    var previewConnection by mutableIntStateOf(-1)
    var draft by mutableStateOf(TextFieldValue(""))
    var draftUndo by mutableStateOf<TextFieldValue?>(null)
    var draftOpen by mutableStateOf(false)
    var newOutput by mutableStateOf(false)
    var searchMatch by mutableStateOf<Boolean?>(null)
    var searchText by mutableStateOf("")
    var observationOpen by mutableStateOf(false)
    var observationFragment by mutableStateOf("")
    var observationHypothesis by mutableStateOf("")
    fun selectedOutput(selection: String): String {
        // Changing the IME height can clear xterm's visual selection after Find.
        val matched = if (searchMatch == true) searchText else ""
        return safeTerminalText(selection.ifEmpty { matched })
    }
    private var disposed = false
    val link = Link(api, id, scope, { evaluateJavascript("writeFrame('$it')", null) }, {
        preview = null
        connection = it
    })
    fun review(value: String) {
        ctrl = false
        alt = false
        previewConnection = link.generation
        preview = value
    }

    override fun onCreateInputConnection(info: android.view.inputmethod.EditorInfo): android.view.inputmethod.InputConnection? {
        val connection = super.onCreateInputConnection(info)
        info.inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS or
            android.text.InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
        info.imeOptions = info.imeOptions or android.view.inputmethod.EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING or
            android.view.inputmethod.EditorInfo.IME_FLAG_NO_EXTRACT_UI
        return connection
    }

    fun press(data: String) {
        link.input(modifiedKey(data, ctrl, alt))
        ctrl = false
        alt = false
    }

    private inner class Bridge {
        @JavascriptInterface fun ready() { post {
            if (!disposed) {
                val reader = context.getSystemService(android.view.accessibility.AccessibilityManager::class.java).isTouchExplorationEnabled
                evaluateJavascript("term.options.screenReaderMode=$reader;setFont(" + (tag as? Int ?: 14) + ")", null)
                link.connect()
            }
        } }
        @JavascriptInterface fun keyboard() { post {
            if (!disposed && isShown) {
                requestFocus()
                context.getSystemService(InputMethodManager::class.java).showSoftInput(this@Shell, 0)
            }
        } }
        @JavascriptInterface fun resize(cols: Int, rows: Int) { post { if (!disposed) link.resize(cols, rows) } }
        @JavascriptInterface fun input(text: String) {
            val epoch = link.generation
            post { if (!disposed && link.accepts(epoch)) press(text) }
        }
        @JavascriptInterface fun pasteInput(text: String, epoch: Int) {
            post { if (!disposed && link.accepts(epoch)) link.input(text) }
        }
        @JavascriptInterface fun preview(text: String) { post {
            if (!disposed) review(text)
        } }
        @JavascriptInterface fun selection(text: String) { post {
            if (!disposed) {
                draftUndo = draft
                val start = draft.selection.min
                val insert = selectedOutput(text)
                draft = TextFieldValue(draft.text.replaceRange(start, draft.selection.max, insert), TextRange(start + insert.length))
                draftOpen = true
            }
        } }
        @JavascriptInterface fun observeSelection(text: String) { post {
            if (!disposed) { observationFragment = selectedOutput(text).take(320); observationHypothesis = ""; observationOpen = true }
        } }
        @JavascriptInterface fun newOutput(value: Boolean) { post { if (!disposed) newOutput = value } }
        @JavascriptInterface fun searchResult(found: Boolean) { post { if (!disposed) searchMatch = found } }
    }

    init {
        clipToOutline = true
        outlineProvider = android.view.ViewOutlineProvider.BOUNDS
        setBackgroundColor(0xFF121516.toInt())
        settings.apply {
            javaScriptEnabled = true
            allowFileAccess = false
            allowContentAccess = false
            blockNetworkLoads = true
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            cacheMode = WebSettings.LOAD_NO_CACHE
        }
        webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest) = true
            override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse {
                val name = request.url.lastPathSegment
                val type = when (name) {
                    "index.html" -> "text/html"
                    "xterm.css" -> "text/css"
                    "xterm.js", "addon-fit.js", "shell.js" -> "text/javascript"
                    else -> null
                }
                if (type == null || request.url.toString() != "https://terminal.invalid/$name")
                    return WebResourceResponse("text/plain", "utf-8", null)
                return WebResourceResponse(type, "utf-8", context.assets.open(name!!))
            }
        }
        addJavascriptInterface(Bridge(), "Bridge")
        loadUrl("https://terminal.invalid/index.html")
    }

    fun dispose() {
        disposed = true
        link.close()
        removeJavascriptInterface("Bridge")
        destroy()
    }
}

@Composable
fun Console(api: Platform, id: String, foreground: Boolean, modifier: Modifier) {
    val context = LocalContext.current
    val keyboard = LocalSoftwareKeyboardController.current
    val scope = rememberCoroutineScope()
    val prefs = remember { context.getSharedPreferences("controls", Context.MODE_PRIVATE) }
    var symbols by remember { mutableStateOf(prefs.getBoolean("symbols", false)) }
    val candidates = listOf("/", "-", "~", ".", ":", "\"", "'", "_", "=", "<", ">", "$", "&", ";", "*", "[", "]", "{", "}", "\\", "Home", "End", "^C", "^D", "^R")
    var configuredKeys by remember {
        mutableStateOf(prefs.getStringSet("extraKeys", null)?.toSet()
            ?: setOf("Home", "End", "/", "-", "~", ".", ":", "\"", "'", "_", "=", "<", ">", "$", "&", ";", "*", "[", "]", "{", "}", "\\"))
    }
    var keySettingsOpen by remember { mutableStateOf(false) }
    val observations = remember(id) { mutableStateListOf<Observation>() }
    var font by remember { mutableIntStateOf(prefs.getInt("font", 14)) }
    var searchOpen by remember { mutableStateOf(false) }
    var tools by remember { mutableStateOf(false) }
    var hideKeys by remember { mutableStateOf(false) }
    var nextTty by remember(id) { mutableIntStateOf(2) }
    val tabs = remember(id) { mutableStateListOf(Shell(context, api, id, scope, 1)) }
    var index by remember(id) { mutableIntStateOf(0) }
    val active = tabs[index]
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { tabs.forEach { it.preview = null; it.link.pause() } }
    LifecycleEventEffect(Lifecycle.Event.ON_START) { tabs.forEach { it.link.resume() } }
    DisposableEffect(tabs) { onDispose { tabs.forEach { it.dispose() } } }
    Column(modifier) {
        Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainer),
            verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1.65f), verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.weight(1f, fill = false).horizontalScroll(rememberScrollState()).selectableGroup()) {
                    tabs.forEachIndexed { n, tab ->
                        Box(Modifier.selectable(index == n, role = Role.Tab) {
                            active.ctrl = false
                            active.alt = false
                            index = n
                        }.heightIn(min = 48.dp).widthIn(min = 48.dp), contentAlignment = Alignment.Center) {
                            Text("TTY " + tab.tty, Modifier.padding(horizontal = 5.dp),
                                color = if (index == n) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.labelLarge, fontFamily = FontFamily.Monospace)
                            if (index == n) Box(Modifier.align(Alignment.BottomCenter).height(3.dp).width(28.dp)
                                .background(MaterialTheme.colorScheme.primary, ControlShape))
                        }
                    }
                }
                if (tabs.size < 3) Tool(Mark.Plus, tr("Новая вкладка", "New terminal")) {
                    active.ctrl = false
                    active.alt = false
                    tabs.add(Shell(context, api, id, scope, nextTty++))
                    index = tabs.lastIndex
                }
            }
            val online = active.connection == tr("На связи", "Online")
            val retry = active.connection in listOf(tr("Открыт в другом окне", "Open in another window"),
                tr("Отключён", "Disconnected"), tr("Стенд недоступен", "Lab unavailable"))
            Row(Modifier.weight(1f).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(Modifier.size(7.dp).background(when {
                    online -> MaterialTheme.colorScheme.primary
                    retry -> MaterialTheme.colorScheme.error
                    else -> MaterialTheme.colorScheme.outline
                }, CircleShape))
                Text(active.connection, maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (retry) Tool(Mark.Refresh, tr("Переподключиться", "Reconnect")) { active.link.connect(true) }
            Box {
                Tool(Mark.More, tr("Инструменты терминала", "Terminal tools")) { tools = true }
                DropdownMenu(tools, { tools = false }) {
                    fun close() { tools = false }
                    DropdownMenuItem(text = { Text(tr("Найти в выводе", "Find in output")) },
                        leadingIcon = { Glyph(Mark.Search) }, onClick = {
                            close()
                            searchOpen = !searchOpen
                            active.searchMatch = null
                        })
                    DropdownMenuItem(text = { Text(tr("Черновик", "Draft")) }, onClick = { close(); active.draftOpen = true })
                    DropdownMenuItem(text = { Text(tr("Выделение → черновик", "Selection → draft")) }, onClick = {
                        close()
                        active.evaluateJavascript("Bridge.selection(term.getSelection())", null)
                    })
                    DropdownMenuItem(text = { Text(tr("Наблюдение", "Observe")) }, onClick = {
                        close()
                        active.evaluateJavascript("Bridge.observeSelection(term.getSelection())", null)
                    })
                    DropdownMenuItem(text = { Text(if (hideKeys) tr("Показать клавиши", "Show keys") else tr("Скрыть клавиши", "Hide keys")) },
                        leadingIcon = { Glyph(Mark.Keyboard) }, onClick = {
                            close()
                            hideKeys = !hideKeys
                            searchOpen = false
                            active.ctrl = false
                            active.alt = false
                        })
                    if (tabs.size > 1) DropdownMenuItem(text = { Text(tr("Закрыть TTY ", "Close TTY ") + active.tty) },
                        leadingIcon = { Glyph(Mark.Close) }, onClick = {
                            close()
                            val removed = tabs.removeAt(index)
                            index = minOf(index, tabs.lastIndex)
                            removed.dispose()
                        })
                }
            }
        }
        Box(Modifier.fillMaxWidth().weight(1f).clipToBounds()) {
            tabs.forEachIndexed { n, shell ->
                key(shell) {
                    AndroidView(factory = { shell }, modifier = Modifier.fillMaxSize()
                        .graphicsLayer {
                            clip = true
                            alpha = if (index == n && foreground) 1f else 0f
                        },
                        update = {
                            val visible = n == index && foreground
                            it.visibility = if (visible) android.view.View.VISIBLE else android.view.View.INVISIBLE
                            if (it.tag != font) {
                                it.tag = font
                                it.evaluateJavascript("if(typeof setFont==='function')setFont($font)", null)
                            }
                        })
                }
            }
        }
        if (!hideKeys) Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainer),
            verticalAlignment = Alignment.CenterVertically) {
            BoxWithConstraints(Modifier.weight(1f)) {
                val minimum = maxOf(48.dp, 42.dp * LocalDensity.current.fontScale)
                val keyWidth = maxWidth / (maxWidth / minimum).toInt().coerceAtLeast(1)
                Row(Modifier.horizontalScroll(rememberScrollState())) {
                    listOf("Esc" to "\u001b", "Tab" to "\t", "Ctrl" to "", "Alt" to "",
                        "↑" to "\u001b[A", "↓" to "\u001b[B", "←" to "\u001b[D", "→" to "\u001b[C", "|" to "|")
                        .forEach { (title, data) ->
                            val enabled = (title == "Ctrl" && active.ctrl) || (title == "Alt" && active.alt)
                            KeyButton(title, Modifier.width(keyWidth), enabled) {
                                when (title) {
                                    "Ctrl" -> active.ctrl = !active.ctrl
                                    "Alt" -> active.alt = !active.alt
                                    else -> active.press(data)
                                }
                            }
                        }
                }
            }
            KeyButton(tr("Ещё", "More"), active = symbols) {
                symbols = !symbols
                prefs.edit().putBoolean("symbols", symbols).apply()
            }
            if (WindowInsets.ime.getBottom(LocalDensity.current) > 0) {
                Tool(Mark.Keyboard, tr("Скрыть клавиатуру", "Hide keyboard")) { keyboard?.hide() }
            }
        }
        if (searchOpen) Row(verticalAlignment = Alignment.CenterVertically) {
            val searchText = active.searchText
            OutlinedTextField(searchText, { active.searchText = it; active.searchMatch = null }, Modifier.weight(1f),
                singleLine = true, label = { Text(tr("В загруженном выводе", "In loaded output")) })
            Tool(Mark.Back, tr("Предыдущее совпадение", "Previous match")) {
                active.evaluateJavascript("searchBuffer(" + JSONObject.quote(searchText) + ",-1)", null)
            }
            Tool(Mark.Forward, tr("Следующее совпадение", "Next match")) {
                active.evaluateJavascript("searchBuffer(" + JSONObject.quote(searchText) + ",1)", null)
            }
            Tool(Mark.Close, tr("Закрыть поиск", "Close search")) {
                active.evaluateJavascript("term.scrollToBottom()", null)
                active.newOutput = false
                active.searchMatch = null
                searchOpen = false
            }
        }
        if (searchOpen && active.searchMatch == false) {
            Subtle(tr("Нет совпадения", "No match"), Modifier.padding(horizontal = 12.dp))
        }
        if (active.newOutput) {
            TextButton(onClick = { active.evaluateJavascript("term.scrollToBottom()", null); active.newOutput = false }) {
                Text(tr("К новым строкам", "To new lines"))
            }
        }
        if (symbols && !hideKeys) Row(Modifier.horizontalScroll(rememberScrollState())) {
            KeyButton(tr("Вставка", "Paste")) {
                val clipboard = context.getSystemService(android.content.ClipboardManager::class.java)
                clipboard.primaryClip?.getItemAt(0)?.text?.let {
                    active.review(it.toString())
                }
            }
            Tool(Mark.Tune, tr("Настроить клавиши", "Customize keys")) { keySettingsOpen = true }
            for (key in candidates.filter { it in configuredKeys }) KeyButton(key) {
                if (key == "Home") active.press("\u001b[H")
                else if (key == "End") active.press("\u001b[F")
                else if (key.startsWith("^")) active.link.input(modifiedKey(key.last().toString(), true, false))
                else active.press(key)
            }
            for (d in listOf(-1, 1)) KeyButton(if (d < 0) "A−" else "A+") {
                font = (font + d).coerceIn(10, 26)
                prefs.edit().putInt("font", font).apply()
            }
        }
    }
    if (active.draftOpen) AlertDialog(
        onDismissRequest = { active.draftOpen = false },
        title = { Text(tr("Черновик · TTY ", "Draft · TTY ") + active.tty) },
        text = { Column(Modifier.verticalScroll(rememberScrollState())) {
            OutlinedTextField(active.draft, { if (it.text != active.draft.text) active.draftUndo = active.draft; active.draft = it }, minLines = 2, maxLines = 5,
                label = { Text(tr("Локальный текст", "Local text")) })
            Row(Modifier.horizontalScroll(rememberScrollState())) {
                TextButton(enabled = active.draftUndo != null, onClick = {
                    val (value, undo) = undoDraft(active.draft, active.draftUndo)
                    active.draft = value; active.draftUndo = undo
                }) { Text(tr("Отменить правку", "Undo edit")) }
                TextButton(onClick = { active.draftUndo = active.draft; active.draft = TextFieldValue("") }) { Text(tr("Очистить", "Clear")) }
                TextButton(onClick = { active.draft = moveDraftCursor(active.draft, -1, true) }) { Text(tr("← слово", "← word")) }
                TextButton(onClick = { active.draft = moveDraftCursor(active.draft, 1, true) }) { Text(tr("слово →", "word →")) }
                TextButton(onClick = { active.draft = moveDraftCursor(active.draft, -1, false) }) { Text("←") }
                TextButton(onClick = { active.draft = moveDraftCursor(active.draft, 1, false) }) { Text("→") }
            }
        } },
        confirmButton = { TextButton(onClick = {
            val value = active.draft.text
            active.review(value)
            active.draftOpen = false
        }) { Text(tr("К вставке…", "Review insert…")) } },
        dismissButton = { TextButton(onClick = { active.draftOpen = false }) { Text(tr("Закрыть", "Close")) } })
    active.preview?.let { value ->
        AlertDialog(onDismissRequest = { active.preview = null },
            title = { Text(tr("Вставить в TTY ", "Insert into TTY ") + active.tty + "?") },
            text = { Column(Modifier.verticalScroll(rememberScrollState())) {
                val clean = safeTerminalText(value)
                if (value.any { it.isISOControl() } || clean != value)
                    Text(tr("Команда может выполниться сразу. Управляющие последовательности удалены. Видны переводы строк и табуляция.",
                        "May execute immediately. Control sequences stripped. Line endings and tabs are marked."))
                Text(clean.replace("\r", "␍").replace("\n", "↵\n").replace("\t", "⇥"))
            } },
            confirmButton = { TextButton(enabled = active.link.accepts(active.previewConnection) && value.isNotEmpty(), onClick = {
                if (active.link.accepts(active.previewConnection)) {
                    val text = JSONObject.quote(safeTerminalText(value))
                    active.evaluateJavascript("pasteReviewed($text,${active.previewConnection})", null)
                }
                active.preview = null
            }) { Text(tr("Вставить", "Paste")) } },
            dismissButton = { TextButton(onClick = { active.preview = null }) { Text(tr("Отмена", "Cancel")) } })
    }
    if (active.observationOpen) AlertDialog(onDismissRequest = { active.observationOpen = false },
        title = { Text(tr("Записать наблюдение", "Add observation")) },
        text = { Column(Modifier.verticalScroll(rememberScrollState())) {
            Text(tr("До 3 фрагментов в памяти. При выходе из попытки записи исчезнут.",
                "Up to 3 notes in memory. Leaving the session clears them."))
            OutlinedTextField(active.observationFragment, { active.observationFragment = safeTerminalText(it).take(320) }, label = { Text(tr("Фрагмент", "Fragment")) })
            OutlinedTextField(active.observationHypothesis, { active.observationHypothesis = it.take(180) }, label = { Text(tr("Что проверяю дальше", "Next hypothesis")) })
            observations.forEachIndexed { n, note ->
                Text("TTY " + note.tab + " · " + note.fragment + "\n" + note.hypothesis)
                TextButton(onClick = { observations.removeAt(n) }) { Text(tr("Удалить", "Delete")) }
            }
        } },
        confirmButton = { TextButton(enabled = canAddObservation(observations.size, active.observationFragment, active.observationHypothesis),
            onClick = { observations.add(Observation(active.tty, active.observationFragment, active.observationHypothesis)); active.observationOpen = false }) {
            Text(tr("Сохранить", "Save"))
        } }, dismissButton = { TextButton(onClick = { active.observationOpen = false }) { Text(tr("Отмена", "Cancel")) } })
    if (keySettingsOpen) AlertDialog(onDismissRequest = { keySettingsOpen = false },
        title = { Text(tr("Состав ряда «Ещё»", "More keys")) },
        text = { Column(Modifier.verticalScroll(rememberScrollState())) {
            candidates.forEach { candidate ->
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    androidx.compose.material3.Checkbox(checked = candidate in configuredKeys, onCheckedChange = { checked ->
                    configuredKeys = updateKeySet(configuredKeys, candidate, checked)
                    })
                    Text(candidate)
                }
            }
        } },
        confirmButton = { TextButton(onClick = {
            prefs.edit().putStringSet("extraKeys", configuredKeys).apply()
            keySettingsOpen = false
        }) { Text(tr("Готово", "Done")) } },
        dismissButton = { TextButton(onClick = { keySettingsOpen = false }) { Text(tr("Отмена", "Cancel")) } })
}

@Composable
private fun KeyButton(label: String, modifier: Modifier = Modifier, active: Boolean = false, press: () -> Unit) {
    TextButton(onClick = press, shape = MaterialTheme.shapes.small, contentPadding = PaddingValues(3.dp),
        colors = ButtonDefaults.textButtonColors(
            containerColor = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerLow,
            contentColor = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface),
        modifier = modifier.widthIn(min = 48.dp).padding(horizontal = 2.dp).semantics { if (active) selected = true }) {
        Text(label, maxLines = 1, fontFamily = FontFamily.Monospace)
    }
}
