package com.warmcare.meds

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.warmcare.meds.ui.WarmCareApp
import com.warmcare.meds.ui.theme.WarmCareTheme
import com.warmcare.meds.viewmodel.CareViewModel

class MainActivity : ComponentActivity() {

    private val viewModel: CareViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIncomingIntent(intent)

        setContent {
            WarmCareTheme {
                WarmCareApp(viewModel = viewModel)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        when (intent.action) {
            Intent.ACTION_SEND -> {
                val type = intent.type.orEmpty()
                val streamUri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(Intent.EXTRA_STREAM)
                }
                if (type.startsWith("image/") && streamUri != null) {
                    viewModel.appendLabReportImages(listOf(streamUri))
                    return
                }
                val textExtra = intent.getStringExtra(Intent.EXTRA_TEXT)
                if (!textExtra.isNullOrBlank()) {
                    viewModel.parseIncomingBackupText(textExtra)
                    return
                }
                if (streamUri != null) {
                    readTextFromUri(streamUri)?.let { viewModel.parseIncomingBackupText(it) }
                }
            }
            Intent.ACTION_SEND_MULTIPLE -> {
                val type = intent.type.orEmpty()
                if (type.startsWith("image/")) {
                    val uris: List<Uri> = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM, Uri::class.java).orEmpty()
                    } else {
                        @Suppress("DEPRECATION")
                        intent.getParcelableArrayListExtra<Uri>(Intent.EXTRA_STREAM).orEmpty()
                    }
                    if (uris.isNotEmpty()) {
                        viewModel.appendLabReportImages(uris)
                        return
                    }
                }
            }
            Intent.ACTION_VIEW -> {
                val dataUri = intent.data ?: return
                readTextFromUri(dataUri)?.let { viewModel.parseIncomingBackupText(it) }
            }
        }
    }

    private fun readTextFromUri(uri: Uri): String? {
        return runCatching {
            contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
        }.getOrNull()
    }
}
