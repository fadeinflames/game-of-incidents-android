package ru.sresh.gameofincidents

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import org.json.JSONObject

internal data class WarmupOption(val id: String, val label: String, val rows: List<String>)
internal data class WarmupGroup(val label: String, val options: List<WarmupOption>)
internal fun warmupStrings(json: JSONObject, key: String): List<String> = json.optJSONArray(key)?.let { values ->
    List(values.length()) { values.optString(it) }
}.orEmpty()

internal fun warmupGroups(question: JSONObject): List<WarmupGroup> = question.list("groups").map { group ->
    WarmupGroup(group.str("label"), group.list("options").map { option ->
        WarmupOption(option.str("id"), option.str("label"), option.optJSONArray("rows")?.let { rows ->
            List(rows.length()) { rows.optString(it) }
        }.orEmpty())
    })
}

internal fun warmupAnswerLabels(ids: List<String>, type: String, groups: List<WarmupGroup>): List<String> = ids.map { id ->
    val rawId = id
    val groupIndex = groups.indexOfFirst { group -> group.options.any { it.id == rawId } }
    val option = groups.getOrNull(groupIndex)?.options?.firstOrNull { it.id == rawId }
    if (option == null) id else if (type == "pair") groups[groupIndex].label + ": " + option.label
    else option.label
}

internal fun toggleWarmupOption(type: String, selected: Set<String>, optionId: String,
                                group: Int = 0): Set<String> {
    if (type == "pair") {
        val groupIds = selected.filter { it.startsWith("$group:") }.toSet()
        val choice = "$group:$optionId"
        return selected - groupIds + if (choice in selected) emptySet() else setOf(choice)
    }
    if (type == "single") return setOf(optionId)
    return if (optionId in selected) selected - optionId else selected + optionId
}

internal fun warmupAnswerReady(type: String, selected: Set<String>) =
    if (type == "pair") selected.count { it.startsWith("0:") } == 1 && selected.count { it.startsWith("1:") } == 1
    else selected.isNotEmpty()

internal fun initialWarmupSelection(type: String, groups: List<WarmupGroup>, values: List<String>): Set<String> {
    if (type != "pair") return values.toSet()
    return values.mapNotNull { id -> groups.indexOfFirst { group -> group.options.any { it.id == id } }
        .takeIf { it >= 0 }?.let { "$it:$id" } }.toSet()
}

