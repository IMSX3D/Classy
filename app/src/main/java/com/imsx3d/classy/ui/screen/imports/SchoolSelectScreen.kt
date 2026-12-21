package com.imsx3d.classy.ui.screen.imports

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.widthIn
import com.imsx3d.classy.ui.theme.ClassyLayout
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextField
import androidx.compose.material3.TextButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.SoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.imsx3d.classy.R
import com.imsx3d.classy.data.jw.JwImportViewModel
import com.imsx3d.classy.data.jw.JwProtocol
import com.imsx3d.classy.data.jw.JwSchoolInfo
import com.imsx3d.classy.data.jw.SchoolDomainMatch
import com.imsx3d.classy.data.jw.SchoolDirectoryFailure
import com.imsx3d.classy.data.jw.SchoolDirectoryEmptyState
import com.imsx3d.classy.data.jw.SchoolDirectoryState
import com.imsx3d.classy.data.jw.emptyState
import com.imsx3d.classy.ui.classy.ClassyPageHeader
import com.imsx3d.classy.ui.classy.ClassyPageHeaderKind
import com.imsx3d.classy.ui.component.SettingsPageHeader
import com.imsx3d.classy.ui.theme.LocalDefaultUiPalette
import com.imsx3d.classy.ui.theme.SleepyTheme
import com.imsx3d.classy.ui.theme.noRippleClickable
import com.imsx3d.classy.util.PinyinMatcher
import kotlinx.coroutines.launch

private fun looksLikeUrl(s: String): Boolean {
    val t = s.trim()
    if (t.startsWith("http://") || t.startsWith("https://")) return true
    if (t.matches(Regex("""[a-zA-Z0-9][-a-zA-Z0-9]{0,62}\.[a-zA-Z]{2,}([/:].*)?"""))) return true
    if (t.matches(Regex("""\d{1,3}\.\d{1,3}\.\d{1,3}\.\d{1,3}(:\d+)?(/.*)?"""))) return true
    return false
}

private fun normalizeUrl(s: String): String {
    val t = s.trim()
    return if (t.startsWith("http://") || t.startsWith("https://")) t else "https://$t"
}

internal fun filterDirectorySchools(schools: List<JwSchoolInfo>, query: String): List<JwSchoolInfo> {
    if (query.isBlank()) return schools
    val normalizedQuery = query.trim().lowercase()
    return schools.filter { PinyinMatcher.match(it.name, it.sortKey, query, it.aliases) }
        .sortedByDescending { school -> school.aliases.any { it.lowercase() == normalizedQuery } }
}

private data class SchoolSection(
    val letter: String,
    val schools: List<JwSchoolInfo>
)

private fun schoolSortKey(s: JwSchoolInfo): String {
    val firstLetter = if (s.sortKey.isNotEmpty() && s.sortKey[0].isLetter()) {
        s.sortKey[0].uppercase()
    } else {
        "★"
    }
    return "$firstLetter|${s.sortKeyFull.ifBlank { s.name }}"
}

private fun groupByLetter(schools: List<JwSchoolInfo>): List<SchoolSection> {
    if (schools.isEmpty()) return emptyList()
    val sorted = schools.sortedWith(compareBy { schoolSortKey(it) })
    val groups = linkedMapOf<String, MutableList<JwSchoolInfo>>()
    for (s in sorted) {
        val letter = if (s.sortKey.isNotEmpty() && s.sortKey[0].isLetter()) {
            s.sortKey[0].uppercase()
        } else {
            "★"
        }
        groups.getOrPut(letter) { mutableListOf() }.add(s)
    }
    return groups.map { (k, v) -> SchoolSection(k, v) }
}

@Composable
fun SchoolSelectScreen(
    onSchoolSelected: (JwSchoolInfo) -> Unit,
    onBack: () -> Unit,
    customEntryName: String,
    viewModel: JwImportViewModel = viewModel()
) {
    val schools by viewModel.schools.collectAsState()
    val directoryState by viewModel.schoolDirectoryState.collectAsState()
    SchoolSelectContent(
        schools = schools,
        directoryState = directoryState,
        onRetry = viewModel::reloadSchoolDirectory,
        customEntryName = customEntryName,
        onSchoolSelected = onSchoolSelected,
        onBack = onBack,
    )
}

