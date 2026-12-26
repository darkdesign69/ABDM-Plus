package com.abdownloadmanager.android.pages.home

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
    All("ALL"), Downloading("DOWNLOADING"), Finished("FINISHED"), Error("ERROR");

    fun accepts(item: IDownloadItemState): Boolean = when (this) {
        All -> true
        Downloading -> item.statusOrFinished() is DownloadJobStatus.IsActive
        Finished -> item is CompletedDownloadItemState
        Error -> item.statusOrFinished().asDownloadStatus() == DownloadStatus.Error
    }
}

@Composable
fun OneDmHeader(
    component: HomeComponent,
    items: List<IDownloadItemState>,
    selected: HomeTab,
    onSelect: (HomeTab) -> Unit,
) {
    Column(Modifier.fillMaxWidth().background(myColors.surface).statusBarsPadding()) {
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
            TransparentIconActionButton(MyIcons.sortDown, Res.string.sort_by.asStringSource()) {
                component.setIsSortMenuShowing(true)
            }
            TransparentIconActionButton(MyIcons.earth, Res.string.browser.asStringSource()) {
                component.openBrowserPage()
            }
            TransparentIconActionButton(MyIcons.grip, Res.string.menu.asStringSource()) {
                component.setIsMainMenuShowing(true)
            }
        }
        Row(Modifier.horizontalScroll(rememberScrollState())) {
            HomeTab.entries.forEach { tab ->
                TabLabel("${tab.label} (${items.count(tab::accepts)})", tab == selected) { onSelect(tab) }
            }
            TabLabel("SCHEDULER", false) { component.openSchedulerPage() }
            TabLabel("CATEGORIES", false) { component.setIsCategoryFilterShowing(true) }
        }
    }
}

@Composable
private fun TabLabel(text: String, selected: Boolean, onClick: () -> Unit) {
    Column(
        Modifier.width(IntrinsicSize.Max).clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            maxLines = 1,
        )
        Box(Modifier.fillMaxWidth().height(3.dp).background(if (selected) myColors.secondary else Color.Transparent))
    }
}
