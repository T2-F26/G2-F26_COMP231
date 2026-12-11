package com.example.medclock.data

/**
 * Tiny tab/newline-delimited codec used to persist lists of records as one string.
 * Fields are escaped, so user text (doctor names, notes) can safely contain tabs,
 * new lines or backslashes. Avoids org.json, which is not available in JVM unit tests.
 */
internal object RecordCodec {
    private const val FIELD_SEPARATOR = '\t'
    private const val RECORD_SEPARATOR = '\n'

    fun encode(records: List<List<String>>): String =
        records.joinToString(RECORD_SEPARATOR.toString()) { fields ->
            fields.joinToString(FIELD_SEPARATOR.toString()) { escape(it) }
        }

    fun decode(text: String?): List<List<String>> {
        if (text.isNullOrEmpty()) return emptyList()
        return text.split(RECORD_SEPARATOR)
            .filter { it.isNotEmpty() }
            .map { line -> line.split(FIELD_SEPARATOR).map { unescape(it) } }
    }

    private fun escape(value: String): String = buildString {
        for (c in value) {
            when (c) {
                '\\' -> append("\\\\")
                '\t' -> append("\\t")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                else -> append(c)
            }
        }
    }

    private fun unescape(value: String): String = buildString {
        var i = 0
        while (i < value.length) {
            val c = value[i]
            if (c == '\\' && i + 1 < value.length) {
                when (value[i + 1]) {
                    't' -> append('\t')
                    'n' -> append('\n')
                    'r' -> append('\r')
                    else -> append(value[i + 1])
                }
                i += 2
            } else {
                append(c)
                i++
            }
        }
    }
}
