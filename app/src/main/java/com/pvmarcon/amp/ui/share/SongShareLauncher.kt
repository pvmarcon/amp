package com.pvmarcon.amp.ui.share

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.content.FileProvider
import com.pvmarcon.amp.BuildConfig
import java.io.File

/**
 * Outcome of launching an Instagram Stories share intent.
 */
data class InstagramStoryShareResult(
    val launched: Boolean,
    val linkCopiedToClipboard: Boolean = false
)

/**
 * Launches native Android Sharesheet and Instagram Stories intents using FileProvider URIs.
 */
object SongShareLauncher {

    private const val INSTAGRAM_PACKAGE = "com.instagram.android"
    private const val INSTAGRAM_STORY_ACTION = "com.instagram.share.ADD_TO_STORY"
    private const val MIME_IMAGE_PNG = "image/png"

    fun isInstagramInstalled(context: Context): Boolean {
        return runCatching {
            val intent = Intent(INSTAGRAM_STORY_ACTION).apply {
                type = MIME_IMAGE_PNG
                setPackage(INSTAGRAM_PACKAGE)
            }
            context.packageManager.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY) != null
        }.getOrDefault(false)
    }

    fun shareGeneric(
        context: Context,
        imageFile: File,
        caption: String
    ): Boolean {
        return try {
            val uri = FileProvider.getUriForFile(
                context,
                "${BuildConfig.APPLICATION_ID}.fileprovider",
                imageFile
            )
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = MIME_IMAGE_PNG
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_TEXT, caption)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                clipData = ClipData.newUri(context.contentResolver, "amp", uri)
            }
            val chooser = Intent.createChooser(sendIntent, "Compartilhar música").apply {
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                if (context !is Activity) {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }
            context.startActivity(chooser)
            true
        } catch (_: ActivityNotFoundException) {
            false
        } catch (_: SecurityException) {
            false
        } catch (_: IllegalArgumentException) {
            false
        }
    }

    fun shareToInstagramStories(
        context: Context,
        imageFile: File,
        topColorHex: String,
        bottomColorHex: String,
        fallbackCaption: String = "Ouvindo no amp",
        shareUrl: String? = null
    ): InstagramStoryShareResult {
        if (!isInstagramInstalled(context)) {
            return InstagramStoryShareResult(
                launched = shareGeneric(context, imageFile, fallbackCaption)
            )
        }

        val cleanShareUrl = shareUrl?.trim()?.takeIf { it.isNotEmpty() }

        return try {
            val uri = FileProvider.getUriForFile(
                context,
                "${BuildConfig.APPLICATION_ID}.fileprovider",
                imageFile
            )
            context.grantUriPermission(
                INSTAGRAM_PACKAGE,
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
            val copied = if (cleanShareUrl != null) {
                copyShareLinkToClipboard(context, cleanShareUrl)
            } else {
                false
            }
            val storyIntent = Intent(INSTAGRAM_STORY_ACTION).apply {
                setDataAndType(uri, MIME_IMAGE_PNG)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                putExtra("top_background_color", topColorHex)
                putExtra("bottom_background_color", bottomColorHex)
                if (cleanShareUrl != null) {
                    putExtra("content_url", cleanShareUrl)
                }
                setPackage(INSTAGRAM_PACKAGE)
                if (context !is Activity) {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }
            context.startActivity(storyIntent)
            InstagramStoryShareResult(launched = true, linkCopiedToClipboard = copied)
        } catch (_: ActivityNotFoundException) {
            InstagramStoryShareResult(
                launched = shareGeneric(context, imageFile, fallbackCaption)
            )
        } catch (_: SecurityException) {
            InstagramStoryShareResult(
                launched = shareGeneric(context, imageFile, fallbackCaption)
            )
        } catch (_: IllegalArgumentException) {
            InstagramStoryShareResult(launched = false)
        }
    }

    private fun copyShareLinkToClipboard(context: Context, url: String): Boolean {
        return runCatching {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                ?: return false
            clipboard.setPrimaryClip(ClipData.newPlainText("Link da música", url))
            true
        }.getOrDefault(false)
    }
}
