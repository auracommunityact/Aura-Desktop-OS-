package com.example.win10.browser

import android.content.Context
import com.example.win10.model.SearchEngine
import org.mozilla.geckoview.ContentBlocking
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoRuntimeSettings
import java.net.URLEncoder

/**
 * Process-wide singleton owner of Mozilla [GeckoRuntime] for COREX Browser.
 *
 * GeckoView enforces a single GeckoRuntime instance per Android process;
 * all browser tabs and multiple COREX Browser windows share this runtime
 * while maintaining independent [org.mozilla.geckoview.GeckoSession] instances.
 */
object CorexGeckoRuntime {
    @Volatile
    private var runtime: GeckoRuntime? = null

    fun getOrCreate(context: Context): GeckoRuntime {
        runtime?.let { return it }
        synchronized(this) {
            runtime?.let { return it }
            val appCtx = context.applicationContext
            val cbSettings = ContentBlocking.Settings.Builder()
                .antiTracking(ContentBlocking.AntiTracking.DEFAULT)
                .safeBrowsing(ContentBlocking.SafeBrowsing.DEFAULT)
                .cookieBehavior(ContentBlocking.CookieBehavior.ACCEPT_NON_TRACKERS)
                .build()
            val settings = GeckoRuntimeSettings.Builder()
                .javaScriptEnabled(true)
                .contentBlocking(cbSettings)
                .consoleOutput(false)
                .remoteDebuggingEnabled(false)
                .aboutConfigEnabled(false)
                .build()
            val created = GeckoRuntime.create(appCtx, settings)
            runtime = created
            return created
        }
    }

    fun applyRuntimeSettings(
        context: Context,
        javaScriptEnabled: Boolean,
        cookiesEnabled: Boolean
    ) {
        val rt = getOrCreate(context)
        rt.settings.javaScriptEnabled = javaScriptEnabled
        rt.settings.contentBlocking.setCookieBehavior(
            if (cookiesEnabled) ContentBlocking.CookieBehavior.ACCEPT_NON_TRACKERS
            else ContentBlocking.CookieBehavior.ACCEPT_NONE
        )
    }

    fun resolveInputToUrl(rawInput: String, engine: SearchEngine): String {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return "https://www.google.com"
        if (trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true) ||
            trimmed.startsWith("about:", ignoreCase = true)
        ) {
            return trimmed
        }
        val looksLikeDomain = !trimmed.contains(' ') && trimmed.contains('.')
        return if (looksLikeDomain) {
            "https://$trimmed"
        } else {
            val encoded = URLEncoder.encode(trimmed, "UTF-8")
            "${engine.queryUrlPrefix}$encoded"
        }
    }

    fun extractFileNameFromDisposition(disposition: String?): String? {
        if (disposition.isNullOrBlank()) return null
        val match = Regex("filename\\*?=(?:UTF-8''|\"?)([^\";\\r\\n]+)\"?", RegexOption.IGNORE_CASE)
            .find(disposition)
        return match?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.isNotBlank() }
    }
}
