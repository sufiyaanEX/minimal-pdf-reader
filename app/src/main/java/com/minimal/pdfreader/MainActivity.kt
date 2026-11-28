package com.minimal.pdfreader

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.minimal.pdfreader.data.PdfRendererManager
import com.minimal.pdfreader.ui.PdfViewerScreen
import com.minimal.pdfreader.ui.theme.AccentRed
import com.minimal.pdfreader.ui.theme.BorderSubtle
import com.minimal.pdfreader.ui.theme.DarkCard
import com.minimal.pdfreader.ui.theme.MinimalPdfTheme
import com.minimal.pdfreader.ui.theme.MutedText
import com.minimal.pdfreader.ui.theme.PureBlack
import com.minimal.pdfreader.ui.theme.PureWhite
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private lateinit var pdfManager: PdfRendererManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        pdfManager = PdfRendererManager(this)

        setContent {
            MinimalPdfTheme(darkTheme = true) {
                var currentUri by remember { mutableStateOf<Uri?>(null) }
                var currentFileName by remember { mutableStateOf("") }
                var pageCount by remember { mutableIntStateOf(0) }
                var isLoading by remember { mutableStateOf(false) }
                val coroutineScope = rememberCoroutineScope()

                val filePickerLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.OpenDocument()
                ) { uri: Uri? ->
                    uri?.let {
                        currentUri = it
                        currentFileName = getFileNameFromUri(it)
                    }
                }

                fun loadPdf(uri: Uri) {
                    coroutineScope.launch {
                        isLoading = true
                        val result = pdfManager.openUri(uri)
                        result.onSuccess { count ->
                            pageCount = count
                            isLoading = false
                        }.onFailure { err ->
                            isLoading = false
                            Toast.makeText(
                                this@MainActivity,
                                "Failed to open PDF: ${err.localizedMessage}",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    }
                }

                LaunchedEffect(intent) {
                    handleIncomingIntent(intent)?.let { uri ->
                        currentUri = uri
                        currentFileName = getFileNameFromUri(uri)
                    }
                }

                LaunchedEffect(currentUri) {
                    currentUri?.let { loadPdf(it) }
                }

                Box(modifier = Modifier.fillMaxSize().background(PureBlack)) {
                    when {
                        isLoading -> {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    CircularProgressIndicator(
                                        color = AccentRed,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(36.dp)
                                    )
                                    Spacer(modifier = Modifier.height(16.dp))
                                    Text(
                                        text = "OPENING DOCUMENT...",
                                        color = MutedText,
                                        fontSize = 12.sp,
                                        fontFamily = FontFamily.Monospace,
                                        letterSpacing = 2.sp
                                    )
                                }
                            }
                        }
                        currentUri != null && pageCount > 0 -> {
                            PdfViewerScreen(
                                uri = currentUri!!,
                                fileName = currentFileName,
                                pdfManager = pdfManager,
                                pageCount = pageCount,
                                onBackClick = {
                                    currentUri = null
                                    pageCount = 0
                                },
                                onPickNewPdf = {
                                    filePickerLauncher.launch(arrayOf("application/pdf"))
                                }
                            )
                        }
                        else -> {
                            EmptyHomeScreen(
                                onOpenPdfClick = {
                                    filePickerLauncher.launch(arrayOf("application/pdf"))
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        recreate()
    }

    private fun handleIncomingIntent(intent: Intent?): Uri? {
        if (intent == null) return null
        return when (intent.action) {
            Intent.ACTION_VIEW -> intent.data
            Intent.ACTION_SEND -> {
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra<Uri>(Intent.EXTRA_STREAM)
                }
            }
            else -> null
        }
    }

    private fun getFileNameFromUri(uri: Uri): String {
        var name = "Document.pdf"
        try {
            contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (nameIndex != -1 && cursor.moveToFirst()) {
                    name = cursor.getString(nameIndex) ?: name
                }
            }
        } catch (_: Exception) {}
        return name
    }

    override fun onDestroy() {
        super.onDestroy()
        pdfManager.close()
    }
}

@Composable
fun EmptyHomeScreen(onOpenPdfClick: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(76.dp)
                .background(DarkCard, shape = CircleShape)
                .border(1.dp, BorderSubtle, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Filled.Description,
                contentDescription = null,
                tint = PureWhite,
                modifier = Modifier.size(36.dp)
            )
        }

        Spacer(modifier = Modifier.height(24.dp))

        Text(
            text = "MINIMAL PDF",
            color = PureWhite,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace,
            letterSpacing = 3.sp
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = "Ultra-fast, zero-bloat reader.\nTap a PDF in WhatsApp or open from device.",
            color = MutedText,
            fontSize = 14.sp,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            lineHeight = 20.sp
        )

        Spacer(modifier = Modifier.height(36.dp))

        Button(
            onClick = onOpenPdfClick,
            shape = RoundedCornerShape(20.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = PureWhite,
                contentColor = PureBlack
            ),
            modifier = Modifier.height(52.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.FileOpen,
                contentDescription = null,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.padding(horizontal = 4.dp))
            Text(
                text = "Choose PDF File",
                fontWeight = FontWeight.SemiBold,
                fontSize = 15.sp
            )
        }
    }
}