@Composable
internal fun SchoolSelectContent(
    schools: List<JwSchoolInfo>,
    directoryState: SchoolDirectoryState,
    onRetry: () -> Unit,
    customEntryName: String,
    onSchoolSelected: (JwSchoolInfo) -> Unit,
    onBack: () -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    val colors = MaterialTheme.colorScheme
    val defaultUi = LocalDefaultUiPalette.current != null
    val scope = rememberCoroutineScope()

    val searchFocusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current


    val filtered = remember(schools, query) { filterDirectorySchools(schools, query) }

    val isUrl = remember(query) { looksLikeUrl(query) }
    val urlProtocol = remember(query, isUrl) {
        if (isUrl) JwImportViewModel.inferProtocolFromUrl(query) else null
    }

    val sections = remember(filtered) { groupByLetter(filtered) }
    val showIndexBar = query.isBlank() && sections.size > 1

    val listState = rememberLazyListState()

    val letterToIndex = remember(sections) {
        val map = mutableMapOf<String, Int>()
        var idx = 1
        for (sec in sections) {
            map[sec.letter] = idx
            idx++
            idx += sec.schools.size
        }
        map
    }

    val activeLetter by remember {
        derivedStateOf {
            val firstVisible = listState.firstVisibleItemIndex
            var runningIdx = 1
            for (sec in sections) {
                val headerIdx = runningIdx
                val lastSchoolIdx = runningIdx + sec.schools.size
                if (firstVisible in headerIdx..lastSchoolIdx) return@derivedStateOf sec.letter
                runningIdx = lastSchoolIdx + 1
            }
            null
        }
    }

    Scaffold(
        modifier = Modifier.imePadding(),
        containerColor = colors.background,
        topBar = {
            if (defaultUi) {
                Box(Modifier.fillMaxWidth().background(colors.background)
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)),
                    contentAlignment = Alignment.TopCenter) {
                    ClassyPageHeader(
                        title = stringResource(R.string.select_school),
                        kind = ClassyPageHeaderKind.Task,
                        collapse = 1f,
                        canvasColor = colors.background,
                        modifier = Modifier.widthIn(max = ClassyLayout.readingWidth),
                        onBack = onBack,
                    )
                }
            }
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier.widthIn(max = ClassyLayout.readingWidth).fillMaxSize()
        ) {
            if (!defaultUi) Column(modifier = Modifier.fillMaxWidth().padding(horizontal = ClassyLayout.pagePadding)) {
                SettingsPageHeader(
                    title = stringResource(R.string.select_school),
                    onBack = onBack
                )
            }
            TextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(searchFocusRequester)
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                placeholder = { Text(stringResource(R.string.search_school_url)) },
                supportingText = {
                    Text(
                        stringResource(R.string.school_pinyin_hint)
                    )
                },
                singleLine = true,
                shape = com.imsx3d.classy.ui.classy.ClassyShapes.capsule,
                colors = SleepyTheme.fieldColors(search = true)
            )

            if (directoryState is SchoolDirectoryState.Loaded && directoryState.schoolCount > 0 &&
                (!defaultUi || (!isUrl && query.isNotBlank() && filtered.isNotEmpty()))
            ) Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                if (!defaultUi) Text(
                    text = stringResource(R.string.school_count_total, schools.size),
                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant
                )
                if (query.isNotBlank()) {
                    Text(
                        text = stringResource(R.string.school_match_count, filtered.size),
                        modifier = Modifier.weight(1f),
                        textAlign = androidx.compose.ui.text.style.TextAlign.End,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (defaultUi) colors.onSurfaceVariant else colors.primary
                    )
                }
            }

            if (isUrl) {
                val matchedSchool = remember(query, schools, urlProtocol) {
                    SchoolDomainMatch.matchSchoolForUrlEntry(
                        normalizeUrl(query.trim()),
                        urlProtocol,
                        schools,
                    )
                }
                UrlDirectRow(
                    url = query.trim(),
                    protocolType = urlProtocol,
                    matchedSchool = matchedSchool,
                    onClick = {
                        val school = matchedSchool ?: JwSchoolInfo(
                            sortKey = "",
                            name = customEntryName,
                            url = normalizeUrl(query.trim()),
                            type = urlProtocol,
                            status = JwSchoolInfo.STATUS_SUPPORTED
                        )
                        onSchoolSelected(school.copy(catalogNumber = null))
                    }
                )
            }

            if (filtered.isEmpty() && !isUrl) {
                EmptyState(
                    directoryState = directoryState,
                    onRetry = onRetry,
                    onCustomUrl = {
                        searchFocusRequester.requestFocus()
                        keyboard?.show()
                    },
                )
            } else if (isUrl && filtered.isEmpty()) {
            } else {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.Top
                ) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        item(key = "custom_url_entry") {
                            CustomUrlEntryRow(
                                onClick = {
                                    searchFocusRequester.requestFocus()
                                    keyboard?.show()
                                }
                            )
                            HorizontalDivider(color = colors.outlineVariant.copy(alpha = SleepyTheme.Alpha.hairline))
                        }
                        sections.forEach { section ->
                            item(key = "header_${section.letter}") {
                                SectionHeader(letter = section.letter)
                            }
                            items(
                                items = section.schools,
                                key = { "${it.sortKey}_${it.name}" }
                            ) { school ->
                                SchoolRow(
                                    school = school,
                                    onClick = { onSchoolSelected(school) }
                                )
                                HorizontalDivider(color = colors.outlineVariant.copy(alpha = SleepyTheme.Alpha.hairline))
                            }
                        }
                    }

                    if (showIndexBar) {
                        AlphabetIndexBar(
                            letters = sections.map { it.letter },
                            activeLetter = activeLetter,
                            onLetterTap = { letter ->
                                val targetIdx = letterToIndex[letter]
                                if (targetIdx != null) {
                                    scope.launch {
                                        listState.animateScrollToItem(targetIdx)
                                    }
                                }
                            },
                            modifier = Modifier
                                .width(32.dp)
                                .fillMaxSize()
                        )
                    }
                }
            }
        }
        }
    }
}

