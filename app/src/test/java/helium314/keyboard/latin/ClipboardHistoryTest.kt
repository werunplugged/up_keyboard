// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.PersistableBundle
import org.robolectric.RobolectricTestRunner
import helium314.keyboard.ShadowInputMethodManager2
import helium314.keyboard.ShadowLocaleManagerCompat
import helium314.keyboard.latin.database.ClipboardDao
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import kotlin.test.Test
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
@Config(shadows = [ShadowLocaleManagerCompat::class, ShadowInputMethodManager2::class])
class ClipboardHistoryTest {
    private val latinIME = Robolectric.setupService(LatinIME::class.java)
    private val clipboard = latinIME.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    private val history get() = ClipboardDao.getInstance(latinIME)!!.getAll().map { it.text }

    @Test fun sensitiveTextIsNotSaved() {
        copy("some text", null)
        copy("password", true)
        copy("other text", false)
        assertEquals(setOf("some text", "other text"), history.toSet())
    }

    private fun copy(text: String, sensitive: Boolean?) {
        val clip = ClipData.newPlainText("", text)
        if (sensitive != null)
            clip.description.extras = PersistableBundle().apply { putBoolean("android.content.extra.IS_SENSITIVE", sensitive) }
        clipboard.setPrimaryClip(clip)
        ShadowLooper.idleMainLooper()
    }
}
