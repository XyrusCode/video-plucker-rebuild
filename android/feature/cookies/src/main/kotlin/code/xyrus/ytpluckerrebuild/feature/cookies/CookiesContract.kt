package code.xyrus.ytpluckerrebuild.feature.cookies

data class PlatformCookieState(
    val key: String,
    val displayName: String,
    val colorArgb: Long,
    val loginUrl: String?,
    val cookieDomain: String,
    val extraDomains: List<String>,
    val isCustom: Boolean,
    val loggedIn: Boolean,
    val hasCookieFile: Boolean,
)

data class CookiesState(
    val platforms: List<PlatformCookieState> = emptyList(),
    val tiktokWebFallback: Boolean = false,
    val browserOptIn: Boolean = false,
    val importInProgress: Boolean = false,
    val lastImportMessage: String? = null,
)

sealed interface CookiesEvent {
    data class LoginRequested(val key: String) : CookiesEvent
    data class ImportRequested(val key: String) : CookiesEvent
    data class SaveLoginCookies(val key: String, val cookies: String) : CookiesEvent
    data class ClearPlatform(val key: String) : CookiesEvent
    data class ImportCookieFile(val key: String, val fileName: String?, val bytes: ByteArray) : CookiesEvent {
        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (other !is ImportCookieFile) return false
            return key == other.key && fileName == other.fileName && bytes.contentEquals(other.bytes)
        }

        override fun hashCode(): Int {
            var result = key.hashCode()
            result = 31 * result + (fileName?.hashCode() ?: 0)
            result = 31 * result + bytes.contentHashCode()
            return result
        }
    }
    data class AddCustomDomain(val domain: String) : CookiesEvent
    data class RemoveCustomDomain(val key: String) : CookiesEvent
    data class SetTiktokWebFallback(val enabled: Boolean) : CookiesEvent
    data object DismissMessage : CookiesEvent
}

sealed interface CookiesEffect {
    data class OpenLogin(
        val key: String,
        val displayName: String,
        val loginUrl: String,
        val cookieDomain: String,
        val extraDomains: List<String>,
    ) : CookiesEffect
    data class LaunchFilePicker(val key: String) : CookiesEffect
    data class ShowMessage(val message: String) : CookiesEffect
}
