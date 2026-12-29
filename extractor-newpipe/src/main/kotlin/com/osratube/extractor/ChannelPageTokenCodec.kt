package com.osratube.extractor

import com.osratube.core.extractor.StalePageTokenException
import java.util.Base64
import org.schabi.newpipe.extractor.Page
import org.schabi.newpipe.extractor.linkhandler.ListLinkHandler

/**
 * Explicit, versioned JSON encoding for persistent page tokens.
 * Fields: source type, Tab/Uulf handler data, and Page (url, id, ids, cookies, body as Base64).
 */
object ChannelPageTokenCodec {

    private const val VERSION = 1

    fun encode(source: ChannelVideoSource): String {
        val sb = StringBuilder()
        sb.append("{\"v\":").append(VERSION).append(",\"type\":")
        when (source) {
            is ChannelVideoSource.Tab -> {
                sb.append("\"tab\",\"tab\":{")
                appendField(sb, "originalUrl", source.tab.originalUrl, first = true)
                appendField(sb, "url", source.tab.url)
                appendField(sb, "id", source.tab.id)
                sb.append(",\"contentFilters\":[")
                source.tab.contentFilters.orEmpty().forEachIndexed { index, value ->
                    if (index > 0) sb.append(',')
                    appendString(sb, value)
                }
                sb.append(']')
                appendNullableField(sb, "sortFilter", source.tab.sortFilter)
                sb.append("},\"page\":")
                appendPage(sb, source.nextPage)
            }
            is ChannelVideoSource.Uulf -> {
                sb.append("\"uulf\",\"uulfUrl\":")
                appendNullableString(sb, source.url)
                sb.append(",\"page\":")
                appendPage(sb, source.nextPage)
            }
        }
        sb.append('}')
        return sb.toString()
    }

    fun decode(token: String): ChannelVideoSource {
        return try {
            val root = JsonReader(token).parse() as? Map<*, *>
                ?: throw StalePageTokenException("Page token root is not an object")
            val version = (root["v"] as? Number)?.toInt()
                ?: throw StalePageTokenException("Page token has no version")
            if (version != VERSION) {
                throw StalePageTokenException("Unsupported page token version: $version")
            }
            when (root["type"]) {
                "tab" -> {
                    val tab = root["tab"] as? Map<*, *>
                        ?: throw StalePageTokenException("Missing tab handler")
                    val handler = ListLinkHandler(
                        tab["originalUrl"] as? String ?: "",
                        tab["url"] as? String ?: "",
                        tab["id"] as? String ?: "",
                        (tab["contentFilters"] as? List<*>)?.mapNotNull { it as? String }.orEmpty(),
                        tab["sortFilter"] as? String ?: ""
                    )
                    val page = readPage(root["page"])
                    ChannelVideoSource.Tab(handler, page)
                }
                "uulf" -> {
                    val url = root["uulfUrl"] as? String
                        ?: throw StalePageTokenException("Missing Uulf url")
                    ChannelVideoSource.Uulf(url, readPage(root["page"]))
                }
                else -> throw StalePageTokenException("Unknown page token source type")
            }
        } catch (e: StalePageTokenException) {
            throw e
        } catch (e: Exception) {
            throw StalePageTokenException("Could not parse page token", e)
        }
    }

    private fun readPage(value: Any?): Page {
        val page = value as? Map<*, *> ?: throw StalePageTokenException("Missing Page object")
        val url = page["url"] as? String
        val id = page["id"] as? String
        val ids = (page["ids"] as? List<*>)?.mapNotNull { it as? String }
        val cookiesMap = page["cookies"] as? Map<*, *>
        val cookies = cookiesMap?.entries?.associate { (k, v) ->
            (k as? String).orEmpty() to (v as? String).orEmpty()
        }
        val body = (page["body_b64"] as? String)?.let {
            try {
                Base64.getDecoder().decode(it)
            } catch (e: Exception) {
                throw StalePageTokenException("Invalid Page body base64", e)
            }
        }
        return Page(url, id, ids, cookies, body)
    }

    private fun appendPage(sb: StringBuilder, page: Page) {
        sb.append('{')
        appendNullableField(sb, "url", page.url, first = true)
        appendNullableField(sb, "id", page.id)
        sb.append(",\"ids\":")
        if (page.ids == null) sb.append("null") else {
            sb.append('[')
            page.ids.forEachIndexed { index, value ->
                if (index > 0) sb.append(',')
                appendString(sb, value)
            }
            sb.append(']')
        }
        sb.append(",\"cookies\":")
        if (page.cookies == null) sb.append("null") else {
            sb.append('{')
            var first = true
            page.cookies.forEach { (k, v) ->
                if (!first) sb.append(',')
                first = false
                appendString(sb, k)
                sb.append(':')
                appendString(sb, v)
            }
            sb.append('}')
        }
        sb.append(",\"body_b64\":")
        if (page.body == null) sb.append("null") else {
            appendString(sb, Base64.getEncoder().encodeToString(page.body))
        }
        sb.append('}')
    }

