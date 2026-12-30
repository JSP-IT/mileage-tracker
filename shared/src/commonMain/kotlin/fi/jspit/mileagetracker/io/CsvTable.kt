package fi.jspit.mileagetracker.io

/** One row of a CSV file, and the line of the file on which it begins. */
data class CsvRow(
    val line: Int,
    val cells: List<String>,
)

/** The rows of a CSV file as text. The first one has the names of the columns. */
class CsvTable private constructor(
    private val text: String,
    val delimiter: Char,
    val header: List<String>,
    val rows: List<CsvRow>,
) {
    /** The same file read with another delimiter, or null if it cannot be. */
    fun with(delimiter: Char): CsvTable? = (parse(text, delimiter) as? Result.Good)?.table

    /** Why nothing can be read from a file. */
    enum class Problem { TOO_LARGE, NOT_TEXT, EMPTY, TOO_MANY_ROWS, OPEN_QUOTE }

    sealed interface Result {
        data class Good(
            val table: CsvTable,
        ) : Result

        data class Bad(
            val problem: Problem,
        ) : Result
    }

    companion object {
        const val MAX_BYTES = 5_000_000
        const val MAX_ROWS = 10_000
        private const val MAX_COLUMNS = 100
        val DELIMITERS = listOf(';', ',', '\t')

        fun read(file: ByteArray): Result {
            if (file.size > MAX_BYTES) return Result.Bad(Problem.TOO_LARGE)
            val text = decode(file).removePrefix("\uFEFF")
            // UTF-16 and files that are not text have zeros.
            if ('\u0000' in text) return Result.Bad(Problem.NOT_TEXT)
            // The delimiter with which the most columns are known, or else the one that makes the most columns.
            val delimiter =
                DELIMITERS.maxWith(
                    compareBy<Char>(
                        { d -> headerOf(text, d).count { CsvColumn.of(it) != null } },
                        { d -> headerOf(text, d).size },
                    ),
                )
            return parse(text, delimiter)
        }

        /** UTF-8, or else the Western European encoding of Windows, in which Excel saves a plain CSV. */
        private fun decode(file: ByteArray): String =
            try {
                file.decodeToString(throwOnInvalidSequence = true)
            } catch (_: CharacterCodingException) {
                buildString(file.size) {
                    for (byte in file) {
                        val code = byte.toInt() and BYTE
                        append(if (code in WINDOWS_FROM until WINDOWS_FROM + WINDOWS.length) WINDOWS[code - WINDOWS_FROM] else code.toChar())
                    }
                }
            }

        private const val BYTE = 0xFF
        private const val WINDOWS_FROM = 0x80
        private const val WINDOWS =
            "\u20AC\u0081\u201A\u0192\u201E\u2026\u2020\u2021\u02C6\u2030\u0160\u2039\u0152\u008D\u017D\u008F" +
                "\u0090\u2018\u2019\u201C\u201D\u2022\u2013\u2014\u02DC\u2122\u0161\u203A\u0153\u009D\u017E\u0178"

        private fun headerOf(
            text: String,
            delimiter: Char,
        ): List<String> =
            try {
                records(text, delimiter).firstOrNull()?.cells.orEmpty()
            } catch (_: OpenQuoteException) {
                emptyList()
            }

        private fun parse(
            text: String,
            delimiter: Char,
        ): Result {
            val rows = ArrayList<CsvRow>()
            try {
                for (row in records(text, delimiter)) {
                    if (row.cells.all { it.isBlank() }) continue
                    if (row.cells.size > MAX_COLUMNS) return Result.Bad(Problem.NOT_TEXT)
                    if (rows.size > MAX_ROWS) return Result.Bad(Problem.TOO_MANY_ROWS)
                    rows += row
                }
            } catch (_: OpenQuoteException) {
                return Result.Bad(Problem.OPEN_QUOTE)
            }
            if (rows.isEmpty()) return Result.Bad(Problem.EMPTY)
            return Result.Good(CsvTable(text, delimiter, rows.first().cells.map { it.trim() }, rows.drop(1)))
        }

        private class OpenQuoteException : Exception("A quotation mark is not closed")

        /** RFC 4180: a cell in quotation marks can have delimiters, line breaks and doubled quotation marks. */
        private fun records(
            text: String,
            delimiter: Char,
        ): Sequence<CsvRow> =
            sequence {
                var at = 0
                var line = 1
                while (at < text.length) {
                    val from = line
                    val cells = ArrayList<String>()
                    val cell = StringBuilder()
                    var quoted = false
                    while (true) {
                        val char = text.getOrNull(at++)
                        if (char == null && quoted) throw OpenQuoteException()
                        if (char == '\n') line++
                        when {
                            quoted && char == '"' ->
                                if (text.getOrNull(at) == '"') {
                                    cell.append('"')
                                    at++
                                } else {
                                    quoted = false
                                }
                            quoted -> cell.append(char)
                            char == '"' && cell.isBlank() -> {
                                cell.clear()
                                quoted = true
                            }
                            char == '\r' && text.getOrNull(at) == '\n' -> Unit
                            char == delimiter || char == '\n' || char == null -> {
                                cells += cell.toString()
                                cell.clear()
                                if (char != delimiter) break
                            }
                            else -> cell.append(char)
                        }
                    }
                    yield(CsvRow(from, cells))
                }
            }
    }
}
