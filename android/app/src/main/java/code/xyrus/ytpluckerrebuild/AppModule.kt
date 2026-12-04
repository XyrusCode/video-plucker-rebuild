package code.xyrus.ytpluckerrebuild

import android.app.Application
import code.xyrus.ytpluckerrebuild.core.data.di.dataModule
import code.xyrus.ytpluckerrebuild.feature.anime.AnimeViewModel
import code.xyrus.ytpluckerrebuild.feature.browser.BrowserViewModel
import code.xyrus.ytpluckerrebuild.feature.cookies.CookiesViewModel
import code.xyrus.ytpluckerrebuild.feature.history.BookmarksViewModel
import code.xyrus.ytpluckerrebuild.feature.history.HistoryViewModel
import code.xyrus.ytpluckerrebuild.feature.pluck.PluckViewModel
import code.xyrus.ytpluckerrebuild.feature.settings.AppInfo
import code.xyrus.ytpluckerrebuild.feature.settings.SettingsViewModel
import org.koin.android.ext.koin.androidApplication
import org.koin.core.module.dsl.viewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

val appModule = module {
    includes(dataModule)

    single { AppInfo(versionName = BuildConfig.VERSION_NAME, versionCode = BuildConfig.VERSION_CODE.toLong()) }

    viewModelOf(::SettingsViewModel)
    viewModel { PluckViewModel(androidApplication(), get(), get(), get()) }
    viewModel { CookiesViewModel(androidApplication(), get()) }
    viewModel { HistoryViewModel(androidApplication()) }
    viewModel { BookmarksViewModel(androidApplication(), get(), get()) }
    viewModel { BrowserViewModel(get()) }
    viewModel { AnimeViewModel(androidApplication(), get()) }
}