@Composable
fun Warmup(question: JSONObject, feedback: JSONObject?, busy: Boolean,
           onAnswer: (List<String>) -> Unit, onNext: () -> Unit, onCase: (String) -> Unit) {
    val id = question.str("id") + ":" + question.str("variant") + ":" + question.optInt("step") + ":" + question.optInt("revision")
    val type = question.str("type")
    val groups = warmupGroups(question)
    val lines = question.list("lines")
    var selected by remember(id, feedback?.str("explanation")) {
        mutableStateOf(initialWarmupSelection(type, groups, feedback?.let { warmupStrings(it, "selected") }.orEmpty()))
    }
    var detailsExpanded by remember(id, feedback?.optBoolean("correct"), feedback?.str("explanation")) { mutableStateOf(false) }
    var evidenceExpanded by remember(id) { mutableStateOf(false) }
    val reviewed = feedback != null
    val evidenceIds = feedback?.let { warmupStrings(it, "evidence").toSet() }.orEmpty()
    val highlighted = buildSet {
        if (type == "pair" && groups.size > 1) {
            groups.forEachIndexed { index, group ->
                group.options.filter { "$index:${it.id}" in selected }.forEach { addAll(it.rows) }
            }
        } else {
            groups.flatMap { it.options }.filter { it.id in selected }.forEach { addAll(it.rows) }
        }
    }
    val scroll = rememberScrollState()
    LaunchedEffect(id) { scroll.scrollTo(0) }
    Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(horizontal = 16.dp, vertical = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            IconTile(Mark.Bolt, MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer)
            Column(Modifier.weight(1f)) {
                Label(question.str("skill"))
                Text(tr("Учебные данные · без стенда", "Training data · no lab"),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Meta(Mark.Clock, "${question.optInt("minutes")} ${tr("мин", "min")}")
        }
        Spacer(Modifier.height(16.dp))
        Heading(question.str("title"))
        Spacer(Modifier.height(8.dp))
        Text(question.str("prompt"), style = MaterialTheme.typography.bodyLarge)
        Spacer(Modifier.height(12.dp))
        if (lines.isNotEmpty()) Surface(
            shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp)) {
                lines.forEachIndexed { index, line ->
                    val lineId = line.str("id")
                    val optionId = line.str("optionId")
                    val paired = lineId in highlighted
                    val evidence = reviewed && lineId in evidenceIds
                    val lineColor = when {
                        evidence -> MaterialTheme.colorScheme.tertiaryContainer
                        reviewed && feedback?.optBoolean("correct") == true && optionId in warmupStrings(feedback, "expected") -> MaterialTheme.colorScheme.tertiaryContainer
                        optionId in selected || paired -> MaterialTheme.colorScheme.secondaryContainer
                        else -> Color.Transparent
                    }
                    val chooseLine = if (optionId.isNotBlank()) Modifier.heightIn(min = 48.dp)
                        .clickable(enabled = !busy && !reviewed) { selected = toggleWarmupOption(type, selected, optionId) }
                        .semantics { this.selected = optionId in selected } else Modifier
                    Row(Modifier.fillMaxWidth().background(lineColor, RoundedCornerShape(6.dp)).then(chooseLine).padding(horizontal = 6.dp, vertical = 3.dp)
                        .semantics { stateDescription = when {
                            evidence -> tr("Строка подтверждает разбор", "Evidence line")
                            paired -> tr("Строка связана с выбранным значением", "Line linked to selected value")
                            else -> ""
                        } },
                        verticalAlignment = Alignment.Top) {
                        Text((if (evidence || optionId in selected) "✓ " else "") + (index + 1), color = MaterialTheme.colorScheme.primary,
                            style = MaterialTheme.typography.labelMedium, modifier = Modifier.widthIn(min = 30.dp))
                        Text(line.str("text"), style = MaterialTheme.typography.bodyMedium, fontFamily = FontFamily.Monospace)
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        when (type) {
            "pair" -> groups.take(2).forEachIndexed { groupIndex, group ->
                Text(group.label, style = MaterialTheme.typography.titleSmall)
                FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    group.options.forEach { option ->
                        val key = "$groupIndex:${option.id}"
                        WarmupChoice(option.label, key in selected, reviewed || busy,
                            compact = true, modifier = Modifier.widthIn(min = 60.dp)) {
                            selected = toggleWarmupOption("pair", selected, option.id, groupIndex)
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
            }
            else -> groups.firstOrNull()?.let { group ->
                if (type == "multiple") Text(tr("Выберите все подходящие варианты", "Select all that apply"), style = MaterialTheme.typography.titleSmall)
                group.options.forEach { option ->
                    WarmupChoice(option.label, option.id in selected, reviewed || busy, multiple = type == "multiple") {
                        selected = toggleWarmupOption(type, selected, option.id)
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        if (!reviewed) {
            Action(tr("Ответить", "Submit answer"), warmupAnswerReady(type, selected) && !busy) {
                onAnswer(selected.sorted().map { if (type == "pair") it.substringAfter(':') else it })
            }
        } else {
            val correct = feedback!!.optBoolean("correct")
            Surface(color = if (correct) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.errorContainer,
                shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp)) {
                    Text(if (correct) tr("Верно", "Correct") else tr("Пока неверно", "Not quite"), style = MaterialTheme.typography.titleMedium)
                    Text(feedback.str("explanation"))
                    if (feedback.optBoolean("queued")) Text(if (feedback.optBoolean("needsNewVariant"))
                        tr("Оба примера разобраны. Для зачёта нужен новый вариант.", "Both examples reviewed. A new variant is needed for credit.")
                        else tr("Навык в очереди «Повторить»", "Skill queued for review"))
                    TextButton(onClick = { detailsExpanded = !detailsExpanded }) {
                        Text(if (detailsExpanded) tr("Скрыть детали", "Hide details") else tr("Подробнее", "Show details"))
                    }
                    if (detailsExpanded) {
                        listOf("expected" to tr("Ожидалось", "Expected"), "selected" to tr("Выбрано", "Selected")).forEach { (key, title) ->
                            val values = warmupStrings(feedback, key)
                            if (values.isNotEmpty()) {
                                Text(title, style = MaterialTheme.typography.labelLarge)
                                Text(warmupAnswerLabels(values, type, groups).joinToString(", "))
                            }
                        }
                        val evidence = warmupStrings(feedback, "evidence")
                        if (evidence.isNotEmpty()) {
                            TextButton(onClick = { evidenceExpanded = !evidenceExpanded }) {
                                Text(if (evidenceExpanded) tr("Скрыть строки", "Hide evidence") else tr("Показать строки", "Show evidence"))
                            }
                            if (evidenceExpanded) evidence.forEach { Text(it) }
                        }
                    }
                    val scenario = question.optJSONObject("scenario")
                    if (scenario != null && scenario.str("slug").isNotBlank()) {
                        TextButton(onClick = { onCase(scenario.str("slug")) }) {
                            Text(tr("Открыть связанный кейс: ", "Open related case: ") + scenario.str("title"))
                        }
                    }
                    TextButton(enabled = !busy, onClick = onNext) { Text(tr("Другой пример", "Another example")) }
                }
            }
        }
    }
}

@Composable
private fun WarmupChoice(label: String, checked: Boolean, disabled: Boolean, modifier: Modifier = Modifier,
                         compact: Boolean = false, multiple: Boolean = false, onClick: () -> Unit) {
    val border = if (checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (checked) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface,
        border = BorderStroke(if (checked) 2.dp else 1.dp, border),
        modifier = (if (compact) modifier else modifier.fillMaxWidth()).padding(vertical = 3.dp).heightIn(min = 48.dp).clickable(enabled = !disabled, onClick = onClick)
            .semantics { contentDescription = label; selected = checked }) {
        Row(Modifier.padding(horizontal = if (compact) 4.dp else 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = if (compact) Arrangement.Center else Arrangement.Start) {
            if (multiple) Checkbox(checked, onCheckedChange = null, enabled = !disabled)
            else if (!compact) RadioButton(selected = checked, onClick = null, enabled = !disabled)
            Text(label, Modifier.padding(start = if (compact) 0.dp else 8.dp))
        }
    }
}
