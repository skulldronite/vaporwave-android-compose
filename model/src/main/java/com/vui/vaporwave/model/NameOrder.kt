package com.vui.vaporwave.model

import java.text.Collator
import java.text.Normalizer
import java.util.Locale

private const val ASCII_LIMIT = 0x80

/**
 * Sorts by name the way [locale]'s language expects, ignoring case and accents: "Éclair" sits with
 * the E's rather than after "Zebra". The collation keys are made once per item, not once per
 * comparison, which is what keeps a long list quick. Equal names keep their incoming order.
 */
fun <T> Iterable<T>.sortedByName(
    locale: Locale = Locale.getDefault(),
    name: (T) -> String,
): List<T> {
    val collator = Collator.getInstance(locale).apply { strength = Collator.PRIMARY }
    return map { collator.getCollationKey(name(it)) to it }
        .sortedWith(compareBy { it.first })
        .map { it.second }
}

/** The letter [label] is filed under in an A-Z index: its first letter without any accent, or '#' for anything else. */
fun nameInitial(label: String): Char {
    val first = label.firstOrNull() ?: return '#'
    val base = Normalizer.normalize(first.toString(), Normalizer.Form.NFD).first().uppercaseChar()
    return if (base in 'A'..'Z') base else '#'
}

/** [text] in lower case and without accents, so what a person types matches a name whatever its capitals or accents. */
fun searchKey(text: String): String {
    if (text.all { it.code < ASCII_LIMIT }) return text.lowercase(Locale.ROOT)
    return Normalizer
        .normalize(text, Normalizer.Form.NFD)
        .filterNot { Character.getType(it) == Character.NON_SPACING_MARK.toInt() }
        .lowercase(Locale.ROOT)
}

/** What makes two artist names the same artist: their spelling without surrounding spaces or letter case. */
fun artistKey(artist: String): String = artist.trim().lowercase(Locale.ROOT)

/** The spelling that occurs most often in the non-empty [names]; on a tie, the one met first. */
fun mostCommonSpelling(names: Iterable<String>): String {
    val counts = LinkedHashMap<String, Int>()
    for (name in names) counts[name] = (counts[name] ?: 0) + 1
    return counts.maxBy { it.value }.key
}
