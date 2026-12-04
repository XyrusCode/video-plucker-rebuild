package code.xyrus.ytpluckerrebuild

import android.app.Application
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin

class VideoPluckerApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        startKoin {
            androidContext(this@VideoPluckerApplication)
            modules(appModule)
        }
    }
}
