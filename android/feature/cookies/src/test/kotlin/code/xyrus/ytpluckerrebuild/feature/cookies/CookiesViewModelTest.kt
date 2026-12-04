package code.xyrus.ytpluckerrebuild.feature.cookies

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import code.xyrus.ytpluckerrebuild.core.data.prefs.AppPreferences
import code.xyrus.ytpluckerrebuild.core.testing.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class CookiesViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val app: Application = ApplicationProvider.getApplicationContext()

    @Test
    fun initialStateLoadsPlatformsAndWebFallback() = runTest {
        val preferences = AppPreferences(app)
        preferences.setTiktokWebFallback(true)

        val vm = createViewModel(preferences = preferences)
        advanceUntilIdle()

        assertTrue(vm.state.value.tiktokWebFallback)
        assertTrue(vm.state.value.platforms.any { it.key == "youtube" })
        assertTrue(vm.state.value.platforms.any { it.key == "tiktok" })
    }

    @Test
    fun setTiktokWebFallbackPersistsPreference() = runTest {
        val preferences = AppPreferences(app)
        val vm = createViewModel(preferences = preferences)
        advanceUntilIdle()

        vm.onEvent(CookiesEvent.SetTiktokWebFallback(true))
        advanceUntilIdle()

        assertTrue(vm.state.value.tiktokWebFallback)
        assertTrue(preferences.tiktokWebFallback.value)
    }

    @Test
    fun addAndRemoveCustomDomainUpdatesState() = runTest {
        val preferences = AppPreferences(app)
        val vm = createViewModel(preferences = preferences)
        advanceUntilIdle()

        vm.onEvent(CookiesEvent.AddCustomDomain("vk.ru"))
        advanceUntilIdle()

        assertTrue(vm.state.value.platforms.any { it.key == "vk.ru" && it.isCustom })
        assertTrue(preferences.allPlatformKeys.value.contains("vk.ru"))

        vm.onEvent(CookiesEvent.RemoveCustomDomain("vk.ru"))
        advanceUntilIdle()

        assertFalse(vm.state.value.platforms.any { it.key == "vk.ru" })
        assertFalse(preferences.allPlatformKeys.value.contains("vk.ru"))
    }

    @Test
    fun importCookieFileStripsBomSavesFileAndMarksPlatform() = runTest {
        val preferences = AppPreferences(app)
        val vm = createViewModel(preferences = preferences)
        advanceUntilIdle()

        val bytes = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()) +
            "# Netscape HTTP Cookie File\n.youtube.com\tTRUE\t/\tTRUE\t0\tSID\tabc\n".toByteArray()

        vm.onEvent(
            CookiesEvent.ImportCookieFile(
                key = "youtube",
                fileName = "youtube.txt",
                bytes = bytes,
            ),
        )
        advanceUntilIdle()

        val path = preferences.getCookieFilePath("youtube")
        assertNotNull(path)
        val saved = File(path!!).readText()
        assertFalse(saved.startsWith("\uFEFF"))
        assertTrue(saved.contains("# Netscape HTTP Cookie File"))
        assertTrue(vm.state.value.platforms.first { it.key == "youtube" }.hasCookieFile)
    }

    @Test
    fun clearPlatformRemovesSavedCookiesAndFile() = runTest {
        val preferences = AppPreferences(app)
        val vm = createViewModel(preferences = preferences)
        advanceUntilIdle()

        vm.onEvent(
            CookiesEvent.ImportCookieFile(
                key = "twitter",
                fileName = "x.txt",
                bytes = "# Netscape HTTP Cookie File\n.x.com\tTRUE\t/\tTRUE\t0\tauth_token\ttok\n".toByteArray(),
            ),
        )
        advanceUntilIdle()
        val savedPath = preferences.getCookieFilePath("twitter")
        assertNotNull(savedPath)
        assertTrue(File(savedPath!!).exists())

        vm.onEvent(CookiesEvent.ClearPlatform("twitter"))
        advanceUntilIdle()

        assertEquals(null, preferences.getCookieFilePath("twitter"))
        assertFalse(vm.state.value.platforms.first { it.key == "twitter" }.hasCookieFile)
    }

    @Test
    fun saveLoginCookiesStoresWebViewCookies() = runTest {
        val preferences = AppPreferences(app)
        val vm = createViewModel(preferences = preferences)
        advanceUntilIdle()

        vm.onEvent(CookiesEvent.SaveLoginCookies("twitter", "auth_token=abc; ct0=xyz"))
        advanceUntilIdle()

        assertEquals("auth_token=abc; ct0=xyz", preferences.getCookies("twitter"))
        assertTrue(vm.state.value.platforms.first { it.key == "twitter" }.loggedIn)
    }

    private fun createViewModel(
        preferences: AppPreferences = AppPreferences(app),
    ): CookiesViewModel = CookiesViewModel(
        app = app,
        preferences = preferences,
        ioDispatcher = mainDispatcherRule.testDispatcher,
    )
}
