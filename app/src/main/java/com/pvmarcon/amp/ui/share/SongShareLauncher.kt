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
import com.pvmarcon.amp.R
import com.pvmarcon.amp.ui.locale.AppLocaleHelper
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
    private val WHATSAPP_PACKAGES = listOf("com.whatsapp", "com.whatsapp.w4b")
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

    fun isWhatsAppInstalled(context: Context): Boolean = resolveWhatsAppPackage(context) != null

    private fun resolveWhatsAppPackage(context: Context): String? {
        return WHATSAPP_PACKAGES.firstOrNull { pkg ->
            runCatching {
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = MIME_IMAGE_PNG
                    setPackage(pkg)
                }
                context.packageManager.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY) != null
            }.getOrDefault(false)
        }
    }

    fun shareToWhatsApp(
        context: Context,
        imageFile: File,
        caption: String
    ): Boolean {
        val targetPackage = resolveWhatsAppPackage(context)
            ?: return shareGeneric(context, imageFile, caption)

        return try {
            val uri = FileProvider.getUriForFile(
                context,
                "${BuildConfig.APPLICATION_ID}.fileprovider",
                imageFile
            )
            context.grantUriPermission(
                targetPackage,
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = MIME_IMAGE_PNG
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_TEXT, caption)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                clipData = ClipData.newUri(context.contentResolver, "amp", uri)
                setPackage(targetPackage)
                if (context !is Activity) {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }
            context.startActivity(sendIntent)
            true
        } catch (_: ActivityNotFoundException) {
            shareGeneric(context, imageFile, caption)
        } catch (_: SecurityException) {
            shareGeneric(context, imageFile, caption)
        } catch (_: IllegalArgumentException) {
            false
        }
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
            val chooserTitle = AppLocaleHelper.localizedContext(context)
                .getString(R.string.share_sheet_title)
            val chooser = Intent.createChooser(sendIntent, chooserTitle).apply {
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
        fallbackCaption: String = AppLocaleHelper.localizedContext(context)
            .getString(R.string.share_listening_on_amp),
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
            val clipLabel = AppLocaleHelper.localizedContext(context)
                .getString(R.string.share_clipboard_link_label)
            clipboard.setPrimaryClip(ClipData.newPlainText(clipLabel, url))
            true
        }.getOrDefault(false)
    }
}
