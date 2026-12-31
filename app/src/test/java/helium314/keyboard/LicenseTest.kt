package helium314.keyboard

import helium314.keyboard.settings.screens.LICENSE_ASSETS_DIR
import helium314.keyboard.settings.screens.LICENSE_NOTICES_FILE
import helium314.keyboard.settings.screens.licenseTexts
import helium314.keyboard.settings.screens.splitLicenseText
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

// the license screen is what makes the app comply with the GPL, so make sure the required parts don't get lost
class LicenseTest {
    private val dir = File("src/main/assets/$LICENSE_ASSETS_DIR")

    @Test fun requiredNotices() {
        val notices = File(dir, LICENSE_NOTICES_FILE).readText()
        listOf("modified version of HeliBoard", "Copyright ©", "The Android Open Source Project", "NO WARRANTY",
            "GNU General Public License, version 3", "https://github.com/werunplugged/up_keyboard",
        ).forEach { assertTrue(it in notices, "missing in license notices: $it") }
    }

    @Test fun bundledFontsAreCredited() {
        assertEquals(listOf("NotoColorEmoji.ttf"), File("src/main/assets/fonts").list()!!.toList(), "credit new fonts in the notices, then add them here")
        assertTrue("Noto Color Emoji, Copyright 2022 Google Inc." in File(dir, LICENSE_NOTICES_FILE).readText())
        val ofl = File(dir, "OFL-1.1.txt").readText()
        assertTrue("Copyright 2022 Google Inc." in ofl && "SIL OPEN FONT LICENSE Version 1.1" in ofl)
    }

    @Test fun licenseTextsExist() {
        assertEquals(licenseTexts.map { it.first }.toSet() + LICENSE_NOTICES_FILE, dir.list()!!.toSet())
        assertEquals(File("../LICENSE").readText(), File(dir, "GPL-3.0.txt").readText())
        licenseTexts.forEach { assertTrue(splitLicenseText(File(dir, it.first).readText()).size > 5, it.first) }
    }
}
