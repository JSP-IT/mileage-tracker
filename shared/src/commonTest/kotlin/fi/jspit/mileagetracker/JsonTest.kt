package fi.jspit.mileagetracker

import fi.jspit.mileagetracker.io.JsonException
import fi.jspit.mileagetracker.io.JsonNumber
import fi.jspit.mileagetracker.io.JsonReader
import fi.jspit.mileagetracker.io.json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class JsonTest {
    @Test
    fun everyKindOfValue() =
        assertEquals(
            mapOf("a" to listOf(JsonNumber("1"), JsonNumber("-2.5e3"), true, false, null), "b" to emptyMap<String, Any?>(), "c" to "é\n\"\\/€"),
            JsonReader.read(" {\"a\" : [1, -2.5e3, true, false, null], \"b\": {},\r\n\t\"c\": \"\\u00e9\\n\\\"\\\\\\/€\"} "),
        )

    @Test
    fun whatIsWrittenIsReadBack() {
        val text = "\"Rain\"; \\ \n\r\t\b\u0001 äö € \uD83D\uDE97 \u2028 </script>"
        assertEquals(
            mapOf("a" to text, "b" to JsonNumber("-5"), "c" to null, "d" to true),
            JsonReader.read(
                json(
                    "a" to text,
                    "b" to -5L,
                    "c" to null,
                    "d" to true,
                ).text,
            ),
        )
    }

    @Test
    fun mistakesAreRefused() {
        val bad =
            listOf(
                "",
                " ",
                "{",
                "[1",
                "[1,]",
                "{\"a\":1,}",
                "{\"a\" 1}",
                "{a:1}",
                "{\"a\":1,\"a\":2}",
                "[1] 2",
                "01",
                "1.",
                "+1",
                "NaN",
                "nul",
                "\"a",
                "\"a\nb\"",
                "\"\\x\"",
                "\"\\u12\"",
                "\"\\u12g4\"",
                "[".repeat(100_000),
            )
        for (text in bad) assertFailsWith<JsonException>(text.take(20)) { JsonReader.read(text) }
    }
}
