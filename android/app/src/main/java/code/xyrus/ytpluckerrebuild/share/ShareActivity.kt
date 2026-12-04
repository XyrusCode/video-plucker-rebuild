package code.xyrus.ytpluckerrebuild.share

import android.content.ContentResolver
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Parcelable
import android.util.Base64
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import code.xyrus.ytpluckerrebuild.MainActivity
import code.xyrus.ytpluckerrebuild.core.domain.PromptAttachment
import code.xyrus.ytpluckerrebuild.core.domain.SettingsRepository
import code.xyrus.ytpluckerrebuild.core.domain.ShareRepository
import code.xyrus.ytpluckerrebuild.core.domain.SharedContent
import code.xyrus.ytpluckerrebuild.core.ui.resources.Res
import code.xyrus.ytpluckerrebuild.core.ui.resources.oc_share_nothing
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.getString
import org.koin.android.ext.android.inject

/**
 * The entry of Android's share menu (enabled by the Settings switch). Without UI: it reads the
 * shared text and copies the images at once, while the sender's read permission lasts, keeps
 * them as the waiting share and brings the app forward.
 */
class ShareActivity : ComponentActivity() {

    private val shares: ShareRepository by inject()
    private val settings: SettingsRepository by inject()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val request = if (settings.settings.value.showInShareMenu) parse(intent) else null
        lifecycleScope.launch {
            if (request == null) {
                nothingToShare()
                return@launch
            }
            val images = withContext(Dispatchers.IO) { request.images.map { readSharedImage(contentResolver, Uri.parse(it)) } }
            val content = SharedContent(
                text = request.text,
                attachments = images.filterNotNull(),
                skipped = request.rejected + images.count { it == null },
                truncated = request.truncated,
            )
            if (content.isEmpty) {
                nothingToShare()
                return@launch
            }
            shares.offer(content)
            startActivity(
                Intent(this@ShareActivity, MainActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            )
            finish()
        }
    }

    private suspend fun nothingToShare() {
        Toast.makeText(this, getString(Res.string.oc_share_nothing), Toast.LENGTH_SHORT).show()
        finish()
    }

    private fun parse(intent: Intent?): ShareRequest? {
        intent ?: return null
        return try {
            ShareIntents.parse(
                action = intent.action,
                type = intent.type,
                text = intent.getCharSequenceExtra(Intent.EXTRA_TEXT),
                subject = intent.getCharSequenceExtra(Intent.EXTRA_SUBJECT),
                streams = streams(intent),
                ownPackage = packageName,
            )
        } catch (_: RuntimeException) {
            // Malformed extras (wrong types, unparcelable values) from the other app.
            null
        }
    }

    private fun streams(intent: Intent): List<String?> {
        val uris: List<Parcelable?> = if (intent.action == ShareIntents.ACTION_SEND_MULTIPLE) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM, Uri::class.java)
            } else {
                @Suppress("DEPRECATION")
                intent.getParcelableArrayListExtra<Parcelable>(Intent.EXTRA_STREAM)
            }.orEmpty()
        } else {
            listOfNotNull(
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra<Parcelable>(Intent.EXTRA_STREAM)
                },
            )
        }
        return uris.map { (it as? Uri)?.toString() }
    }
}

/** Largest shared image kept, as bytes. */
private const val MAX_SHARED_IMAGE_BYTES = 10 * 1024 * 1024

/** Copies a shared image into a `data:` URI; null when it cannot be read or is too large. */
private fun readSharedImage(resolver: ContentResolver, uri: Uri): PromptAttachment? = try {
    val mime = resolver.getType(uri) ?: return null
    if (!mime.startsWith("image/")) return null
    val bytes = resolver.openInputStream(uri)?.use { it.readBytes() } ?: return null
    if (bytes.size > MAX_SHARED_IMAGE_BYTES) return null
    PromptAttachment(
        uri = "data:" + mime + ";base64," + Base64.encodeToString(bytes, Base64.NO_WRAP),
        name = "shared-image",
        mime = mime,
    )
} catch (_: Exception) {
    null
}
