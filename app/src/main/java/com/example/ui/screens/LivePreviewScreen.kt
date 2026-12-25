package com.example.ui.screens

import android.annotation.SuppressLint
import android.webkit.ConsoleMessage
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.TabletAndroid
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.WebAsset
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.model.CodeProject
import com.example.data.model.ConsoleLogEntry
import com.example.data.model.OpenEditorTab
import com.example.data.model.ProjectFile
import com.example.data.model.UiState
import com.example.ui.components.EmptyStudioState
import com.example.ui.components.StatusPill
import com.example.ui.theme.CodeFontFamily
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning

private enum class PreviewViewport { FULL, MOBILE, TABLET }

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun LivePreviewScreen(
    activeProject: CodeProject?,
    filesState: UiState<List<ProjectFile>>,
    openTabs: List<OpenEditorTab>,
    consoleLogs: List<ConsoleLogEntry>,
    refreshKey: Int,
    onRefresh: () -> Unit,
    onConsoleLog: (ConsoleLogEntry) -> Unit,
    onClearConsole: () -> Unit,
    onSendErrorToDebugger: (String, String) -> Unit,
    onGoToProjects: () -> Unit,
) {
    val files = (filesState as? UiState.Success)?.data.orEmpty()
    var showConsole by remember { mutableStateOf(true) }
    var isFullscreen by remember { mutableStateOf(false) }
    var viewport by remember { mutableStateOf(PreviewViewport.FULL) }

    if (activeProject == null) {
        EmptyStudioState(
            icon = Icons.Default.WebAsset,
            title = "No Project to Preview",
            subtitle = "Open or create a web project (HTML/CSS/JS) to run a sandboxed live preview.",
            actionLabel = "Open Projects",
            onAction = onGoToProjects,
            modifier = Modifier.fillMaxSize(),
        )
        return
    }

    // Merge unsaved editor drafts so preview updates live as user codes
    val effectiveFiles = remember(files, openTabs) {
        val draftsById = openTabs.associateBy { it.fileId }
        files.map { f ->
            val draft = draftsById[f.id]
            if (draft != null) f.copy(content = draft.draftContent) else f
        }
    }

    val bundledHtml = remember(effectiveFiles, activeProject.entryFile, refreshKey) {
        bundleProjectHtml(effectiveFiles, activeProject.entryFile)
    }

    val errorCount = consoleLogs.count { it.level == "ERROR" }

    Column(modifier = Modifier.fillMaxSize().background(ObsidianVoid)) {
        // Preview Toolbar
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                StatusPill(
                    label = "Sandboxed",
                    dotColor = StatusSuccess,
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = activeProject.entryFile,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = { viewport = PreviewViewport.MOBILE }) {
                    Icon(
                        Icons.Default.PhoneAndroid,
                        contentDescription = "Mobile viewport",
                        tint = if (viewport == PreviewViewport.MOBILE) ElectricCyan else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = { viewport = PreviewViewport.TABLET }) {
                    Icon(
                        Icons.Default.TabletAndroid,
                        contentDescription = "Tablet viewport",
                        tint = if (viewport == PreviewViewport.TABLET) ElectricCyan else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(
                    onClick = onRefresh,
                    modifier = Modifier.testTag("preview_refresh_button"),
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = "Refresh preview", tint = ElectricCyan)
                }
                IconButton(onClick = { showConsole = !showConsole }) {
                    Icon(
                        Icons.Default.Terminal,
                        contentDescription = "Toggle runtime console",
                        tint = if (errorCount > 0) StatusError else if (showConsole) ElectricCyan else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(
                    onClick = {
                        isFullscreen = !isFullscreen
                        if (isFullscreen) viewport = PreviewViewport.FULL
                    },
                    modifier = Modifier.testTag("preview_fullscreen_button"),
                ) {
                    Icon(
                        if (isFullscreen) Icons.Default.FullscreenExit else Icons.Default.Fullscreen,
                        contentDescription = "Toggle full screen preview",
                    )
                }
            }
        }

        // Sandboxed WebView Area
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(Color(0xFF04060D)),
            contentAlignment = Alignment.Center,
        ) {
            val frameModifier = when (viewport) {
                PreviewViewport.MOBILE -> Modifier.widthIn(max = 375.dp).fillMaxSize()
                PreviewViewport.TABLET -> Modifier.widthIn(max = 768.dp).fillMaxSize()
                PreviewViewport.FULL -> Modifier.fillMaxSize()
            }

            Surface(
                modifier = frameModifier.padding(if (viewport == PreviewViewport.FULL) 0.dp else 10.dp),
                shape = RoundedCornerShape(if (viewport == PreviewViewport.FULL) 0.dp else 16.dp),
                border = if (viewport == PreviewViewport.FULL) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                color = Color.White,
            ) {
                AndroidView(
                    modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(if (viewport == PreviewViewport.FULL) 0.dp else 16.dp)),
                    factory = { ctx ->
                        WebView(ctx).apply {
                            // Strictly sandboxed WebView configuration — no local file or content access
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = false
                            settings.allowFileAccess = false
                            settings.allowContentAccess = false
                            @Suppress("DEPRECATION")
                            settings.allowFileAccessFromFileURLs = false
                            @Suppress("DEPRECATION")
                            settings.allowUniversalAccessFromFileURLs = false
                            settings.javaScriptCanOpenWindowsAutomatically = false
                            settings.setSupportMultipleWindows(false)
                            settings.cacheMode = WebSettings.LOAD_NO_CACHE
                            settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW

                            webViewClient = object : WebViewClient() {
                                override fun shouldOverrideUrlLoading(
                                    view: WebView?,
                                    request: WebResourceRequest?
                                ): Boolean {
                                    // Keep untrusted preview strictly confined inside preview origin
                                    val host = request?.url?.host
                                    return host != "preview.local"
                                }
                            }

                            webChromeClient = object : WebChromeClient() {
                                override fun onConsoleMessage(msg: ConsoleMessage): Boolean {
                                    onConsoleLog(
                                        ConsoleLogEntry(
                                            level = msg.messageLevel().name,
                                            message = msg.message().orEmpty(),
                                            source = msg.sourceId().orEmpty().substringAfterLast('/'),
                                            line = msg.lineNumber(),
                                        )
                                    )
                                    return true
                                }
                            }
                            tag = bundledHtml.hashCode() to refreshKey
                            loadDataWithBaseURL("https://preview.local/", bundledHtml, "text/html", "UTF-8", null)
                        }
                    },
                    update = { webView ->
                        val signature = bundledHtml.hashCode() to refreshKey
                        if (webView.tag != signature) {
                            webView.tag = signature
                            webView.loadDataWithBaseURL("https://preview.local/", bundledHtml, "text/html", "UTF-8", null)
                        }
                    },
                )
            }
        }

        // Collapsible Runtime Error & Console Panel
        AnimatedVisibility(visible = showConsole && !isFullscreen) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(148.dp)
                    .background(MaterialTheme.colorScheme.surfaceContainerLow),
            ) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Default.Terminal, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Console (${consoleLogs.size})",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    if (errorCount > 0) {
                        IconButton(onClick = {
                            val firstErr = consoleLogs.last { it.level == "ERROR" }
                            val jsCode = effectiveFiles.firstOrNull { it.language == "javascript" }?.content.orEmpty()
                            onSendErrorToDebugger(jsCode, firstErr.message)
                        }) {
                            Icon(Icons.Default.BugReport, contentDescription = "Send error to AI Debugger", tint = StatusError, modifier = Modifier.size(18.dp))
                        }
                    }
                    IconButton(onClick = onClearConsole) {
                        Icon(Icons.Default.DeleteSweep, contentDescription = "Clear console", modifier = Modifier.size(18.dp))
                    }
                }
                if (consoleLogs.isEmpty()) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            text = "No console messages or runtime errors.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        items(consoleLogs) { log ->
                            val color = when (log.level) {
                                "ERROR" -> StatusError
                                "WARNING" -> StatusWarning
                                else -> ElectricCyan
                            }
                            Text(
                                text = "[${log.level}] ${log.message}${if (log.line > 0) " (line ${log.line})" else ""}",
                                fontFamily = CodeFontFamily,
                                fontSize = 11.5.sp,
                                color = color,
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun bundleProjectHtml(files: List<ProjectFile>, entryFile: String): String {
    val htmlFile = files.firstOrNull { it.path.equals(entryFile, ignoreCase = true) }
        ?: files.firstOrNull { it.path.endsWith(".html", ignoreCase = true) }
    val baseHtml = htmlFile?.content ?: """
        <!doctype html>
        <html><body style="background:#070a14;color:#f1f5f9;font-family:system-ui;padding:24px;">
        <h2>No HTML entry file found</h2>
        <p>Add an <code>index.html</code> file to preview your app.</p>
        </body></html>
    """.trimIndent()

    var bundled = baseHtml

    // Inline local CSS files
    val cssFiles = files.filter { it.path.endsWith(".css", ignoreCase = true) }
    cssFiles.forEach { css ->
        val linkRegex = Regex(
            "<link[^>]+href=[\"']\\.?/?${Regex.escape(css.path)}[\"'][^>]*>",
            RegexOption.IGNORE_CASE
        )
        val linkByNameRegex = Regex(
            "<link[^>]+href=[\"']\\.?/?${Regex.escape(css.fileName)}[\"'][^>]*>",
            RegexOption.IGNORE_CASE
        )
        val styleTag = "<style>\n${css.content}\n</style>"
        bundled = when {
            linkRegex.containsMatchIn(bundled) -> bundled.replace(linkRegex, styleTag)
            linkByNameRegex.containsMatchIn(bundled) -> bundled.replace(linkByNameRegex, styleTag)
            else -> bundled
        }
    }

    // Inline local JS files
    val jsFiles = files.filter { it.path.endsWith(".js", ignoreCase = true) }
    jsFiles.forEach { js ->
        val scriptRegex = Regex(
            "<script[^>]+src=[\"']\\.?/?${Regex.escape(js.path)}[\"'][^>]*>\\s*</script>",
            RegexOption.IGNORE_CASE
        )
        val scriptByNameRegex = Regex(
            "<script[^>]+src=[\"']\\.?/?${Regex.escape(js.fileName)}[\"'][^>]*>\\s*</script>",
            RegexOption.IGNORE_CASE
        )
        val safeJs = js.content.replace("</script", "<\\/script")
        val scriptTag = "<script>\n$safeJs\n</script>"
        bundled = when {
            scriptRegex.containsMatchIn(bundled) -> bundled.replace(scriptRegex, scriptTag)
            scriptByNameRegex.containsMatchIn(bundled) -> bundled.replace(scriptByNameRegex, scriptTag)
            else -> bundled
        }
    }

    // Inject lightweight runtime error forwarder + strict Content-Security-Policy blocking parent/file escapes
    val guardHead = """
        <meta http-equiv="Content-Security-Policy" content="default-src 'none'; script-src 'unsafe-inline'; style-src 'unsafe-inline'; img-src data: https:; connect-src 'none'; form-action 'none';" />
        <script>
          window.addEventListener('error', function(e) {
            console.error(e.message + ' @ ' + (e.lineno || 0));
          });
          window.addEventListener('unhandledrejection', function(e) {
            console.error('Unhandled Promise Rejection: ' + (e.reason && e.reason.message ? e.reason.message : String(e.reason)));
          });
        </script>
    """.trimIndent()

    return if (bundled.contains("<head>", ignoreCase = true)) {
        bundled.replaceFirst(Regex("<head>", RegexOption.IGNORE_CASE), "<head>\n$guardHead\n")
    } else {
        "$guardHead\n$bundled"
    }
}
