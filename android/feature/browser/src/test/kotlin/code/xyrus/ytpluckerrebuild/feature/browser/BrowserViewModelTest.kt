package code.xyrus.ytpluckerrebuild.feature.browser

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import code.xyrus.ytpluckerrebuild.core.data.prefs.AppPreferences
import code.xyrus.ytpluckerrebuild.core.testing.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class BrowserViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val app: Application = ApplicationProvider.getApplicationContext()
    private val preferences = AppPreferences(app)

    @Test
    fun urlSubmitEmitsLoadUrlEffect() = runTest {
        val vm = BrowserViewModel(preferences)
        val effects = mutableListOf<BrowserEffect>()
        val job = launch(UnconfinedTestDispatcher(testScheduler)) {
            vm.effect.collect { effects += it }
        }

        vm.onEvent(BrowserEvent.InputChanged("https://www.youtube.com/watch?v=abc"))
        vm.onEvent(BrowserEvent.UrlSubmitted)
        advanceUntilIdle()

        assertEquals(
            listOf(BrowserEffect.LoadUrl("https://www.youtube.com/watch?v=abc")),
            effects,
        )
        job.cancel()
    }

    @Test
    fun urlSubmitNormalizesMissingScheme() = runTest {
        val vm = BrowserViewModel(preferences)
        val effects = mutableListOf<BrowserEffect>()
        val job = launch(UnconfinedTestDispatcher(testScheduler)) {
            vm.effect.collect { effects += it }
        }

        vm.onEvent(BrowserEvent.InputChanged("x.com/someone/status/1"))
        vm.onEvent(BrowserEvent.UrlSubmitted)
        advanceUntilIdle()

        assertEquals(listOf(BrowserEffect.LoadUrl("https://x.com/someone/status/1")), effects)
        assertEquals("https://x.com/someone/status/1", vm.state.value.inputUrl)
        job.cancel()
    }

    @Test
    fun pageFinishedUpdatesState() = runTest {
        val vm = BrowserViewModel(preferences)

        vm.onEvent(BrowserEvent.PageStarted("https://www.youtube.com/watch?v=abc"))
        vm.onEvent(
            BrowserEvent.PageFinished(
                url = "https://www.youtube.com/watch?v=abc",
                canGoBack = true,
                canGoForward = false,
                title = "A video",
            ),
        )
        advanceUntilIdle()

        val state = vm.state.value
        assertEquals("https://www.youtube.com/watch?v=abc", state.currentUrl)
        assertEquals("A video", state.pageTitle)
        assertTrue(state.canGoBack)
        assertFalse(state.canGoForward)
        assertFalse(state.loading)
        assertTrue(state.isVideoPage)
        assertNull(state.error)
    }

    @Test
    fun pluckCurrentEmitsPrefillEffect() = runTest {
        val vm = BrowserViewModel(preferences)
        vm.onEvent(BrowserEvent.PageStarted("https://x.com/user/status/123"))
        vm.onEvent(
            BrowserEvent.PageFinished(
                url = "https://x.com/user/status/123",
                canGoBack = false,
                canGoForward = false,
                title = "Post",
            ),
        )
        advanceUntilIdle()

        val effects = mutableListOf<BrowserEffect>()
        val job = launch(UnconfinedTestDispatcher(testScheduler)) {
            vm.effect.collect { effects += it }
        }

        vm.onEvent(BrowserEvent.PluckCurrent)
        advanceUntilIdle()

        assertEquals(listOf(BrowserEffect.PrefillPluck("https://x.com/user/status/123")), effects)
        job.cancel()
    }

    @Test
    fun saveSiteCookiesStoresCookiesForKnownPlatform() = runTest {
        val vm = BrowserViewModel(preferences)
        val effects = mutableListOf<BrowserEffect>()
        val job = launch(UnconfinedTestDispatcher(testScheduler)) {
            vm.effect.collect { effects += it }
        }

        vm.onEvent(
            BrowserEvent.SaveSiteCookies(
                url = "https://x.com/home",
                cookieString = "auth_token=abc; ct0=def",
            ),
        )
        advanceUntilIdle()

        assertEquals("auth_token=abc; ct0=def", preferences.getCookies("twitter"))
        assertEquals(listOf(BrowserEffect.ShowMessage("Saved cookies for X / Twitter")), effects)
        job.cancel()
    }
}
