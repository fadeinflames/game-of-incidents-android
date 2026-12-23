package ru.sresh.gameofincidents

import android.os.Bundle
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.activity.compose.*
import androidx.activity.enableEdgeToEdge
import androidx.activity.SystemBarStyle
import androidx.compose.ui.semantics.heading
import androidx.activity.viewModels
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import org.json.JSONObject

class MainActivity : ComponentActivity() {
    private val vm: Journal by viewModels()
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) intent?.data?.let(vm::openLink)
        setContent {
            val state by vm.flow.collectAsStateWithLifecycle()
            val dark = when (state.theme) {
                "system" -> isSystemInDarkTheme()
                "light" -> false
                else -> true
            }
            LaunchedEffect(dark) {
                val bars = SystemBarStyle.auto(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT) { dark }
                enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
                if (android.os.Build.VERSION.SDK_INT >= 29) window.isNavigationBarContrastEnforced = false
            }
            IncidentTheme(dark, state.theme == "AMOLED") { App(vm, state) }
        }
    }
}

@Composable
internal fun App(vm: Journal, s: Screen) {
    val list = key(s.server, s.accountId) { rememberLazyListState() }
    var query by rememberSaveable(s.server, s.accountId) { mutableStateOf("") }
    var filters by rememberSaveable(s.server, s.accountId) { mutableStateOf(listOf<String>()) }
    BackHandler(s.page != Page.SERVER && s.page != Page.CATALOG) { vm.back() }
    val sections = listOf(
        Triple(Page.CATALOG, Mark.Catalog, tr("Каталог", "Catalog")),
        Triple(Page.HISTORY, Mark.History, tr("История", "History")),
        Triple(Page.SETTINGS, Mark.Profile, tr("Профиль", "Profile"))
    )
    val root = sections.any { it.first == s.page }
    val keyboard = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    Scaffold(containerColor = MaterialTheme.colorScheme.surface, contentWindowInsets = WindowInsets.safeDrawing,
        bottomBar = {
            if (root && !keyboard) {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainerLow, tonalElevation = 0.dp) {
                    sections.forEach { (page, icon, title) ->
                        NavigationBarItem(selected = s.page == page, onClick = {
                            if (!s.busy && s.page != page) when (page) {
                                Page.HISTORY -> vm.history()
                                Page.SETTINGS -> vm.settings()
                                else -> vm.home()
                            }
                        }, icon = { Glyph(icon) }, label = { Text(title) },
                            colors = NavigationBarItemDefaults.colors(indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                selectedTextColor = MaterialTheme.colorScheme.primary))
                    }
                }
            }
        }) { insets ->
        Column(Modifier.fillMaxSize().padding(insets).consumeWindowInsets(insets),
            horizontalAlignment = Alignment.CenterHorizontally) {
            if (s.busy && s.page != Page.SESSION) LinearProgressIndicator(Modifier.fillMaxWidth())
            if (s.error.isNotEmpty()) Surface(color = MaterialTheme.colorScheme.errorContainer) {
                Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(s.error, Modifier.weight(1f).padding(vertical = 8.dp), style = MaterialTheme.typography.bodyMedium)
                    Tool(Mark.Close, tr("Закрыть", "Close"), onClick = vm::dismiss)
                }
            }
            if (s.page == Page.DETAIL || s.page == Page.WARMUP || s.page == Page.LOGIN) {
                Row(Modifier.widthIn(max = 680.dp).fillMaxWidth().padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    if (s.page == Page.LOGIN) TextButton(onClick = vm::back, enabled = !s.busy) {
                        Glyph(Mark.Back)
                        Spacer(Modifier.width(10.dp))
                        Text(tr("Сменить сервер", "Switch server"))
                    } else {
                        Tool(Mark.Back, tr("Назад", "Back"), !s.busy, vm::back)
                        Text(if (s.page == Page.WARMUP) tr("Разминка", "Warm-up") else tr("Инцидент", "Incident"),
                            style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    }
                    if (s.page == Page.DETAIL) ShareIncident(s)
                }
            }
            Box(if (s.page == Page.SESSION) Modifier.fillMaxSize() else Modifier.widthIn(max = 680.dp).fillMaxSize()) {
                when (s.page) {
                    Page.SERVER, Page.LOGIN -> key(s.server, s.page) { SignIn(vm, s) }
                    Page.CATALOG -> Catalog(vm, s, list, query, { query = it }, filters, { filters = it })
                    Page.DETAIL -> Details(vm, s)
                    Page.HISTORY -> History(vm, s)
                    Page.SESSION -> key(s.attempt!!.str("id")) { Training(vm, s) }
                    Page.SETTINGS -> Settings(vm, s)
                    Page.WARMUP -> WarmupScreen(vm, s)
                }
            }
        }
    }
}

