// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin

import androidx.test.core.app.ApplicationProvider
import helium314.keyboard.latin.dictionary.Dictionary
import helium314.keyboard.latin.dictionary.DictionaryFactory
import helium314.keyboard.latin.utils.DictionaryInfoUtils
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.util.Locale
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
class EmojiDictionaryTest {
    private val context = ApplicationProvider.getApplicationContext<App>()
    private val locale = Locale.US

    @Before fun removeExtractedDictionaries() =
        DictionaryInfoUtils.getCachedDictsForLocale(locale, context).forEach { it.delete() }

    @Test fun `emoji dictionary is not used for suggestions when the setting is off`() {
        assertEquals(emptyList(), availableEmojiDicts(false)) // not extracted yet
        DictionaryInfoUtils.getOrExtractEmojiDict(locale, context)
        assertEquals(emptyList(), availableEmojiDicts(false)) // already extracted
    }

    @Test fun `emoji dictionary is used for suggestions when the setting is on`() {
        assertEquals(listOf("emoji_en.dict"), availableEmojiDicts(true))
        DictionaryInfoUtils.getOrExtractEmojiDict(locale, context)
        assertEquals(listOf("emoji.dict"), availableEmojiDicts(true))
    }

    @Test fun `bundled emoji dictionary is found on fresh install and after extracting`() {
        assertTrue(DictionaryInfoUtils.hasEmojiDictForLocale(locale, context))
        val dict = DictionaryInfoUtils.getOrExtractEmojiDict(locale, context)!!
        assertTrue(dict.length() > 0)
        assertEquals(dict, DictionaryInfoUtils.getCachedDictForLocaleAndType(locale, Dictionary.TYPE_EMOJI, context))
        assertEquals(dict, DictionaryInfoUtils.getOrExtractEmojiDict(locale, context))
    }

    @Test fun `emoji dictionary added by the user has priority`() {
        val bundled = DictionaryInfoUtils.getOrExtractEmojiDict(locale, context)!!
        val user = bundled.resolveSibling("emoji_" + DictionaryInfoUtils.USER_DICTIONARY_SUFFIX)
        bundled.copyTo(user, true)
        assertEquals(user, DictionaryInfoUtils.getOrExtractEmojiDict(locale, context))
    }

    @Test fun `no emoji dictionary for languages without one`() {
        assertNull(DictionaryInfoUtils.getOrExtractEmojiDict(Locale("xx"), context))
    }

    private fun availableEmojiDicts(useEmojiDict: Boolean): List<String> {
        val (extracted, assets) = DictionaryFactory.getAvailableDictsForLocale(locale, context, useEmojiDict)
        return (extracted.map { it.name } + assets).filter { it.startsWith("emoji") }
    }
}
