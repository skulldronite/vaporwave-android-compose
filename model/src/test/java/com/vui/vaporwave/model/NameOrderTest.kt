package com.vui.vaporwave.model

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Locale

class NameOrderTest {
    @Test
    fun accentsAndCaseDoNotMoveANameAwayFromItsLetter() {
        val sorted = listOf("Zebra", "\u00c9clair", "apple", "Banana").sortedByName(Locale.ENGLISH) { it }

        assertEquals(listOf("apple", "Banana", "\u00c9clair", "Zebra"), sorted)
    }

    @Test
    fun equalNamesKeepTheirIncomingOrder() {
        val sorted = listOf("Eclair", "\u00c9clair", "eclair").sortedByName(Locale.ENGLISH) { it }

        assertEquals(listOf("Eclair", "\u00c9clair", "eclair"), sorted)
    }

    @Test
    fun theLanguageDecidesWhereALetterBelongs() {
        // Swedish files "\u00e4" after "z"; English files it with "a".
        val names = listOf("\u00e4pple", "zebra", "apple")

        assertEquals("zebra", names.sortedByName(Locale.ENGLISH) { it }.last())
        assertEquals(listOf("apple", "zebra", "\u00e4pple"), names.sortedByName(Locale.forLanguageTag("sv")) { it })
    }

    @Test
    fun anAccentedInitialIsFiledUnderItsLetter() {
        assertEquals('E', nameInitial("\u00c9clair"))
        assertEquals('N', nameInitial("\u00f1and\u00fa"))
        assertEquals('Z', nameInitial("zebra"))
    }

    @Test
    fun anythingThatIsNotALatinLetterIsFiledUnderHash() {
        assertEquals('#', nameInitial("1999"))
        assertEquals('#', nameInitial(""))
        assertEquals('#', nameInitial("\u00df"))
        assertEquals('#', nameInitial("\u65e5\u672c"))
        assertEquals('#', nameInitial("(What's the story)"))
    }

    @Test
    fun aSearchKeyIgnoresCaseAndAccents() {
        assertEquals("eclair", searchKey("\u00c9clair"))
        assertEquals("nandu", searchKey("\u00d1and\u00fa"))
        assertEquals("abc 123", searchKey("ABC 123"))
        assertEquals("\u65e5\u672c", searchKey("\u65e5\u672c"))
    }

    @Test
    fun artistsAreTheSameWhateverTheirLetterCaseOrSurroundingSpaces() {
        assertEquals(artistKey("AC/DC"), artistKey(" ac/dc "))
        assertEquals(artistKey("Ac/Dc"), artistKey("AC/DC"))
    }

    @Test
    fun theMostCommonSpellingWinsAndTheFirstWinsATie() {
        assertEquals("Rock", mostCommonSpelling(listOf("rock", "Rock", "Rock")))
        assertEquals("rock", mostCommonSpelling(listOf("rock", "Rock")))
    }
}
