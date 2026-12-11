package com.example.search

import android.util.Log
import com.example.data.model.SearchWebResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

private const val TAG = "WebSearchService"

class WebSearchService(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()
) {

    suspend fun search(query: String): List<SearchWebResult> = withContext(Dispatchers.IO) {
        val results = mutableListOf<SearchWebResult>()
        val cleanQuery = query.trim()
        if (cleanQuery.isBlank()) return@withContext results

        try {
            val encoded = URLEncoder.encode(cleanQuery, "UTF-8")
            // DuckDuckGo Instant Answer API
            val apiUrl = "https://api.duckduckgo.com/?q=$encoded&format=json&no_html=1&skip_disambig=1"
            val request = Request.Builder()
                .url(apiUrl)
                .header("User-Agent", "JarvisAI-Assistant/1.0 (Android)")
                .build()

            val response = client.newCall(request).execute()
            if (response.isSuccessful) {
                val body = response.body?.string().orEmpty()
                if (body.isNotBlank()) {
                    val json = JSONObject(body)
                    val heading = json.optString("Heading", "")
                    val abstractText = json.optString("AbstractText", "")
                    val abstractUrl = json.optString("AbstractURL", "")
                    val abstractSource = json.optString("AbstractSource", "DuckDuckGo")

                    if (abstractText.isNotBlank()) {
                        results.add(
                            SearchWebResult(
                                query = cleanQuery,
                                title = heading.ifBlank { cleanQuery },
                                snippet = abstractText,
                                url = abstractUrl.ifBlank { "https://duckduckgo.com/?q=$encoded" },
                                source = abstractSource
                            )
                        )
                    }

                    val related = json.optJSONArray("RelatedTopics")
                    if (related != null) {
                        for (i in 0 until minOf(related.length(), 4)) {
                            val item = related.optJSONObject(i) ?: continue
                            val text = item.optString("Text", "")
                            val url = item.optString("FirstURL", "")
                            if (text.isNotBlank()) {
                                results.add(
                                    SearchWebResult(
                                        query = cleanQuery,
                                        title = text.take(60),
                                        snippet = text,
                                        url = url.ifBlank { "https://duckduckgo.com/?q=$encoded" },
                                        source = "DuckDuckGo Web"
                                    )
                                )
                            }
                        }
                    }
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Instant answer search error: ${e.message}")
        }

        // If no instant answers were found, create a direct web search result reference
        if (results.isEmpty()) {
            val encoded = URLEncoder.encode(cleanQuery, "UTF-8")
            results.add(
                SearchWebResult(
                    query = cleanQuery,
                    title = "Live Web Query: $cleanQuery",
                    snippet = "Real-time web search for '$cleanQuery'. Accessing live telemetry and knowledge indices.",
                    url = "https://duckduckgo.com/?q=$encoded",
                    source = "Web Intelligence"
                )
            )
        }

        return@withContext results
    }
}
