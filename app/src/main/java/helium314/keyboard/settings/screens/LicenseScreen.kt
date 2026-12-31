// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.settings.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import helium314.keyboard.latin.R
import helium314.keyboard.settings.SearchSettingsScreen

const val LICENSE_ASSETS_DIR = "licenses"
const val LICENSE_NOTICES_FILE = "notices.txt"

/** file in [LICENSE_ASSETS_DIR] to title */
val licenseTexts = listOf(
    "GPL-3.0.txt" to "GNU General Public License 3.0",
    "Apache-2.0.txt" to "Apache License 2.0",
    "MIT-and-BSD.txt" to "MIT and BSD licenses",
    "CC-BY-4.0.txt" to "Creative Commons Attribution 4.0",
    "CC-BY-SA-4.0.txt" to "Creative Commons Attribution-ShareAlike 4.0",
    "OFL-1.1.txt" to "SIL Open Font License 1.1",
    "Unicode-3.0.txt" to "Unicode License 3.0",
    "AGPL-3.0.txt" to "GNU Affero General Public License 3.0",
)

/**
 * Shows the notices required by the GPL and by the licenses of the other included works.
 * Don't remove the notices or the source code address: they are what allows us to distribute the app.
 */
@Composable
fun LicenseScreen(onClickBack: () -> Unit) {
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    SearchSettingsScreen(
        onClickBack = { if (selected == null) onClickBack() else selected = null },
        title = licenseTexts.firstOrNull { it.first == selected }?.second ?: stringResource(R.string.license),
        settings = emptyList(),
        content = {
            key(selected) {
                LicenseText(selected ?: LICENSE_NOTICES_FILE, selected == null) { selected = it }
            }
        }
    )
}

@Composable
private fun LicenseText(fileName: String, showLicenseList: Boolean, onSelect: (String) -> Unit) {
    val ctx = LocalContext.current
    val paragraphs = remember(fileName) {
        val text = ctx.assets.open("$LICENSE_ASSETS_DIR/$fileName").bufferedReader().use { it.readText() }
        splitLicenseText(text)
    }
    SelectionContainer {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = WindowInsets.navigationBars.asPaddingValues()) {
            items(paragraphs) {
                if (it.startsWith("# "))
                    Text(
                        it.substring(2),
                        Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp),
                        style = MaterialTheme.typography.titleMedium
                    )
                else
                    Text(
                        it,
                        Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                        style = MaterialTheme.typography.bodyMedium
                    )
            }
            if (showLicenseList)
                items(licenseTexts) { (file, title) ->
                    HorizontalDivider()
                    Text(title, Modifier.fillMaxWidth().clickable { onSelect(file) }.padding(16.dp))
                }
        }
    }
}

/** splits into paragraphs, and undoes the fixed line width of the license files because it looks bad on narrow screens */
fun splitLicenseText(text: String): List<String> = text.split("\n\\s*\n".toRegex())
    .map { paragraph -> paragraph.lines().joinToString(" ") { it.trim() }.trim() }
    .filter { it.isNotEmpty() }
