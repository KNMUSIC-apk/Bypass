package com.knmusic.bypass.resolver.webview

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.Bundle
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.knmusic.bypass.R
import com.knmusic.bypass.ui.theme.BypassTheme

/**
 * WebView sandbox cho các trang cần JavaScript hoặc xác minh thủ công.
 *
 * Bảo mật: không JavaScript bridge, tắt file access, chặn mixed content,
 * không tự click CAPTCHA, không thao tác ẩn thay người dùng.
 * Người dùng tự hoàn tất xác minh rồi nhấn "Dùng URL này".
 */
class WebViewResolverActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_URL = "extra_url"
        const val EXTRA_RESULT_URL = "extra_result_url"

        fun intent(context: Context, url: String): Intent =
            Intent(context, WebViewResolverActivity::class.java).putExtra(EXTRA_URL, url)
    }

    private var webView: WebView? = null
    private var currentUrl by mutableStateOf("")

    @OptIn(ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val startUrl = intent.getStringExtra(EXTRA_URL) ?: ""

        setContent {
            BypassTheme {
                Scaffold(
                    topBar = {
                        TopAppBar(
                            title = { Text(stringResource(R.string.open_webview)) },
                            navigationIcon = {
                                IconButton(onClick = {
                                    setResult(Activity.RESULT_CANCELED)
                                    finish()
                                }) {
                                    Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.cancel))
                                }
                            }
                        )
                    }
                ) { padding ->
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(padding)
                            .padding(12.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.webview_hint),
                            style = MaterialTheme.typography.bodySmall
                        )
                        Spacer(Modifier.height(8.dp))
                        AndroidView(
                            factory = { ctx ->
                                WebView(ctx).apply {
                                    settings.javaScriptEnabled = true
                                    settings.domStorageEnabled = true
                                    settings.allowFileAccess = false
                                    settings.allowContentAccess = false
                                    settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                                    webViewClient = object : WebViewClient() {
                                        override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                            super.onPageStarted(view, url, favicon)
                                            if (url != null) currentUrl = url
                                        }

                                        override fun onPageFinished(view: WebView?, url: String?) {
                                            super.onPageFinished(view, url)
                                            currentUrl = view?.url ?: url ?: currentUrl
                                        }
                                    }
                                    loadUrl(startUrl)
                                    webView = this
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                        )
                        Spacer(Modifier.height(8.dp))
                        Row {
                            TextButton(onClick = { webView?.goBack() }) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                                Text(stringResource(R.string.back))
                            }
                            Spacer(Modifier.weight(1f))
                            Button(onClick = { finishWithUrl(currentUrl) }) {
                                Text(stringResource(R.string.use_this_url))
                            }
                        }
                    }
                }
            }
        }
    }

    private fun finishWithUrl(url: String) {
        if (url.isBlank()) {
            Toast.makeText(this, "Chưa có URL", Toast.LENGTH_SHORT).show()
            return
        }
        setResult(Activity.RESULT_OK, Intent().putExtra(EXTRA_RESULT_URL, url))
        finish()
    }

    override fun onDestroy() {
        webView?.let {
            it.stopLoading()
            it.removeAllViews()
            it.destroy()
        }
        webView = null
        super.onDestroy()
    }
}
