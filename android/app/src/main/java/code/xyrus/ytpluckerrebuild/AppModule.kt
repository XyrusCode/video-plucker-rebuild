package code.xyrus.ytpluckerrebuild

import code.xyrus.ytpluckerrebuild.core.data.di.dataModule
import code.xyrus.ytpluckerrebuild.feature.settings.AppInfo
import code.xyrus.ytpluckerrebuild.feature.settings.SettingsViewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

val appModule = module {
    includes(dataModule)

    single { AppInfo(versionName = BuildConfig.VERSION_NAME, versionCode = BuildConfig.VERSION_CODE.toLong()) }

    viewModelOf(::SettingsViewModel)
}
