package com.minimal.pdfreader.ui

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Brightness4
import androidx.compose.material.icons.filled.Brightness7
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.minimal.pdfreader.data.PdfRendererManager
import com.minimal.pdfreader.data.PdfTextSearcher
import com.minimal.pdfreader.data.SearchMatch
import com.minimal.pdfreader.ui.theme.AccentRed
import com.minimal.pdfreader.ui.theme.BorderSubtle
import com.minimal.pdfreader.ui.theme.DarkCard
import com.minimal.pdfreader.ui.theme.DarkSurface
import com.minimal.pdfreader.ui.theme.MutedText
import com.minimal.pdfreader.ui.theme.PureBlack
import com.minimal.pdfreader.ui.theme.PureWhite
import kotlinx.coroutines.launch

private val InvertColorMatrix = ColorMatrix(
    floatArrayOf(
        -1.0f,  0.0f,  0.0f, 0.0f, 255.0f,
         0.0f, -1.0f,  0.0f, 0.0f, 255.0f,
         0.0f,  0.0f, -1.0f, 0.0f, 255.0f,
         0.0f,  0.0f,  0.0f, 1.0f,   0.0f
    )
)

val HighlightYellow = Color(0xFFFFD600)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PdfViewerScreen(
    uri: Uri,
    fileName: String,
    pdfManager: PdfRendererManager,
    pageCount: Int,
    onBackClick: () -> Unit,
    onPickNewPdf: () -> Unit
) {
    val context = LocalContext.current
    val keyboardController = LocalSoftwareKeyboardController.current
    var showControls by remember { mutableStateOf(true) }
    var isAmoledDark by remember { mutableStateOf(false) }
    var scale by remember { mutableFloatStateOf(1f) }
    var offsetX by remember { mutableFloatStateOf(0f) }
    var offsetY by remember { mutableFloatStateOf(0f) }

    // Search state
    var isSearchActive by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var searchMatches by remember { mutableStateOf<List<SearchMatch>>(emptyList()) }
    var currentMatchIndex by remember { mutableIntStateOf(0) }
    var isSearching by remember { mutableStateOf(false) }

    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()

    var isDraggingSlider by remember { mutableStateOf(false) }
    var sliderDragValue by remember { mutableFloatStateOf(1f) }

    // Continuous fractional scroll position for 120Hz smooth scrubbing
    val continuousProgress by remember {
        derivedStateOf {
            val firstIndex = listState.firstVisibleItemIndex
            val offset = listState.firstVisibleItemScrollOffset
            val layoutInfo = listState.layoutInfo
            val itemInfo = layoutInfo.visibleItemsInfo.firstOrNull { it.index == firstIndex }
            val itemSize = (itemInfo?.size ?: 1).coerceAtLeast(1)
            val fraction = (offset.toFloat() / itemSize.toFloat()).coerceIn(0f, 1f)

            if (firstIndex == 0) {
                1f
            } else {
                (firstIndex.toFloat() + fraction).coerceIn(1f, pageCount.toFloat())
            }
        }
    }

    val displayPageNumber = if (isDraggingSlider) {
        sliderDragValue.toInt().coerceIn(1, pageCount)
    } else {
        continuousProgress.toInt().coerceIn(1, pageCount)
    }

    val activeSliderPosition = if (isDraggingSlider) sliderDragValue else continuousProgress

    fun executeSearch(query: String) {
        if (query.trim().isEmpty()) {
            searchMatches = emptyList()
            return
        }
        coroutineScope.launch {
            isSearching = true
            val results = PdfTextSearcher.search(context, uri, query, pageCount)
            searchMatches = results
            currentMatchIndex = 0
            isSearching = false
            if (results.isNotEmpty()) {
                val targetPage = results[0].pageIndex + 1
                listState.animateScrollToItem(targetPage, -220)
            }
        }
    }

    fun jumpToMatch(index: Int) {
        if (searchMatches.isEmpty()) return
        val clamped = index.coerceIn(0, searchMatches.size - 1)
        currentMatchIndex = clamped
        val targetPage = searchMatches[clamped].pageIndex + 1
        coroutineScope.launch {
            listState.animateScrollToItem(targetPage, -220)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(if (isAmoledDark) PureBlack else Color(0xFF161616))
            .pointerInput(Unit) {
                detectTransformGestures { _, pan, zoom, _ ->
                    scale = (scale * zoom).coerceIn(1f, 3.5f)
                    if (scale > 1f) {
                        offsetX = (offsetX + pan.x).coerceIn(-500f * (scale - 1), 500f * (scale - 1))
                        offsetY = (offsetY + pan.y).coerceIn(-1000f * (scale - 1), 1000f * (scale - 1))
                    } else {
                        offsetX = 0f
                        offsetY = 0f
                    }
                }
            }
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() }
            ) {
                if (isSearchActive) {
                    keyboardController?.hide()
                } else {
                    showControls = !showControls
                }
            }
    ) {
        // PDF Virtualized Scrollable Pages
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer(
                    scaleX = scale,
                    scaleY = scale,
                    translationX = offsetX,
                    translationY = offsetY
                ),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            item {
                Spacer(modifier = Modifier.height(110.dp))
            }

            items(count = pageCount) { pageIndex ->
                val matchingItem = searchMatches.firstOrNull { it.pageIndex == pageIndex }
                val isFocusedMatch = searchMatches.getOrNull(currentMatchIndex)?.pageIndex == pageIndex

                PdfPageItem(
                    pdfManager = pdfManager,
                    pageIndex = pageIndex,
                    isAmoledDark = isAmoledDark,
                    searchMatch = matchingItem,
                    isFocusedMatch = isFocusedMatch
                )
            }

            item {
                Spacer(modifier = Modifier.height(80.dp))
            }
        }

        // Top Navigation Bar / Search Bar
        AnimatedVisibility(
            visible = showControls,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter)
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                shape = RoundedCornerShape(22.dp),
                color = DarkCard.copy(alpha = 0.92f),
                border = androidx.compose.foundation.BorderStroke(1.dp, BorderSubtle)
            ) {
                if (isSearchActive) {
                    // Active Search Input Header
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = {
                            isSearchActive = false
                            searchQuery = ""
                            searchMatches = emptyList()
                            keyboardController?.hide()
                        }) {
                            Icon(
                                imageVector = Icons.Filled.ArrowBack,
                                contentDescription = "Close search",
                                tint = PureWhite
                            )
                        }

                        Box(modifier = Modifier.weight(1f).padding(horizontal = 4.dp)) {
                            if (searchQuery.isEmpty()) {
                                Text(
                                    text = "Find text in document...",
                                    color = MutedText,
                                    fontSize = 14.sp
                                )
                            }
                            BasicTextField(
                                value = searchQuery,
                                onValueChange = {
                                    searchQuery = it
                                    executeSearch(it)
                                },
                                singleLine = true,
                                textStyle = TextStyle(
                                    color = PureWhite,
                                    fontSize = 14.sp,
                                    fontFamily = FontFamily.Default
                                ),
                                cursorBrush = SolidColor(AccentRed),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                keyboardActions = KeyboardActions(onSearch = {
                                    executeSearch(searchQuery)
                                    keyboardController?.hide()
                                }),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        if (isSearching) {
                            CircularProgressIndicator(
                                color = AccentRed,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp).padding(end = 6.dp)
                            )
                        } else if (searchMatches.isNotEmpty()) {
                            Text(
                                text = "${currentMatchIndex + 1}/${searchMatches.size}",
                                color = HighlightYellow,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                                modifier = Modifier.padding(horizontal = 4.dp)
                            )

                            IconButton(
                                onClick = { jumpToMatch(currentMatchIndex - 1) },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.KeyboardArrowUp,
                                    contentDescription = "Previous match",
                                    tint = PureWhite
                                )
                            }

                            IconButton(
                                onClick = { jumpToMatch(currentMatchIndex + 1) },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.KeyboardArrowDown,
                                    contentDescription = "Next match",
                                    tint = PureWhite
                                )
                            }
                        } else if (searchQuery.isNotEmpty()) {
                            Text(
                                text = "0",
                                color = MutedText,
                                fontSize = 12.sp,
                                fontFamily = FontFamily.Monospace,
                                modifier = Modifier.padding(horizontal = 6.dp)
                            )
                        }
                    }
                } else {
                    // Standard Top Bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = onBackClick) {
                            Icon(
                                imageVector = Icons.Filled.ArrowBack,
                                contentDescription = "Back",
                                tint = PureWhite
                            )
                        }

                        Column(modifier = Modifier.weight(1f).padding(horizontal = 6.dp)) {
                            Text(
                                text = fileName.ifEmpty { "Document" },
                                color = PureWhite,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1
                            )
                            Text(
                                text = "$displayPageNumber of $pageCount pages",
                                color = MutedText,
                                fontSize = 11.sp
                            )
                        }

                        // Search Button
                        IconButton(onClick = { isSearchActive = true }) {
                            Icon(
                                imageVector = Icons.Filled.Search,
                                contentDescription = "Search text",
                                tint = PureWhite
                            )
                        }

                        // AMOLED Invert Toggle
                        IconButton(onClick = { isAmoledDark = !isAmoledDark }) {
                            Icon(
                                imageVector = if (isAmoledDark) Icons.Filled.Brightness7 else Icons.Filled.Brightness4,
                                contentDescription = "Toggle AMOLED Dark Mode",
                                tint = if (isAmoledDark) AccentRed else PureWhite
                            )
                        }

                        // Open Another PDF
                        IconButton(onClick = onPickNewPdf) {
                            Icon(
                                imageVector = Icons.Filled.FolderOpen,
                                contentDescription = "Open file",
                                tint = PureWhite
                            )
                        }
                    }
                }
            }
        }

        // Bottom 40% Thinner Scrubber Bar
        AnimatedVisibility(
            visible = showControls,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 10.dp),
                shape = RoundedCornerShape(18.dp),
                color = DarkCard.copy(alpha = 0.92f),
                border = androidx.compose.foundation.BorderStroke(1.dp, BorderSubtle)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "$displayPageNumber / $pageCount",
                        color = PureWhite,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier.width(62.dp)
                    )

                    if (pageCount > 1) {
                        Slider(
                            value = activeSliderPosition,
                            onValueChange = { targetPage ->
                                isDraggingSlider = true
                                sliderDragValue = targetPage
                                coroutineScope.launch {
                                    val targetIndex = targetPage.toInt().coerceIn(1, pageCount)
                                    val fraction = targetPage - targetIndex
                                    listState.scrollToItem(targetIndex, (fraction * 1000).toInt())
                                }
                            },
                            onValueChangeFinished = {
                                isDraggingSlider = false
                            },
                            valueRange = 1f..pageCount.toFloat(),
                            colors = SliderDefaults.colors(
                                thumbColor = AccentRed,
                                activeTrackColor = PureWhite,
                                inactiveTrackColor = BorderSubtle
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(20.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun PdfPageItem(
    pdfManager: PdfRendererManager,
    pageIndex: Int,
    isAmoledDark: Boolean,
    searchMatch: SearchMatch? = null,
    isFocusedMatch: Boolean = false
) {
    val bitmapState = produceState<Bitmap?>(initialValue = null, key1 = pageIndex) {
        value = pdfManager.getPageBitmap(pageIndex)
    }

    val bitmap = bitmapState.value

    Column(
        modifier = Modifier.fillMaxWidth(0.96f),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Highlight indicator banner if match found
        if (searchMatch != null) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp),
                shape = RoundedCornerShape(8.dp),
                color = if (isFocusedMatch) AccentRed.copy(alpha = 0.22f) else HighlightYellow.copy(alpha = 0.15f),
                border = androidx.compose.foundation.BorderStroke(
                    1.dp,
                    if (isFocusedMatch) AccentRed else HighlightYellow.copy(alpha = 0.50f)
                )
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "PAGE ${pageIndex + 1} (${searchMatch.count}x)",
                        color = if (isFocusedMatch) AccentRed else HighlightYellow,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = searchMatch.snippet,
                        color = PureWhite,
                        fontSize = 12.sp,
                        maxLines = 1,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(6.dp))
                .border(
                    width = if (isFocusedMatch) 2.dp else if (searchMatch != null) 1.dp else 0.dp,
                    color = if (isFocusedMatch) AccentRed else if (searchMatch != null) HighlightYellow.copy(alpha = 0.5f) else Color.Transparent,
                    shape = RoundedCornerShape(6.dp)
                )
                .background(if (isAmoledDark) PureBlack else Color.White),
            contentAlignment = Alignment.Center
        ) {
            if (bitmap != null) {
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = "Page ${pageIndex + 1}",
                    contentScale = ContentScale.FillWidth,
                    colorFilter = if (isAmoledDark) ColorFilter.colorMatrix(InvertColorMatrix) else null,
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(480.dp)
                        .background(DarkSurface),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(
                        color = AccentRed,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
        }
    }
}
