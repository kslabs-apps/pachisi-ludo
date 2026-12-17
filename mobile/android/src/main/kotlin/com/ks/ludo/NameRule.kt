package com.ks.ludo

import java.text.BreakIterator
import java.util.Locale

/**
 * What a player's own name may hold: at most [MAX] characters as a person counts them. A Hindi syllable with
 * its vowel signs and joined letters is one, an emoji is one, and neither is ever cut in half.
 * [split] cuts a text into the characters Unicode sees; on a phone that is Android's own data.
 */
class NameRule(private val split: (String) -> List<String> = ::unicodeCharacters) {
    /** The text of the field after typing or pasting turned [old] into [new]: what does not fit is left out. */
    fun typed(old: String, new: String): String {
        val before = old.commonPrefixWith(new).length
        val after = old.commonSuffixWith(new).length.coerceAtMost(minOf(old.length, new.length) - before)
        val added = characters(allowed(new.substring(before, new.length - after)))
        for (count in added.size downTo 0) {
            val text = spaced(new.take(before) + added.take(count).joinToString("") + new.takeLast(after))
            if (fits(text)) return text
        }
        return first(spaced(allowed(new)))
    }

    /** A name to keep and show, or "" for none: the colour is used then. */
    fun clean(text: String): String = first(spaced(allowed(text))).trimEnd().takeIf { it.isVisible() }.orEmpty()

    /** [text] in characters as a person counts them: a joined letter (a virama and the next letter) is one. */
    fun characters(text: String): List<String> = split(text).fold(mutableListOf()) { result, next ->
        val last = result.lastOrNull()?.trimEnd(ZERO_WIDTH_JOINER)?.lastOrNull()
        if (last != null && last in VIRAMAS && next.first().isLetter()) result[result.lastIndex] += next else result += next
        result
    }

    private fun fits(text: String) = characters(text).let { all -> all.size <= MAX && all.none { it.length > LONGEST } }

    private fun first(text: String) = characters(text).filter { it.length <= LONGEST }.take(MAX).joinToString("")

    /** Without line breaks, control characters and the invisible ones that turn the direction of the text. */
    private fun allowed(text: String) = text.filterNot { char ->
        when (char.category) {
            CharCategory.CONTROL, CharCategory.LINE_SEPARATOR, CharCategory.PARAGRAPH_SEPARATOR -> true
            // The two joiners shape Hindi letters and hold an emoji together.
            CharCategory.FORMAT -> char != ZERO_WIDTH_JOINER && char != ZERO_WIDTH_NON_JOINER
            else -> false
        }
    }

    /** One space at a time and none in front; the one at the end may be followed by another word. */
    private fun spaced(text: String) = text.replace(SPACES, " ").trimStart()

    private fun String.isVisible() = any { it.category !in INVISIBLE && it != ZERO_WIDTH_JOINER && it != ZERO_WIDTH_NON_JOINER }

    companion object {
        const val MAX = 8

        /** The longest emoji in use have 15 code units; a letter under a pile of signs would leave its line. */
        private const val LONGEST = 16
        private const val ZERO_WIDTH_JOINER = '‍'
        private const val ZERO_WIDTH_NON_JOINER = '‌'

        /** The sign that joins two letters, in the Indian scripts that write them as one. */
        private const val VIRAMAS = "्্્୍్്"
        private val SPACES = Regex("\\p{Z}+")
        private val INVISIBLE = setOf(CharCategory.SPACE_SEPARATOR, CharCategory.NON_SPACING_MARK, CharCategory.ENCLOSING_MARK)

        private fun unicodeCharacters(text: String): List<String> {
            val breaks = BreakIterator.getCharacterInstance(Locale.ROOT).apply { setText(text) }
            return generateSequence(breaks.first()) { breaks.next().takeIf { it != BreakIterator.DONE } }
                .zipWithNext { from, to -> text.substring(from, to) }.toList()
        }
    }
}
