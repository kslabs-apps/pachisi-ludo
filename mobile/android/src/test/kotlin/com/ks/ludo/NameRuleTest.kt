package com.ks.ludo

import org.junit.Assert.assertEquals
import org.junit.Test

class NameRuleTest {
    /** Java 17's own character breaks know no emoji, unlike a phone's; its regular expressions do. */
    private val rule = NameRule { text -> Regex("\\X").findAll(text).map { it.value }.toList() }

    private val family = "👨‍👩‍👧"

    @Test fun `eight characters and no more`() {
        assertEquals("Priyanka", rule.clean("Priyanka"))
        assertEquals("Alexandr", rule.clean("Alexandria"))
    }

    @Test fun `a Hindi syllable is one character and stays whole`() {
        assertEquals(listOf("श्री", "नि", "वा", "स"), rule.characters("श्रीनिवास"))
        assertEquals(listOf("क्षि", "ति", "ज"), rule.characters("क्षितिज"))
        assertEquals("कि".repeat(8), rule.clean("कि".repeat(9)))
        assertEquals("क".repeat(7) + "स्त्री", rule.clean("क".repeat(7) + "स्त्री" + "य"))
        // The default, as on a phone.
        assertEquals("कि".repeat(8), NameRule().clean("कि".repeat(9)))
    }

    @Test fun `an emoji is one character and stays whole`() {
        for (emoji in listOf(family, "👍🏽", "🇮🇳", "❤️", "👩🏽‍❤️‍💋‍👩🏾")) {
            assertEquals(listOf(emoji), rule.characters(emoji))
            assertEquals(emoji.repeat(8), rule.clean(emoji.repeat(9)))
        }
    }

    @Test fun `spaces are trimmed and collapsed`() {
        assertEquals("Ma Li", rule.clean("  Ma  　 Li  "))
        assertEquals("", rule.clean("   "))
        assertEquals("a b c d", rule.clean("a b c d e"))
    }

    @Test fun `line breaks, control and direction characters are dropped`() {
        assertEquals("AmitJi", rule.clean("Am\u0000it\r\n Ji\u0007"))
        assertEquals("Amit", rule.clean("‮Am⁦i‏t⁩‬﻿"))
        assertEquals("%1\$s %n", rule.clean("%1\$s %n"))
    }

    @Test fun `a name nobody could see is none`() {
        assertEquals("", rule.clean("‍"))
        assertEquals("", rule.clean(" ‌́"))
    }

    @Test fun `a letter under a pile of signs is left out`() {
        assertEquals("ab", rule.clean("a" + "x" + "́".repeat(500) + "b"))
    }

    @Test fun `typing more than fits changes nothing`() {
        assertEquals("Priyanka", rule.typed("Priyanka", "Priyankas"))
        assertEquals("Priyanka", rule.typed("Priyanka", "PriXyanka"))
        assertEquals("क".repeat(8), rule.typed("क".repeat(8), "क".repeat(9)))
        // A vowel sign belongs to the last letter, so it still fits.
        assertEquals("क".repeat(7) + "कि", rule.typed("क".repeat(8), "क".repeat(7) + "कि"))
        assertEquals(family.repeat(8), rule.typed(family.repeat(8), family.repeat(8) + "a"))
    }

    @Test fun `of a paste what fits goes in`() {
        assertEquals("Alexandr", rule.typed("", "Alexandria\nthe Great"))
        assertEquals("AmabcitJ", rule.typed("AmitJ", "AmabcdefitJ"))
        assertEquals("a" + family.repeat(7), rule.typed("a", "a" + family.repeat(9)))
    }

    @Test fun `a space may be typed before the next word, and everything deleted`() {
        assertEquals("Ma ", rule.typed("Ma", "Ma "))
        assertEquals("Ma ", rule.typed("Ma ", "Ma  "))
        assertEquals("", rule.typed("", " "))
        assertEquals("", rule.typed("Priyanka", ""))
        assertEquals("Priyank", rule.typed("Priyanka", "Priyank"))
    }
}
