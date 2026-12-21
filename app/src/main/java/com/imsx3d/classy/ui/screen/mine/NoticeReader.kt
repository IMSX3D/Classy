package com.imsx3d.classy.ui.screen.mine

import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.imsx3d.classy.R
import com.imsx3d.classy.ui.classy.ClassyScrollingPage
import com.imsx3d.classy.ui.component.SettingsGroupCard
import com.imsx3d.classy.ui.component.SettingsGroupRow
import com.imsx3d.classy.ui.component.SettingsRowDivider
import com.imsx3d.classy.ui.component.SettingsSection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal data class NoticeDocument(val path: String, val title: String)

@Composable
internal fun noticeDocuments(): List<NoticeDocument> {
    val assets = LocalContext.current.assets
    val english = LocalConfiguration.current.locales[0].language == "en"
    return remember(assets, english) {
        assets.open("notices/index.tsv").bufferedReader().useLines { lines ->
            lines.map { line ->
                val (path, zh, en) = line.split('\t')
                NoticeDocument(path, if (english) en else zh)
            }.toList()
        }
    }
}

@Composable
internal fun NoticeLinks(documents: List<NoticeDocument>, open: (String) -> Unit) {
    SettingsSection(stringResource(R.string.license_documents)) {
        SettingsGroupCard {
            documents.forEachIndexed { index, document ->
                if (index > 0) SettingsRowDivider()
                SettingsGroupRow(
                    title = document.title,
                    onClick = { open(document.path) },
                    trailing = { Icon(Icons.Outlined.ChevronRight, contentDescription = null) }
                )
            }
        }
    }
}

@Composable
internal fun NoticeReader(document: NoticeDocument, onBack: () -> Unit) {
    val assets = LocalContext.current.assets
    val paragraphs by produceState(emptyList<String>(), document.path) {
        value = withContext(Dispatchers.IO) {
            val text = assets.open(document.path).bufferedReader().use { it.readText() }
            if (document.path.endsWith("runtime.txt")) text.trimEnd().lines()
            else text.trim().split(Regex("\\r?\\n[ \\t]*\\r?\\n+"))
        }
    }
    ClassyScrollingPage(title = document.title, onBack = onBack, itemGapOverride = 12.dp) {
        items(paragraphs) { paragraph ->
            Text(paragraph, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}
