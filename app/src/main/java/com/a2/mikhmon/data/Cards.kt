package com.a2.mikhmon.data

/** One card as the shop knows it, merged with whatever the router says. */
data class CardItem(
    val code: String,
    val pkg: Pkg?,
    val usedBytes: Long,
    val limitBytes: Long,
    val disabled: Boolean,
    val customerName: String? = null,
    val customerPhone: String? = null
) {
    val state: CardState
        get() = when {
            disabled -> CardState.DISABLED
            usedBytes > 0 -> CardState.USED
            else -> CardState.NEW
        }
}

enum class CardState { NEW, USED, DISABLED }

/** What the random part of a code is made of. */
enum class CodeCharset(val key: String, val label: String, val alphabet: String) {
    DIGITS("digits", "أرقام", "0123456789"),
    LETTERS("letters", "حروف", "ABCDEFGHIJKLMNOPQRSTUVWXYZ"),
    BOTH("both", "أرقام وحروف", "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZ"),
    CLEAN("clean", "بدون المتلخبط", "23456789ABCDEFGHJKMNPQRSTUVWXYZ");

    companion object {
        fun of(key: String?): CodeCharset = values().firstOrNull { it.key == key } ?: CLEAN
    }
}

object CodeGen {

    fun code(prefix: String, length: Int, charset: CodeCharset = CodeCharset.CLEAN): String {
        val body = StringBuilder()
        val random = java.security.SecureRandom()
        repeat(length) { body.append(charset.alphabet[random.nextInt(charset.alphabet.length)]) }
        return prefix + body
    }

    /** Codes in a batch are always different from each other. */
    fun batch(
        prefix: String,
        length: Int,
        count: Int,
        charset: CodeCharset = CodeCharset.CLEAN
    ): List<String> {
        val seen = LinkedHashSet<String>()
        var guard = 0
        while (seen.size < count && guard < count * 200) {
            seen.add(code(prefix, length, charset))
            guard++
        }
        return seen.toList()
    }
}