@Composable
private fun CustomUrlEntryRow(onClick: () -> Unit) {
    val selButton = com.imsx3d.classy.ui.theme.selectedSurfaceColors()
    val colors = MaterialTheme.colorScheme
    val defaultUi = LocalDefaultUiPalette.current != null
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (defaultUi) Modifier.clip(SleepyTheme.shapes.medium) else Modifier)
            .noRippleClickable(onClick)
            .padding(vertical = 14.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .padding(com.imsx3d.classy.ui.theme.SelectionStyle.Inset)
                .clip(com.imsx3d.classy.ui.theme.SelectionStyle.Shape)
                .background(selButton.container),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Outlined.Link,
                contentDescription = null,
                tint = selButton.content,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(modifier = Modifier.size(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.custom_url_entry),
                style = MaterialTheme.typography.bodyLarge,
                color = if (defaultUi) colors.onSurface else colors.primary
            )
            Text(
                text = stringResource(R.string.custom_url_entry_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
                maxLines = if (defaultUi) Int.MAX_VALUE else 1
            )
        }
    }
}

@Composable
private fun SectionHeader(letter: String) {
    val colors = MaterialTheme.colorScheme
    val defaultUi = LocalDefaultUiPalette.current != null
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp, horizontal = 4.dp),
    ) {
        Text(
            text = letter,
            style = MaterialTheme.typography.labelLarge,
            color = if (defaultUi) colors.onSurfaceVariant else colors.primary,
            modifier = if (defaultUi) Modifier else Modifier
                .clip(SleepyTheme.shapes.extraSmall)
                .background(colors.primaryContainer.copy(alpha = SleepyTheme.Alpha.hairline))
                .padding(horizontal = 10.dp, vertical = 2.dp)
        )
    }
}

