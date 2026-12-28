package com.abdownloadmanager.android.pages.add

import android.content.Intent
import android.widget.Toast
import com.abdownloadmanager.android.pages.add.multiple.AddMultiDownloadActivity
import com.abdownloadmanager.android.pages.add.single.AddSingleDownloadActivity
import com.abdownloadmanager.android.pages.onboarding.permissions.PermissionManager
import com.abdownloadmanager.android.ui.MainActivity
import com.abdownloadmanager.android.util.activity.ABDMActivity
import com.abdownloadmanager.shared.pages.adddownload.AddDownloadConfig
import com.abdownloadmanager.shared.pages.adddownload.AddDownloadCredentialsInUiProps
import com.abdownloadmanager.shared.pages.adddownload.ImportOptions
import com.abdownloadmanager.shared.util.AddDownloadIntegrationRequestInUi
import com.abdownloadmanager.shared.util.extractors.linkextractor.AddDownloadDeepLink
import com.abdownloadmanager.shared.util.extractors.linkextractor.DefaultDownloadCredentialsExtractor
import com.abdownloadmanager.shared.util.toAddDownloadIntegrationRequestInUi
import kotlinx.serialization.json.Json
import org.koin.core.component.inject
import kotlin.collections.map

class AddDownloadActivity : ABDMActivity() {
    val json: Json by inject()
    val permissionManager: PermissionManager by inject()

    override fun handleIntent(intent: Intent) {
        if (!permissionManager.isReady()) {
            // user not opened the app at least once. we must redirect it to the permission page first
            val intent = Intent(this, MainActivity::class.java)
            startActivity(intent)
            finish()
            return
        }
        val addDownloadRequest =
            // try deeplink
            getDownloadCredentialsFromDeeplink(intent)
            // default
                ?: getDownloadCredentialsFromIntent(intent)
        val browser = BrowserExtras.from(intent)
        if (browser.referer == null) {
            // names only, never values: shows what the sending app actually passed
            val names = intent.extras?.keySet()?.joinToString().orEmpty().ifEmpty { "nothing" }
            Toast.makeText(this, "No page address received. Browser sent: $names", Toast.LENGTH_LONG).show()
        }
        val intent = createIntentForAddDownloads(
            addDownloadRequest.copy(
                addDownloadCredentials = addDownloadRequest.addDownloadCredentials.map(browser::applyTo)
            )
        )
        intent?.let {
            startActivity(it)
        }
        finish()
    }

    fun createIntentForAddDownloads(
        addDownloadRequest: AddDownloadIntegrationRequestInUi,
    ): Intent? {
        val credentials = addDownloadRequest.addDownloadCredentials
            .takeIf { it.isNotEmpty() } ?: return null
        val importOptions = addDownloadRequest.options
        return if (credentials.size == 1) {
            AddSingleDownloadActivity.createIntent(
                this,
                AddDownloadConfig.SingleAddConfig(
                    newDownload = credentials.first(),
                    importOptions = importOptions,
                ),
                json = json,
            )
        } else {
            AddMultiDownloadActivity.createIntent(
                this,
                AddDownloadConfig.MultipleAddConfig(
                    newDownloads = credentials,
                    importOptions = importOptions,
                ),
                json = json,
            )
        }
    }

    private fun getDownloadCredentialsFromIntent(intent: Intent): AddDownloadIntegrationRequestInUi {
        val links = when (intent.action) {
            Intent.ACTION_SEND -> {
                intent.getStringExtra(Intent.EXTRA_TEXT).orEmpty()
            }

            // action view etc...
            else -> {
                intent.data?.toString().orEmpty()
            }
        }
        return AddDownloadIntegrationRequestInUi(
            DefaultDownloadCredentialsExtractor
                .extract(links)
                .distinctBy { it.link }
                .map {
                    AddDownloadCredentialsInUiProps(it)
                },
            options = ImportOptions()
        )
    }

    private fun getDownloadCredentialsFromDeeplink(
        intent: Intent
    ): AddDownloadIntegrationRequestInUi? {
        val maybeDeepLink = intent.data?.toString().orEmpty()
        return AddDownloadDeepLink.extractRequest(
            json = json,
            maybeDeepLink,
        )?.toAddDownloadIntegrationRequestInUi()
    }
}
