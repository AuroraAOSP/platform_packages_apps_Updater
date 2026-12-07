/*
 * SPDX-FileCopyrightText: The uwuAOSP Project
 * SPDX-License-Identifier: Apache-2.0
 */
package org.uwuaosp.updater.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import java.io.IOException
import org.uwuaosp.compose.widget.preference.PreferenceRow
import org.uwuaosp.updater.R
import org.uwuaosp.updater.data.ChangelogDocument
import org.uwuaosp.updater.data.ChangelogRepository
import org.uwuaosp.updater.deviceinfo.DeviceInfoUtils

@Composable
internal fun ChangelogPreference(modifier: Modifier = Modifier) {
    var open by rememberSaveable { mutableStateOf(false) }
    PreferenceRow(
        title = stringResource(R.string.show_changelog),
        icon = Icons.Outlined.Description,
        modifier = modifier,
        trailingContent = {
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                contentDescription = null,
                modifier = Modifier.size(24.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        onClick = { open = true },
    )
    if (open) {
        ChangelogSheet(DeviceInfoUtils.buildVersion.trim(), onDismiss = { open = false })
    }
}

private sealed interface ChangelogState {
    data object Loading : ChangelogState
    data object Missing : ChangelogState
    data object Error : ChangelogState
    data class Loaded(val document: ChangelogDocument) : ChangelogState
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChangelogSheet(version: String, onDismiss: () -> Unit) {
    val cacheDir = LocalContext.current.cacheDir
    val uriHandler = LocalUriHandler.current
    val chinese = LocalConfiguration.current.locales[0]?.language == "zh"
    val repository = remember(cacheDir) { ChangelogRepository(cacheDir) }
    var attempt by remember { mutableIntStateOf(0) }
    var state by remember(version, chinese, attempt) { mutableStateOf<ChangelogState>(ChangelogState.Loading) }
    LaunchedEffect(version, chinese, attempt) {
        state = try {
            repository.load(version, chinese)?.let { ChangelogState.Loaded(it) } ?: ChangelogState.Missing
        } catch (_: IOException) {
            ChangelogState.Error
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    stringResource(R.string.changelog_title),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.semantics { heading() },
                )
                if (version.isNotBlank()) {
                    Text(
                        "uwuAOSP $version",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.Normal,
                    )
                }
            }
            when (val result = state) {
                ChangelogState.Loading -> CircularProgressIndicator()
                ChangelogState.Missing -> Text(stringResource(R.string.changelog_missing))
                ChangelogState.Error -> {
                    Text(stringResource(R.string.changelog_error))
                    TextButton(onClick = { attempt++ }) { Text(stringResource(R.string.status_retry_action)) }
                }
                is ChangelogState.Loaded -> {
                    val source = "https://uwuaosp.uwuniverse.org/${if (chinese) "" else "en/"}changelog.html#v$version"
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (result.document.stale) {
                            item {
                                Text(stringResource(R.string.changelog_cached))
                                TextButton(onClick = { attempt++ }) {
                                    Text(stringResource(R.string.status_retry_action))
                                }
                            }
                        }
                        items(result.document.lines.size) { index ->
                            val line = result.document.lines[index]
                            val sectionSpacing = if (index > 0 && markdownHeading.containsMatchIn(line)) 12.dp else 0.dp
                            ChangelogLine(line, modifier = Modifier.padding(top = sectionSpacing))
                        }
                        item {
                            TextButton(onClick = {
                                try {
                                    uriHandler.openUri(source)
                                } catch (_: IllegalArgumentException) {
                                    // No browser is available to open the page.
                                }
                            }) {
                                Text(stringResource(R.string.changelog_view_source))
                            }
                        }
                    }
                }
            }
        }
    }
}

private val markdownHeading = Regex("^#{1,6} +")
private val markdownInline = Regex("`([^`]+)`|\\[([^]\\n]+)]\\((https://[^)\\s]+)\\)")

@Composable
private fun ChangelogLine(line: String, modifier: Modifier = Modifier) {
    val headingPrefix = markdownHeading.find(line)
    val bullet = line.startsWith("- ")
    val body = when {
        headingPrefix != null -> line.substring(headingPrefix.range.last + 1)
        bullet -> line.substring(2)
        else -> line
    }
    val linkColor = MaterialTheme.colorScheme.primary
    val text = remember(body, linkColor) {
        buildAnnotatedString {
            var offset = 0
            for (match in markdownInline.findAll(body)) {
                append(body.substring(offset, match.range.first))
                val (code, label, url) = match.destructured
                if (code.isNotEmpty()) {
                    withStyle(SpanStyle(fontFamily = FontFamily.Monospace)) { append(code) }
                } else {
                    withLink(LinkAnnotation.Url(url, TextLinkStyles(
                        style = SpanStyle(color = linkColor, textDecoration = TextDecoration.Underline),
                    ))) { append(label) }
                }
                offset = match.range.last + 1
            }
            append(body.substring(offset))
        }
    }
    when {
        headingPrefix != null -> Text(
            text,
            modifier = modifier.semantics { heading() },
            style = MaterialTheme.typography.titleMedium,
        )
        bullet -> Row(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("•", modifier = Modifier.clearAndSetSemantics {}, style = MaterialTheme.typography.bodyLarge)
            Text(text, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        }
        else -> Text(text, modifier = modifier, style = MaterialTheme.typography.bodyLarge)
    }
}
