package ru.sresh.gameofincidents

import org.json.JSONObject

enum class CheckChange { SAME, FIXED, REGRESSED }
data class CheckRow(val id: String, val ok: Boolean, val message: String, val change: CheckChange = CheckChange.SAME)
data class CheckSnapshot(
    val sessionId: String,
    val number: Int?,
    val passed: Boolean?,
    val criteria: List<CheckRow> = emptyList(),
    val error: String? = null,
    val compared: Boolean = false
) {
    val fixed get() = criteria.count { it.change == CheckChange.FIXED }
    val regressed get() = criteria.count { it.change == CheckChange.REGRESSED }
}

internal fun JSONObject.checkNumber(): Int? =
    (opt("checkAttempts") as? Int)?.takeIf { it >= 0 }

internal fun JSONObject.readCheck(): CheckSnapshot? {
    val id = str("id").takeIf(String::isNotBlank) ?: return null
    val result = optJSONObject("result") ?: return null
    val number = checkNumber()
    if (result.str("status") == "error") return CheckSnapshot(id, number, null, error = result.str("error"))
    if (result.str("status") != "ok") return null
    val passed = result.opt("passed") as? Boolean ?: return null
    val rows = result.optJSONArray("criteria") ?: return null
    return CheckSnapshot(id, number, passed, List(rows.length()) { index ->
        val row = rows.optJSONObject(index) ?: return null
        CheckRow(row.opt("id") as? String ?: "", row.opt("ok") as? Boolean ?: return null, row.str("message"))
    })
}

/** Repeated polls retain the displayed delta. An unnumbered legacy response cannot establish adjacency. */
fun compareChecks(previous: CheckSnapshot?, latest: CheckSnapshot?): CheckSnapshot? {
    if (previous == null || latest == null || previous.sessionId != latest.sessionId) return latest
    val before = previous.number ?: return latest
    val now = latest.number ?: return latest
    if (now <= before) return previous
    if (now - before != 1 || previous.passed == null || latest.passed == null) return latest
    val old = previous.criteria.associateBy { it.id }
    val ids = latest.criteria.map { it.id }.toSet()
    if (ids.isEmpty() || ids.any(String::isBlank) || ids.size != latest.criteria.size ||
        old.size != previous.criteria.size || old.keys != ids) return latest
    val rows = latest.criteria.map { row ->
        row.copy(change = when {
            old.getValue(row.id).ok == row.ok -> CheckChange.SAME
            row.ok -> CheckChange.FIXED
            else -> CheckChange.REGRESSED
        })
    }.sortedByDescending { it.change == CheckChange.REGRESSED }
    return latest.copy(criteria = rows, compared = true)
}
