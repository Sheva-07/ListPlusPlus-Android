package de.myxes.listplusplus

import android.app.Application
import de.myxes.listplusplus.di.appModule
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin

class ListApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        startKoin {
            androidContext(this@ListApplication)
            modules(appModule)
        }
    }
}
