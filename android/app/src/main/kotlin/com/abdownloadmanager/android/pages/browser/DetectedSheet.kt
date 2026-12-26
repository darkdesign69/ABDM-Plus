package com.abdownloadmanager.android.pages.browser

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.abdownloadmanager.android.ui.SheetHeader
import com.abdownloadmanager.android.ui.SheetTitle
import com.abdownloadmanager.android.ui.SheetUI
import com.abdownloadmanager.resources.Res
import com.abdownloadmanager.shared.ui.widget.Text
import com.abdownloadmanager.shared.ui.widget.TransparentIconActionButton
import com.abdownloadmanager.shared.util.ClipboardUtil
import com.abdownloadmanager.shared.util.ResponsiveDialog
import com.abdownloadmanager.shared.util.rememberResponsiveDialogState
import com.abdownloadmanager.shared.util.ui.WithContentAlpha
import com.abdownloadmanager.shared.util.ui.icon.MyIcons
import ir.amirab.util.compose.asStringSource
import ir.amirab.util.compose.resources.myStringResource
import java.util.Locale

@Composable
fun DetectedSheet(
    visible: Boolean,
    links: List<DetectedLink>,
    onDismissRequest: () -> Unit,
    onDownload: (DetectedLink) -> Unit,
    onDownloadAll: (List<DetectedLink>) -> Unit,
) {
    val state = rememberResponsiveDialogState(visible)
    LaunchedEffect(visible) {
        if (visible) state.show() else state.hide()
    }
    ResponsiveDialog(state = state, onDismiss = onDismissRequest) {
        SheetUI(
            header = {
                SheetHeader(
                    headerTitle = { SheetTitle(myStringResource(Res.string.browser_detected_files)) },
                    headerActions = {
                        // streams need a quality choice, so they are added one by one
                        val files = links.filter { it.kind != MediaKind.STREAM }
                        if (files.size > 1) {
                            TransparentIconActionButton(
                                MyIcons.download,
                                Res.string.download.asStringSource(),
                            ) { onDownloadAll(files) }
                        }
                        TransparentIconActionButton(
                            MyIcons.close,
                            Res.string.close.asStringSource(),
                        ) { onDismissRequest() }
                    }
                )
            }
        ) {
            if (links.isEmpty()) {
                Text(
                    myStringResource(Res.string.browser_no_files_detected),
                    modifier = Modifier.padding(24.dp),
                )
            } else {
                LazyColumn {
                    // media and installers first, loose documents and images last
                    items(links.sortedBy { it.kind.ordinal }, key = { it.url }) { link ->
                        Row(
                            modifier = Modifier
                                .clickable { onDownload(link) }
                                .padding(vertical = 8.dp, horizontal = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    link.name,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    fontWeight = FontWeight.Bold,
                                )
                                WithContentAlpha(0.6f) {
                                    Text(
                                        listOfNotNull(
                                            link.kind.name,
                                            link.size?.let(::formatSize),
                                            link.url.substringAfter("://").substringBefore('/'),
                                        ).joinToString(" · "),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            Spacer(Modifier.width(8.dp))
                            TransparentIconActionButton(
                                MyIcons.copy,
                                Res.string.copy.asStringSource(),
                            ) { ClipboardUtil.copy(link.url) }
                        }
                    }
                }
            }
        }
    }
}

private fun formatSize(bytes: Long): String = when {
    bytes >= 1L shl 30 -> String.format(Locale.US, "%.1f GB", bytes / (1L shl 30).toDouble())
    bytes >= 1L shl 20 -> String.format(Locale.US, "%.1f MB", bytes / (1L shl 20).toDouble())
    else -> "${(bytes / 1024).coerceAtLeast(1)} KB"
}
