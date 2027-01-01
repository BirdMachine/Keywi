package com.dessalines.thumbkey.inlineformat

/** Mathematical sans-serif Unicode alphabets, not semantic rich-text formatting. */
enum class InlineFormatStyle(
    val label: String,
    private val upper: Int,
    private val lower: Int,
    private val digit: Int?,
) {
    BOLD("Bold", 0x1D5D4, 0x1D5EE, 0x1D7EC),
    ITALIC("Italic", 0x1D608, 0x1D622, null),
    BOLD_ITALIC("Bold italic", 0x1D63C, 0x1D656, null);

    fun format(text: CharSequence): String = buildString {
        text.forEach { c ->
            val cp = when (c) {
                in 'A'..'Z' -> upper + (c - 'A')
                in 'a'..'z' -> lower + (c - 'a')
                in '0'..'9' -> digit?.plus(c - '0')
                else -> null
            }
            if (cp == null) append(c) else append(String(Character.toChars(cp)))
        }
    }

    val preview: String get() = format(label)
}
