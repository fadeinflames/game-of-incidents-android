package ru.sresh.gameofincidents

import android.content.Intent
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.dp
import org.json.JSONObject

@Composable
internal fun ShareIncident(s: Screen) {
    val context = LocalContext.current
    Tool(Mark.Share, tr("Поделиться ссылкой", "Share link")) {
        val link = s.server + "/scenarios/" + segment(s.detail!!.str("slug"))
        context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, link), null))
    }
}

@Composable
internal fun Details(vm: Journal, s: Screen) {
    val item = s.detail!!
    val kubernetes = item.platform() == "Kubernetes"
    val history = s.history.filter { it.str("slug") == item.str("slug") }
    val setup = item.optJSONObject("startup")?.optInt("expectedSec") ?: if (kubernetes) 60 else 5
    Column {
        Box(Modifier.weight(1f)) {
            Sheet {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    IconTile(if (kubernetes) Mark.Cluster else Mark.Terminal)
                    Column {
                        Label(item.platform() + " · " + item.str("difficulty"))
                        Meta(Mark.Clock, item.str("durationMin") + tr(" мин", " min"))
                    }
                }
                Heading(item.str("title"))
                val summary = item.str("summary")
                if (summary.isNotBlank()) Text(summary, style = MaterialTheme.typography.bodyLarge)
                val tags = item.optJSONArray("tags")
                if (tags != null && tags.length() > 0) Subtle(List(tags.length()) { tags.optString(it) }.joinToString("  ·  "))
                if (item.optJSONObject("brief") != null || item.str("guide").isNotBlank()) {
                    HorizontalDivider()
                    Materials(item, includeSummary = false)
                }
                if (history.isNotEmpty()) {
                    Text(tr("Предыдущие попытки", "Previous attempts"), style = MaterialTheme.typography.titleMedium)
                    history.forEach { AttemptRow(vm, it) }
                }
            }
        }
        Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (s.active != null) {
                    Subtle(s.active.str("scenarioTitle"))
                    Action(tr("Продолжить текущую попытку", "Resume current attempt"), !s.busy) { vm.resume(s.active.str("id")) }
                } else {
                    Meta(Mark.Server, tr("Подготовка стенда около ", "Lab setup takes about ") + setup + tr(" с", " s"))
                    Action(tr("Запустить", "Start lab"), !s.busy) { vm.start(item.str("id")) }
                }
            }
        }
    }
}

internal fun statusText(status: String) = when (status.lowercase()) {
    "finished", "solved" -> tr("Решено", "Solved")
    "killed", "stopped" -> tr("Остановлено", "Stopped")
    "failed" -> tr("Ошибка запуска", "Startup failed")
    "expired" -> tr("Время истекло", "Expired")
    "running", "active" -> tr("В работе", "In progress")
    "checking" -> tr("Проверка", "Checking")
    "queued" -> tr("В очереди", "Queued")
    "starting", "provisioning" -> tr("Подготовка", "Starting")
    else -> status
}

@Composable
private fun AttemptRow(vm: Journal, item: JSONObject) {
    val status = item.str("status")
    val solved = status.lowercase() in listOf("solved", "finished")
    val colors = MaterialTheme.colorScheme
    Surface(onClick = { vm.resume(item.getString("id")) }, shape = ControlShape, color = colors.surfaceContainerLow) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (solved) IconTile(Mark.Check) else IconTile(Mark.History, colors.surfaceContainer, colors.onSurfaceVariant)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(item.str("scenarioTitle"), style = MaterialTheme.typography.titleMedium)
                val score = item.str("score").takeIf { it.isNotBlank() }?.let { " · $it/100" }.orEmpty()
                Text(statusText(status) + score, style = MaterialTheme.typography.labelLarge,
                    color = if (solved) colors.primary else colors.onSurfaceVariant)
                Text(item.str("createdAt").take(16).replace('T', ' ') + " UTC", style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant)
            }
            Glyph(Mark.Right, 18.dp, colors.onSurfaceVariant)
        }
    }
}

@Composable
internal fun History(vm: Journal, s: Screen) {
    var q by rememberSaveable { mutableStateOf(s.historyQuery) }
    val focus = LocalFocusManager.current
    val list = rememberLazyListState()
    var expanded by remember { mutableStateOf(false) }
    fun submit(outcome: String) {
        if (s.busy) return
        focus.clearFocus()
        list.requestScrollToItem(0)
        vm.history(q, outcome)
    }
    Column {
        PageTitle(tr("История", "History"))
        LazyColumn(state = list, contentPadding = PaddingValues(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f)) {
                        SearchField(q, { q = it }, tr("Название инцидента", "Incident title")) { submit(s.historyOutcome) }
                    }
                    Tool(Mark.Forward, tr("Поиск", "Search"), !s.busy) { submit(s.historyOutcome) }
                }
                val outcomes = listOf("" to tr("Все попытки", "All attempts"), "solved" to tr("Решено", "Solved"),
                    "expired" to tr("Время истекло", "Expired"), "stopped" to tr("Остановлено", "Stopped"))
                Box {
                    TextButton(onClick = { expanded = true }, enabled = !s.busy) {
                        Text(outcomes.first { it.first == s.historyOutcome }.second)
                        Spacer(Modifier.width(6.dp))
                        Glyph(Mark.Down, 16.dp)
                    }
                    DropdownMenu(expanded, { expanded = false }) {
                        outcomes.forEach { (value, label) ->
                            DropdownMenuItem(text = { Text(label) }, onClick = { expanded = false; submit(value) },
                                trailingIcon = if (value == s.historyOutcome) ({ Glyph(Mark.Check, 18.dp) }) else null)
                        }
                    }
                }
            }
            if (s.history.isEmpty() && !s.busy) item { Subtle(tr("Нет попыток", "No attempts")) }
            items(s.history) { AttemptRow(vm, it) }
            if (s.cursor.isNotEmpty()) item {
                Action(tr("Ещё", "More"), !s.busy) { vm.history(s.historyQuery, s.historyOutcome, true) }
            }
            item { Spacer(Modifier.height(6.dp)) }
        }
    }
}
