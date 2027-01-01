package com.abdownloadmanager.android.pages.home

import arrow.optics.optics
import com.abdownloadmanager.android.pages.home.sections.sort.DownloadSortBy
import com.abdownloadmanager.shared.ui.widget.sort.Sort
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@optics
@Serializable
data class HomePageStateToPersist(
    // new key: drops the old saved order once, so everyone starts at newest first
    @SerialName("sortOrder")
    val sortBy: Sort<DownloadSortBy> = Sort<DownloadSortBy>(DownloadSortBy.DataAdded, Sort.DEFAULT_IS_DESCENDING)
) {
    companion object {}
}
