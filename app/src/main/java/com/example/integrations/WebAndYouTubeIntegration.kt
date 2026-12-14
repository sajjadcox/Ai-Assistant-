package com.example.integrations

import android.content.Context
import android.content.Intent
import android.net.Uri
import java.net.URLEncoder

enum class SearchEngineTarget {
    GOOGLE,
    BING,
    YOUTUBE
}

class WebAndYouTubeIntegration(private val context: Context) {

    fun buildSearchUrl(query: String, engine: SearchEngineTarget): String {
        val encoded = URLEncoder.encode(query.trim(), "UTF-8")
        return when (engine) {
            SearchEngineTarget.GOOGLE -> "https://www.google.com/search?q=$encoded"
            SearchEngineTarget.BING -> "https://www.bing.com/search?q=$encoded"
            SearchEngineTarget.YOUTUBE -> "https://www.youtube.com/results?search_query=$encoded"
        }
    }

    fun openUrlInBrowser(url: String): Boolean {
        val normalized = if (url.startsWith("http://") || url.startsWith("https://")) url else "https://$url"
        return runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(normalized)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun openYouTubeQueryOrVideo(queryOrUrl: String): Result<String> {
        val trimmed = queryOrUrl.trim()
        if (trimmed.contains("youtube.com", ignoreCase = true) ||
            trimmed.contains("youtu.be", ignoreCase = true)
        ) {
            val url = if (trimmed.startsWith("http")) trimmed else "https://$trimmed"
            val opened = openUrlInBrowser(url)
            return if (opened) {
                Result.success("Opened YouTube video link: $url")
            } else {
                Result.failure(IllegalStateException("Could not open YouTube link."))
            }
        }

        if (trimmed.isEmpty()) {
            val ytLaunch = context.packageManager.getLaunchIntentForPackage("com.google.android.youtube")
            if (ytLaunch != null) {
                ytLaunch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(ytLaunch)
                return Result.success("Opened YouTube app.")
            }
            openUrlInBrowser("https://www.youtube.com")
            return Result.success("Opened YouTube in browser.")
        }

        // Try official YouTube app search intent first
        val appIntent = Intent(Intent.ACTION_SEARCH).apply {
            `package` = "com.google.android.youtube"
            putExtra("query", trimmed)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val appSucceeded = runCatching {
            context.startActivity(appIntent)
            true
        }.getOrDefault(false)

        if (appSucceeded) {
            return Result.success("Handed off search '$trimmed' to the YouTube app.")
        }

        val webUrl = buildSearchUrl(trimmed, SearchEngineTarget.YOUTUBE)
        return if (openUrlInBrowser(webUrl)) {
            Result.success("YouTube app unavailable; opened '$trimmed' in browser.")
        } else {
            Result.failure(IllegalStateException("Unable to launch YouTube or browser."))
        }
    }

    fun shareText(title: String, body: String): Boolean {
        return runCatching {
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, title)
                putExtra(Intent.EXTRA_TEXT, body)
            }
            val chooser = Intent.createChooser(sendIntent, title).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            true
        }.getOrDefault(false)
    }
}