@Composable
private fun AlphabetIndexBar(
    letters: List<String>,
    activeLetter: String?,
    onLetterTap: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val defaultUi = LocalDefaultUiPalette.current
    var barCoords: LayoutCoordinates? by remember { mutableStateOf(null) }

    Box(
        modifier = modifier
            .onGloballyPositioned { barCoords = it }
            .pointerInput(letters) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        if (event.type == PointerEventType.Press || event.type == PointerEventType.Move) {
                            val change = event.changes.firstOrNull() ?: continue
                            if (!change.pressed) continue
                            val coords = barCoords ?: continue
                            val y = change.position.y
                            val barHeight = coords.size.height.toFloat()
                            if (barHeight <= 0f) continue
                            val ratio = (y / barHeight).coerceIn(0f, 0.999f)
                            val idx = (ratio * letters.size).toInt()
                            if (idx in letters.indices) {
                                onLetterTap(letters[idx])
                            }
                        }
                    }
                }
            }
            .padding(end = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceEvenly
        ) {
            for (letter in letters) {
                val isActive = letter == activeLetter
                Text(
                    text = letter,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isActive) defaultUi?.text ?: colors.primary else colors.onSurfaceVariant,
                    modifier = Modifier
                        .clip(SleepyTheme.shapes.extraSmall)
                        .background(
                            if (isActive) defaultUi?.selection
                                ?: colors.primaryContainer.copy(alpha = SleepyTheme.Alpha.inactive) else Color.Transparent
                        )
                        .padding(horizontal = 4.dp, vertical = 1.dp)
                )
            }
        }
    }
}

