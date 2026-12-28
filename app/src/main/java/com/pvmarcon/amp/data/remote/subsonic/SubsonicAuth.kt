package com.pvmarcon.amp.data.remote.subsonic

import com.pvmarcon.amp.domain.model.AuthMode
import com.pvmarcon.amp.domain.model.ServerConfig
import com.pvmarcon.amp.domain.model.TranscodingProfile
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.security.MessageDigest
import java.security.SecureRandom

object SubsonicAuth {

    const val API_VERSION = "1.16.1"
    const val CLIENT_NAME = "amp"
    const val FORMAT = "json"

    private const val SALT_CHARS = "abcdefghijklmnopqrstuvwxyz0123456789"
    private val secureRandom = SecureRandom()

    fun normalizeBaseUrl(baseUrl: String): String {
        return baseUrl.trim().trimEnd('/')
    }

    fun endpointUrl(baseUrl: String, endpoint: String): String {
        val normalized = normalizeBaseUrl(baseUrl)
        val cleanEndpoint = endpoint.trimStart('/')
        return "$normalized/rest/$cleanEndpoint"
    }

    fun md5Hex(input: String): String {
        val digest = MessageDigest.getInstance("MD5").digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString(separator = "") { byte -> "%02x".format(byte) }
    }

    fun generateSalt(length: Int = 12): String {
        return buildString(length) {
            repeat(length) {
                append(SALT_CHARS[secureRandom.nextInt(SALT_CHARS.length)])
            }
        }
    }

    fun deterministicCoverSalt(config: ServerConfig): String {
        return md5Hex("${normalizeBaseUrl(config.baseUrl)}:${config.username}:amp-cover").take(12)
    }

    fun buildAuthQueryMap(
        config: ServerConfig,
        salt: String = generateSalt()
    ): Map<String, String> {
        val params = linkedMapOf(
            "v" to API_VERSION,
            "c" to CLIENT_NAME,
            "f" to FORMAT
        )
        when (config.authMode) {
            AuthMode.SUBSONIC_TOKEN -> {
                params["u"] = config.username
                params["s"] = salt
                params["t"] = md5Hex(config.passwordOrApiKey + salt)
            }
            AuthMode.API_KEY -> {
                params["apiKey"] = config.passwordOrApiKey
            }
        }
        return params
    }

    fun buildStreamUrl(
        config: ServerConfig,
        songId: String,
        profile: TranscodingProfile = TranscodingProfile(),
        salt: String = generateSalt()
    ): String {
        val base = endpointUrl(config.baseUrl, "stream")
        val httpUrl = base.toHttpUrlOrNull()
            ?: throw IllegalArgumentException("URL do servidor inválida: ${config.baseUrl}")

        val builder = httpUrl.newBuilder()
        buildAuthQueryMap(config, salt).forEach { (key, value) ->
            builder.addQueryParameter(key, value)
        }
        builder.addQueryParameter("id", songId)

        if (profile.format.isNotBlank() && !profile.format.equals("raw", ignoreCase = true)) {
            builder.addQueryParameter("format", profile.format.lowercase())
        }
        if (profile.maxBitRateKbps > 0) {
            builder.addQueryParameter("maxBitRate", profile.maxBitRateKbps.toString())
        }

        return builder.build().toString()
    }

    fun buildCoverArtUrl(
        config: ServerConfig,
        coverArtId: String,
        sizePx: Int? = 600,
        salt: String = deterministicCoverSalt(config)
    ): String {
        val base = endpointUrl(config.baseUrl, "getCoverArt")
        val httpUrl = base.toHttpUrlOrNull()
            ?: throw IllegalArgumentException("URL do servidor inválida: ${config.baseUrl}")

        val builder = httpUrl.newBuilder()
        buildAuthQueryMap(config, salt).forEach { (key, value) ->
            builder.addQueryParameter(key, value)
        }
        builder.addQueryParameter("id", coverArtId)
        if (sizePx != null && sizePx > 0) {
            builder.addQueryParameter("size", sizePx.toString())
        }

        return builder.build().toString()
    }
}
