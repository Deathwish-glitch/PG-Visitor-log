package com.example.ui.screens

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.OpenInBrowser
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.PgSettings
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.SuccessContainer
import com.example.ui.theme.SuccessEmerald
import com.example.ui.viewmodel.AdminDashboardViewModel
import com.example.ui.viewmodel.UiState
import com.example.util.QrCodeGenerator

@Composable
fun AdminQrCodeTab(
    viewModel: AdminDashboardViewModel,
    onShowFeedback: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val settingsState by viewModel.settingsState.collectAsStateWithLifecycle()
    val settings = (settingsState as? UiState.Success)?.data ?: PgSettings()
    val isSaving by viewModel.isSavingSettings.collectAsStateWithLifecycle()

    val hasValidWebUrl = remember(settings) { viewModel.hasConfiguredWebPortal(settings) }
    var urlDraft by rememberSaveable { mutableStateOf("") }
    var initializedDraft by remember { mutableStateOf(false) }
    var showPortalPreview by remember { mutableStateOf(false) }

    LaunchedEffect(settings.webAppUrl) {
        if (!initializedDraft) {
            urlDraft = settings.webAppUrl
            initializedDraft = true
        }
    }

    val qrTargetUrl = remember(settings.webAppUrl) {
        viewModel.resolveQrTargetUrl()
    }
    // 800px crisp black-on-white QR with ISO 4-module quiet zone for Google Lens & all scanners
    val qrBitmap = remember(qrTargetUrl) { QrCodeGenerator.generateQrBitmap(qrTargetUrl, 800) }

    BoxWithConstraints(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        val horizontalPadding = if (maxWidth < 360.dp) 14.dp else 20.dp
        val isCompactWidth = maxWidth < 360.dp
        val qrSize = if (maxWidth < 360.dp) 210.dp else 248.dp

        Column(
            modifier = Modifier
                .widthIn(max = 580.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = horizontalPadding, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = stringResource(R.string.qr_title),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.qr_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }

            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = settings.pgName.ifBlank { com.example.domain.PgQrConfig.DEFAULT_PG_NAME },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = SuccessContainer
                    ) {
                        Text(
                            text = if (hasValidWebUrl) {
                                "Single Permanent QR • Opens Public Web Form"
                            } else {
                                "Single Permanent QR • Google Lens & App Redirect"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = SuccessEmerald,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    // Unclipped pure-white quiet frame with FilterQuality.None for crisp Google Lens recognition
                    Box(
                        modifier = Modifier
                            .background(Color.White)
                            .padding(6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            bitmap = qrBitmap.asImageBitmap(),
                            contentDescription = "Permanent PG entrance registration QR code",
                            filterQuality = FilterQuality.None,
                            modifier = Modifier.size(qrSize)
                        )
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Text(
                            text = qrTargetUrl,
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            // Public Browser URL quick setup card (so Google Lens works cleanly in Chrome/Safari)
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Public Browser Portal URL (Google Lens)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Deploy web_portal/pg_portal_standalone.html + Code.gs (or any HTTPS web form URL) and paste the /exec link below so Google Lens opens the form in any mobile browser without login.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = urlDraft,
                        onValueChange = { urlDraft = it.take(500) },
                        label = { Text("HTTPS Web Portal / Apps Script URL") },
                        placeholder = { Text("https://script.google.com/macros/s/.../exec") },
                        leadingIcon = { Icon(Icons.Outlined.Link, contentDescription = null) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("qr_web_url_input")
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { viewModel.saveWebAppUrl(urlDraft) },
                            enabled = !isSaving,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("save_qr_web_url_button")
                        ) {
                            Text(if (isSaving) "Saving..." else "Save QR URL")
                        }
                        OutlinedButton(
                            onClick = {
                                if (hasValidWebUrl) {
                                    val openIntent = Intent(Intent.ACTION_VIEW, Uri.parse(qrTargetUrl))
                                    runCatching { context.startActivity(openIntent) }
                                        .onFailure { showPortalPreview = true }
                                } else {
                                    showPortalPreview = true
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("preview_web_portal_button")
                        ) {
                            Icon(
                                imageVector = if (hasValidWebUrl) Icons.Outlined.OpenInBrowser else Icons.Outlined.Visibility,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (hasValidWebUrl) "Open URL" else "Preview Form")
                        }
                    }
                }
            }

            if (isCompactWidth) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    QrActionButtons(
                        onDownloadPng = {
                            val poster = QrCodeGenerator.generatePrintablePoster(
                                pgName = settings.pgName,
                                qrUrl = qrTargetUrl
                            )
                            QrCodeGenerator.savePosterToGallery(context, poster, settings.pgName).fold(
                                onSuccess = { msg -> onShowFeedback(msg) },
                                onFailure = { err -> onShowFeedback(err.localizedMessage ?: "Failed to save QR poster") }
                            )
                        },
                        onSharePng = {
                            val poster = QrCodeGenerator.generatePrintablePoster(
                                pgName = settings.pgName,
                                qrUrl = qrTargetUrl
                            )
                            QrCodeGenerator.getShareablePosterUri(context, poster).fold(
                                onSuccess = { uri ->
                                    val intent = Intent(Intent.ACTION_SEND).apply {
                                        type = "image/png"
                                        putExtra(Intent.EXTRA_STREAM, uri)
                                        putExtra(Intent.EXTRA_TEXT, "Scan to register your visit at ${settings.pgName}: $qrTargetUrl")
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    context.startActivity(Intent.createChooser(intent, "Share PG Entrance QR (PNG)"))
                                },
                                onFailure = { err -> onShowFeedback(err.localizedMessage ?: "Failed to share QR poster") }
                            )
                        },
                        stacked = true
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    QrActionButtons(
                        onDownloadPng = {
                            val poster = QrCodeGenerator.generatePrintablePoster(
                                pgName = settings.pgName,
                                qrUrl = qrTargetUrl
                            )
                            QrCodeGenerator.savePosterToGallery(context, poster, settings.pgName).fold(
                                onSuccess = { msg -> onShowFeedback(msg) },
                                onFailure = { err -> onShowFeedback(err.localizedMessage ?: "Failed to save QR poster") }
                            )
                        },
                        onSharePng = {
                            val poster = QrCodeGenerator.generatePrintablePoster(
                                pgName = settings.pgName,
                                qrUrl = qrTargetUrl
                            )
                            QrCodeGenerator.getShareablePosterUri(context, poster).fold(
                                onSuccess = { uri ->
                                    val intent = Intent(Intent.ACTION_SEND).apply {
                                        type = "image/png"
                                        putExtra(Intent.EXTRA_STREAM, uri)
                                        putExtra(Intent.EXTRA_TEXT, "Scan to register your visit at ${settings.pgName}: $qrTargetUrl")
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    context.startActivity(Intent.createChooser(intent, "Share PG Entrance QR (PNG)"))
                                },
                                onFailure = { err -> onShowFeedback(err.localizedMessage ?: "Failed to share QR poster") }
                            )
                        },
                        stacked = false
                    )
                }
            }

            OutlinedButton(
                onClick = {
                    QrCodeGenerator.getShareableSvgUri(context, qrTargetUrl).fold(
                        onSuccess = { uri ->
                            val intent = Intent(Intent.ACTION_SEND).apply {
                                type = "image/svg+xml"
                                putExtra(Intent.EXTRA_STREAM, uri)
                                putExtra(Intent.EXTRA_TEXT, "Vector QR SVG for ${settings.pgName}: $qrTargetUrl")
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            context.startActivity(Intent.createChooser(intent, "Export Entrance QR (SVG)"))
                        },
                        onFailure = { err -> onShowFeedback(err.localizedMessage ?: "Failed to export QR SVG") }
                    )
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("export_qr_svg_button")
            ) {
                Icon(Icons.Outlined.Code, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Export Vector QR (SVG)", style = MaterialTheme.typography.labelLarge)
            }

            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = stringResource(R.string.qr_notice),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            Image(
                painter = painterResource(id = R.drawable.img_pg_building),
                contentDescription = "PG accommodation building illustration",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(130.dp)
                    .clip(RoundedCornerShape(18.dp))
            )
        }
    }

    if (showPortalPreview) {
        WebPortalPreviewDialog(
            pgName = settings.pgName.ifBlank { com.example.domain.PgQrConfig.DEFAULT_PG_NAME },
            onDismiss = { showPortalPreview = false }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun WebPortalPreviewDialog(
    pgName: String,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val htmlContent = remember(pgName) {
        runCatching {
            context.assets.open("pg_portal_standalone.html").bufferedReader().use { it.readText() }
        }.getOrDefault("<html><body><p>Web portal preview unavailable.</p></body></html>")
    }
    val baseOrigin = remember(pgName) {
        "https://pgvisitor.local/?pg=${Uri.encode(pgName)}"
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                Column {
                    TopAppBar(
                        title = {
                            Text(
                                text = "Web Portal Preview",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        },
                        navigationIcon = {
                            IconButton(onClick = onDismiss) {
                                Icon(Icons.Rounded.Close, contentDescription = "Close web portal preview")
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.surface
                        )
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
            }
        ) { innerPadding ->
            AndroidView(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                factory = { ctx ->
                    WebView(ctx).apply {
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.allowFileAccess = false
                        settings.allowContentAccess = false
                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(
                                view: WebView?,
                                request: WebResourceRequest?
                            ): Boolean {
                                val host = request?.url?.host ?: return true
                                return host != "pgvisitor.local"
                            }
                        }
                        loadDataWithBaseURL(baseOrigin, htmlContent, "text/html", "UTF-8", null)
                    }
                }
            )
        }
    }
}

@Composable
private fun QrActionButtons(
    onDownloadPng: () -> Unit,
    onSharePng: () -> Unit,
    stacked: Boolean
) {
    if (stacked) {
        Button(
            onClick = onDownloadPng,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("download_qr_button")
        ) {
            Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Download PNG", style = MaterialTheme.typography.labelLarge)
        }
        OutlinedButton(
            onClick = onSharePng,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("share_qr_button")
        ) {
            Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Share Poster", style = MaterialTheme.typography.labelLarge)
        }
    } else {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Button(
                onClick = onDownloadPng,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(50.dp)
                    .testTag("download_qr_button")
            ) {
                Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Download PNG", style = MaterialTheme.typography.labelLarge)
            }

            OutlinedButton(
                onClick = onSharePng,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(50.dp)
                    .testTag("share_qr_button")
            ) {
                Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Share Poster", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}
