package code.xyrus.ytpluckerrebuild.feature.cookies

import android.app.Application
import android.util.Log
import androidx.lifecycle.viewModelScope
import code.xyrus.ytpluckerrebuild.core.data.prefs.AppPreferences
import code.xyrus.ytpluckerrebuild.core.domain.model.SUPPORTED_PLATFORMS
import code.xyrus.ytpluckerrebuild.core.domain.model.platformForCookieKey
import code.xyrus.ytpluckerrebuild.core.mvi.BaseViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class CookiesViewModel(
    private val app: Application,
    private val preferences: AppPreferences,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : BaseViewModel<CookiesState, CookiesEvent, CookiesEffect>(CookiesState()) {

    init {
        observeState()
    }

    override fun onEvent(event: CookiesEvent) {
        when (event) {
            is CookiesEvent.LoginRequested -> onLoginRequested(event.key)
            is CookiesEvent.ImportRequested -> sendEffect(CookiesEffect.LaunchFilePicker(event.key))
            is CookiesEvent.SaveLoginCookies -> onSaveLoginCookies(event.key, event.cookies)
            is CookiesEvent.ClearPlatform -> onClearPlatform(event.key)
            is CookiesEvent.ImportCookieFile -> onImportCookieFile(event.key, event.fileName, event.bytes)
            is CookiesEvent.AddCustomDomain -> onAddCustomDomain(event.domain)
            is CookiesEvent.RemoveCustomDomain -> onRemoveCustomDomain(event.key)
            is CookiesEvent.SetTiktokWebFallback -> onSetTiktokWebFallback(event.enabled)
            CookiesEvent.DismissMessage -> updateState { it.copy(lastImportMessage = null) }
        }
    }

    private fun observeState() {
        viewModelScope.launch {
            combine(
                preferences.allPlatformKeys,
                preferences.loggedInPlatforms,
                preferences.cookieFilePlatforms,
                preferences.tiktokWebFallback,
                preferences.browserOptIn,
            ) { keys, loggedIn, cookieFiles, webFallback, browserOptIn ->
                val platforms = keys.map { key -> key.toPlatformState(loggedIn[key] == true, cookieFiles[key] == true) }
                CookiesState(
                    platforms = platforms,
                    tiktokWebFallback = webFallback,
                    browserOptIn = browserOptIn,
                    importInProgress = currentState.importInProgress,
                    lastImportMessage = currentState.lastImportMessage,
                )
            }.collect { newState ->
                updateState {
                    it.copy(
                        platforms = newState.platforms,
                        tiktokWebFallback = newState.tiktokWebFallback,
                        browserOptIn = newState.browserOptIn,
                    )
                }
            }
        }
    }

    private fun String.toPlatformState(loggedIn: Boolean, hasCookieFile: Boolean): PlatformCookieState {
        val platform = platformForCookieKey(this)
        return PlatformCookieState(
            key = this,
            displayName = platform?.name ?: this,
            colorArgb = platform?.argb ?: 0xFF888888L,
            loginUrl = platform?.loginUrl?.takeIf { it.isNotBlank() },
            cookieDomain = platform?.cookieDomain?.takeIf { it.isNotBlank() } ?: "https://$this",
            extraDomains = platform?.cookieDomains.orEmpty(),
            isCustom = !AppPreferences.BUILT_IN_PLATFORM_KEYS.contains(this),
            loggedIn = loggedIn,
            hasCookieFile = hasCookieFile,
        )
    }

    private fun onLoginRequested(key: String) {
        val platform = currentState.platforms.firstOrNull { it.key == key } ?: return
        val loginUrl = platform.loginUrl ?: "https://$key/login"
        sendEffect(
            CookiesEffect.OpenLogin(
                key = key,
                displayName = platform.displayName,
                loginUrl = loginUrl,
                cookieDomain = platform.cookieDomain,
                extraDomains = platform.extraDomains,
            ),
        )
    }

    private fun onSaveLoginCookies(key: String, cookies: String) {
        preferences.setCookies(key, cookies)
        val name = platformForCookieKey(key)?.name ?: key
        sendEffect(CookiesEffect.ShowMessage("Cookies saved for $name"))
    }

    private fun onClearPlatform(key: String) {
        val cookieFilePath = preferences.getCookieFilePath(key)
        preferences.clearCookies(key)
        preferences.clearCookieFilePath(key)
        viewModelScope.launch(ioDispatcher) {
            // Best-effort: remove the stored cookie file so a future import starts clean.
            if (cookieFilePath != null) runCatching { File(cookieFilePath).delete() }
        }
    }

    private fun onImportCookieFile(key: String, fileName: String?, bytes: ByteArray) {
        updateState { it.copy(importInProgress = true) }
        viewModelScope.launch {
            val result = withContext(ioDispatcher) { saveCookieFile(key, fileName, bytes) }
            updateState {
                it.copy(importInProgress = false, lastImportMessage = result.fold(onSuccess = { it }, onFailure = { it.message ?: "Cookie import failed" }))
            }
            val message = result.fold(
                onSuccess = { it },
                onFailure = { "Cookie import failed: ${it.message}" },
            )
            sendEffect(CookiesEffect.ShowMessage(message))
        }
    }

    private fun saveCookieFile(key: String, fileName: String?, bytes: ByteArray): Result<String> = runCatching {
        val dir = File(app.filesDir, "cookies")
        dir.mkdirs()
        val rawName = fileName?.substringAfterLast('/')?.substringAfterLast('\\').orEmpty()
        val originalFileName = rawName.replace(Regex("[^A-Za-z0-9._-]"), "_").ifBlank { "cookies.txt" }
        val storedName = AppPreferences.COOKIE_FILE_NAMES[key] ?: originalFileName
        val target = File(dir, storedName)
        val content = stripUtf8Bom(bytes)
        if (content.isEmpty()) error("The selected cookies file is empty")
        target.writeBytes(content)
        preferences.setCookieFilePath(key, target.absolutePath)
        preferences.setCookieFileOriginalName(key, originalFileName)
        "Cookies imported for $key"
    }.onFailure { e ->
        Log.e(TAG, "Failed to save cookie file for $key", e)
    }

    private fun onAddCustomDomain(domain: String) {
        val cleaned = normalizeDomain(domain)
        if (cleaned.isBlank() || !cleaned.contains(".")) {
            sendEffect(CookiesEffect.ShowMessage("Enter a valid domain"))
            return
        }
        if (AppPreferences.BUILT_IN_PLATFORM_KEYS.contains(cleaned)) {
            sendEffect(CookiesEffect.ShowMessage("That site is already built in"))
            return
        }
        preferences.addCustomPlatform(cleaned)
        // Match old flow: after adding a custom site, prompt for cookies.txt import.
        sendEffect(CookiesEffect.LaunchFilePicker(cleaned))
    }

    private fun onRemoveCustomDomain(key: String) {
        preferences.removeCustomPlatform(key)
    }

    private fun onSetTiktokWebFallback(enabled: Boolean) {
        preferences.setTiktokWebFallback(enabled)
    }

    companion object {
        private const val TAG = "CookiesViewModel"

        internal fun normalizeDomain(domain: String): String =
            domain.lowercase().trim().replace(Regex("[^a-z0-9.-]"), "")

        internal fun stripUtf8Bom(bytes: ByteArray): ByteArray {
            val hasBom = bytes.size >= 3 &&
                bytes[0] == 0xEF.toByte() &&
                bytes[1] == 0xBB.toByte() &&
                bytes[2] == 0xBF.toByte()
            return if (hasBom) bytes.copyOfRange(3, bytes.size) else bytes
        }
    }
}
