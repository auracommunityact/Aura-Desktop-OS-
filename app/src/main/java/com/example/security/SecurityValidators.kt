package com.example.security

import java.net.URI

/**
 * Input validation helpers enforcing HTTPS/WSS-only transport and safe file/path boundaries.
 */
object SecurityValidators {
    private val INVALID_FILENAME_CHARS = Regex("[/\\\\\\u0000-\\u001F<>:\"|?*]")

    fun validateHttpsApiUrl(rawUrl: String): Result<String> {
        val trimmed = rawUrl.trim().trimEnd('/')
        if (trimmed.isEmpty()) {
            return Result.failure(IllegalArgumentException("Server API URL is not configured."))
        }
        val uri = try {
            URI(trimmed)
        } catch (_: Exception) {
            return Result.failure(IllegalArgumentException("Invalid URL syntax."))
        }
        if (!uri.scheme.equals("https", ignoreCase = true)) {
            return Result.failure(IllegalArgumentException("Only secure HTTPS server URLs are permitted."))
        }
        if (uri.host.isNullOrBlank()) {
            return Result.failure(IllegalArgumentException("Server URL must include a valid host."))
        }
        if (!uri.userInfo.isNullOrEmpty()) {
            return Result.failure(IllegalArgumentException("Embedded credentials in URLs are not allowed."))
        }
        return Result.success(trimmed)
    }

    fun validateWssGatewayUrl(rawUrl: String): Result<String> {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) {
            return Result.failure(IllegalArgumentException("WebSocket gateway URL is missing."))
        }
        val uri = try {
            URI(trimmed)
        } catch (_: Exception) {
            return Result.failure(IllegalArgumentException("Invalid WebSocket URL syntax."))
        }
        if (!uri.scheme.equals("wss", ignoreCase = true)) {
            return Result.failure(IllegalArgumentException("Remote desktop transport must use secure WSS."))
        }
        if (uri.host.isNullOrBlank()) {
            return Result.failure(IllegalArgumentException("WebSocket URL must include a valid host."))
        }
        if (!uri.userInfo.isNullOrEmpty()) {
            return Result.failure(IllegalArgumentException("Embedded credentials in WebSocket URLs are not allowed."))
        }
        return Result.success(trimmed)
    }

    fun validateRemoteFileName(rawName: String): Result<String> {
        val trimmed = rawName.trim()
        if (trimmed.isEmpty() || trimmed.length > 255) {
            return Result.failure(IllegalArgumentException("Filename must be between 1 and 255 characters."))
        }
        if (trimmed == "." || trimmed == ".." || trimmed.contains("..")) {
            return Result.failure(IllegalArgumentException("Invalid relative path sequence in filename."))
        }
        if (INVALID_FILENAME_CHARS.containsMatchIn(trimmed)) {
            return Result.failure(IllegalArgumentException("Filename contains disallowed characters."))
        }
        return Result.success(trimmed)
    }

    fun validateRemoteDirectoryPath(rawPath: String): Result<String> {
        val trimmed = rawPath.trim()
        if (trimmed.isEmpty() || trimmed == "~") return Result.success("~")
        if (trimmed.contains("..") || trimmed.contains('\u0000') || trimmed.startsWith("/")) {
            return Result.failure(IllegalArgumentException("Path must stay within the authenticated user home directory (~)."))
        }
        return Result.success(trimmed.trimEnd('/'))
    }
}
