package com.mobilador.ff.domain.profile

/**
 * JSON mínimo (objeto, array, string, número, booleano, null) para exportar/importar
 * perfis sem depender de biblioteca de serialização nem de org.json (que só existe
 * no Android). Rejeita entrada malformada com [IllegalArgumentException].
 */
internal object MiniJson {
    private const val MAX_DEPTH = 32
    const val MAX_INPUT_LENGTH = 512 * 1024

    fun stringify(value: Any?): String = StringBuilder().also { write(it, value) }.toString()

    fun parse(text: String): Any? {
        require(text.length <= MAX_INPUT_LENGTH) { "arquivo grande demais" }
        val p = Parser(text)
        p.skipWs()
        val v = p.value(0)
        p.skipWs()
        require(p.pos == text.length) { "conteúdo extra após o JSON na posição ${p.pos}" }
        return v
    }

    private fun write(sb: StringBuilder, value: Any?) {
        when (value) {
            null -> sb.append("null")
            is String -> writeString(sb, value)
            is Boolean -> sb.append(value)
            is Int, is Long -> sb.append(value)
            is Float -> sb.append(if (value.isFinite()) value.toString() else "0")
            is Double -> sb.append(if (value.isFinite()) value.toString() else "0")
            is Map<*, *> -> {
                sb.append('{')
                var first = true
                for ((k, v) in value) {
                    if (!first) sb.append(',')
                    first = false
                    writeString(sb, k.toString())
                    sb.append(':')
                    write(sb, v)
                }
                sb.append('}')
            }
            is List<*> -> {
                sb.append('[')
                value.forEachIndexed { i, v ->
                    if (i > 0) sb.append(',')
                    write(sb, v)
                }
                sb.append(']')
            }
            else -> writeString(sb, value.toString())
        }
    }

    private fun writeString(sb: StringBuilder, s: String) {
        sb.append('"')
        for (ch in s) {
            when (ch) {
                '"' -> sb.append("\\\"")
                '\\' -> sb.append("\\\\")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                '\b' -> sb.append("\\b")
                '\u000C' -> sb.append("\\f")
                else -> if (ch < ' ') sb.append("\\u%04x".format(ch.code)) else sb.append(ch)
            }
        }
        sb.append('"')
    }

    private class Parser(val s: String) {
        var pos = 0

        fun skipWs() {
            while (pos < s.length && s[pos].isWhitespace()) pos++
        }

        fun value(depth: Int): Any? {
            require(depth <= MAX_DEPTH) { "aninhamento profundo demais" }
            skipWs()
            require(pos < s.length) { "fim inesperado" }
            return when (val c = s[pos]) {
                '{' -> obj(depth)
                '[' -> arr(depth)
                '"' -> str()
                't' -> literal("true", true)
                'f' -> literal("false", false)
                'n' -> literal("null", null)
                else -> if (c == '-' || c.isDigit()) num() else throw IllegalArgumentException("caractere inesperado '$c' na posição $pos")
            }
        }

        private fun obj(depth: Int): Map<String, Any?> {
            pos++ // {
            val map = LinkedHashMap<String, Any?>()
            skipWs()
            if (peek() == '}') { pos++; return map }
            while (true) {
                skipWs()
                require(peek() == '"') { "chave esperada na posição $pos" }
                val key = str()
                skipWs()
                expect(':')
                map[key] = value(depth + 1)
                skipWs()
                when (next()) {
                    ',' -> continue
                    '}' -> return map
                    else -> throw IllegalArgumentException("',' ou '}' esperado na posição ${pos - 1}")
                }
            }
        }

        private fun arr(depth: Int): List<Any?> {
            pos++ // [
            val list = ArrayList<Any?>()
            skipWs()
            if (peek() == ']') { pos++; return list }
            while (true) {
                list += value(depth + 1)
                skipWs()
                when (next()) {
                    ',' -> continue
                    ']' -> return list
                    else -> throw IllegalArgumentException("',' ou ']' esperado na posição ${pos - 1}")
                }
            }
        }

        private fun str(): String {
            expect('"')
            val sb = StringBuilder()
            while (true) {
                require(pos < s.length) { "string não terminada" }
                val c = s[pos++]
                when {
                    c == '"' -> return sb.toString()
                    c == '\\' -> {
                        require(pos < s.length) { "escape incompleto" }
                        when (val e = s[pos++]) {
                            '"' -> sb.append('"')
                            '\\' -> sb.append('\\')
                            '/' -> sb.append('/')
                            'b' -> sb.append('\b')
                            'f' -> sb.append('\u000C')
                            'n' -> sb.append('\n')
                            'r' -> sb.append('\r')
                            't' -> sb.append('\t')
                            'u' -> {
                                require(pos + 4 <= s.length) { "escape \\u incompleto" }
                                val hex = s.substring(pos, pos + 4)
                                sb.append(hex.toIntOrNull(16)?.toChar() ?: throw IllegalArgumentException("escape \\u inválido"))
                                pos += 4
                            }
                            else -> throw IllegalArgumentException("escape inválido \\$e")
                        }
                    }
                    c < ' ' -> throw IllegalArgumentException("caractere de controle em string")
                    else -> sb.append(c)
                }
            }
        }

        private fun num(): Double {
            val start = pos
            if (peek() == '-') pos++
            while (pos < s.length && (s[pos].isDigit() || s[pos] in ".eE+-")) pos++
            return s.substring(start, pos).toDoubleOrNull()?.takeIf { it.isFinite() }
                ?: throw IllegalArgumentException("número inválido na posição $start")
        }

        private fun literal(word: String, v: Any?): Any? {
            require(s.startsWith(word, pos)) { "literal inválido na posição $pos" }
            pos += word.length
            return v
        }

        private fun peek(): Char? = if (pos < s.length) s[pos] else null
        private fun next(): Char? = if (pos < s.length) s[pos++] else null
        private fun expect(c: Char) {
            require(peek() == c) { "'$c' esperado na posição $pos" }
            pos++
        }
    }
}