@Composable
private fun SchoolRow(school: JwSchoolInfo, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val defaultUi = LocalDefaultUiPalette.current != null
    val isClickable = school.isSupported && school.hasUrl
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (defaultUi) Modifier.clip(SleepyTheme.shapes.medium) else Modifier)
            .then(if (isClickable) Modifier.noRippleClickable(onClick) else Modifier)
            .padding(vertical = 14.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(SleepyTheme.shapes.small)
                .background(if (defaultUi) Color.Transparent else colors.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Outlined.School,
                contentDescription = null,
                tint = if (defaultUi) colors.onSurfaceVariant else colors.onPrimaryContainer,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(modifier = Modifier.size(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            if (defaultUi) {
                Text(school.name, style = MaterialTheme.typography.bodyLarge,
                    color = if (isClickable) colors.onSurface else colors.onSurfaceVariant)
                if (school.status != JwSchoolInfo.STATUS_SUPPORTED) SchoolStatusBadge(school)
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (school.status != JwSchoolInfo.STATUS_SUPPORTED) {
                        SchoolStatusBadge(school = school)
                        Spacer(modifier = Modifier.size(6.dp))
                    }
                    Text(
                        text = school.name,
                        style = MaterialTheme.typography.bodyLarge,
                        color = if (isClickable) colors.onSurface else colors.onSurfaceVariant
                    )
                }
            }
            if (!school.url.isBlank()) {
                Text(
                    text = JwProtocol.displayName(school.type) + " · " + school.url.replace("https://", "").replace("http://", "").trimEnd('/'),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun SchoolStatusBadge(school: JwSchoolInfo) {
    if (school.status == JwSchoolInfo.STATUS_SUPPORTED) return
    val colors = MaterialTheme.colorScheme
    val (label, bg, fg) = when (school.status) {
        JwSchoolInfo.STATUS_PENDING -> Triple(
            stringResource(R.string.jw_pending_pending),
            colors.tertiaryContainer,
            colors.onTertiaryContainer
        )
        JwSchoolInfo.STATUS_GRAD_PENDING -> Triple(
            stringResource(R.string.jw_pending_pending) + " · " + stringResource(R.string.jw_pending_grad),
            colors.tertiaryContainer,
            colors.onTertiaryContainer
        )
        JwSchoolInfo.STATUS_GRAD_SUPPORTED -> Triple(
            stringResource(R.string.jw_pending_grad),
            colors.secondaryContainer,
            colors.onSecondaryContainer
        )
        JwSchoolInfo.STATUS_LEGACY -> Triple(
            stringResource(R.string.jw_pending_legacy),
            colors.surfaceVariant,
            colors.onSurfaceVariant
        )
        else -> return
    }
    Box(
        modifier = Modifier
            .clip(SleepyTheme.shapes.small)
            .background(bg)
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = fg
        )
    }
}

@Composable
private fun UrlDirectRow(url: String, protocolType: String?, matchedSchool: JwSchoolInfo?, onClick: () -> Unit) {
    val selButton = com.imsx3d.classy.ui.theme.selectedSurfaceColors()
    val colors = MaterialTheme.colorScheme
    val defaultUi = LocalDefaultUiPalette.current != null
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (defaultUi) Modifier.padding(horizontal = ClassyLayout.pagePadding)
                .clip(SleepyTheme.shapes.medium) else Modifier)
            .noRippleClickable(onClick)
            .padding(vertical = 14.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .padding(com.imsx3d.classy.ui.theme.SelectionStyle.Inset)
                .clip(com.imsx3d.classy.ui.theme.SelectionStyle.Shape)
                .background(selButton.container),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Outlined.Link,
                contentDescription = null,
                tint = selButton.content,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(modifier = Modifier.size(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = if (protocolType == JwProtocol.TYPE_CHAOXING_KB) {
                    stringResource(R.string.url_import_direct)
                } else {
                    stringResource(R.string.url_direct_login)
                },
                style = MaterialTheme.typography.bodyLarge,
                color = if (defaultUi) colors.onSurface else colors.primary
            )
            Text(
                text = url,
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
                maxLines = 1
            )
            val protoName = JwProtocol.displayName(if (protocolType.isNullOrBlank()) "" else protocolType)
            when {
                matchedSchool != null -> Text(
                    text = stringResource(R.string.url_match_school, matchedSchool.name),
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.primary
                )
                protocolType != null -> Text(
                    text = "${stringResource(R.string.url_detected)} $protoName",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.primary
                )
                else -> Text(
                    text = stringResource(R.string.url_auto_detect),
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun EmptyState(
    directoryState: SchoolDirectoryState,
    onRetry: () -> Unit,
    onCustomUrl: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = ClassyLayout.pagePadding),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            when (val state = directoryState) {
                SchoolDirectoryState.Ready,
                SchoolDirectoryState.Loading -> {
                    if (state is SchoolDirectoryState.Loading && LocalDefaultUiPalette.current != null) {
                        CircularProgressIndicator(Modifier.size(24.dp))
                    } else {
                        Text(stringResource(R.string.loading), color = colors.onSurfaceVariant)
                    }
                }
                is SchoolDirectoryState.Failed -> {
                    Text(
                        stringResource(
                            when (state.reason) {
                                SchoolDirectoryFailure.MissingAsset -> R.string.school_directory_missing
                                SchoolDirectoryFailure.InvalidData -> R.string.school_directory_invalid
                                SchoolDirectoryFailure.ReadFailed -> R.string.school_directory_read_failed
                            }
                        ),
                        color = colors.onSurfaceVariant,
                    )
                    Text(stringResource(R.string.school_directory_retry_hint), color = colors.onSurfaceVariant)
                    TextButton(onClick = onRetry) {
                        Text(stringResource(R.string.school_directory_retry))
                    }
                    TextButton(onClick = onCustomUrl) {
                        Text(stringResource(R.string.custom_url_entry))
                    }
                }
                is SchoolDirectoryState.Loaded -> {
                    Text(
                        stringResource(
                            when (state.emptyState()) {
                                SchoolDirectoryEmptyState.NoMatches -> R.string.no_school_found
                                SchoolDirectoryEmptyState.EmptyDirectory -> R.string.school_directory_empty
                            }
                        ),
                        color = colors.onSurfaceVariant,
                    )
                    if (state.schoolCount == 0) {
                        TextButton(onClick = onRetry) {
                            Text(stringResource(R.string.school_directory_retry))
                        }
                    }
                    TextButton(onClick = onCustomUrl) {
                        Text(stringResource(R.string.custom_url_entry))
                    }
                }
            }
        }
    }
}
