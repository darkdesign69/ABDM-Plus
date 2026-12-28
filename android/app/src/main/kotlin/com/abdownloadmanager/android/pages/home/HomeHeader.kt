package com.abdownloadmanager.android.pages.home

import androidx.compose.runtime.remember
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.abdownloadmanager.resources.Res
import com.abdownloadmanager.shared.ui.widget.Text
import com.abdownloadmanager.shared.ui.widget.TransparentIconActionButton
import com.abdownloadmanager.shared.util.ui.icon.MyIcons
import com.abdownloadmanager.shared.util.ui.myColors
import com.abdownloadmanager.shared.util.ui.theme.myTextSizes
import ir.amirab.downloader.downloaditem.DownloadJobStatus
import ir.amirab.downloader.downloaditem.DownloadStatus
import ir.amirab.downloader.monitor.CompletedDownloadItemState
import ir.amirab.downloader.monitor.IDownloadItemState
import ir.amirab.downloader.monitor.statusOrFinished
import ir.amirab.util.compose.asStringSource
import ir.amirab.util.compose.resources.myStringResource

enum class HomeTab(val label: String) {
    All("All"), Downloading("Downloading"), Finished("Finished"), Error("Errors");

    fun accepts(item: IDownloadItemState): Boolean = when (this) {
        All -> true
        Downloading -> item.statusOrFinished() is DownloadJobStatus.IsActive
        Finished -> item is CompletedDownloadItemState
        Error -> item.statusOrFinished().asDownloadStatus() == DownloadStatus.Error
    }
}

@Composable
fun HomeHeader(
    component: HomeComponent,
    items: List<IDownloadItemState>,
    selected: HomeTab,
    onSelect: (HomeTab) -> Unit,
) {
    Column(Modifier.fillMaxWidth().background(myColors.background).statusBarsPadding()) {
        Row(Modifier.padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            TransparentIconActionButton(MyIcons.menu, Res.string.settings.asStringSource()) {
                component.openSettingsPage()
            }
            Text(
                myStringResource(Res.string.app_title),
                modifier = Modifier.weight(1f).padding(horizontal = 12.dp),
                fontSize = myTextSizes.xl,
                maxLines = 1,
            )
            TransparentIconActionButton(MyIcons.search, Res.string.search.asStringSource()) {
                component.setIsShowingSearch(true)
            }
            MoreButton { component.setIsMainMenuShowing(true) }
        }
        Row(
            Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            HomeTab.entries.forEach { tab ->
                TabLabel("${tab.label} (${items.count(tab::accepts)})", tab == selected) { onSelect(tab) }
            }
            TabLabel("Scheduler", false) { component.openSchedulerPage() }
            TabLabel("Categories", false) { component.setIsCategoryFilterShowing(true) }
            TabLabel("Sort", false) { component.setIsSortMenuShowing(true) }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TabLabel(text: String, selected: Boolean, onClick: () -> Unit) {
    val requester = remember { BringIntoViewRequester() }
    LaunchedEffect(selected) {
        if (selected) requester.bringIntoView()
    }
    Text(
        text,
        modifier = Modifier
            .bringIntoViewRequester(requester)
            .clip(CircleShape)
            .background(if (selected) myColors.primary else myColors.background)
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 10.dp),
        color = if (selected) Color.Black else myColors.onSurface,
        fontWeight = FontWeight.Medium,
        maxLines = 1,
    )
}