    private fun appendField(sb: StringBuilder, name: String, value: String?, first: Boolean = false) {
        if (!first) sb.append(',')
        appendString(sb, name)
        sb.append(':')
        appendNullableString(sb, value)
    }

    private fun appendNullableField(sb: StringBuilder, name: String, value: String?, first: Boolean = false) {
        if (!first) sb.append(',')
        appendString(sb, name)
        sb.append(':')
        appendNullableString(sb, value)
    }

    private fun appendNullableString(sb: StringBuilder, value: String?) {
        if (value == null) sb.append("null") else appendString(sb, value)
    }

    private fun appendString(sb: StringBuilder, value: String) {
        sb.append('"')
        for (ch in value) {
            when (ch) {
                '"' -> sb.append("\\\"")
                '\\' -> sb.append("\\\\")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                '\b' -> sb.append("\\b")
                '\u000C' -> sb.append("\\f")
                else -> if (ch < ' ') {
                    sb.append("\\u")
                    sb.append(ch.code.toString(16).padStart(4, '0'))
                } else {
                    sb.append(ch)
                }
            }
        }
        sb.append('"')
    }

    private class JsonReader(private val text: String) {
        private var index = 0

        fun parse(): Any? {
            skipWhitespace()
            val value = parseValue()
            skipWhitespace()
            if (index != text.length) error("Trailing characters at $index")
            return value
        }

        private fun parseValue(): Any? {
            skipWhitespace()
            if (index >= text.length) error("Unexpected end of JSON")
            return when (val c = text[index]) {
                '{' -> parseObject()
                '[' -> parseArray()
                '"' -> parseString()
                't' -> { expect("true"); true }
                'f' -> { expect("false"); false }
                'n' -> { expect("null"); null }
                '-', in '0'..'9' -> parseNumber()
                else -> error("Unexpected char '$c' at $index")
            }
        }

        private fun parseObject(): Map<String, Any?> {
            expect("{")
            val map = linkedMapOf<String, Any?>()
            skipWhitespace()
            if (peek('}')) { index++; return map }
            while (true) {
                skipWhitespace()
                val key = parseString()
                skipWhitespace()
                expect(":")
                map[key] = parseValue()
                skipWhitespace()
                when {
                    peek(',') -> index++
                    peek('}') -> { index++; return map }
                    else -> error("Expected ',' or '}' at $index")
                }
            }
        }

        private fun parseArray(): List<Any?> {
            expect("[")
            val list = mutableListOf<Any?>()
            skipWhitespace()
            if (peek(']')) { index++; return list }
            while (true) {
                list.add(parseValue())
                skipWhitespace()
                when {
                    peek(',') -> index++
                    peek(']') -> { index++; return list }
                    else -> error("Expected ',' or ']' at $index")
                }
            }
        }

        private fun parseString(): String {
            expect("\"")
            val sb = StringBuilder()
            while (index < text.length) {
                val c = text[index++]
                when (c) {
                    '"' -> return sb.toString()
                    '\\' -> {
                        if (index >= text.length) error("Bad escape")
                        when (val e = text[index++]) {
                            '"' -> sb.append('"')
                            '\\' -> sb.append('\\')
                            '/' -> sb.append('/')
                            'b' -> sb.append('\b')
                            'f' -> sb.append('\u000C')
                            'n' -> sb.append('\n')
                            'r' -> sb.append('\r')
                            't' -> sb.append('\t')
                            'u' -> {
                                if (index + 4 > text.length) error("Bad unicode escape")
                                val hex = text.substring(index, index + 4)
                                index += 4
                                sb.append(hex.toInt(16).toChar())
                            }
                            else -> error("Unknown escape '$e'")
                        }
                    }
                    else -> sb.append(c)
                }
            }
            error("Unterminated string")
        }

        private fun parseNumber(): Number {
            val start = index
            if (peek('-')) index++
            while (index < text.length && text[index].isDigit()) index++
            var isFloat = false
            if (index < text.length && text[index] == '.') {
                isFloat = true
                index++
                while (index < text.length && text[index].isDigit()) index++
            }
            if (index < text.length && (text[index] == 'e' || text[index] == 'E')) {
                isFloat = true
                index++
                if (index < text.length && (text[index] == '+' || text[index] == '-')) index++
                while (index < text.length && text[index].isDigit()) index++
            }
            val raw = text.substring(start, index)
            return if (isFloat) raw.toDouble() else raw.toLong()
        }

        private fun expect(value: String) {
            if (!text.startsWith(value, index)) error("Expected '$value' at $index")
            index += value.length
        }

        private fun peek(c: Char): Boolean = index < text.length && text[index] == c

        private fun skipWhitespace() {
            while (index < text.length && text[index].isWhitespace()) index++
        }
    }
}
