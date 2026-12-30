package fi.jspit.mileagetracker.io

/** A number as it is written, so that nothing goes through floating point. */
internal data class JsonNumber(
    val text: String,
)

internal class JsonException(
    message: String,
) : Exception(message)

/**
 * Reads JSON (RFC 8259) strictly: a name that is twice in an object, text after the end and very deep nesting are
 * errors. Objects are maps, arrays are lists, and the rest are String, Boolean, [JsonNumber] and null.
 */
internal class JsonReader private constructor(
    private val text: String,
) {
    private var at = 0

    /** The same names are in every record, so one copy of each is kept. */
    private val names = HashMap<String, String>()

    companion object {
        private const val MAX_DEPTH = 32
        private const val HEX = 4
        private const val HEX_RADIX = 16
        private val number = Regex("-?(0|[1-9][0-9]*)(\\.[0-9]+)?([eE][+-]?[0-9]+)?")

        fun read(text: String): Any? =
            with(JsonReader(text)) {
                val value = value(0)
                space()
                if (at < text.length) fail("text after the end")
                value
            }
    }

    private fun fail(what: String): Nothing = throw JsonException("$what at $at")

    private fun space() {
        while (at < text.length && text[at] in " \t\r\n") at++
    }

    private fun next(): Char = if (at < text.length) text[at] else fail("the end is missing")

    private fun take(char: Char) {
        if (next() != char) fail("no $char")
        at++
    }

    private fun value(depth: Int): Any? {
        if (depth > MAX_DEPTH) fail("too deep")
        space()
        return when (next()) {
            '{' -> obj(depth)
            '[' -> array(depth)
            '"' -> string()
            't' -> word("true", true)
            'f' -> word("false", false)
            'n' -> word("null", null)
            else -> number()
        }
    }

    private fun <T> word(
        word: String,
        value: T,
    ): T {
        if (!text.startsWith(word, at)) fail("no value")
        at += word.length
        return value
    }

    private fun number(): JsonNumber {
        val from = at
        while (at < text.length && (text[at].isLetterOrDigit() || text[at] in "+-.")) at++
        val written = text.substring(from, at)
        if (!number.matches(written)) fail("no value")
        return JsonNumber(written)
    }

    private fun obj(depth: Int): Map<String, Any?> {
        val fields = LinkedHashMap<String, Any?>()
        items('{', '}') {
            space()
            val name = string().let { names.getOrPut(it) { it } }
            if (name in fields) fail("$name twice")
            space()
            take(':')
            fields[name] = value(depth + 1)
        }
        return fields
    }

    private fun array(depth: Int): List<Any?> {
        val list = ArrayList<Any?>()
        items('[', ']') { list.add(value(depth + 1)) }
        return list
    }

    private inline fun items(
        open: Char,
        close: Char,
        item: () -> Unit,
    ) {
        take(open)
        space()
        if (next() != close) {
            while (true) {
                item()
                space()
                if (next() == close) break
                take(',')
            }
        }
        take(close)
    }

    private fun string(): String {
        take('"')
        val from = at
        while (next() != '"' && next() != '\\' && next() >= ' ') at++
        if (next() == '"') return text.substring(from, at++)
        val s = StringBuilder(text.substring(from, at))
        while (next() != '"') {
            val char = next()
            if (char < ' ') fail("a control character")
            at++
            s.append(if (char == '\\') escaped() else char)
        }
        at++
        return s.toString()
    }

    private fun escaped(): Char {
        val char = next()
        at++
        return when (char) {
            '"', '\\', '/' -> char
            'b' -> '\b'
            'f' -> '\u000C'
            'n' -> '\n'
            'r' -> '\r'
            't' -> '\t'
            'u' -> {
                val hex = text.drop(at, HEX)
                if (hex.length < HEX || hex.any { it !in '0'..'9' && it.lowercaseChar() !in 'a'..'f' }) fail("no \\u character")
                at += HEX
                hex.toInt(HEX_RADIX).toChar()
            }
            else -> fail("an unknown \\ character")
        }
    }

    private fun String.drop(
        from: Int,
        count: Int,
    ) = substring(from, minOf(from + count, length))
}

/** An object on one line. The values are String, Long, Boolean, null, or a [JsonText] that is ready. */
internal fun json(vararg fields: Pair<String, Any?>): JsonText =
    JsonText(fields.joinToString(",", "{", "}") { (name, value) -> "${quoted(name)}:${written(value)}" })

/** JSON that is written already. */
internal class JsonText(
    val text: String,
)

internal fun written(value: Any?): String =
    when (value) {
        null -> "null"
        is JsonText -> value.text
        is String -> quoted(value)
        is Long, is Boolean -> value.toString()
        else -> error("Cannot write ${value::class}")
    }

private const val SHORT = 0x20

private fun quoted(text: String): String =
    buildString(text.length + 2) {
        append('"')
        for (char in text) {
            when {
                char == '"' || char == '\\' -> append('\\').append(char)
                char == '\n' -> append("\\n")
                char == '\r' -> append("\\r")
                char == '\t' -> append("\\t")
                char.code < SHORT -> append("\\u").append(char.code.toString(16).padStart(4, '0'))
                else -> append(char)
            }
        }
        append('"')
    }
