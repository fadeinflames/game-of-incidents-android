package ru.sresh.gameofincidents

import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import org.json.JSONObject
import org.junit.Rule
import org.junit.Test
import java.util.Locale

class WarmupUiTest {
    @get:Rule val compose = createComposeRule()

    private fun narrow(content: @Composable () -> Unit) {
        compose.setContent { Box(Modifier.width(320.dp).height(640.dp)) { content() } }
    }

    @Test fun multipleChoiceRendersAndSubmitsAllSelectedIdsInNarrowLayout() {
        val question = JSONObject("""{
            "id":"statuses","variant":"b","title":"HTTP statuses","skill":"HTTP","prompt":"Pick failures",
            "type":"multiple","revision":1,"minutes":2,"lines":[{"id":"l1","text":"500 Internal"}],
            "groups":[{"label":"Statuses","options":[{"id":"404","label":"404"},{"id":"500","label":"500"},{"id":"502","label":"502"},{"id":"600","label":"600"}]}]
        }""")
        var answer: List<String>? = null
        narrow { Warmup(question, null, false, { answer = it }, {}, {}) }
        compose.onNodeWithText("500").performClick()
        compose.onNodeWithText("502").performClick()
        compose.onNodeWithContentDescription("500").assertIsSelected()
        compose.onNodeWithText(tr("Ответить", "Submit answer")).performClick()
        compose.runOnIdle { org.junit.Assert.assertEquals(listOf("500", "502"), answer) }
    }

    @Test fun singleChoiceSubmitsOneValue() {
        val question = JSONObject("""{
            "id":"traffic","variant":"a","title":"Traffic estimate","skill":"Metrics","prompt":"Choose the representative value",
            "type":"single","revision":1,"minutes":2,"lines":[{"id":"l1","text":"requests: 2, 4, 6"}],
            "groups":[{"label":"Value","options":[{"id":"half","label":"Half"},{"id":"mean","label":"Mean"},{"id":"zone","label":"Zone"}]}]
        }""")
        var answers = 0
        narrow { Warmup(question, null, false, { answers++; org.junit.Assert.assertEquals(listOf("half"), it) }, {}, {}) }
        compose.onNodeWithText("Half").performClick()
        compose.onNodeWithText(tr("Ответить", "Submit answer")).performClick()
        compose.runOnIdle { org.junit.Assert.assertEquals(1, answers) }
    }

    @Test fun pairAnswerHighlightsEvidenceAndFeedbackOpensInPlace() {
        val question = JSONObject("""{
            "id":"attempts","variant":"a","title":"Match values","skill":"Parsing","prompt":"Choose the matching pair",
            "type":"pair","revision":1,"minutes":3,
            "lines":[{"id":"line-4","text":"request took 3 seconds"}],
            "groups":[
              {"label":"Count","options":[{"id":"n2","label":"2"},{"id":"n3","label":"3"},{"id":"n4","label":"4"}]},
              {"label":"Unit","options":[{"id":"u1","label":"minutes"},{"id":"u2","label":"seconds","rows":["line-4"]},{"id":"u3","label":"hours"}]}
            ]
        }""")
        val feedback = JSONObject("""{"correct":true,"explanation":"The units match.","evidence":["line-4"],"expected":["n3","u2"],"selected":["n3","u2"],"queued":false,"independent":true}""")
        var next = 0
        var scenario = ""
        val withCase = JSONObject(question.toString()).put("scenario", JSONObject("""{"slug":"nginx-502","title":"Gateway error"}"""))
        narrow {
            Warmup(withCase, feedback, false, {}, { next++ }, { scenario = it })
        }
        compose.onNodeWithText(tr("Подробнее", "Show details")).performScrollTo().performClick()
        compose.onNode(hasStateDescription(tr("Строка подтверждает разбор", "Evidence line"))).assertExists()
        compose.onNodeWithText(tr("Ответить", "Submit answer")).assertDoesNotExist()
        compose.onNodeWithText(tr("Показать строки", "Show evidence")).performScrollTo().performClick()
        compose.onNodeWithText("line-4").assertExists()
        compose.onNodeWithText(tr("Открыть связанный кейс: ", "Open related case: ") + "Gateway error").performScrollTo().performClick()
        compose.onNodeWithText(tr("Другой пример", "Another example")).performScrollTo().performClick()
        compose.runOnIdle {
            org.junit.Assert.assertEquals("nginx-502", scenario)
            org.junit.Assert.assertEquals(1, next)
        }
    }

    @Test fun instructionTextFollowsRussianAndEnglishLocale() {
        val question = JSONObject("""{"id":"statuses","variant":"b","title":"Status","skill":"HTTP","prompt":"Pick","type":"multiple","minutes":2,"lines":[],"groups":[{"label":"Statuses","options":[{"id":"500","label":"500"}]}]}""")
        val old = Locale.getDefault()
        try {
            val language = androidx.compose.runtime.mutableStateOf(Locale("ru"))
            narrow {
                androidx.compose.runtime.key(language.value) {
                    Locale.setDefault(language.value)
                    Warmup(question, null, false, {}, {}, {})
                }
            }
            compose.onNodeWithText("Выберите все подходящие варианты").assertExists()
            compose.runOnIdle { language.value = Locale.ENGLISH }
            compose.onNodeWithText("Select all that apply").assertExists()
        } finally {
            Locale.setDefault(old)
        }
    }
}
