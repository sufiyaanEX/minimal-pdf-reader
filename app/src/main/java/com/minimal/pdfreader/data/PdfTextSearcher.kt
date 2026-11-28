package com.minimal.pdfreader.data

import android.content.Context
import android.net.Uri
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class SearchMatch(
    val pageIndex: Int,
    val count: Int,
    val snippet: String
)

object PdfTextSearcher {

    private var isInitialized = false

    suspend fun search(
        context: Context,
        uri: Uri,
        query: String,
        totalPages: Int
    ): List<SearchMatch> = withContext(Dispatchers.IO) {
        if (query.trim().isEmpty() || totalPages <= 0) return@withContext emptyList()

        val cleanQuery = query.trim().lowercase()
        val results = mutableListOf<SearchMatch>()

        try {
            if (!isInitialized) {
                PDFBoxResourceLoader.init(context.applicationContext)
                isInitialized = true
            }

            context.contentResolver.openInputStream(uri)?.use { inputStream ->
                PDDocument.load(inputStream).use { document ->
                    val stripper = PDFTextStripper()
                    val actualPages = document.numberOfPages.coerceAtMost(totalPages)

                    for (pageIdx in 0 until actualPages) {
                        stripper.startPage = pageIdx + 1
                        stripper.endPage = pageIdx + 1

                        val pageText = try {
                            stripper.getText(document) ?: ""
                        } catch (_: Exception) { "" }

                        val lowerText = pageText.lowercase()

                        if (lowerText.contains(cleanQuery)) {
                            var count = 0
                            var idx = lowerText.indexOf(cleanQuery)
                            var firstSnippet = ""

                            while (idx != -1) {
                                count++
                                if (firstSnippet.isEmpty()) {
                                    val start = (idx - 25).coerceAtLeast(0)
                                    val end = (idx + cleanQuery.length + 35).coerceAtMost(pageText.length)
                                    firstSnippet = "..." + pageText.substring(start, end).replace("\n", " ").trim() + "..."
                                }
                                idx = lowerText.indexOf(cleanQuery, idx + cleanQuery.length)
                            }

                            if (count > 0) {
                                results.add(
                                    SearchMatch(
                                        pageIndex = pageIdx,
                                        count = count,
                                        snippet = firstSnippet
                                    )
                                )
                            }
                        }
                    }
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }

        results
    }
}
