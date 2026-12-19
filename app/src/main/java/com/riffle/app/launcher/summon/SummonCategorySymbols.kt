package com.riffle.app.launcher.summon

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/** Whether a category made from a store category wears that category's symbol (Summon's "Category symbols"). */
internal val LocalSummonCategorySymbols = staticCompositionLocalOf { true }

private const val CATEGORY_ID_PREFIX = "category-"
private const val VIEWPORT = 24f

/** The store category a collection with [collectionId] was made from, in lower case; null for any other. */
internal fun summonCategoryKey(collectionId: String): String? =
    collectionId.takeIf { it.startsWith(CATEGORY_ID_PREFIX) }?.removePrefix(CATEGORY_ID_PREFIX)?.lowercase()

/**
 * The category a collection called [name] is about, going by its name alone ("Games", "My music"): any word of it
 * that names a category. Null when no word does.
 */
internal fun summonCategoryNamed(name: String): String? =
    name.lowercase().split(WORD_BREAK).firstNotNullOfOrNull { NAMES[it] }

/**
 * The symbol for a collection: the store category it was made from, else the category its [name] says it is about.
 * A category and a collection of the user's own are the same thing here. Null when neither names one.
 */
internal fun summonCategorySymbol(
    collectionId: String,
    name: String,
): ImageVector? {
    val key = summonCategoryKey(collectionId)?.takeIf { it in SYMBOLS } ?: summonCategoryNamed(name)
    return key?.let { SYMBOLS[it] }
}

/** The store categories that have a symbol, for tests. */
internal val SUMMON_SYMBOL_CATEGORIES: Set<String> get() = SYMBOLS.keys

private val WORD_BREAK = Regex("[^\\p{L}]+")

/** The words that name each category. */
private val NAMES: Map<String, String> =
    mapOf(
        "game" to listOf("game", "games", "gaming"),
        "social" to listOf("social", "chat", "chats", "messaging", "messages", "friends", "people"),
        "productivity" to listOf("productivity", "work", "office", "business", "tools"),
        "audio" to listOf("audio", "music", "podcasts", "radio"),
        "video" to listOf("video", "videos", "movies", "films", "tv", "streaming"),
        "image" to listOf("image", "images", "photo", "photos", "photography", "camera", "gallery"),
        "news" to listOf("news", "reading", "books", "magazines"),
        "maps" to listOf("maps", "navigation", "travel", "transport"),
        "other" to listOf("other", "misc", "miscellaneous"),
    ).flatMap { (key, words) -> words.map { it to key } }.toMap()

private fun symbol(
    name: String,
    path: String,
): ImageVector =
    ImageVector
        .Builder(name, 24.dp, 24.dp, VIEWPORT, VIEWPORT)
        .addPath(pathData = addPathNodes(path), fill = SolidColor(Color.Black))
        .build()

// Material's filled glyphs, as path data: the app ships only the core icon set, which has none of these.
private const val GAME =
    "M21 6H3c-1.1 0-2 .9-2 2v8c0 1.1.9 2 2 2h18c1.1 0 2-.9 2-2V8c0-1.1-.9-2-2-2zm-10 7H8v3H6v-3H3v-2h3V8h2v3h3v2z" +
        "m4.5 2c-.83 0-1.5-.67-1.5-1.5s.67-1.5 1.5-1.5 1.5.67 1.5 1.5-.67 1.5-1.5 1.5z" +
        "m4-3c-.83 0-1.5-.67-1.5-1.5S18.67 9 19.5 9s1.5.67 1.5 1.5-.67 1.5-1.5 1.5z"
private const val SOCIAL =
    "M21 6h-2v9H6v2c0 .55.45 1 1 1h11l4 4V7c0-.55-.45-1-1-1z" +
        "m-4 6V3c0-.55-.45-1-1-1H3c-.55 0-1 .45-1 1v14l4-4h10c.55 0 1-.45 1-1z"
private const val PRODUCTIVITY =
    "M20 6h-4V4c0-1.11-.89-2-2-2h-4c-1.11 0-2 .89-2 2v2H4c-1.11 0-1.99.89-1.99 2L2 19c0 1.11.89 2 2 2h16" +
        "c1.11 0 2-.89 2-2V8c0-1.11-.89-2-2-2zm-6 0h-4V4h4v2z"
private const val AUDIO =
    "M12 3v10.55c-.59-.34-1.27-.55-2-.55-2.21 0-4 1.79-4 4s1.79 4 4 4 4-1.79 4-4V7h4V3h-6z"
private const val VIDEO =
    "M17 10.5V7c0-.55-.45-1-1-1H4c-.55 0-1 .45-1 1v10c0 .55.45 1 1 1h12c.55 0 1-.45 1-1v-3.5l4 4v-11l-4 4z"
private const val IMAGE =
    "M21 19V5c0-1.1-.9-2-2-2H5c-1.1 0-2 .9-2 2v14c0 1.1.9 2 2 2h14c1.1 0 2-.9 2-2z" +
        "M8.5 13.5l2.5 3.01L14.5 12l4.5 6H5l3.5-4.5z"
private const val NEWS =
    "M19 3H5c-1.1 0-2 .9-2 2v14c0 1.1.9 2 2 2h14c1.1 0 2-.9 2-2V5c0-1.1-.9-2-2-2z" +
        "m-5 14H7v-2h7v2zm3-4H7v-2h10v2zm0-4H7V7h10v2z"
private const val MAPS =
    "M12 2C8.13 2 5 5.13 5 9c0 5.25 7 13 7 13s7-7.75 7-13c0-3.87-3.13-7-7-7z" +
        "m0 9.5c-1.38 0-2.5-1.12-2.5-2.5s1.12-2.5 2.5-2.5 2.5 1.12 2.5 2.5-1.12 2.5-2.5 2.5z"
private const val OTHER =
    "M6 10c-1.1 0-2 .9-2 2s.9 2 2 2 2-.9 2-2-.9-2-2-2zm12 0c-1.1 0-2 .9-2 2s.9 2 2 2 2-.9 2-2-.9-2-2-2z" +
        "m-6 0c-1.1 0-2 .9-2 2s.9 2 2 2 2-.9 2-2-.9-2-2-2z"

private val SYMBOLS: Map<String, ImageVector> by lazy {
    mapOf(
        "game" to GAME,
        "social" to SOCIAL,
        "productivity" to PRODUCTIVITY,
        "audio" to AUDIO,
        "video" to VIDEO,
        "image" to IMAGE,
        "news" to NEWS,
        "maps" to MAPS,
        "other" to OTHER,
    ).mapValues { (key, path) -> symbol("summon-category-$key", path) }
}
