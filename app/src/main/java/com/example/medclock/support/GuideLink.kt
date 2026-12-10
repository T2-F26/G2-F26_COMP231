package com.example.medclock.support

import java.net.URI

// The URL is supplied by the team, not invented by the application.
object GuideLink {
    fun validatedUrl(raw: String): String? {
        val value = raw.trim()
        if (value.isEmpty()) return null
        val uri = try { URI(value) } catch (_: IllegalArgumentException) { return null }
            catch (_: java.net.URISyntaxException) { return null }
        return value.takeIf {
            uri.scheme.equals("https", ignoreCase = true) &&
                !uri.host.isNullOrBlank() && uri.userInfo == null
        }
    }

    enum class Result { OPENED, NOT_CONFIGURED, OFFLINE, CANNOT_OPEN }

    /** OPENED means Android accepted the launch, not that video playback succeeded. */
    fun open(raw: String, connected: () -> Boolean, launch: (String) -> Boolean): Result {
        val url = validatedUrl(raw) ?: return Result.NOT_CONFIGURED
        return try {
            if (!connected()) Result.OFFLINE
            else if (launch(url)) Result.OPENED else Result.CANNOT_OPEN
        } catch (_: RuntimeException) {
            Result.CANNOT_OPEN
        }
    }
}