@Composable
fun Sheet(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp), content = content)
}

@Composable
fun Heading(title: String) = Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineSmall)

@Composable
fun Label(title: String) = Text(title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)

@Composable
fun Action(title: String, enabled: Boolean = true, onClick: () -> Unit) {
    Button(onClick = onClick, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp), shape = ControlShape, enabled = enabled) {
        Text(title, style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
fun Clock(iso: String, base: Long, elapsed: Boolean = false) {
    val date = millis(iso) ?: return
    var time by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(Unit) { while (true) { time = SystemClock.elapsedRealtime(); delay(1000) } }
    val seconds = ((date - base - time) * (if (elapsed) -1 else 1) / 1000).coerceAtLeast(0)
    Text("%02d:%02d".format(seconds / 60, seconds % 60), fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
}

@Composable
private fun WarmupScreen(vm: Journal, s: Screen) {
    val question = s.warmupQuestion
    Column(Modifier.fillMaxSize()) {
        if (s.warmupPending != null && !s.busy) {
            Text(tr("Ответ не подтверждён сервером. Повторить можно вручную тем же запросом.",
                "The answer was not confirmed. You can manually retry the same request."), Modifier.padding(horizontal = 16.dp, vertical = 6.dp))
            Action(tr("Повторить отправку", "Retry submission"), !s.busy) { vm.retryWarmupAnswer() }
        }
        if (question != null) Warmup(question, s.warmupFeedback, s.busy || s.warmupPending != null,
            onAnswer = vm::answerWarmup,
            onNext = { vm.nextWarmup(question.str("id")) },
            onCase = vm::detail)
        else if (!s.busy) Text(tr("Задача недоступна на этом сервере.", "Warm-up is unavailable on this server."))
    }
}

@Composable
fun Reading(text: String) {
    var code = false
    val accent = MaterialTheme.colorScheme.primary
    val inline = Regex("""(\*\*[^*]+\*\*|`[^`]+`)""")
    text.lines().forEach { line ->
        if (line.startsWith("```")) code = !code
        else if (code) Text(line, fontFamily = FontFamily.Monospace, fontSize = 14.sp)
        else if (line.isNotBlank()) {
            val title = line.startsWith("#")
            val body = line.trimStart('#').trimStart().replaceFirst(Regex("^- "), "• ")
            Text(buildAnnotatedString {
                var cursor = 0
                inline.findAll(body).forEach { token ->
                    append(body.substring(cursor, token.range.first))
                    if (token.value.startsWith("*")) withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                        append(token.value.removeSurrounding("**"))
                    } else withStyle(SpanStyle(fontFamily = FontFamily.Monospace, color = accent)) {
                        append(token.value.removeSurrounding("`"))
                    }
                    cursor = token.range.last + 1
                }
                append(body.substring(cursor))
            }, style = if (title) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyLarge,
                fontWeight = if (title) FontWeight.Bold else FontWeight.Normal)
        }
    }
}

@Composable
fun Materials(item: JSONObject, includeSummary: Boolean = true) {
    val brief = item.optJSONObject("brief")
    SelectionContainer {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            val body = brief?.str("rest").orEmpty()
            if (body.isNotBlank() && (includeSummary || body != item.str("summary"))) Reading(body)
            else if (includeSummary) Reading(item.str("summary"))
            brief?.str("extracted")?.takeIf { it.isNotBlank() }?.let {
                Heading(tr("Памятка", "Reference"))
                Reading(it)
            }
            if (item.str("guide").isNotBlank()) {
                Heading(tr("Руководство", "Guide"))
                Reading(item.str("guide"))
            }
        }
    }
}
